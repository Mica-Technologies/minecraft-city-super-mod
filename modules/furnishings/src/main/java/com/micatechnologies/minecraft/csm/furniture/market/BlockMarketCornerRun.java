package com.micatechnologies.minecraft.csm.furniture.market;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.codeutils.ICsmSound;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A store fixture that joins its group into a run and turns L and T corners by itself, as stairs
 * do (#428): the coffee bar and cup counter, the bread racks, the pastry cases, the bulk bins, the
 * seasonal and folded clothes tables, and the pharmacy shelf wall and tobacco cases along a wall.
 * Its one {@link #SHAPE} property (actual state, never stored) takes the place of the run's left
 * and right joins and says whether it is a straight piece, where its run stops, and which corner
 * it turns, wrapping round the outside of an L or meeting the other run inside one
 * ({@link CsmRunCorners}). Two fixtures back to back, or side by side facing opposite ways, stay
 * two runs.
 *
 * <p>It joins any fixture of its group ({@link #sameKind}), as {@link BlockMarketRun} does: a
 * coffee bar and a cup counter are one station, a bread rack in oak and one in walnut one rack.
 * The groups that stay straight (the checkout lane, the produce stands, the clothes rail, the
 * outdoor merchandisers, the cart corral) keep {@link BlockMarketRun}. Only the facing is stored,
 * as it was when these fixtures joined only left and right, so a world saved then loads unchanged
 * and works its shapes out from its neighbours.</p>
 *
 * <p>A straight piece keeps the fixture's box. A corner's box covers both runs of the L: the
 * fixture's own depth along its front and the other run's along its side, its height unchanged,
 * so a wall-hung shelf's outside corner stays a short corner piece and a counter's fills the
 * block.</p>
 *
 * @since 2026.12
 */
public class BlockMarketCornerRun extends BlockMarketRun {

  /** The fixture's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /**
   * Constructs a fixture that joins its group and turns corners.
   *
   * @param registryName its registry name, ending in its finish or variant
   * @param box          its box facing north, in sixteenths
   * @param group        the run it joins: fixtures of the same group
   * @param slots        how many slots it holds, a multiple of nine, or zero for none
   * @param openSound    the sound of opening it, or null
   * @param closeSound   the sound of closing it, or null
   * @param clickSound   what it plays on right-click when it holds nothing, or null
   * @param clickPitch   the pitch it plays it at
   * @param layer        the render layer
   */
  public BlockMarketCornerRun(String registryName, int[] box, String group, int slots,
      @Nullable ICsmSound openSound, @Nullable ICsmSound closeSound,
      @Nullable ICsmSound clickSound, float clickPitch, BlockRenderLayer layer) {
    super(registryName, box, group, slots, openSound, closeSound, clickSound, clickPitch, layer);
  }

  /**
   * Constructs a fixture that joins its group, turns corners and does nothing when clicked.
   *
   * @param registryName its registry name, ending in its finish or variant
   * @param box          its box facing north, in sixteenths
   * @param group        the run it joins
   * @param layer        the render layer
   */
  public BlockMarketCornerRun(String registryName, int[] box, String group,
      BlockRenderLayer layer) {
    super(registryName, box, group, layer);
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  @Override
  protected IBlockState joinRun(IBlockState s, IBlockAccess world, BlockPos pos) {
    return s.withProperty(SHAPE, CsmRunCorners.shape(world, pos, this, FACING,
        BlockMarketCornerRun::sameKind));
  }

  /**
   * Whether two blocks are one run: cornering fixtures of the same group.
   *
   * @param self  the fixture asking
   * @param other its neighbour
   *
   * @return whether they join
   *
   * @since 2026.12
   */
  public static boolean sameKind(Block self, @Nullable Block other) {
    return self instanceof BlockMarketCornerRun && other instanceof BlockMarketCornerRun
        && ((BlockMarketCornerRun) self).getGroup()
        .equals(((BlockMarketCornerRun) other).getGroup());
  }

  /**
   * A straight piece keeps the fixture's box; a corner covers both runs of its L, each at the
   * fixture's depth. The state is the actual one, turned to the block's facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    AxisAlignedBB box = super.getBlockBoundingBox(state, source, pos);
    if (!state.getPropertyKeys().contains(SHAPE)) {
      return box;
    }
    return cornerBox(box, state.getValue(SHAPE));
  }

  /**
   * The box of a fixture of {@code shape} whose straight box, facing north, is {@code box}: the
   * box itself on a straight piece, and on a corner the box round the fixture's own run and the
   * other run of the L, which runs through the corner at the same depth turned a quarter.
   *
   * @param box   the straight box facing north, in blocks
   * @param shape the shape
   *
   * @return its box facing north, in blocks
   *
   * @since 2026.12
   */
  static AxisAlignedBB cornerBox(AxisAlignedBB box, CsmRunShape shape) {
    if (shape.isStraight()) {
      return box;
    }
    double front = box.minZ;
    double back = box.maxZ;
    double x0;
    double x1;
    double z0;
    double z1;
    if (shape.isOuter()) {
      // The other run behind, its front along the block's right side (left when mirrored).
      x0 = 0;
      x1 = 1 - front;
      z0 = front;
      z1 = 1;
    } else {
      // The other run in front, its back along the block's left side (right when mirrored).
      x0 = 1 - back;
      x1 = 1;
      z0 = 0;
      z1 = back;
    }
    boolean turnsRight = shape == CsmRunShape.OUTER_RIGHT || shape == CsmRunShape.OUTER_RIGHT_END
        || shape == CsmRunShape.INNER_RIGHT || shape == CsmRunShape.INNER_RIGHT_END;
    if (!turnsRight) {
      double m = x0;
      x0 = 1 - x1;
      x1 = 1 - m;
    }
    return new AxisAlignedBB(x0, box.minY, z0, x1, box.maxY, z1);
  }
}
