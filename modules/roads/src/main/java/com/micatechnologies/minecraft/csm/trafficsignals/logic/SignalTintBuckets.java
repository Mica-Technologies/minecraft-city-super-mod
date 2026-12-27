package com.micatechnologies.minecraft.csm.trafficsignals.logic;

/**
 * Rounds the daylight tint of a lit visor interior to a few steps, so it can be baked into a
 * display list, with the steps of each signal head falling at a different moment.
 *
 * <p>The sun is as bright for one head as for the next, so with the same steps everywhere every
 * head in view would change list, and compile one, on the same frame about twenty times at each
 * dusk and dawn. Each position shifts its steps by its own part of a step instead, which spreads
 * the compiles over the seconds between one step and the next. The colour is never more than half
 * a step from the true one, for any position.</p>
 *
 * @since 2026.12
 */
public final class SignalTintBuckets {

  /** How many steps the tint is rounded to: enough that one step cannot be seen. */
  public static final int BUCKETS = 32;

  private SignalTintBuckets() {
  }

  /**
   * A position's own part of a step.
   *
   * @param packedPos the position, as {@code BlockPos.toLong()} gives it
   *
   * @return 0 inclusive to 1 exclusive, spread evenly over nearby positions
   */
  public static float phaseAt(long packedPos) {
    long mixed = packedPos * 0x9E3779B97F4A7C15L;
    mixed ^= mixed >>> 32;
    mixed *= 0xBF58476D1CE4E5B9L;
    return (mixed >>> 40) / (float) (1 << 24);
  }

  /**
   * The step a tint falls in.
   *
   * @param tint  the tint, 0 to 1
   * @param phase the position's {@link #phaseAt}
   *
   * @return 0 to {@link #BUCKETS} inclusive
   */
  public static int bucketFor(float tint, float phase) {
    int bucket = (int) Math.floor(tint * BUCKETS + phase);
    return Math.max(0, Math.min(BUCKETS, bucket));
  }

  /**
   * The tint a step is drawn with: the middle of the tints that fall in it.
   *
   * @param bucket the step, from {@link #bucketFor}
   * @param phase  the same position's {@link #phaseAt}
   *
   * @return the tint, 0 to 1
   */
  public static float scaleOf(int bucket, float phase) {
    return Math.max(0.0f, Math.min(1.0f, (bucket + 0.5f - phase) / BUCKETS));
  }
}
