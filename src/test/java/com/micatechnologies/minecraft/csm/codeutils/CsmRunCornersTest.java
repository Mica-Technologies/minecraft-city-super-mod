package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners.Corner;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * Runs that join along the run and turn L and T corners by themselves, never back to back
 * (#428). North is -z and east +x, as in the game; left and right are the block's own, seen
 * from behind it looking out of its front (a block facing north has its left to the west).
 */
class CsmRunCornersTest {

  private static final EnumFacing[] HORIZONTALS = EnumFacing.HORIZONTALS;
  /** Every neighbour a block can have: none, or a run facing one of four ways. */
  private static final EnumFacing[] OPTIONS = {null, EnumFacing.NORTH, EnumFacing.EAST,
      EnumFacing.SOUTH, EnumFacing.WEST};

  private static final EnumFacing N = EnumFacing.NORTH;
  private static final EnumFacing E = EnumFacing.EAST;
  private static final EnumFacing S = EnumFacing.SOUTH;
  private static final EnumFacing W = EnumFacing.WEST;

  // ---------------------------------------------------------------------------------------------
  // The pure functions, over every input
  // ---------------------------------------------------------------------------------------------

  @Nullable
  private static EnumFacing turn(@Nullable EnumFacing f) {
    return f == null ? null : f.rotateY();
  }

  /** Reflected in the plane through the block along {@code axis}'s facing: left and right swap. */
  @Nullable
  private static EnumFacing mirror(@Nullable EnumFacing f, EnumFacing facing) {
    if (f == null || f.getAxis() == facing.getAxis()) {
      return f;
    }
    return f.getOpposite();
  }

  @Test
  void turningEverythingAQuarterTurnKeepsTheShape() {
    for (EnumFacing f : HORIZONTALS) {
      for (EnumFacing front : OPTIONS) {
        for (EnumFacing back : OPTIONS) {
          for (EnumFacing left : OPTIONS) {
            for (EnumFacing right : OPTIONS) {
              for (int bits = 0; bits < 4; bits++) {
                boolean lt = (bits & 1) != 0;
                boolean rt = (bits & 2) != 0;
                Corner c = CsmRunCorners.corner(f, front, back, left, right);
                Corner ct = CsmRunCorners.corner(turn(f), turn(front), turn(back), turn(left),
                    turn(right));
                assertEquals(c, ct);
                assertEquals(CsmRunCorners.shape(f, c, left, right, lt, rt),
                    CsmRunCorners.shape(turn(f), ct, turn(left), turn(right), lt, rt));
              }
            }
          }
        }
      }
    }
  }

  @Test
  void aMirroredLayoutGivesTheMirroredShape() {
    for (EnumFacing f : HORIZONTALS) {
      for (EnumFacing front : OPTIONS) {
        for (EnumFacing back : OPTIONS) {
          for (EnumFacing left : OPTIONS) {
            for (EnumFacing right : OPTIONS) {
              for (int bits = 0; bits < 4; bits++) {
                boolean lt = (bits & 1) != 0;
                boolean rt = (bits & 2) != 0;
                CsmRunShape shape = CsmRunCorners.shape(f,
                    CsmRunCorners.corner(f, front, back, left, right), left, right, lt, rt);
                // In the mirror the left neighbour is on the right, and faces the mirrored way.
                EnumFacing ml = mirror(right, f);
                EnumFacing mr = mirror(left, f);
                CsmRunShape mirrored = CsmRunCorners.shape(f,
                    CsmRunCorners.corner(f, mirror(front, f), mirror(back, f), ml, mr), ml, mr,
                    rt, lt);
                assertEquals(shape.mirrored(), mirrored,
                    f + " front=" + front + " back=" + back + " left=" + left + " right=" + right);
              }
            }
          }
        }
      }
    }
  }

  @Test
  void neverJoinsOrTurnsOnANeighbourFacingTheOtherWay() {
    for (EnumFacing f : HORIZONTALS) {
      EnumFacing away = f.getOpposite();
      for (EnumFacing front : OPTIONS) {
        for (EnumFacing back : OPTIONS) {
          for (EnumFacing left : OPTIONS) {
            for (EnumFacing right : OPTIONS) {
              // Turning a neighbour to face the other way of this block is the same as removing it
              EnumFacing fr = front == away ? null : front;
              EnumFacing bk = back == away ? null : back;
              EnumFacing lf = left == away ? null : left;
              EnumFacing rg = right == away ? null : right;
              Corner c = CsmRunCorners.corner(f, front, back, left, right);
              assertEquals(CsmRunCorners.corner(f, fr, bk, lf, rg), c);
              assertEquals(CsmRunCorners.shape(f, c, lf, rg, false, false),
                  CsmRunCorners.shape(f, c, left, right, false, false));
            }
          }
        }
      }
    }
  }

  @Test
  void aRunInFrontOrBehindOnTheSameAxisTurnsNoCorner() {
    for (EnumFacing f : HORIZONTALS) {
      for (EnumFacing along : new EnumFacing[]{f, f.getOpposite()}) {
        for (EnumFacing left : OPTIONS) {
          for (EnumFacing right : OPTIONS) {
            assertEquals(Corner.NONE, CsmRunCorners.corner(f, along, along, left, right));
            assertEquals(Corner.NONE, CsmRunCorners.corner(f, null, along, left, right));
            assertEquals(Corner.NONE, CsmRunCorners.corner(f, along, null, left, right));
          }
        }
      }
    }
  }

  @Test
  void theOuterCornerWinsWhenBothCouldTurn() {
    assertEquals(Corner.OUTER_RIGHT, CsmRunCorners.corner(N, E, E, null, null));
    assertEquals(Corner.OUTER_LEFT, CsmRunCorners.corner(N, E, W, null, null));
  }

  @Test
  void aStraightRunThroughTheWrapSideMakesATee() {
    // Behind faces right, but the run goes on to the right: a T, nothing turns.
    assertEquals(Corner.NONE, CsmRunCorners.corner(N, null, E, null, N));
    // In front faces right, but the run goes on to the left, past the front one's back.
    assertEquals(Corner.NONE, CsmRunCorners.corner(N, E, null, N, null));
    // A run on the other side does not stop either.
    assertEquals(Corner.OUTER_RIGHT, CsmRunCorners.corner(N, null, E, N, null));
    assertEquals(Corner.INNER_RIGHT, CsmRunCorners.corner(N, E, null, null, N));
  }

  @Test
  void shapesEndWhereTheRunStops() {
    for (EnumFacing f : HORIZONTALS) {
      for (CsmRunShape s : CsmRunShape.values()) {
        boolean joinsLeft = s.joins(f, f.rotateYCCW());
        boolean joinsRight = s.joins(f, f.rotateY());
        if (s == CsmRunShape.OUTER_LEFT || s == CsmRunShape.OUTER_LEFT_END) {
          // The left is the wrapped front: neither joined nor ended.
          assertEquals(false, joinsLeft);
          assertEquals(false, s.endsLeft());
          assertEquals(!joinsRight, s.endsRight(), s.name());
        } else if (s == CsmRunShape.OUTER_RIGHT || s == CsmRunShape.OUTER_RIGHT_END) {
          assertEquals(false, joinsRight);
          assertEquals(false, s.endsRight());
          assertEquals(!joinsLeft, s.endsLeft(), s.name());
        } else if (s == CsmRunShape.INNER_RIGHT || s == CsmRunShape.INNER_RIGHT_END) {
          // The left is behind the run in front: closed, never an end.
          assertEquals(false, joinsLeft);
          assertEquals(false, s.endsLeft());
          assertEquals(!joinsRight, s.endsRight(), s.name());
        } else if (s == CsmRunShape.INNER_LEFT || s == CsmRunShape.INNER_LEFT_END) {
          assertEquals(false, joinsRight);
          assertEquals(false, s.endsRight());
          assertEquals(!joinsLeft, s.endsLeft(), s.name());
        } else {
          assertEquals(!joinsLeft, s.endsLeft(), s.name());
          assertEquals(!joinsRight, s.endsRight(), s.name());
        }
        assertEquals(s.isOuter(), s.joins(f, f.getOpposite()), s.name());
        assertEquals(s.isInner(), s.joins(f, f), s.name());
        assertEquals(s, s.mirrored().mirrored());
      }
    }
  }

  @Test
  void theShapeNamesAreTheBlockstateValues() {
    assertEquals("outer_left_end", CsmRunShape.OUTER_LEFT_END.getName());
    assertEquals("shape", CsmRunCorners.SHAPE.getName());
    assertEquals(12, CsmRunCorners.SHAPE.getAllowedValues().size());
  }

  // ---------------------------------------------------------------------------------------------
  // Layouts, as they are placed
  // ---------------------------------------------------------------------------------------------

  /** A layout of runs of one kind. */
  private static final class Layout {

    private final Map<BlockPos, EnumFacing> runs = new HashMap<>();

    Layout put(int x, int z, EnumFacing f) {
      runs.put(new BlockPos(x, 0, z), f);
      return this;
    }

    CsmRunShape at(int x, int z) {
      return CsmRunCorners.shape(runs::get, new BlockPos(x, 0, z));
    }
  }

  @Test
  void aLoneBlockAndAStraightRun() {
    assertEquals(CsmRunShape.SINGLE, new Layout().put(0, 0, N).at(0, 0));
    Layout row = new Layout().put(-1, 0, N).put(0, 0, N).put(1, 0, N);
    // Facing north, the left is the west.
    assertEquals(CsmRunShape.END_LEFT, row.at(-1, 0));
    assertEquals(CsmRunShape.STRAIGHT, row.at(0, 0));
    assertEquals(CsmRunShape.END_RIGHT, row.at(1, 0));
  }

  @Test
  void anOuterLTurningRight() {
    // A row facing north, and a run behind its east end facing east: the front wraps the NE.
    Layout l = new Layout().put(-1, 0, N).put(0, 0, N).put(0, 1, E).put(0, 2, E);
    assertEquals(CsmRunShape.END_LEFT, l.at(-1, 0));
    assertEquals(CsmRunShape.OUTER_RIGHT, l.at(0, 0));
    // Facing east, the left is the north, where the corner is.
    assertEquals(CsmRunShape.STRAIGHT, l.at(0, 1));
    assertEquals(CsmRunShape.END_RIGHT, l.at(0, 2));
  }

  @Test
  void anOuterLTurningLeft() {
    Layout l = new Layout().put(1, 0, N).put(0, 0, N).put(0, 1, W).put(0, 2, W);
    assertEquals(CsmRunShape.END_RIGHT, l.at(1, 0));
    assertEquals(CsmRunShape.OUTER_LEFT, l.at(0, 0));
    assertEquals(CsmRunShape.STRAIGHT, l.at(0, 1));
    assertEquals(CsmRunShape.END_LEFT, l.at(0, 2));
  }

  @Test
  void anInnerLBothWays() {
    // A row facing north, and a run in front of its west end facing east: the inside is NE.
    Layout right = new Layout().put(0, 0, N).put(1, 0, N).put(0, -1, E).put(0, -2, E);
    assertEquals(CsmRunShape.INNER_RIGHT, right.at(0, 0));
    assertEquals(CsmRunShape.END_RIGHT, right.at(1, 0));
    assertEquals(CsmRunShape.STRAIGHT, right.at(0, -1));
    assertEquals(CsmRunShape.END_LEFT, right.at(0, -2));

    Layout left = new Layout().put(0, 0, N).put(-1, 0, N).put(0, -1, W).put(0, -2, W);
    assertEquals(CsmRunShape.INNER_LEFT, left.at(0, 0));
    assertEquals(CsmRunShape.END_LEFT, left.at(-1, 0));
    assertEquals(CsmRunShape.STRAIGHT, left.at(0, -1));
    assertEquals(CsmRunShape.END_RIGHT, left.at(0, -2));
  }

  @Test
  void aShortLEndsAtTheCorner() {
    Layout outer = new Layout().put(0, 0, N).put(0, 1, E);
    assertEquals(CsmRunShape.OUTER_RIGHT_END, outer.at(0, 0));
    assertEquals(CsmRunShape.END_RIGHT, outer.at(0, 1));
    Layout inner = new Layout().put(0, 0, N).put(0, -1, E);
    assertEquals(CsmRunShape.INNER_RIGHT_END, inner.at(0, 0));
    assertEquals(CsmRunShape.END_LEFT, inner.at(0, -1));
  }

  @Test
  void aTeeKeepsItsRowStraightAndEndsTheStemAgainstIt() {
    // A row facing north with a stem behind its middle, facing east.
    Layout t = new Layout().put(-1, 0, N).put(0, 0, N).put(1, 0, N).put(0, 1, E).put(0, 2, E);
    assertEquals(CsmRunShape.STRAIGHT, t.at(0, 0));
    assertEquals(CsmRunShape.END_LEFT, t.at(0, 1));
    assertEquals(CsmRunShape.END_RIGHT, t.at(0, 2));
    // And with the stem in front.
    Layout front = new Layout().put(-1, 0, N).put(0, 0, N).put(1, 0, N).put(0, -1, E);
    assertEquals(CsmRunShape.STRAIGHT, front.at(0, 0));
    assertEquals(CsmRunShape.SINGLE, front.at(0, -1));
  }

  @Test
  void aUTurnsBothCorners() {
    // Outer: a row facing north, runs behind both ends facing out.
    Layout outer = new Layout().put(0, 0, N).put(1, 0, N).put(2, 0, N)
        .put(0, 1, W).put(0, 2, W).put(2, 1, E).put(2, 2, E);
    assertEquals(CsmRunShape.OUTER_LEFT, outer.at(0, 0));
    assertEquals(CsmRunShape.STRAIGHT, outer.at(1, 0));
    assertEquals(CsmRunShape.OUTER_RIGHT, outer.at(2, 0));
    assertEquals(CsmRunShape.STRAIGHT, outer.at(0, 1));
    assertEquals(CsmRunShape.STRAIGHT, outer.at(2, 1));
    // Inner: a row facing north, runs in front of both ends facing in.
    Layout inner = new Layout().put(0, 0, N).put(1, 0, N).put(2, 0, N)
        .put(0, -1, E).put(0, -2, E).put(2, -1, W).put(2, -2, W);
    assertEquals(CsmRunShape.INNER_RIGHT, inner.at(0, 0));
    assertEquals(CsmRunShape.STRAIGHT, inner.at(1, 0));
    assertEquals(CsmRunShape.INNER_LEFT, inner.at(2, 0));
    assertEquals(CsmRunShape.STRAIGHT, inner.at(0, -1));
    assertEquals(CsmRunShape.STRAIGHT, inner.at(2, -1));
  }

  @Test
  void backToBackRunsStayApart() {
    Layout b = new Layout().put(0, 0, N).put(1, 0, N).put(0, 1, S).put(1, 1, S);
    assertEquals(CsmRunShape.END_LEFT, b.at(0, 0));
    assertEquals(CsmRunShape.END_RIGHT, b.at(1, 0));
    // Facing south, the left is the east.
    assertEquals(CsmRunShape.END_RIGHT, b.at(0, 1));
    assertEquals(CsmRunShape.END_LEFT, b.at(1, 1));
    // Side by side facing opposite ways.
    Layout side = new Layout().put(0, 0, N).put(1, 0, S);
    assertEquals(CsmRunShape.SINGLE, side.at(0, 0));
    assertEquals(CsmRunShape.SINGLE, side.at(1, 0));
    // Front to front.
    Layout facing = new Layout().put(0, 0, N).put(0, -1, S);
    assertEquals(CsmRunShape.SINGLE, facing.at(0, 0));
    assertEquals(CsmRunShape.SINGLE, facing.at(0, -1));
  }

  @Test
  void aRunOfAnotherKindIsNotThere() {
    // The lookup only names runs of the asker's kind; anything else reads as no block.
    assertEquals(CsmRunShape.SINGLE, CsmRunCorners.shape(p -> null, BlockPos.ORIGIN));
  }

  // ---------------------------------------------------------------------------------------------
  // Every small layout: a join is seen from both sides
  // ---------------------------------------------------------------------------------------------

  /** The cell sets every layout of which is tried: a 2x2 square, a line of three, an L of three. */
  private static final int[][][] CELL_SETS = {
      {{0, 0}, {1, 0}, {0, 1}, {1, 1}},
      {{0, 0}, {1, 0}, {2, 0}},
      {{0, 0}, {0, 1}, {0, 2}},
      {{0, 0}, {1, 0}, {0, 1}},
      {{0, 0}, {1, 0}, {1, 1}},
      {{0, 0}, {0, 1}, {1, 1}},
      {{1, 0}, {0, 1}, {1, 1}},
  };

  /**
   * Every join in every small layout is seen from both sides, except between two corners that
   * each take the other for their other run: three or four runs turned into one another, a
   * pinwheel, where (as with vanilla's stairs) one of them draws a gap or an overlap. A
   * straight piece is always joined both ways.
   */
  @Test
  void everyJoinInEverySmallLayoutIsMutual() {
    int layouts = 0;
    int pinwheels = 0;
    List<String> failures = new ArrayList<>();
    for (int[][] cells : CELL_SETS) {
      int n = cells.length;
      int total = (int) Math.pow(OPTIONS.length, n);
      for (int code = 0; code < total; code++) {
        Layout l = new Layout();
        int c = code;
        for (int[] cell : cells) {
          EnumFacing f = OPTIONS[c % OPTIONS.length];
          c /= OPTIONS.length;
          if (f != null) {
            l.put(cell[0], cell[1], f);
          }
        }
        layouts++;
        boolean pinwheel = false;
        for (Map.Entry<BlockPos, EnumFacing> a : l.runs.entrySet()) {
          CsmRunShape sa = CsmRunCorners.shape(l.runs::get, a.getKey());
          for (EnumFacing side : HORIZONTALS) {
            BlockPos bp = a.getKey().offset(side);
            EnumFacing fb = l.runs.get(bp);
            if (fb == null) {
              assertEquals(false, sa.joins(a.getValue(), side), "joins nothing at " + bp);
              continue;
            }
            CsmRunShape sb = CsmRunCorners.shape(l.runs::get, bp);
            if (sa.joins(a.getValue(), side) != sb.joins(fb, side.getOpposite())) {
              if (sa.isStraight() || sb.isStraight()) {
                failures.add(l.runs + ": " + a.getKey() + " " + sa + " / " + bp + " " + sb);
              } else {
                pinwheel = true;
              }
            }
          }
        }
        if (pinwheel) {
          pinwheels++;
        }
      }
    }
    assertTrue(layouts > 1000);
    // Rare: fewer than one small layout in six has a pair of corners at odds.
    assertTrue(pinwheels < layouts / 6, "pinwheels " + pinwheels + " of " + layouts);
    assertEquals(new ArrayList<String>(), failures);
  }

  /** Asserts every join in {@code l} is seen from both sides. */
  private static void assertMutual(Layout l) {
    for (Map.Entry<BlockPos, EnumFacing> a : l.runs.entrySet()) {
      CsmRunShape sa = CsmRunCorners.shape(l.runs::get, a.getKey());
      for (EnumFacing side : HORIZONTALS) {
        BlockPos bp = a.getKey().offset(side);
        EnumFacing fb = l.runs.get(bp);
        boolean back = fb != null
            && CsmRunCorners.shape(l.runs::get, bp).joins(fb, side.getOpposite());
        assertEquals(back, sa.joins(a.getValue(), side), a.getKey() + " " + sa + " to " + side);
      }
    }
  }

  @Test
  void theEverydayLayoutsJoinBothWays() {
    // Ls both ways, short Ls, a T, Us both ways, back to back.
    assertMutual(new Layout().put(-1, 0, N).put(0, 0, N).put(0, 1, E).put(0, 2, E));
    assertMutual(new Layout().put(1, 0, N).put(0, 0, N).put(0, 1, W).put(0, 2, W));
    assertMutual(new Layout().put(0, 0, N).put(1, 0, N).put(0, -1, E).put(0, -2, E));
    assertMutual(new Layout().put(0, 0, N).put(0, 1, E));
    assertMutual(new Layout().put(0, 0, N).put(0, -1, E));
    assertMutual(new Layout().put(-1, 0, N).put(0, 0, N).put(1, 0, N).put(0, 1, E));
    assertMutual(new Layout().put(0, 0, N).put(1, 0, N).put(2, 0, N)
        .put(0, 1, W).put(0, 2, W).put(2, 1, E).put(2, 2, E));
    assertMutual(new Layout().put(0, 0, N).put(1, 0, N).put(2, 0, N)
        .put(0, -1, E).put(0, -2, E).put(2, -1, W).put(2, -2, W));
    assertMutual(new Layout().put(0, 0, N).put(1, 0, N).put(0, 1, S).put(1, 1, S));
  }

  @Test
  void aSquareIslandFacingOutTurnsFourOuterCorners() {
    Layout island = new Layout().put(0, 0, N).put(1, 0, E).put(1, 1, S).put(0, 1, W);
    for (BlockPos p : island.runs.keySet()) {
      assertEquals(CsmRunShape.OUTER_LEFT, CsmRunCorners.shape(island.runs::get, p));
    }
    assertMutual(island);
    // And a bigger one: a 3 x 3 ring facing out, its sides straight.
    Layout ring = new Layout().put(0, 0, N).put(1, 0, N).put(2, 0, E).put(2, 1, E)
        .put(2, 2, S).put(1, 2, S).put(0, 2, W).put(0, 1, W);
    assertEquals(CsmRunShape.OUTER_LEFT, ring.at(0, 0));
    assertEquals(CsmRunShape.STRAIGHT, ring.at(1, 0));
    assertEquals(CsmRunShape.OUTER_LEFT, ring.at(2, 0));
    assertEquals(CsmRunShape.STRAIGHT, ring.at(2, 1));
    assertMutual(ring);
  }

  @Test
  void aSquareBoothFacingInTurnsFourInnerCorners() {
    Layout booth = new Layout().put(0, 0, S).put(1, 0, W).put(1, 1, N).put(0, 1, E);
    for (BlockPos p : booth.runs.keySet()) {
      assertEquals(CsmRunShape.INNER_LEFT, CsmRunCorners.shape(booth.runs::get, p));
    }
    assertMutual(booth);
  }
}
