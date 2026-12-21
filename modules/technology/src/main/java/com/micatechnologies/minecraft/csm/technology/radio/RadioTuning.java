package com.micatechnologies.minecraft.csm.technology.radio;

/**
 * What a radio's settings mean on the air: the frequency it is on, whether it may transmit
 * there, whether it is listening to a broadcast FM station, and which transmissions it hears.
 *
 * <p>Transmissions are matched on frequency in hertz and on privacy code, never on a preset's
 * index or name (see {@link RadioChannel}), so a VFO set to 462.5625 MHz hears a consumer
 * radio's channel 1.</p>
 *
 * @since 2026.12
 */
public final class RadioTuning {

  private final RadioModel model;
  private final RadioSettings settings;
  private final int frequencyHz;
  private final boolean transmit;
  private final boolean broadcast;
  private final String label;

  /**
   * @param model    the make
   * @param settings its settings; narrowed to the make here
   */
  public RadioTuning(RadioModel model, RadioSettings settings) {
    this.model = model;
    this.settings = settings.forModel(model);
    if (this.settings.isVfo()) {
      frequencyHz = this.settings.getFrequencyHz();
      RadioBand band = model.bandOf(frequencyHz);
      transmit = band != null && band.isTransmit();
      broadcast = band != null && band.isBroadcast();
      label = broadcast ? "FM " + fmText(frequencyHz) : "VFO";
    } else {
      RadioChannel channel = model.getChannels().get(this.settings.getChannel());
      frequencyHz = channel.getFrequencyHz();
      transmit = !channel.isReceiveOnly();
      broadcast = false;
      label = channel.getName();
    }
  }

  public RadioModel getModel() {
    return model;
  }

  /** The settings, narrowed to the make. */
  public RadioSettings getSettings() {
    return settings;
  }

  /** Whether the radio is switched on. */
  public boolean isOn() {
    return settings.isOn();
  }

  /** The frequency the radio is on, in hertz. */
  public int getFrequencyHz() {
    return frequencyHz;
  }

  /** What a display or a message line calls the channel: a preset's name, VFO, or FM 101.1. */
  public String getLabel() {
    return label;
  }

  /** Whether the radio may transmit where it is tuned (not a weather or broadcast channel). */
  public boolean canTransmit() {
    return settings.isOn() && transmit;
  }

  /** Whether the radio is tuned to the broadcast FM band, where it plays LDEncore stations. */
  public boolean isBroadcast() {
    return broadcast;
  }

  /** The broadcast frequency in LDEncore's tenths of a megahertz (1011 for 101.1). */
  public int getFmTenths() {
    return (int) Math.round(frequencyHz / 100_000.0);
  }

  /**
   * Whether this radio, switched on, hears a transmission. A radio with a privacy code opens only
   * to that code; one with none hears every transmission on its frequency. A scanning radio hears
   * any of its presets, so scan finally has something to do.
   *
   * @param txFrequencyHz the transmission's frequency, in hertz
   * @param txCode        the transmitting radio's privacy code, 0 for none
   *
   * @return whether it is heard
   */
  public boolean hears(int txFrequencyHz, int txCode) {
    if (!settings.isOn() || broadcast) {
      return false;
    }
    int code = settings.getPrivacyCode();
    if (code != 0 && code != txCode) {
      return false;
    }
    if (txFrequencyHz == frequencyHz) {
      return true;
    }
    if (settings.isScan()) {
      for (RadioChannel channel : model.getChannels()) {
        if (channel.getFrequencyHz() == txFrequencyHz) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * What the display calls a frequency this radio hears on: the preset of that frequency (for a
   * scanning radio), or this radio's own label.
   */
  public String labelFor(int txFrequencyHz) {
    if (!settings.isVfo() && txFrequencyHz != frequencyHz) {
      for (RadioChannel channel : model.getChannels()) {
        if (channel.getFrequencyHz() == txFrequencyHz) {
          return channel.getName();
        }
      }
    }
    return label;
  }

  /**
   * The weakest signal, 0 to 1, that opens this radio's squelch: none at squelch 0, a strong
   * signal at the tightest setting.
   */
  public double squelchThreshold() {
    return settings.getSquelch() * 0.07;
  }

  /** A broadcast frequency as a dial shows it: {@code 101.1}. */
  public static String fmText(int hz) {
    int tenths = (int) Math.round(hz / 100_000.0);
    return (tenths / 10) + "." + (tenths % 10);
  }

  /**
   * Reads a frequency typed in megahertz ({@code 101.1}, {@code 146.52}, {@code 462.5625}).
   *
   * @param text what was typed
   *
   * @return the frequency in hertz, or -1 if it is not a number of megahertz
   */
  public static long parseMegahertz(String text) {
    if (text == null) {
      return -1;
    }
    String t = text.trim();
    if (t.isEmpty() || t.length() > 12) {
      return -1;
    }
    int dot = t.indexOf('.');
    String whole = dot < 0 ? t : t.substring(0, dot);
    String fraction = dot < 0 ? "" : t.substring(dot + 1);
    if (whole.isEmpty() || fraction.length() > 6 || !digits(whole) || !digits(fraction)) {
      return -1;
    }
    StringBuilder micro = new StringBuilder(fraction);
    while (micro.length() < 6) {
      micro.append('0');
    }
    long mhz = Long.parseLong(whole);
    if (mhz > 2000) {
      return -1;
    }
    return mhz * 1_000_000L + Long.parseLong(micro.toString());
  }

  private static boolean digits(String s) {
    for (int i = 0; i < s.length(); i++) {
      if (s.charAt(i) < '0' || s.charAt(i) > '9') {
        return false;
      }
    }
    return true;
  }
}
