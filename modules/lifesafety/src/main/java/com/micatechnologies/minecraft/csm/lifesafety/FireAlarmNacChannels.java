package com.micatechnologies.minecraft.csm.lifesafety;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;

/**
 * The sound side of one notification appliance circuit owner: a fire alarm control panel, or a NAC
 * booster driving appliances of its own. It keeps, per channel, which players have the channel's
 * client-side {@code MovingSound} playing, and sends the start, update and stop packets
 * ({@link FireAlarmSoundPacket}) as players come into and go out of range.
 *
 * <p>Taken out of {@code TileEntityFireAlarmControlPanel} so a booster sounds its appliances exactly
 * as a panel sounds its own: the same channels, the same sound per horn tone, the same ranges, the
 * same strobe-only channel and the same handling of audible silence. Each owner's channels go out
 * with its own position appended ({@link #scoped}), so a client that hears a panel and its booster
 * at once keeps them apart.</p>
 *
 * <p>A player hears a channel only in the owner's dimension. Every online player is still walked,
 * so one who changes dimension while a channel plays is sent its stop: the positions alone, being
 * coordinates, could not tell the Nether's 100, 64, 100 from the Overworld's.</p>
 *
 * <p>Server side only; not thread safe (the server thread is the only caller).</p>
 *
 * @since 2026.12
 */
public final class FireAlarmNacChannels {

  static final String CHANNEL_VOICE_EVAC = "voiceevac";
  static final String CHANNEL_STORM = "storm";
  static final String CHANNEL_STROBE_ONLY = "strobeonly";
  /** The panel's own buzzer: a channel per panel (the position is appended), heard close by. */
  static final String CHANNEL_BUZZER_PREFIX = "panelbuzzer_";

  private final String scopeSuffix;
  private final int dimension;

  private final Map<String, HashSet<UUID>> channelActivePlayers = new HashMap<>();
  private final Set<String> lastActiveChannels = new HashSet<>();
  /** The positions each channel last went out with, so a changed list is sent on (#259). */
  private final Map<String, List<BlockPos>> lastSentPositions = new HashMap<>();
  /** How many ticks a channel too long to send whole has run, to send its nearest part afresh. */
  private final Map<String, Integer> partialTicks = new HashMap<>();
  /** Every this many looks (ten seconds), a player on such a channel gets the part nearest now. */
  private static final int PARTIAL_REFRESH = 10;
  private String lastVoiceEvacSoundSent;
  private boolean lastGlitchySent;

  /**
   * @param owner     the panel's or booster's position, appended to every channel name
   * @param dimension the dimension it is in: only players there hear it
   */
  public FireAlarmNacChannels(BlockPos owner, int dimension) {
    this.scopeSuffix = "@" + owner.getX() + "_" + owner.getY() + "_" + owner.getZ();
    this.dimension = dimension;
  }

  /** Whether a channel, by the name clients know it by, carries a spoken message, not a horn. */
  static boolean isVoice(String channel) {
    int at = channel.indexOf('@');
    String name = at < 0 ? channel : channel.substring(0, at);
    return name.equals(CHANNEL_VOICE_EVAC) || name.equals(CHANNEL_STORM);
  }

  /** The owner's dimension, which its listeners must be in. */
  public int getDimension() {
    return dimension;
  }

  /**
   * One alarm tick: sounds every channel the sorted appliances call for, or, silenced, only the
   * strobes, and stops the storm channel and any channel that was playing last tick and no longer
   * is (a horn removed, or its tone changed).
   *
   * @param players      every online player
   * @param appliances   the appliances that sound for the zones in alarm
   * @param silenced     audible silence: strobes only
   * @param voiceSound   the voice evacuation message's sound resource
   * @param glitchy      whether the voice evacuation message plays with dropouts
   */
  public void soundAlarm(List<EntityPlayerMP> players, FireAlarmApplianceSort appliances,
      boolean silenced, String voiceSound, boolean glitchy) {
    stopChannel(players, CHANNEL_STORM);
    float voiceRange = FireAlarmRanges.voiceEvac();
    float hornRange = FireAlarmRanges.horn();
    Set<String> current = new HashSet<>();

    if (silenced) {
      // Audible silence: stop the horns and voice evac, keep the strobes flashing
      stopChannel(players, CHANNEL_VOICE_EVAC);
      for (String hornChannel : appliances.hornGroups.keySet()) {
        stopChannel(players, hornChannel);
      }
      if (!appliances.allStrobes.isEmpty()) {
        manage(players, appliances.allStrobes, CHANNEL_STROBE_ONLY, "", hornRange, false);
        current.add(CHANNEL_STROBE_ONLY);
      }
    } else {
      if (!appliances.voiceEvac.isEmpty()) {
        // The message or its glitchiness changed: restart it on every client playing it
        boolean soundChanged = lastVoiceEvacSoundSent != null
            && !lastVoiceEvacSoundSent.equals(voiceSound);
        if (soundChanged || lastGlitchySent != glitchy) {
          stopChannel(players, CHANNEL_VOICE_EVAC);
        }
        manage(players, appliances.voiceEvac, CHANNEL_VOICE_EVAC, voiceSound, voiceRange, glitchy);
        lastVoiceEvacSoundSent = voiceSound;
        lastGlitchySent = glitchy;
        current.add(CHANNEL_VOICE_EVAC);
      }
      // One channel per horn tone
      for (Map.Entry<String, List<BlockPos>> entry : appliances.hornGroups.entrySet()) {
        manage(players, entry.getValue(), entry.getKey(), entry.getKey(), hornRange, false);
        current.add(entry.getKey());
      }
      // Strobe-only devices: positions with no sound, so the client flashes them and plays
      // nothing
      if (!appliances.strobeOnly.isEmpty()) {
        manage(players, appliances.strobeOnly, CHANNEL_STROBE_ONLY, "", hornRange, false);
        current.add(CHANNEL_STROBE_ONLY);
      }
    }

    for (String old : lastActiveChannels) {
      if (!current.contains(old)) {
        stopChannel(players, old);
      }
    }
    lastActiveChannels.clear();
    lastActiveChannels.addAll(current);
  }

  /**
   * One storm warning tick: the storm message on every speaker, whatever its zone.
   *
   * @param players  every online player
   * @param speakers the speakers
   * @param sound    the storm message's sound resource
   */
  public void soundStorm(List<EntityPlayerMP> players, List<BlockPos> speakers, String sound) {
    if (!speakers.isEmpty()) {
      manage(players, speakers, CHANNEL_STORM, sound, FireAlarmRanges.storm(), false);
    }
  }

  /** Stops the storm channel, if it plays. */
  public void stopStorm(List<EntityPlayerMP> players) {
    stopChannel(players, CHANNEL_STORM);
  }

  /** Forgets the voice evac message last sent, so the next alarm starts it afresh. */
  public void forgetVoiceEvac() {
    lastVoiceEvacSoundSent = null;
  }

  /** Whether any channel has a player on it. */
  public boolean isEmpty() {
    return channelActivePlayers.isEmpty();
  }

  /**
   * Starts a channel for the players who have come into range of any of its positions, stops it
   * for those who have left (or left the dimension), and sends a changed position list to the
   * players already on it without restarting their sound.
   *
   * @param players      every online player
   * @param positions    the positions the channel is heard from
   * @param channel      the channel's name, before {@link #scoped}
   * @param soundName    the sound resource, empty for strobes only
   * @param hearingRange how far it is heard, in blocks
   * @param glitchy      whether it plays with dropouts
   */
  public void manage(List<EntityPlayerMP> players, List<BlockPos> positions, String channel,
      String soundName, float hearingRange, boolean glitchy) {
    double hearingRangeSq = hearingRange * (double) hearingRange;
    HashSet<UUID> activePlayers =
        channelActivePlayers.computeIfAbsent(channel, k -> new HashSet<>());
    String scopedChannel = scoped(channel);

    // The list changed (devices came into or went out of loaded chunks): the players already on
    // this channel take the new list without their sound restarting. A list longer than a packet
    // carries goes to each player as the part nearest them, sent afresh as they may have moved.
    boolean partial = positions.size() > FireAlarmSoundPacket.MAX_POSITIONS;
    boolean refresh = partial && partialTicks.merge(channel, 1, Integer::sum) % PARTIAL_REFRESH == 0;
    List<BlockPos> lastSent = lastSentPositions.get(channel);
    if (lastSent != null && (refresh || !lastSent.equals(positions)) && !activePlayers.isEmpty()) {
      for (EntityPlayerMP player : players) {
        if (activePlayers.contains(player.getUniqueID())) {
          CsmLifeSafety.NETWORK.sendTo(FireAlarmSoundPacket.update(scopedChannel,
              nearest(positions, player.posX, player.posY, player.posZ,
                  FireAlarmSoundPacket.MAX_POSITIONS)), player);
        }
      }
    }
    lastSentPositions.put(channel, new ArrayList<>(positions));

    Set<UUID> online = new HashSet<>();
    for (EntityPlayerMP player : players) {
      UUID id = player.getUniqueID();
      online.add(id);
      boolean inRange = hears(player.dimension, player.posX, player.posY, player.posZ, dimension,
          positions, hearingRangeSq);
      if (inRange && !activePlayers.contains(id)) {
        CsmLifeSafety.NETWORK.sendTo(FireAlarmSoundPacket.start(scopedChannel, soundName,
            hearingRange, nearest(positions, player.posX, player.posY, player.posZ,
                FireAlarmSoundPacket.MAX_POSITIONS), glitchy), player);
        activePlayers.add(id);
      } else if (!inRange && activePlayers.contains(id)) {
        CsmLifeSafety.NETWORK.sendTo(FireAlarmSoundPacket.stop(scopedChannel), player);
        activePlayers.remove(id);
      }
    }
    // Players who disconnected
    activePlayers.removeIf(id -> !online.contains(id));
  }

  /**
   * Stops one channel for every player it plays for.
   *
   * @param players every online player
   * @param channel the channel, before {@link #scoped}
   */
  public void stopChannel(List<EntityPlayerMP> players, String channel) {
    lastSentPositions.remove(channel);
    partialTicks.remove(channel);
    HashSet<UUID> activePlayers = channelActivePlayers.get(channel);
    if (activePlayers == null || activePlayers.isEmpty()) {
      return;
    }
    FireAlarmSoundPacket stopPacket = FireAlarmSoundPacket.stop(scoped(channel));
    for (EntityPlayerMP player : players) {
      if (activePlayers.contains(player.getUniqueID())) {
        CsmLifeSafety.NETWORK.sendTo(stopPacket, player);
      }
    }
    activePlayers.clear();
  }

  /**
   * Stops every channel of this owner: a stop for each channel to every player it plays for.
   * Never the stop-all packet, which would also silence every other panel the player hears.
   *
   * @param players every online player
   */
  public void stopAll(List<EntityPlayerMP> players) {
    for (String channel : new ArrayList<>(channelActivePlayers.keySet())) {
      stopChannel(players, channel);
    }
    channelActivePlayers.clear();
    lastActiveChannels.clear();
    lastVoiceEvacSoundSent = null;
  }

  /**
   * The name a channel goes out under: the owner's position appended, so two owners that play the
   * same sound (or both run strobes) keep separate channels on a client that hears both. Shared
   * names let one owner's start replace the other's positions and its stop put the other's sound
   * and strobes out. The buzzer's channel already carries the position.
   *
   * @param channel the channel's name
   *
   * @return the name sent to clients
   */
  String scoped(String channel) {
    if (channel.startsWith(CHANNEL_BUZZER_PREFIX)) {
      return channel;
    }
    return channel + scopeSuffix;
  }

  /**
   * The positions nearest a listener, when there are more than can be sent: the rest are the ones
   * least likely to be heard or seen from there.
   *
   * @param positions the channel's positions
   * @param x         the listener's x
   * @param y         the listener's y
   * @param z         the listener's z
   * @param max       the most to keep
   *
   * @return the list itself when it is short enough, otherwise the nearest, nearest first
   */
  static List<BlockPos> nearest(List<BlockPos> positions, double x, double y, double z, int max) {
    if (positions.size() <= max) {
      return positions;
    }
    List<BlockPos> sorted = new ArrayList<>(positions);
    sorted.sort(Comparator.comparingDouble(p -> p.distanceSq(x, y, z)));
    return new ArrayList<>(sorted.subList(0, max));
  }

  /**
   * Whether a listener hears a channel: in the same dimension, and within range of one of its
   * positions (measured to the block's corner, as {@code Entity.getDistanceSq(BlockPos)} does).
   *
   * @param listenerDim    the listener's dimension
   * @param x              the listener's x
   * @param y              the listener's y
   * @param z              the listener's z
   * @param sourceDim      the panel's or booster's dimension
   * @param positions      the channel's positions
   * @param hearingRangeSq the hearing range, squared
   *
   * @return whether the listener hears it
   */
  static boolean hears(int listenerDim, double x, double y, double z, int sourceDim,
      List<BlockPos> positions, double hearingRangeSq) {
    if (listenerDim != sourceDim) {
      return false;
    }
    for (BlockPos pos : positions) {
      if (pos.distanceSq(x, y, z) <= hearingRangeSq) {
        return true;
      }
    }
    return false;
  }
}
