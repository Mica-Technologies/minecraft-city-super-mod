package com.micatechnologies.minecraft.csm.trafficaccessories;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.util.math.BlockPos;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * One counter that says "something a signal's mounting is derived from has changed".
 *
 * <p>A signal head works out where it hangs from the blocks round it: the span wire hanger over
 * it, the pole-top mount under its column, a cluster pedestal beside it. The hardware works out
 * the same from the heads. None of that changes from frame to frame, so every reading is cached;
 * the question is when a cached reading stops being true.
 *
 * <p>The readings used to expire on a timer, once a second each. That cost a re-derivation per
 * head per second for answers that almost never changed, and it was wrong for up to a second
 * whenever one did. The visible case: a chunk arriving creates the head's tile entity, the game
 * asks for its collision box at once, and the reading taken then finds a hanger that has not
 * received its span yet. That zero was then kept for a second, so a player approaching a span saw
 * every head on it hang low and then jump up.
 *
 * <p>Now each reading is stamped with this counter, and everything a reading depends on advances
 * it when it appears, goes or changes: a span wire attachment's span and style, a hanger's reading
 * of what it carries, a cluster's claimed columns, a head loading, unloading or changing shape, a
 * cluster pedestal. A reading is good while its stamp is the current value.
 *
 * <p>One counter for everything, on purpose. The alternative is each block finding the particular
 * heads it affects, which is a list of reach rules that has to match the readers' own rules exactly
 * and fails silently when it does not. The events here are rare (a chunk with signal hardware
 * loading, a builder placing a block), a re-derivation is a few tile entity lookups, and a head
 * re-derives at most once however many events arrive before it is next asked.
 *
 * <p>Shared by the client and the integrated server, which is harmless: an advance on one side
 * costs the other one re-derivation. Read from chunk build threads as well as the main thread
 * (a head's bounding box is asked for there), which is why a reader takes the counter
 * <em>before</em> it derives and keeps the stamp with the value in one object.
 *
 * <p>A reading also expires after {@link #FALLBACK_TICKS}, as a net under an input that advances
 * nothing (a block with no tile entity changing where no head hears it). That should never find a
 * different answer; when it does, {@link #noteFallbackCorrection} says so in the log.
 */
public final class SignalMountEpoch {

  private static final Logger LOGGER = LogManager.getLogger("csm-signal-mount");

  private static final AtomicInteger EPOCH = new AtomicInteger();

  /**
   * How long a reading is trusted with no advance, in ticks. Ten seconds; each block adds up to
   * {@link #STAGGER_MASK} ticks of its own so the heads of one intersection, which all loaded in
   * the same tick, do not all re-derive in the same frame.
   */
  public static final long FALLBACK_TICKS = 200L;

  private static final int STAGGER_MASK = 63;

  private static final AtomicInteger FALLBACK_CORRECTIONS = new AtomicInteger();

  /** How many readings have been derived this session, for {@link #stats()}. */
  private static final AtomicLong READINGS = new AtomicLong();

  /** How many fallback corrections are written to the log before it goes quiet. */
  private static final int LOGGED_CORRECTIONS = 8;

  private SignalMountEpoch() {
  }

  /** The current value. Take it before deriving, and keep it with what was derived. */
  public static int current() {
    return EPOCH.get();
  }

  /**
   * {@link #current()}, for a caller about to derive a reading: also counts the derivation, which
   * is what {@code /csm signal mounts} reports.
   */
  public static int beginReading() {
    READINGS.incrementAndGet();
    return EPOCH.get();
  }

  /** Says that something a mounting is derived from has appeared, gone or changed. */
  public static void advance() {
    EPOCH.incrementAndGet();
  }

  /**
   * Whether a reading is still good.
   *
   * @param stamp    {@link #current()} as it was before the reading was derived
   * @param readTick the world time it was derived at, or {@link Long#MIN_VALUE} for never
   * @param now      the world time now
   * @param pos      the block the reading belongs to, for its share of the stagger
   *
   * @return true when nothing has advanced since and the fallback is not due
   */
  public static boolean isFresh(int stamp, long readTick, long now, BlockPos pos) {
    if (stamp != EPOCH.get() || readTick == Long.MIN_VALUE || now < readTick) {
      return false;
    }
    return now - readTick < FALLBACK_TICKS + (pos.hashCode() & STAGGER_MASK);
  }

  /**
   * Records that the fallback found a different answer: something changed a mounting without
   * advancing the counter. A caller knows that is what happened when the reading it held carries
   * the stamp it has just taken. The first few are logged, with what was read and where.
   */
  public static void noteFallbackCorrection(String what, BlockPos pos) {
    int count = FALLBACK_CORRECTIONS.incrementAndGet();
    if (count <= LOGGED_CORRECTIONS) {
      LOGGER.warn("A signal mounting changed with no notice ({} at {}); it was drawn stale for up "
          + "to {} seconds. Please report this with what was placed or broken.", what, pos,
          (FALLBACK_TICKS + STAGGER_MASK) / 20);
    }
  }

  /** How many times the fallback has found a different answer this session. */
  public static int fallbackCorrections() {
    return FALLBACK_CORRECTIONS.get();
  }

  /**
   * One line for {@code /csm signal mounts}: how often something changed, how many readings that
   * cost, and whether the fallback ever had to correct one. Counts this JVM, so in single player
   * both the client's and the integrated server's.
   */
  public static String stats() {
    return "Signal mountings this session: " + EPOCH.get() + " changes noticed, "
        + READINGS.get() + " readings derived, " + FALLBACK_CORRECTIONS.get()
        + " corrected by the " + FALLBACK_TICKS / 20 + " s fallback (should be 0).";
  }
}
