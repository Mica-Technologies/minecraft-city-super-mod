package com.micatechnologies.minecraft.csm.venues;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RingOrderTest {

  @Test
  void theFirstRingGoesRowByRow() {
    assertArrayEquals(new int[]{0, 0, -1, -1, 0, -1, 1, -1, -1, 0, 1, 0, -1, 1, 0, 1, 1, 1},
        RingOrder.within(1));
  }

  @Test
  void everyCellComesOnceAndNoneBeforeANearerRing() {
    int[] order = RingOrder.within(4);
    Set<Integer> seen = new HashSet<>();
    int ring = 0;
    for (int n = 0; n < order.length; n += 2) {
      int r = Math.max(Math.abs(order[n]), Math.abs(order[n + 1]));
      assertTrue(r >= ring && r <= 4);
      ring = r;
      seen.add(order[n] * 100 + order[n + 1]);
    }
    assertEquals(81, seen.size());
    assertEquals(162, order.length);
  }
}
