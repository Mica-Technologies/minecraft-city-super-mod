package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerMode;
import net.minecraft.entity.player.EntityPlayerMP;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Server-side handler for signal controller set-value packets. Validates the tile entity
 * and applies the requested parameter value directly, rather than cycling through presets.
 * Gated to op/creative senders within reach, matching the block's own GUI gate.
 */
public class SignalControllerSetValuePacketHandler
    extends SignalControllerPacketHandler<SignalControllerSetValuePacket> {

  private static final Logger LOGGER =
      LogManager.getLogger(SignalControllerSetValuePacketHandler.class);

  @Override
  protected void apply(EntityPlayerMP player, TileEntityTrafficSignalController controller,
      SignalControllerSetValuePacket packet) {
    if (applyValue(controller, packet.getParamKey(), packet.getTickValue())) {
      // Force sync to client so the GUI sees updated values
      controller.syncServerToClient(player.world);
    }
  }

  /**
   * Applies one setting, ignoring a value outside the range that setting allows.
   *
   * @return false if there is no setting of that name
   */
  static boolean applyValue(TileEntityTrafficSignalController controller, String paramKey,
      long tickValue) {
    switch (paramKey) {
      case "mode":
        int modeOrdinal = (int) tickValue;
        TrafficSignalControllerMode[] modes = TrafficSignalControllerMode.values();
        if (modeOrdinal >= 0 && modeOrdinal < modes.length) {
          controller.setModeByOrdinal(modeOrdinal);
        }
        break;
      case "yellowTime":
        if (tickValue >= 20 && tickValue <= 200) {
          controller.setYellowTime(tickValue);
        }
        break;
      case "allRedTime":
        if (tickValue >= 0 && tickValue <= 200) {
          controller.setAllRedTime(tickValue);
        }
        break;
      case "minGreenTime":
        if (tickValue >= 60 && tickValue <= 600) {
          controller.setMinGreenTime(tickValue);
        }
        break;
      case "maxGreenTime":
        if (tickValue >= 400 && tickValue <= 2400) {
          controller.setMaxGreenTime(tickValue);
        }
        break;
      case "minGreenSecondary":
        if (tickValue >= 60 && tickValue <= 600) {
          controller.setMinGreenTimeSecondary(tickValue);
        }
        break;
      case "maxGreenSecondary":
        if (tickValue >= 400 && tickValue <= 2400) {
          controller.setMaxGreenTimeSecondary(tickValue);
        }
        break;
      // Open values rather than a fixed band: the setters clamp to the controller's own
      // floor/ceiling and keep min at or below max, so anything non-negative can be forwarded
      // and will come back corrected on the sync below.
      case "minRequestableService":
        if (tickValue >= 0) {
          controller.setMinRequestableServiceTime(tickValue);
        }
        break;
      case "maxRequestableService":
        if (tickValue >= 0) {
          controller.setMaxRequestableServiceTime(tickValue);
        }
        break;
      case "flashDontWalk":
        if (tickValue >= 60 && tickValue <= 800) {
          controller.setFlashDontWalkTime(tickValue);
        }
        break;
      case "pedSignal":
        if (tickValue >= 60 && tickValue <= 600) {
          controller.setDedicatedPedSignalTime(tickValue);
        }
        break;
      case "lpi":
        if (tickValue >= 0 && tickValue <= 200) {
          controller.setLeadPedestrianIntervalTime(tickValue);
        }
        break;
      case "redAmber":
        // 0 turns red+amber off; up to 3 s, beyond any country's practice
        if (tickValue >= 0 && tickValue <= 60) {
          controller.setRedAmberTime(tickValue);
        }
        break;
      case "greenFlash":
        // 0 turns the green flash off; up to 5 s, taken out of the end of each green
        if (tickValue >= 0 && tickValue <= 100) {
          controller.setGreenFlashTime(tickValue);
        }
        break;
      case "nightlyFlash":
        controller.setNightlyFallbackToFlashMode(tickValue != 0);
        break;
      case "powerLossFlash":
        controller.setPowerLossFallbackToFlashMode(tickValue != 0);
        break;
      case "overlapPed":
        controller.setOverlapPedestrianSignals(tickValue != 0);
        break;
      case "allRedFlash":
        controller.setAllRedFlash(tickValue != 0);
        break;
      case "rampMeterNight":
        controller.setRampMeterNightMode((int) Math.floorMod(tickValue, 3L));
        break;
      case "clearCircuit":
        controller.clearCircuit((int) tickValue);
        break;
      default:
        LOGGER.debug(
            "[CSM] SignalControllerSetValuePacketHandler: unrecognized param key '" + paramKey
                + "'");
        return false;
    }
    return true;
  }
}
