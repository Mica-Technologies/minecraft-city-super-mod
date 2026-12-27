package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CsmRateLimitTest {

  @Test
  void aBurstGoesThroughAndThenItWaits() {
    CsmRateLimit limit = new CsmRateLimit(4, 5_000L);
    for (int i = 0; i < 4; i++) {
      assertTrue(limit.allow(1_000L));
    }
    assertFalse(limit.allow(1_000L));
    assertFalse(limit.allow(5_999L));
    assertTrue(limit.allow(6_000L));
  }

  @Test
  void anyStretchHoldsNoMoreThanTheLimit() {
    CsmRateLimit limit = new CsmRateLimit(2, 10L);
    assertTrue(limit.allow(0L));
    assertTrue(limit.allow(9L));
    assertTrue(limit.allow(10L));
    assertFalse(limit.allow(11L));
    assertTrue(limit.allow(19L));
  }

  @Test
  void aClockPutBackDoesNotBlockForever() {
    CsmRateLimit limit = new CsmRateLimit(1, 100L);
    assertTrue(limit.allow(1_000_000L));
    assertTrue(limit.allow(5L));
    assertFalse(limit.allow(6L));
  }
}
