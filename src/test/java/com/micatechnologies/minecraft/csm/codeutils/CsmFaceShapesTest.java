package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import org.junit.jupiter.api.Test;

/** Which sides of a block smaller than its cell count as solid. */
class CsmFaceShapesTest {

  private static void check(AxisAlignedBB box, BlockFaceShape up, BlockFaceShape down,
      BlockFaceShape north, BlockFaceShape south, BlockFaceShape west, BlockFaceShape east) {
    BlockFaceShape[] want = {down, up, north, south, west, east};
    for (EnumFacing face : EnumFacing.VALUES) {
      assertEquals(want[face.getIndex()], CsmFaceShapes.of(box, face), box + " " + face);
    }
  }

  private static final BlockFaceShape S = BlockFaceShape.SOLID;
  private static final BlockFaceShape U = BlockFaceShape.UNDEFINED;
  private static final BlockFaceShape POLE = BlockFaceShape.MIDDLE_POLE_THICK;
  private static final BlockFaceShape C = BlockFaceShape.CENTER_BIG;

  @Test
  void aWholeCellIsSolidAllRound() {
    check(new AxisAlignedBB(0, 0, 0, 1, 1, 1), S, S, S, S, S, S);
    check(new AxisAlignedBB(-1, 0, -1, 2, 1, 2), S, S, S, S, S, S);
  }

  @Test
  void aCeilingLightHidesNothingAboveIt() {
    check(new AxisAlignedBB(0.2, 0.8, 0.2, 0.8, 1, 0.8), C, U, U, U, U, U);
  }

  @Test
  void aPoleJoinsFencesButIsNoWall() {
    check(new AxisAlignedBB(0.4, 0, 0.4, 0.6, 1, 0.6), C, U, POLE, POLE, POLE, POLE);
  }

  @Test
  void aPanelOnAWallIsSolidOnlyAtItsBack() {
    check(new AxisAlignedBB(0, 0, 0.9, 1, 1, 1), U, U, U, S, U, U);
  }

  @Test
  void aTableCarriesThingsAndHidesNoFloor() {
    check(new AxisAlignedBB(0, 0.1, 0, 1, 0.9, 1), S, U, U, U, U, U);
    check(new AxisAlignedBB(0, 0, 0, 1, 0.5, 1), S, S, U, U, U, U);
  }
}
