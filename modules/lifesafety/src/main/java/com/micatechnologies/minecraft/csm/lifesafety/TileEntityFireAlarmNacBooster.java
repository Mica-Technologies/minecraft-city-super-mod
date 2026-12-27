package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.api.firealarm.FireAlarmPanelRegistry;
import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmChunks;
import com.micatechnologies.minecraft.csm.codeutils.CsmServerThread;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.FMLCommonHandler;

/**
 * A NAC booster power supply (the Simplex 4009, an Edwards BPS): a cabinet that takes its panel's
 * alarm, silence and reset and drives notification appliances of its own, out where the panel's
 * own circuits do not reach.
 *
 * <p>In the game the reach that matters is the server's: everything a panel sounds is sent by the
 * panel's tile entity, to the players within hearing range of its appliances, and a booster does
 * the same for its appliances from its own position. A building is wired with a booster in each
 * far wing, the wing's appliances linked to the booster and the booster linked to the panel.
 * The panel keeps its own chunk loaded while it sounds ({@link FireAlarmChunkKeeper}); a booster
 * needs nothing of the kind, since it is near the players who hear it, and in an unloaded chunk it
 * simply does nothing.</p>
 *
 * <p>Once a second the booster reads its panel ({@link NacBoosterState}): the panel registry says
 * whether it is in fire alarm or the storm warning, and the panel's tile entity, when loaded, which
 * zones, whether silenced, and which voice message. Its appliances are sorted
 * ({@link FireAlarmApplianceSort}) and sounded ({@link FireAlarmNacChannels}) exactly as the
 * panel's own are, zones included.</p>
 *
 * <p>NBT: {@code lp} the panel ({x, y, z}, absent when unlinked), {@code apps} the appliances (a
 * flat IntArray of x, y, z triples), {@code apZ} the zones other than 0 (x, y, z, zone quads).</p>
 *
 * @since 2026.12
 */
public class TileEntityFireAlarmNacBooster extends AbstractTickableTileEntity {

  private static final String panelKey = "lp";
  private static final String appliancesKey = "apps";
  private static final String zonesKey = "apZ";
  private static final int TICK_RATE = 20;

  /** What a link to this booster did, for the linker to say. */
  public enum LinkResult {
    LINKED,
    /** Linked here, and taken off the panel's own circuit, where it was listed too. */
    MOVED_FROM_PANEL,
    /** Already linked; its zone changed. */
    REZONED,
    ALREADY_LINKED
  }

  private BlockPos panelPos;
  /** In link order; a set, so a large building links and loads without a scan per device. */
  private final Set<BlockPos> appliances = new LinkedHashSet<>();
  private final Map<BlockPos, Integer> zones = new HashMap<>();

  private transient FireAlarmNacChannels channels;
  private transient FireAlarmApplianceSort sort;
  private transient int sortZones = -1;
  private transient int loadedCount = -1;
  private transient int refreshCounter;
  private transient boolean wasAlarm;
  /** Whether the panel was found missing at the last look: the booster's trouble. */
  private transient boolean panelMissing;
  private transient NacBoosterState lastState = NacBoosterState.QUIET;

  @Override
  public void readNBT(NBTTagCompound compound) {
    int[] p = compound.getIntArray(panelKey);
    panelPos = p.length == 3 ? new BlockPos(p[0], p[1], p[2]) : null;
    appliances.clear();
    int[] apps = compound.getIntArray(appliancesKey);
    for (int i = 0; i + 2 < apps.length; i += 3) {
      appliances.add(new BlockPos(apps[i], apps[i + 1], apps[i + 2]));
    }
    zones.clear();
    int[] z = compound.getIntArray(zonesKey);
    for (int i = 0; i + 3 < z.length; i += 4) {
      BlockPos bp = new BlockPos(z[i], z[i + 1], z[i + 2]);
      int zone = FireAlarmZones.clamp(z[i + 3]);
      if (zone != FireAlarmZones.GENERAL && appliances.contains(bp)) {
        zones.put(bp, zone);
      }
    }
    sort = null;
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    if (panelPos != null) {
      compound.setIntArray(panelKey, new int[] {panelPos.getX(), panelPos.getY(),
          panelPos.getZ()});
    }
    int[] apps = new int[appliances.size() * 3];
    int n = 0;
    for (BlockPos bp : appliances) {
      apps[n++] = bp.getX();
      apps[n++] = bp.getY();
      apps[n++] = bp.getZ();
    }
    compound.setIntArray(appliancesKey, apps);
    if (!zones.isEmpty()) {
      int[] z = new int[zones.size() * 4];
      int i = 0;
      for (Map.Entry<BlockPos, Integer> e : zones.entrySet()) {
        z[i++] = e.getKey().getX();
        z[i++] = e.getKey().getY();
        z[i++] = e.getKey().getZ();
        z[i++] = e.getValue();
      }
      compound.setIntArray(zonesKey, z);
    }
    return compound;
  }

  // ---------------------------------------------------------------------------------------------
  // Linking
  // ---------------------------------------------------------------------------------------------

  /**
   * The panel this booster follows, or {@code null}.
   *
   * @return the panel's position
   */
  @Nullable
  public BlockPos getLinkedPanelPos() {
    return panelPos;
  }

  /**
   * Points this booster at a panel, and indexes it there. The panel this booster followed before
   * forgets it.
   *
   * @param panel the panel's tile entity
   *
   * @return what changed
   */
  public TileEntityFireAlarmSensor.LinkResult linkToPanel(TileEntityFireAlarmControlPanel panel) {
    BlockPos to = panel.getPos().toImmutable();
    if (to.equals(panelPos)) {
      panel.addLinkedBooster(getPos());
      return TileEntityFireAlarmSensor.LinkResult.ALREADY_LINKED;
    }
    BlockPos from = panelPos;
    if (from != null && world != null) {
      TileEntity old = world.getTileEntity(from);
      if (old instanceof TileEntityFireAlarmControlPanel) {
        ((TileEntityFireAlarmControlPanel) old).removeLinkedBooster(getPos());
      }
    }
    panelPos = to;
    panel.addLinkedBooster(getPos());
    afterChange();
    return from == null ? TileEntityFireAlarmSensor.LinkResult.LINKED
        : TileEntityFireAlarmSensor.LinkResult.RELINKED;
  }

  /** Forgets the panel, as a sneak-click with the panel selected does. */
  public void clearLinkedPanel() {
    if (panelPos != null) {
      panelPos = null;
      afterChange();
    }
  }

  /**
   * Links an appliance to this booster in a zone, or moves it into that zone. An appliance also
   * listed on this booster's panel is taken off the panel, so it is sounded once, from here: this
   * is how a wing of a building already wired to its panel moves to a booster.
   *
   * @param pos  the appliance
   * @param zone its zone, 0-8
   *
   * @return what changed
   */
  public LinkResult linkAppliance(BlockPos pos, int zone) {
    BlockPos bp = pos.toImmutable();
    int z = FireAlarmZones.clamp(zone);
    boolean added = appliances.add(bp);
    Integer before = zones.get(bp);
    boolean rezoned = (before == null ? FireAlarmZones.GENERAL : before) != z;
    if (z == FireAlarmZones.GENERAL) {
      zones.remove(bp);
    } else {
      zones.put(bp, z);
    }
    boolean moved = false;
    if (panelPos != null && world != null && world.isBlockLoaded(panelPos)) {
      TileEntity te = world.getTileEntity(panelPos);
      if (te instanceof TileEntityFireAlarmControlPanel) {
        moved = ((TileEntityFireAlarmControlPanel) te).removeLinkedAlarm(bp);
      }
    }
    if (added || rezoned) {
      sort = null;
      markDirty();
    }
    if (moved) {
      return LinkResult.MOVED_FROM_PANEL;
    }
    return added ? LinkResult.LINKED : rezoned ? LinkResult.REZONED : LinkResult.ALREADY_LINKED;
  }

  /**
   * Whether an appliance is linked to this booster.
   *
   * @param pos the appliance
   *
   * @return whether it is
   */
  public boolean isLinkedAppliance(BlockPos pos) {
    return appliances.contains(pos);
  }

  /**
   * Whether an appliance of this booster within range of a position sounds or flashes in its
   * panel's alarm.
   *
   * @param alarmZones the zones the panel has in alarm
   * @param pos        the position
   * @param rangeSq    the range, squared
   *
   * @return whether one does
   *
   * @since 2026.12
   */
  public boolean isAlarmingWithin(int alarmZones, BlockPos pos, double rangeSq) {
    return FireAlarmZones.anySoundingWithin(appliances, zones, alarmZones, pos, rangeSq);
  }

  /**
   * Whether one of this booster's speakers is within range of a position, to speak its panel's
   * storm warning there.
   *
   * @param pos     the position
   * @param rangeSq the range, squared
   *
   * @return whether one is
   *
   * @since 2026.12
   */
  public boolean hasSpeakerWithin(BlockPos pos, double rangeSq) {
    return world != null
        && FireAlarmApplianceSort.anySpeakerWithin(world, appliances, pos, rangeSq);
  }

  /**
   * A linked appliance's zone.
   *
   * @param pos the appliance
   *
   * @return its zone, 0 unless one was set
   */
  public int getApplianceZone(BlockPos pos) {
    Integer z = zones.get(pos);
    return z == null ? FireAlarmZones.GENERAL : z;
  }

  /**
   * Unlinks one appliance.
   *
   * @param pos the appliance
   *
   * @return whether it was linked
   */
  public boolean removeLinkedAlarm(BlockPos pos) {
    boolean removed = appliances.remove(pos);
    if (removed) {
      zones.remove(pos);
      afterChange();
    }
    return removed;
  }

  /**
   * Unlinks every appliance whose position matches.
   *
   * @param which the positions to unlink
   *
   * @return how many were unlinked
   */
  public int removeLinkedDevices(Predicate<BlockPos> which) {
    int before = appliances.size();
    appliances.removeIf(which);
    int removed = before - appliances.size();
    if (removed > 0) {
      zones.keySet().retainAll(appliances);
      afterChange();
    }
    return removed;
  }

  /**
   * Unlinks every appliance that is missing.
   *
   * @return how many were unlinked
   */
  public int removeMissingAppliances() {
    List<BlockPos> missing = getMissingAppliances();
    return missing.isEmpty() ? 0 : removeLinkedDevices(new HashSet<>(missing)::contains);
  }

  /**
   * The linked appliances.
   *
   * @return an unmodifiable copy
   */
  public List<BlockPos> getConnectedAppliances() {
    return Collections.unmodifiableList(new ArrayList<>(appliances));
  }

  /**
   * Linked appliances that are loaded but no longer an appliance.
   *
   * @return their positions
   */
  public List<BlockPos> getMissingAppliances() {
    List<BlockPos> missing = new ArrayList<>();
    if (world == null) {
      return missing;
    }
    for (BlockPos bp : appliances) {
      if (CsmChunks.isReallyLoaded(world, bp)
          && !(world.getBlockState(bp).getBlock() instanceof AbstractBlockFireAlarmSounder)) {
        missing.add(bp);
      }
    }
    return missing;
  }

  /** Saves and syncs after many links made through {@link #linkAppliance}. */
  public void afterBulkLink() {
    afterChange();
  }

  private void afterChange() {
    sort = null;
    markDirty();
    if (world != null && !world.isRemote) {
      syncServerToClient(world);
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Status
  // ---------------------------------------------------------------------------------------------

  /**
   * The booster's trouble: unlinked, or its panel gone from its position. A panel that is merely
   * not loaded is not trouble (a quiet panel far away is normal; a sounding one keeps itself
   * loaded).
   *
   * @return whether the booster is in trouble
   */
  public boolean isInTrouble() {
    return panelPos == null || panelMissing;
  }

  /**
   * One line for chat or a command: what the booster follows and what it is doing.
   *
   * @return the description
   */
  public String describeStatus() {
    String state = lastState.alarm ? (lastState.silenced ? "alarm, silenced" : "alarm")
        : lastState.storm ? "storm warning" : "normal";
    String panel = panelPos == null ? "not linked to a panel (TROUBLE)"
        : "follows the panel at (" + panelPos.getX() + "," + panelPos.getY() + ","
            + panelPos.getZ() + ")" + (panelMissing ? ", which is missing (TROUBLE)" : "");
    int missing = getMissingAppliances().size();
    return "NAC booster: " + panel + "; " + appliances.size() + " appliance"
        + (appliances.size() == 1 ? "" : "s") + (missing > 0 ? " (" + missing + " missing)" : "")
        + "; " + state;
  }

  /**
   * What the booster is doing, as of its last look.
   *
   * @return its state
   */
  public NacBoosterState getLastState() {
    return lastState;
  }

  // ---------------------------------------------------------------------------------------------
  // Ticking
  // ---------------------------------------------------------------------------------------------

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
    return TICK_RATE;
  }

  @Override
  public void onTick() {
    if (world.isRemote) {
      return;
    }
    NacBoosterState state = readPanel();
    lastState = state;

    refreshCounter += TICK_RATE;
    if (refreshCounter >= TileEntityFireAlarmControlPanel.CACHE_REFRESH_TICKS) {
      refreshCounter = 0;
      sort = null;
    }
    int loaded = 0;
    for (BlockPos bp : appliances) {
      if (world.isBlockLoaded(bp)) {
        loaded++;
      }
    }
    if (loaded != loadedCount || state.zones != sortZones) {
      loadedCount = loaded;
      sort = null;
    }
    if (sort == null) {
      sort = FireAlarmApplianceSort.of(world, appliances, zones, state.zones);
      sortZones = state.zones;
    }

    MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
    if (server == null) {
      return;
    }
    List<EntityPlayerMP> players = server.getPlayerList().getPlayers();
    FireAlarmNacChannels ch = channels();
    if (state.alarm) {
      ch.soundAlarm(players, sort, state.silenced, state.voiceSound, state.glitchy);
      wasAlarm = true;
    } else {
      if (wasAlarm) {
        ch.stopAll(players);
        wasAlarm = false;
      }
      if (state.storm) {
        ch.soundStorm(players, sort.allVoiceEvac, TileEntityFireAlarmControlPanel.STORM_SOUND_NAME);
      } else {
        ch.stopStorm(players);
      }
    }
  }

  /** Reads the panel: the registry for whether it sounds, the tile entity for how. */
  private NacBoosterState readPanel() {
    if (panelPos == null) {
      panelMissing = false;
      return NacBoosterState.QUIET;
    }
    int dim = world.provider.getDimension();
    boolean regAlarm = FireAlarmPanelRegistry.isFireAlarmActive(dim, panelPos);
    boolean regStorm = FireAlarmPanelRegistry.isStormAlarmActive(dim, panelPos);
    NacBoosterState.PanelView view = null;
    if (world.isBlockLoaded(panelPos)) {
      TileEntity te = world.getTileEntity(panelPos);
      if (te instanceof TileEntityFireAlarmControlPanel) {
        TileEntityFireAlarmControlPanel panel = (TileEntityFireAlarmControlPanel) te;
        panelMissing = false;
        view = new NacBoosterState.PanelView(panel.getAlarmState(), panel.getAlarmStormState(),
            panel.getAudibleSilence(), panel.getAlarmZones(), panel.getCurrentSoundResourceName(),
            panel.getGlitchy());
      } else {
        panelMissing = true;
      }
    }
    return NacBoosterState.resolve(regAlarm, regStorm, view);
  }

  private FireAlarmNacChannels channels() {
    if (channels == null) {
      channels = new FireAlarmNacChannels(getPos(), world.provider.getDimension());
    }
    return channels;
  }

  /** A booster that goes away stops what it was playing: it never ticks again to do so. */
  private void stopEverything() {
    if (world == null || world.isRemote || channels == null || channels.isEmpty()) {
      return;
    }
    MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
    if (server != null) {
      channels.stopAll(server.getPlayerList().getPlayers());
    }
    wasAlarm = false;
  }

  @Override
  public void invalidate() {
    CsmServerThread.runOnUnloadByPos(this, this::stopEverything);
    super.invalidate();
  }

  @Override
  public void onChunkUnload() {
    CsmServerThread.runOnUnloadByPos(this, this::stopEverything);
    super.onChunkUnload();
  }
}
