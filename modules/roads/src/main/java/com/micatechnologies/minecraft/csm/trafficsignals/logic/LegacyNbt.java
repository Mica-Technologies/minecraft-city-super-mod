package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import net.minecraft.nbt.NBTTagCompound;

/**
 * Reads values whose NBT keys were shortened, from saves made before and after.
 *
 * @since 2026.12
 */
public final class LegacyNbt {

  private LegacyNbt() {
  }

  /** The value under the key, else under its older name, else zero. */
  public static int readInt(NBTTagCompound compound, String key, String legacyKey) {
    return compound.getInteger(compound.hasKey(key) ? key : legacyKey);
  }

  /** The value under the key, else under its older name, else false. */
  public static boolean readBool(NBTTagCompound compound, String key, String legacyKey) {
    return compound.getBoolean(compound.hasKey(key) ? key : legacyKey);
  }
}
