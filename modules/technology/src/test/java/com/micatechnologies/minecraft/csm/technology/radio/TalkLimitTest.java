package com.micatechnologies.minecraft.csm.technology.radio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TalkLimitTest {

  @Test
  void theNextTransmissionWaitsAMoment() {
    TalkLimit limit = new TalkLimit();
    assertTrue(limit.mayStart(0));
    limit.ended(100);
    assertFalse(limit.mayStart(100));
    assertFalse(limit.mayStart(100 + TalkLimit.GAP_TICKS - 1));
    assertTrue(limit.mayStart(100 + TalkLimit.GAP_TICKS));
  }

  @Test
  void endingATransmissionDoesNotRefillTheBudget() {
    TalkLimit limit = new TalkLimit();
    assertTrue(limit.takes(20, TalkLimit.MAX_BYTES_PER_SECOND));
    limit.ended(21);
    assertFalse(limit.takes(39, 1));
    assertTrue(limit.takes(40, 1));
  }

  @Test
  void loudSumsAreRoundedOffWithoutAStep() {
    float previous = RadioAudioOut.softClip(-4F);
    for (int i = -3999; i <= 4000; i++) {
      float y = RadioAudioOut.softClip(i / 1000F);
      assertTrue(y >= previous && y - previous < 0.0011F, "at " + i / 1000F);
      assertTrue(Math.abs(y) <= 1F);
      previous = y;
    }
    assertEquals(0.1F, RadioAudioOut.softClip(0.1F), 0.001F, "quiet sound is left alone");
    assertEquals(-RadioAudioOut.softClip(1.5F), RadioAudioOut.softClip(-1.5F), 1E-6F);
  }
}
