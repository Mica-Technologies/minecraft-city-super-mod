package com.micatechnologies.minecraft.csm.trafficsignals;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ObjLongConsumer;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

/**
 * The settings of a traffic signal controller that a click moves on to the next value, in the
 * signal controller configuration GUI and with the signal configuration tool.
 */
public enum SignalControllerConfigAction {
  SWITCH_MODE("Mode", new Setting(TileEntityTrafficSignalController::getModeName,
      (controller, unlisted) -> controller.switchMode())),
  CYCLE_YELLOW_TIME("Yellow Time", "yellow time",
      ticks("0s", TileEntityTrafficSignalController::getYellowTime,
          TileEntityTrafficSignalController::setYellowTime, 40, 60, 80, 100, 120)),
  CYCLE_ALL_RED_TIME("All Red Time", "all red time",
      ticks("0s", TileEntityTrafficSignalController::getAllRedTime,
          TileEntityTrafficSignalController::setAllRedTime, 0, 20, 40, 60, 80)),
  CYCLE_FLASH_DONT_WALK_TIME("Ped Clearance Time", "ped clearance time",
      ticks("0s", TileEntityTrafficSignalController::getFlashDontWalkTime,
          TileEntityTrafficSignalController::setFlashDontWalkTime, 140, 200, 300, 400, 600)),
  CYCLE_DEDICATED_PED_SIGNAL_TIME("Ped Signal Time", "ped signal time",
      ticks("0s", TileEntityTrafficSignalController::getDedicatedPedSignalTime,
          TileEntityTrafficSignalController::setDedicatedPedSignalTime, 140, 160, 200, 300, 400)),
  CYCLE_MIN_GREEN_TIME("Min Green Time", "min green time",
      ticks("0s", TileEntityTrafficSignalController::getMinGreenTime,
          TileEntityTrafficSignalController::setMinGreenTime, 100, 140, 200, 300, 400, 500)),
  CYCLE_MAX_GREEN_TIME("Max Green Time", "max green time",
      ticks("0s", TileEntityTrafficSignalController::getMaxGreenTime,
          TileEntityTrafficSignalController::setMaxGreenTime,
          600, 900, 1000, 1200, 1400, 1600, 1800)),
  CYCLE_MIN_GREEN_TIME_SECONDARY("Min Green (Secondary)", "min green time (secondary)",
      ticks("0s", TileEntityTrafficSignalController::getMinGreenTimeSecondary,
          TileEntityTrafficSignalController::setMinGreenTimeSecondary,
          100, 140, 200, 300, 400, 500)),
  CYCLE_MAX_GREEN_TIME_SECONDARY("Max Green (Secondary)", "max green time (secondary)",
      ticks("0s", TileEntityTrafficSignalController::getMaxGreenTimeSecondary,
          TileEntityTrafficSignalController::setMaxGreenTimeSecondary,
          600, 900, 1000, 1200, 1400, 1600, 1800)),
  CYCLE_LPI_TIME("Lead Ped Interval", "lead pedestrian interval",
      ticks("0s (Disabled)", TileEntityTrafficSignalController::getLeadPedestrianIntervalTime,
          TileEntityTrafficSignalController::setLeadPedestrianIntervalTime,
          0, 20, 40, 60, 100, 140)),
  TOGGLE_NIGHTLY_FLASH("Nightly Flash", "nightly flash setting",
      toggle(TileEntityTrafficSignalController::getNightlyFallbackToFlashMode,
          TileEntityTrafficSignalController::setNightlyFallbackToFlashMode)),
  TOGGLE_POWER_LOSS_FLASH("Power Loss Flash", "power loss flash setting",
      toggle(TileEntityTrafficSignalController::getPowerLossFallbackToFlashMode,
          TileEntityTrafficSignalController::setPowerLossFallbackToFlashMode)),
  TOGGLE_OVERLAP_PED_SIGNALS("Overlap Ped Signals", "overlap pedestrian signals setting",
      toggle(TileEntityTrafficSignalController::getOverlapPedestrianSignals,
          TileEntityTrafficSignalController::setOverlapPedestrianSignals)),
  TOGGLE_ALL_RED_FLASH("All Red Flash", "all red flash",
      toggle(TileEntityTrafficSignalController::getAllRedFlash,
          TileEntityTrafficSignalController::setAllRedFlash)),
  CYCLE_RAMP_METER_NIGHT_MODE("Ramp Meter Night", "ramp meter night mode",
      new Setting(TileEntityTrafficSignalController::getRampMeterNightModeName,
          (controller, unlisted) -> {
            controller.setRampMeterNightMode((controller.getRampMeterNightMode() + 1) % 3);
            return controller.getRampMeterNightModeName();
          })),
  CLEAR_FAULTS("Clear Faults", new Setting(
      controller -> controller.isInFaultState() ? "FAULT ACTIVE" : "No Faults",
      (controller, unlisted) -> {
        controller.clearFaultState();
        return "";
      })),

  // Appended, not inserted: the ordinal is what travels in SignalControllerConfigPacket, so
  // inserting above would silently remap every saved/queued action.
  CYCLE_MIN_REQUESTABLE_SERVICE_TIME("Min Req. Service",
      ticks("0s", TileEntityTrafficSignalController::getMinRequestableServiceTime,
          TileEntityTrafficSignalController::setMinRequestableServiceTime,
          200, 300, 400, 500, 600, 800)),
  CYCLE_MAX_REQUESTABLE_SERVICE_TIME("Max Req. Service",
      ticks("0s", TileEntityTrafficSignalController::getMaxRequestableServiceTime,
          TileEntityTrafficSignalController::setMaxRequestableServiceTime,
          1200, 1800, 2400, 3000, 3600, 4800)),
  // Red+amber before green: off (the default), then Germany's 1 s and the UK's 2 s. Whole
  // seconds, since NORMAL mode ticks once a second.
  CYCLE_RED_AMBER_TIME("Red+Amber",
      ticks("Off", TileEntityTrafficSignalController::getRedAmberTime,
          TileEntityTrafficSignalController::setRedAmberTime, 0, 20, 40)),
  CYCLE_GREEN_FLASH_TIME("Green Flash",
      ticks("Off", TileEntityTrafficSignalController::getGreenFlashTime,
          TileEntityTrafficSignalController::setGreenFlashTime, 0, 40, 60, 80));

  /** Moves a setting on, and gives the text the tool tells the player. */
  private interface Step {

    String step(TileEntityTrafficSignalController controller, int unlisted);
  }

  /** How a setting reads on its button, and what a click does to it. */
  private static final class Setting {

    final Function<TileEntityTrafficSignalController, String> shown;
    final Step step;

    Setting(Function<TileEntityTrafficSignalController, String> shown, Step step) {
      this.shown = shown;
      this.step = step;
    }
  }

  private final String label;
  private final String toolName;
  private final Setting setting;

  SignalControllerConfigAction(String label, Setting setting) {
    this(label, null, setting);
  }

  SignalControllerConfigAction(String label, String toolName, Setting setting) {
    this.label = label;
    this.toolName = toolName;
    this.setting = setting;
  }

  /** What the setting's button is called. */
  String getLabel() {
    return label;
  }

  /** What the tool's message calls the setting, or {@code null} if the tool cannot change it. */
  String getToolName() {
    return toolName;
  }

  /** The setting's present value, as its button shows it. */
  String getValue(TileEntityTrafficSignalController controller) {
    return setting.shown.apply(controller);
  }

  /**
   * Moves the setting on to its next value.
   *
   * @param controller the controller
   * @param unlisted   the place in the list of values to go to from a typed time that is not in it
   *
   * @return the new value, as the tool tells it to the player
   */
  String step(TileEntityTrafficSignalController controller, int unlisted) {
    return setting.step.step(controller, unlisted);
  }

  /** A time that steps through {@code options}, in ticks, shown in seconds. */
  private static Setting ticks(String zeroName,
      ToLongFunction<TileEntityTrafficSignalController> get,
      ObjLongConsumer<TileEntityTrafficSignalController> set, long... options) {
    return new Setting(controller -> ticksName(get.applyAsLong(controller), zeroName),
        (controller, unlisted) -> {
          long next = next(get.applyAsLong(controller), options, unlisted);
          set.accept(controller, next);
          return ticksName(next, zeroName);
        });
  }

  /** An on/off setting. */
  private static Setting toggle(Predicate<TileEntityTrafficSignalController> get,
      BiConsumer<TileEntityTrafficSignalController, Boolean> set) {
    return new Setting(controller -> get.test(controller) ? "On" : "Off",
        (controller, unlisted) -> {
          boolean next = !get.test(controller);
          set.accept(controller, next);
          return String.valueOf(next);
        });
  }

  private static String ticksName(long ticks, String zeroName) {
    return ticks == 0 ? zeroName : ticks / 20 + "s";
  }

  private static long next(long current, long[] options, int unlisted) {
    for (int i = 0; i < options.length; i++) {
      if (options[i] == current) {
        return options[(i + 1) % options.length];
      }
    }
    return options[unlisted];
  }
}
