package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** The space between two clicked corner blocks. */
class DetectionBoxesTest {

  /** A car-sized box standing in the middle of the given block. */
  private static AxisAlignedBB vehicleIn(int x, int z) {
    return new AxisAlignedBB(x + 0.2, 64, z + 0.2, x + 0.8, 65.5, z + 0.8);
  }

  @Test
  void aLaneOneBlockWideDetectsInItsOwnBlocksOnly() {
    AxisAlignedBB lane =
        DetectionBoxes.between(new BlockPos(10, 63, 0), new BlockPos(10, 67, 8));
    for (int z = 0; z <= 8; z++) {
      assertTrue(lane.intersects(vehicleIn(10, z)), "z " + z);
      assertFalse(lane.intersects(vehicleIn(9, z)));
      assertFalse(lane.intersects(vehicleIn(11, z)));
    }
    assertFalse(lane.intersects(vehicleIn(10, -1)));
    assertFalse(lane.intersects(vehicleIn(10, 9)));
  }

  @Test
  void theOrderOfTheCornersDoesNotMatter() {
    AxisAlignedBB expected = new AxisAlignedBB(-3, 60, -9, 5, 64, 3);
    assertEquals(expected,
        DetectionBoxes.between(new BlockPos(-3, 60, -9), new BlockPos(4, 64, 2)));
    assertEquals(expected,
        DetectionBoxes.between(new BlockPos(4, 64, 2), new BlockPos(-3, 60, -9)));
    assertEquals(expected,
        DetectionBoxes.between(new BlockPos(-3, 64, 2), new BlockPos(4, 60, -9)));
  }

  @Test
  void boxesTooLongOrTooFarAwayAreRefused() {
    BlockPos sensor = new BlockPos(1000, 64, 1000);
    BlockPos near = new BlockPos(1010, 60, 1010);
    assertTrue(DetectionBoxes.isAllowed(sensor, near, near.add(128, 4, 0)));
    assertFalse(DetectionBoxes.isAllowed(sensor, near, near.add(129, 4, 0)));
    assertTrue(DetectionBoxes.isAllowed(sensor, sensor.add(256, 0, 0), sensor.add(250, 0, 9)));
    assertFalse(DetectionBoxes.isAllowed(sensor, sensor.add(257, 0, 0), sensor.add(250, 0, 9)));
  }

  @Test
  void aSavedBoxWithinTheLimitsIsScannedAsSaved() {
    BlockPos corner1 = new BlockPos(10, 60, 10);
    BlockPos corner2 = new BlockPos(20, 64, 40);
    assertEquals(DetectionBoxes.between(corner1, corner2),
        DetectionBoxes.forScan(BlockPos.ORIGIN, corner1, corner2));
  }

  @Test
  void aSavedBoxPastTheLimitsIsCutToThePartNearestTheDevice() {
    BlockPos sensor = new BlockPos(100, 64, 100);
    AxisAlignedBB scan = DetectionBoxes.forScan(sensor, new BlockPos(90, 60, 110),
        new BlockPos(10090, 64, 10110));
    assertEquals(new AxisAlignedBB(90, 60, 110, 219, 64, 239), scan);
    AxisAlignedBB around = DetectionBoxes.forScan(sensor, new BlockPos(-5000, 60, 110),
        new BlockPos(5000, 64, 112));
    assertTrue(around.contains(new net.minecraft.util.math.Vec3d(100, 62, 111)));
    assertEquals(DetectionBoxes.MAX_EDGE + 1, around.maxX - around.minX, 1e-9);
  }
}
