package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.micatechnologies.minecraft.csm.codeutils.CsmFenceJoins.Neighbour;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The fence join table (#400): what a CSM fence runs a panel to.
 */
class CsmFenceJoinsTest {

  @Test
  void joinsFencesWallsGatePostsAndSolidFaces() {
    Set<Neighbour> joined = EnumSet.noneOf(Neighbour.class);
    for (Neighbour n : Neighbour.values()) {
      if (CsmFenceJoins.joins(n)) {
        joined.add(n);
      }
    }
    assertEquals(EnumSet.of(Neighbour.CSM_FENCE, Neighbour.FENCE, Neighbour.WALL,
        Neighbour.GATE_POST, Neighbour.POST_SHAPED, Neighbour.PANE, Neighbour.SOLID,
        Neighbour.OPTED_IN), joined);
  }

  @Test
  void leavesGateOpeningsExcludedSolidsAndRefusingFencesAlone() {
    for (Neighbour n : new Neighbour[]{Neighbour.GATE_OPENING, Neighbour.SOLID_EXCLUDED,
        Neighbour.CSM_FENCE_REFUSING, Neighbour.OTHER}) {
      assertEquals(false, CsmFenceJoins.joins(n), n.name());
    }
  }

  @Test
  void isFenceLikeIsFalseForNull() {
    assertEquals(false, CsmFenceJoins.isFenceLike(null));
  }

  @Test
  void isPaneLikeIsFalseForNull() {
    assertEquals(false, CsmFenceJoins.isPaneLike(null));
  }
}
