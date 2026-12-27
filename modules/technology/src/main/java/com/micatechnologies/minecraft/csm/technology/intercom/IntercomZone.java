package com.micatechnologies.minecraft.csm.technology.intercom;

import com.micatechnologies.minecraft.csm.codeutils.CsmText;
import com.micatechnologies.minecraft.csm.technology.radio.RadioBand;
import com.micatechnologies.minecraft.csm.technology.radio.RadioChannel;
import com.micatechnologies.minecraft.csm.technology.radio.RadioModel;
import com.micatechnologies.minecraft.csm.technology.radio.RadioTuning;
import net.minecraft.util.math.MathHelper;

/**
 * One zone of an intercom: its name, and what its speakers play between pages: nothing, a
 * broadcast FM station (LDEncore's, when it is installed) or a two-way radio channel. Immutable.
 *
 * @since 2026.12
 */
public final class IntercomZone {

  /** What a zone plays between pages. The ordinal is saved and sent; only append. */
  public enum Source {
    OFF, FM, RADIO;

    static Source byOrdinal(int ordinal) {
      return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : OFF;
    }
  }

  public static final int MAX_NAME = 16;
  public static final int MAX_VOLUME = 10;
  static final int DEFAULT_FM_HZ = 98_100_000;
  static final int DEFAULT_RADIO_HZ = 462_562_500;
  static final IntercomZone DEFAULT =
      new IntercomZone("", Source.OFF, DEFAULT_FM_HZ, DEFAULT_RADIO_HZ, 5);

  private final String name;
  private final Source source;
  private final int fmHz;
  private final int radioHz;
  private final int volume;

  /**
   * @param name    what the zone is called; blank for just its number
   * @param source  what it plays between pages
   * @param fmHz    its broadcast frequency, in hertz; moved to the nearest station channel
   * @param radioHz its two-way frequency, in hertz; the default when no radio can tune it
   * @param volume  how loud its programme plays, 0 to {@link #MAX_VOLUME}; pages ignore it
   */
  public IntercomZone(String name, Source source, int fmHz, int radioHz, int volume) {
    this.name = CsmText.clean(name, MAX_NAME);
    this.source = source == null ? Source.OFF : source;
    this.fmHz = RadioBand.BROADCAST_FM.tune(fmHz);
    int tuned = tuneRadio(radioHz);
    this.radioHz = tuned < 0 ? DEFAULT_RADIO_HZ : tuned;
    this.volume = MathHelper.clamp(volume, 0, MAX_VOLUME);
  }

  /**
   * The frequency a two-way receiver tunes to when one is typed.
   *
   * @param hz any frequency, in hertz
   *
   * @return the frequency tuned, or -1 when it is in no two-way band
   */
  public static int tuneRadio(long hz) {
    RadioBand band = RadioModel.HARROW_XG100.bandOf(hz);
    return band == null || band.isBroadcast() ? -1 : band.tune(hz);
  }

  public String getName() {
    return name;
  }

  public Source getSource() {
    return source;
  }

  public int getFmHz() {
    return fmHz;
  }

  /** The broadcast frequency in tenths of a megahertz, as LDEncore counts them. */
  public int getFmTenths() {
    return (int) Math.round(fmHz / 100_000.0);
  }

  public int getRadioHz() {
    return radioHz;
  }

  public int getVolume() {
    return volume;
  }

  public IntercomZone withName(String to) {
    return new IntercomZone(to, source, fmHz, radioHz, volume);
  }

  public IntercomZone withSource(Source to) {
    return new IntercomZone(name, to, fmHz, radioHz, volume);
  }

  public IntercomZone withFm(int hz) {
    return new IntercomZone(name, source, hz, radioHz, volume);
  }

  public IntercomZone withRadio(int hz) {
    return new IntercomZone(name, source, fmHz, hz, volume);
  }

  public IntercomZone withVolume(int to) {
    return new IntercomZone(name, source, fmHz, radioHz, to);
  }

  /** The two-way channel's name where a radio make has one, else its megahertz. */
  public String radioLabel() {
    for (RadioModel model : new RadioModel[]{RadioModel.HARROW_XG100,
        RadioModel.MICAROLLA_EM1000}) {
      for (RadioChannel channel : model.getChannels()) {
        if (channel.getFrequencyHz() == radioHz) {
          return channel.getName();
        }
      }
    }
    return radioText();
  }

  /** The two-way frequency in megahertz, as it is typed: {@code 462.5625}. */
  public String radioText() {
    String s = String.format(java.util.Locale.ROOT, "%.5f", radioHz / 1_000_000.0);
    int end = s.length();
    while (s.charAt(end - 1) == '0' && s.charAt(end - 2) != '.') {
      end--;
    }
    return s.substring(0, end);
  }

  /** The broadcast frequency as a dial shows it: {@code 98.1}. */
  public String fmText() {
    return RadioTuning.fmText(fmHz);
  }
}
