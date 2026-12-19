package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * A lane control controller that follows a signal controller's running pattern in place of its
 * own clock, so the overhead aspects change when the junction's signals do.
 */
class LaneControlControllerFollowTest {

  private static final int OFF = TileEntityLaneControlController.MANUAL_OFF;
  private static final int UNKNOWN = TileEntityLaneControlController.FOLLOW_UNKNOWN;

  @Test
  void theClockChoosesWhenNothingIsFollowed() {
    for (int clock = 0; clock < 4; clock++) {
      assertEquals(clock, TileEntityLaneControlController.resolveSlot(OFF, false, UNKNOWN, clock));
      // A stale reading with nothing followed means nothing.
      assertEquals(clock, TileEntityLaneControlController.resolveSlot(OFF, false, 2, clock));
    }
  }

  @Test
  void aFollowedJunctionOutranksTheClock() {
    for (int pattern = 0; pattern < 4; pattern++) {
      assertEquals(pattern, TileEntityLaneControlController.resolveSlot(OFF, true, pattern, 3));
      assertEquals(pattern, TileEntityLaneControlController.resolveSlot(OFF, true, pattern, 0));
    }
  }

  @Test
  void aHoldByHandOutranksAFollowedJunction() {
    assertEquals(1, TileEntityLaneControlController.resolveSlot(1, true, 3, 0));
    assertEquals(0, TileEntityLaneControlController.resolveSlot(0, true, 3, 2));
  }

  @Test
  void aJunctionThatRunsNoPatternLeavesTheClockInCharge() {
    assertEquals(2, TileEntityLaneControlController.resolveSlot(OFF, true, UNKNOWN, 2));
    assertEquals(2, TileEntityLaneControlController.resolveSlot(OFF, true, 9, 2));
  }

  @Test
  void aControllerThatFollowsNothingSavesAsItAlwaysDid() {
    NBTTagCompound saved = new TileEntityLaneControlController().writeNBT(new NBTTagCompound());
    assertFalse(saved.hasKey("fol"));
    assertFalse(saved.hasKey("fsl"));
    TileEntityLaneControlController loaded = new TileEntityLaneControlController();
    loaded.readNBT(saved);
    assertNull(loaded.getFollowedController());
    assertEquals(UNKNOWN, loaded.getFollowedSlot());
  }

  @Test
  void theFollowedJunctionAndItsLastPatternSurviveASave() {
    BlockPos junction = new BlockPos(-1204, 71, 388);
    NBTTagCompound saved = new NBTTagCompound();
    saved.setLong("fol", junction.toLong());
    saved.setInteger("fsl", 2);
    TileEntityLaneControlController loaded = new TileEntityLaneControlController();
    loaded.readNBT(saved);
    assertEquals(junction, loaded.getFollowedController());
    assertEquals(2, loaded.getFollowedSlot());

    NBTTagCompound again = loaded.writeNBT(new NBTTagCompound());
    assertEquals(junction.toLong(), again.getLong("fol"));
    assertEquals(2, again.getInteger("fsl"));

    // Following another junction forgets what the first one said.
    loaded.setFollowedController(new BlockPos(5, 64, 5));
    assertEquals(UNKNOWN, loaded.getFollowedSlot());
    assertFalse(loaded.writeNBT(new NBTTagCompound()).hasKey("fsl"));
    loaded.setFollowedController(null);
    assertTrue(loaded.getFollowedController() == null);
    assertFalse(loaded.writeNBT(new NBTTagCompound()).hasKey("fol"));
  }

  @Test
  void aSavedPatternWithNoJunctionIsDropped() {
    NBTTagCompound saved = new NBTTagCompound();
    saved.setInteger("fsl", 1);
    TileEntityLaneControlController loaded = new TileEntityLaneControlController();
    loaded.readNBT(saved);
    assertEquals(UNKNOWN, loaded.getFollowedSlot());
  }
}
