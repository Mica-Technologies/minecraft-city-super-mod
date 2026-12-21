package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * The repeater list's decor-only set: a repeater block taken off the air is never listed, stays
 * off through a save and load, and is forgotten when the block goes.
 */
class CsmRadioRepeatersTest {

  private static final BlockPos A = new BlockPos(100, 90, -40);
  private static final BlockPos B = new BlockPos(100, 92, -40);

  @Test
  void takingOffTheAirUnlistsAndRefusesPut() {
    CsmRadioRepeaters data = new CsmRadioRepeaters("t");
    assertTrue(data.putAt(A, 1800));
    data.setOffAirAt(A, true);
    assertFalse(data.isListedAt(A));
    assertTrue(data.isOffAirAt(A));
    assertFalse(data.putAt(A, 1800), "a decor-only position must not be listed again by a put");
    assertFalse(data.isListedAt(A));
  }

  @Test
  void puttingBackOnTheAirLetsItBeListed() {
    CsmRadioRepeaters data = new CsmRadioRepeaters("t");
    data.setOffAirAt(A, true);
    data.setOffAirAt(A, false);
    assertFalse(data.isOffAirAt(A));
    assertTrue(data.putAt(A, 1800));
    assertTrue(data.isListedAt(A));
  }

  @Test
  void decorOnlySurvivesSaveAndLoad() {
    CsmRadioRepeaters data = new CsmRadioRepeaters("t");
    data.putAt(A, 1800);
    data.putAt(B, 1824);
    data.setOffAirAt(A, true);
    NBTTagCompound nbt = data.writeToNBT(new NBTTagCompound());

    CsmRadioRepeaters loaded = new CsmRadioRepeaters("t");
    loaded.readFromNBT(nbt);
    assertTrue(loaded.isOffAirAt(A));
    assertFalse(loaded.isListedAt(A));
    assertTrue(loaded.isListedAt(B));
    assertFalse(loaded.isOffAirAt(B));
  }

  @Test
  void aSaveListingADecorPositionLoadsItUnlisted() {
    CsmRadioRepeaters data = new CsmRadioRepeaters("t");
    data.putAt(A, 1800);
    NBTTagCompound nbt = data.writeToNBT(new NBTTagCompound());
    CsmRadioRepeaters decor = new CsmRadioRepeaters("t");
    decor.setOffAirAt(A, true);
    nbt.setTag("d", decor.writeToNBT(new NBTTagCompound()).getTag("d"));

    CsmRadioRepeaters loaded = new CsmRadioRepeaters("t");
    loaded.readFromNBT(nbt);
    assertTrue(loaded.isOffAirAt(A));
    assertFalse(loaded.isListedAt(A));
  }

  @Test
  void anOldSaveWithoutTheSetIsAllOnTheAir() {
    CsmRadioRepeaters data = new CsmRadioRepeaters("t");
    data.putAt(A, 1800);
    NBTTagCompound nbt = data.writeToNBT(new NBTTagCompound());
    nbt.removeTag("d");

    CsmRadioRepeaters loaded = new CsmRadioRepeaters("t");
    loaded.readFromNBT(nbt);
    assertTrue(loaded.isListedAt(A));
    assertFalse(loaded.isOffAirAt(A));
  }

  @Test
  void breakingTheBlockForgetsDecorOnly() {
    CsmRadioRepeaters data = new CsmRadioRepeaters("t");
    data.setOffAirAt(A, true);
    data.removeAt(A);
    assertFalse(data.isOffAirAt(A));
    assertTrue(data.putAt(A, 1800), "a block placed where a decor-only one was is on the air");
  }
}
