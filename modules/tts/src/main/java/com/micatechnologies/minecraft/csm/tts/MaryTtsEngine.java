package com.micatechnologies.minecraft.csm.tts;

import com.micatechnologies.minecraft.csm.codeutils.CsmNarrator;
import com.micatechnologies.minecraft.csm.codeutils.CsmTts;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTtsEngine;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.function.DoubleSupplier;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import marytts.LocalMaryInterface;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The MaryTTS speech engine. This is the only class in the mod that touches MaryTTS; everything
 * else speaks through {@link CsmTts}, which falls back to the system narrator when this engine
 * is absent or has not loaded.
 *
 * <p>Loading MaryTTS takes seconds and scans the shaded jar for voices, so it happens on its own
 * thread, on first use rather than at launch, and the engine reports itself not ready until it
 * finishes. Messages that arrive while it loads wait in the same queue as everything else (see
 * {@link #say}) and are spoken as soon as it has loaded, so the first announcement is late rather
 * than lost or in another voice.</p>
 *
 * @author Mica Technologies
 * @version 1.0
 * @since 2026.9
 */
@SideOnly(Side.CLIENT)
public class MaryTtsEngine implements ICsmTtsEngine {

  private static final Logger LOGGER = LogManager.getLogger("CSM-TTS");
  private static final int AUDIO_BUFFER_SIZE = 4096;

  private static volatile LocalMaryInterface mary;
  private static volatile boolean initStarted = false;
  private static volatile boolean initialized = false;
  private static volatile boolean initFailed = false;
  /**
   * Held while synthesizing, which takes seconds for a long text, so that choosing the voice and
   * using it are one step. Never the class lock, which {@link #say} takes on the client thread:
   * the game would freeze until the synthesis was over.
   */
  private static final Object SYNTHESIS = new Object();
  /** The voice MaryTTS is set to; guarded by {@link #SYNTHESIS} once loaded. */
  private static volatile String currentVoice = "";
  /** The voice last spoken in, which a message that names none is spoken in. */
  private static volatile String spokenVoice = "";
  /**
   * Most messages waiting at once. Past this the oldest goes: whatever has been waiting longest
   * is the most out of date.
   */
  private static final int MAX_QUEUED = 4;

  /**
   * A message that waited longer than this is skipped rather than spoken. A station call heard
   * ten seconds late describes a train that has already left.
   */
  private static final long MAX_WAIT_MS = 10_000L;

  /** Messages waiting to be spoken, oldest first; guarded by the class. */
  private static final Deque<Queued> QUEUE = new ArrayDeque<>();
  /** Whether a playback thread is working through {@link #QUEUE}; guarded by the class. */
  private static boolean playing;
  /** What the playback thread is saying; null when it is idle. Guarded by the class. */
  private static Queued nowPlaying;

  /** One message waiting to be spoken. */
  private static final class Queued {

    final String message;
    final String voice;
    final DoubleSupplier gain;
    final long queuedAt;
    /** What to run when it is over; more than one if the same words were asked for twice. */
    private List<Runnable> finished = new ArrayList<>(1);

    Queued(String message, String voice, DoubleSupplier gain, Runnable finished) {
      this.message = message;
      this.voice = voice;
      this.gain = gain;
      this.finished.add(finished);
      this.queuedAt = System.currentTimeMillis();
    }

    /** Also tells someone else when it is over, or at once if it is over already. */
    synchronized void alsoTell(Runnable other) {
      if (finished == null) {
        other.run();
      } else {
        finished.add(other);
      }
    }

    synchronized void finish() {
      List<Runnable> all = finished;
      finished = null;
      if (all != null) {
        for (Runnable one : all) {
          try {
            one.run();
          } catch (RuntimeException e) {
            LOGGER.warn("What waited for the end of a message failed", e);
          }
        }
      }
    }
  }

  /**
   * Logs one stage of one message, stamped with the wall clock in milliseconds so the lines line
   * up with RCMC's announcement trace and with each other across threads. DEBUG goes to
   * {@code logs/debug.log}; a message that is lost is also logged at WARN, in {@code latest.log}.
   */
  private static void trace(String stage, String detail, String message) {
    if (LOGGER.isDebugEnabled()) {
      LOGGER.debug("[tts] t={} {}{} \"{}\"", System.currentTimeMillis(), stage,
          detail == null || detail.isEmpty() ? "" : " " + detail, message);
    }
  }

  @Override
  public void startInit() {
    if (initStarted) {
      return;
    }
    synchronized (MaryTtsEngine.class) {
      if (initStarted) {
        return;
      }
      initStarted = true;
    }
    // Capture the calling thread's classloader (Forge's LaunchClassLoader).
    // New threads default to the system classloader, which can't see the
    // MaryTTS service files inside the shadow JAR.
    ClassLoader forgeClassLoader = Thread.currentThread().getContextClassLoader();
    new Thread(() -> {
      Thread.currentThread().setContextClassLoader(forgeClassLoader);
      try {
        LOGGER.info("Initializing MaryTTS...");
        long start = System.currentTimeMillis();
        LocalMaryInterface m = new LocalMaryInterface();
        LOGGER.info("MaryTTS created, available voices: {}", m.getAvailableVoices());
        String defaultVoice = CsmTts.getDefaultVoice();
        if (m.getAvailableVoices().contains(defaultVoice)) {
          m.setVoice(defaultVoice);
          currentVoice = defaultVoice;
        } else if (!m.getAvailableVoices().isEmpty()) {
          String first = m.getAvailableVoices().iterator().next();
          m.setVoice(first);
          currentVoice = first;
        }
        spokenVoice = currentVoice;
        boolean startPlaying;
        synchronized (MaryTtsEngine.class) {
          mary = m;
          initialized = true;
          startPlaying = !QUEUE.isEmpty() && !playing;
          playing |= startPlaying;
        }
        LOGGER.info("MaryTTS initialized in {}ms — voice: {}",
            System.currentTimeMillis() - start, currentVoice);
        if (startPlaying) {
          // What was said while loading is spoken now, in order.
          startPlayback();
        }
      } catch (Throwable e) {
        LOGGER.error("Failed to initialize MaryTTS — TTS will fall back to system narrator", e);
        Queued latest;
        List<Queued> waiting;
        synchronized (MaryTtsEngine.class) {
          initFailed = true;
          latest = QUEUE.peekLast();
          waiting = new ArrayList<>(QUEUE);
          QUEUE.clear();
        }
        waiting.forEach(Queued::finish);
        // The narrator says one thing at a time, so only the newest of what waited.
        if (latest != null) {
          trace("NARRATOR", "engine-failed", latest.message);
          CsmNarrator.say(latest.message);
        }
      }
    }, "CSM-TTS-Init").start();
  }

  @Override
  public boolean isReady() {
    return initialized;
  }

  @Override
  public boolean isLoading() {
    return initStarted && !initialized && !initFailed;
  }

  @Override
  public List<String> getAvailableVoiceIds() {
    if (initialized && mary != null) {
      List<String> ids = new ArrayList<>(mary.getAvailableVoices());
      Collections.sort(ids);
      return ids;
    }
    return null;
  }

  /**
   * Queues {@code message} to be spoken after anything already waiting.
   *
   * <p>Messages are spoken one after another, never dropped for arriving while another plays.
   * The engine used to do exactly that: two announcements a fraction of a second apart (a
   * train's "This is ..." and the platform's "now arriving ...") rang two chimes and spoke one
   * sentence, with nothing to say the other had been lost. What it still declines, and logs:
   * a message identical to one already waiting or playing (two speakers in earshot saying the
   * same thing), and, past {@link #MAX_QUEUED} or {@link #MAX_WAIT_MS}, the oldest ones.</p>
   */
  @Override
  public void say(String message, String voice) {
    say(message, voice, () -> 1.0D, () -> { });
  }

  /** {@inheritDoc} */
  @Override
  public boolean say(String message, String voice, DoubleSupplier gain, Runnable finished) {
    trace("SAY", "voice=" + voice, message);
    boolean start;
    synchronized (MaryTtsEngine.class) {
      if (initFailed) {
        trace("NARRATOR", "engine-failed", message);
        CsmNarrator.say(message);
        return false;
      }
      Queued same = nowPlaying != null && message.equals(nowPlaying.message) ? nowPlaying
          : QUEUE.stream().filter(q -> q.message.equals(message)).findFirst().orElse(null);
      if (same != null) {
        trace("SKIP-DUPLICATE", "", message);
        same.alsoTell(finished);
        return true;
      }
      if (QUEUE.size() >= MAX_QUEUED) {
        Queued dropped = QUEUE.pollFirst();
        LOGGER.warn("[tts] t={} DROPPED-QUEUE-FULL \"{}\"", System.currentTimeMillis(),
            dropped.message);
        dropped.finish();
      }
      QUEUE.addLast(new Queued(message, voice, gain, finished));
      // Still loading: it waits with the rest, and the loading thread starts playback when done.
      trace(initialized ? "QUEUE" : "HOLD", "depth=" + QUEUE.size()
          + (nowPlaying == null ? "" : " behind=\"" + nowPlaying.message + "\""), message);
      start = initialized && !playing;
      playing |= start;
    }
    if (start) {
      startPlayback();
    }
    return true;
  }

  /** Speaks queued messages in order on one thread until the queue is empty. */
  private static void startPlayback() {
    // The caller's classloader (the client thread's, or the loading thread's, which was given
    // Forge's): a new thread would default to the system one, which cannot see MaryTTS.
    ClassLoader cl = Thread.currentThread().getContextClassLoader();
    Thread thread = new Thread(() -> {
      Thread.currentThread().setContextClassLoader(cl);
      boolean emptied = false;
      try {
        playQueue();
        emptied = true;
      } finally {
        if (!emptied) {
          // The thread is dying: let the next message start another, or nothing speaks again.
          synchronized (MaryTtsEngine.class) {
            playing = false;
            nowPlaying = null;
          }
        }
      }
    }, "CSM-TTS-Playback");
    thread.setDaemon(true);
    thread.start();
  }

  /** Speaks what is queued, in order, and returns once the queue is empty. */
  private static void playQueue() {
    for (;;) {
      Queued next;
      synchronized (MaryTtsEngine.class) {
        next = QUEUE.pollFirst();
        nowPlaying = next;
        if (next == null) {
          playing = false;
          return;
        }
      }
      long waited = System.currentTimeMillis() - next.queuedAt;
      if (waited > MAX_WAIT_MS) {
        LOGGER.warn("[tts] t={} DROPPED-STALE after {}ms \"{}\"", System.currentTimeMillis(),
            waited, next.message);
        next.finish();
        continue;
      }
      try {
        speak(next.message, next.voice, next.gain, waited);
      } finally {
        next.finish();
      }
    }
  }

  /** {@inheritDoc} */
  @Override
  public AudioInputStream synthesize(String text, String voice) {
    if (!initialized) {
      return null;
    }
    Thread thread = Thread.currentThread();
    ClassLoader before = thread.getContextClassLoader();
    try {
      // MaryTTS looks its services up through this; another mod's thread may have any
      thread.setContextClassLoader(MaryTtsEngine.class.getClassLoader());
      if (!mary.getAvailableVoices().contains(voice)) {
        LOGGER.warn("No such voice to synthesize in: {}", voice);
        return null;
      }
      AudioInputStream audio = generate(text, voice);
      return audio == null || audio.getFrameLength() == 0 ? null : audio;
    } catch (Throwable e) {
      LOGGER.warn("Could not synthesize: {}", text, e);
      return null;
    } finally {
      thread.setContextClassLoader(before);
    }
  }

  /** Synthesizes in a voice MaryTTS has, one text at a time. */
  private static AudioInputStream generate(String text, String voice) throws Exception {
    synchronized (SYNTHESIS) {
      if (!voice.equals(currentVoice)) {
        mary.setVoice(voice);
        currentVoice = voice;
      }
      return mary.generateAudio(text);
    }
  }

  /** Synthesises and plays one message on the calling (playback) thread. */
  private static void speak(String message, String voice, DoubleSupplier gain, long waited) {
    try {
      long synthStart = System.currentTimeMillis();
      trace("SYNTH-START", "waited=" + waited + "ms", message);
      if (voice != null && !voice.isEmpty() && mary.getAvailableVoices().contains(voice)) {
        spokenVoice = voice;
      }
      AudioInputStream audio = generate(message, spokenVoice);
      long audioMs = audio.getFrameLength() <= 0 ? -1L
          : Math.round(audio.getFrameLength() * 1000.0D / audio.getFormat().getFrameRate());
      trace("SYNTH-END", "took=" + (System.currentTimeMillis() - synthStart) + "ms audio="
          + audioMs + "ms", message);

      long playStart = System.currentTimeMillis();
      trace("PLAY-START", "", message);
      playAudio(audio, gain);
      audio.close();
      trace("PLAY-END", "took=" + (System.currentTimeMillis() - playStart) + "ms", message);
    } catch (Throwable e) {
      // An Error too, as when loading: one bad message must not end the playback thread.
      LOGGER.error("TTS playback failed for message: {}", message, e);
    }
  }

  private static void playAudio(AudioInputStream audioStream, DoubleSupplier gain)
      throws Exception {
    AudioFormat format = audioStream.getFormat();
    DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
    if (!AudioSystem.isLineSupported(info)) {
      LOGGER.error("Audio line not supported for format: {}", format);
      return;
    }
    SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info);
    line.open(format);
    line.start();
    try {
      byte[] buffer = new byte[AUDIO_BUFFER_SIZE];
      int bytesRead;
      while ((bytesRead = audioStream.read(buffer)) != -1) {
        // The line is Java Sound's, not Minecraft's, so the game's volume sliders reach it only
        // through this. Read per buffer, so a slider moved mid-sentence is heard at once.
        PcmVolume.apply(buffer, bytesRead, format,
            CsmTts.getVolume() * (float) gain.getAsDouble());
        line.write(buffer, 0, bytesRead);
      }
      line.drain();
    } finally {
      line.close();
    }
  }
}
