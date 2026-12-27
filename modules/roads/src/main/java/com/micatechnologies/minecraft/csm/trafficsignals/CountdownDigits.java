package com.micatechnologies.minecraft.csm.trafficsignals;

import net.minecraft.client.renderer.BufferBuilder;

/**
 * The 7-segment digits of a crosswalk countdown, shared by the current signals and the retired
 * ones. For the BLOCK vertex format, with the white pixel bound.
 *
 * @since 2026.12
 */
final class CountdownDigits {

  // Digit dimensions in block-space units
  static final float HEIGHT = 0.6f;
  static final float WIDTH = 0.22f;
  static final float GAP = 0.04f;

  /** Center of the countdown digit area (in the right half of the signal face). */
  static final float AREA_CENTER_X = 0.24f;

  /** How far each layer stands off the one behind it, to prevent z-fighting. */
  static final float Z_EPSILON = 0.005f;

  /** The lit digits, as RGB: amber/orange (matches real-world countdown modules). */
  static final int LIT = 0xFF8800;

  /** The unlit segments: just brighter than the crosswalk face's base color (#0a0a0a). */
  static final int UNLIT = 0x121212;

  private static final int LIGHTMAP_FULLBRIGHT = 240;

  // 7-segment display: segment rectangles in a 5-wide × 9-tall grid.
  // Gaps between horizontal and vertical segments mimic real LED displays.
  // {x1, y1, x2, y2} where y=0 is top, y=9 is bottom.
  private static final float[][] SEGMENTS = {
      {0.5f, 0.0f, 4.5f, 1.0f},   // a: top
      {3.8f, 0.5f, 5.0f, 4.2f},   // b: upper right
      {3.8f, 4.8f, 5.0f, 8.5f},   // c: lower right
      {0.5f, 8.0f, 4.5f, 9.0f},   // d: bottom
      {0.0f, 4.8f, 1.2f, 8.5f},   // e: lower left
      {0.0f, 0.5f, 1.2f, 4.2f},   // f: upper left
      {0.5f, 4.0f, 4.5f, 5.0f},   // g: middle
  };

  // Which segments are lit for digits 0-9 (a,b,c,d,e,f,g)
  private static final boolean[][] DIGIT_SEGMENTS = {
      {true,  true,  true,  true,  true,  true,  false}, // 0
      {false, true,  true,  false, false, false, false}, // 1
      {true,  true,  false, true,  true,  false, true},  // 2
      {true,  true,  true,  true,  false, false, true},  // 3
      {false, true,  true,  false, false, true,  true},  // 4
      {true,  false, true,  true,  false, true,  true},  // 5
      {true,  false, true,  true,  true,  true,  true},  // 6
      {true,  true,  true,  false, false, false, false}, // 7
      {true,  true,  true,  true,  true,  true,  true},  // 8
      {true,  true,  true,  true,  false, true,  true},  // 9
  };

  private CountdownDigits() {
  }

  /**
   * Adds the lit segments of a digit, at full brightness.
   *
   * @param digit    0-9
   * @param x        left edge
   * @param y        bottom edge
   * @param w        digit width
   * @param h        digit height
   * @param mirrored whether X runs right to left for the viewer, as in a signal's model space
   * @param rgb      the colour
   */
  static void add(BufferBuilder buffer, int digit, float x, float y, float w, float h, float z,
      boolean mirrored, int rgb) {
    boolean[] lit = DIGIT_SEGMENTS[digit];
    for (int s = 0; s < 7; s++) {
      if (!lit[s]) continue;
      float[] seg = SEGMENTS[s];

      // From the 5x9 grid, whose Y runs down.
      float x1 = x + ((mirrored ? 5f - seg[2] : seg[0]) / 5f) * w;
      float x2 = x + ((mirrored ? 5f - seg[0] : seg[2]) / 5f) * w;
      float y1 = y + (1f - seg[3] / 9f) * h;
      float y2 = y + (1f - seg[1] / 9f) * h;

      vertex(buffer, x1, y1, z, rgb);
      vertex(buffer, x2, y1, z, rgb);
      vertex(buffer, x2, y2, z, rgb);
      vertex(buffer, x1, y2, z, rgb);
    }
  }

  private static void vertex(BufferBuilder buffer, float x, float y, float z, int rgb) {
    buffer.pos(x, y, z).color(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, 255)
        .tex(0.5f, 0.5f).lightmap(LIGHTMAP_FULLBRIGHT, LIGHTMAP_FULLBRIGHT).endVertex();
  }
}
