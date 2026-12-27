package com.micatechnologies.minecraft.csm.trafficsignals;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Turns signal timings, which are kept in ticks, into the seconds a player reads and types, and
 * back. Every tick count survives the round trip, and neither direction depends on the system
 * language: a point is always shown, and a point or a comma is accepted.
 *
 * @since 2026.12
 */
final class SignalTimeFormat {

  /** Returned by {@link #secondsToTicks} for text that is not a time. */
  static final long INVALID = -1L;

  private static final Pattern SECONDS = Pattern.compile("\\d+([.,]\\d*)?|[.,]\\d+");

  private SignalTimeFormat() {
  }

  /**
   * @param ticks a duration in ticks
   *
   * @return the duration in seconds with no trailing zeros, such as {@code "15"} or {@code "1.75"}
   */
  static String ticksToSeconds(long ticks) {
    // One tick is 0.05 s, so hundredths of a second hold any tick count exactly.
    return BigDecimal.valueOf(ticks * 5L, 2).stripTrailingZeros().toPlainString();
  }

  /**
   * @param text a time in seconds, with a point or a comma
   *
   * @return the nearest number of ticks, or {@link #INVALID} if the text is not a time
   */
  static long secondsToTicks(String text) {
    String trimmed = text.trim();
    if (!SECONDS.matcher(trimmed).matches()) {
      return INVALID;
    }
    return Math.round(Double.parseDouble(trimmed.replace(',', '.')) * 20.0);
  }
}
