package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.math.AxisAlignedBB;
import org.junit.jupiter.api.Test;

/** What a mount kit and a signal cover remember about the heads beside them. */
class SignalHeadNeighboursTest {

  private static final AxisAlignedBB BOX = new AxisAlignedBB(0, 0, 0, 1, 2, 1);

  @Test
  void theBoxIsTrustedForASecond() {
    SignalHeadNeighbours heads = new SignalHeadNeighbours();
    assertNull(heads.getBox(1000L));
    heads.setBox(BOX, 1000L);
    assertSame(BOX, heads.getBox(1000L));
    assertSame(BOX, heads.getBox(1019L));
    assertNull(heads.getBox(1020L));
    assertNull(heads.getBox(999L), "a clock that went back is another world's");
  }

  @Test
  void aDroppedBoxIsWorkedOutAgain() {
    SignalHeadNeighbours heads = new SignalHeadNeighbours();
    heads.setBox(BOX, 1000L);
    heads.dropBox();
    assertNull(heads.getBox(1000L));
  }

  /** A head notifies its neighbours at every colour change, which changes nothing they draw. */
  @Test
  void clientsAreToldOnceForEachRealChange() {
    SignalHeadNeighbours heads = new SignalHeadNeighbours();
    assertTrue(heads.headsChanged(5));
    assertFalse(heads.headsChanged(5));
    assertTrue(heads.headsChanged(6));
    assertFalse(heads.headsChanged(6));
    assertTrue(heads.headsChanged(5));
  }
}
