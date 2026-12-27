package com.micatechnologies.minecraft.csm.api.firealarm;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.util.math.BlockPos;

/**
 * Tracks which fire alarm control panels currently have active fire or storm alarms, keyed by
 * dimension ID. This avoids the need to scan all tile entities when querying alarm state.
 * <p>
 * This registry is maintained by {@code TileEntityFireAlarmControlPanel} and queried by
 * {@link CsmFireAlarmQuery}. External mods should use {@link CsmFireAlarmQuery} rather than
 * accessing this registry directly.
 *
 * <p><b>Shipped by the Life Safety module.</b> The package name stays
 * {@code com.micatechnologies.minecraft.csm.api.firealarm} so that mods compiled against it keep
 * working, but the classes travel in the Life Safety jar rather than Core: they describe fire
 * alarm panels, which only exist when that module is installed. A dependent mod should therefore
 * declare a dependency on {@code csm_lifesafety}, not on {@code csm} alone.</p>
 */
public class FireAlarmPanelRegistry {

  private static final Map<Integer, Set<BlockPos>> fireAlarmPanels = new HashMap<>();
  private static final Map<Integer, Set<BlockPos>> stormAlarmPanels = new HashMap<>();

  /**
   * @return true if the panel was not already listed, i.e. this call changed what a query sees
   */
  public static synchronized boolean registerFireAlarm(int dimensionId, BlockPos panelPos) {
    return fireAlarmPanels.computeIfAbsent(dimensionId, k -> new HashSet<>()).add(panelPos);
  }

  /**
   * @return true if the panel was listed, i.e. this call changed what a query sees
   */
  public static synchronized boolean unregisterFireAlarm(int dimensionId, BlockPos panelPos) {
    return remove(fireAlarmPanels, dimensionId, panelPos);
  }

  /**
   * @return true if the panel was not already listed, i.e. this call changed what a query sees
   */
  public static synchronized boolean registerStormAlarm(int dimensionId, BlockPos panelPos) {
    return stormAlarmPanels.computeIfAbsent(dimensionId, k -> new HashSet<>()).add(panelPos);
  }

  /**
   * @return true if the panel was listed, i.e. this call changed what a query sees
   */
  public static synchronized boolean unregisterStormAlarm(int dimensionId, BlockPos panelPos) {
    return remove(stormAlarmPanels, dimensionId, panelPos);
  }

  private static boolean remove(Map<Integer, Set<BlockPos>> registry, int dimensionId,
      BlockPos panelPos) {
    Set<BlockPos> panels = registry.get(dimensionId);
    if (panels == null) {
      return false;
    }
    boolean removed = panels.remove(panelPos);
    if (panels.isEmpty()) {
      registry.remove(dimensionId);
    }
    return removed;
  }

  /**
   * Returns an unmodifiable snapshot of panels with active fire alarms in the given dimension.
   */
  public static synchronized Set<BlockPos> getActiveFireAlarmPanels(int dimensionId) {
    Set<BlockPos> panels = fireAlarmPanels.get(dimensionId);
    if (panels == null || panels.isEmpty()) {
      return Collections.emptySet();
    }
    return new HashSet<>(panels);
  }

  /**
   * Whether a panel has an active fire alarm, without the copy {@link #getActiveFireAlarmPanels}
   * makes: what a block that follows one panel asks, every few ticks, for as long as an alarm
   * runs (a fare gate asked every 5 ticks, each a fresh {@code HashSet}).
   *
   * @param dimensionId the dimension
   * @param panelPos    the panel
   *
   * @return true if that panel is in fire alarm
   */
  public static synchronized boolean isFireAlarmActive(int dimensionId, BlockPos panelPos) {
    return contains(fireAlarmPanels, dimensionId, panelPos);
  }

  /**
   * Whether a panel has an active storm alarm, without a copy.
   *
   * @param dimensionId the dimension
   * @param panelPos    the panel
   *
   * @return true if that panel is in storm alarm
   */
  public static synchronized boolean isStormAlarmActive(int dimensionId, BlockPos panelPos) {
    return contains(stormAlarmPanels, dimensionId, panelPos);
  }

  private static boolean contains(Map<Integer, Set<BlockPos>> registry, int dimensionId,
      BlockPos panelPos) {
    Set<BlockPos> panels = registry.get(dimensionId);
    return panels != null && panelPos != null && panels.contains(panelPos);
  }

  /**
   * Returns an unmodifiable snapshot of panels with active storm alarms in the given dimension.
   */
  public static synchronized Set<BlockPos> getActiveStormAlarmPanels(int dimensionId) {
    Set<BlockPos> panels = stormAlarmPanels.get(dimensionId);
    if (panels == null || panels.isEmpty()) {
      return Collections.emptySet();
    }
    return new HashSet<>(panels);
  }

  /**
   * Forgets every panel in a dimension, when its world is unloaded. A server that stops tells its
   * tile entities nothing, and in single player the next world opened would inherit the alarms.
   *
   * @param dimensionId the dimension
   *
   * @since 2026.12
   */
  public static synchronized void clearDimension(int dimensionId) {
    fireAlarmPanels.remove(dimensionId);
    stormAlarmPanels.remove(dimensionId);
  }

  /**
   * Removes a panel from all registries (fire + storm).
   * <p>
   * Prefer the individual {@code unregister} methods where the caller has to post the API events
   * that go with leaving the registry, since those report which of the two actually changed. This
   * one drops that answer, and a caller using it cannot keep {@link FireAlarmEvent} in step with
   * what {@link CsmFireAlarmQuery} reports -- which is precisely how a panel used to leave the
   * registry on chunk unload with no matching {@code Deactivated} behind it.
   */
  public static synchronized void unregisterAll(int dimensionId, BlockPos panelPos) {
    unregisterFireAlarm(dimensionId, panelPos);
    unregisterStormAlarm(dimensionId, panelPos);
  }
}
