package com.micatechnologies.minecraft.csm.buildingmaterials;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * The door lock's saved data and the rule that clears a lock whose keypad is gone.
 */
class DoorLocksTest {

  private static final BlockPos DOOR = new BlockPos(-200, 4, -400);
  private static final BlockPos KEYPAD = new BlockPos(-202, 5, -401);
  private static final BlockPos SECOND = KEYPAD.east(4);
  private static final UUID OWNER = new UUID(-5L, 7L);
  private static final UUID STRANGER = new UUID(11L, -13L);

  private static DoorLocks saved(DoorLocks locks) {
    DoorLocks read = new DoorLocks("t");
    read.readFromNBT(locks.writeToNBT(new NBTTagCompound()));
    return read;
  }

  private static Set<Long> keypads(BlockPos... at) {
    Set<Long> out = new HashSet<>();
    for (BlockPos p : at) {
      out.add(p.toLong());
    }
    return out;
  }

  @Test
  void lockNamesItsKeypadAndSurvivesASave() {
    DoorLocks locks = new DoorLocks("t");
    locks.lock(DOOR, KEYPAD, OWNER);
    DoorLocks read = saved(locks);
    assertTrue(read.isLocked(DOOR));
    assertEquals(keypads(KEYPAD), read.keypadsOf(DOOR));
    assertTrue(read.isAnothers(DOOR, STRANGER));
    assertFalse(read.isAnothers(DOOR, OWNER));
  }

  @Test
  void aDoorStaysLockedWhileOneOfItsKeypadsIsLeft() {
    DoorLocks locks = new DoorLocks("t");
    locks.lock(DOOR, KEYPAD, OWNER);
    locks.lock(DOOR, SECOND, STRANGER);
    DoorLocks read = saved(locks);
    assertEquals(keypads(KEYPAD, SECOND), read.keypadsOf(DOOR));
    read.unlock(DOOR, SECOND);
    assertTrue(read.isLocked(DOOR));
    assertTrue(read.isAnothers(DOOR, STRANGER));
    // One that is not on the lock takes nothing off it.
    read.unlock(DOOR, SECOND);
    assertEquals(keypads(KEYPAD), read.keypadsOf(DOOR));
    read.unlock(DOOR, KEYPAD);
    assertFalse(read.isLocked(DOOR));
  }

  @Test
  void aLockWithNoKnownOwnerIsNobodysUntilItsKeypadLoads() {
    DoorLocks locks = new DoorLocks("t");
    locks.lock(DOOR, KEYPAD, null);
    DoorLocks read = saved(locks);
    assertFalse(read.isAnothers(DOOR, STRANGER));
    read.adopt(DOOR, KEYPAD, OWNER);
    assertTrue(read.isAnothers(DOOR, STRANGER));
    // A keypad whose own owner is not known does not take one off the lock.
    read.adopt(DOOR, KEYPAD, null);
    assertTrue(read.isAnothers(DOOR, STRANGER));
  }

  @Test
  void aSaveStillHoldsTheDoorsAloneForOlderVersions() {
    DoorLocks locks = new DoorLocks("t");
    locks.lock(DOOR, KEYPAD, OWNER);
    int[] doors = locks.writeToNBT(new NBTTagCompound()).getIntArray("l");
    assertEquals(2, doors.length);
    assertEquals(DOOR.toLong(), ((long) doors[0] << 32) | (doors[1] & 0xFFFFFFFFL));
  }

  @Test
  void anOldSaveReadsAsLockedByAnUnknownKeypadUntilOneAdoptsIt() {
    NBTTagCompound old = new NBTTagCompound();
    long d = DOOR.toLong();
    old.setIntArray("l", new int[]{(int) (d >> 32), (int) d});
    DoorLocks locks = new DoorLocks("t");
    locks.readFromNBT(old);
    assertTrue(locks.isLocked(DOOR));
    assertEquals(Collections.singleton(DoorLocks.UNKNOWN_KEYPAD), locks.keypadsOf(DOOR));
    assertEquals(Collections.singleton(DoorLocks.UNKNOWN_KEYPAD), saved(locks).keypadsOf(DOOR));
    locks.adopt(DOOR, KEYPAD, OWNER);
    assertEquals(keypads(KEYPAD), locks.keypadsOf(DOOR));
    // An older version kept one keypad to a door: another linked to it joins the lock.
    locks.adopt(DOOR, SECOND, OWNER);
    assertEquals(keypads(KEYPAD, SECOND), locks.keypadsOf(DOOR));
  }

  @Test
  void adoptNeverLocksAnUnlockedDoor() {
    DoorLocks locks = new DoorLocks("t");
    locks.adopt(DOOR, KEYPAD, OWNER);
    assertFalse(locks.isLocked(DOOR));
    assertTrue(locks.keypadsOf(DOOR).isEmpty());
  }

  @Test
  void aLockWhoseKeypadIsThereHolds() {
    assertFalse(DoorLocks.stale(KEYPAD.toLong(), DOOR, p -> true, KEYPAD::equals));
  }

  @Test
  void aLockWhoseKeypadIsGoneIsStale() {
    assertTrue(DoorLocks.stale(KEYPAD.toLong(), DOOR, p -> true, p -> false));
  }

  @Test
  void aLockIsNeverJudgedWithItsKeypadsChunkUnloaded() {
    assertFalse(DoorLocks.stale(KEYPAD.toLong(), DOOR, p -> false, p -> false));
  }

  @Test
  void aNamelessLockIsJudgedOnlyWithTheChunksRoundTheDoorLoaded() {
    assertTrue(DoorLocks.stale(DoorLocks.UNKNOWN_KEYPAD, DOOR, p -> true, p -> false));
    int doorChunkX = DOOR.getX() >> 4;
    assertFalse(DoorLocks.stale(DoorLocks.UNKNOWN_KEYPAD, DOOR,
        p -> (p.getX() >> 4) <= doorChunkX, p -> false));
  }

  @Test
  void unlockClears() {
    DoorLocks locks = new DoorLocks("t");
    locks.lock(DOOR, KEYPAD, OWNER);
    locks.unlock(DOOR);
    assertFalse(locks.isLocked(DOOR));
  }
}
