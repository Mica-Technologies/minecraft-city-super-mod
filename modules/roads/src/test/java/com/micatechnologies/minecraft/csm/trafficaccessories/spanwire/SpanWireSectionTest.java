package com.micatechnologies.minecraft.csm.trafficaccessories.spanwire;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * A segment that leaves its owner's chunk section is drawn even while that section is out of
 * view; one that does not is culled with it.
 */
class SpanWireSectionTest {

  @Test
  void aSegmentInsideTheSectionStaysWithIt() {
    BlockPos pos = new BlockPos(3, 70, 5);
    assertFalse(AbstractTileEntitySpanWireAttachment.leavesSection(
        new AxisAlignedBB(3, 68, 5, 15, 71, 6), pos));
    assertFalse(AbstractTileEntitySpanWireAttachment.leavesSection(
        new AxisAlignedBB(0, 64, 0, 16, 80, 16), pos), "the section itself");
  }

  @Test
  void aSegmentIntoTheNextSectionLeavesIt() {
    BlockPos pos = new BlockPos(3, 70, 5);
    assertTrue(AbstractTileEntitySpanWireAttachment.leavesSection(
        new AxisAlignedBB(3, 68, 5, 24, 71, 6), pos));
    assertTrue(AbstractTileEntitySpanWireAttachment.leavesSection(
        new AxisAlignedBB(3, 63.5, 5, 10, 71, 6), pos), "sagging into the section below");
  }

  @Test
  void negativeCoordinatesUseTheirOwnSection() {
    BlockPos pos = new BlockPos(-3, 70, -20);
    assertFalse(AbstractTileEntitySpanWireAttachment.leavesSection(
        new AxisAlignedBB(-16, 68, -32, 0, 71, -16), pos));
    assertTrue(AbstractTileEntitySpanWireAttachment.leavesSection(
        new AxisAlignedBB(-3, 68, -20, 1, 71, -19), pos));
  }
}
