package com.micatechnologies.minecraft.csm.trafficaccessories.guidesign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Issue #422: a post-mounted guide sign turns to a road's bearing by the signal heads' tilts.
 */
class GuideSignTiltTest {

  @Test
  @DisplayName("the tilt round-trips through the JSON, under the heads' ordinals")
  void tiltRoundTrips() {
    GuideSignData data = new GuideSignData();
    data.setPostType(PostType.CENTER.ordinal());
    data.setTilt(TrafficSignalBodyTilt.RIGHT_1X2);
    String json = data.toJson();
    assertTrue(json.contains("\"tilt\":" + TrafficSignalBodyTilt.RIGHT_1X2.ordinal()), json);
    GuideSignData loaded = GuideSignData.fromJson(json);
    assertEquals(TrafficSignalBodyTilt.RIGHT_1X2, loaded.getTilt());
    assertEquals(TrafficSignalBodyTilt.RIGHT_1X2, loaded.getEffectiveTilt());
  }

  @Test
  @DisplayName("a square sign writes no tilt, and a sign without one loads square")
  void squareWritesNothing() {
    GuideSignData data = new GuideSignData();
    data.setTilt(TrafficSignalBodyTilt.LEFT_ANGLE);
    data.setTilt(TrafficSignalBodyTilt.NONE);
    assertFalse(data.toJson().contains("tilt"));
    assertEquals(TrafficSignalBodyTilt.NONE, GuideSignData.fromJson("{}").getTilt());
  }

  @Test
  @DisplayName("only a sign on posts is drawn tilted; overhead and truss signs hang square")
  void onlyPostsTilt() {
    GuideSignData data = new GuideSignData();
    data.setTilt(TrafficSignalBodyTilt.LEFT_TILT);
    for (PostType type : PostType.values()) {
      data.setPostType(type.ordinal());
      TrafficSignalBodyTilt expected = type == PostType.OVERHEAD || type == PostType.TRUSS
          ? TrafficSignalBodyTilt.NONE : TrafficSignalBodyTilt.LEFT_TILT;
      assertEquals(expected, data.getEffectiveTilt(), type.name());
    }
  }

  @Test
  @DisplayName("an out-of-range tilt loads square, not at 45 degrees")
  void badTiltLoadsSquare() {
    assertEquals(TrafficSignalBodyTilt.NONE, GuideSignData.fromJson("{\"tilt\":99}").getTilt());
    assertEquals(TrafficSignalBodyTilt.NONE, GuideSignData.fromJson("{\"tilt\":-1}").getTilt());
  }
}
