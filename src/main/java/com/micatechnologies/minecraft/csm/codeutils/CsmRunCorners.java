package com.micatechnologies.minecraft.csm.codeutils;

import java.util.function.BiPredicate;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * How a run block (a counter, desk or bench set side by side) joins its neighbours and turns
 * corners by itself (#428), the way vanilla's stairs pick an inner or outer corner from theirs.
 * The answer is a {@link CsmRunShape}, kept as a run class's one {@link #SHAPE} property.
 *
 * <p>The rules, for a block facing {@code f} (its front toward {@code f}), counting only
 * neighbours of the same kind:</p>
 * <ol>
 *   <li><b>Outer corner.</b> The block behind it faces across it (left or right): the block's
 *   front wraps round that side, unless a run facing {@code f} already stands on that side (then
 *   the run behind butts against a straight run, a T, and nothing turns).</li>
 *   <li><b>Inner corner</b>, if not outer. The block in front of it faces across it: the fronts
 *   meet in the inside of the L, and the block's own run goes on the way the front one faces,
 *   unless a run facing {@code f} stands on the other side (a T again).</li>
 *   <li><b>Joins.</b> A side neighbour is joined when it faces {@code f} too, or when it is a
 *   corner whose other run is this block. A corner is joined to its other run, and along its own
 *   run on the one side that run can go on; an end panel is drawn wherever the run stops.</li>
 *   <li><b>Never back to back.</b> A neighbour facing the opposite way is never joined, beside it
 *   or behind it, and a neighbour in front or behind on the block's own axis turns no corner: two
 *   counters back to back, or side by side facing opposite ways, stay two counters.</li>
 * </ol>
 *
 * <p>A straight piece and its neighbour always agree on whether they are joined. Two corners
 * can disagree where three or four runs each turn into the next (a pinwheel, or an S packed
 * into a square): each takes the other for its other run, and one draws a gap or an overlap,
 * as vanilla's stairs do in such layouts. Ls, Ts, Us, islands facing out and booths facing in
 * all agree.</p>
 *
 * <p>{@link #corner} and {@link #shape(EnumFacing, Corner, EnumFacing, EnumFacing, boolean,
 * boolean)} are pure functions of the neighbours' facings. {@link #shape(Runs, BlockPos)} applies
 * them to any lookup (a test's map, or the world), reading a side neighbour's own neighbours to
 * see whether it turns into this block. {@link #shape(IBlockAccess, BlockPos, Block, IProperty)}
 * reads the world, taking {@link CsmJoinFamilies#same} as "the same kind" unless given another
 * test.</p>
 *
 * @since 2026.12
 */
public final class CsmRunCorners {

  /** The shape property every cornering run class keeps (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = PropertyEnum.create("shape",
      CsmRunShape.class);

  private CsmRunCorners() {
  }

  /**
   * The corner a block turns, before its ends are known.
   *
   * @since 2026.12
   */
  public enum Corner {
    /** No corner: a straight run. */
    NONE,
    /** Outer corner wrapping round the block's left. */
    OUTER_LEFT,
    /** Outer corner wrapping round the block's right. */
    OUTER_RIGHT,
    /** Inner corner, the inside of the L at the block's front left. */
    INNER_LEFT,
    /** Inner corner, the inside of the L at the block's front right. */
    INNER_RIGHT;

    /**
     * Whether this is an outer corner.
     *
     * @return whether it is
     */
    public boolean isOuter() {
      return this == OUTER_LEFT || this == OUTER_RIGHT;
    }

    /**
     * Whether this is an inner corner.
     *
     * @return whether it is
     */
    public boolean isInner() {
      return this == INNER_LEFT || this == INNER_RIGHT;
    }
  }

  /**
   * Where the runs of one kind are: the facing of the run block at a position, or null for none.
   *
   * @since 2026.12
   */
  @FunctionalInterface
  public interface Runs {

    /**
     * The facing of the run block of this kind at {@code pos}.
     *
     * @param pos a position
     *
     * @return its facing, or null when no run block of this kind is there
     */
    @Nullable
    EnumFacing facingAt(BlockPos pos);
  }

  /**
   * The corner a block facing {@code f} turns.
   *
   * @param f     the way the block faces
   * @param front the facing of the same-kind run block in front of it, or null
   * @param back  the facing of the one behind it, or null
   * @param left  the facing of the one on its left, or null
   * @param right the facing of the one on its right, or null
   *
   * @return its corner
   *
   * @since 2026.12
   */
  public static Corner corner(EnumFacing f, @Nullable EnumFacing front, @Nullable EnumFacing back,
      @Nullable EnumFacing left, @Nullable EnumFacing right) {
    EnumFacing r = f.rotateY();
    if (back != null && back.getAxis() != f.getAxis()) {
      // The front wraps round the side the run behind faces, unless the run goes on through it.
      boolean wrapRight = back == r;
      if ((wrapRight ? right : left) != f) {
        return wrapRight ? Corner.OUTER_RIGHT : Corner.OUTER_LEFT;
      }
    }
    if (front != null && front.getAxis() != f.getAxis()) {
      // The run goes on the way the front one faces; the other side is behind that one's back.
      boolean insideRight = front == r;
      if ((insideRight ? left : right) != f) {
        return insideRight ? Corner.INNER_RIGHT : Corner.INNER_LEFT;
      }
    }
    return Corner.NONE;
  }

  /**
   * The shape of a block facing {@code f} that turns {@code corner}.
   *
   * @param f            the way the block faces
   * @param corner       the corner it turns ({@link #corner})
   * @param left         the facing of the same-kind run block on its left, or null
   * @param right        the facing of the one on its right, or null
   * @param leftTurnsIn  whether the one on its left is a corner whose other run is this block
   * @param rightTurnsIn whether the one on its right is
   *
   * @return its shape
   *
   * @since 2026.12
   */
  public static CsmRunShape shape(EnumFacing f, Corner corner, @Nullable EnumFacing left,
      @Nullable EnumFacing right, boolean leftTurnsIn, boolean rightTurnsIn) {
    boolean joinsLeft = left == f || leftTurnsIn;
    boolean joinsRight = right == f || rightTurnsIn;
    switch (corner) {
      case OUTER_LEFT:
        return joinsRight ? CsmRunShape.OUTER_LEFT : CsmRunShape.OUTER_LEFT_END;
      case OUTER_RIGHT:
        return joinsLeft ? CsmRunShape.OUTER_RIGHT : CsmRunShape.OUTER_RIGHT_END;
      case INNER_LEFT:
        return joinsLeft ? CsmRunShape.INNER_LEFT : CsmRunShape.INNER_LEFT_END;
      case INNER_RIGHT:
        return joinsRight ? CsmRunShape.INNER_RIGHT : CsmRunShape.INNER_RIGHT_END;
      default:
        if (joinsLeft) {
          return joinsRight ? CsmRunShape.STRAIGHT : CsmRunShape.END_RIGHT;
        }
        return joinsRight ? CsmRunShape.END_LEFT : CsmRunShape.SINGLE;
    }
  }

  /**
   * Whether a block facing {@code cornerFacing} that turns {@code corner} has its other run the
   * way {@code toward} from it: behind it for an outer corner, in front for an inner one.
   *
   * @param cornerFacing the way the corner block faces
   * @param corner       the corner it turns
   * @param toward       a horizontal direction from it
   *
   * @return whether its other run is that way
   *
   * @since 2026.12
   */
  public static boolean turnsToward(EnumFacing cornerFacing, Corner corner, EnumFacing toward) {
    if (corner.isOuter()) {
      return toward == cornerFacing.getOpposite();
    }
    return corner.isInner() && toward == cornerFacing;
  }

  /**
   * The corner the run block at {@code pos} turns.
   *
   * @param runs where the runs of its kind are
   * @param pos  the block
   * @param f    the way it faces
   *
   * @return its corner
   *
   * @since 2026.12
   */
  public static Corner corner(Runs runs, BlockPos pos, EnumFacing f) {
    return corner(f, runs.facingAt(pos.offset(f)), runs.facingAt(pos.offset(f.getOpposite())),
        runs.facingAt(pos.offset(f.rotateYCCW())), runs.facingAt(pos.offset(f.rotateY())));
  }

  /**
   * The shape of the run block at {@code pos}.
   *
   * @param runs where the runs of its kind are; it must name a facing at {@code pos}
   * @param pos  the block
   *
   * @return its shape, or {@link CsmRunShape#SINGLE} if {@code runs} has none there
   *
   * @since 2026.12
   */
  public static CsmRunShape shape(Runs runs, BlockPos pos) {
    EnumFacing f = runs.facingAt(pos);
    if (f == null) {
      return CsmRunShape.SINGLE;
    }
    EnumFacing l = f.rotateYCCW();
    EnumFacing r = f.rotateY();
    EnumFacing left = runs.facingAt(pos.offset(l));
    EnumFacing right = runs.facingAt(pos.offset(r));
    Corner corner = corner(f, runs.facingAt(pos.offset(f)),
        runs.facingAt(pos.offset(f.getOpposite())), left, right);
    return shape(f, corner, left, right, turnsInto(runs, pos.offset(l), left, r),
        turnsInto(runs, pos.offset(r), right, l));
  }

  /**
   * Whether the run block at {@code at}, facing {@code facing}, is a corner whose other run is
   * the way {@code back} from it. Only a block facing across the asker (toward it or away from
   * it) can be.
   */
  private static boolean turnsInto(Runs runs, BlockPos at, @Nullable EnumFacing facing,
      EnumFacing back) {
    if (facing == null || facing.getAxis() != back.getAxis()) {
      return false;
    }
    return turnsToward(facing, corner(runs, at, facing), back);
  }

  /**
   * The shape of the run block at {@code pos}, read from the world, joining blocks of the same
   * kind by {@link CsmJoinFamilies#same}: one thing in any colour or finish.
   *
   * @param world  the world
   * @param pos    the block
   * @param self   its block
   * @param facing its facing property
   *
   * @return its shape
   *
   * @since 2026.12
   */
  public static CsmRunShape shape(IBlockAccess world, BlockPos pos, Block self,
      IProperty<EnumFacing> facing) {
    return shape(world, pos, self, facing, CsmJoinFamilies::same);
  }

  /**
   * The shape of the run block at {@code pos}, read from the world.
   *
   * @param world    the world
   * @param pos      the block
   * @param self     its block
   * @param facing   its facing property, which every block of its kind has
   * @param sameKind whether a neighbouring block (second) is of the same kind as this one
   *                 (first)
   *
   * @return its shape
   *
   * @since 2026.12
   */
  public static CsmRunShape shape(IBlockAccess world, BlockPos pos, Block self,
      IProperty<EnumFacing> facing, BiPredicate<Block, Block> sameKind) {
    return shape(runs(world, self, facing, sameKind), pos);
  }

  /**
   * The runs of one kind in the world.
   *
   * @param world    the world
   * @param self     a block of the kind
   * @param facing   the facing property every block of the kind has
   * @param sameKind whether a block (second) is of the kind of {@code self} (first)
   *
   * @return a lookup of their facings
   *
   * @since 2026.12
   */
  public static Runs runs(IBlockAccess world, Block self, IProperty<EnumFacing> facing,
      BiPredicate<Block, Block> sameKind) {
    return p -> {
      IBlockState s = world.getBlockState(p);
      Block b = s.getBlock();
      if (b != self && !sameKind.test(self, b)) {
        return null;
      }
      return s.getPropertyKeys().contains(facing) ? s.getValue(facing) : null;
    };
  }
}
