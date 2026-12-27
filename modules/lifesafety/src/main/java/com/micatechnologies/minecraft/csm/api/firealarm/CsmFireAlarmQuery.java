package com.micatechnologies.minecraft.csm.api.firealarm;

import com.micatechnologies.minecraft.csm.lifesafety.FireAlarmRanges;
import com.micatechnologies.minecraft.csm.lifesafety.TileEntityFireAlarmControlPanel;
import com.micatechnologies.minecraft.csm.lifesafety.TileEntityFireAlarmNacBooster;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Public query API for the CSM fire alarm system. External mods can use these static methods to
 * check fire alarm state without subscribing to events. This is useful for entities that spawn
 * mid-alarm and need to check current state.
 * <p>
 * All methods are safe to call from the server thread. They read from the
 * {@link FireAlarmPanelRegistry} and world tile entities.
 *
 * <p><b>Shipped by the Life Safety module.</b> The package name stays
 * {@code com.micatechnologies.minecraft.csm.api.firealarm} so that mods compiled against it keep
 * working, but the classes travel in the Life Safety jar rather than Core: they describe fire
 * alarm panels, which only exist when that module is installed. A dependent mod should therefore
 * declare a dependency on {@code csm_lifesafety}, not on {@code csm} alone.</p>
 */
public class CsmFireAlarmQuery {

  /**
   * The default voice evac and storm hearing range in blocks. The range in force is set in the
   * server config ({@code fireAlarms.voiceEvacHearingRange}); read it with
   * {@link #getMaxHearingRange()}.
   */
  public static final double MAX_HEARING_RANGE = 48.0;

  /**
   * The default horn hearing range in blocks. The range in force is set in the server config
   * ({@code fireAlarms.hornHearingRange}); read it with {@link #getHornHearingRange()}.
   */
  public static final double HORN_HEARING_RANGE = 32.0;

  /**
   * The horn hearing range in force, from the server config.
   *
   * @return the range in blocks
   *
   * @since 2026.12
   */
  public static double getHornHearingRange() {
    return FireAlarmRanges.horn();
  }

  /**
   * The furthest any fire alarm sound carries, from the server config: the larger of the horn
   * and the voice evac range. What {@link #isFireAlarmActiveNear} measures against.
   *
   * @return the range in blocks
   *
   * @since 2026.12
   */
  public static double getMaxHearingRange() {
    return FireAlarmRanges.max();
  }

  /**
   * Checks whether any fire alarm sounder is active within hearing range of the given position.
   * This checks connected appliance positions, not just panel positions, and only appliances in a
   * zone that is in alarm. A silenced alarm still counts: the horns are quiet, but the strobes go
   * on flashing and the building is still to be left.
   *
   * @param world the world to check in
   * @param pos   the position to check from (e.g., an entity's block position)
   *
   * @return true if a fire alarm is sounding within range
   */
  public static boolean isFireAlarmActiveNear(World world, BlockPos pos) {
    return isAlarmActiveNear(world, pos,
        FireAlarmPanelRegistry.getActiveFireAlarmPanels(world.provider.getDimension()), false);
  }

  /**
   * Checks whether any storm warning is active within hearing range of the given position. Only
   * voice evacuation speakers speak it, so horns and strobes do not count.
   *
   * @param world the world to check in
   * @param pos   the position to check from
   *
   * @return true if a storm alarm is sounding within range
   */
  public static boolean isStormAlarmActiveNear(World world, BlockPos pos) {
    return isAlarmActiveNear(world, pos,
        FireAlarmPanelRegistry.getActiveStormAlarmPanels(world.provider.getDimension()), true);
  }

  /**
   * Returns the positions of all active fire alarm control panels in the given world.
   */
  public static Set<BlockPos> getActiveFireAlarmPanels(World world) {
    return FireAlarmPanelRegistry.getActiveFireAlarmPanels(world.provider.getDimension());
  }

  /**
   * Returns the positions of all active storm alarm control panels in the given world.
   */
  public static Set<BlockPos> getActiveStormAlarmPanels(World world) {
    return FireAlarmPanelRegistry.getActiveStormAlarmPanels(world.provider.getDimension());
  }

  /**
   * Returns the connected sounder/appliance positions for a fire alarm panel at the given
   * position. Returns an empty list if the position does not contain a fire alarm panel.
   * Appliances on the panel's NAC boosters are not included; see
   * {@link #getBoosterSounderPositions}.
   */
  public static List<BlockPos> getSounderPositions(World world, BlockPos panelPos) {
    if (!world.isBlockLoaded(panelPos)) {
      return Collections.emptyList();
    }
    TileEntity te = world.getTileEntity(panelPos);
    if (te instanceof TileEntityFireAlarmControlPanel) {
      return ((TileEntityFireAlarmControlPanel) te).getConnectedAppliances();
    }
    return Collections.emptyList();
  }

  /**
   * Returns the appliance positions of every loaded NAC booster that follows the fire alarm panel
   * at the given position: the appliances that sound for the panel but are not on its own list.
   *
   * @param world    the world
   * @param panelPos the panel
   *
   * @return the positions, empty if there is no loaded panel or it has no boosters
   *
   * @since 2026.12
   */
  public static List<BlockPos> getBoosterSounderPositions(World world, BlockPos panelPos) {
    if (!world.isBlockLoaded(panelPos)) {
      return Collections.emptyList();
    }
    TileEntity te = world.getTileEntity(panelPos);
    if (!(te instanceof TileEntityFireAlarmControlPanel)) {
      return Collections.emptyList();
    }
    List<BlockPos> out = new java.util.ArrayList<>();
    for (BlockPos boosterPos : ((TileEntityFireAlarmControlPanel) te).getLinkedBoosters()) {
      if (world.isBlockLoaded(boosterPos)) {
        TileEntity bte = world.getTileEntity(boosterPos);
        if (bte instanceof TileEntityFireAlarmNacBooster) {
          out.addAll(((TileEntityFireAlarmNacBooster) bte).getConnectedAppliances());
        }
      }
    }
    return out;
  }

  private static boolean isAlarmActiveNear(World world, BlockPos pos, Set<BlockPos> panelPositions,
      boolean storm) {
    if (panelPositions.isEmpty()) {
      return false;
    }

    double range = FireAlarmRanges.max();
    double maxRangeSq = range * range;
    // Quick reject: skip a panel, or a NAC booster, whose own position is very far away (its
    // furthest appliance plus the hearing range). A generous cutoff, to avoid false negatives.
    double skipDistSq = (range + 200.0) * (range + 200.0);

    for (BlockPos panelPos : panelPositions) {
      if (!world.isBlockLoaded(panelPos)) {
        continue;
      }
      TileEntity te = world.getTileEntity(panelPos);
      if (!(te instanceof TileEntityFireAlarmControlPanel)) {
        continue;
      }
      TileEntityFireAlarmControlPanel panel = (TileEntityFireAlarmControlPanel) te;
      if (pos.distanceSq(panelPos) <= skipDistSq
          && (storm ? panel.isStormWarningWithin(pos, maxRangeSq)
          : panel.isAlarmingWithin(pos, maxRangeSq))) {
        return true;
      }
      // A booster sounds its appliances for the panel from wherever the booster is
      for (BlockPos boosterPos : panel.getLinkedBoosters()) {
        if (pos.distanceSq(boosterPos) > skipDistSq || !world.isBlockLoaded(boosterPos)) {
          continue;
        }
        TileEntity bte = world.getTileEntity(boosterPos);
        if (!(bte instanceof TileEntityFireAlarmNacBooster)) {
          continue;
        }
        TileEntityFireAlarmNacBooster booster = (TileEntityFireAlarmNacBooster) bte;
        if (storm ? booster.hasSpeakerWithin(pos, maxRangeSq)
            : booster.isAlarmingWithin(panel.getAlarmZones(), pos, maxRangeSq)) {
          return true;
        }
      }
    }
    return false;
  }
}
