package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.CsmConfig;
import com.micatechnologies.minecraft.csm.api.firealarm.CsmFireAlarmQuery;
import com.micatechnologies.minecraft.csm.api.firealarm.FireAlarmEvent;
import com.micatechnologies.minecraft.csm.api.firealarm.FireAlarmPanelRegistry;
import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmChunks;
import com.micatechnologies.minecraft.csm.codeutils.CsmServerThread;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.common.FMLCommonHandler;

/**
 * Tile entity for the fire alarm control panel block. Manages alarm state, device scanning,
 * sound dispatching to linked sounder/speaker blocks, and synchronization with clients.
 *
 * @author Mica Technologies
 * @since 2026.4
 */

public class TileEntityFireAlarmControlPanel extends AbstractTickableTileEntity {

  private static final int tickRate = 20;

  // NBT keys — shortened for save/sync size. LEGACY_* variants are only read for worlds saved
  // before the optimization; new writes only emit the short form.
  private static final String soundIndexKey = "sIx";
  private static final String legacySoundIndexKey = "soundIndex";
  private static final String alarmKey = "a";
  private static final String legacyAlarmKey = "alarm";
  private static final String alarmStormKey = "aSm";
  private static final String legacyAlarmStormKey = "alarmStorm";
  /** The linked appliances, as a flat IntArray of x, y, z triples. */
  private static final String connectedAppliancesKey = "appL";
  /**
   * The appliances as one newline-separated string, which every panel saved before the int array
   * has. Read, never written: a string tag over 65,535 bytes (some 4,000 appliances) cannot be
   * saved and takes its whole chunk with it. When both are there the string wins, since only an
   * outside edit (a build script, {@code /blockdata}) can have put it on a current panel.
   */
  private static final String connectedAppliancesTextKey = "apps";
  private static final String legacyConnectedAppliancesKey = "connectedAppliances";
  private static final String alarmAnnouncedKey = "aAn";
  private static final String legacyAlarmAnnouncedKey = "alarmAnnounced";
  private static final String audibleSilenceKey = "aSi";
  private static final String legacyAudibleSilenceKey = "audibleSilence";
  private static final String glitchyKey = "gl";
  private static final String legacyGlitchyKey = "glitchy";
  private static final String acknowledgedKey = "akd";
  private static final String drillKey = "drl";
  private static final String troubleKey = "trb";
  /**
   * How many missing devices the last ACK covered, in a panel saved before {@code trP}: that many
   * are taken as acknowledged as they are found missing.
   */
  private static final String troubleAcknowledgedKey = "trA";
  /** The missing devices the last ACK covered, as a flat IntArray of x, y, z triples. */
  private static final String troubleAcknowledgedPosKey = "trP";
  /** The devices that have reported in this alarm, as a flat IntArray of x, y, z triples. */
  private static final String reportedDevicesKey = "aRp";
  private static final String alarmOriginPosKey = "aoP";
  private static final String alarmOriginNameKey = "aoN";
  /** Initiating devices that report to this panel, as a flat IntArray of x, y, z triples. */
  private static final String initiatingDevicesKey = "init";
  /**
   * The appliances' zones (#335), as a flat IntArray of x, y, z, zone quads. Only appliances in a
   * zone other than 0 are listed, so a panel saved before zones existed has every appliance in the
   * general zone.
   */
  private static final String applianceZonesKey = "apZ";
  /** The zones in alarm, as a {@link FireAlarmZones} mask. Absent in an alarm saved before zones. */
  private static final String alarmZonesKey = "aZn";
  /** The zone of the device that raised the alarm. */
  private static final String alarmOriginZoneKey = "aoZ";
  /** Whether every report in this alarm was carbon monoxide, which a home sounds in T4. */
  private static final String carbonMonoxideKey = "aCo";

  /**
   * Appliances to add, as a flat int array of x, y, z triples. Never written: it is read once,
   * merged into {@link #connectedAppliancesKey} and dropped, so {@code /blockdata} can add
   * appliances without repeating the ones already there:
   * {@code /blockdata x y z {appsList:[I;x,y,z,x,y,z]}}.
   */
  private static final String appliancesListKey = "appsList";
  /**
   * Most appliances one panel takes. It is past any building one panel should serve, and as many
   * positions as one channel sends to a client; a larger system goes on NAC boosters. A panel
   * saved with more keeps them all.
   */
  public static final int MAX_APPLIANCES = 4096;
  /** Shortest time between two activation announcements from one panel. */
  static final int ANNOUNCE_INTERVAL_TICKS = 600; // 30 seconds
  private static final String[] SOUND_RESOURCE_NAMES = {"csm:svenew",
      "csm:sveold",
      "csm:simplex_voice_evac_old_alt",
      "csm:mills_firealarm",
      "csm:lms_voice_evac",
      "csm:notifier_voice_evac",
      "csm:notifier_voice_evac_alt",
      "csm:notifier_voice_evac_alt2",
      "csm:notifier_ucla_voice_evac",
      "csm:awful_notifier_ve",
      "csm:mclalsve",
      "csm:firecom8500",
      "csm:simplex_voice_evac_old_alt2",
      "csm:bsp_the_lofts_voic_evac",
      "csm:est_preint_voice_evac",
      "csm:fci_voic_evac_female",
      "csm:fci_voic_evac_male"};
  private static final String[] SOUND_NAMES = {"Simplex Voice Evac 1",
      "Simplex Voice Evac 2",
      "Simplex Voice Evac 3",
      "Notifier Voice Evac 1",
      "Notifier Voice Evac 2",
      "Notifier Voice Evac 3",
      "Notifier Voice Evac 4",
      "Notifier Voice Evac 5",
      "Notifier UCLA Voice Evac",
      "Notifier Voice Evac 6",
      "Mica Voice Evac 1",
      "Firecom 8500",
      "Simplex Voice Evac 4",
      "BSP The Lofts Voice Evac",
      "EST Preintelligent Voice Evac",
      "FCI Voice Evac (Female)",
      "FCI Voice Evac (Male)"};
  static final String STORM_SOUND_NAME = "csm:notifier_tornado_voice_evac";
  /** How often the appliance cache is rebuilt, to catch a horn's tone changed by hand. */
  static final int CACHE_REFRESH_TICKS = 6000; // ~5 minutes

  /** The panel's own buzzer: a channel per panel (the position is appended), heard close by. */
  private static final String CHANNEL_BUZZER_PREFIX = FireAlarmNacChannels.CHANNEL_BUZZER_PREFIX;
  private static final float BUZZER_HEARING_RANGE = 12.0f;

  /**
   * The NAC boosters linked to this panel, as a flat IntArray of x, y, z triples. The booster keeps
   * the link itself; this is the reverse index, for the status, the census and supervision.
   */
  private static final String boostersKey = "nacB";

  /** In link order; a set, so a large building links and loads without a scan per device. */
  private final Set<BlockPos> connectedAppliances = new LinkedHashSet<>();
  private final ArrayList<BlockPos> linkedBoosters = new ArrayList<>();
  private int soundIndex;
  private boolean alarm;
  private boolean alarmStorm;
  private boolean alarmAnnounced;
  private boolean audibleSilence;
  private boolean glitchy;
  private boolean acknowledged;
  private boolean drill;
  /**
   * A linked appliance has gone missing and nobody has acknowledged it yet. Latched: it stays
   * set until ACK even once the panel forgets the device, as a real panel's trouble does.
   */
  private boolean trouble;
  /**
   * The missing devices the last ACK covered, so only a new loss sounds trouble again. Positions
   * rather than a count: a missing device whose chunk unloads cannot be counted, and would beep
   * again each time its chunk came back. Saved, or every world load would beep again too.
   */
  private final Set<BlockPos> acknowledgedMissing = new HashSet<>();
  /** From {@link #troubleAcknowledgedKey}: acknowledged devices whose positions are not known. */
  private int acknowledgedUnknown;
  private String lastBuzzerSound = null;
  private BlockPos alarmOriginPos;
  private String alarmOriginName = "";
  private final Set<BlockPos> initiatingDevices = new LinkedHashSet<>();
  /**
   * The devices that have reported in this alarm. A detector reports again on every look while it
   * still sees the fire, and that must not undo SILENCE.
   */
  private final Set<BlockPos> reportedDevices = new LinkedHashSet<>();
  /** Appliance zones other than 0; an appliance not here is in the general zone. */
  private final Map<BlockPos, Integer> applianceZones = new HashMap<>();
  /** The zones in alarm (a {@link FireAlarmZones} mask); 0 when the panel is not in alarm. */
  private int alarmZones;
  private int alarmOriginZone;
  private boolean carbonMonoxideOnly;
  private boolean alarmWasActive = false;
  /** World time of the last activation announcement, which spaces them out. */
  private transient long lastAnnouncedAt = -ANNOUNCE_INTERVAL_TICKS;
  private int cacheRefreshTickCounter = 0;

  /**
   * The channels this panel plays (voice evac, storm, each horn tone, the strobes, the buzzer),
   * and which players have each: shared with the NAC booster. Made on first use, once the panel
   * knows its position and world.
   */
  private transient FireAlarmNacChannels channels;

  /**
   * How many linked devices were in loaded chunks at the last look. The appliance cache skips a
   * device whose chunk is not loaded, so when this changes the cache is rebuilt: otherwise a
   * strobe whose chunk loaded after the alarm started was not flashed for up to five minutes.
   */
  private transient int loadedDeviceCount = -1;

  // Cached appliance categorization — avoids getBlockState on every appliance every tick.
  // Rebuilt when connectedAppliances changes or periodically to catch manual sound changes.
  // cachedVoiceEvacPositions being null is the "rebuild" flag, as it always was.
  private transient List<BlockPos> cachedVoiceEvacPositions;
  private transient FireAlarmApplianceSort cachedSort;
  /** Residential alarms indexed as initiating devices whose zone is in alarm; they sound too. */
  private transient List<BlockPos> cachedResidentialPositions;

  @Override
  public void readNBT(NBTTagCompound compound) {
    int storedSoundIndex = readInt(compound, soundIndexKey, legacySoundIndexKey, 0);
    soundIndex = validSoundIndex(storedSoundIndex);
    if (soundIndex != storedSoundIndex) {
      // Only the in-game controls check the range. A value written straight into the NBT (by a
      // build script, an editor, a newer version with more messages) arrives here unchecked, and
      // used as it is it throws on every alarm tick, which silences the voice message. The valid
      // value is what the panel saves from here on.
      // Asked for by name: the mod class is not loadable where a saved panel is read in a test.
      org.apache.logging.log4j.LogManager.getLogger(
          com.micatechnologies.minecraft.csm.CsmConstants.MOD_NAMESPACE).warn(
          "Fire alarm control panel at {} had voice evac message index {}, outside 0..{}; "
              + "using message 0",
          getPos(), storedSoundIndex, SOUND_RESOURCE_NAMES.length - 1);
    }
    alarm = readBool(compound, alarmKey, legacyAlarmKey);
    alarmStorm = readBool(compound, alarmStormKey, legacyAlarmStormKey);
    alarmAnnounced = readBool(compound, alarmAnnouncedKey, legacyAlarmAnnouncedKey);
    audibleSilence = readBool(compound, audibleSilenceKey, legacyAudibleSilenceKey);
    glitchy = readBool(compound, glitchyKey, legacyGlitchyKey);
    acknowledged = compound.getBoolean(acknowledgedKey);
    drill = compound.getBoolean(drillKey);
    trouble = compound.getBoolean(troubleKey);
    acknowledgedUnknown = Math.max(0, compound.getInteger(troubleAcknowledgedKey));
    acknowledgedMissing.clear();
    readPositions(compound, troubleAcknowledgedPosKey, acknowledgedMissing);
    reportedDevices.clear();
    if (alarm) {
      readPositions(compound, reportedDevicesKey, reportedDevices);
    }

    int[] origin = compound.getIntArray(alarmOriginPosKey);
    alarmOriginPos = origin.length == 3 ? new BlockPos(origin[0], origin[1], origin[2]) : null;
    alarmOriginName = compound.getString(alarmOriginNameKey);

    initiatingDevices.clear();
    readPositions(compound, initiatingDevicesKey, initiatingDevices);

    connectedAppliances.clear();
    String appliancesBlob = null;
    if (compound.hasKey(connectedAppliancesTextKey, Constants.NBT.TAG_STRING)) {
      appliancesBlob = compound.getString(connectedAppliancesTextKey);
    } else if (compound.hasKey(legacyConnectedAppliancesKey)) {
      appliancesBlob = compound.getString(legacyConnectedAppliancesKey);
    }
    if (appliancesBlob != null) {
      readAppliancesText(appliancesBlob);
    } else {
      readPositions(compound, connectedAppliancesKey, connectedAppliances);
    }
    compound.removeTag(connectedAppliancesTextKey);

    int[] added = compound.getIntArray(appliancesListKey);
    for (int i = 0; i + 2 < added.length && !isApplianceListFull(); i += 3) {
      connectedAppliances.add(new BlockPos(added[i], added[i + 1], added[i + 2]));
    }
    compound.removeTag(appliancesListKey);

    linkedBoosters.clear();
    int[] boosters = compound.getIntArray(boostersKey);
    for (int i = 0; i + 2 < boosters.length; i += 3) {
      linkedBoosters.add(new BlockPos(boosters[i], boosters[i + 1], boosters[i + 2]));
    }

    applianceZones.clear();
    int[] zones = compound.getIntArray(applianceZonesKey);
    for (int i = 0; i + 3 < zones.length; i += 4) {
      BlockPos bp = new BlockPos(zones[i], zones[i + 1], zones[i + 2]);
      int zone = FireAlarmZones.clamp(zones[i + 3]);
      if (zone != FireAlarmZones.GENERAL && connectedAppliances.contains(bp)) {
        applianceZones.put(bp, zone);
      }
    }
    // An alarm saved before zones sounded everything, so it still does
    alarmZones = compound.hasKey(alarmZonesKey) ? compound.getInteger(alarmZonesKey)
        & FireAlarmZones.ALL : 0;
    if (alarm && alarmZones == 0) {
      alarmZones = FireAlarmZones.ALL;
    } else if (!alarm) {
      alarmZones = 0;
    }
    alarmOriginZone = FireAlarmZones.clamp(compound.getInteger(alarmOriginZoneKey));
    carbonMonoxideOnly = alarm && compound.getBoolean(carbonMonoxideKey);

    cachedVoiceEvacPositions = null;

    // Strip legacy long-form keys so subsequent writes produce only short-form output
    compound.removeTag(legacySoundIndexKey);
    compound.removeTag(legacyAlarmKey);
    compound.removeTag(legacyAlarmStormKey);
    compound.removeTag(legacyAlarmAnnouncedKey);
    compound.removeTag(legacyAudibleSilenceKey);
    compound.removeTag(legacyGlitchyKey);
    compound.removeTag(legacyConnectedAppliancesKey);

    // Re-register with the API registry if this panel was saved with an active alarm.
    // NOTE: this does NOT cover the chunk-load path — TileEntity.create calls setWorldCreate
    // (an empty no-op in vanilla 1.12.2) before readFromNBT, so `world` is still null here when
    // a panel is read back off disk. onLoad() below is what actually restores the registration;
    // this block only helps on paths where the TE already has a world (e.g. a re-read after
    // placement). Keep both — they are cheap and idempotent.
    registerActiveAlarms();
  }

  /** Reads the appliances of a panel saved as text, skipping any entry that is not a position. */
  private void readAppliancesText(String blob) {
    int malformed = 0;
    for (String position : blob.split("\n")) {
      String[] coordinates = position.split(" ");
      if (coordinates.length != 3) {
        continue;
      }
      try {
        connectedAppliances.add(new BlockPos(Integer.parseInt(coordinates[0]),
            Integer.parseInt(coordinates[1]), Integer.parseInt(coordinates[2])));
      } catch (NumberFormatException e) {
        malformed++;
      }
    }
    if (malformed > 0) {
      // Thrown on, this would make the game discard the whole panel
      org.apache.logging.log4j.LogManager.getLogger(
          com.micatechnologies.minecraft.csm.CsmConstants.MOD_NAMESPACE).warn(
          "Fire alarm control panel at {} had {} appliance positions that could not be read; "
              + "they were skipped", getPos(), malformed);
    }
  }

  private static void readPositions(NBTTagCompound compound, String key, Collection<BlockPos> to) {
    int[] flat = compound.getIntArray(key);
    for (int i = 0; i + 2 < flat.length; i += 3) {
      to.add(new BlockPos(flat[i], flat[i + 1], flat[i + 2]));
    }
  }

  private static void writePositions(NBTTagCompound compound, String key,
      Collection<BlockPos> positions) {
    int[] flat = new int[positions.size() * 3];
    int i = 0;
    for (BlockPos bp : positions) {
      flat[i++] = bp.getX();
      flat[i++] = bp.getY();
      flat[i++] = bp.getZ();
    }
    compound.setIntArray(key, flat);
  }

  /**
   * Restores this panel's entries in {@link FireAlarmPanelRegistry} when the tile entity is
   * added to the world.
   * <p>
   * Required for correctness on dedicated servers: {@link #onChunkUnload()} drops the
   * registration when a chunk unloads, and nothing else adds it back. Registration otherwise
   * only happens on an OFF -&gt; ON transition in {@link #setAlarmState(boolean)} /
   * {@link #setAlarmStormState(boolean)}, so a latched alarm that survives a chunk reload
   * would keep sounding while {@code CsmFireAlarmQuery} reported no alarm at all — silently
   * breaking every consumer of the API (SUM's roamer evacuation AI, for one). Fire alarms
   * latch until manually reset, so they never recovered; redstone-driven storm alarms only
   * recovered if something re-triggered them.
   * <p>
   * {@code onLoad} is the correct hook because {@code World.addTileEntity} calls it after
   * {@code setWorld}, so {@code world} is populated (unlike during {@code readFromNBT}).
   */
  @Override
  public void onLoad() {
    super.onLoad();
    // On the server thread even when an async world editor loads the chunk (#375)
    CsmServerThread.runOnLoad(this, this::registerActiveAlarms);
  }

  /**
   * Puts an already-alarming panel back into the registry when it loads, and says so.
   * <p>
   * The events are posted here for the same reason {@link #unregisterActiveAlarms()} posts them:
   * {@link FireAlarmEvent} is meant to be a faithful running commentary on what
   * {@link CsmFireAlarmQuery} would answer, and a panel appearing in that answer without an
   * {@code Activated} behind it leaves an event-driven listener believing the building is quiet
   * while the query says otherwise. A listener that keeps no state of its own sees nothing new; one
   * that mirrors the events now stays in step across a chunk cycle.
   * <p>
   * Guarded on the registry actually changing, so the load path cannot announce an alarm that was
   * already listed -- {@code onLoad} can run more than once for one panel.
   */
  private void registerActiveAlarms() {
    if (world == null || world.isRemote) {
      return;
    }
    int dim = world.provider.getDimension();
    if (alarm && FireAlarmPanelRegistry.registerFireAlarm(dim, getPos())) {
      MinecraftForge.EVENT_BUS.post(new FireAlarmEvent.Activated(world, getPos()));
    }
    if (alarmStorm && FireAlarmPanelRegistry.registerStormAlarm(dim, getPos())) {
      MinecraftForge.EVENT_BUS.post(new FireAlarmEvent.StormActivated(world, getPos()));
    }
    // A panel that loads still sounding keeps its chunk from here on (a no-op when its ticket was
    // restored with the world)
    updateChunkTicket();
  }

  /**
   * Whether this panel keeps its own chunk loaded: while its appliances sound or flash, in fire
   * alarm (silenced or not) or running the storm warning. See {@link FireAlarmChunkKeeper}.
   *
   * @return whether the panel wants its chunk ticket
   *
   * @since 2026.12
   */
  public boolean wantsChunkLoaded() {
    return FireAlarmChunkKeeper.wantsChunk(alarm, alarmStorm);
  }

  /** Holds or releases this panel's chunk ticket to match its state. Server side only. */
  private void updateChunkTicket() {
    if (world == null || world.isRemote || isInvalid()) {
      return;
    }
    if (wantsChunkLoaded()) {
      FireAlarmChunkKeeper.hold(world, getPos());
    } else {
      FireAlarmChunkKeeper.release(world, getPos());
    }
  }

  /**
   * Takes the panel out of the registry when it goes away, and says so.
   * <p>
   * Both of the paths that call this -- the block being broken and the chunk unloading -- used to
   * remove the panel silently, so anything driven by the events heard an alarm start and never
   * heard it stop. Polling consumers were unaffected, which is what kept this hidden.
   * <p>
   * Note that a chunk unload is not the alarm being reset: the state is saved, and loading the
   * chunk again re-registers it and posts a fresh {@code Activated}. What the pair of events
   * describes is the panel being answerable, which is the only thing anything outside this mod can
   * observe about it.
   * <p>
   * Safe to call twice. Forge runs both {@code invalidate} and {@code onChunkUnload} on some
   * unload paths, and the registry reports whether the removal did anything, so the second call is
   * silent rather than a repeated event.
   */
  private void unregisterActiveAlarms() {
    if (world == null || world.isRemote) {
      return;
    }
    int dim = world.provider.getDimension();
    if (FireAlarmPanelRegistry.unregisterFireAlarm(dim, getPos())) {
      MinecraftForge.EVENT_BUS.post(new FireAlarmEvent.Deactivated(world, getPos()));
    }
    if (FireAlarmPanelRegistry.unregisterStormAlarm(dim, getPos())) {
      MinecraftForge.EVENT_BUS.post(new FireAlarmEvent.StormDeactivated(world, getPos()));
    }
  }

  /**
   * The index to use for a stored voice evacuation message index: itself when it names a message,
   * and the first message otherwise.
   *
   * @param index a message index from anywhere, checked or not
   *
   * @return an index that is safe to use on the message tables
   */
  static int validSoundIndex(int index) {
    return index >= 0 && index < SOUND_RESOURCE_NAMES.length ? index : 0;
  }

  private static int readInt(NBTTagCompound compound, String key, String legacyKey, int def) {
    if (compound.hasKey(key)) {
      return compound.getInteger(key);
    }
    if (compound.hasKey(legacyKey)) {
      return compound.getInteger(legacyKey);
    }
    return def;
  }

  private static boolean readBool(NBTTagCompound compound, String key, String legacyKey) {
    if (compound.hasKey(key)) {
      return compound.getBoolean(key);
    }
    return compound.hasKey(legacyKey) && compound.getBoolean(legacyKey);
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setInteger(soundIndexKey, soundIndex);
    compound.setBoolean(alarmKey, alarm);
    compound.setBoolean(alarmStormKey, alarmStorm);
    compound.setBoolean(alarmAnnouncedKey, alarmAnnounced);
    compound.setBoolean(audibleSilenceKey, audibleSilence);
    compound.setBoolean(glitchyKey, glitchy);
    compound.setBoolean(acknowledgedKey, acknowledged);
    compound.setBoolean(drillKey, drill);
    compound.setBoolean(troubleKey, trouble);
    if (acknowledgedUnknown > 0) {
      compound.setInteger(troubleAcknowledgedKey, acknowledgedUnknown);
    }
    if (!acknowledgedMissing.isEmpty()) {
      writePositions(compound, troubleAcknowledgedPosKey, acknowledgedMissing);
    }
    if (alarmOriginPos != null) {
      compound.setIntArray(alarmOriginPosKey, new int[] {alarmOriginPos.getX(),
          alarmOriginPos.getY(), alarmOriginPos.getZ()});
      compound.setString(alarmOriginNameKey, alarmOriginName);
    }
    if (!initiatingDevices.isEmpty()) {
      writePositions(compound, initiatingDevicesKey, initiatingDevices);
    }

    writePositions(compound, connectedAppliancesKey, connectedAppliances);

    if (!linkedBoosters.isEmpty()) {
      int[] boosters = new int[linkedBoosters.size() * 3];
      for (int i = 0; i < linkedBoosters.size(); i++) {
        BlockPos bp = linkedBoosters.get(i);
        boosters[i * 3] = bp.getX();
        boosters[i * 3 + 1] = bp.getY();
        boosters[i * 3 + 2] = bp.getZ();
      }
      compound.setIntArray(boostersKey, boosters);
    }

    if (!applianceZones.isEmpty()) {
      int[] zones = new int[applianceZones.size() * 4];
      int i = 0;
      for (Map.Entry<BlockPos, Integer> e : applianceZones.entrySet()) {
        zones[i++] = e.getKey().getX();
        zones[i++] = e.getKey().getY();
        zones[i++] = e.getKey().getZ();
        zones[i++] = e.getValue();
      }
      compound.setIntArray(applianceZonesKey, zones);
    }
    if (alarm) {
      compound.setInteger(alarmZonesKey, alarmZones);
      if (alarmOriginZone != FireAlarmZones.GENERAL) {
        compound.setInteger(alarmOriginZoneKey, alarmOriginZone);
      }
      if (carbonMonoxideOnly) {
        compound.setBoolean(carbonMonoxideKey, true);
      }
      if (!reportedDevices.isEmpty()) {
        writePositions(compound, reportedDevicesKey, reportedDevices);
      }
    }
    return compound;
  }

  /** Selects the next voice evacuation message, and tells the clients, whose screens show it. */
  public void switchSound() {
    soundIndex = validSoundIndex(soundIndex + 1);
    markDirty();
    if (world != null && !world.isRemote) {
      syncServerToClient(world);
    }
  }

  /**
   * Links an appliance.
   *
   * @param blockPos the appliance's position
   *
   * @return {@code true} if it was linked now; {@code false} if it was linked already or the panel
   *     is full ({@link #isApplianceListFull()})
   */
  public synchronized boolean addLinkedAlarm(BlockPos blockPos) {
    if (isApplianceListFull() || !connectedAppliances.add(blockPos.toImmutable())) {
      return false;
    }
    cachedVoiceEvacPositions = null;
    markDirty();
    return true;
  }

  /**
   * Whether the panel has all the appliances it takes ({@link #MAX_APPLIANCES}); more go on NAC
   * boosters.
   *
   * @return {@code true} if no more can be linked
   *
   * @since 2026.12
   */
  public boolean isApplianceListFull() {
    return connectedAppliances.size() >= MAX_APPLIANCES;
  }

  /**
   * Links an appliance in a zone, or moves an appliance already linked into that zone (#335).
   * Does not save or sync, like {@link #addLinkedAlarm(BlockPos)}; a single link from the linker
   * calls {@link #afterBulkLink()} after.
   *
   * @param blockPos the appliance's position
   * @param zone     its zone, 0-8
   *
   * @return {@code true} if it was linked now or its zone changed
   *
   * @since 2026.11
   */
  public synchronized boolean addLinkedAlarm(BlockPos blockPos, int zone) {
    BlockPos bp = blockPos.toImmutable();
    boolean added = addLinkedAlarm(bp);
    if (!added && !connectedAppliances.contains(bp)) {
      return false; // the panel is full
    }
    int z = FireAlarmZones.clamp(zone);
    Integer before = applianceZones.get(bp);
    int was = before == null ? FireAlarmZones.GENERAL : before;
    if (was == z) {
      return added;
    }
    if (z == FireAlarmZones.GENERAL) {
      applianceZones.remove(bp);
    } else {
      applianceZones.put(bp, z);
    }
    cachedVoiceEvacPositions = null;
    markDirty();
    return true;
  }

  /**
   * Whether an appliance within range of a position sounds or flashes in the alarm this panel is
   * in: one whose zone is in alarm. A silenced panel still counts, since its strobes go on
   * flashing and the building is still to be left.
   *
   * @param pos     the position
   * @param rangeSq the range, squared
   *
   * @return {@code true} if one does; always {@code false} when the panel is not in alarm
   *
   * @since 2026.12
   */
  public boolean isAlarmingWithin(BlockPos pos, double rangeSq) {
    return FireAlarmZones.anySoundingWithin(connectedAppliances, applianceZones, getAlarmZones(),
        pos, rangeSq);
  }

  /**
   * Whether a speaker within range of a position speaks the storm warning, which goes to every
   * speaker whatever its zone.
   *
   * @param pos     the position
   * @param rangeSq the range, squared
   *
   * @return {@code true} if one does; always {@code false} when the warning is not running
   *
   * @since 2026.12
   */
  public boolean isStormWarningWithin(BlockPos pos, double rangeSq) {
    return alarmStorm && world != null
        && FireAlarmApplianceSort.anySpeakerWithin(world, connectedAppliances, pos, rangeSq);
  }

  /**
   * Whether an appliance is linked to this panel.
   *
   * @param blockPos the appliance's position
   *
   * @return {@code true} if it is in the appliance list
   *
   * @since 2026.11
   */
  public boolean isLinkedAppliance(BlockPos blockPos) {
    return connectedAppliances.contains(blockPos);
  }

  /**
   * A linked appliance's zone, 0 (general) unless one was set.
   *
   * @param blockPos the appliance's position
   *
   * @return its zone
   *
   * @since 2026.11
   */
  public int getApplianceZone(BlockPos blockPos) {
    Integer zone = applianceZones.get(blockPos);
    return zone == null ? FireAlarmZones.GENERAL : zone;
  }

  /**
   * Whether any appliance is in a zone other than general, which is when the display bothers to
   * say which zones are in alarm.
   *
   * @return {@code true} if the panel's appliances are zoned
   *
   * @since 2026.11
   */
  public boolean hasZonedAppliances() {
    return !applianceZones.isEmpty();
  }

  /**
   * The zones in alarm, as a {@link FireAlarmZones} mask: 0 when the panel is quiet.
   *
   * @return the mask
   *
   * @since 2026.11
   */
  public int getAlarmZones() {
    return alarm ? alarmZones : 0;
  }

  /**
   * The zone of the device that raised the alarm.
   *
   * @return the origin's zone, 0 if it had none or there is no origin
   *
   * @since 2026.11
   */
  public int getAlarmOriginZone() {
    return alarmOriginZone;
  }

  /**
   * Whether every device that reported this alarm was a CO alarm: the home sounds temporal-four
   * rather than temporal-three, and the display says CO ALARM.
   *
   * @return {@code true} for a carbon monoxide alarm
   *
   * @since 2026.11
   */
  public boolean getCarbonMonoxideOnly() {
    return alarm && carbonMonoxideOnly;
  }

  /**
   * Puts one zone in alarm, with no device as its origin: what {@code /csmfirealarm alarm <panel>
   * <zone>} does, to test a zoned system. Zone 0 is every zone, as {@link #setAlarmState} is.
   *
   * @param zone the zone
   *
   * @since 2026.11
   */
  public void alarmZone(int zone) {
    if (!alarm) {
      carbonMonoxideOnly = false;
    }
    addAlarmZones(FireAlarmZones.alarmMaskFor(zone));
    applyAlarmState(true, true);
  }

  /**
   * Adds zones to those in alarm. The appliance cache is rebuilt on the next tick, and every
   * channel whose positions change goes out to its players as an update, so a zone joining an
   * alarm brings its strobes and horns in without restarting the sound already playing (#259).
   */
  private void addAlarmZones(int mask) {
    int next = alarmZones | (mask & FireAlarmZones.ALL);
    if (next == alarmZones) {
      return;
    }
    alarmZones = next;
    cachedVoiceEvacPositions = null;
    markDirty();
    if (alarm && world != null && !world.isRemote) {
      syncServerToClient(world);
    }
  }

  /**
   * Returns a read-only copy of the connected appliance positions (sounders, strobes, etc.).
   * This is part of the public API for cross-mod integration.
   */
  public List<BlockPos> getConnectedAppliances() {
    return Collections.unmodifiableList(new ArrayList<>(connectedAppliances));
  }

  public boolean getAlarmState() {
    return alarm;
  }

  public boolean getAlarmAnnouncedState() {
    return alarmAnnounced;
  }

  /**
   * Puts the panel in alarm, or resets it. An alarm raised this way -- redstone, a command, the
   * external API, the config tool -- puts every zone in alarm (#335); a device reporting goes
   * through {@link #activateAlarmFrom(BlockPos, String, int, boolean)} instead.
   *
   * @param alarmState {@code true} to alarm, {@code false} to reset
   */
  public void setAlarmState(boolean alarmState) {
    if (alarmState) {
      carbonMonoxideOnly = false;
      addAlarmZones(FireAlarmZones.ALL);
    }
    applyAlarmState(alarmState, true);
  }

  /**
   * @param alarmState {@code true} to alarm, {@code false} to reset
   * @param resound    whether an alarm already sounding is new enough to cancel SILENCE
   */
  private void applyAlarmState(boolean alarmState, boolean resound) {
    boolean wasActive = this.alarm;

    // A new report while silenced cancels audible silence (re-enables sound), and so does a reset.
    // The same detector still seeing the same fire does not.
    boolean silenceCleared = audibleSilence && (!alarmState || resound);
    if (silenceCleared) {
      audibleSilence = false;
    }
    // A fresh alarm arrives unacknowledged, so the panel's FIRE ALARM lamp flashes until someone
    // presses ACK. A reset clears both the acknowledgement and any drill the reset ended.
    if (!wasActive && alarmState) {
      acknowledged = false;
    } else if (!alarmState) {
      acknowledged = false;
      drill = false;
      alarmOriginPos = null;
      alarmOriginName = "";
      alarmOriginZone = FireAlarmZones.GENERAL;
      carbonMonoxideOnly = false;
      reportedDevices.clear();
      if (alarmZones != 0) {
        alarmZones = 0;
        cachedVoiceEvacPositions = null;
      }
    }
    alarm = alarmState;
    markDirty();

    // Resetting the panel also shuts the sprinklers off: every head that discharged took note of
    // what it flooded, and this is where that water is handed back. Without it the only way to
    // clear a discharge was to place a block in the puddle.
    if (!alarmState && wasActive && world != null && !world.isRemote) {
      resetInitiatingDevices();
      playBuzzerTone(panelBlock() != null ? panelBlock().getBuzzerResetSound() : null);
    }

    // Post API events and update registry on state transitions
    if (world != null && !world.isRemote) {
      int dim = world.provider.getDimension();
      if (!wasActive && alarmState) {
        FireAlarmPanelRegistry.registerFireAlarm(dim, getPos());
        MinecraftForge.EVENT_BUS.post(new FireAlarmEvent.Activated(world, getPos()));
      } else if (wasActive && !alarmState) {
        FireAlarmPanelRegistry.unregisterFireAlarm(dim, getPos());
        MinecraftForge.EVENT_BUS.post(new FireAlarmEvent.Deactivated(world, getPos()));
      }
      if (wasActive != alarmState || silenceCleared) {
        syncServerToClient(world);
      }
      // In alarm the panel keeps its chunk loaded, so the far end of a large building keeps
      // sounding; a reset lets it go unless the storm warning still runs
      updateChunkTicket();
    }
  }

  /**
   * Activates the alarm and records which device raised it, so the panel can say where the alarm
   * came from instead of only that there is one.
   *
   * @param originPos  the initiating device's position
   * @param originName the initiating device's block registry name, resolved to a display name by
   *                   the panel GUI
   */
  public void activateAlarmFrom(BlockPos originPos, String originName) {
    activateAlarmFrom(originPos, originName, FireAlarmZones.GENERAL, false);
  }

  /**
   * Activates the alarm from a device in a zone (#335). The device's zone joins the zones in
   * alarm (zone 0 is every zone), so a second device in another zone adds its zone to an alarm
   * already sounding.
   *
   * @param originPos      the initiating device's position
   * @param originName     the initiating device's block registry name
   * @param zone           the device's zone, 0-8
   * @param carbonMonoxide whether the device reports carbon monoxide rather than fire
   *
   * @since 2026.11
   */
  public void activateAlarmFrom(BlockPos originPos, String originName, int zone,
      boolean carbonMonoxide) {
    activateAlarmFrom(originPos, originName, zone, carbonMonoxide, false);
  }

  /**
   * Activates the alarm from a device in a zone. A report that is new cancels SILENCE, as on a real
   * panel: a device that had not reported in this alarm, a zone not yet in alarm, or somebody
   * pulling a station again. A detector repeating itself every look while it still sees the fire
   * does not.
   *
   * @param originPos      the initiating device's position
   * @param originName     the initiating device's block registry name
   * @param zone           the device's zone, 0-8
   * @param carbonMonoxide whether the device reports carbon monoxide rather than fire
   * @param manual         whether a person operated it (a pull station) rather than a detector
   *
   * @since 2026.12
   */
  public void activateAlarmFrom(BlockPos originPos, String originName, int zone,
      boolean carbonMonoxide, boolean manual) {
    boolean newDevice = originPos != null && reportedDevices.add(originPos.toImmutable());
    boolean newZone = (FireAlarmZones.alarmMaskFor(zone) & ~getAlarmZones()) != 0;
    boolean endsDrill = alarm && drill;
    // Only the first device to report is kept, matching a real panel's "first alarm" display: a
    // second station pulled during an active alarm does not overwrite where it started. A drill
    // has no origin, and a real report during one ends the drill: the alarm is real from here on.
    if (!alarm || endsDrill) {
      alarmOriginPos = originPos;
      alarmOriginName = originName == null ? "" : originName;
      alarmOriginZone = FireAlarmZones.clamp(zone);
      carbonMonoxideOnly = carbonMonoxide;
      if (endsDrill) {
        drill = false;
        acknowledged = false;
        // Announced again, so the chat does not leave it at a drill
        alarmWasActive = false;
        alarmAnnounced = false;
        lastAnnouncedAt = -ANNOUNCE_INTERVAL_TICKS;
        markDirty();
        if (world != null && !world.isRemote) {
          syncServerToClient(world);
        }
      }
    } else if (!carbonMonoxide && carbonMonoxideOnly) {
      // Smoke outranks CO: the home changes to the evacuation signal
      carbonMonoxideOnly = false;
      markDirty();
      if (world != null && !world.isRemote) {
        syncServerToClient(world);
      }
    }
    addAlarmZones(FireAlarmZones.alarmMaskFor(zone));
    applyAlarmState(true, newDevice || newZone || manual);
  }

  /**
   * The position of the device that raised the current alarm, or {@code null} if the alarm was
   * started some other way (a drill, redstone, or an external caller).
   *
   * @return the initiating device's position, or {@code null}
   */
  public BlockPos getAlarmOriginPos() {
    return alarmOriginPos;
  }

  /**
   * The block registry name of the device that raised the current alarm, empty if unknown.
   *
   * @return the initiating device's registry name, or an empty string
   */
  public String getAlarmOriginName() {
    return alarmOriginName;
  }

  /**
   * Records an initiating device (pull station, detector, sprinkler) as reporting to this panel.
   * <p>
   * The link itself lives on the device, which stores the panel it reports to; this is the
   * reverse index, and it exists so the panel can reach its devices on reset. Without it a panel
   * has no way to enumerate what feeds it.
   *
   * @param blockPos the device's position
   *
   * @return {@code true} if this device was not already indexed
   */
  public synchronized boolean addLinkedInitiatingDevice(BlockPos blockPos) {
    if (!initiatingDevices.add(blockPos.toImmutable())) {
      return false;
    }
    // A detector with a strobe built in flashes with the appliances
    cachedVoiceEvacPositions = null;
    markDirty();
    return true;
  }

  /**
   * The initiating devices indexed against this panel.
   *
   * @return an unmodifiable copy of the initiating device positions
   */
  public List<BlockPos> getLinkedInitiatingDevices() {
    return Collections.unmodifiableList(new ArrayList<>(initiatingDevices));
  }

  /**
   * Tells every indexed initiating device the panel has been reset. Sprinklers use this to drain
   * what they discharged; one that is not loaded drains at a later look. A device that is gone
   * stays indexed: it is in trouble until put back or unlinked.
   */
  private void resetInitiatingDevices() {
    for (BlockPos bp : initiatingDevices) {
      if (!world.isBlockLoaded(bp)) {
        continue;
      }
      TileEntity te = world.getTileEntity(bp);
      if (te instanceof TileEntityFireAlarmSensor) {
        ((TileEntityFireAlarmSensor) te).clearDischargedWater(world);
      }
    }
  }

  /**
   * Whether the panel is running the storm warning announcement, which is driven by redstone
   * power rather than by a fire alarm activation.
   *
   * @return {@code true} if the storm alarm is active
   */
  public boolean getAlarmStormState() {
    return alarmStorm;
  }

  public void setAlarmStormState(boolean alarmStormState) {
    boolean wasActive = this.alarmStorm;
    alarmStorm = alarmStormState;
    markDirty();

    if (world != null && !world.isRemote) {
      int dim = world.provider.getDimension();
      if (!wasActive && alarmStormState) {
        FireAlarmPanelRegistry.registerStormAlarm(dim, getPos());
        MinecraftForge.EVENT_BUS.post(new FireAlarmEvent.StormActivated(world, getPos()));
      } else if (wasActive && !alarmStormState) {
        FireAlarmPanelRegistry.unregisterStormAlarm(dim, getPos());
        MinecraftForge.EVENT_BUS.post(new FireAlarmEvent.StormDeactivated(world, getPos()));
      }
      if (wasActive != alarmStormState) {
        syncServerToClient(world);
      }
      updateChunkTicket();
    }
  }

  public void setAlarmAnnouncedState(boolean alarmAnnouncedState) {
    alarmAnnounced = alarmAnnouncedState;
    markDirty();
  }

  public boolean getAudibleSilence() {
    return audibleSilence;
  }

  public void setAudibleSilence(boolean audibleSilenceState) {
    audibleSilence = audibleSilenceState;
    markDirty();

    if (world != null && !world.isRemote) {
      if (audibleSilenceState) {
        MinecraftForge.EVENT_BUS.post(new FireAlarmEvent.AudibleSilenced(world, getPos()));
      }
      syncServerToClient(world);
    }
  }

  /**
   * Whether the current alarm has been acknowledged at the panel. Drives the difference between a
   * flashing and a steady FIRE ALARM lamp, exactly as it does on a real panel: acknowledging says
   * an operator has seen the alarm, and does nothing to the notification appliances.
   *
   * @return {@code true} if the active alarm has been acknowledged
   */
  public boolean getAcknowledged() {
    return acknowledged;
  }

  /**
   * Acknowledges the active alarm and any trouble, which quiets the panel's own buzzer. Only an
   * active alarm is marked acknowledged, so a stray press cannot leave a quiet panel latched into
   * that state; a trouble is cleared, and sounds again only if another device goes missing.
   */
  public void acknowledge() {
    boolean changed = false;
    if (alarm && !acknowledged) {
      acknowledged = true;
      changed = true;
    }
    if (trouble) {
      trouble = false;
      acknowledgedUnknown = 0;
      acknowledgedMissing.addAll(findMissingDevices());
      changed = true;
    }
    if (!changed) {
      return;
    }
    markDirty();
    if (world != null && !world.isRemote) {
      syncServerToClient(world);
    }
  }

  /**
   * Whether the active alarm is an evacuation drill started at the panel rather than a real alarm
   * from a pull station or detector. Purely presentational -- the appliances do exactly what they
   * do in a real alarm -- but it lets the panel and the chat announcement say "drill".
   *
   * @return {@code true} if the active alarm was started as a drill
   */
  public boolean getDrill() {
    return drill;
  }

  /**
   * Starts an evacuation drill: marks the alarm as a drill and then activates it. The flag is set
   * first so the announcement made on the next tick already knows this is a drill.
   */
  public void startDrill() {
    if (alarm) {
      return;
    }
    drill = true;
    setAlarmState(true);
  }

  /**
   * Selects the voice evacuation message by index, ignoring out-of-range values.
   *
   * @param index index into the voice evacuation message table
   */
  public void setSoundIndex(int index) {
    if (index < 0 || index >= SOUND_RESOURCE_NAMES.length || index == soundIndex) {
      return;
    }
    soundIndex = index;
    markDirty();
  }

  public boolean getGlitchy() {
    return glitchy;
  }

  public void toggleGlitchy() {
    glitchy = !glitchy;
    // The voice evac channel restarts at the next tick, when the channels see the setting change
    if (channels != null) {
      channels.forgetVoiceEvac();
    }
    markDirty();
  }

  public String getStatusString() {
    if (alarm && audibleSilence) {
      return "Audible Silence";
    } else if (alarm) {
      return drill ? "Drill Active" : "Alarm Active";
    } else if (trouble) {
      return "Trouble";
    }
    return "Normal";
  }

  /**
   * Whether an unacknowledged trouble is latched: a linked appliance went missing since the last
   * ACK.
   *
   * @return {@code true} while the trouble buzzer should sound
   *
   * @since 2026.9
   */
  public boolean getTrouble() {
    return trouble;
  }

  public int getSoundIndex() {
    return soundIndex;
  }

  public static String[] getSoundNames() {
    return SOUND_NAMES;
  }

  public String getCurrentSoundName() {
    return SOUND_NAMES[validSoundIndex(soundIndex)];
  }

  /**
   * The block was broken or replaced: the panel lets its chunk go. (A chunk unload is
   * {@link #onChunkUnload} instead, and keeps the ticket: a held chunk only unloads with its world,
   * which saves the ticket to restore it.)
   */
  @Override
  public void invalidate() {
    CsmServerThread.runOnUnloadByPos(this, () -> {
      withdraw();
      if (world != null && !world.isRemote) {
        FireAlarmChunkKeeper.release(world, getPos());
      }
    });
    super.invalidate();
  }

  @Override
  public void onChunkUnload() {
    CsmServerThread.runOnUnloadByPos(this, this::withdraw);
    super.onChunkUnload();
  }

  /** Off the server thread (an async world editor's unload) this waits for it (#375). */
  private void withdraw() {
    stopEverythingOnRemoval();
    unregisterActiveAlarms();
  }

  @Override
  public boolean doClientTick() {
    return false;
  }

  @Override
  public boolean pauseTicking() {
    return false;
  }

  @Override
  public long getTickRate() {
    return tickRate;
  }

  @Override
  public void onTick() {
    if (world.isRemote) {
      return;
    }

    try {
      // Trouble first, from the devices as they stand this tick
      updateTrouble();

      // A missing device is never dropped here: it stays listed, in trouble and with its
      // coordinates on the display, until it is put back or unlinked with the linker
      cacheRefreshTickCounter += tickRate;
      if (cacheRefreshTickCounter >= CACHE_REFRESH_TICKS) {
        cacheRefreshTickCounter = 0;
        cachedVoiceEvacPositions = null;
      }
      int loaded = countLoadedDevices();
      if (loaded != loadedDeviceCount) {
        loadedDeviceCount = loaded;
        cachedVoiceEvacPositions = null;
      }

      if (cachedVoiceEvacPositions == null) {
        rebuildApplianceCache();
      }
      manageResidentialAlarms();

      // Sounding, the panel holds its chunk; asked again each second (a no-op when held), so a
      // ticket Forge refused once is asked for again after its back-off
      if (wantsChunkLoaded()) {
        FireAlarmChunkKeeper.hold(world, getPos());
      }

      MinecraftServer mcserv = FMLCommonHandler.instance().getMinecraftServerInstance();
      if (mcserv == null) {
        return;
      }
      List<EntityPlayerMP> players = mcserv.getPlayerList().getPlayers();
      FireAlarmNacChannels ch = channels();

      if (alarm) {
        // Announce alarm if not announced
        if (!alarmWasActive) {
          alarmWasActive = true;
          // Not announced again within half a minute, whoever pulls and resets it: then the reset
          // is not announced either
          long now = world.getTotalWorldTime();
          if (!getAlarmAnnouncedState() && now - lastAnnouncedAt >= ANNOUNCE_INTERVAL_TICKS) {
            lastAnnouncedAt = now;
            announce(mcserv, drill ? "csm.lifesafety.panel.drill" : "csm.lifesafety.panel.alarm");
            setAlarmAnnouncedState(true);
          }
        }
        // Voice evac, a channel per horn tone and the strobes, or the strobes alone while
        // silenced; the storm channel stops (a fire alarm outranks it)
        ch.soundAlarm(players, cachedSort, audibleSilence, getCurrentSoundResourceName(), glitchy);
      } else {
        // Alarm has ended
        if (alarmWasActive) {
          alarmWasActive = false;
          if (getAlarmAnnouncedState()) {
            announce(mcserv, "csm.lifesafety.panel.reset");
            setAlarmAnnouncedState(false);
          }

          // Stop all fire alarm sounds on all clients
          ch.stopAll(players);
        }

        // Handle storm alarm (every speaker, whatever its zone)
        if (alarmStorm) {
          ch.soundStorm(players, cachedSort.allVoiceEvac, STORM_SOUND_NAME);
        } else {
          ch.stopStorm(players);
        }
      }

      manageBuzzer(players);
    } catch (Exception e) {
      com.micatechnologies.minecraft.csm.Csm.getLogger()
          .error("Error ticking fire alarm control panel at {}", getPos(), e);
    }
  }

  /** Says in chat what this panel is doing, to whom the {@code alarmAnnouncements} setting says. */
  private void announce(MinecraftServer server, String key) {
    TextComponentTranslation text = new TextComponentTranslation(key, getPos().getX(),
        getPos().getY(), getPos().getZ());
    FireAlarmAnnouncements who = FireAlarmAnnouncements.fromConfig(
        CsmConfig.getFireAlarmAnnouncements());
    if (who == FireAlarmAnnouncements.EVERYONE) {
      server.getPlayerList().sendMessage(text);
      return;
    }
    int dim = world.provider.getDimension();
    for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
      if (who.reaches(player.dimension == dim, player.getDistanceSq(getPos()))) {
        player.sendMessage(text);
      }
    }
  }

  /** This panel's channels, made on first use (the position and world are known by then). */
  private FireAlarmNacChannels channels() {
    if (channels == null) {
      channels = new FireAlarmNacChannels(getPos(), world.provider.getDimension());
    }
    return channels;
  }

  /**
   * Stops whatever this panel is playing when it goes away. A broken panel never ticks again,
   * so without this its sounds kept playing and its strobes kept flashing on every client that
   * had them, until a new panel reused the same positions.
   */
  private void stopEverythingOnRemoval() {
    if (world != null && !world.isRemote) {
      ResidentialInterconnect.setPanel(world, getPos(), null, null);
    }
    if (world == null || world.isRemote || channels == null || channels.isEmpty()) {
      return;
    }
    // Every online player, not only this world's: one who has just changed dimension may still
    // have the sound
    MinecraftServer mcserv = FMLCommonHandler.instance().getMinecraftServerInstance();
    channels.stopAll(mcserv != null ? mcserv.getPlayerList().getPlayers()
        : world.getPlayers(EntityPlayerMP.class, p -> true));
  }

  /** How many linked appliances and initiating devices are in loaded chunks. */
  private int countLoadedDevices() {
    int n = 0;
    for (BlockPos bp : connectedAppliances) {
      if (world.isBlockLoaded(bp)) {
        n++;
      }
    }
    for (BlockPos bp : initiatingDevices) {
      if (world.isBlockLoaded(bp)) {
        n++;
      }
    }
    return n;
  }

  /**
   * Sorts the linked appliances into the lists the channels play from
   * ({@link FireAlarmApplianceSort}, shared with the NAC booster). Only appliances that sound for
   * the zones in alarm go in (#335): an appliance in zone 0 sounds for any alarm, one in zone 1-8
   * while its zone is in alarm. The speakers are also kept whatever their zone, for the storm
   * warning, which is not a zoned alarm. Rebuilt whenever the zones in alarm change.
   */
  private void rebuildApplianceCache() {
    dropDevicesLinkedElsewhere();
    int zones = getAlarmZones();
    FireAlarmApplianceSort sort =
        FireAlarmApplianceSort.of(world, connectedAppliances, applianceZones, zones);
    cachedResidentialPositions = new ArrayList<>();

    // Detectors with a strobe built in (the Gentex 710CS-C) are initiating devices, not
    // appliances, but their strobe flashes with the rest in an alarm
    // ...and residential alarms both detect and sound, so the home's alarms sound with it
    for (BlockPos bp : initiatingDevices) {
      if (!world.isBlockLoaded(bp)) {
        continue;
      }
      Block block = world.getBlockState(bp).getBlock();
      if (!(block instanceof IStrobeBlock) && !(block instanceof BlockResidentialAlarm)) {
        continue;
      }
      TileEntity te = world.getTileEntity(bp);
      int zone = te instanceof TileEntityFireAlarmSensor
          ? ((TileEntityFireAlarmSensor) te).getZone() : FireAlarmZones.GENERAL;
      if (!FireAlarmZones.sounds(zone, zones)) {
        continue;
      }
      if (block instanceof IStrobeBlock) {
        sort.strobeOnly.add(bp);
        sort.allStrobes.add(bp);
      }
      if (block instanceof BlockResidentialAlarm) {
        cachedResidentialPositions.add(bp);
      }
    }
    cachedSort = sort;
    cachedVoiceEvacPositions = sort.voiceEvac;
  }

  /**
   * Takes off the index every loaded device whose own link names another panel: it was moved while
   * this panel was not loaded, or before moving one told the old panel. Kept, it would flash and
   * drain with this panel's alarms and be this panel's trouble once broken.
   */
  private void dropDevicesLinkedElsewhere() {
    List<BlockPos> moved = null;
    for (BlockPos bp : initiatingDevices) {
      if (!world.isBlockLoaded(bp)) {
        continue;
      }
      TileEntity te = world.getTileEntity(bp);
      BlockPos link = te instanceof TileEntityFireAlarmSensor
          ? ((TileEntityFireAlarmSensor) te).getLinkedPanelPos(world) : null;
      if (link != null && !link.equals(getPos())) {
        if (moved == null) {
          moved = new ArrayList<>();
        }
        moved.add(bp);
      }
    }
    if (moved != null) {
      moved.forEach(initiatingDevices::remove);
      afterUnlink();
    }
  }

  /**
   * Hands the residential alarms on this panel to {@link ResidentialInterconnect}, which beats
   * them in step: temporal-three, or temporal-four for an alarm that is CO alone. Silenced with
   * the horns.
   */
  private void manageResidentialAlarms() {
    ResidentialInterconnect.Pattern pattern = null;
    if (alarm && !audibleSilence && cachedResidentialPositions != null
        && !cachedResidentialPositions.isEmpty()) {
      pattern = carbonMonoxideOnly ? ResidentialInterconnect.Pattern.CO
          : ResidentialInterconnect.Pattern.SMOKE;
    }
    ResidentialInterconnect.setPanel(world, getPos(), pattern, cachedResidentialPositions);
  }

  public String getCurrentSoundResourceName() {
    return SOUND_RESOURCE_NAMES[validSoundIndex(soundIndex)];
  }

  /** The panel block this tile entity belongs to, or {@code null} if it is not one. */
  private BlockFireAlarmControlPanel panelBlock() {
    if (world == null) {
      return null;
    }
    Block block = world.getBlockState(getPos()).getBlock();
    return block instanceof BlockFireAlarmControlPanel ? (BlockFireAlarmControlPanel) block : null;
  }

  /**
   * Linked appliances (horns, strobes, speakers) that are loaded but no longer a fire alarm
   * appliance -- broken or replaced. Works on either side, so the display can list them.
   *
   * @return the missing appliances' positions, in link order
   *
   * @since 2026.9
   */
  public List<BlockPos> getMissingAppliances() {
    List<BlockPos> missing = new ArrayList<>();
    if (world == null) {
      return missing;
    }
    for (BlockPos bp : connectedAppliances) {
      // really loaded: on the client a chunk it was never sent counts as loaded, and reads as air
      if (CsmChunks.isReallyLoaded(world, bp)
          && !(world.getBlockState(bp).getBlock() instanceof AbstractBlockFireAlarmSounder)) {
        missing.add(bp);
      }
    }
    return missing;
  }

  /**
   * Linked initiating devices (pull stations, detectors, sprinklers) that are loaded but no longer
   * one.
   *
   * @return the missing initiating devices' positions, in link order
   *
   * @since 2026.9
   */
  public List<BlockPos> getMissingInitiatingDevices() {
    List<BlockPos> missing = new ArrayList<>();
    if (world == null) {
      return missing;
    }
    for (BlockPos bp : initiatingDevices) {
      if (CsmChunks.isReallyLoaded(world, bp)
          && !(world.getTileEntity(bp) instanceof TileEntityFireAlarmSensor)) {
        missing.add(bp);
      }
    }
    return missing;
  }

  private List<BlockPos> findMissingDevices() {
    List<BlockPos> missing = getMissingAppliances();
    missing.addAll(getMissingInitiatingDevices());
    missing.addAll(getMissingBoosters());
    return missing;
  }

  /**
   * Indexes a NAC booster as driven by this panel. The booster keeps the link itself (it reads
   * this panel's state); the index is what lets the panel count its boosters and supervise them.
   *
   * @param blockPos the booster's position
   *
   * @return {@code true} if it was not indexed already
   *
   * @since 2026.12
   */
  public synchronized boolean addLinkedBooster(BlockPos blockPos) {
    BlockPos bp = blockPos.toImmutable();
    if (linkedBoosters.contains(bp)) {
      return false;
    }
    linkedBoosters.add(bp);
    markDirty();
    if (world != null && !world.isRemote) {
      syncServerToClient(world);
    }
    return true;
  }

  /**
   * Takes a NAC booster off this panel's index.
   *
   * @param blockPos the booster's position
   *
   * @return {@code true} if it was indexed
   *
   * @since 2026.12
   */
  public synchronized boolean removeLinkedBooster(BlockPos blockPos) {
    boolean removed = linkedBoosters.remove(blockPos);
    if (removed) {
      afterUnlink();
    }
    return removed;
  }

  /**
   * The NAC boosters indexed on this panel.
   *
   * @return an unmodifiable copy of their positions
   *
   * @since 2026.12
   */
  public List<BlockPos> getLinkedBoosters() {
    return Collections.unmodifiableList(new ArrayList<>(linkedBoosters));
  }

  /**
   * Indexed NAC boosters that are loaded but no longer a booster -- broken or replaced. A missing
   * booster is trouble, as a missing appliance is: everything on it has gone quiet.
   *
   * @return the missing boosters' positions, in link order
   *
   * @since 2026.12
   */
  public List<BlockPos> getMissingBoosters() {
    List<BlockPos> missing = new ArrayList<>();
    if (world == null) {
      return missing;
    }
    for (BlockPos bp : linkedBoosters) {
      if (CsmChunks.isReallyLoaded(world, bp)
          && !(world.getTileEntity(bp) instanceof TileEntityFireAlarmNacBooster)) {
        missing.add(bp);
      }
    }
    return missing;
  }

  /**
   * Unlinks an appliance, as the linker does on a sneak-click.
   *
   * @param blockPos the appliance's position
   *
   * @return {@code true} if it was linked to this panel
   *
   * @since 2026.9
   */
  public synchronized boolean removeLinkedAlarm(BlockPos blockPos) {
    boolean removed = connectedAppliances.remove(blockPos);
    if (removed) {
      afterUnlink();
    }
    return removed;
  }

  /**
   * Unlinks an initiating device from the panel's index. The caller clears the device's own link.
   *
   * @param blockPos the device's position
   *
   * @return {@code true} if it was indexed on this panel
   *
   * @since 2026.9
   */
  public synchronized boolean removeLinkedInitiatingDevice(BlockPos blockPos) {
    boolean removed = initiatingDevices.remove(blockPos);
    if (removed) {
      afterUnlink();
    }
    return removed;
  }

  /**
   * Unlinks every device that is missing -- the only way to be rid of one, since a device that is
   * gone cannot be clicked.
   *
   * @return how many were unlinked
   *
   * @since 2026.9
   */
  public synchronized int removeMissingDevices() {
    List<BlockPos> appliances = getMissingAppliances();
    List<BlockPos> initiating = getMissingInitiatingDevices();
    List<BlockPos> boosters = getMissingBoosters();
    appliances.forEach(connectedAppliances::remove);
    initiating.forEach(initiatingDevices::remove);
    linkedBoosters.removeAll(boosters);
    int removed = appliances.size() + initiating.size() + boosters.size();
    if (removed > 0) {
      afterUnlink();
    }
    return removed;
  }

  /**
   * Unlinks every appliance and indexed initiating device whose position matches, with one sync at
   * the end. The caller clears the initiating devices' own links.
   *
   * @param which the positions to unlink
   *
   * @return how many were unlinked
   *
   * @since 2026.10
   */
  public synchronized int removeLinkedDevices(Predicate<BlockPos> which) {
    int before = connectedAppliances.size() + initiatingDevices.size() + linkedBoosters.size();
    connectedAppliances.removeIf(which);
    initiatingDevices.removeIf(which);
    linkedBoosters.removeIf(which);
    int removed = before - connectedAppliances.size() - initiatingDevices.size()
        - linkedBoosters.size();
    if (removed > 0) {
      afterUnlink();
    }
    return removed;
  }

  /**
   * Saves and syncs once after many devices were linked through {@link #addLinkedAlarm} and
   * {@link #addLinkedInitiatingDevice}, which do neither on their own.
   *
   * @since 2026.10
   */
  public void afterBulkLink() {
    cachedVoiceEvacPositions = null;
    markDirty();
    if (world != null && !world.isRemote) {
      syncServerToClient(world);
    }
  }

  private void afterUnlink() {
    if (!applianceZones.isEmpty()) {
      applianceZones.keySet().retainAll(connectedAppliances);
    }
    cachedVoiceEvacPositions = null;
    acknowledgedMissing.removeIf(bp -> !connectedAppliances.contains(bp)
        && !initiatingDevices.contains(bp) && !linkedBoosters.contains(bp));
    // Unlinking the last missing device resolves the trouble; there is nothing left to ACK
    if (findMissingDevices().isEmpty()) {
      trouble = false;
    }
    markDirty();
    if (world != null && !world.isRemote) {
      syncServerToClient(world);
    }
  }

  /**
   * Raises trouble when a device is missing that the last ACK did not cover. An empty panel is
   * not in trouble here (the display still says NO APPLIANCES LINKED): a panel that has just been
   * placed should not beep until it has been set up.
   */
  private void updateTrouble() {
    List<BlockPos> missing = findMissingDevices();
    if (missing.isEmpty() && acknowledgedMissing.isEmpty() && acknowledgedUnknown == 0) {
      return;
    }
    if (acknowledgeAsFound(missing)) {
      markDirty();
    }
    if (!trouble && !acknowledgedMissing.containsAll(missing)) {
      trouble = true;
      markDirty();
      syncServerToClient(world);
    }
    // Put back, a device is new trouble if it goes missing again. One that is merely not loaded
    // stays acknowledged.
    Set<BlockPos> stillMissing = new HashSet<>(missing);
    if (acknowledgedMissing.removeIf(
        bp -> !stillMissing.contains(bp) && CsmChunks.isReallyLoaded(world, bp))) {
      markDirty();
    }
  }

  /**
   * For a panel saved when only the number of acknowledged devices was kept: takes that many
   * missing devices as acknowledged, as they are found. Once every linked device is loaded there
   * are no more to find, so what is left of the number is dropped.
   *
   * @return whether anything changed
   */
  private boolean acknowledgeAsFound(List<BlockPos> missing) {
    if (acknowledgedUnknown == 0) {
      return false;
    }
    boolean changed = false;
    for (BlockPos bp : missing) {
      if (acknowledgedUnknown > 0 && acknowledgedMissing.add(bp)) {
        acknowledgedUnknown--;
        changed = true;
      }
    }
    if (acknowledgedUnknown > 0 && countLoadedDevices()
        == connectedAppliances.size() + initiatingDevices.size()
        && linkedBoosters.stream().allMatch(world::isBlockLoaded)) {
      acknowledgedUnknown = 0;
      changed = true;
    }
    return changed;
  }

  /**
   * The panel's own buzzer: its alarm sound while an alarm is neither acknowledged nor silenced,
   * otherwise its trouble sound while a trouble is latched, otherwise quiet. It plays on a channel
   * of its own at the panel, so it never disturbs the appliances' channels.
   */
  private void manageBuzzer(List<EntityPlayerMP> players) {
    BlockFireAlarmControlPanel block = panelBlock();
    String channel = CHANNEL_BUZZER_PREFIX + getPos().getX() + "_" + getPos().getY() + "_"
        + getPos().getZ();
    LifeSafetySounds sound = null;
    if (block != null && alarm && !acknowledged && !audibleSilence) {
      sound = block.getBuzzerAlarmSound();
    } else if (block != null && trouble) {
      sound = block.getBuzzerTroubleSound();
    }
    FireAlarmNacChannels ch = channels();
    if (sound == null) {
      if (lastBuzzerSound != null) {
        ch.stopChannel(players, channel);
        lastBuzzerSound = null;
      }
      return;
    }
    String resource = "csm:" + sound.getSoundName();
    if (!resource.equals(lastBuzzerSound)) {
      ch.stopChannel(players, channel);
      lastBuzzerSound = resource;
    }
    ch.manage(players, Collections.singletonList(getPos()), channel, resource,
        BUZZER_HEARING_RANGE, false);
  }

  /** Plays a one-off tone at the panel (the reset chirp). */
  private void playBuzzerTone(LifeSafetySounds sound) {
    if (sound == null || world == null || world.isRemote) {
      return;
    }
    SoundEvent event = sound.getSoundEvent();
    if (event != null) {
      world.playSound(null, getPos(), event, SoundCategory.BLOCKS, 1.0F, 1.0F);
    }
  }
}
