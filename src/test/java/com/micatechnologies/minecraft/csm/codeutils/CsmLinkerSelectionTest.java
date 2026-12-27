package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** Linking tool selections are kept apart by player, tool and dimension. */
class CsmLinkerSelectionTest {

  private static final UUID ANN = new UUID(0, 1);
  private static final UUID BOB = new UUID(0, 2);

  @Test
  void eachPlayerHasTheirOwn() {
    CsmLinkerSelection tool = new CsmLinkerSelection();
    tool.put(ANN, 0, new BlockPos(1, 2, 3), 4);
    tool.put(BOB, 0, new BlockPos(5, 6, 7), 8);
    assertEquals(new BlockPos(1, 2, 3), tool.find(ANN, 0).pos);
    assertEquals(4, tool.find(ANN, 0).mode);
    assertEquals(new BlockPos(5, 6, 7), tool.find(BOB, 0).pos);
    assertNull(new CsmLinkerSelection().find(ANN, 0));
  }

  @Test
  void anotherDimensionIsRefusedAndTheSelectionKept() {
    CsmLinkerSelection tool = new CsmLinkerSelection();
    tool.put(ANN, 0, BlockPos.ORIGIN, 0);
    assertNull(tool.find(ANN, -1));
    assertNotNull(tool.find(ANN, 0));
  }

  @Test
  void aReusedMutablePositionDoesNotMoveIt() {
    CsmLinkerSelection tool = new CsmLinkerSelection();
    BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(1, 2, 3);
    tool.put(ANN, 0, pos, 0);
    pos.setPos(9, 9, 9);
    assertEquals(new BlockPos(1, 2, 3), tool.find(ANN, 0).pos);
  }

  @Test
  void logoutForgetsOnlyThatPlayer() {
    CsmLinkerSelection tool = new CsmLinkerSelection();
    tool.put(ANN, 0, BlockPos.ORIGIN, 0);
    tool.put(BOB, 0, BlockPos.ORIGIN, 0);
    CsmLifecycleHooks.runPlayerLoggedOut(ANN);
    assertNull(tool.find(ANN, 0));
    assertNotNull(tool.find(BOB, 0));
  }
}
