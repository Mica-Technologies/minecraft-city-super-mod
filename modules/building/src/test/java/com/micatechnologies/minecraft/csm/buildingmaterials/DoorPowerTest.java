package com.micatechnologies.minecraft.csm.buildingmaterials;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.CsmRedstoneEdge.Change;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** The memory of which door blocks were powered, and what it makes of a many-block device. */
class DoorPowerTest {

  private static final BlockPos A = new BlockPos(-31, 4, 900);
  private static final BlockPos B = A.up();
  private static final List<BlockPos> DOOR = Arrays.asList(A, B);

  @Test
  void aDeviceHasOneSignalHoweverManyOfItsBlocksArePowered() {
    DoorPower power = new DoorPower("t");
    assertEquals(Change.RISING, power.update(A, true, () -> DOOR));
    assertEquals(Change.NONE, power.update(B, true, () -> DOOR));
    assertEquals(Change.NONE, power.update(A, false, () -> DOOR));
    assertEquals(Change.FALLING, power.update(B, false, () -> DOOR));
  }

  @Test
  void aSteadySignalIsNoChangeAndTheDeviceIsNotLookedFor() {
    DoorPower power = new DoorPower("t");
    assertEquals(Change.NONE, power.update(A, false, () -> {
      throw new AssertionError("looked for the device");
    }));
    power.set(A, true);
    assertEquals(Change.NONE, power.update(A, true, () -> {
      throw new AssertionError("looked for the device");
    }));
  }

  @Test
  void aSteadySignalIsStillSteadyAfterASave() {
    DoorPower power = new DoorPower("t");
    power.set(A, true);
    DoorPower read = new DoorPower("t");
    read.readFromNBT(power.writeToNBT(new NBTTagCompound()));
    assertTrue(read.wasPowered(A));
    assertFalse(read.wasPowered(B));
    assertEquals(Change.NONE, read.update(A, true, () -> DOOR));
    assertEquals(Change.FALLING, read.update(A, false, () -> DOOR));
  }
}
