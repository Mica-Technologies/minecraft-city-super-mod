package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nullable;
import net.minecraft.util.math.BlockPos;

/**
 * Text rules shared by everything that takes text from a player or writes a position out.
 *
 * @since 2026.12
 */
public final class CsmText {

  /** The section sign, which starts a two character formatting code. */
  private static final char FORMATTING = '\u00a7';

  private CsmText() {
  }

  /**
   * Text a player typed, without formatting codes or control characters. Any language is kept.
   *
   * @param text      the text; {@code null} gives an empty string
   * @param maxLength the most characters to keep
   *
   * @return the start of what is left, trimmed
   */
  public static String clean(@Nullable String text, int maxLength) {
    if (text == null) {
      return "";
    }
    StringBuilder out = new StringBuilder(Math.min(text.length(), maxLength));
    for (int i = 0; i < text.length() && out.length() < maxLength; i++) {
      char c = text.charAt(i);
      if (c == FORMATTING) {
        i++; // and the code after it
      } else if (c >= ' ' && c != 127) {
        out.append(c);
      }
    }
    return out.toString().trim();
  }

  /**
   * Text for a sign whose font has printable ASCII only: every other character is dropped.
   *
   * @param text      the text; {@code null} gives an empty string
   * @param maxLength the most characters to keep
   *
   * @return the start of what is left, trimmed
   */
  public static String cleanAscii(@Nullable String text, int maxLength) {
    if (text == null) {
      return "";
    }
    StringBuilder out = new StringBuilder(Math.min(text.length(), maxLength));
    for (int i = 0; i < text.length() && out.length() < maxLength; i++) {
      char c = text.charAt(i);
      if (c >= ' ' && c < 127) {
        out.append(c);
      }
    }
    return out.toString().trim();
  }

  /** A position as {@code (x,y,z)}, for a message. */
  public static String brackets(BlockPos pos) {
    return "(" + pos.getX() + "," + pos.getY() + "," + pos.getZ() + ")";
  }

  /** A position as {@code x y z}, as a command takes it. */
  public static String coordinates(BlockPos pos) {
    return pos.getX() + " " + pos.getY() + " " + pos.getZ();
  }
}
