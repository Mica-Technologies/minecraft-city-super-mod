package com.micatechnologies.minecraft.csm.technology.radio;

/**
 * How radio voice travels: 8 kHz mono, one byte a sample in G.711 mu-law, which is what a
 * telephone line carries and sounds the part. A 50 ms frame (one client tick) is 400 bytes, so a
 * talking player costs 8 KB/s to each listener.
 *
 * <p>Also the narrowband "radio" sound applied on receive: a 300 Hz to 3 kHz band-pass, the
 * hiss mixed in as a signal fades, and the tones the sets make (the talk-permit chirp, the squelch
 * tail, Morse code's tone).</p>
 *
 * @since 2026.12
 */
public final class RadioVoiceCodec {

  /** Samples a second on the air. */
  public static final int SAMPLE_RATE = 8000;
  /** Samples in one frame: 50 ms, one client tick. */
  public static final int FRAME_SAMPLES = 400;
  /** The most bytes of voice one packet may carry: a few frames, if the client fell behind. */
  public static final int MAX_PACKET_BYTES = FRAME_SAMPLES * 4;

  private static final int BIAS = 0x84;
  private static final int CLIP = 32635;
  private static final short[] DECODE = new short[256];

  static {
    for (int i = 0; i < 256; i++) {
      int u = ~i & 0xFF;
      int sign = u & 0x80;
      int exponent = (u >> 4) & 0x07;
      int mantissa = u & 0x0F;
      int sample = ((mantissa << 3) + BIAS) << exponent;
      sample -= BIAS;
      DECODE[i] = (short) (sign != 0 ? -sample : sample);
    }
  }

  private RadioVoiceCodec() {
  }

  /** One 16-bit sample as a mu-law byte. */
  public static byte encode(int sample) {
    int sign = 0;
    int s = sample;
    if (s < 0) {
      s = -s;
      sign = 0x80;
    }
    if (s > CLIP) {
      s = CLIP;
    }
    s += BIAS;
    int exponent = 7;
    for (int mask = 0x4000; (s & mask) == 0 && exponent > 0; mask >>= 1) {
      exponent--;
    }
    int mantissa = (s >> (exponent + 3)) & 0x0F;
    return (byte) ~(sign | (exponent << 4) | mantissa);
  }

  /** A mu-law byte as a 16-bit sample. */
  public static short decode(byte b) {
    return DECODE[b & 0xFF];
  }

  /** Encodes samples. */
  public static byte[] encode(short[] samples, int count) {
    byte[] out = new byte[count];
    for (int i = 0; i < count; i++) {
      out[i] = encode(samples[i]);
    }
    return out;
  }

  /** Decodes samples into floats in -1..1. */
  public static float[] decodeToFloat(byte[] data) {
    float[] out = new float[data.length];
    for (int i = 0; i < data.length; i++) {
      out[i] = decode(data[i]) / 32768F;
    }
    return out;
  }

  /**
   * Resamples 16-bit mono audio from any rate down (or up) to {@link #SAMPLE_RATE}, averaging the
   * input samples each output sample covers so a 48 kHz microphone does not alias.
   *
   * @param in     the input samples
   * @param count  how many of them to use
   * @param inRate their rate
   *
   * @return samples at 8 kHz
   */
  public static short[] resampleTo8k(short[] in, int count, int inRate) {
    if (inRate == SAMPLE_RATE) {
      short[] copy = new short[count];
      System.arraycopy(in, 0, copy, 0, count);
      return copy;
    }
    int outCount = (int) ((long) count * SAMPLE_RATE / inRate);
    short[] out = new short[outCount];
    double ratio = inRate / (double) SAMPLE_RATE;
    for (int i = 0; i < outCount; i++) {
      int from = (int) (i * ratio);
      int to = Math.min(count, Math.max(from + 1, (int) ((i + 1) * ratio)));
      long sum = 0;
      for (int j = from; j < to; j++) {
        sum += in[j];
      }
      out[i] = (short) (sum / (to - from));
    }
    return out;
  }

  /**
   * A two-pole band-pass filter for the narrow "radio" sound: a high-pass at 300 Hz followed by a
   * low-pass at 3 kHz, both one-pole, run in place. One instance per stream: it keeps state.
   */
  public static final class BandPass {

    private final float highAlpha;
    private final float lowAlpha;
    private float hpPrevIn;
    private float hpPrevOut;
    private float lpPrev;

    public BandPass(int sampleRate) {
      float dt = 1F / sampleRate;
      float rcHigh = (float) (1.0 / (2 * Math.PI * 300));
      float rcLow = (float) (1.0 / (2 * Math.PI * 3000));
      highAlpha = rcHigh / (rcHigh + dt);
      lowAlpha = dt / (rcLow + dt);
    }

    /** Filters one sample. */
    public float apply(float x) {
      float hp = highAlpha * (hpPrevOut + x - hpPrevIn);
      hpPrevIn = x;
      hpPrevOut = hp;
      lpPrev += lowAlpha * (hp - lpPrev);
      return lpPrev;
    }
  }

  /**
   * How much hiss a received signal carries, 0 to 1: none on a strong signal, rising as it fades
   * past the last quarter of the range.
   *
   * @param signal the signal, 0 to 1
   *
   * @return the share of the output that is noise
   */
  public static float noiseFor(double signal) {
    if (signal >= 0.3) {
      return 0.02F;
    }
    return (float) Math.min(0.6, 0.02 + (0.3 - signal) * 2.0);
  }

  /**
   * Whether a frame of a fading signal drops out: never above a quarter of the range, then more
   * often towards its edge, as a handheld does at the fringe.
   *
   * @param signal the signal, 0 to 1
   * @param random a value in 0..1
   *
   * @return whether to drop the frame
   */
  public static boolean dropsOut(double signal, double random) {
    return signal < 0.25 && random < (0.25 - signal) * 2.4;
  }
}
