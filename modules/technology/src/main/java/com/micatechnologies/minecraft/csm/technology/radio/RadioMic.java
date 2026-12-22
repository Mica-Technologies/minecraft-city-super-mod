package com.micatechnologies.minecraft.csm.technology.radio;

import java.util.concurrent.ConcurrentLinkedQueue;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.TargetDataLine;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The microphone, for push to talk. It is opened only while the talk key is held and closed the
 * moment it is let go, so the game never listens otherwise. Captured audio is brought down to
 * 8 kHz, boosted by the config's gain, encoded ({@link RadioVoiceCodec}) and queued in 50 ms
 * frames for the client thread to send.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class RadioMic {

  private static final Logger LOGGER = LogManager.getLogger("CSM-Radio");
  /** Capture rates to try, the radio's own first; most devices take one of them. */
  private static final float[] RATES = {8000F, 16000F, 48000F, 44100F};

  private static final ConcurrentLinkedQueue<byte[]> FRAMES = new ConcurrentLinkedQueue<>();
  /** The capture now wanted; a thread whose token is not this one stops. */
  private static volatile Object token;
  /** Set when no microphone could be opened, until the next try. */
  private static volatile boolean unavailable;
  private static boolean warned;
  /** Kept from one press to the next, so it starts at the level this microphone needed. */
  private static final RadioAgc AGC = new RadioAgc();

  private RadioMic() {
  }

  /** Opens the microphone and starts capturing, if it is not already. */
  public static synchronized void start() {
    if (token != null) {
      return;
    }
    FRAMES.clear();
    Object mine = new Object();
    token = mine;
    unavailable = false;
    Thread thread = new Thread(() -> capture(mine), "CSM radio microphone");
    thread.setDaemon(true);
    thread.start();
  }

  /** Stops capturing and closes the microphone. */
  public static synchronized void stop() {
    token = null;
  }

  /** Whether the last attempt to open the microphone failed. */
  public static boolean isUnavailable() {
    return unavailable;
  }

  /** The next captured frame, or null. */
  public static byte[] poll() {
    return FRAMES.poll();
  }

  private static void capture(Object mine) {
    TargetDataLine line = null;
    float rate = 0F;
    // The device LDIC's voice input names, asked on each press so a change applies at once.
    javax.sound.sampled.Mixer.Info chosen = RadioDevices.captureMixer();
    for (float r : RATES) {
      AudioFormat format = new AudioFormat(r, 16, 1, true, false);
      DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
      if (chosen == null && !AudioSystem.isLineSupported(info)) {
        continue;
      }
      try {
        line = (TargetDataLine) RadioDevices.open(chosen, info);
        line.open(format, (int) (r / 5) * 2);
        rate = r;
        break;
      } catch (Exception | LinkageError e) {
        line = null;
      }
    }
    if (line == null) {
      unavailable = true;
      synchronized (RadioMic.class) {
        if (token == mine) {
          token = null;
        }
      }
      if (!warned) {
        warned = true;
        LOGGER.warn("Radio: no microphone could be opened; push to talk sends nothing");
      }
      return;
    }
    int samplesPerFrame = (int) (rate / 20);
    byte[] raw = new byte[samplesPerFrame * 2];
    short[] samples = new short[samplesPerFrame];
    try {
      line.start();
      while (token == mine) {
        int read = 0;
        while (read < raw.length && token == mine) {
          int n = line.read(raw, read, raw.length - read);
          if (n <= 0) {
            break;
          }
          read += n;
        }
        if (token != mine) {
          break;
        }
        if (read == 0) {
          // The device gave nothing: wait for it rather than spin and send empty frames.
          try {
            Thread.sleep(10L);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            break;
          }
          continue;
        }
        int count = read / 2;
        float gain = RadioConfig.getMicGain();
        for (int i = 0; i < count; i++) {
          int s = (short) ((raw[i * 2] & 0xFF) | (raw[i * 2 + 1] << 8));
          samples[i] = (short) Math.max(-32768, Math.min(32767, Math.round(s * gain)));
        }
        if (RadioConfig.isAutomaticGain()) {
          AGC.process(samples, count);
        }
        short[] down = RadioVoiceCodec.resampleTo8k(samples, count, (int) rate);
        FRAMES.add(RadioVoiceCodec.encode(down, down.length));
        while (FRAMES.size() > 10) {
          // The client has stopped taking frames (a lag spike): keep it current.
          FRAMES.poll();
        }
      }
    } finally {
      line.stop();
      line.close();
    }
  }
}
