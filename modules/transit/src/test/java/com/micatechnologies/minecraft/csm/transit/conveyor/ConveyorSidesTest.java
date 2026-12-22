package com.micatechnologies.minecraft.csm.transit.conveyor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.Test;

/**
 * The actual-state sides the conveyor models read: turns, junctions, a shaft cell's place in its
 * shaft and which wide pieces join with no rail between.
 */
class ConveyorSidesTest {

  @Test
  void oneSideAloneWithNothingBehindIsATurn() {
    assertEquals(ConveyorSides.CORNER_LEFT, ConveyorSides.of(true, false, false));
    assertEquals(ConveyorSides.CORNER_RIGHT, ConveyorSides.of(false, true, false));
  }

  @Test
  void aSideFeedIntoALineThatGoesOnBehindIsAJunction() {
    assertEquals(ConveyorSides.LEFT, ConveyorSides.of(true, false, true));
    assertEquals(ConveyorSides.RIGHT, ConveyorSides.of(false, true, true));
    assertEquals(ConveyorSides.BOTH, ConveyorSides.of(true, true, false));
    assertEquals(ConveyorSides.NONE, ConveyorSides.of(false, false, false));
  }

  @Test
  void aTurnCountsAsFedOnItsSide() {
    assertTrue(ConveyorSides.CORNER_LEFT.left());
    assertFalse(ConveyorSides.CORNER_LEFT.right());
    assertTrue(ConveyorSides.CORNER_RIGHT.right());
    assertFalse(ConveyorSides.CORNER_RIGHT.left());
    assertTrue(ConveyorSides.CORNER_LEFT.corner());
    assertFalse(ConveyorSides.LEFT.corner());
    assertEquals("corner_left", ConveyorSides.CORNER_LEFT.getName());
    assertEquals("corner_right", ConveyorSides.CORNER_RIGHT.getName());
  }

  @Test
  void aShaftCellKnowsWhereItIsInItsShaft() {
    assertEquals(ConveyorSides.LEFT, ConveyorSides.shaft(false, true), "bottom");
    assertEquals(ConveyorSides.RIGHT, ConveyorSides.shaft(true, false), "top");
    assertEquals(ConveyorSides.BOTH, ConveyorSides.shaft(false, false), "one cell tall");
    assertEquals(ConveyorSides.NONE, ConveyorSides.shaft(true, true), "middle");
  }

  @Test
  void wideLanesFacingTheSameWayJoin() {
    assertTrue(ConveyorSides.joinsLane(ConveyorType.WIDE_BELT, EnumFacing.NORTH,
        ConveyorType.WIDE_BELT, EnumFacing.NORTH, EnumFacing.EAST));
    assertFalse(ConveyorSides.joinsLane(ConveyorType.WIDE_BELT, EnumFacing.NORTH,
        ConveyorType.WIDE_BELT, EnumFacing.SOUTH, EnumFacing.EAST));
    assertFalse(ConveyorSides.joinsLane(ConveyorType.WIDE_BELT, EnumFacing.NORTH,
        ConveyorType.BELT, EnumFacing.NORTH, EnumFacing.EAST));
  }

  @Test
  void aLaneJoinsTheInsideCornerThatFacesAwayFromIt() {
    for (EnumFacing facing : EnumFacing.HORIZONTALS) {
      for (EnumFacing side : new EnumFacing[]{facing.rotateY(), facing.rotateYCCW()}) {
        assertTrue(ConveyorSides.joinsLane(ConveyorType.WIDE_BELT, facing,
            ConveyorType.WIDE_INSIDE_CORNER, side, side), facing + " lane, corner " + side);
        assertFalse(ConveyorSides.joinsLane(ConveyorType.WIDE_BELT, facing,
            ConveyorType.WIDE_INSIDE_CORNER, side.getOpposite(), side),
            facing + " lane, corner facing back at it");
        // an inside corner keeps the plain rule: only a lane facing its own way
        assertFalse(ConveyorSides.joinsLane(ConveyorType.WIDE_INSIDE_CORNER, facing,
            ConveyorType.WIDE_INSIDE_CORNER, side, side));
        assertTrue(ConveyorSides.joinsLane(ConveyorType.WIDE_INSIDE_CORNER, facing,
            ConveyorType.WIDE_BELT, facing, side));
      }
    }
  }
}
