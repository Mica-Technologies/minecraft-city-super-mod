package com.micatechnologies.minecraft.csm.technology.radio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RadioAgcTest {

  private static final int FRAME = 400;

  /** A frame of tone at an amplitude, like speech at that level. */
  private static short[] tone(int amplitude) {
    short[] s = new short[FRAME];
    for (int i = 0; i < FRAME; i++) {
      s[i] = (short) Math.round(amplitude * Math.sin(2 * Math.PI * 300 * i / 8000.0));
    }
    return s;
  }

  private static double rms(short[] s) {
    double sum = 0;
    for (short v : s) {
      sum += (double) v * v;
    }
    return Math.sqrt(sum / s.length);
  }

  private static int peak(short[] s) {
    int p = 0;
    for (short v : s) {
      p = Math.max(p, Math.abs(v));
    }
    return p;
  }

  @Test
  void aQuietMicrophoneIsBroughtUpToSpeakingLevel() {
    // The level measured on a real headset: peaks of about 2000 of 32767.
    RadioAgc agc = new RadioAgc();
    short[] frame = null;
    for (int n = 0; n < 40; n++) {
      frame = tone(2000);
      agc.process(frame, FRAME);
    }
    assertEquals(RadioAgc.TARGET_RMS, rms(frame), RadioAgc.TARGET_RMS * 0.1);
  }

  @Test
  void aLoudFrameIsNeverClipped() {
    RadioAgc agc = new RadioAgc();
    for (int n = 0; n < 40; n++) {
      agc.process(tone(300), FRAME);
    }
    short[] shout = tone(20000);
    agc.process(shout, FRAME);
    assertTrue(peak(shout) <= RadioAgc.PEAK_LIMIT + 1, "peak " + peak(shout));
  }

  @Test
  void silenceDoesNotRaiseTheGain() {
    RadioAgc agc = new RadioAgc();
    float before = agc.gain();
    for (int n = 0; n < 100; n++) {
      agc.process(tone(50), FRAME);
    }
    assertEquals(before, agc.gain(), 1e-6);
  }

  @Test
  void theBoostIsBounded() {
    RadioAgc agc = new RadioAgc();
    for (int n = 0; n < 200; n++) {
      agc.process(tone(150), FRAME);
    }
    assertTrue(agc.gain() <= RadioAgc.MAX_GAIN + 1e-6);
  }
}
