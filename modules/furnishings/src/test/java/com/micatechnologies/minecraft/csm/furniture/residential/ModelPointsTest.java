package com.micatechnologies.minecraft.csm.furniture.residential;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.Test;

/** A model's points turn with its block as the blockstate turns the model, and back again. */
class ModelPointsTest {

  @Test
  void turnsAsTheBlockstateDoes() {
    // A point at the front (north), a little to the east of the middle.
    assertArrayEquals(new double[]{10, 1}, ModelPoints.turn(10, 1, EnumFacing.NORTH));
    assertArrayEquals(new double[]{15, 10}, ModelPoints.turn(10, 1, EnumFacing.EAST));
    assertArrayEquals(new double[]{6, 15}, ModelPoints.turn(10, 1, EnumFacing.SOUTH));
    assertArrayEquals(new double[]{1, 6}, ModelPoints.turn(10, 1, EnumFacing.WEST));
  }

  @Test
  void turnBackUndoesTurn() {
    for (EnumFacing facing : EnumFacing.HORIZONTALS) {
      double[] at = ModelPoints.turn(3.5, 12.25, facing);
      assertArrayEquals(new double[]{3.5, 12.25}, ModelPoints.turnBack(at[0], at[1], facing));
    }
  }
}
