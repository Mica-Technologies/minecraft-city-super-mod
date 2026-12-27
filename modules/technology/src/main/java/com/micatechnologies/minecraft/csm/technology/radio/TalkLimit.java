package com.micatechnologies.minecraft.csm.technology.radio;

/**
 * What one player may put on the air, kept from one transmission to the next. A transmission ends
 * whenever its talker's client says so, so anything counted only within one could be started
 * afresh at will. An intercom's page is held to the same voice budget.
 *
 * @since 2026.12
 */
public final class TalkLimit {

  /**
   * The least time between two transmissions, in ticks: working out who hears one is the costly
   * part. Letting go of the key and pressing it again takes a person about as long.
   */
  static final int GAP_TICKS = 5;
  /** The most voice bytes in a second: twice the real rate. */
  static final int MAX_BYTES_PER_SECOND = RadioVoiceCodec.SAMPLE_RATE * 2;

  private boolean talked;
  private long endTick;
  private long second = Long.MIN_VALUE;
  private int bytes;

  /** Whether a new transmission may start now. */
  boolean mayStart(long tick) {
    return !talked || tick - endTick >= GAP_TICKS;
  }

  /** A transmission has ended. */
  void ended(long tick) {
    talked = true;
    endTick = tick;
  }

  /** Counts some voice against this second's budget; false if that is spent, and to drop it. */
  public boolean takes(long tick, int cost) {
    long now = tick / 20;
    if (now != second) {
      second = now;
      bytes = 0;
    }
    bytes += cost;
    return bytes <= MAX_BYTES_PER_SECOND;
  }
}
