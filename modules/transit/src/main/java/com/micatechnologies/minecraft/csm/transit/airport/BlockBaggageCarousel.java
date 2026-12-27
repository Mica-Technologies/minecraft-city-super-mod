package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleBystander;
import com.micatechnologies.minecraft.csm.transit.conveyor.ConveyorCell;
import com.micatechnologies.minecraft.csm.transit.conveyor.ConveyorDirs;
import com.micatechnologies.minecraft.csm.transit.conveyor.ConveyorLines;
import com.micatechnologies.minecraft.csm.transit.conveyor.ConveyorStartSequence;
import com.micatechnologies.minecraft.csm.transit.conveyor.ConveyorTransport;
import com.micatechnologies.minecraft.csm.transit.conveyor.IConveyorBlock;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A baggage carousel, one block at a time. Pieces side by side join on all four sides --
 * {@link #NORTH} to {@link #WEST}, world sides, actual state -- into a loop of any size, and the
 * blockstate picks each piece's top from which of its sides are open: one open side is a straight
 * run of plates, animated to move clockwise round the loop seen from above; two open sides that
 * meet are a corner the plates turn on; none is the middle island of a loop three or more wide;
 * anything else is a round end plate. An open side gets the stainless skirt and its rubber
 * bumper. The carousel stores nothing, so it has no facing: the plates' direction follows from
 * where the loop's edge is. A 2 x N rectangle is the usual carousel.
 *
 * <p>Items ride it ({@link IConveyorBlock}): round the loop clockwise, each piece sending them
 * along its open side, so belts and feed heads that run onto it fill it and bags go round until
 * someone takes them. Players are not carried. It is part of the line of the belts feeding it,
 * so it stops with them; {@code stopped} is its one bit of metadata (0, running, is every
 * carousel placed before items rode it). The make-up carousel is the same block drawn plainer.</p>
 *
 * @since 2026.9
 */
public class BlockBaggageCarousel extends AbstractBlock implements ICsmTrafficPoleBystander,
    IConveyorBlock {

  public static final PropertyBool NORTH = PropertyBool.create("north");
  public static final PropertyBool EAST = PropertyBool.create("east");
  public static final PropertyBool SOUTH = PropertyBool.create("south");
  public static final PropertyBool WEST = PropertyBool.create("west");
  public static final PropertyBool STOPPED = PropertyBool.create("stopped");

  /** The skirt's top, which is what a player stands on or bumps into. */
  private static final AxisAlignedBB BOX = new AxisAlignedBB(0, 0, 0, 1,
      ConveyorCell.CAROUSEL_TOP, 1);

  private static final ThreadLocal<String> PENDING = new ThreadLocal<>();

  private final String registryName;

  /**
   * Constructs a carousel piece.
   *
   * @param registryName its registry name
   */
  public BlockBaggageCarousel(String registryName) {
    super(stash(registryName), SoundType.METAL, "pickaxe", 1, 2.5F, 8.0F, 0F, 0);
    this.registryName = registryName;
    setDefaultState(blockState.getBaseState().withProperty(NORTH, false)
        .withProperty(EAST, false).withProperty(SOUTH, false).withProperty(WEST, false)
        .withProperty(STOPPED, false));
    PENDING.remove();
  }

  private static Material stash(String registryName) {
    PENDING.set(registryName);
    return Material.IRON;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING.get();
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, NORTH, EAST, SOUTH, WEST, STOPPED);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(STOPPED, (meta & 1) != 0);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(STOPPED) ? 1 : 0;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    return state.withProperty(NORTH, joins(world, pos.north()))
        .withProperty(EAST, joins(world, pos.east()))
        .withProperty(SOUTH, joins(world, pos.south()))
        .withProperty(WEST, joins(world, pos.west()));
  }

  private static boolean joins(IBlockAccess world, BlockPos at) {
    return world.getBlockState(at).getBlock() instanceof BlockBaggageCarousel;
  }

  /**
   * Which way the plates carry an item on a piece with these sides joined: clockwise round the
   * loop seen from above, along the open side (east along a north edge); a corner turns onto the
   * next edge; a piece with no open side, or an end plate, holds it.
   */
  public static int exitFor(boolean north, boolean east, boolean south, boolean west) {
    int open = (north ? 0 : 1) + (east ? 0 : 1) + (south ? 0 : 1) + (west ? 0 : 1);
    if (open == 1) {
      if (!north) {
        return ConveyorDirs.EAST;
      }
      if (!east) {
        return ConveyorDirs.SOUTH;
      }
      if (!south) {
        return ConveyorDirs.WEST;
      }
      return ConveyorDirs.NORTH;
    }
    if (open == 2) {
      if (!north && !east) {
        return ConveyorDirs.SOUTH;
      }
      if (!east && !south) {
        return ConveyorDirs.WEST;
      }
      if (!south && !west) {
        return ConveyorDirs.NORTH;
      }
      if (!west && !north) {
        return ConveyorDirs.EAST;
      }
    }
    return ConveyorDirs.NONE;
  }

  /**
   * The way out of a piece joined on all four sides, by its diagonal neighbours. With just one of
   * them missing it is the corner of an island in a loop two wide (or of an L), where the plates
   * along the island turn; otherwise it is the middle of a wide loop, and holds what is on it.
   */
  public static int innerExitFor(boolean northEast, boolean southEast, boolean southWest,
      boolean northWest) {
    if ((northEast ? 0 : 1) + (southEast ? 0 : 1) + (southWest ? 0 : 1) + (northWest ? 0 : 1)
        != 1) {
      return ConveyorDirs.NONE;
    }
    return !northEast ? ConveyorDirs.EAST : !southEast ? ConveyorDirs.SOUTH
        : !southWest ? ConveyorDirs.WEST : ConveyorDirs.NORTH;
  }

  @Nullable
  @Override
  public ConveyorCell describe(IBlockAccess world, BlockPos pos, IBlockState state) {
    boolean north = joins(world, pos.north());
    boolean east = joins(world, pos.east());
    boolean south = joins(world, pos.south());
    boolean west = joins(world, pos.west());
    int exit = north && east && south && west
        ? innerExitFor(joins(world, pos.north().east()), joins(world, pos.south().east()),
            joins(world, pos.south().west()), joins(world, pos.north().west()))
        : exitFor(north, east, south, west);
    return ConveyorCell.carousel(exit, state.getValue(STOPPED));
  }

  @Override
  public void outputs(BlockPos pos, IBlockState state, List<BlockPos> out) {
    // a carousel's pieces are its peers; it passes items to no other conveyor
  }

  @Override
  public void peers(BlockPos pos, IBlockState state, List<BlockPos> out) {
    out.add(pos.north());
    out.add(pos.east());
    out.add(pos.south());
    out.add(pos.west());
  }

  @Override
  public ConveyorStartSequence.Motion motionOf(IBlockState state) {
    return state.getValue(STOPPED) ? ConveyorStartSequence.Motion.STOPPED
        : ConveyorStartSequence.Motion.FORWARD;
  }

  /** It goes round one way only, so running it agrees with a line running either way. */
  @Override
  public boolean reversible() {
    return false;
  }

  @Override
  public IBlockState withMotion(IBlockState state, ConveyorStartSequence.Motion motion) {
    // a carousel only goes round one way: running backwards, it runs
    return state.withProperty(STOPPED, motion == ConveyorStartSequence.Motion.STOPPED);
  }

  @Override
  public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity entity) {
    ConveyorTransport.onEntity(world, pos, state, entity);
  }

  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    if (!world.isRemote && world.isBlockPowered(pos) != state.getValue(STOPPED)) {
      ConveyorLines.request(world, pos);
    }
  }

  @Override
  public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    super.onBlockAdded(world, pos, state);
    if (!world.isRemote) {
      ConveyorLines.requestAround(world, pos);
    }
  }

  @Override
  public void breakBlock(World world, BlockPos pos, IBlockState state) {
    super.breakBlock(world, pos, state);
    if (!world.isRemote) {
      ConveyorLines.requestAround(world, pos);
    }
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return BOX;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }
}
