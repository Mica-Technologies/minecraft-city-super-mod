package com.micatechnologies.minecraft.csm.tts;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.CsmTts;
import java.io.ByteArrayOutputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.sound.sampled.AudioInputStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Speech handed over as audio, by the real synthesizer. Nothing here is played. */
class MaryTtsEngineTest {

  private static final String TEXT = "You are listening to K S R W 92.5 FM.";
  private static final MaryTtsEngine ENGINE = new MaryTtsEngine();

  @BeforeAll
  static void load() throws Exception {
    assertNull(CsmTts.synthesize(TEXT, ""), "no engine");
    CsmTts.setEngine(ENGINE);
    assertFalse(CsmTts.isLoading());
    assertNull(CsmTts.synthesize(TEXT, ""), "not loaded");
    CsmTts.startInit();
    for (int i = 0; i < 600 && CsmTts.isLoading(); i++) {
      Thread.sleep(100);
    }
    assertTrue(CsmTts.isReady());
    assertFalse(CsmTts.isLoading());
  }

  @AfterAll
  static void unload() {
    CsmTts.setEngine(null);
  }

  private static byte[] bytes(AudioInputStream audio) throws Exception {
    assertNotNull(audio);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buffer = new byte[8192];
    for (int n; (n = audio.read(buffer)) > 0; ) {
      out.write(buffer, 0, n);
    }
    return out.toByteArray();
  }

  @Test
  void everyVoiceGivesTheSameMonoAudioEachTime() throws Exception {
    for (String[] voice : CsmTts.getKnownVoices()) {
      AudioInputStream audio = CsmTts.synthesize(TEXT, voice[0]);
      assertNotNull(audio, voice[0]);
      assertEquals(1, audio.getFormat().getChannels());
      assertEquals(16, audio.getFormat().getSampleSizeInBits());
      byte[] first = bytes(audio);
      assertTrue(first.length > 16000, voice[0]);
      assertArrayEquals(first, bytes(CsmTts.synthesize(TEXT, voice[0])), voice[0]);
    }
  }

  @Test
  void noVoiceIsTheDefaultOneWhateverWasUsedLast() throws Exception {
    byte[] standard = bytes(CsmTts.synthesize(TEXT, CsmTts.getDefaultVoice()));
    bytes(CsmTts.synthesize(TEXT, "dfki-spike-hsmm"));
    assertArrayEquals(standard, bytes(CsmTts.synthesize(TEXT, null)));
    bytes(CsmTts.synthesize(TEXT, "dfki-spike-hsmm"));
    assertArrayEquals(standard, bytes(CsmTts.synthesize(TEXT, "")));
  }

  @Test
  void nothingToSayAndUnknownVoicesAreNull() {
    assertNull(CsmTts.synthesize(null, ""));
    assertNull(CsmTts.synthesize("  ", ""));
    assertNull(CsmTts.synthesize("!!!", ""));
    assertNull(CsmTts.synthesize(TEXT, "no-such-voice"));
  }

  @Test
  void theCallersClassLoaderIsPutBack() throws Exception {
    Thread thread = Thread.currentThread();
    ClassLoader before = thread.getContextClassLoader();
    try (URLClassLoader blind = new URLClassLoader(new URL[0], null)) {
      thread.setContextClassLoader(blind);
      assertNotNull(CsmTts.synthesize(TEXT, ""));
      assertSame(blind, thread.getContextClassLoader());
    } finally {
      thread.setContextClassLoader(before);
    }
  }

  @Test
  void theLockSayTakesIsFreeDuringSynthesis() throws Exception {
    StringBuilder text = new StringBuilder();
    for (int i = 0; i < 40; i++) {
      text.append("This is one more sentence of a very long announcement. ");
    }
    AtomicReference<AudioInputStream> audio = new AtomicReference<>();
    CountDownLatch started = new CountDownLatch(1);
    Thread worker = new Thread(() -> {
      started.countDown();
      audio.set(CsmTts.synthesize(text.toString(), ""));
    });
    worker.start();
    assertTrue(started.await(5, TimeUnit.SECONDS));
    Thread.sleep(200);
    synchronized (MaryTtsEngine.class) {
      assertTrue(worker.isAlive(), "say() waited for the synthesis to finish");
      assertNull(audio.get());
    }
    worker.join(60_000);
    assertNotNull(audio.get());
  }
}
