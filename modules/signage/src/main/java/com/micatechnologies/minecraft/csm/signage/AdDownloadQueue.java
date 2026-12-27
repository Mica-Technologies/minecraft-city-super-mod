package com.micatechnologies.minecraft.csm.signage;

import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * The server ads a client is waiting for: which to ask for next, when, and what has arrived of the
 * one on its way. One download at a time.
 *
 * <p>The server refuses a request that follows the last too closely, so requests are kept
 * {@link #GAP_MILLIS} apart, and a refusal is asked again a little later before the ad is given up
 * on. Pure Java, with the time passed in.</p>
 *
 * @since 2026.12
 */
final class AdDownloadQueue {

  /** The time between two requests: a little over the server's own minimum. */
  static final long GAP_MILLIS = ServerAdSync.MIN_GAP_MILLIS + 50;
  /** How long after a refusal to ask again. */
  static final long REFUSED_MILLIS = 1000;
  /** How many refusals in a row give an ad up. */
  static final int MAX_REFUSALS = 3;
  /** How long a download may go without a piece arriving before it is asked for again. */
  static final long STALL_MILLIS = 30_000;

  /** What became of a piece. */
  enum Result {
    /** Not of the download in flight. */
    IGNORED,
    /** Taken; more to come. */
    MORE,
    /** The file is whole: {@link #take} it. */
    DONE,
    /** Refused; it will be asked for again. */
    REFUSED,
    /** Refused too often. */
    GIVEN_UP,
    /** Out of order or the wrong size. */
    BROKEN
  }

  private final Set<Integer> wanted = new LinkedHashSet<>();
  private final Map<Integer, Integer> refusals = new HashMap<>();
  private int current = -1;
  private long lastProgress;
  private long nextRequest;
  private ByteArrayOutputStream received = new ByteArrayOutputStream();

  /** Queues ad {@code index}, unless it is queued or on its way already. */
  void want(int index) {
    if (index != current) {
      wanted.add(index);
    }
  }

  /**
   * The ad to ask the server for now, or -1 for none. The answer is taken to have been asked for.
   */
  int next(long now) {
    if (current >= 0) {
      if (now - lastProgress < STALL_MILLIS) {
        return -1;
      }
      // Nothing has come for a long while: let the others go first, then ask again.
      wanted.add(current);
      current = -1;
    }
    if (wanted.isEmpty() || now < nextRequest) {
      return -1;
    }
    Integer first = wanted.iterator().next();
    wanted.remove(first);
    current = first;
    received = new ByteArrayOutputStream();
    lastProgress = now;
    nextRequest = now + GAP_MILLIS;
    return current;
  }

  /**
   * A piece of ad {@code index}'s file arriving.
   *
   * @param expected the file's length by the catalogue
   */
  Result chunk(int index, int offset, int total, byte[] bytes, int expected, long now) {
    if (index != current) {
      return Result.IGNORED;
    }
    if (total == 0) {
      current = -1;
      nextRequest = now + REFUSED_MILLIS;
      if (refusals.merge(index, 1, Integer::sum) >= MAX_REFUSALS) {
        refusals.remove(index);
        return Result.GIVEN_UP;
      }
      wanted.add(index);
      return Result.REFUSED;
    }
    if (total != expected || offset != received.size() || offset + bytes.length > total) {
      current = -1;
      return Result.BROKEN;
    }
    received.write(bytes, 0, bytes.length);
    lastProgress = now;
    if (received.size() < total) {
      return Result.MORE;
    }
    current = -1;
    refusals.remove(index);
    return Result.DONE;
  }

  /** The file just finished. */
  byte[] take() {
    byte[] file = received.toByteArray();
    received = new ByteArrayOutputStream();
    return file;
  }

  void clear() {
    wanted.clear();
    refusals.clear();
    current = -1;
    nextRequest = 0;
    received = new ByteArrayOutputStream();
  }
}
