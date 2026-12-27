package com.micatechnologies.minecraft.csm.biomes;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** What taking a paint back restores, and what it leaves. */
class BiomeUndoTest {

  @Test
  void restoresOnlyPaintedColumnsThatStillHoldThePaint() {
    int[] before = {1, 2, 9, -1, 5};
    int[] after = {9, 9, 9, 9, 5}; // the last column was outside the paint
    int[] replaced = BiomePainter.replacedIds(before, after);
    int[] now = {9, 7, 9, 9, 9}; // since then 7 was painted over one column, 9 over the last
    assertArrayEquals(new int[]{1, 7, 9, -1, 9}, BiomePainter.restored(now, replaced, 9));
  }

  @Test
  void largestRadiusIsAccepted() {
    long side = 2L * BiomePainter.MAX_RADIUS + 1;
    assertTrue(side * side <= BiomePainter.MAX_COLUMNS);
    assertTrue((side + 2) * (side + 2) > BiomePainter.MAX_COLUMNS);
  }
}
