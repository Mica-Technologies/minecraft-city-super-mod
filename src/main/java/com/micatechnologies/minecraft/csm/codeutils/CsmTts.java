package com.micatechnologies.minecraft.csm.codeutils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import javax.sound.sampled.AudioInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The mod's speech facade. Everything that wants to say something calls this class; it speaks
 * through the {@link ICsmTtsEngine} the Text to Speech module registers, and through the system
 * narrator when there is no engine or the engine is not ready.
 *
 * <p>Keeping the fallback here rather than in the engine means one code path decides how a
 * message is spoken: an install without the Text to Speech module behaves exactly like an
 * install whose synthesizer failed to load, which is a case the mod already handled.</p>
 *
 * @author Mica Technologies
 * @version 2.0
 */
@SideOnly(Side.CLIENT)
public class CsmTts {

  private static final Logger LOGGER = LogManager.getLogger("CSM-TTS");
  private static final String DEFAULT_VOICE = "cmu-slt-hsmm";
  private static final String[][] KNOWN_VOICES = {
      {"cmu-slt-hsmm", "CMU SLT (Female, US)"},
      {"cmu-rms-hsmm", "CMU RMS (Male, US)"},
      {"dfki-spike-hsmm", "DFKI Spike (Male, GB)"},
      {"dfki-prudence-hsmm", "DFKI Prudence (Female, GB)"}
  };

  /**
   * How much a server may make this client say: enough for a few modules and bells going off
   * together, which the engine then speaks one after another.
   */
  private static final CsmRateLimit FROM_SERVER = new CsmRateLimit(4, 5_000L);

  /**
   * The registered speech engine, or {@code null} when the Text to Speech module is not
   * installed. Volatile because the module registers it on the main thread and speech runs on
   * its own threads.
   */
  private static volatile ICsmTtsEngine engine;

  /**
   * Registers the speech engine to speak through. Called from the Text to Speech module's
   * pre-initialization; the last engine registered wins.
   *
   * @param ttsEngine the engine to speak through
   *
   * @since 2.0
   */
  public static void setEngine(ICsmTtsEngine ttsEngine) {
    engine = ttsEngine;
  }

  /**
   * How loud speech should be, from the player's sound settings: the Master slider times the
   * Voice/Speech slider, 0 to 1.
   *
   * <p>Speech is not played through Minecraft's sound system -- the synthesizer writes its own
   * audio line -- so no slider applied to it until an engine asked for this. Voice/Speech is the
   * category vanilla added for narration, and the one a player expects to turn this down.
   * Cheap enough to read per audio buffer, so a slider moved mid-sentence takes effect at once.</p>
   *
   * @return the playback gain, 0 to 1
   *
   * @since 2026.9
   */
  public static float getVolume() {
    GameSettings settings = Minecraft.getMinecraft().gameSettings;
    if (settings == null) {
      return 1.0F;
    }
    return settings.getSoundLevel(SoundCategory.MASTER)
        * settings.getSoundLevel(SoundCategory.VOICE);
  }

  /**
   * Starts loading the speech engine, if one is registered. Loading is asynchronous, so this
   * returns immediately. The engine is loaded on first use rather than at launch; call this as
   * soon as speech is likely (a screen that picks a voice, a board coming into range), so it is
   * ready by the time something speaks.
   */
  public static void startInit() {
    ICsmTtsEngine ttsEngine = engine;
    if (ttsEngine != null) {
      ttsEngine.startInit();
    }
  }

  /**
   * Gets whether a speech engine is registered, loaded or not.
   *
   * @return {@code true} if the Text to Speech module is installed
   *
   * @since 2026.9
   */
  public static boolean hasEngine() {
    return engine != null;
  }

  /**
   * Gets whether a speech engine is registered and has finished loading.
   *
   * @return {@code true} if speech will be synthesized rather than narrated
   */
  public static boolean isReady() {
    ICsmTtsEngine ttsEngine = engine;
    return ttsEngine != null && ttsEngine.isReady();
  }

  /**
   * Gets whether a speech engine is loading. One that has been started ({@link #startInit()}) and
   * is neither ready nor loading has failed.
   *
   * @return {@code true} from {@link #startInit()} until the engine is ready or has failed
   *
   * @since 2026.12
   */
  public static boolean isLoading() {
    ICsmTtsEngine ttsEngine = engine;
    return ttsEngine != null && ttsEngine.isLoading();
  }

  /**
   * Synthesizes speech and hands it over instead of playing it, for something with a sound
   * source of its own. Nothing is queued and the player's volume sliders are not applied. Other
   * mods call this by reflection (LDEncore's radio stations), so its signature is a contract.
   *
   * <p>It blocks, for seconds on a long text: call it from a worker thread, never the client's.
   * It does not start the engine; call {@link #startInit()} and wait for {@link #isReady()}.</p>
   *
   * @param text  the text to synthesize
   * @param voice the id of the voice, or null or empty for {@link #getDefaultVoice()}
   *
   * @return the audio, whose format gives its sample rate (it differs between voices), or
   *     {@code null} if there is none: no engine, not loaded, blank text, an unknown voice or a
   *     failure. Never throws
   *
   * @since 2026.12
   */
  public static AudioInputStream synthesize(String text, String voice) {
    ICsmTtsEngine ttsEngine = engine;
    if (ttsEngine == null || !ttsEngine.isReady() || text == null || text.trim().isEmpty()) {
      return null;
    }
    return ttsEngine.synthesize(text, voice == null || voice.isEmpty() ? DEFAULT_VOICE : voice);
  }

  public static String getDefaultVoice() {
    return DEFAULT_VOICE;
  }

  public static String[][] getKnownVoices() {
    return KNOWN_VOICES;
  }

  /**
   * Gets the ids of the voices that can be selected. These are the engine's voices once it has
   * loaded, and the known-voice list before that (or with no engine at all), so the selector in
   * the block's GUI always has something to offer.
   *
   * @return the selectable voice ids
   */
  public static List<String> getAvailableVoiceIds() {
    ICsmTtsEngine ttsEngine = engine;
    if (ttsEngine != null) {
      List<String> ids = ttsEngine.getAvailableVoiceIds();
      if (ids != null) {
        return ids;
      }
    }
    List<String> fallback = new ArrayList<>();
    for (String[] v : KNOWN_VOICES) {
      fallback.add(v[0]);
    }
    return fallback;
  }

  /**
   * Gets the human-readable name of a voice, or the id itself when the voice is not one of the
   * known ones.
   *
   * @param voiceId the id of the voice
   *
   * @return the display name of the voice
   */
  public static String getDisplayName(String voiceId) {
    for (String[] entry : KNOWN_VOICES) {
      if (entry[0].equals(voiceId)) {
        return entry[1];
      }
    }
    return voiceId;
  }

  /**
   * Says the given message in the given voice. Speech is asynchronous either way. The first
   * message starts the engine loading, and a message given while it loads is spoken once it has
   * (the latest one, if several arrive); one given when the engine has failed to load, or with
   * no engine at all, goes to the system narrator instead.
   *
   * @param message the text to speak
   * @param voice   the id of the voice to speak it in
   */
  public static void say(String message, String voice) {
    // Silenced by the player's sound settings: say nothing. This is the only volume the system
    // narrator can honour -- Mojang's text2speech has no volume of its own -- so without it a
    // muted game would still talk. The engine applies the level itself, sample by sample.
    if (getVolume() <= 0.0F) {
      trace("MUTED", message);
      return;
    }
    ICsmTtsEngine ttsEngine = engine;
    if (ttsEngine == null) {
      trace("NARRATOR no-engine", message);
      CsmNarrator.say(message);
      return;
    }

    // The engine loads on first use, off the client thread: the first thing to speak starts it.
    // Idempotent once loading has started.
    ttsEngine.startInit();

    if (!ttsEngine.isReady() && !ttsEngine.isLoading()) {
      // Failed to load: the system narrator, without blocking.
      trace("NARRATOR engine-failed", message);
      CsmNarrator.say(message);
      return;
    }

    // Ready, or still loading: a loading engine holds the message and speaks it when it is.
    ttsEngine.say(message, voice);
  }

  /**
   * Says a message a server sent, as {@link #say(String, String)} does, unless too many have come
   * in the last few seconds: the synthesizer is the player's, so a server may not flood it. Call
   * it on the client thread.
   *
   * @param message the text to speak
   * @param voice   the id of the voice to speak it in
   *
   * @since 2026.12
   */
  public static void sayFromServer(String message, String voice) {
    if (FROM_SERVER.allow(System.currentTimeMillis())) {
      say(message, voice);
    } else {
      trace("TOO-MANY", message);
    }
  }

  /**
   * Says a message as {@link #say(String, String)} does, at a loudness that may change while it
   * plays (a loudspeaker the listener walks away from), and says when it is over.
   *
   * @param message  the text to speak
   * @param voice    the id of the voice to speak it in
   * @param gain     how loud it is, 0 to 1, on top of the player's sliders; read off the client
   *                 thread. The system narrator cannot honour it
   * @param finished run once, on any thread, when the message has been spoken or given up on
   *
   * @return whether {@code finished} will be (or has been) run; false for the system narrator,
   *     which never says when it is done
   *
   * @since 2026.12
   */
  public static boolean say(String message, String voice, DoubleSupplier gain,
      Runnable finished) {
    ICsmTtsEngine ttsEngine = engine;
    if (getVolume() <= 0.0F) {
      trace("MUTED", message);
      finished.run();
      return true;
    }
    if (ttsEngine != null) {
      ttsEngine.startInit();
      if (ttsEngine.isReady() || ttsEngine.isLoading()) {
        return ttsEngine.say(message, voice, gain, finished);
      }
    }
    say(message, voice);
    return false;
  }

  /** One line of the speech trace; the engine logs the stages after this under the same logger. */
  private static void trace(String stage, String message) {
    if (LOGGER.isDebugEnabled()) {
      LOGGER.debug("[tts] t={} {} \"{}\"", System.currentTimeMillis(), stage, message);
    }
  }
}
