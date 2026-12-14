package com.micatechnologies.minecraft.csm.furniture.residential;

import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners.Corner;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners.Runs;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import javax.annotation.Nullable;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/**
 * Core's corner rules ({@link CsmRunCorners}) for a run that other blocks stand in without being
 * of its kind: a kitchen cabinet's run goes on through the range and the dishwasher
 * ({@link IKitchenFitting}) and into a hand-placed corner base ({@link BlockKitchenCorner}); a
 * sofa's goes on into a hand-placed sofa corner ({@link BlockSofaCorner}). Such a block beside a
 * run block that carries its run on counts twice: the run block draws no end against it, and
 * when its corner is worked out that side counts as the run going on, so a block between one of
 * them and the end of a run behind it, facing across toward it, stays straight with the run
 * behind butting against it (a T) rather than wrapping an outside corner into it. Every block of
 * the kind reads its neighbours this way, the run behind included when it asks whether this
 * block turns into it, so the two agree. Only the sides count them: one in front of or behind a
 * run block turns it no corner, and none of them is asked whether it turns a corner itself.
 *
 * @since 2026.12
 */
public final class ResidentialRunCorners {

  private ResidentialRunCorners() {
  }

  /**
   * Which blocks that are not of the run's kind carry its run on.
   *
   * @since 2026.12
   */
  @FunctionalInterface
  public interface CarriesOn {

    /**
     * Whether the block at {@code at}, past {@code side} of a run block facing {@code facing}
     * (not a block of the run's kind), carries that run on.
     *
     * @param at     the neighbour
     * @param side   the way it lies from the run block
     * @param facing the way the run block faces
     *
     * @return whether the run goes on through it
     */
    boolean carriesOn(BlockPos at, EnumFacing side, EnumFacing facing);
  }

  /**
   * The shape of the run block at {@code pos}, facing {@code f}.
   *
   * @param runs   where the run blocks of its kind are, and their facings
   * @param beside which other blocks carry the run on
   * @param pos    the block
   * @param f      the way it faces
   *
   * @return its shape
   */
  public static CsmRunShape shape(Runs runs, CarriesOn beside, BlockPos pos, EnumFacing f) {
    EnumFacing l = f.rotateYCCW();
    EnumFacing r = f.rotateY();
    EnumFacing left = runs.facingAt(pos.offset(l));
    EnumFacing right = runs.facingAt(pos.offset(r));
    CsmRunShape shape = CsmRunCorners.shape(f, corner(runs, beside, pos, f), left, right,
        turnsInto(runs, beside, pos.offset(l), left, r),
        turnsInto(runs, beside, pos.offset(r), right, l));
    return joinedTo(shape, left == null && beside.carriesOn(pos.offset(l), l, f),
        right == null && beside.carriesOn(pos.offset(r), r, f));
  }

  /**
   * The corner the run block at {@code at}, facing {@code g}, turns, a block beside it that
   * carries its run on counted as its run going on that side.
   */
  private static Corner corner(Runs runs, CarriesOn beside, BlockPos at, EnumFacing g) {
    return CsmRunCorners.corner(g, runs.facingAt(at.offset(g)),
        runs.facingAt(at.offset(g.getOpposite())), besideFacing(runs, beside, at, g, g.rotateYCCW()),
        besideFacing(runs, beside, at, g, g.rotateY()));
  }

  /**
   * The facing of the run block past {@code side} of the one at {@code at} facing {@code g};
   * failing one, {@code g} if the block there carries the run on, else null.
   */
  @Nullable
  private static EnumFacing besideFacing(Runs runs, CarriesOn beside, BlockPos at, EnumFacing g,
      EnumFacing side) {
    EnumFacing facing = runs.facingAt(at.offset(side));
    if (facing != null) {
      return facing;
    }
    return beside.carriesOn(at.offset(side), side, g) ? g : null;
  }

  /**
   * Whether the run block at {@code at}, facing {@code facing}, is a corner whose other run is
   * the way {@code back} from it.
   */
  private static boolean turnsInto(Runs runs, CarriesOn beside, BlockPos at,
      @Nullable EnumFacing facing, EnumFacing back) {
    if (facing == null || facing.getAxis() != back.getAxis()) {
      return false;
    }
    return CsmRunCorners.turnsToward(facing, corner(runs, beside, at, facing), back);
  }

  /**
   * {@code shape} with its run joined on the left, the right or both where it would have ended
   * there.
   *
   * @param shape the shape among its kind
   * @param left  whether the run goes on to the left
   * @param right whether it goes on to the right
   *
   * @return the shape
   */
  public static CsmRunShape joinedTo(CsmRunShape shape, boolean left, boolean right) {
    CsmRunShape s = shape;
    if (left && s.endsLeft()) {
      switch (s) {
        case SINGLE:
          s = CsmRunShape.END_RIGHT;
          break;
        case END_LEFT:
          s = CsmRunShape.STRAIGHT;
          break;
        case OUTER_RIGHT_END:
          s = CsmRunShape.OUTER_RIGHT;
          break;
        default:
          s = CsmRunShape.INNER_LEFT;
          break;
      }
    }
    if (right && s.endsRight()) {
      switch (s) {
        case SINGLE:
          s = CsmRunShape.END_LEFT;
          break;
        case END_RIGHT:
          s = CsmRunShape.STRAIGHT;
          break;
        case OUTER_LEFT_END:
          s = CsmRunShape.OUTER_LEFT;
          break;
        default:
          s = CsmRunShape.INNER_RIGHT;
          break;
      }
    }
    return s;
  }
}
