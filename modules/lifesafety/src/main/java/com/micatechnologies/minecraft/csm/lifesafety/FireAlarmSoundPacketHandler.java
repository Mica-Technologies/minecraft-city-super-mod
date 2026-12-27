package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.CsmSoundLoops;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Client-side handler for fire alarm sound packets. Manages multiple concurrent
 * {@link FireAlarmVoiceEvacSound} instances keyed by channel name, allowing voice evac, storm,
 * and multiple horn sound types to play simultaneously with independent distance-based volume.
 * Also maintains the {@link ActiveStrobeRegistry} for visual strobe rendering.
 */
public class FireAlarmSoundPacketHandler implements
    IMessageHandler<FireAlarmSoundPacket, IMessage> {

  private static final Map<String, FireAlarmVoiceEvacSound> activeSounds = new HashMap<>();

  @Override
  public IMessage onMessage(FireAlarmSoundPacket message, MessageContext ctx) {
    Minecraft.getMinecraft().addScheduledTask(() -> handlePacket(message));
    return null;
  }

  @SideOnly(Side.CLIENT)
  private static void handlePacket(FireAlarmSoundPacket message) {
    String channel = message.getChannel();

    if (!message.isStart()) {
      if (channel == null || channel.isEmpty()) {
        // Empty channel = stop all sounds
        stopAllSounds();
      } else {
        // Stop specific channel
        stopChannel(channel);
      }
      return;
    }

    // Ignore malformed start packets with null/empty channel
    if (channel == null || channel.isEmpty()) {
      return;
    }

    // Update: the same channel with a new list of positions; its sound plays on
    if (message.isUpdate()) {
      ActiveStrobeRegistry.setChannel(channel, message.getSpeakerPositions());
      FireAlarmVoiceEvacSound playing = activeSounds.get(channel);
      if (playing != null) {
        playing.setSpeakerPositions(message.getSpeakerPositions());
      }
      return;
    }

    // Start: stop existing sound on this channel, then create a new one
    if (message.getSpeakerPositions().isEmpty()) {
      return;
    }

    stopChannel(channel);

    // Register this channel's positions with the strobe registry
    ActiveStrobeRegistry.setChannel(channel, message.getSpeakerPositions());

    // Strobe-only channels have an empty sound resource — register positions but skip sound
    String soundResource = message.getSoundResource();
    if (soundResource == null || soundResource.isEmpty()) {
      return;
    }

    FireAlarmVoiceEvacSound sound = new FireAlarmVoiceEvacSound(
        new ResourceLocation(soundResource),
        message.getSpeakerPositions(),
        message.getHearingRange(),
        message.isGlitchy());
    activeSounds.put(channel, sound);
    Minecraft.getMinecraft().getSoundHandler().playSound(sound);
  }

  /** Starts a channel again when the sound engine has dropped it. Called once, at launch. */
  @SideOnly(Side.CLIENT)
  static void watchLoops() {
    CsmSoundLoops.watch(activeSounds, FireAlarmVoiceEvacSound::restarted);
  }

  /** Whether a voice evacuation or storm message (not a horn) is heard at a place now. */
  @SideOnly(Side.CLIENT)
  static boolean isVoiceHeardAt(double x, double y, double z) {
    for (Map.Entry<String, FireAlarmVoiceEvacSound> e : activeSounds.entrySet()) {
      if (FireAlarmNacChannels.isVoice(e.getKey()) && e.getValue().isHeardAt(x, y, z)) {
        return true;
      }
    }
    return false;
  }

  @SideOnly(Side.CLIENT)
  private static void stopChannel(String channel) {
    FireAlarmVoiceEvacSound sound = activeSounds.remove(channel);
    if (sound != null) {
      sound.stopPlaying();
      Minecraft.getMinecraft().getSoundHandler().stopSound(sound);
    }
    ActiveStrobeRegistry.removeChannel(channel);
  }

  /**
   * Stops all currently playing fire alarm sounds across all channels.
   */
  @SideOnly(Side.CLIENT)
  public static void stopAllSounds() {
    for (FireAlarmVoiceEvacSound sound : activeSounds.values()) {
      sound.stopPlaying();
      Minecraft.getMinecraft().getSoundHandler().stopSound(sound);
    }
    activeSounds.clear();
    ActiveStrobeRegistry.clearAll();
  }
}
