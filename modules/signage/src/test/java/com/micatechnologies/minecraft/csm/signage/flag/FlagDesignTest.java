package com.micatechnologies.minecraft.csm.signage.flag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The custom flag line: what parses, what it paints, and what it refuses. */
class FlagDesignTest {

  @Test
  void aDesignPaintsItsLayersInOrder() {
    FlagDesign design = FlagDesign.parse("Blue; stripe_top:WHITE ;circle:#FFCC00");
    assertNotNull(design);
    assertEquals("blue;stripe_top:white;circle:#ffcc00", design.text());
    assertEquals(0xF4F4F0, design.at(0.1f, 0.1f));
    assertEquals(0xFFCC00, design.at(0.5f, 0.5f));
    assertEquals(0x2B3F9E, design.at(0.1f, 0.9f));
    // the circle is painted after the stripe, so it covers it where both are
    assertEquals(0xFFCC00, design.at(0.5f, 0.33f));
  }

  @Test
  void aBadDesignSaysWhichPart() {
    assertEquals("", FlagDesign.problem(""));
    assertEquals("teal", FlagDesign.problem("teal;circle:red"));
    assertEquals("blob:red", FlagDesign.problem("blue;blob:red"));
    assertEquals("circle:#12", FlagDesign.problem("blue;circle:#12"));
    assertEquals("circle", FlagDesign.problem("blue;circle"));
    assertNull(FlagDesign.problem("red"));
    assertNull(FlagDesign.parse("blue;blob:red"));
    StringBuilder many = new StringBuilder("red");
    for (int i = 0; i <= FlagDesign.MAX_LAYERS; i++) {
      many.append(";circle:white");
    }
    assertNotNull(FlagDesign.problem(many.toString()));
  }

  @Test
  void aLineOfNothingButSemicolonsIsNotADesign() {
    for (String text : new String[]{";", ";;", " ; "}) {
      assertEquals(text.trim(), FlagDesign.problem(text));
      assertNull(FlagDesign.parse(text));
    }
    assertNull(FlagDesign.problem("blue;"), "a trailing semicolon is let through");
  }

  @Test
  void everyShapeCoversSomeOfTheClothAndNotAllOfIt() {
    for (String shape : FlagDesign.SHAPES) {
      FlagDesign design = FlagDesign.parse("black;" + shape + ":white");
      assertNotNull(design, shape);
      int[] pixels = design.raster(48, 80);
      int white = 0;
      for (int pixel : pixels) {
        assertEquals(0xFF, pixel >>> 24, shape);
        if ((pixel & 0xFF) > 128) {
          white++;
        }
      }
      assertTrue(white > pixels.length / 60 && white < pixels.length * 9 / 10,
          shape + " covers " + white + " of " + pixels.length);
    }
  }

  @Test
  void theStarHasFivePointsAndIsSymmetric() {
    FlagDesign design = FlagDesign.parse("black;star:white");
    assertNotNull(design);
    // the point up is on the centre line; the notch between the two lower points is not
    assertEquals(0xF4F4F0, design.at(0.5f, 0.5f - 0.3f * 0.6f));
    assertEquals(0x18181C, design.at(0.5f, 0.5f + 0.3f * 0.6f));
    for (float v = 0.3f; v < 0.7f; v += 0.02f) {
      for (float u = 0.05f; u < 0.5f; u += 0.03f) {
        assertEquals(design.at(u, v), design.at(1f - u, v), u + "," + v);
      }
    }
  }
}
