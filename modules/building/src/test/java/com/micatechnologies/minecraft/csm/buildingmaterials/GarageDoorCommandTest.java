package com.micatechnologies.minecraft.csm.buildingmaterials;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.micatechnologies.minecraft.csm.buildingmaterials.BlockGarageDoor.Command;
import org.junit.jupiter.api.Test;

/**
 * Which way each command sends a garage door or a folding grille.
 */
class GarageDoorCommandTest {

  @Test
  void aDoorAtRestMovesOnlyToItsOtherEnd() {
    assertEquals(1, Command.TOGGLE.fromRest(false));
    assertEquals(-1, Command.TOGGLE.fromRest(true));
    assertEquals(1, Command.OPEN.fromRest(false));
    assertEquals(0, Command.OPEN.fromRest(true));
    assertEquals(0, Command.CLOSE.fromRest(false));
    assertEquals(-1, Command.CLOSE.fromRest(true));
    assertEquals(0, Command.STOP.fromRest(false));
    assertEquals(0, Command.STOP.fromRest(true));
  }

  @Test
  void aToggleStopsAMovingDoorAndReversesAStoppedOne() {
    assertEquals(0, Command.TOGGLE.whileMoving(1, 1));
    assertEquals(0, Command.TOGGLE.whileMoving(-1, -1));
    assertEquals(-1, Command.TOGGLE.whileMoving(0, 1));
    assertEquals(1, Command.TOGGLE.whileMoving(0, -1));
  }

  @Test
  void theOtherCommandsDoNotDependOnTheMove() {
    for (int dir = -1; dir <= 1; dir++) {
      assertEquals(1, Command.OPEN.whileMoving(dir, 1));
      assertEquals(-1, Command.CLOSE.whileMoving(dir, 1));
      assertEquals(0, Command.STOP.whileMoving(dir, 1));
    }
  }
}
