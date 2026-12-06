package com.micatechnologies.minecraft.csm.trafficsigns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.DirectionEight;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * Tests the rule that decides which sign of a facing-opposite pair moves into the other's block.
 *
 * <p>The back-to-back model draws the plate a block behind the sign, on the far side of the
 * partner's post, so the pair only looks right when exactly one of the two takes it. Anything
 * that lets both of them take it puts each sign behind the other with its art pointing inward,
 * which is what a pair hung in the air used to do.</p>
 */
class SignBackToBackRuleTest {

  /** The four facings a sign can be back-to-back in; the diagonals never are. */
  private static final DirectionEight[] SQUARE_ON =
      {DirectionEight.N, DirectionEight.E, DirectionEight.S, DirectionEight.W};

  /**
   * Asks the rule for both signs of a pair and returns how many of them move.
   *
   * @param facing          the facing of the first sign; the partner faces the opposite way
   * @param supportedHere   whether the first sign has support below
   * @param supportedBehind whether the partner has support below
   *
   * @return the number of signs of the pair that take the back-to-back shift
   */
  private static int shiftersInPair(DirectionEight facing, boolean supportedHere,
      boolean supportedBehind) {
    boolean here =
        AbstractBlockSign.shouldBackToBack(facing, true, supportedHere, supportedBehind);
    boolean there = AbstractBlockSign.shouldBackToBack(facing.getOpposite(), true, supportedBehind,
        supportedHere);
    return (here ? 1 : 0) + (there ? 1 : 0);
  }

  @Test
  void theUnsupportedSignOfAPairIsTheOneThatMoves() {
    for (DirectionEight facing : SQUARE_ON) {
      assertTrue(AbstractBlockSign.shouldBackToBack(facing, true, false, true),
          facing + " hanging in front of a posted sign should move");
      assertFalse(AbstractBlockSign.shouldBackToBack(facing, true, true, false),
          facing + " standing on its own post should stay put");
    }
  }

  @Test
  void exactlyOneOfAnUnsupportedPairMoves() {
    for (DirectionEight facing : SQUARE_ON) {
      assertEquals(1, shiftersInPair(facing, false, false),
          "a pair of " + facing + "/" + facing.getOpposite()
              + " signs with nothing under either of them");
    }
  }

  @Test
  void exactlyOneMovesWheneverThePairCanBeBackToBackAtAll() {
    for (DirectionEight facing : SQUARE_ON) {
      assertEquals(1, shiftersInPair(facing, false, true), facing + " unsupported, partner posted");
      assertEquals(1, shiftersInPair(facing, true, false), facing + " posted, partner unsupported");
      assertEquals(0, shiftersInPair(facing, true, true), facing + " both posted");
    }
  }

  @Test
  void theTieBreakGivesTheSameAnswerFromEitherSide() {
    // The two blocks never see each other's shift, so the rule has to be a property of the pair
    // and not of whichever one the renderer reaches first.
    for (DirectionEight facing : SQUARE_ON) {
      assertTrue(
          AbstractBlockSign.isDesignatedShifter(facing)
              != AbstractBlockSign.isDesignatedShifter(facing.getOpposite()),
          facing + " and its opposite must not both be the designated shifter");
    }
  }

  @Test
  void aSignWithNoPartnerBehindItNeverMoves() {
    for (DirectionEight facing : DirectionEight.values()) {
      assertFalse(AbstractBlockSign.shouldBackToBack(facing, false, false, false),
          facing + " alone");
      assertFalse(AbstractBlockSign.shouldBackToBack(facing, false, false, true),
          facing + " alone, over nothing");
    }
  }

  @Test
  void aDiagonalSignNeverMoves() {
    for (DirectionEight facing : DirectionEight.values()) {
      if (!facing.isDiagonal()) {
        continue;
      }
      assertFalse(AbstractBlockSign.shouldBackToBack(facing, true, false, false),
          facing + " is diagonal: its partner is not square behind it");
      assertFalse(AbstractBlockSign.shouldBackToBack(facing, true, false, true), facing.toString());
    }
  }

  // region: stacked pairs (#394)

  /** A few blocks: signs by position, and the non-sign blocks a post stands on. */
  private static final class FakeStack implements AbstractBlockSign.SignStackView {

    private final Map<BlockPos, DirectionEight> signs = new HashMap<>();
    private final Set<BlockPos> supports = new HashSet<>();

    @Override
    public DirectionEight signFacing(BlockPos pos) {
      return signs.get(pos);
    }

    @Override
    public boolean isPostSupport(BlockPos pos) {
      return supports.contains(pos);
    }
  }

  /**
   * Two columns of {@code height} signs back to back: the front column facing {@code facing} at
   * x = z = 0 from y = 1, the rear column one block behind it facing the other way, each standing
   * on a post (a non-sign support at y = 0) when asked to.
   */
  private static FakeStack pairOfColumns(DirectionEight facing, int height, boolean frontPosted,
      boolean rearPosted) {
    FakeStack stack = new FakeStack();
    BlockPos rear = rearOf(facing);
    for (int y = 1; y <= height; y++) {
      stack.signs.put(new BlockPos(0, y, 0), facing);
      stack.signs.put(rear.up(y), facing.getOpposite());
    }
    if (frontPosted) {
      stack.supports.add(BlockPos.ORIGIN);
    }
    if (rearPosted) {
      stack.supports.add(rear);
    }
    return stack;
  }

  private static BlockPos rearOf(DirectionEight facing) {
    DirectionEight back = facing.getOpposite();
    return new BlockPos(back.getOffsetX(), 0, back.getOffsetZ());
  }

  @Test
  void aColumnHungOnThePostedOnesBackMovesEverySign() {
    // The reported case: two signs stacked on a post, two more hung on their backs. The lower hung
    // one moved its plate behind the post and dropped its own; the upper one stood on it, counted
    // as supported, and stayed a block behind on a stub of post.
    for (DirectionEight facing : SQUARE_ON) {
      for (int height = 1; height <= 4; height++) {
        FakeStack stack = pairOfColumns(facing, height, true, false);
        BlockPos rear = rearOf(facing);
        for (int y = 1; y <= height; y++) {
          assertFalse(AbstractBlockSign.isBackToBack(stack, new BlockPos(0, y, 0)),
              facing + " posted column, level " + y + " of " + height + ": stays");
          assertTrue(AbstractBlockSign.isBackToBack(stack, rear.up(y)),
              facing + " hung column, level " + y + " of " + height + ": moves");
        }
      }
    }
  }

  @Test
  void everyLevelOfAStackedPairMovesExactlyOneSign() {
    for (DirectionEight facing : SQUARE_ON) {
      for (int height = 1; height <= 4; height++) {
        for (int k = 0; k < 4; k++) {
          boolean frontPosted = (k & 1) != 0;
          boolean rearPosted = (k & 2) != 0;
          FakeStack stack = pairOfColumns(facing, height, frontPosted, rearPosted);
          BlockPos rear = rearOf(facing);
          // Which column moves: the hung one if only one is posted, the tie-break's if neither.
          boolean frontMoves = !frontPosted && (rearPosted
              || AbstractBlockSign.isDesignatedShifter(facing));
          boolean rearMoves = !rearPosted && (frontPosted
              || AbstractBlockSign.isDesignatedShifter(facing.getOpposite()));
          for (int y = 1; y <= height; y++) {
            String what = facing + " height " + height + " front posted " + frontPosted
                + " rear posted " + rearPosted + " level " + y;
            assertEquals(frontMoves, AbstractBlockSign.isBackToBack(stack, new BlockPos(0, y, 0)),
                what + " (front)");
            assertEquals(rearMoves, AbstractBlockSign.isBackToBack(stack, rear.up(y)),
                what + " (rear)");
          }
        }
      }
    }
  }

  @Test
  void twoPostsStandingOnTheGroundBackToBackBothStay() {
    // #399: two posts built side by side on the ground, facing opposite ways. With the ground not
    // counted as support they were a pair hung in the air, and the tie-break sent one post's bottom
    // block back to back, where its model is empty: it vanished. The world view counts any solid
    // top as support, which is what pairOfColumns' posted flag stands for here.
    for (DirectionEight facing : SQUARE_ON) {
      for (int height = 1; height <= 4; height++) {
        FakeStack stack = pairOfColumns(facing, height, true, true);
        BlockPos rear = rearOf(facing);
        for (int y = 1; y <= height; y++) {
          assertFalse(AbstractBlockSign.isBackToBack(stack, new BlockPos(0, y, 0)));
          assertFalse(AbstractBlockSign.isBackToBack(stack, rear.up(y)));
        }
      }
    }
  }

  @Test
  void aSignOnALoneStackedSignIsStillSupported() {
    // A sign on a sign that is not part of a pair -- the ordinary stack of plaques on one post --
    // is carried by it, so a partner hung behind the upper one is the one that moves.
    FakeStack stack = new FakeStack();
    stack.signs.put(new BlockPos(0, 1, 0), DirectionEight.S);
    stack.signs.put(new BlockPos(0, 2, 0), DirectionEight.S);
    BlockPos rearTop = rearOf(DirectionEight.S).up(2);
    stack.signs.put(rearTop, DirectionEight.N);
    assertFalse(AbstractBlockSign.isBackToBack(stack, new BlockPos(0, 2, 0)));
    assertTrue(AbstractBlockSign.isBackToBack(stack, rearTop));
  }

  @Test
  void aVeryTallHungStackStillAnswers() {
    // Past MAX_STACK_DEPTH the walk stops and takes the sign below as support: it must still
    // answer, and the lower levels must still come out right.
    int height = AbstractBlockSign.MAX_STACK_DEPTH * 2;
    FakeStack stack = pairOfColumns(DirectionEight.E, height, true, false);
    BlockPos rear = rearOf(DirectionEight.E);
    assertTrue(AbstractBlockSign.isBackToBack(stack, rear.up(1)));
    AbstractBlockSign.isBackToBack(stack, rear.up(height));
  }

  // endregion
}
