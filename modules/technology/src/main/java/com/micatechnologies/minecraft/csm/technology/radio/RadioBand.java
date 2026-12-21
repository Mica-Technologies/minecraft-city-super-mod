package com.micatechnologies.minecraft.csm.technology.radio;

/**
 * A stretch of spectrum a radio with free frequency entry (a VFO) can be tuned across: its edges,
 * the step its keys move in, and whether the radio may transmit there.
 *
 * <p>The broadcast FM band is receive only, and is the band a radio hears LDEncore's stations
 * on: its channels sit on the odd tenths of a megahertz from 87.9 to 107.9, as in North America,
 * which is where LDEncore puts its stations too.</p>
 *
 * @since 2026.12
 */
public final class RadioBand {

  /** The broadcast FM band: odd tenths from 87.9 to 107.9 MHz, receive only. */
  public static final RadioBand BROADCAST_FM =
      new RadioBand("FM", 87_900_000, 107_900_000, 200_000, false, true);

  private final String name;
  private final int lowHz;
  private final int highHz;
  private final int stepHz;
  private final boolean transmit;
  private final boolean broadcast;

  /**
   * @param name      what the display calls the band
   * @param lowHz     the lowest frequency in it, in hertz; a channel of the band
   * @param highHz    the highest frequency in it, in hertz
   * @param stepHz    the channel spacing, in hertz
   * @param transmit  whether a radio may transmit in it
   * @param broadcast whether it is the broadcast FM band
   */
  RadioBand(String name, int lowHz, int highHz, int stepHz, boolean transmit, boolean broadcast) {
    this.name = name;
    this.lowHz = lowHz;
    this.highHz = highHz;
    this.stepHz = stepHz;
    this.transmit = transmit;
    this.broadcast = broadcast;
  }

  /** A band a radio can talk in, at 12.5 kHz spacing. */
  static RadioBand talk(String name, int lowHz, int highHz) {
    return new RadioBand(name, lowHz, highHz, 12_500, true, false);
  }

  public String getName() {
    return name;
  }

  public int getLowHz() {
    return lowHz;
  }

  public int getHighHz() {
    return highHz;
  }

  public int getStepHz() {
    return stepHz;
  }

  /** Whether a radio may transmit in this band. */
  public boolean isTransmit() {
    return transmit;
  }

  /** Whether this is the broadcast FM band, where LDEncore's stations are heard. */
  public boolean isBroadcast() {
    return broadcast;
  }

  /** Whether a frequency lies in the band, on a channel or not. */
  public boolean contains(long hz) {
    return hz >= lowHz && hz <= highHz;
  }

  /**
   * The band's channel nearest a frequency, inside the band.
   *
   * @param hz any frequency, in hertz
   *
   * @return a channel of this band
   */
  public int snap(long hz) {
    long clamped = Math.max(lowHz, Math.min(highHz, hz));
    long steps = Math.round((clamped - lowHz) / (double) stepHz);
    long snapped = lowHz + steps * stepHz;
    if (snapped > highHz) {
      snapped -= stepHz;
    }
    return (int) snapped;
  }

  /**
   * The finest a talk band's frequency can be typed: 1.25 kHz, so the 5 kHz amateur grid
   * (146.520), the 6.25 kHz FRS/GMRS one (462.5625) and the 12.5 kHz land-mobile one all land
   * exactly where they are typed, as on a real radio with a selectable step.
   */
  public static final int TUNE_RESOLUTION_HZ = 1250;

  /**
   * The frequency a radio tunes to when one is typed: inside the band, on the band's channels
   * for broadcast FM and to {@link #TUNE_RESOLUTION_HZ} on a talk band.
   *
   * @param hz any frequency, in hertz
   *
   * @return the frequency tuned
   */
  public int tune(long hz) {
    if (broadcast) {
      return snap(hz);
    }
    long clamped = Math.max(lowHz, Math.min(highHz, hz));
    long tuned = Math.round(clamped / (double) TUNE_RESOLUTION_HZ) * TUNE_RESOLUTION_HZ;
    return (int) Math.max(lowHz, Math.min(highHz, tuned));
  }

  /**
   * The channel a number of steps from a frequency, wrapping round the band's ends.
   *
   * @param hz    a channel of this band
   * @param steps how many steps up (negative: down)
   *
   * @return the channel
   */
  public int step(int hz, int steps) {
    int channels = (highHz - lowHz) / stepHz + 1;
    int index = (snap(hz) - lowHz) / stepHz;
    int next = Math.floorMod(index + steps, channels);
    return lowHz + next * stepHz;
  }
}
