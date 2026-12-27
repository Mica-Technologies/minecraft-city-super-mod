package com.micatechnologies.minecraft.csm.codeutils;

import com.mojang.text2speech.Narrator;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Wrapper around Mojang's text-to-speech {@link Narrator} API. Provides a thread-safe, lazily
 * initialized narrator that speaks messages asynchronously without overlapping playback.
 *
 * @author Mica Technologies
 */
public class CsmNarrator {

  private static Narrator NARRATOR = null;
  private static final AtomicBoolean IS_NARRATOR_PLAYING = new AtomicBoolean(false);

  public static synchronized void init() {
    NARRATOR = Narrator.getNarrator();
  }

  public static synchronized void say(String message) {
    if (NARRATOR == null) {
      init();
    }
    if (!IS_NARRATOR_PLAYING.compareAndSet(false, true)) {
      return; // one message at a time: a second one is dropped, not spoken over the first
    }
    Narrator narrator = NARRATOR;
    Thread thread = new Thread(() -> {
      try {
        narrator.say(message);
      } finally {
        IS_NARRATOR_PLAYING.set(false);
      }
    }, "CSM narrator");
    thread.setDaemon(true);
    try {
      thread.start();
    } catch (Throwable t) {
      IS_NARRATOR_PLAYING.set(false);
      throw t;
    }
  }
}
