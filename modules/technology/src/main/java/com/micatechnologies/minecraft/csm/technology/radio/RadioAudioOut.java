package com.micatechnologies.minecraft.csm.technology.radio;

import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The radios' speaker: one Java Sound line, mixed on its own thread, that every radio this client
 * hears plays through. It takes none of OpenAL's sources (which the game, LDEncore's stations and
 * vehicle mods share), as the Text to Speech module's voice takes none.
 *
 * <p>Each thing playing is a {@link Voice}: a received transmission ({@link StreamVoice}, with its
 * jitter buffer, the narrow radio sound, hiss and drop-outs as the signal fades, and a squelch
 * tail when it ends) or a run of tone ({@link ToneVoice}: Morse code, a talk-permit chirp, the
 * hand key's sidetone). The client thread sets each voice's gain and pan every tick; the mixer
 * reads them. The line is opened when something plays and closed a few seconds after the last
 * thing stops, so an idle radio holds no audio device.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class RadioAudioOut {

  private static final Logger LOGGER = LogManager.getLogger("CSM-Radio");

  /** The line's rate: twice the radio's, so 8 kHz voice is upsampled by two. */
  static final int OUT_RATE = 16000;
  /** Frames mixed at a time: 20 ms. */
  private static final int BLOCK = OUT_RATE / 50;
  /** How long the line stays open with nothing playing, in milliseconds. */
  private static final long IDLE_CLOSE_MS = 4000L;
  /** How long after a failure to wait before trying the audio device again, in milliseconds. */
  private static final long RETRY_MS = 5000L;

  private static final List<Voice> VOICES = new CopyOnWriteArrayList<>();
  private static final Object LOCK = new Object();
  private static Thread thread;
  /** Nothing plays before this time, or until another device is chosen, after a failure. */
  private static volatile long failedUntilMs;

  private RadioAudioOut() {
  }

  /** Starts a voice playing. */
  public static void play(Voice voice) {
    if (System.currentTimeMillis() < failedUntilMs && !RadioDevices.changed) {
      voice.dropped();
      return;
    }
    VOICES.add(voice);
    synchronized (LOCK) {
      if (thread == null || !thread.isAlive()) {
        thread = new Thread(RadioAudioOut::run, "CSM radio audio");
        thread.setDaemon(true);
        thread.start();
      }
      LOCK.notifyAll();
    }
  }

  /** Stops everything, at once (leaving a world). */
  static void stopAll() {
    for (Voice voice : VOICES) {
      voice.stop();
    }
    VOICES.clear();
    failedUntilMs = 0L;
  }

  private static void run() {
    SourceDataLine line = null;
    long idleSince = System.currentTimeMillis();
    float[] left = new float[BLOCK];
    float[] right = new float[BLOCK];
    byte[] out = new byte[BLOCK * 4];
    try {
      while (true) {
        if (VOICES.isEmpty()) {
          if (line != null && System.currentTimeMillis() - idleSince > IDLE_CLOSE_MS) {
            line.drain();
            line.close();
            line = null;
          }
          if (line == null) {
            synchronized (LOCK) {
              if (VOICES.isEmpty()) {
                LOCK.wait(IDLE_CLOSE_MS);
              }
              if (VOICES.isEmpty()) {
                thread = null;
                return;
              }
            }
          }
        }
        if (line != null && RadioDevices.changed) {
          // LDIC's voice output changed: move to the new device.
          line.close();
          line = null;
        }
        if (line == null) {
          RadioDevices.changed = false;
          line = openLine();
          line.start();
        }
        java.util.Arrays.fill(left, 0F);
        java.util.Arrays.fill(right, 0F);
        boolean any = false;
        for (Voice voice : VOICES) {
          if (!voice.mix(left, right, BLOCK)) {
            VOICES.remove(voice);
            voice.dropped();
          }
          any = true;
        }
        if (any || !VOICES.isEmpty()) {
          idleSince = System.currentTimeMillis();
        }
        for (int i = 0; i < BLOCK; i++) {
          int l = (int) (softClip(left[i]) * 32767F);
          int r = (int) (softClip(right[i]) * 32767F);
          out[i * 4] = (byte) l;
          out[i * 4 + 1] = (byte) (l >> 8);
          out[i * 4 + 2] = (byte) r;
          out[i * 4 + 3] = (byte) (r >> 8);
        }
        // Blocks while the line is full, which is what paces the loop.
        line.write(out, 0, out.length);
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (Exception | LinkageError e) {
      failedUntilMs = System.currentTimeMillis() + RETRY_MS;
      LOGGER.warn("Radio: no audio output line ({}); trying again in {} s", e.toString(),
          RETRY_MS / 1000);
      // Whoever feeds these sees them ended, and starts others once there is a line again.
      for (Voice voice : VOICES) {
        VOICES.remove(voice);
        voice.dropped();
      }
    } finally {
      if (line != null) {
        line.close();
      }
      synchronized (LOCK) {
        if (thread == Thread.currentThread()) {
          thread = null;
        }
      }
    }
  }

  /** Opens the chosen device's line, or the default's if the chosen one will not open. */
  private static SourceDataLine openLine() throws Exception {
    AudioFormat format = new AudioFormat(OUT_RATE, 16, 2, true, false);
    javax.sound.sampled.DataLine.Info info =
        new javax.sound.sampled.DataLine.Info(SourceDataLine.class, format);
    javax.sound.sampled.Mixer.Info chosen = RadioDevices.playbackMixer();
    if (chosen != null) {
      try {
        SourceDataLine line = (SourceDataLine) RadioDevices.open(chosen, info);
        line.open(format, BLOCK * 4 * 8);
        return line;
      } catch (Exception e) {
        LOGGER.info("Radio: the chosen output would not open ({}); using the default",
            e.toString());
      }
    }
    SourceDataLine line = (SourceDataLine) RadioDevices.open(null, info);
    line.open(format, BLOCK * 4 * 8);
    return line;
  }

  /**
   * Rounds loud sums off so that they never pass full scale: a gentle curve up to 1, then one that
   * carries on from its value and slope there and closes in on 1. Any step would be a click.
   */
  static float softClip(float x) {
    float size = Math.abs(x);
    if (size <= 1F) {
      return x - (x * x * x) / 12F;
    }
    float clipped = 1F - (float) Math.exp(-9F * (size - 1F)) / 12F;
    return x < 0F ? -clipped : clipped;
  }

  // --- voices --------------------------------------------------------------------------------

  /** Something playing. Gain and pan are written by the client thread and read by the mixer. */
  public abstract static class Voice {

    volatile float gain = 0F;
    /** -1 (left) to 1 (right). */
    volatile float pan = 0F;
    volatile boolean stopped;

    /**
     * Adds a block of this voice into the mix.
     *
     * @return false when the voice has finished and can be dropped
     */
    abstract boolean mix(float[] left, float[] right, int frames);

    /** Called once the mixer has let the voice go: nothing given to it now is heard. */
    void dropped() {
    }

    void stop() {
      stopped = true;
    }

    /** Sets how loud it plays and from which side, on the client thread. */
    public void setPlace(float newGain, float newPan) {
      gain = newGain;
      pan = newPan;
    }

    protected final void put(float[] left, float[] right, int i, float sample) {
      float g = gain;
      float p = pan;
      left[i] += sample * g * Math.min(1F, 1F - p);
      right[i] += sample * g * Math.min(1F, 1F + p);
    }
  }

  /** A received transmission. */
  public static final class StreamVoice extends Voice {

    /** Frames buffered before playing starts: covers a network tick's jitter. */
    private static final int START_FRAMES = 2;
    /** The most frames it holds: 0.4 s of speech. */
    private static final int MAX_FRAMES = 8;
    /** Starved this long with no end, the transmission is taken as lost, in output frames. */
    private static final int STARVE_LIMIT = OUT_RATE * 2 / 5;
    private static final int TAIL_FRAMES = OUT_RATE * 3 / 20;

    private final ConcurrentLinkedQueue<float[]> frames = new ConcurrentLinkedQueue<>();
    private final RadioVoiceCodec.BandPass filter =
        new RadioVoiceCodec.BandPass(RadioVoiceCodec.SAMPLE_RATE);
    private final Random random = new Random();
    /** The signal, 0 to 1, written by the client thread. */
    volatile double signal = 1.0;
    private volatile boolean ended;
    private boolean started;
    private float[] current;
    private int index;
    private boolean dropping;
    private float previous;
    private float nextSample;
    private boolean half;
    private int starved;
    private int tail = -1;
    /** Carried by wire, not by radio: no hiss, no drop-outs, no squelch tail. */
    private boolean wired;

    /** A voice carried by wire to a speaker (an intercom page). */
    public static StreamVoice wired() {
      StreamVoice voice = new StreamVoice();
      voice.wired = true;
      return voice;
    }

    public void offer(byte[] data) {
      if (data.length > 0) {
        frames.add(RadioVoiceCodec.decodeToFloat(data));
        while (frames.size() > MAX_FRAMES) {
          // Not being played (no output line), or far behind after a burst: stay current.
          frames.poll();
        }
      }
    }

    public void end() {
      ended = true;
    }

    public boolean isEnded() {
      return ended;
    }

    /** Starved too long: whoever feeds it sees it as ended, and starts another. */
    @Override
    void dropped() {
      ended = true;
    }

    @Override
    boolean mix(float[] left, float[] right, int count) {
      if (stopped) {
        return false;
      }
      if (!started) {
        if (frames.size() < START_FRAMES && !ended) {
          return true;
        }
        started = true;
      }
      float noise = wired ? 0F : RadioVoiceCodec.noiseFor(signal);
      for (int i = 0; i < count; i++) {
        if (tail >= 0) {
          if (wired || tail++ >= TAIL_FRAMES) {
            return false;
          }
          float fade = 1F - tail / (float) TAIL_FRAMES;
          put(left, right, i, (random.nextFloat() * 2F - 1F) * 0.22F * fade);
          continue;
        }
        if (!half) {
          // A new 8 kHz sample every other output frame.
          float s = next();
          if (Float.isNaN(s)) {
            if (ended) {
              tail = 0;
              continue;
            }
            if (++starved > STARVE_LIMIT) {
              tail = 0;
            }
            s = 0F;
          } else {
            starved = 0;
          }
          previous = nextSample;
          nextSample = filter.apply(s) * (1F - noise) * 1.6F
              + (random.nextFloat() * 2F - 1F) * noise * 0.5F;
          put(left, right, i, (previous + nextSample) * 0.5F);
        } else {
          put(left, right, i, nextSample);
        }
        half = !half;
      }
      return true;
    }

    /** The next 8 kHz sample, or NaN when none is buffered. */
    private float next() {
      if (current == null || index >= current.length) {
        current = frames.poll();
        index = 0;
        if (current == null) {
          return Float.NaN;
        }
        dropping = !wired && RadioVoiceCodec.dropsOut(signal, random.nextDouble());
      }
      float s = current[index++];
      return dropping ? 0F : s;
    }
  }

  /**
   * A run of tone: on and off for set lengths. Morse code, the talk-permit chirp; or, keyed live,
   * the hand key's sidetone.
   */
  static final class ToneVoice extends Voice {

    private final int[] lengths;
    private final boolean[] on;
    private final int hz;
    private final boolean live;
    /** For a live tone: whether the key is down, written by the client thread. */
    volatile boolean keyDown;
    private volatile boolean released;
    private int segment;
    private int position;
    private double phase;
    private float envelope;

    /**
     * A fixed run of tone.
     *
     * @param hz      its pitch
     * @param lengths each stretch's length, in milliseconds
     * @param on      whether the tone sounds in each stretch
     */
    ToneVoice(int hz, int[] lengths, boolean[] on) {
      this.hz = hz;
      this.lengths = new int[lengths.length];
      for (int i = 0; i < lengths.length; i++) {
        this.lengths[i] = lengths[i] * OUT_RATE / 1000;
      }
      this.on = on;
      this.live = false;
    }

    /** A live tone, sounding while {@link #keyDown}, until {@link #release()}. */
    ToneVoice(int hz) {
      this.hz = hz;
      this.lengths = new int[0];
      this.on = new boolean[0];
      this.live = true;
    }

    /** Morse code keyed at {@link RadioMorse#WPM}. */
    static ToneVoice morse(String text) {
      List<RadioMorse.Element> key = RadioMorse.key(text);
      int[] lengths = new int[key.size()];
      boolean[] on = new boolean[key.size()];
      for (int i = 0; i < key.size(); i++) {
        lengths[i] = key.get(i).units * RadioMorse.UNIT_MS;
        on[i] = key.get(i).on;
      }
      return new ToneVoice(RadioMorse.TONE_HZ, lengths, on);
    }

    /** The public-safety radios' talk-permit chirp: three short high beeps. */
    static ToneVoice talkPermit() {
      return new ToneVoice(1800, new int[]{35, 25, 35, 25, 35}, new boolean[]{true, false, true,
          false, true});
    }

    /** The low tone those radios give instead when nothing in range can carry them. */
    static ToneVoice outOfRange() {
      return new ToneVoice(310, new int[]{450}, new boolean[]{true});
    }

    /** Ends a live tone once its key is up. */
    void release() {
      released = true;
    }

    @Override
    boolean mix(float[] left, float[] right, int count) {
      if (stopped) {
        return false;
      }
      double step = 2 * Math.PI * hz / OUT_RATE;
      for (int i = 0; i < count; i++) {
        boolean sounding;
        if (live) {
          sounding = keyDown;
          if (released && !sounding && envelope <= 0F) {
            return false;
          }
        } else {
          while (segment < lengths.length && position >= lengths[segment]) {
            segment++;
            position = 0;
          }
          if (segment >= lengths.length) {
            if (envelope <= 0F) {
              return false;
            }
            sounding = false;
          } else {
            sounding = on[segment];
            position++;
          }
        }
        // A 5 ms rise and fall, so the keying does not click.
        float target = sounding ? 1F : 0F;
        float rate = 1F / (OUT_RATE * 0.005F);
        envelope += Math.max(-rate, Math.min(rate, target - envelope));
        phase += step;
        if (phase > 2 * Math.PI) {
          phase -= 2 * Math.PI;
        }
        put(left, right, i, (float) Math.sin(phase) * 0.3F * envelope);
      }
      return true;
    }
  }
}
