package com.micatechnologies.minecraft.csm.lifesafety;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A circuit's linked appliances sorted into the lists its channels play from
 * ({@link FireAlarmNacChannels}): the speakers, the horns grouped by tone, the strobes with no
 * sound, and every strobe (for audible silence). Shared by the panel and the NAC booster, so a
 * booster's appliances are sorted exactly as a panel's are.
 *
 * <p>Only appliances in loaded chunks are read; an appliance sounds for the zones in alarm when its
 * zone is 0 or in the mask (#335). The speakers are also kept whatever their zone, for the storm
 * warning, which is not a zoned alarm.</p>
 *
 * @since 2026.12
 */
public final class FireAlarmApplianceSort {

  /** Speakers that sound for the zones in alarm. */
  public final List<BlockPos> voiceEvac = new ArrayList<>();
  /** Horns that sound for the zones in alarm, by sound resource. */
  public final Map<String, List<BlockPos>> hornGroups = new HashMap<>();
  /** Strobes with no sound of their own (strobe-only appliances, detectors with a strobe). */
  public final List<BlockPos> strobeOnly = new ArrayList<>();
  /** Every strobe that flashes for the zones in alarm, sounding or not: audible silence's list. */
  public final List<BlockPos> allStrobes = new ArrayList<>();
  /** Every speaker, whatever its zone: the storm warning's list. */
  public final List<BlockPos> allVoiceEvac = new ArrayList<>();

  /** An empty sort: nothing to sound. */
  public FireAlarmApplianceSort() {
  }

  /**
   * Sorts appliances.
   *
   * @param world      the world, on the server
   * @param appliances the linked appliances
   * @param zones      each appliance's zone; an appliance not here is in zone 0
   * @param alarmZones the zones in alarm, a {@link FireAlarmZones} mask (0 when quiet)
   *
   * @return the sorted lists
   */
  public static FireAlarmApplianceSort of(World world, Collection<BlockPos> appliances,
      Map<BlockPos, Integer> zones, int alarmZones) {
    FireAlarmApplianceSort sort = new FireAlarmApplianceSort();
    for (BlockPos bp : appliances) {
      if (!world.isBlockLoaded(bp)) {
        continue;
      }
      IBlockState state = world.getBlockState(bp);
      Block block = state.getBlock();

      if (block instanceof IStrobeBlock && world.getTileEntity(bp) == null) {
        world.setTileEntity(bp, new TileEntityFireAlarmStrobe());
      }

      boolean hasStrobe = block instanceof IStrobeBlock;
      if (block instanceof AbstractBlockFireAlarmSounderVoiceEvac) {
        sort.allVoiceEvac.add(bp);
      }
      Integer zone = zones.get(bp);
      if (!FireAlarmZones.sounds(zone == null ? FireAlarmZones.GENERAL : zone, alarmZones)) {
        continue;
      }

      if (block instanceof AbstractBlockFireAlarmSounderVoiceEvac) {
        sort.voiceEvac.add(bp);
        if (hasStrobe) {
          sort.allStrobes.add(bp);
        }
      } else if (block instanceof AbstractBlockFireAlarmSounder) {
        AbstractBlockFireAlarmSounder sounder = (AbstractBlockFireAlarmSounder) block;
        String soundName;
        if (block instanceof ISoundIndexBlock) {
          // Its tone is stored per placed block rather than in metadata, so it takes the world
          soundName = ((ISoundIndexBlock) block).getSoundResourceName(world, bp, state);
        } else {
          soundName = sounder.getSoundResourceName(state);
        }
        if (soundName != null) {
          sort.hornGroups.computeIfAbsent(soundName, k -> new ArrayList<>()).add(bp);
          if (hasStrobe) {
            sort.allStrobes.add(bp);
          }
        } else if (hasStrobe) {
          sort.strobeOnly.add(bp);
          sort.allStrobes.add(bp);
        }
      }
    }
    return sort;
  }

  /**
   * Whether a loaded voice evacuation speaker is within range of a position: the storm warning is
   * spoken, so horns and strobes have no part in it.
   *
   * @param world      the world
   * @param appliances the linked appliances
   * @param pos        the position
   * @param rangeSq    the range, squared
   *
   * @return whether there is one
   */
  static boolean anySpeakerWithin(World world, Collection<BlockPos> appliances, BlockPos pos,
      double rangeSq) {
    for (BlockPos bp : appliances) {
      if (pos.distanceSq(bp) <= rangeSq && world.isBlockLoaded(bp)
          && world.getBlockState(bp).getBlock() instanceof AbstractBlockFireAlarmSounderVoiceEvac) {
        return true;
      }
    }
    return false;
  }
}
