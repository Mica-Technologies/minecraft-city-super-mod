package com.micatechnologies.minecraft.csm.roadpaint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.Test;

/**
 * The symbols' metadata is written by world generators, so its values are pinned here.
 */
class RoadPaintSymbolTest {

  @Test
  void theDirectionOfTravelIsTheHorizontalIndex() {
    assertEquals(0, BlockRoadPaintSymbol.toMeta(EnumFacing.SOUTH, false));
    assertEquals(1, BlockRoadPaintSymbol.toMeta(EnumFacing.WEST, false));
    assertEquals(2, BlockRoadPaintSymbol.toMeta(EnumFacing.NORTH, false));
    assertEquals(3, BlockRoadPaintSymbol.toMeta(EnumFacing.EAST, false));
  }

  @Test
  void theFrontHalfIsBitTwo() {
    assertEquals(6, BlockRoadPaintSymbol.toMeta(EnumFacing.NORTH, true));
    assertTrue(BlockRoadPaintSymbol.isFront(6));
    assertFalse(BlockRoadPaintSymbol.isFront(2));
  }

  @Test
  void everyValueRoundTrips() {
    for (EnumFacing facing : EnumFacing.HORIZONTALS) {
      for (boolean front : new boolean[]{false, true}) {
        int meta = BlockRoadPaintSymbol.toMeta(facing, front);
        assertEquals(facing, BlockRoadPaintSymbol.facingOf(meta));
        assertEquals(front, BlockRoadPaintSymbol.isFront(meta));
      }
    }
  }

  @Test
  void namesAndLengths() {
    assertEquals("road_paint_white_sharrow",
        BlockRoadPaintSymbol.registryName(RoadPaintSymbol.SHARROW));
    assertEquals("road_paint_white_bike_lane_long",
        BlockRoadPaintSymbol.registryName(RoadPaintSymbol.BIKE_LANE_LONG));
    assertEquals(1, RoadPaintSymbol.BIKE_LANE.getLength());
    assertEquals(2, RoadPaintSymbol.SHARROW_LONG.getLength());
  }
}
