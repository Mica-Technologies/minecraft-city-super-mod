package com.micatechnologies.minecraft.csm.roadpaint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * Pins the road paint metadata layout, which world generators write directly and which may
 * therefore never change, and the way the cells of a line step from one to the next.
 */
class RoadPaintShapeTest {

  @Test
  void metadataLayoutIsTheDocumentedContract() {
    // 1:2 -- bit 0 the cell, bit 1 drift toward -, bit 2 along X.
    assertEquals(0, RoadPaintShape.toMeta(RoadPaintSlope.SLANT_1X2,
        new RoadPaintShape(0, false, false)));
    assertEquals(1, RoadPaintShape.toMeta(RoadPaintSlope.SLANT_1X2,
        new RoadPaintShape(1, false, false)));
    assertEquals(2, RoadPaintShape.toMeta(RoadPaintSlope.SLANT_1X2,
        new RoadPaintShape(0, true, false)));
    assertEquals(5, RoadPaintShape.toMeta(RoadPaintSlope.SLANT_1X2,
        new RoadPaintShape(1, false, true)));
    // 1:4 -- bits 0-1 the cell, bit 2 drift, bit 3 along X.
    assertEquals(3 | 4 | 8, RoadPaintShape.toMeta(RoadPaintSlope.SLANT_1X4,
        new RoadPaintShape(3, true, true)));
    // 1:8 -- bits 0-2 the cell, bit 3 drift; the axis is the block's.
    assertEquals(7 | 8, RoadPaintShape.toMeta(RoadPaintSlope.SLANT_1X8_X,
        new RoadPaintShape(7, true, true)));
    assertTrue(RoadPaintShape.fromMeta(RoadPaintSlope.SLANT_1X8_X, 0).alongX);
    assertTrue(!RoadPaintShape.fromMeta(RoadPaintSlope.SLANT_1X8_Z, 0).alongX);
    // Straight and 1:1 -- bit 0 drift, bit 1 along X.
    assertEquals(2, RoadPaintShape.toMeta(RoadPaintSlope.STRAIGHT,
        new RoadPaintShape(0, false, true)));
  }

  @Test
  void everyShapeSurvivesTheRoundTrip() {
    for (RoadPaintSlope slope : RoadPaintSlope.values()) {
      for (int meta = 0; meta < RoadPaintShape.metaCount(slope); meta++) {
        RoadPaintShape shape = RoadPaintShape.fromMeta(slope, meta);
        assertTrue(shape.cell < slope.getCells(), slope + " " + meta);
        if (shape.cell == (meta & ((1 << slope.getCellBits()) - 1))) {
          assertEquals(meta, RoadPaintShape.toMeta(slope, shape), slope + " " + meta);
        }
      }
      assertTrue(RoadPaintShape.metaCount(slope) <= 16, slope.toString());
    }
  }

  @Test
  void theSpareOneThreeCellReadsAsTheLast() {
    assertEquals(2, RoadPaintShape.fromMeta(RoadPaintSlope.SLANT_1X3, 3).cell);
  }

  @Test
  void aUnitEndsOneColumnOverInTheDirectionOfItsDrift() {
    BlockPos origin = new BlockPos(0, 64, 0);
    RoadPaintShape last = new RoadPaintShape(1, false, false);
    assertEquals(new BlockPos(1, 64, 1),
        RoadPaintRuns.next(RoadPaintSlope.SLANT_1X2, last, origin));
    RoadPaintShape lastNeg = new RoadPaintShape(1, true, false);
    assertEquals(new BlockPos(-1, 64, 1),
        RoadPaintRuns.next(RoadPaintSlope.SLANT_1X2, lastNeg, origin));
    RoadPaintShape lastAlongX = new RoadPaintShape(3, false, true);
    assertEquals(new BlockPos(1, 64, 1),
        RoadPaintRuns.next(RoadPaintSlope.SLANT_1X4, lastAlongX, origin));
    RoadPaintShape middle = new RoadPaintShape(1, false, false);
    assertEquals(new BlockPos(0, 64, 1),
        RoadPaintRuns.next(RoadPaintSlope.SLANT_1X4, middle, origin));
  }

  @Test
  void stepsForwardAndBackAreInverse() {
    BlockPos origin = new BlockPos(5, 70, -3);
    for (RoadPaintSlope slope : RoadPaintSlope.values()) {
      for (int meta = 0; meta < RoadPaintShape.metaCount(slope); meta++) {
        RoadPaintShape shape = RoadPaintShape.fromMeta(slope, meta);
        BlockPos next = RoadPaintRuns.next(slope, shape, origin);
        RoadPaintShape nextShape = new RoadPaintShape(RoadPaintRuns.nextCell(slope, shape.cell),
            shape.driftNegative, shape.alongX);
        assertEquals(origin, RoadPaintRuns.previous(slope, nextShape, next), slope + " " + meta);
      }
    }
  }

  @Test
  void registryNamesAreUniqueAndPredictable() {
    java.util.Set<String> seen = new java.util.HashSet<>();
    for (RoadPaintColour c : RoadPaintColour.values()) {
      for (RoadPaintWidth w : RoadPaintWidth.values()) {
        for (RoadPaintSlope s : RoadPaintSlope.values()) {
          assertTrue(seen.add(BlockRoadPaint.registryName(c, w, s)));
        }
      }
    }
    assertEquals("road_paint_white_thick_1x2", BlockRoadPaint.registryName(
        RoadPaintColour.WHITE, RoadPaintWidth.THICK, RoadPaintSlope.SLANT_1X2));
    assertEquals("road_paint_yellow_double_1x8_x", BlockRoadPaint.registryName(
        RoadPaintColour.YELLOW, RoadPaintWidth.DOUBLE, RoadPaintSlope.SLANT_1X8_X));
    assertEquals(84, seen.size());
  }
}
