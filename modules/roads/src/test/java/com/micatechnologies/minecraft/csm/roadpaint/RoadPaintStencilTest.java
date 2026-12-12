package com.micatechnologies.minecraft.csm.roadpaint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * The stencils' metadata and names are written by world generators, so they are pinned here,
 * with the footprint the placing code lays.
 */
class RoadPaintStencilTest {

  @Test
  void theDirectionOfTravelIsTheLowTwoBitsAndTheCellTheNextTwo() {
    assertEquals(2, BlockRoadPaintStencil.toMeta(EnumFacing.NORTH, 0));
    assertEquals(3 | (1 << 2), BlockRoadPaintStencil.toMeta(EnumFacing.EAST, 1));
    assertEquals(0 | (3 << 2), BlockRoadPaintStencil.toMeta(EnumFacing.SOUTH, 7));
    for (EnumFacing facing : EnumFacing.HORIZONTALS) {
      for (int cell = 0; cell < 4; cell++) {
        assertEquals(facing,
            BlockRoadPaintStencil.facingOf(BlockRoadPaintStencil.toMeta(facing, cell)));
      }
    }
  }

  @Test
  void partsAreNamedFromOne() {
    assertEquals("road_paint_white_word_stop",
        BlockRoadPaintStencil.registryName(RoadPaintStencil.WORD_STOP, 0));
    assertEquals("road_paint_white_word_stop_part2",
        BlockRoadPaintStencil.registryName(RoadPaintStencil.WORD_STOP, 2));
    assertEquals(3, RoadPaintStencil.WORD_STOP.getParts());
    assertEquals(1, RoadPaintStencil.YIELD_LINE.getParts());
  }

  @Test
  void everyFootprintIsOddAcrossSoItCentresOnTheBlockClicked() {
    for (RoadPaintStencil s : RoadPaintStencil.values()) {
      if (s.isSlant()) {
        continue;   // laid by its straight stencil's item; its own cells are checked below
      }
      assertEquals(1, s.getWidth() % 2, s.name());
      assertTrue(BlockRoadPaintStencil.originCell(s) < BlockRoadPaintStencil.CELLS_PER_PART,
          s.name() + ": the clicked cell must be in the item's own block");
    }
  }

  @Test
  void theFootprintRunsAheadAndAcrossFromTheRearMiddle() {
    RoadPaintStencil stop = RoadPaintStencil.WORD_STOP;  // 3 x 3
    BlockPos origin = new BlockPos(0, 64, 0);
    // Facing north: ahead is -Z, the road user's right is +X.
    assertEquals(origin, BlockRoadPaintStencil.cellPos(stop, origin, EnumFacing.NORTH, 1));
    assertEquals(new BlockPos(-1, 64, 0),
        BlockRoadPaintStencil.cellPos(stop, origin, EnumFacing.NORTH, 0));
    assertEquals(new BlockPos(1, 64, -2),
        BlockRoadPaintStencil.cellPos(stop, origin, EnumFacing.NORTH, 8));
    // Facing east: ahead is +X, the right is +Z.
    assertEquals(new BlockPos(2, 64, 1),
        BlockRoadPaintStencil.cellPos(stop, origin, EnumFacing.EAST, 8));
    Set<BlockPos> seen = new HashSet<>();
    for (int cell = 0; cell < stop.getCells(); cell++) {
      seen.add(BlockRoadPaintStencil.cellPos(stop, origin, EnumFacing.WEST, cell));
    }
    assertEquals(stop.getCells(), seen.size());
  }

  @Test
  void everySlantHasTheBlockClickedAndNoCellTwice() {
    int slants = 0;
    for (RoadPaintStencil s : RoadPaintStencil.values()) {
      if (!s.isSlant()) {
        continue;
      }
      slants++;
      int origin = s.getOriginCell();
      assertEquals(0, s.getCellRow(origin), s.name());
      assertEquals(0, s.getCellAcross(origin), s.name());
      Set<BlockPos> seen = new HashSet<>();
      for (int cell = 0; cell < s.getCells(); cell++) {
        seen.add(BlockRoadPaintStencil.cellPos(s, BlockPos.ORIGIN, EnumFacing.SOUTH, cell));
      }
      assertEquals(s.getCells(), seen.size(), s.name());
      RoadPaintStencil base = s.getBase();
      assertFalse(base.isSlant(), s.name());
      assertSame(s, base.getSlant(s.getRun(), s.isVeerRight()), s.name());
    }
    // 13 markings x 1:1, 1:2, 1:3, 1:4, 1:8 x leaning left and right
    assertEquals(130, slants);
  }

  @Test
  void slantsAreNamedForTheirMarkingSlopeAndLean() {
    RoadPaintStencil s = RoadPaintStencil.ARROW_THROUGH.getSlant(2, false);
    assertEquals("road_paint_white_arrow_through_1x2_l", BlockRoadPaintStencil.registryName(s, 0));
    assertTrue(RoadPaintStencil.ARROW_LEFT.hasSlants());
    assertFalse(RoadPaintStencil.YIELD_LINE.hasSlants());
  }

  @Test
  void aSlantIsPickedOnlyWhenTheLookIsNearerItThanTheAxis() {
    // Facing south on a 1:2 line along Z drifting toward +X: (1, 2), to the south-traveller's left.
    List<int[]> lane = Collections.singletonList(
        BlockRoadPaintStencil.bearing(RoadPaintSlope.SLANT_1X2, new RoadPaintShape(0, false, false)));
    assertArrayEquals(new int[]{1, 2}, new int[]{lane.get(0)[1], lane.get(0)[2]});
    float alongTheLine = (float) -Math.toDegrees(Math.atan(0.5));   // a little east of south
    assertArrayEquals(new int[]{2, -1},
        BlockRoadPaintStencil.pickSlant(EnumFacing.SOUTH, alongTheLine, lane));
    // Looking north up the same lane it runs north-west: to the left again.
    assertArrayEquals(new int[]{2, -1},
        BlockRoadPaintStencil.pickSlant(EnumFacing.NORTH, 180 + alongTheLine, lane));
    // Looking straight down the axis: straight.
    assertNull(BlockRoadPaintStencil.pickSlant(EnumFacing.SOUTH, 2f, lane));
    // A line across the travel (along X) does not count.
    List<int[]> across = Collections.singletonList(
        BlockRoadPaintStencil.bearing(RoadPaintSlope.SLANT_1X2, new RoadPaintShape(0, false, true)));
    assertNull(BlockRoadPaintStencil.pickSlant(EnumFacing.SOUTH, alongTheLine, across));
    // No slanted paint: straight, wherever the player looks.
    assertNull(BlockRoadPaintStencil.pickSlant(EnumFacing.SOUTH, -40f, Collections.emptyList()));
  }
}
