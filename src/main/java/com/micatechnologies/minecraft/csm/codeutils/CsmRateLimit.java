package com.micatechnologies.minecraft.csm.codeutils;

/**
 * Lets something happen at most so many times in any stretch of a given length: a short burst goes
 * through whole, a steady stream is thinned.
 *
 * <p>Time is whatever the caller counts in, milliseconds or ticks, as long as the length and every
 * {@link #allow} use the same. Not thread safe.</p>
 *
 * @since 2026.12
 */
public final class CsmRateLimit {

  private final long length;
  /** When the last allowed ones happened, as a ring; {@code next} is the oldest. */
  private final long[] times;
  private int next;
  private int used;

  /**
   * Creates a limit of {@code most} times in any {@code length}.
   *
   * @param most   how many are let through in one stretch, at least 1
   * @param length how long the stretch is
   */
  public CsmRateLimit(int most, long length) {
    this.times = new long[Math.max(1, most)];
    this.length = length;
  }

  /**
   * Asks for one more now, and counts it if it is let through.
   *
   * @param now the time; one earlier than the last counts as a clock put back, and starts afresh
   *
   * @return whether it may happen
   */
  public boolean allow(long now) {
    if (used > 0 && now < times[(next + times.length - 1) % times.length]) {
      used = 0;
    }
    if (used == times.length && now - times[next] < length) {
      return false;
    }
    times[next] = now;
    next = (next + 1) % times.length;
    used = Math.min(used + 1, times.length);
    return true;
  }
}
