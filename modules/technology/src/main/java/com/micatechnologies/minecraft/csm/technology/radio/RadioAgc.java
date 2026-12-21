package com.micatechnologies.minecraft.csm.technology.radio;

/**
 * Automatic gain control for the microphone, as a real radio's mic amplifier and every voice
 * chat has: a quiet microphone is brought up to a steady speaking level before it is encoded, so
 * a talker is heard at the same loudness whatever their microphone or its Windows level. Without
 * it a typical headset mic peaks around -24 dB and the far end hears a whisper.
 *
 * <p>It works a frame at a time (the microphone's 50 ms frames). Speech raises the gain slowly
 * toward the level that puts the frame's RMS at {@link #TARGET_RMS}, and lowers it at once when
 * the talker gets louder. Frames below {@link #GATE_RMS} (silence, room hiss) never raise it, so
 * the pauses between words are not pumped up into noise. A peak limiter keeps every frame clear
 * of clipping, and the gain is ramped across each frame so a change makes no click.</p>
 *
 * @since 2026.12
 */
final class RadioAgc {

  /** The speaking level aimed for, as 16-bit RMS: about -16 dBFS. */
  static final float TARGET_RMS = 5200F;
  /** Below this RMS a frame is taken for silence: about -50 dBFS. */
  static final float GATE_RMS = 100F;
  /** The most it boosts: 24 dB. */
  static final float MAX_GAIN = 16F;
  /** The least: it may also bring a hot microphone down by 12 dB. */
  static final float MIN_GAIN = 0.25F;
  /** The highest a sample may reach after the gain. */
  static final float PEAK_LIMIT = 29000F;
  /** How far toward a higher gain each speech frame moves: about 0.3 s to settle. */
  static final float RISE = 0.15F;
  /** Where a new microphone starts: a typical headset needs about this much. */
  static final float START_GAIN = 4F;

  private float gain = START_GAIN;

  /** The gain now in use. */
  float gain() {
    return gain;
  }

  /**
   * Applies the gain to a frame in place.
   *
   * @param samples the frame, 16-bit
   * @param count   how many of them are the frame
   */
  void process(short[] samples, int count) {
    if (count <= 0) {
      return;
    }
    double sum = 0;
    int peak = 0;
    for (int i = 0; i < count; i++) {
      int s = samples[i];
      sum += (double) s * s;
      peak = Math.max(peak, Math.abs(s));
    }
    float rms = (float) Math.sqrt(sum / count);
    float from = gain;
    float to = gain;
    if (rms >= GATE_RMS) {
      float wanted = Math.max(MIN_GAIN, Math.min(MAX_GAIN, TARGET_RMS / rms));
      to = wanted < gain ? wanted : gain + (wanted - gain) * RISE;
    }
    if (peak > 0) {
      // Never clip: this frame's loudest sample stays under the limit.
      to = Math.min(to, PEAK_LIMIT / peak);
      from = Math.min(from, PEAK_LIMIT / peak);
    }
    gain = Math.max(MIN_GAIN, to);
    for (int i = 0; i < count; i++) {
      float g = from + (to - from) * (i + 1) / count;
      int s = Math.round(samples[i] * g);
      samples[i] = (short) Math.max(-32768, Math.min(32767, s));
    }
  }
}
