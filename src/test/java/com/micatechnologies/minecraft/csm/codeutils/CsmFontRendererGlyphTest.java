package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** What a letter the sign font has no glyph for is drawn as. */
class CsmFontRendererGlyphTest {

  @Test
  void accentsAreTakenOff() {
    assertEquals('U', CsmFontRenderer.plainLetter('\u00DC'));
    assertEquals('e', CsmFontRenderer.plainLetter('\u00E9'));
    assertEquals('s', CsmFontRenderer.plainLetter('\u0161'));
  }

  @Test
  void anythingElseIsLeftAlone() {
    assertEquals('A', CsmFontRenderer.plainLetter('A'));
    assertEquals('\u00DF', CsmFontRenderer.plainLetter('\u00DF'));
    assertEquals('\uD83D', CsmFontRenderer.plainLetter('\uD83D'));
  }
}
