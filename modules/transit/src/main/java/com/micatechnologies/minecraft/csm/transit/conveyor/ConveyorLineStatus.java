package com.micatechnologies.minecraft.csm.transit.conveyor;

/**
 * What a line status panel shows, worked out once a second ({@link #SAMPLE_TICKS}) from the
 * line's motion, its emergency stop and start-up warning, and the occupancy index for the belt
 * cell the panel watches ({@link ConveyorSensors}). Pure, so it is tested without a world.
 *
 * <ul>
 *   <li>The state: {@link State#ESTOP} over everything; then {@link State#JAMMED}, when the line
 *   runs but the watched cell has stayed occupied with no new item arriving for
 *   {@link #JAM_SECONDS} (an item that is not moving); then starting (warning), stopped,
 *   reversed or running.</li>
 *   <li>Items a minute through the watched cell: the items that entered it in the last minute,
 *   counted in twelve five-second buckets. And the running total since the panel loaded.</li>
 * </ul>
 *
 * @since 2026.12
 */
public final class ConveyorLineStatus {

  public static final int SAMPLE_TICKS = 20;
  public static final int JAM_SECONDS = 10;
  private static final int BUCKETS = 12;
  private static final int BUCKET_SAMPLES = 5;

  /** What the line is doing. */
  public enum State {
    RUNNING, REVERSED, STOPPED, STARTING, ESTOP, JAMMED;

    public static State of(int ordinal) {
      State[] all = values();
      return ordinal >= 0 && ordinal < all.length ? all[ordinal] : STOPPED;
    }

    public String key() {
      return name().toLowerCase(java.util.Locale.ROOT);
    }
  }

  private final int[] buckets = new int[BUCKETS];
  private int bucket;
  private int samplesInBucket;
  private boolean started;
  private int lastEntered;
  private int stillSamples;
  private long total;

  private State state = State.STOPPED;
  private int perMinute;

  public State getState() {
    return state;
  }

  public int getPerMinute() {
    return perMinute;
  }

  public long getTotal() {
    return total;
  }

  /**
   * One sample, every {@link #SAMPLE_TICKS}.
   *
   * @param motion   the watched cell's motion
   * @param estop    whether an emergency stop holds the line
   * @param starting whether the line is in its start-up warning
   * @param occupied whether the watched cell is occupied
   * @param entered  the watched cell's running entry count
   *
   * @return whether anything shown changed
   */
  public boolean sample(ConveyorStartSequence.Motion motion, boolean estop, boolean starting,
      boolean occupied, int entered) {
    if (!started) {
      started = true;
      lastEntered = entered;
    }
    int fresh = Math.max(0, entered - lastEntered);
    lastEntered = entered;
    total += fresh;
    buckets[bucket] += fresh;
    if (++samplesInBucket >= BUCKET_SAMPLES) {
      samplesInBucket = 0;
      bucket = (bucket + 1) % BUCKETS;
      buckets[bucket] = 0;
    }
    int sum = 0;
    for (int b : buckets) {
      sum += b;
    }
    boolean running = motion == ConveyorStartSequence.Motion.FORWARD
        || motion == ConveyorStartSequence.Motion.REVERSE;
    stillSamples = running && occupied && fresh == 0 ? stillSamples + 1 : 0;

    State next;
    if (estop) {
      next = State.ESTOP;
    } else if (stillSamples * SAMPLE_TICKS >= JAM_SECONDS * 20) {
      next = State.JAMMED;
    } else if (starting) {
      next = State.STARTING;
    } else if (motion == ConveyorStartSequence.Motion.REVERSE) {
      next = State.REVERSED;
    } else if (running) {
      next = State.RUNNING;
    } else {
      next = State.STOPPED;
    }
    boolean changed = next != state || sum != perMinute || fresh > 0;
    state = next;
    perMinute = sum;
    return changed;
  }

  /** Sets what the client was sent. */
  public void show(State state, int perMinute, long total) {
    this.state = state;
    this.perMinute = perMinute;
    this.total = total;
  }
}
