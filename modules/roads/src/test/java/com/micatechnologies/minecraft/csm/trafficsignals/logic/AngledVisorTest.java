package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.RenderHelper.Box;
import java.util.List;
import org.junit.jupiter.api.Test;

class AngledVisorTest {

  /** Appended, never inserted: visor types are saved by ordinal. */
  @Test
  void theAngledVisorsWereAppended() {
    assertEquals(11, TrafficSignalVisorType.ANGLED_LEFT.toNBT());
    assertEquals(12, TrafficSignalVisorType.ANGLED_RIGHT.toNBT());
    assertEquals(10, TrafficSignalVisorType.EURO_HOOD.toNBT());
  }

  @Test
  void onlyTheAimedVisorsKeepTheirTilt() {
    for (TrafficSignalVisorType type : TrafficSignalVisorType.values()) {
      assertEquals(type.isViewAngleSensitive(), type.keepsDownwardTilt(), type.name());
    }
    assertFalse(TrafficSignalVisorType.ANGLED_LEFT.keepsDownwardTilt());
    assertFalse(TrafficSignalVisorType.TUNNEL.keepsDownwardTilt());
    assertTrue(TrafficSignalVisorType.HORIZONTAL_LOUVERED.keepsDownwardTilt());
    assertTrue(TrafficSignalVisorType.PROGRAMMABLE.keepsDownwardTilt());
  }

  /** Model +X is the viewer's left, so the visor that shields from the left is long there. */
  @Test
  void eachIsLongOnTheSideItShields() {
    assertTrue(frontAt(TrafficSignalVertexData.ANGLED_LEFT_VISOR_VERTEX_DATA, true)
        < frontAt(TrafficSignalVertexData.ANGLED_LEFT_VISOR_VERTEX_DATA, false));
    assertTrue(frontAt(TrafficSignalVertexData.ANGLED_RIGHT_VISOR_VERTEX_DATA, false)
        < frontAt(TrafficSignalVertexData.ANGLED_RIGHT_VISOR_VERTEX_DATA, true));
  }

  @Test
  void theLongSideOutreachesATunnelVisorAtEverySize() {
    for (int size : new int[]{12, 8, 4}) {
      float tunnel = TrafficSignalVertexData.visorFrontZ(TrafficSignalVisorType.TUNNEL, size);
      float left = TrafficSignalVertexData.visorFrontZ(TrafficSignalVisorType.ANGLED_LEFT, size);
      float right = TrafficSignalVertexData.visorFrontZ(TrafficSignalVisorType.ANGLED_RIGHT, size);
      assertTrue(left < tunnel, size + " inch");
      assertEquals(left, right, 1.0e-4f, size + " inch");
    }
    // With no visor there is only the door's rim, a unit or so proud of the face.
    assertTrue(TrafficSignalVertexData.visorFrontZ(TrafficSignalVisorType.NONE, 12)
        >= TrafficSignalVertexData.BODY_FACE_Z - 1.5f);
  }

  private static float frontAt(List<Box> boxes, boolean highX) {
    Box pick = null;
    for (Box box : boxes) {
      if (pick == null || (highX ? box.from[0] > pick.from[0] : box.from[0] < pick.from[0])) {
        pick = box;
      }
    }
    return pick.from[2];
  }
}
