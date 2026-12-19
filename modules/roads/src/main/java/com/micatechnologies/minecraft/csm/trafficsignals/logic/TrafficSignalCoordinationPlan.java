package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import net.minecraft.nbt.NBTTagCompound;

/**
 * Coordination settings for {@code ADVANCED} mode: cycle length, offset, the coordinated phase set,
 * and per-phase split times. When {@link TrafficSignalCoordinationMode#COORDINATED} is active, the
 * controller runs on a fixed background cycle derived from world time + offset; non-coordinated
 * phases are bounded by force-off points computed from the splits, while coordinated phases rest in
 * green and yield only within their permissive windows.
 *
 * <p>Splits are stored indexed by phase number (1-8) with index 0 unused, for direct lookup. All
 * times are in game ticks (20 ticks = 1 second).
 *
 * @author Mica Technologies
 * @since 2026.6
 */
public class TrafficSignalCoordinationPlan {

  /** Default cycle length: 90 seconds. */
  public static final long DEFAULT_CYCLE_LENGTH = 1800L;

  private static final String K_MODE = "md";
  private static final String K_CYCLE = "cy";
  private static final String K_OFFSET = "of";
  private static final String K_COORD_PHASES = "cp";
  private static final String K_SPLITS = "sp";
  /** The omitted phase numbers, as an int array (like {@code cp}); absent when none. */
  private static final String K_OMITTED = "om";
  /** The phases that time MAX 2 in this pattern, as an int array; absent when none. */
  private static final String K_MAX2 = "m2";
  /**
   * The recall overrides, one int a phase slot (index 0 unused): -1 as programmed, else a
   * {@link TrafficSignalRecallMode} ordinal. Absent when no phase is overridden.
   */
  private static final String K_RECALL = "rc";

  /** Number of phase slots (index 0 unused; phases 1-8). */
  private static final int SPLIT_SLOTS = 9;

  private TrafficSignalCoordinationMode mode = TrafficSignalCoordinationMode.FREE;
  private long cycleLength = DEFAULT_CYCLE_LENGTH;
  private long offset = 0L;
  /** Phase numbers that are coordinated (rest in green). Default {2, 6}. */
  private int[] coordinatedPhases = new int[] {2, 6};
  /** Per-phase split in ticks, indexed by phase number; 0 = unset/auto. */
  private final long[] splits = new long[SPLIT_SLOTS];
  /** Phases this pattern omits, as a bit mask (bit {@code n} = phase {@code n}); 0 = none. */
  private int omittedPhases = 0;
  /** Phases that time MAX 2 while this pattern runs, as a bit mask; 0 = none. */
  private int max2Phases = 0;
  /** Per-phase recall while this pattern runs; {@code null} = as the phase is programmed. */
  private final TrafficSignalRecallMode[] recallOverride =
      new TrafficSignalRecallMode[SPLIT_SLOTS];

  public TrafficSignalCoordinationMode getMode() {
    return mode;
  }

  public void setMode(TrafficSignalCoordinationMode mode) {
    this.mode = mode;
  }

  public boolean isCoordinated() {
    return mode == TrafficSignalCoordinationMode.COORDINATED;
  }

  public long getCycleLength() {
    return cycleLength;
  }

  public void setCycleLength(long cycleLength) {
    this.cycleLength = Math.max(1L, cycleLength);
  }

  public long getOffset() {
    return offset;
  }

  public void setOffset(long offset) {
    this.offset = offset;
  }

  public int[] getCoordinatedPhases() {
    return coordinatedPhases;
  }

  public void setCoordinatedPhases(int[] coordinatedPhases) {
    this.coordinatedPhases = coordinatedPhases == null ? new int[0] : coordinatedPhases;
  }

  public boolean isCoordinatedPhase(int phaseNumber) {
    for (int p : coordinatedPhases) {
      if (p == phaseNumber) {
        return true;
      }
    }
    return false;
  }

  /**
   * @param phaseNumber the phase number (1-8)
   *
   * @return the configured split for the phase in ticks, or 0 if unset.
   */
  public long getSplit(int phaseNumber) {
    if (phaseNumber < 1 || phaseNumber >= SPLIT_SLOTS) {
      return 0L;
    }
    return splits[phaseNumber];
  }

  public void setSplit(int phaseNumber, long ticks) {
    if (phaseNumber >= 1 && phaseNumber < SPLIT_SLOTS) {
      splits[phaseNumber] = Math.max(0L, ticks);
    }
  }

  /**
   * Whether this pattern omits a phase: while the pattern runs the phase is not called and not
   * served, as if it were disabled, and every other pattern serves it as usual (the ASC/3 split
   * table's OMT mode). A free pattern can omit phases too.
   *
   * @param phaseNumber the phase number (1-8)
   *
   * @return whether the phase is omitted while this pattern runs
   */
  public boolean isPhaseOmitted(int phaseNumber) {
    return phaseNumber >= 1 && phaseNumber < SPLIT_SLOTS
        && (omittedPhases & (1 << phaseNumber)) != 0;
  }

  public void setPhaseOmitted(int phaseNumber, boolean omitted) {
    if (phaseNumber >= 1 && phaseNumber < SPLIT_SLOTS) {
      omittedPhases = omitted
          ? omittedPhases | (1 << phaseNumber) : omittedPhases & ~(1 << phaseNumber);
    }
  }

  /** @return the omitted phases as a bit mask: bit {@code n} set means phase {@code n}. */
  public int getOmittedPhaseMask() {
    return omittedPhases;
  }

  /** @return the omitted phase numbers, ascending. */
  public int[] getOmittedPhases() {
    int[] out = new int[Integer.bitCount(omittedPhases)];
    int i = 0;
    for (int n = 1; n < SPLIT_SLOTS; n++) {
      if (isPhaseOmitted(n)) {
        out[i++] = n;
      }
    }
    return out;
  }

  public void setOmittedPhases(int[] phaseNumbers) {
    omittedPhases = 0;
    if (phaseNumbers != null) {
      for (int n : phaseNumbers) {
        setPhaseOmitted(n, true);
      }
    }
  }

  /**
   * Whether a phase times its MAX 2 in place of its MAX 1 while this pattern runs (the ASC/3
   * pattern's MAX 2 select). A phase with no MAX 2 set (0) keeps MAX 1 whatever this says. A
   * coordinated pattern already times MAX 2 on every phase that has one.
   *
   * @param phaseNumber the phase number (1-8)
   *
   * @return whether the pattern selects MAX 2 for the phase
   */
  public boolean isMax2Phase(int phaseNumber) {
    return phaseNumber >= 1 && phaseNumber < SPLIT_SLOTS
        && (max2Phases & (1 << phaseNumber)) != 0;
  }

  public void setMax2Phase(int phaseNumber, boolean max2) {
    if (phaseNumber >= 1 && phaseNumber < SPLIT_SLOTS) {
      max2Phases = max2 ? max2Phases | (1 << phaseNumber) : max2Phases & ~(1 << phaseNumber);
    }
  }

  /** @return the phase numbers that time MAX 2 in this pattern, ascending. */
  public int[] getMax2Phases() {
    int[] out = new int[Integer.bitCount(max2Phases)];
    int i = 0;
    for (int n = 1; n < SPLIT_SLOTS; n++) {
      if (isMax2Phase(n)) {
        out[i++] = n;
      }
    }
    return out;
  }

  public void setMax2Phases(int[] phaseNumbers) {
    max2Phases = 0;
    if (phaseNumbers != null) {
      for (int n : phaseNumbers) {
        setMax2Phase(n, true);
      }
    }
  }

  /**
   * The recall a phase has while this pattern runs, where the pattern says: minimum recall on
   * the side street in the peak and none at night, say.
   *
   * @param phaseNumber the phase number (1-8)
   *
   * @return the pattern's recall for the phase, or {@code null} when the phase keeps its own
   */
  public TrafficSignalRecallMode getRecallOverride(int phaseNumber) {
    return phaseNumber >= 1 && phaseNumber < SPLIT_SLOTS ? recallOverride[phaseNumber] : null;
  }

  /**
   * @param phaseNumber the phase number (1-8)
   * @param mode        the recall while this pattern runs, or {@code null} for the phase's own
   */
  public void setRecallOverride(int phaseNumber, TrafficSignalRecallMode mode) {
    if (phaseNumber >= 1 && phaseNumber < SPLIT_SLOTS) {
      recallOverride[phaseNumber] = mode;
    }
  }

  /** @return whether this pattern overrides any phase's recall. */
  public boolean hasRecallOverrides() {
    for (TrafficSignalRecallMode mode : recallOverride) {
      if (mode != null) {
        return true;
      }
    }
    return false;
  }

  // region: NBT

  public NBTTagCompound toNBT() {
    NBTTagCompound c = new NBTTagCompound();
    c.setInteger(K_MODE, mode.toNBT());
    c.setLong(K_CYCLE, cycleLength);
    c.setLong(K_OFFSET, offset);
    c.setIntArray(K_COORD_PHASES, coordinatedPhases);
    // Store splits as a long array via the underlying NBT long-array support.
    NBTTagCompound splitsTag = new NBTTagCompound();
    for (int i = 1; i < SPLIT_SLOTS; i++) {
      if (splits[i] > 0L) {
        splitsTag.setLong(String.valueOf(i), splits[i]);
      }
    }
    c.setTag(K_SPLITS, splitsTag);
    // Written only when a phase is omitted, so a plan that omits nothing saves as it always has.
    if (omittedPhases != 0) {
      c.setIntArray(K_OMITTED, getOmittedPhases());
    }
    // As the omits: written only when set.
    if (max2Phases != 0) {
      c.setIntArray(K_MAX2, getMax2Phases());
    }
    if (hasRecallOverrides()) {
      int[] rc = new int[SPLIT_SLOTS];
      for (int i = 0; i < SPLIT_SLOTS; i++) {
        rc[i] = recallOverride[i] == null ? -1 : recallOverride[i].toNBT();
      }
      c.setIntArray(K_RECALL, rc);
    }
    return c;
  }

  public static TrafficSignalCoordinationPlan fromNBT(NBTTagCompound c) {
    TrafficSignalCoordinationPlan p = new TrafficSignalCoordinationPlan();
    p.mode = TrafficSignalCoordinationMode.fromNBT(c.getInteger(K_MODE));
    p.cycleLength = c.hasKey(K_CYCLE) ? c.getLong(K_CYCLE) : DEFAULT_CYCLE_LENGTH;
    p.offset = c.getLong(K_OFFSET);
    if (c.hasKey(K_COORD_PHASES)) {
      p.coordinatedPhases = c.getIntArray(K_COORD_PHASES);
    }
    if (c.hasKey(K_SPLITS)) {
      NBTTagCompound splitsTag = c.getCompoundTag(K_SPLITS);
      for (int i = 1; i < SPLIT_SLOTS; i++) {
        String key = String.valueOf(i);
        if (splitsTag.hasKey(key)) {
          p.splits[i] = splitsTag.getLong(key);
        }
      }
    }
    if (c.hasKey(K_OMITTED)) {
      p.setOmittedPhases(c.getIntArray(K_OMITTED));
    }
    if (c.hasKey(K_MAX2)) {
      p.setMax2Phases(c.getIntArray(K_MAX2));
    }
    if (c.hasKey(K_RECALL)) {
      int[] rc = c.getIntArray(K_RECALL);
      for (int i = 1; i < SPLIT_SLOTS && i < rc.length; i++) {
        p.recallOverride[i] = rc[i] < 0 ? null : TrafficSignalRecallMode.fromNBT(rc[i]);
      }
    }
    return p;
  }

  // endregion
}
