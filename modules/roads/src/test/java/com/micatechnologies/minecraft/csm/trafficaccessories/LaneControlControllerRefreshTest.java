package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The repeat of each group's current aspect: a push skips signals in unloaded chunks, so the
 * controller has to say the aspect again or a signal that was away for a change keeps the old one.
 */
class LaneControlControllerRefreshTest {

  private static final long INTERVAL = TileEntityLaneControlController.REFRESH_INTERVAL;

  @Test
  void aControllerThatNeverRepeatedIsDue() {
    assertTrue(TileEntityLaneControlController.isRefreshDue(0L, Long.MIN_VALUE));
    assertTrue(TileEntityLaneControlController.isRefreshDue(5_000_000L, Long.MIN_VALUE));
  }

  @Test
  void theRepeatWaitsForTheInterval() {
    assertFalse(TileEntityLaneControlController.isRefreshDue(1000L, 1000L));
    assertFalse(TileEntityLaneControlController.isRefreshDue(1000L + INTERVAL - 1L, 1000L));
    assertTrue(TileEntityLaneControlController.isRefreshDue(1000L + INTERVAL, 1000L));
  }

  @Test
  void aClockThatWentBackwardsIsDue() {
    // Otherwise a world whose time was set back would not repeat until it caught up again.
    assertTrue(TileEntityLaneControlController.isRefreshDue(10L, 1000L));
  }
}
