package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** A message sign's page follows the world's clock, so every player sees the same one. */
class MessageSignPageTest {

  @Test
  void pagesTurnEveryCycleAndWrap() {
    assertEquals(0, TileEntityPortableMessageSign.pageAt(0L, 3, 3));
    assertEquals(0, TileEntityPortableMessageSign.pageAt(59L, 3, 3));
    assertEquals(1, TileEntityPortableMessageSign.pageAt(60L, 3, 3));
    assertEquals(2, TileEntityPortableMessageSign.pageAt(120L, 3, 3));
    assertEquals(0, TileEntityPortableMessageSign.pageAt(180L, 3, 3));
  }

  @Test
  void onePageNeverTurns() {
    assertEquals(0, TileEntityPortableMessageSign.pageAt(12345L, 1, 1));
  }
}
