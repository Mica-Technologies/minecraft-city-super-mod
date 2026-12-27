package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

public abstract class AbstractBlockControllableSignal extends AbstractBlockRotatableNSEW
    implements ICsmNoSnowAccumulation {

  private static final Logger LOGGER = LogManager.getLogger(AbstractBlockControllableSignal.class);

  public static final int SIGNAL_RED = 0;
  public static final int SIGNAL_YELLOW = 1;
  public static final int SIGNAL_GREEN = 2;
  public static final int SIGNAL_OFF = 3;
  public static final PropertyInteger COLOR = PropertyInteger.create("color", 0, 3);

  /**
   * Constructs an {@link AbstractBlockControllableSignal} using the mod-wide standard survival
   * block properties (stone sound, iron-pickaxe harvest, hardness 2, blast resistance 10). Light
   * level is left at zero here because every signal in this hierarchy computes its emitted light
   * dynamically by overriding {@link #getLightValue(IBlockState, IBlockAccess, BlockPos)}; light
   * opacity is zero because signals are never opaque cubes.
   *
   * @param p_i45394_1_ The material of the block.
   */
  public AbstractBlockControllableSignal(Material p_i45394_1_) {
    this(null, p_i45394_1_);
  }

  /**
   * The same for a class that serves several blocks, which passes each one's name.
   *
   * @param registryName the block's registry name, or null if it overrides
   *                     {@link #getBlockRegistryName()}
   * @param material     the material of the block
   *
   * @since 2026.12
   */
  public AbstractBlockControllableSignal(@Nullable String registryName, Material material) {
    super(registryName, material, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0);
  }

  public static boolean changeSignalColor(World world, BlockPos blockPos, int signalColor) {
    return changeSignalColor(world, blockPos, signalColor, false);
  }

  /**
   * Steps the signal at the given position to its next color, for the tools that cycle it by hand.
   *
   * @param world    the world
   * @param blockPos the signal position
   * @param state    the signal's current state
   */
  public static void cycleSignalColor(World world, BlockPos blockPos, IBlockState state) {
    IBlockState next = state.cycleProperty(COLOR);
    world.setBlockState(blockPos, next);
    ((AbstractBlockControllableSignal) state.getBlock())
        .onSignalColorChanged(world, blockPos, next.getValue(COLOR));
  }

  /**
   * Called after this signal's color changed, for a device that acts on the change itself, such as
   * a crosswalk tweeter. Does nothing by default.
   *
   * @param world    the world
   * @param pos      the signal position
   * @param newColor the color it now shows
   */
  protected void onSignalColorChanged(World world, BlockPos pos, int newColor) {
  }

  /**
   * Sets the color state of the signal at the given position, and — for signal heads — whether
   * the permissive flashing yellow arrow (FYA) is being commanded. The FYA flag lives on the
   * head tile entity ({@code TileEntityTrafficSignalHead#setFyaActive}) rather than in block
   * meta, and is only meaningful together with {@link #SIGNAL_GREEN}; any other color clears it.
   *
   * @param world       the world
   * @param blockPos    the signal position
   * @param signalColor one of {@link #SIGNAL_RED}, {@link #SIGNAL_YELLOW}, {@link #SIGNAL_GREEN},
   *                    {@link #SIGNAL_OFF}
   * @param fya         true when {@code signalColor} is green and the indication is the
   *                    permissive flashing yellow arrow rather than a solid green
   *
   * @return true if the signal was set (or is unloaded / already matching); false if the block
   *     at the position is not a controllable signal
   */
  public static boolean changeSignalColor(World world, BlockPos blockPos, int signalColor,
      boolean fya) {
    return changeSignalColor(world, blockPos, signalColor, fya, false);
  }

  /**
   * Sets the color state of the signal at the given position, the FYA flag, and the red+amber
   * flag. Red+amber, the European indication shown before green, is {@link #SIGNAL_RED} with the
   * flag on the head's tile entity
   * ({@code TileEntityTrafficSignalHead#setRedAmberActive}): the block's state stays red, so the
   * conflict monitor and everything else reading the colour sees red, and the flag is cleared by
   * any other color. Heads with no tile entity ignore it and show red.
   *
   * @param redAmber true when {@code signalColor} is red and the indication is red+amber
   *
   * @see #changeSignalColor(World, BlockPos, int, boolean)
   */
  public static boolean changeSignalColor(World world, BlockPos blockPos, int signalColor,
      boolean fya, boolean redAmber) {
    return changeSignalColor(world, blockPos, signalColor, fya, redAmber, false);
  }

  /**
   * Sets the color state of the signal at the given position and its FYA, red+amber and green
   * flash flags. The green flash, the last moments of a green flashing before its yellow, is
   * {@link #SIGNAL_GREEN} with the flag on the head's tile entity
   * ({@code TileEntityTrafficSignalHead#setGreenFlashActive}), so everything reading the colour
   * sees green; any other color or indication clears it. Heads with no tile entity show a steady
   * green.
   *
   * @param greenFlash true when {@code signalColor} is green and the indication is the green
   *                   flash
   *
   * @see #changeSignalColor(World, BlockPos, int, boolean, boolean)
   */
  public static boolean changeSignalColor(World world, BlockPos blockPos, int signalColor,
      boolean fya, boolean redAmber, boolean greenFlash) {
    // Skip signals in unloaded chunks — not a fault, just out of range
    if (!world.isBlockLoaded(blockPos)) {
      return true;
    }

    IBlockState blockState = world.getBlockState(blockPos);
    if (blockState.getBlock() instanceof AbstractBlockControllableSignal) {
      // The FYA flag is independent of the color property, so update it before the color
      // early-return: an FYA <-> solid green change keeps COLOR at green.
      boolean fyaActive = fya && signalColor == SIGNAL_GREEN;
      net.minecraft.tileentity.TileEntity fyaTe = world.getTileEntity(blockPos);
      if (fyaTe instanceof com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead) {
        ((com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead) fyaTe)
            .setFyaActive(fyaActive);
        // Likewise red+amber, which keeps COLOR at red.
        ((com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead) fyaTe)
            .setRedAmberActive(redAmber && signalColor == SIGNAL_RED);
        // And the green flash, which keeps COLOR at green.
        ((com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead) fyaTe)
            .setGreenFlashActive(greenFlash && !fya && signalColor == SIGNAL_GREEN);
        // The controller's own work is what carries a head through the days while it stays loaded.
        ((com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead) fyaTe)
            .advanceAging();
      }

      // Skip if color already matches — avoids redundant setBlockState calls
      if (blockState.getValue(COLOR) == signalColor) {
        return true;
      }
      world.setBlockState(blockPos, blockState.withProperty(COLOR, signalColor));
      ((AbstractBlockControllableSignal) blockState.getBlock())
          .onSignalColorChanged(world, blockPos, signalColor);

      // Clear power loss flag when the controller actively sets a color (it's running)
      if (signalColor != SIGNAL_OFF) {
        net.minecraft.tileentity.TileEntity te = world.getTileEntity(blockPos);
        boolean wasPowerLossOff = false;
        if (te instanceof com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead) {
          var signalTe = (com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead) te;
          wasPowerLossOff = signalTe.isPowerLossOff();
          signalTe.setPowerLossOff(false);
        }
        if (te instanceof com.micatechnologies.minecraft.csm.trafficsignals.TileEntityCrosswalkSignalNew) {
          var cwTe = (com.micatechnologies.minecraft.csm.trafficsignals.TileEntityCrosswalkSignalNew) te;
          wasPowerLossOff = cwTe.isPowerLossOff();
          cwTe.setPowerLossOff(false);
        }
        // Force light update if transitioning from power-loss-off to powered
        if (wasPowerLossOff) {
          world.checkLight(blockPos);
        }
      }
    } else {
      return false;
    }

    // Reset request count (if applicable)
    if (blockState.getBlock() instanceof AbstractBlockTrafficSignalRequester) {
      // Reset request count if entering/leaving walk phase (green is walk phase, yellow is end
      // of walk phase)
      if (signalColor == SIGNAL_GREEN || signalColor == SIGNAL_YELLOW) {
        AbstractBlockTrafficSignalRequester.resetRequestCount(world, blockPos);
      }
    }
    return true;
  }

  public static AbstractBlockControllableSignal getSignalBlockInstanceOrNull(World world,
      BlockPos blockPos) {
    AbstractBlockControllableSignal returnVal = null;
    if (world != null && blockPos != null) {
      try {
        IBlockState blockState = world.getBlockState(blockPos);
        if (blockState.getBlock() instanceof AbstractBlockControllableSignal) {
          returnVal = (AbstractBlockControllableSignal) blockState.getBlock();
        }
      } catch (Exception e) {
        LOGGER.error(
            "Error getting signal block instance at " + blockPos + ": " + e.getMessage());
      }
    }

    // Log error if null
    if (returnVal == null) {
      LOGGER.error("Error getting signal block instance at " + blockPos);
    }

    return returnVal;
  }

  @Override
  public IBlockState getStateFromMeta(int meta) {
    int colorVal = meta % 4;
    int facingVal = (meta - colorVal) / 4;

    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(facingVal))
        .withProperty(COLOR, colorVal);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    int facingVal = state.getValue(FACING).getHorizontalIndex() * 4;
    int colorVal = state.getValue(COLOR);
    return facingVal + colorVal;
  }

  /**
   * Gets the {@link IBlockState} of the block to use for placement with the specified parameters.
   *
   * @param worldIn the world the block is being placed in
   * @param pos     the position the block is being place at
   * @param facing  the facing direction of the placement hit
   * @param hitX    the X coordinate of the placement hit
   * @param hitY    the Y coordinate of the placement hit
   * @param hitZ    the Z coordinate of the placement hit
   * @param meta    the meta value of the block state
   * @param placer  the placer of the block
   *
   * @return the {@link IBlockState} of the block to use for placement
   *
   * @since 1.0
   */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World worldIn,
      BlockPos pos,
      EnumFacing facing,
      float hitX,
      float hitY,
      float hitZ,
      int meta,
      EntityLivingBase placer) {
    return this.getDefaultState()
        .withProperty(FACING, placer.getHorizontalFacing().getOpposite())
        .withProperty(COLOR, SIGNAL_OFF);
  }

  @Override
  protected @NotNull BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, COLOR);
  }

  @Override
  public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
    return 15;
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
    return FULL_BLOCK_AABB;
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
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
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
  public boolean getBlockIsFullCube(IBlockState state) {
    return true;
  }

  /** Signals and buttons are smaller than their cell: a player beside one is not in a solid block. */
  @Override
  protected boolean leavesRoomInCell(IBlockState state) {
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
  public boolean getBlockConnectsRedstone(IBlockState state,
      IBlockAccess access,
      BlockPos pos,
      @Nullable
      EnumFacing facing) {
    return false;
  }

  /**
   * Retrieves the block's render layer.
   *
   * @return The block's render layer.
   *
   * @since 1.0
   */
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  public abstract SIGNAL_SIDE getSignalSide(World world, BlockPos blockPos);

  public abstract boolean doesFlash();

  /**
   * Whether this device is a flash-on-call beacon: one that simply flashes for as long as the
   * controller calls it and has no approach sequence of its own -- an RRFB, or an in-roadway
   * warning light -- as opposed to a HAWK, which runs flashing yellow, steady yellow and steady
   * red before the crossing is served.
   *
   * <p>Both link as a {@link SIGNAL_SIDE#PEDESTRIAN_BEACON}; this is how the requestable
   * controller tells them apart, so a flash-on-call beacon comes on with the WALK rather than at
   * the head of a HAWK's approach, and so a crossing with nothing but these on the main street
   * needs no yellow or all-red clearance at all.</p>
   *
   * @return {@code true} for a beacon that only flashes while called
   *
   * @since 2026.9
   */
  public boolean isFlashOnCallBeacon() {
    return false;
  }

  public enum SIGNAL_SIDE {
    FLASHING_LEFT,
    FLASHING_RIGHT,
    /**
     * Single-head bimodal FYA left turn signal: contains the yellow clearance arrow, the
     * protected green arrow and the permissive flashing yellow arrow in one head (a
     * "bimodal" section switches between two of them). Linked into <em>both</em> the flashing
     * left and left circuit lists so the controller drives it as the FYA head and the green
     * add-on at once; the phase reconciles the pair of assignments on apply.
     */
    BIMODAL_LEFT,
    /** Right-turn counterpart of {@link #BIMODAL_LEFT}. */
    BIMODAL_RIGHT,
    LEFT,
    THROUGH,
    RIGHT,
    PEDESTRIAN,
    PEDESTRIAN_BEACON,
    PEDESTRIAN_ACCESSORY,
    PROTECTED,
    NA_SENSOR,
    BEACON,
    NO_TURN_BLANKOUT,
    /**
     * Queue jump head: the white transit bar a bus gets ahead of the general heads while transit
     * signal priority runs a queue jump (ADVANCED mode). Dark otherwise. Appended last, so the
     * sides before it keep their ordinals.
     */
    QUEUE_JUMP,
    /**
     * Preemption confirmation beacon: lit while a preempt triggered from its circuit runs
     * (ADVANCED mode), as well as by redstone. Appended last, so the sides before it keep their
     * ordinals.
     */
    PREEMPT_INDICATOR
  }
}