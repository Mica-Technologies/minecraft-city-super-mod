package com.micatechnologies.minecraft.csm.transit.conveyor;

import net.minecraft.nbt.NBTTagCompound;

/**
 * What a photo-eye outputs, from what its beam sees. Pure: the tile entity feeds it, every
 * {@link #CHECK_EVERY} ticks, whether the beam is blocked and the running count of items that
 * have crossed into the watched cell ({@link ConveyorSensors}), and it answers on or off.
 *
 * <ul>
 *   <li>{@link Mode#PULSE}: one pulse ({@link #PULSE_TICKS} on, as long off) for each item that
 *   passes, queued if several pass at once, so a comparator or counter sees every one.</li>
 *   <li>{@link Mode#STEADY}: on while the beam is blocked.</li>
 *   <li>{@link Mode#JAM}: on once the beam has been blocked without a break for longer than the
 *   jam time, until it clears.</li>
 * </ul>
 *
 * @since 2026.12
 */
public final class PhotoEyeLogic {

  public static final int CHECK_EVERY = 2;
  public static final int PULSE_TICKS = 4;
  public static final int MIN_JAM_SECONDS = 1;
  public static final int MAX_JAM_SECONDS = 30;
  /** At most this many pulses wait their turn. */
  public static final int MAX_QUEUED = 64;

  /** What it signals. */
  public enum Mode {
    PULSE, STEADY, JAM;

    public static Mode of(int ordinal) {
      Mode[] all = values();
      return ordinal >= 0 && ordinal < all.length ? all[ordinal] : PULSE;
    }

    public Mode next() {
      return values()[(ordinal() + 1) % values().length];
    }
  }

  private Mode mode = Mode.PULSE;
  private int jamSeconds = 5;

  private boolean started;
  private int lastEntered;
  private long blockedSince = Long.MIN_VALUE;
  private int queued;
  private long pulseOnUntil = Long.MIN_VALUE;
  private long pulseOffUntil = Long.MIN_VALUE;

  public Mode getMode() {
    return mode;
  }

  public void setMode(Mode mode) {
    this.mode = mode == null ? Mode.PULSE : mode;
  }

  public int getJamSeconds() {
    return jamSeconds;
  }

  public void setJamSeconds(int seconds) {
    jamSeconds = Math.max(MIN_JAM_SECONDS, Math.min(MAX_JAM_SECONDS, seconds));
  }

  /**
   * Updates and answers the output.
   *
   * @param now     the world time
   * @param blocked whether the beam is blocked
   * @param entered the watched cell's running entry count
   *
   * @return whether the eye's output is on
   */
  public boolean update(long now, boolean blocked, int entered) {
    if (!started) {
      started = true;
      lastEntered = entered;   // items counted before it was watching are not its own
    }
    int fresh = entered - lastEntered;
    lastEntered = entered;
    if (fresh > 0) {
      queued = Math.min(MAX_QUEUED, queued + fresh);
    }
    if (blocked) {
      if (blockedSince == Long.MIN_VALUE) {
        blockedSince = now;
      }
    } else {
      blockedSince = Long.MIN_VALUE;
    }
    switch (mode) {
      case STEADY:
        queued = 0;
        return blocked;
      case JAM:
        queued = 0;
        return blocked && now - blockedSince >= jamSeconds * 20L;
      case PULSE:
      default:
        if (now < pulseOnUntil) {
          return true;
        }
        if (now < pulseOffUntil) {
          return false;
        }
        if (queued > 0) {
          queued--;
          pulseOnUntil = now + PULSE_TICKS;
          pulseOffUntil = pulseOnUntil + PULSE_TICKS;
          return true;
        }
        return false;
    }
  }

  public void write(NBTTagCompound tag) {
    tag.setByte("em", (byte) mode.ordinal());
    tag.setByte("ej", (byte) jamSeconds);
  }

  public void read(NBTTagCompound tag) {
    mode = Mode.of(tag.getByte("em"));
    setJamSeconds(tag.hasKey("ej") ? tag.getByte("ej") : 5);
  }
}
