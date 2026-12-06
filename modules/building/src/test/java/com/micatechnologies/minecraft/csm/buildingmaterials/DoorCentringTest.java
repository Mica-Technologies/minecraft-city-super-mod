package com.micatechnologies.minecraft.csm.buildingmaterials;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.buildingmaterials.DoorCentring.Beside;
import org.junit.jupiter.api.Test;

/**
 * A door between panes hangs on its cell's centre plane (#395): which neighbours centre it, and
 * that the move puts the shut leaf, and the hinge it swings about, on z = 8 whichever way it
 * swings.
 */
class DoorCentringTest {

  private static final double EPS = 1e-9;

  /** SHARED with gen_doors.PIVOT and TileEntityDoorSwingRenderer: the hinge's z, swinging in. */
  private static final double PIVOT_Z_IN = 15.125;

  @Test
  void shutLeafLandsOnTheCentrePlaneBothWays() {
    assertEquals(8.0, DoorCentring.leafCentreZ(false, true), EPS);
    assertEquals(8.0, DoorCentring.leafCentreZ(true, true), EPS);
  }

  @Test
  void aDoorNotCentredHangsOnItsFace() {
    assertEquals(16 - DoorCentring.LEAF_PX / 2, DoorCentring.leafCentreZ(false, false), EPS);
    assertEquals(DoorCentring.LEAF_PX / 2, DoorCentring.leafCentreZ(true, false), EPS);
  }

  @Test
  void theShiftMovesTowardTheMiddleFromEitherFace() {
    assertEquals(7.125, DoorCentring.SHIFT_PX, EPS);
    assertTrue(DoorCentring.shiftZ(false) < 0, "an inswing door hangs outside and moves in");
    assertTrue(DoorCentring.shiftZ(true) > 0, "an outswing door hangs inside and moves out");
    assertEquals(-DoorCentring.shiftZ(false), DoorCentring.shiftZ(true), EPS);
  }

  @Test
  void theHingeMovesWithTheLeaf() {
    // The swing renderer and the open models turn about the pivot; moved by the same amount, the
    // pivot stays on the leaf's centre plane, so the open leaf still lies where the swing ends.
    assertEquals(8.0, PIVOT_Z_IN + DoorCentring.shiftZ(false), EPS);
    assertEquals(8.0, (16 - PIVOT_Z_IN) + DoorCentring.shiftZ(true), EPS);
    assertEquals(PIVOT_Z_IN, DoorCentring.leafCentreZ(false, false), EPS);
  }

  @Test
  void paneOnEitherHalfCounts() {
    assertTrue(DoorCentring.sideMeetsPane(Beside.PANE, Beside.OTHER, Beside.OTHER,
        Beside.OTHER));
    assertTrue(DoorCentring.sideMeetsPane(Beside.OTHER, Beside.PANE, Beside.OTHER,
        Beside.OTHER), "glass over a knee wall");
    assertTrue(DoorCentring.sideMeetsPane(Beside.PANE, Beside.PANE, Beside.OTHER,
        Beside.OTHER));
  }

  @Test
  void solidWallOrAirDoesNot() {
    assertFalse(DoorCentring.sideMeetsPane(Beside.OTHER, Beside.OTHER, Beside.OTHER,
        Beside.OTHER));
    // Whatever is beyond is not looked at unless the neighbour is a door.
    assertFalse(DoorCentring.sideMeetsPane(Beside.OTHER, Beside.OTHER, Beside.PANE,
        Beside.PANE));
  }

  @Test
  void aPairBetweenPanesCentres() {
    // Each leaf: a pane on its own side, the other leaf on its latch side with a pane past it.
    boolean towardPane = DoorCentring.sideMeetsPane(Beside.PANE, Beside.PANE, Beside.OTHER,
        Beside.OTHER);
    boolean towardOtherLeaf = DoorCentring.sideMeetsPane(Beside.DOOR, Beside.OTHER, Beside.PANE,
        Beside.PANE);
    assertTrue(DoorCentring.centred(towardPane, towardOtherLeaf));
    assertTrue(DoorCentring.centred(towardOtherLeaf, towardPane));
    // Past the other leaf, a pane above a knee wall is enough.
    assertTrue(DoorCentring.sideMeetsPane(Beside.DOOR, Beside.OTHER, Beside.OTHER,
        Beside.PANE));
  }

  @Test
  void aPairAgainstASolidWallDoesNot() {
    // The other leaf ends at a wall: neither leaf moves, so the pair stays in one plane.
    boolean towardOtherLeaf = DoorCentring.sideMeetsPane(Beside.DOOR, Beside.OTHER,
        Beside.OTHER, Beside.OTHER);
    assertFalse(towardOtherLeaf);
    assertFalse(DoorCentring.centred(true, towardOtherLeaf));
  }

  @Test
  void bothSidesMustMeetPanes() {
    assertTrue(DoorCentring.centred(true, true));
    assertFalse(DoorCentring.centred(true, false), "a door at a pane's end beside a wall");
    assertFalse(DoorCentring.centred(false, true));
    assertFalse(DoorCentring.centred(false, false), "a door in a solid wall");
  }
}
