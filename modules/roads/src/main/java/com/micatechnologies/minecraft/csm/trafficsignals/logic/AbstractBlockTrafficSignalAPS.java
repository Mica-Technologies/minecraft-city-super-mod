package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.micatechnologies.minecraft.csm.codeutils.BlockUtils;
import com.micatechnologies.minecraft.csm.codeutils.CsmExtendedBlockState;
import com.micatechnologies.minecraft.csm.trafficsignals.ItemSensorZoneTool;
import com.micatechnologies.minecraft.csm.trafficsignals.ItemSignalLinkTool;
import com.micatechnologies.minecraft.csm.trafficsignals.ItemSignalConfigurationTool;
import com.micatechnologies.minecraft.csm.trafficsignals.PushButtonPlate;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalAPS;
import javax.annotation.Nullable;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

public abstract class AbstractBlockTrafficSignalAPS extends
    AbstractBlockTrafficSignalTickableRequester {

  private static final Logger LOGGER = LogManager.getLogger(AbstractBlockTrafficSignalAPS.class);

  /**
   * The sign plate over the button: not a block state, so the plates add no baked variants;
   * {@code PushButtonPlateModels} reads it to swap the plate's face.
   */
  public static final IUnlistedProperty<PushButtonPlate> PLATE =
      new IUnlistedProperty<PushButtonPlate>() {
        @Override
        public String getName() {
          return "plate";
        }

        @Override
        public boolean isValid(PushButtonPlate value) {
          return value != null;
        }

        @Override
        public Class<PushButtonPlate> getType() {
          return PushButtonPlate.class;
        }

        @Override
        public String valueToString(PushButtonPlate value) {
          return value.name();
        }
      };

  public static final PropertyInteger ARROW_ORIENTATION =
      PropertyInteger.create("arrowdir",
          TileEntityTrafficSignalAPS.CROSSWALK_ARROW_ORIENTATION_MIN,
          TileEntityTrafficSignalAPS.CROSSWALK_ARROW_ORIENTATION_MAX);

  public AbstractBlockTrafficSignalAPS(Material p_i45394_1_) {
    super(p_i45394_1_);
  }

  @Override
  public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
    return 0;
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
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return new AxisAlignedBB(0D, 0D, 0.8D, 1D, 1D, 1D);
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
    // Return immediately if clicked with configuration tool
    if (p_onBlockActivated_4_.inventory.getCurrentItem().getItem() instanceof ItemSensorZoneTool
        || p_onBlockActivated_4_.inventory.getCurrentItem().getItem() instanceof ItemSignalLinkTool
        || p_onBlockActivated_4_.inventory.getCurrentItem()
        .getItem() instanceof ItemSignalConfigurationTool) {
      return false;
    }

    // Switch to next sound if sneak-clicked
    if (p_onBlockActivated_4_.isSneaking()) {
      TileEntity rawTileEntity = p_onBlockActivated_1_.getTileEntity(p_onBlockActivated_2_);
      if (rawTileEntity instanceof TileEntityTrafficSignalAPS) {
        TileEntityTrafficSignalAPS tileEntity = (TileEntityTrafficSignalAPS) rawTileEntity;
        String newSoundName = tileEntity.switchSound();
        if (!p_onBlockActivated_1_.isRemote) {
          p_onBlockActivated_4_.sendMessage(
              new TextComponentString("APS has switched voice mode to: " + newSoundName));
        }
      }
    }

    // Play onPress from tile entity
    if (p_onBlockActivated_3_.getValue(COLOR) == SIGNAL_RED ||
        p_onBlockActivated_3_.getValue(COLOR) == SIGNAL_YELLOW) {
      TileEntity rawTileEntity = p_onBlockActivated_1_.getTileEntity(p_onBlockActivated_2_);
      if (rawTileEntity instanceof TileEntityTrafficSignalAPS) {
        TileEntityTrafficSignalAPS tileEntity = (TileEntityTrafficSignalAPS) rawTileEntity;
        tileEntity.onPress();
      }
    }

    return super.onBlockActivated(p_onBlockActivated_1_, p_onBlockActivated_2_,
        p_onBlockActivated_3_,
        p_onBlockActivated_4_, p_onBlockActivated_5_, p_onBlockActivated_6_,
        p_onBlockActivated_7_, p_onBlockActivated_8_, p_onBlockActivated_9_);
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
    return TileEntityTrafficSignalAPS.class;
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
    return "tileentitytrafficsignalaps";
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
    LOGGER.error("CREATING A NEW TILE ENTITY!!!!!!!!!!!!!!!!!!!!!!!!");
    return new TileEntityTrafficSignalAPS(TrafficSignalAPSSoundSchemes.CAMPBELL);
  }

  @Override
  public boolean isFullCube(IBlockState state) {
    return false;
  }

  @Override
  protected @NotNull BlockStateContainer createBlockState() {
    return new CsmExtendedBlockState(this, new IProperty[]{FACING, COLOR, ARROW_ORIENTATION},
        new IUnlistedProperty[]{PLATE});
  }

  /**
   * Hands the button's sign plate to its model. A subclass whose state has no plate (the
   * European buttons, which draw no MUTCD plate) is passed through.
   */
  @Override
  public @NotNull IBlockState getExtendedState(@NotNull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    if (!(state instanceof IExtendedBlockState)
        || !((IExtendedBlockState) state).getUnlistedNames().contains(PLATE)) {
      return state;
    }
    TileEntity tileEntity = BlockUtils.getTileEntitySafe(world, pos);
    PushButtonPlate plate = tileEntity instanceof TileEntityTrafficSignalAPS
        ? ((TileEntityTrafficSignalAPS) tileEntity).getPlate() : PushButtonPlate.ORIGINAL;
    return ((IExtendedBlockState) state).withProperty(PLATE, plate);
  }

  /** Cycles the button's sign plate; returns the new one, or {@code null} with no tile entity. */
  @Nullable
  public static PushButtonPlate cyclePlate(IBlockAccess source, BlockPos pos, IBlockState state) {
    TileEntity rawTileEntity = source.getTileEntity(pos);
    return rawTileEntity instanceof TileEntityTrafficSignalAPS tileEntity
        ? tileEntity.cyclePlate(state) : null;
  }

  @Override
  @SuppressWarnings("deprecation")
  public @NotNull IBlockState getActualState(IBlockState state, @NotNull IBlockAccess worldIn,
      @NotNull BlockPos pos) {
    return state.withProperty(ARROW_ORIENTATION, getArrowOrientation(worldIn, pos));
  }



  public static int incrementArrowDirection(IBlockAccess source, BlockPos pos, IBlockState state) {

    TileEntity rawTileEntity = source.getTileEntity(pos);
    int orientation = 0;
    if (rawTileEntity instanceof TileEntityTrafficSignalAPS tileEntity) {
      orientation = tileEntity.incrementCrosswalkArrowOrientation(state);
    }

    return orientation;
  }

  public static int getArrowOrientation(IBlockAccess source, BlockPos pos) {

    TileEntity rawTileEntity = BlockUtils.getTileEntitySafe(source, pos);
    int orientation = 0;
    if (rawTileEntity instanceof TileEntityTrafficSignalAPS tileEntity) {
      orientation = tileEntity.getCrosswalkArrowOrientation();
    }

    return orientation;
  }
}
