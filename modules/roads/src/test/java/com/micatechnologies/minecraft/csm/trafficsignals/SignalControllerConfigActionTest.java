package com.micatechnologies.minecraft.csm.trafficsignals;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The controller settings a click steps through. */
class SignalControllerConfigActionTest {

  /** A controller whose resets do nothing. */
  private static final class IdleController extends TileEntityTrafficSignalController {

    @Override
    public void onTick() {
      // Nothing to run without a world
    }
  }

  @Test
  void theNumbersOnTheWireStayPut() {
    assertEquals(20, SignalControllerConfigAction.values().length);
    assertEquals(0, SignalControllerConfigAction.SWITCH_MODE.ordinal());
    assertEquals(9, SignalControllerConfigAction.CYCLE_LPI_TIME.ordinal());
    assertEquals(15, SignalControllerConfigAction.CLEAR_FAULTS.ordinal());
    assertEquals(19, SignalControllerConfigAction.CYCLE_GREEN_FLASH_TIME.ordinal());
  }

  @Test
  void aTimeStepsThroughItsValuesAndRound() {
    IdleController te = new IdleController();
    te.setYellowTime(100);
    assertEquals("6s", SignalControllerConfigAction.CYCLE_YELLOW_TIME.step(te, 0));
    assertEquals(120, te.getYellowTime());
    SignalControllerConfigAction.CYCLE_YELLOW_TIME.step(te, 0);
    assertEquals(40, te.getYellowTime());
  }

  @Test
  void aTypedTimeGoesToTheGivenPlace() {
    IdleController te = new IdleController();
    te.setYellowTime(85);
    SignalControllerConfigAction.CYCLE_YELLOW_TIME.step(te, 0);
    assertEquals(40, te.getYellowTime());
    te.setYellowTime(85);
    SignalControllerConfigAction.CYCLE_YELLOW_TIME.step(te, 1);
    assertEquals(60, te.getYellowTime());
  }

  @Test
  void zeroReadsAsWhatItMeans() {
    IdleController te = new IdleController();
    te.setLeadPedestrianIntervalTime(0);
    te.setRedAmberTime(0);
    te.setAllRedTime(0);
    assertEquals("0s (Disabled)", SignalControllerConfigAction.CYCLE_LPI_TIME.getValue(te));
    assertEquals("Off", SignalControllerConfigAction.CYCLE_RED_AMBER_TIME.getValue(te));
    assertEquals("0s", SignalControllerConfigAction.CYCLE_ALL_RED_TIME.getValue(te));
  }

  @Test
  void aSwitchTurnsOver() {
    IdleController te = new IdleController();
    te.setNightlyFallbackToFlashMode(false);
    assertEquals("Off", SignalControllerConfigAction.TOGGLE_NIGHTLY_FLASH.getValue(te));
    assertEquals("true", SignalControllerConfigAction.TOGGLE_NIGHTLY_FLASH.step(te, 0));
    assertEquals("On", SignalControllerConfigAction.TOGGLE_NIGHTLY_FLASH.getValue(te));
  }
}
