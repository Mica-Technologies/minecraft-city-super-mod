package com.micatechnologies.minecraft.csm.roadpaint;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.micatechnologies.minecraft.csm.roadpaint.BlockRoadReflector.Colours;
import org.junit.jupiter.api.Test;

/**
 * Pins the reflector registry names, which world generators write ({@code ROAD_PAINT_SYSTEM.md}
 * § Reflectors).
 */
class BlockRoadReflectorNameTest {

  @Test
  void twoColourMarkersCarryTheirFacing() {
    assertEquals("road_reflector_white_red_1x2_pos",
        BlockRoadReflector.registryName(Colours.WHITE_RED, RoadPaintSlope.SLANT_1X2, true));
    assertEquals("road_reflector_yellow_red_1x8_z_neg",
        BlockRoadReflector.registryName(Colours.YELLOW_RED, RoadPaintSlope.SLANT_1X8_Z, false));
    assertEquals("road_reflector_white_red_straight_pos",
        BlockRoadReflector.registryName(Colours.WHITE_RED, RoadPaintSlope.STRAIGHT, null));
  }

  @Test
  void yellowYellowHasNoFacing() {
    assertEquals("road_reflector_yellow_yellow_1x3",
        BlockRoadReflector.registryName(Colours.YELLOW_YELLOW, RoadPaintSlope.SLANT_1X3, true));
    assertEquals("road_reflector_yellow_yellow_1x1",
        BlockRoadReflector.registryName(Colours.YELLOW_YELLOW, RoadPaintSlope.SLANT_1X1, false));
  }
}
