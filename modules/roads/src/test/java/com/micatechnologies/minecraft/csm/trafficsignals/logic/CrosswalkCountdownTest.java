package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

class CrosswalkCountdownTest {

  private static final int DONT_WALK = 0;
  private static final int CLEARANCE = 1;
  private static final int WALK = 2;

  private final CrosswalkCountdown countdown = new CrosswalkCountdown();
  private long time;

  /** Shows a colour for some ticks. */
  private void show(int color, int ticks) {
    for (int i = 0; i < ticks; i++) {
      countdown.tick(color, ++time);
    }
  }

  @Test
  void learnsTheFirstClearanceThenCountsDown() {
    show(WALK, 20);
    show(CLEARANCE, 200);
    assertEquals(-1, countdown.getSeconds());
    assertFalse(countdown.hasLearnedTiming());

    show(DONT_WALK, 20);
    assertTrue(countdown.hasLearnedTiming());

    show(WALK, 20);
    show(CLEARANCE, 1);
    assertEquals(10, countdown.getSeconds());
    show(CLEARANCE, 199);
    assertEquals(0, countdown.getSeconds());
    show(DONT_WALK, 1);
    assertEquals(-1, countdown.getSeconds());
    assertTrue(countdown.hasLearnedTiming());
  }

  @Test
  void aChangedClearanceIsLearnedAgain() {
    countdown.setLearnedTicks(200);
    show(WALK, 20);
    show(CLEARANCE, 160);
    show(DONT_WALK, 1);
    assertFalse(countdown.hasLearnedTiming());
  }

  @Test
  void goingBackToWalkKeepsWhatWasLearned() {
    countdown.setLearnedTicks(200);
    show(WALK, 20);
    show(CLEARANCE, 40);
    show(WALK, 1);
    assertEquals(-1, countdown.getSeconds());
    assertTrue(countdown.hasLearnedTiming());
  }

  @Test
  void goingBackToWalkWhileMeasuringLearnsNothing() {
    show(WALK, 20);
    show(CLEARANCE, 40);
    show(WALK, 20);
    assertFalse(countdown.hasLearnedTiming());
  }

  @Test
  void onlyAChangeAsksForASync() {
    assertFalse(countdown.tick(DONT_WALK, 1));
    assertFalse(countdown.tick(WALK, 2));
    assertTrue(countdown.tick(CLEARANCE, 3));
    assertFalse(countdown.tick(CLEARANCE, 20));
    assertTrue(countdown.tick(DONT_WALK, 21));
    assertFalse(countdown.tick(DONT_WALK, 40));
  }

  @Test
  void nbtRoundTripsAndOldKeysAreReadAndDropped() {
    NBTTagCompound old = new NBTTagCompound();
    old.setInteger("learnedClearanceTicks", 200);
    old.setInteger("currentCountdown", 7);
    old.setInteger("lastColorState", CLEARANCE);
    assertEquals(200, CrosswalkCountdown.readLearnedTicks(old));

    countdown.readNBT(old);
    assertEquals(7, countdown.getSeconds());
    assertTrue(old.getKeySet().isEmpty());

    NBTTagCompound saved = new NBTTagCompound();
    countdown.writeNBT(saved);
    assertEquals(200, saved.getInteger("lCT"));
    assertEquals(7, saved.getInteger("cCd"));
    assertEquals(CLEARANCE, saved.getInteger("lCS"));
    assertEquals(200, CrosswalkCountdown.readLearnedTicks(saved));
    assertEquals(-1, CrosswalkCountdown.readLearnedTicks(new NBTTagCompound()));
  }
}
