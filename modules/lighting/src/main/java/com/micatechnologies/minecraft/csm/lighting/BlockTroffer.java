package com.micatechnologies.minecraft.csm.lighting;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import javax.annotation.Nonnull;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A modern lay-in troffer (louvered slot, center basket, patterned lens): one block (a 2x2
 * fixture, named 1x1) or two, reaching a block towards its facing (a 2x4, named 1x2).
 *
 * <p>Stored: the facing and the light state, as every bright light. Actual state: {@code surface}.
 * A troffer set in a ceiling sits at the bottom of its cell, its face in the plane of the ceiling
 * tiles beside it, its housing up in the plenum; one under a solid ceiling with no ceiling tiles
 * beside it is surface mounted, its housing against the ceiling (it used to float most of a
 * block below it). A free-hanging one, nothing solid above, keeps the recessed
 * position. The models come from {@code dev-env-utils/scripts/gen_troffers.py}.</p>
 *
 * @since 2026.12
 */
public class BlockTroffer extends BlockBrightLightFactory {

  public static final PropertyBool SURFACE = PropertyBool.create("surface");

  private final int blocks;
  private final AxisAlignedBB boxRecessed;
  private final AxisAlignedBB boxSurface;

  /**
   * @param registryName the registry name
   * @param blocks       how many blocks the fixture covers, 1 or 2 (the second towards its
   *                     facing)
   * @param depthPx      how far its housing reaches up from its face, in pixels
   */
  public BlockTroffer(String registryName, int blocks, float depthPx) {
    super(registryName, recessedBox(blocks, depthPx), 0);
    this.blocks = blocks;
    this.boxRecessed = recessedBox(blocks, depthPx);
    this.boxSurface = new AxisAlignedBB(0, 1 - depthPx / 16.0, blocks == 2 ? -1 : 0, 1, 1, 1);
    setDefaultState(getDefaultState().withProperty(SURFACE, false));
  }

  private static AxisAlignedBB recessedBox(int blocks, float depthPx) {
    return new AxisAlignedBB(0, 0, blocks == 2 ? -1 : 0, 1, depthPx / 16.0, 1);
  }

  @Nonnull
  @Override
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, STATE, SURFACE);
  }

  @Nonnull
  @Override
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, @Nonnull IBlockAccess world,
      @Nonnull BlockPos pos) {
    IBlockState actual = super.getActualState(state, world, pos);
    return actual.withProperty(SURFACE, surface(world, pos, actual));
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    // AbstractBlockRotatableNSEW passes the actual state
    return state.getValue(SURFACE) ? boxSurface : boxRecessed;
  }

  /**
   * Not a solid face on any side: a troffer is never a ceiling tile to the troffer beside it, and
   * nothing hangs from it.
   */
  @Nonnull
  @Override
  public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  /** The blocks this troffer covers: its own, and for a 2x4 the one towards its facing. */
  private BlockPos[] footprint(BlockPos pos, IBlockState state) {
    return blocks == 2 ? new BlockPos[]{pos, pos.offset(state.getValue(FACING))}
        : new BlockPos[]{pos};
  }

  /** Whether the troffer at {@code pos} is surface mounted (see the class comment). */
  private boolean surface(IBlockAccess world, BlockPos pos, IBlockState state) {
    BlockPos up = pos.up();
    if (world.getBlockState(up).getBlockFaceShape(world, up, EnumFacing.DOWN)
        != BlockFaceShape.SOLID) {
      return false;
    }
    return !inCeiling(world, pos, state, true);
  }

  /**
   * Whether a ceiling tile stands beside the troffer at {@code pos}; with {@code throughTroffers},
   * also whether one stands beside a troffer beside it, so a field two troffers deep stays in its
   * ceiling.
   */
  private boolean inCeiling(IBlockAccess world, BlockPos pos, IBlockState state,
      boolean throughTroffers) {
    BlockPos[] cells = footprint(pos, state);
    for (BlockPos cell : cells) {
      for (EnumFacing side : EnumFacing.HORIZONTALS) {
        BlockPos next = cell.offset(side);
        if (next.equals(pos) || (cells.length == 2 && next.equals(cells[1]))) {
          continue;
        }
        IBlockState other = world.getBlockState(next);
        if (ceilingTile(world, next, other)) {
          return true;
        }
        if (throughTroffers && other.getBlock() instanceof BlockTroffer
            && ((BlockTroffer) other.getBlock()).inCeiling(world, next, other, false)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * A ceiling tile: a block whose underside fills the bottom of its cell, with nothing standing
   * under it (a wall continues down, a ceiling has the room under it). A light, even one that
   * reports a solid underside, is not.
   */
  private static boolean ceilingTile(IBlockAccess world, BlockPos pos, IBlockState state) {
    if (state.getBlock() instanceof AbstractBrightLight
        || state.getBlockFaceShape(world, pos, EnumFacing.DOWN) != BlockFaceShape.SOLID) {
      return false;
    }
    AxisAlignedBB box = state.getBoundingBox(world, pos);
    if (box.minY > 0 || box.minX > 0 || box.minZ > 0 || box.maxX < 1 || box.maxZ < 1) {
      return false;
    }
    BlockPos below = pos.down();
    return world.getBlockState(below).getBlockFaceShape(world, below, EnumFacing.UP)
        != BlockFaceShape.SOLID;
  }
}
