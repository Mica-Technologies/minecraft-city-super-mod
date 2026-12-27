package com.micatechnologies.minecraft.csm.lifesafety.stations;

import java.util.ArrayList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

/**
 * Which first aid cabinets a player has taken a kit from today, on the player's own data. Kept in
 * the part of it that survives death, and only for the current day, so it does not grow with every
 * cabinet ever used. The days are counted from the world's running time, which neither
 * {@code /time} nor a stopped daylight cycle changes.
 *
 * @since 2026.12
 */
final class FirstAidRecord {

  static final int TICKS_PER_DAY = 24000;

  private static final String TAG = "csmFirstAid";
  private static final String DAY_KEY = "day";
  private static final String TAKEN_KEY = "taken";

  private FirstAidRecord() {
  }

  /**
   * Notes that a player takes a kit from a cabinet, if they have not had one from it today.
   *
   * @param playerData the player's entity data
   * @param worldTime  the world's total time, in ticks
   * @param dimension  the cabinet's dimension
   * @param pos        the cabinet
   *
   * @return whether the player may have a kit
   */
  static boolean take(NBTTagCompound playerData, long worldTime, int dimension, BlockPos pos) {
    // Until 2026-12 each cabinet left a key of its own here for good
    for (String key : new ArrayList<>(playerData.getKeySet())) {
      if (key.startsWith(TAG)) {
        playerData.removeTag(key);
      }
    }
    NBTTagCompound persisted = playerData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
    NBTTagCompound record = persisted.getCompoundTag(TAG);
    long day = worldTime / TICKS_PER_DAY;
    if (!record.hasKey(DAY_KEY) || record.getLong(DAY_KEY) != day) {
      record = new NBTTagCompound();
      record.setLong(DAY_KEY, day);
    }
    NBTTagCompound taken = record.getCompoundTag(TAKEN_KEY);
    String cabinet = dimension + ":" + pos.toLong();
    if (taken.hasKey(cabinet)) {
      return false;
    }
    taken.setBoolean(cabinet, true);
    record.setTag(TAKEN_KEY, taken);
    persisted.setTag(TAG, record);
    playerData.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    return true;
  }
}
