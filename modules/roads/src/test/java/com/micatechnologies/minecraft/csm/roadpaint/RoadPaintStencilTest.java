package com.micatechnologies.minecraft.csm.roadpaint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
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
}
