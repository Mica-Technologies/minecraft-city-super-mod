package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SignalEnvelopeTest {

  private static SignalEnvelope threeSections() {
    return SignalEnvelope.of(new int[]{12, 12, 12}, new float[]{12, 0, -12},
        new float[]{0, 0, 0}, 0, false);
  }

  private static void assertBounds(SignalEnvelope envelope, float minX, float maxX, float minY,
      float maxY) {
    assertEquals(minX, envelope.minX, 1e-4f);
    assertEquals(maxX, envelope.maxX, 1e-4f);
    assertEquals(minY, envelope.minY, 1e-4f);
    assertEquals(maxY, envelope.maxY, 1e-4f);
  }

  @Test
  void coversEverySection() {
    assertBounds(threeSections(), 2, 14, -12, 24);
  }

  @Test
  void smallSectionsShrinkAboutTheirMiddleAndTheOffsetMovesTheHead() {
    SignalEnvelope envelope = SignalEnvelope.of(new int[]{8}, new float[]{0}, new float[]{1}, 3,
        true);
    assertBounds(envelope, 5, 13, 5, 13);
    assertTrue(envelope.horizontal);
  }

  @Test
  void aHeadWithoutSectionsHasNone() {
    assertNull(SignalEnvelope.of(new int[0], new float[0], new float[0], 0, false));
  }

  @Test
  void anAddOnWidensTheHeadItIsUnder() {
    SignalEnvelope head = threeSections();
    SignalEnvelope addOn = SignalEnvelope.of(new int[]{12}, new float[]{0}, new float[]{6}, 0,
        true);
    SignalEnvelope merged = SignalEnvelope.merge(head, addOn, -32);
    assertSame(head, merged);
    assertBounds(merged, 2, 20, -32, 24);
    assertFalse(merged.horizontal);
  }

  @Test
  void anAddOnStandsInForAHeadThatCannotBeRead() {
    SignalEnvelope addOn = threeSections();
    assertBounds(SignalEnvelope.merge(null, addOn, 16), 2, 14, 4, 40);
    assertNull(SignalEnvelope.merge(null, null, 16));
  }
}
