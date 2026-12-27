package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** What {@link CsmText} keeps and drops. */
class CsmTextTest {

  @Test
  void cleanDropsCodesAndControls() {
    assertEquals("", CsmText.clean(null, 10));
    assertEquals("Red caf\u00e9", CsmText.clean(" \u00a7cRed\n\t caf\u00e9\u007f ", 20));
    assertEquals("end", CsmText.clean("end\u00a7", 20));
  }

  @Test
  void cleanStopsAtTheLimitThenTrims() {
    assertEquals("abc", CsmText.clean("abcdef", 3));
    assertEquals("ab", CsmText.clean("ab cd", 3));
  }

  @Test
  void cleanAsciiKeepsTheLetterAfterACode() {
    assertEquals("", CsmText.cleanAscii(null, 10));
    assertEquals("cRed caf", CsmText.cleanAscii("\u00a7cRed\n caf\u00e9", 20));
    assertEquals("ab", CsmText.cleanAscii("ab cd", 3));
  }

  @Test
  void positions() {
    BlockPos pos = new BlockPos(1, -2, 3);
    assertEquals("(1,-2,3)", CsmText.brackets(pos));
    assertEquals("1 -2 3", CsmText.coordinates(pos));
  }
}
