package com.micatechnologies.minecraft.csm.technology.radio;

import java.io.File;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraftforge.common.config.Configuration;

/**
 * The handheld radios' settings, in {@code config/csm_technology.cfg}: on a server, whether
 * players may talk and send messages and how far each make reaches; on a client, the microphone
 * and how loud the radios are.
 *
 * @since 2026.12
 */
public final class RadioConfig {

  private static final String SERVER = "radio_server";
  private static final String CLIENT = "radio_client";

  private static boolean voice = true;
  private static boolean text = true;
  private static int maxTransmitSeconds = 60;
  private static final Map<RadioModel, Integer> RANGES = new EnumMap<>(RadioModel.class);

  private static boolean microphone = true;
  private static float micGain = 1.0F;
  private static boolean automaticGain = true;
  private static float volume = 1.0F;
  private static boolean speakMessages = true;
  private static boolean showHud = true;

  private RadioConfig() {
  }

  /** Reads the file, writing it with its defaults the first time. */
  public static void load(File configDirectory) {
    Configuration config = new Configuration(new File(configDirectory, "csm_technology.cfg"));
    config.load();
    voice = config.getBoolean("voice", SERVER, true,
        "Let players talk over the handheld radios with their microphones (push to talk). "
            + "Off, the radios still carry typed messages, Morse and broadcast FM.");
    text = config.getBoolean("messages", SERVER, true,
        "Let players send typed messages (and messages keyed as Morse) over the radios.");
    maxTransmitSeconds = config.getInt("maxTransmitSeconds", SERVER, 60, 5, 600,
        "The longest one transmission may last before the radio stops it, as a real radio's "
            + "time-out timer does.");
    for (RadioModel model : RadioModel.values()) {
      RANGES.put(model, config.getInt("range_" + model.name().toLowerCase(Locale.ROOT), SERVER,
          model.getDefaultRange(), 16, 100_000,
          "How far a " + model.getBrand() + " " + model.getProduct()
              + " reaches radio to radio, in blocks. Repeaters (the Utilities telecom towers) "
              + "carry the radios that use them further."));
    }
    microphone = config.getBoolean("microphone", CLIENT, true,
        "Use the microphone for push to talk. Off, the talk key does nothing and the "
            + "microphone is never opened.");
    micGain = (float) config.getFloat("microphoneGain", CLIENT, 1.0F, 0.1F, 8.0F,
        "How much to boost the microphone before it is sent, ahead of the automatic gain.");
    automaticGain = config.getBoolean("microphoneAutomaticGain", CLIENT, true,
        "Bring the microphone to a steady speaking level, as a real radio's mic amplifier "
            + "does, so you are heard at the same loudness whatever your microphone's level. "
            + "Off, only microphoneGain is applied.");
    volume = (float) config.getFloat("volume", CLIENT, 1.0F, 0.0F, 2.0F,
        "How loud the radios play, on top of each radio's own volume and the game's "
            + "Master and Voice/Speech sliders.");
    speakMessages = config.getBoolean("speakMessages", CLIENT, true,
        "Read typed radio messages aloud through the CSM: Text to Speech module, when it is "
            + "installed.");
    showHud = config.getBoolean("showHud", CLIENT, true,
        "Show the radio's display (channel, talk and receive, messages) on the screen while a "
            + "radio you carry is on.");
    if (config.hasChanged()) {
      config.save();
    }
  }

  public static boolean isVoiceAllowed() {
    return voice;
  }

  public static boolean isTextAllowed() {
    return text;
  }

  public static int getMaxTransmitTicks() {
    return maxTransmitSeconds * 20;
  }

  /** How far a make reaches radio to radio, in blocks. */
  public static int rangeOf(RadioModel model) {
    Integer range = RANGES.get(model);
    return range != null ? range : model.getDefaultRange();
  }

  public static boolean isMicrophoneEnabled() {
    return microphone;
  }

  public static float getMicGain() {
    return micGain;
  }

  public static boolean isAutomaticGain() {
    return automaticGain;
  }

  public static float getVolume() {
    return volume;
  }

  public static boolean isSpeakMessages() {
    return speakMessages;
  }

  public static boolean isHudShown() {
    return showHud;
  }
}
