package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import net.minecraft.nbt.NBTTagCompound;

/**
 * The countdown of a crosswalk signal. It learns the pedestrian clearance phase's duration by
 * measuring the first clearance interval, then counts down on the ones after it, as real-world
 * countdown pedestrian signal modules do. Runs on the server; the clients get it by NBT.
 *
 * @since 2026.12
 */
public final class CrosswalkCountdown {

  private static final int WALK = AbstractBlockControllableSignal.SIGNAL_GREEN;
  private static final int CLEARANCE = AbstractBlockControllableSignal.SIGNAL_YELLOW;

  /**
   * Tolerance in ticks for clearance duration verification. If the actual clearance
   * differs from the learned value by more than this, the learned value is reset and
   * a new learning cycle begins — matching real-world countdown module behavior.
   * Controller timing options are in whole seconds, so 30 ticks (1.5s) gives enough
   * margin for minor tick-level variation between cycles while still detecting real
   * timing changes.
   */
  private static final int VERIFY_TOLERANCE_TICKS = 30;

  // Short NBT keys, and the long ones they replaced, which are read but never written.
  private static final String KEY_LEARNED = "lCT";
  private static final String KEY_COUNTDOWN = "cCd";
  private static final String KEY_LAST_COLOR = "lCS";
  private static final String KEY_MEASURING = "ms";
  private static final String KEY_MEASURE_TICKS = "mTk";
  private static final String KEY_VERIFYING = "vf";
  private static final String KEY_VERIFY_TICKS = "vTk";
  private static final String LEGACY_KEY_LEARNED = "learnedClearanceTicks";
  private static final String LEGACY_KEY_COUNTDOWN = "currentCountdown";
  private static final String LEGACY_KEY_LAST_COLOR = "lastColorState";
  private static final String LEGACY_KEY_MEASURING = "measuring";
  private static final String LEGACY_KEY_MEASURE_TICKS = "measureTicks";
  private static final String LEGACY_KEY_VERIFYING = "verifying";
  private static final String LEGACY_KEY_VERIFY_TICKS = "verifyTicks";

  /** The clearance's length, or zero or less while it is not known. */
  private int learnedTicks = -1;
  private int countdown = -1;
  private int lastColor = -1;
  private boolean measuring;
  private int measureTicks;
  private boolean verifying;
  private int verifyTicks;

  public void readNBT(NBTTagCompound compound) {
    learnedTicks = LegacyNbt.readInt(compound, KEY_LEARNED, LEGACY_KEY_LEARNED);
    countdown = LegacyNbt.readInt(compound, KEY_COUNTDOWN, LEGACY_KEY_COUNTDOWN);
    lastColor = LegacyNbt.readInt(compound, KEY_LAST_COLOR, LEGACY_KEY_LAST_COLOR);
    measuring = LegacyNbt.readBool(compound, KEY_MEASURING, LEGACY_KEY_MEASURING);
    measureTicks = LegacyNbt.readInt(compound, KEY_MEASURE_TICKS, LEGACY_KEY_MEASURE_TICKS);
    verifying = LegacyNbt.readBool(compound, KEY_VERIFYING, LEGACY_KEY_VERIFYING);
    verifyTicks = LegacyNbt.readInt(compound, KEY_VERIFY_TICKS, LEGACY_KEY_VERIFY_TICKS);

    // Strip the long keys so the next save holds only the short ones
    compound.removeTag(LEGACY_KEY_LEARNED);
    compound.removeTag(LEGACY_KEY_COUNTDOWN);
    compound.removeTag(LEGACY_KEY_LAST_COLOR);
    compound.removeTag(LEGACY_KEY_MEASURING);
    compound.removeTag(LEGACY_KEY_MEASURE_TICKS);
    compound.removeTag(LEGACY_KEY_VERIFYING);
    compound.removeTag(LEGACY_KEY_VERIFY_TICKS);
  }

  public void writeNBT(NBTTagCompound compound) {
    compound.setInteger(KEY_LEARNED, learnedTicks);
    compound.setInteger(KEY_COUNTDOWN, countdown);
    compound.setInteger(KEY_LAST_COLOR, lastColor);
    compound.setBoolean(KEY_MEASURING, measuring);
    compound.setInteger(KEY_MEASURE_TICKS, measureTicks);
    compound.setBoolean(KEY_VERIFYING, verifying);
    compound.setInteger(KEY_VERIFY_TICKS, verifyTicks);
  }

  /**
   * The learned clearance in a signal's saved NBT, or -1 if it has none: for a block that is
   * replaced by another kind of crosswalk signal and hands its timing on.
   */
  public static int readLearnedTicks(NBTTagCompound compound) {
    if (compound == null
        || !compound.hasKey(KEY_LEARNED) && !compound.hasKey(LEGACY_KEY_LEARNED)) {
      return -1;
    }
    return LegacyNbt.readInt(compound, KEY_LEARNED, LEGACY_KEY_LEARNED);
  }

  public void setLearnedTicks(int ticks) {
    learnedTicks = ticks;
  }

  /** Whether a clearance duration has been learned yet. */
  public boolean hasLearnedTiming() {
    return learnedTicks > 0;
  }

  /** Seconds left; 0 when it has just run out, -1 when no countdown is active. */
  public int getSeconds() {
    return countdown;
  }

  /**
   * Runs one game tick.
   *
   * @param color     the signal colour the block shows now
   * @param worldTime the world's total time
   *
   * @return whether anything worth saving and sending to the clients changed
   */
  public boolean tick(int color, long worldTime) {
    boolean changed = false;
    if (color != lastColor) {
      changed = onColorChanged(lastColor, color);
      lastColor = color;
    }
    if (color == CLEARANCE) {
      if (measuring) {
        measureTicks++;
      }
      if (verifying) {
        verifyTicks++;
      }
      if (countdown > 0 && worldTime % 20 == 0) {
        countdown--;
        changed = true;
      }
    }
    return changed;
  }

  private boolean onColorChanged(int oldColor, int newColor) {
    if (newColor == CLEARANCE) {
      if (oldColor != WALK) {
        return false;
      }
      if (hasLearnedTiming()) {
        // Count down, and check the actual duration against the learned one
        countdown = learnedTicks / 20;
        verifying = true;
        verifyTicks = 0;
      } else {
        // First cycle: measure the clearance duration
        countdown = -1;
        measuring = true;
        measureTicks = 0;
      }
      return true;
    }

    // Only a clearance that ended in don't walk or off ran its whole length. One that went back
    // to walk was recycled by the controller because demand dropped: normal operation, so what
    // was measured is dropped and the learned timing kept.
    if (oldColor == CLEARANCE && newColor != WALK) {
      if (measuring) {
        learnedTicks = roundToHalfSecond(measureTicks);
      } else if (verifying && Math.abs(roundToHalfSecond(verifyTicks) - learnedTicks)
          > VERIFY_TOLERANCE_TICKS) {
        // Duration changed significantly — reset and re-learn next cycle
        learnedTicks = -1;
      }
    }
    boolean changed = oldColor == CLEARANCE || measuring || verifying || countdown != -1;
    measuring = false;
    measureTicks = 0;
    verifying = false;
    verifyTicks = 0;
    countdown = -1;
    return changed;
  }

  /**
   * Rounds a tick count to the nearest 10 ticks (0.5 seconds). This stabilizes the
   * learned clearance duration against minor tick-level variation between cycles,
   * since controller phase timing is configured in whole-second increments.
   */
  private static int roundToHalfSecond(int ticks) {
    return ((ticks + 5) / 10) * 10;
  }
}
