package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Traffic signal controller block. The central control unit that manages signal phasing, timing,
 * and coordination for linked traffic signal heads, crosswalk signals, and sensors.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class BlockTrafficSignalController extends AbstractBlock implements ICsmTileEntityProvider {

  public static final PropertyBool POWERED = PropertyBool.create("powered");

  public BlockTrafficSignalController() {
    // Unlike the rest of the traffic signal equipment, the controller cabinet is a genuine
    // opaque full cube, so it takes the full light opacity rather than zero.
    super(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 255);
    setTickRandomly(true);
  }

  /**
   * For a controller in another housing (the pole and wall cabinets): the same controller, with
   * that housing's material, sound and light opacity.
   *
   * @param material     the housing's material
   * @param soundType    its sound
   * @param lightOpacity its light opacity (0 for a cabinet that is not a full cube)
   *
   * @since 2026.11
   */
  protected BlockTrafficSignalController(Material material, SoundType soundType,
      int lightOpacity) {
    super(material, soundType, "pickaxe", 1, 2F, 10F, 0F, lightOpacity);
    setTickRandomly(true);
  }

  public static EnumFacing getFacingFromEntity(BlockPos clickedBlock, EntityLivingBase entity) {
    return EnumFacing.getFacingFromVector((float) (entity.posX - clickedBlock.getX()),
        (float) (entity.posY - clickedBlock.getY()),
        (float) (entity.posZ - clickedBlock.getZ()));
  }

  @Override
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(POWERED, meta == 1);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(POWERED) ? 1 : 0;
  }

  /**
   * Whether the controller at {@code pos} has power: redstone into its own cell. The tile entity
   * asks this (cached, re-read on a neighbour change and at least once a second), and the
   * block's {@link #POWERED} property follows it. A housing with another way in for power (the
   * pole cabinet, from the foot of its pole) adds it here.
   *
   * @param world the world
   * @param pos   the controller's position
   * @param state its block state
   *
   * @return true if it is powered
   *
   * @since 2026.11
   */
  public boolean isControllerPowered(World world, BlockPos pos, IBlockState state) {
    return world.isBlockPowered(pos);
  }

  @Override
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn,
      BlockPos p_189540_5_) {
    world.setBlockState(pos, state.withProperty(POWERED, isControllerPowered(world, pos, state)),
        3);

    // Tell the tile entity its cached power state is stale. The controller reads power from
    // pauseTicking(), which the tickable base class evaluates on every world tick regardless of
    // the controller's own tick rate; caching it there and invalidating here keeps the response
    // immediate while removing twenty redundant neighbour probes a second. The tile entity
    // survives the setBlockState above -- shouldRefresh only refreshes on a block-type change.
    TileEntity tileEntity = world.getTileEntity(pos);
    if (tileEntity instanceof TileEntityTrafficSignalController) {
      ((TileEntityTrafficSignalController) tileEntity).invalidatePoweredCache();
    }
  }

  @Override
  public boolean onBlockActivated(World p_onBlockActivated_1_,
      BlockPos p_onBlockActivated_2_,
      IBlockState p_onBlockActivated_3_,
      EntityPlayer p_onBlockActivated_4_,
      EnumHand p_onBlockActivated_5_,
      EnumFacing p_onBlockActivated_6_,
      float p_onBlockActivated_7_,
      float p_onBlockActivated_8_,
      float p_onBlockActivated_9_) {
    if (p_onBlockActivated_4_.inventory.getCurrentItem() != null &&
        (p_onBlockActivated_4_.inventory.getCurrentItem().getItem() instanceof ItemSensorZoneTool ||
            p_onBlockActivated_4_.inventory.getCurrentItem().getItem() instanceof ItemSignalLinkTool
            ||
            p_onBlockActivated_4_.inventory.getCurrentItem()
                .getItem() instanceof ItemSignalConfigurationTool)) {
      return super.onBlockActivated(p_onBlockActivated_1_, p_onBlockActivated_2_,
          p_onBlockActivated_3_,
          p_onBlockActivated_4_, p_onBlockActivated_5_, p_onBlockActivated_6_,
          p_onBlockActivated_7_, p_onBlockActivated_8_, p_onBlockActivated_9_);
    }

    TileEntity tileEntity = p_onBlockActivated_1_.getTileEntity(p_onBlockActivated_2_);

    // Check if controller tile entity still present/valid
    boolean valid = true;
    try {
      tileEntity = p_onBlockActivated_1_.getTileEntity(p_onBlockActivated_2_);
      if (!(tileEntity instanceof TileEntityTrafficSignalController)) {
        valid = false;
        if (!p_onBlockActivated_1_.isRemote) {
          p_onBlockActivated_4_.sendMessage(new TextComponentString(
              "Controller tile entity is not an instance of traffic signal " +
                  "controller tile entity. Cannot operate. Will attempt to replace..."));
        }
      }
    } catch (Exception e) {
      valid = false;
      if (!p_onBlockActivated_1_.isRemote) {
        p_onBlockActivated_4_.sendMessage(new TextComponentString(
            "Controller tile entity has failed. Cannot operate. Will attempt to replace..."));
      }
    }

    // If controller tile entity invalid, try to recover.
    if (!valid) {
      try {
        p_onBlockActivated_1_.setTileEntity(p_onBlockActivated_2_,
            new TileEntityTrafficSignalController());
        valid = true;
        tileEntity = p_onBlockActivated_1_.getTileEntity(p_onBlockActivated_2_);
        if (!p_onBlockActivated_1_.isRemote) {
          p_onBlockActivated_4_.sendMessage(new TextComponentString(
              "Broken controller tile entity has been replaced. Signals may need to be re-linked"
                  + "."));
        }
      } catch (Exception e) {
        if (!p_onBlockActivated_1_.isRemote) {
          p_onBlockActivated_4_.sendMessage(new TextComponentString(
              "Unable to replace broken controller tile entity. Replace this block."));
        }
      }
    }

    // Process click if controller tile entity is (now) valid
    if (valid) {

      // Plain (non-sneak, empty-hand) click by an operator or creative-mode player opens the
      // configuration GUI directly off the block — a convenience on top of the config tool. Gated
      // so survival players can't reconfigure intersections by bumping the cabinet.
      if (!p_onBlockActivated_4_.isSneaking()
          && tileEntity instanceof TileEntityTrafficSignalController
          && CsmPacketUtils.isOperatorOrCreative(p_onBlockActivated_4_)) {
        // GUI id 5 = SignalControllerVisualGui (see CsmGuiHandler).
        p_onBlockActivated_4_.openGui(com.micatechnologies.minecraft.csm.Csm.instance, 5,
            p_onBlockActivated_1_, p_onBlockActivated_2_.getX(), p_onBlockActivated_2_.getY(),
            p_onBlockActivated_2_.getZ());
        return true;
      }

      // Increment cycle index or display fault message if sneaking. Server only: the client's copy
      // follows by sync, and switching it here too would run the controller on the client.
      if (p_onBlockActivated_4_.isSneaking() && !p_onBlockActivated_1_.isRemote
          && !refusesConfiguring(p_onBlockActivated_4_)) {
        if (tileEntity instanceof TileEntityTrafficSignalController) {
          // Get current mode and fault information from controller
          TileEntityTrafficSignalController tileEntityTrafficSignalController
              = (TileEntityTrafficSignalController) tileEntity;
          String modeName = tileEntityTrafficSignalController.switchMode();
          boolean isInFaultState = tileEntityTrafficSignalController.isInFaultState();
          String faultMessage = tileEntityTrafficSignalController.getCurrentFaultMessage();

          // Landed on an ADVANCED mode whose plan is not ready: that fault does not need the
          // tool, the next sneak-click clears it and moves on
          if (isInFaultState && tileEntityTrafficSignalController.isInAdvancedPlanFault()) {
            p_onBlockActivated_4_.sendMessage(new TextComponentString(
                "Controller has switched to " + modeName + " mode, but its phase plan needs "
                    + "programming: " + faultMessage));
            p_onBlockActivated_4_.sendMessage(new TextComponentString(
                "Program it in the controller GUI, or sneak-click again to switch mode."));
          }
          // Display player output in fault state
          else if (isInFaultState) {
            p_onBlockActivated_4_.sendMessage(new TextComponentString(
                "Controller has encountered a fault! To reset the fault, please " +
                    "click with the signal changer tool."));
            p_onBlockActivated_4_.sendMessage(
                new TextComponentString("Controller fault message: " + faultMessage));
          }
          // Display player output in non-fault state
          else {
            p_onBlockActivated_4_.sendMessage(
                new TextComponentString("Controller has switched to " + modeName + " mode!"));
          }
        }
      }
    } else {

      // Output error message if controller tile entity is invalid
      if (!p_onBlockActivated_1_.isRemote) {
        p_onBlockActivated_4_.sendMessage(
            new TextComponentString("Unable to process! An invalid TE condition was encountered."));
      }
    }

    return true;
  }

  /**
   * Whether this player may not change signal controllers, telling them so if they may not. The
   * screen, the sneak-click and the signal tools all follow the same rule: operators and creative
   * players only.
   *
   * @param player the player, on the server
   *
   * @return true if the change must be refused
   */
  static boolean refusesConfiguring(EntityPlayer player) {
    if (CsmPacketUtils.isOperatorOrCreative(player)) {
      return false;
    }
    player.sendMessage(new TextComponentString(
        "Only operators and creative players can change signal controllers."));
    return true;
  }

  @Override
  public void onBlockPlacedBy(World world,
      BlockPos pos,
      IBlockState state,
      EntityLivingBase placer,
      ItemStack stack) {
    world.setBlockState(pos, state.withProperty(POWERED, isControllerPowered(world, pos, state)),
        2);
  }

  @Override
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, POWERED);
  }

  @Override
  @ParametersAreNonnullByDefault
  public void addInformation(ItemStack p_addInformation_1_,
      World p_addInformation_2_,
      List<String> p_addInformation_3_,
      ITooltipFlag p_addInformation_4_) {
    super.addInformation(p_addInformation_1_, p_addInformation_2_, p_addInformation_3_,
        p_addInformation_4_);
    p_addInformation_3_.add(I18n.format("csm.signalcontroller"));

    // Default phase timings (per-controller values are configurable via the signal configuration
    // tool GUI; these are the out-of-the-box defaults a freshly placed controller starts with).
    p_addInformation_3_.add(I18n.format("csm.signalcontroller.timing.header"));
    p_addInformation_3_.add(I18n.format("csm.signalcontroller.timing.green",
        formatSeconds(TileEntityTrafficSignalController.DEFAULT_MIN_GREEN_TIME),
        formatSeconds(TileEntityTrafficSignalController.DEFAULT_MAX_GREEN_TIME)));
    p_addInformation_3_.add(I18n.format("csm.signalcontroller.timing.yellow",
        formatSeconds(TileEntityTrafficSignalController.DEFAULT_YELLOW_TIME)));
    p_addInformation_3_.add(I18n.format("csm.signalcontroller.timing.allred",
        formatSeconds(TileEntityTrafficSignalController.DEFAULT_ALL_RED_TIME)));
  }

  /**
   * Formats a duration in game ticks (20 ticks = 1 second) as a compact seconds string, dropping a
   * trailing {@code .0} so whole-second values read as e.g. {@code "15"} rather than {@code "15.0"}.
   *
   * @param ticks the duration in ticks
   *
   * @return the duration in seconds as a display string
   */
  private static String formatSeconds(long ticks) {
    return SignalTimeFormat.ticksToSeconds(ticks);
  }

  @Override
  public void breakBlock(World p_180663_1_, BlockPos p_180663_2_, IBlockState p_180663_3_) {
    TileEntity tileEntity = p_180663_1_.getTileEntity(p_180663_2_);
    if (tileEntity instanceof TileEntityTrafficSignalController) {
      TileEntityTrafficSignalController controller = (TileEntityTrafficSignalController) tileEntity;
      controller.forciblyPowerOff();
    }

    p_180663_1_.removeTileEntity(p_180663_2_);
    super.breakBlock(p_180663_1_, p_180663_2_, p_180663_3_);
  }

  /**
   * Retrieves the registry name of the block.
   *
   * @return The registry name of the block.
   *
   * @since 1.0
   */
  @Override
  public String getBlockRegistryName() {
    return "signalcontroller";
  }

  /**
   * Retrieves the bounding box of the block.
   *
   * @param state  the block state
   * @param source the block access
   * @param pos    the block position
   *
   * @return The bounding box of the block.
   *
   * @since 1.0
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return SQUARE_BOUNDING_BOX;
  }

  /**
   * Retrieves whether the block is an opaque cube.
   *
   * @param state The block state.
   *
   * @return {@code true} if the block is an opaque cube, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return true;
  }

  /**
   * Retrieves whether the block is a full cube.
   *
   * @param state The block state.
   *
   * @return {@code true} if the block is a full cube, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return true;
  }

  /**
   * Retrieves whether the block connects to redstone.
   *
   * @param state  the block state
   * @param access the block access
   * @param pos    the block position
   * @param facing the block facing direction
   *
   * @return {@code true} if the block connects to redstone, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockConnectsRedstone(IBlockState state,
      IBlockAccess access,
      BlockPos pos,
      @Nullable
      EnumFacing facing) {
    return true;
  }

  /**
   * Retrieves the block's render layer.
   *
   * @return The block's render layer.
   *
   * @since 1.0
   */
  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.SOLID;
  }

  /**
   * Gets a new tile entity for the block.
   *
   * @param worldIn the world
   * @param meta    the block metadata
   *
   * @return the new tile entity for the block
   *
   * @since 1.1
   */
  @Nullable
  @Override
  public TileEntity createNewTileEntity(World worldIn, int meta) {
    return new TileEntityTrafficSignalController();
  }

  /**
   * Gets the tile entity class for the block.
   *
   * @return the tile entity class for the block
   *
   * @since 1.0
   */
  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityTrafficSignalController.class;
  }

  /**
   * Gets the tile entity name for the block.
   *
   * @return the tile entity name for the block
   *
   * @since 1.0
   */
  @Override
  public String getTileEntityName() {
    return "tileentitytrafficsignalcontroller";
  }
}
