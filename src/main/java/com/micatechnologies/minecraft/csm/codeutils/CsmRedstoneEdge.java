package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.nbt.NBTTagCompound;

/**
 * Remembers the redstone power a tile entity last saw and tells a signal starting or ending from
 * one that is only still there. Save it with the tile entity, so a steady signal does not count as
 * a new one after a restart.
 *
 * <p>With nothing remembered (a new block, or a save from before the power was kept) the first
 * reading is recorded and is not a change. A power remembered from the save is compared as usual,
 * so the first lever pulled after a restart still counts. Give a new block its first reading in
 * {@code onBlockAdded}, or the first signal it ever gets is taken as having been there already.</p>
 *
 * @since 2026.12
 */
public final class CsmRedstoneEdge {

  /** What a reading was, compared with the one before it. */
  public enum Change {
    /** Nothing changed, or there was nothing to compare with. */
    NONE,
    /** The signal started. */
    RISING,
    /** The signal ended. */
    FALLING
  }

  private boolean known;
  private boolean powered;

  /** Whether any reading is remembered yet. */
  public boolean isKnown() {
    return known;
  }

  /** The power last seen; {@code false} when nothing is remembered. */
  public boolean isPowered() {
    return powered;
  }

  /**
   * Records a reading, taking a first one as no change. The caller marks its tile entity dirty when
   * this returns a change or when {@link #isKnown()} was {@code false} before the call.
   *
   * @param nowPowered the power now
   *
   * @return how it changed
   */
  public Change update(boolean nowPowered) {
    return update(nowPowered, false);
  }

  /**
   * Records a reading.
   *
   * @param nowPowered the power now
   * @param countFirst whether a first reading that is powered counts as {@link Change#RISING}
   *
   * @return how it changed
   */
  public Change update(boolean nowPowered, boolean countFirst) {
    boolean compare = known || countFirst;
    boolean changed = nowPowered != powered;
    known = true;
    powered = nowPowered;
    if (!compare || !changed) {
      return Change.NONE;
    }
    return nowPowered ? Change.RISING : Change.FALLING;
  }

  /**
   * Loads the power last seen; nothing is remembered if the key is absent.
   *
   * @param compound the tile entity's data
   * @param key      the boolean key to read; it may be one the tile entity already used
   */
  public void readFromNBT(NBTTagCompound compound, String key) {
    known = compound.hasKey(key, 99); // any number, which is how a boolean is stored
    powered = known && compound.getBoolean(key);
  }

  /**
   * Saves the power last seen, or nothing if there has been no reading.
   *
   * @param compound the tile entity's data
   * @param key      the boolean key to write
   */
  public void writeToNBT(NBTTagCompound compound, String key) {
    if (known) {
      compound.setBoolean(key, powered);
    }
  }
}
