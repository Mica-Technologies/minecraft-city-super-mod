package com.micatechnologies.minecraft.csm.constructionsite;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The jib's length as a crane head is put on a mast of one size or the other. */
class CraneMastTest {

  private static int jib(TileEntityCraneHead head, boolean large) {
    head.setMast(large, 0, 0, CraneLivery.RED);
    return head.getJibLength();
  }

  @Test
  void theJibGrowsWithTheMastOnceOnly() {
    TileEntityCraneHead head = new TileEntityCraneHead();
    int small = head.getJibLength();
    assertEquals(small, jib(head, false));
    assertEquals(small * 2, jib(head, true));
    // As a head copied off a 2x2 mast with its settings is put on another.
    assertEquals(small * 2, jib(head, true));
    assertEquals(small, jib(head, false));
  }
}
