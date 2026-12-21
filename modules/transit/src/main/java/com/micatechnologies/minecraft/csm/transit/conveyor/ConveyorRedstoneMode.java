package com.micatechnologies.minecraft.csm.transit.conveyor;

/**
 * What a redstone signal on a conveyor cell does to its line, cycled by sneak-clicking the cell
 * with an empty hand. A line runs forward unless one of its cells says otherwise: a powered
 * {@link #STOP} cell stops it; a line with any {@link #ENABLE} cell runs only while one of them is
 * powered; a powered {@link #REVERSE} cell runs it backwards.
 *
 * @since 2026.12
 */
public enum ConveyorRedstoneMode {
  STOP("stop"),
  ENABLE("enable"),
  REVERSE("reverse");

  /** Its lang key's last part, {@code csm.conveyor.mode.<key>}. */
  public final String key;

  ConveyorRedstoneMode(String key) {
    this.key = key;
  }

  public static ConveyorRedstoneMode of(int ordinal) {
    ConveyorRedstoneMode[] all = values();
    return ordinal >= 0 && ordinal < all.length ? all[ordinal] : STOP;
  }

  public ConveyorRedstoneMode next() {
    return values()[(ordinal() + 1) % values().length];
  }

  /**
   * A line's demand from its cells' modes and power.
   *
   * @param modes   each cell's mode
   * @param powered whether each cell is powered
   * @param estop   whether an emergency stop near the line is latched: it stops the line,
   *                whatever its cells ask
   *
   * @return how the line should move
   */
  public static ConveyorStartSequence.Motion demand(ConveyorRedstoneMode[] modes,
      boolean[] powered, boolean estop) {
    return estop ? ConveyorStartSequence.Motion.STOPPED : demand(modes, powered);
  }

  /** What a line's cells ask for, by their modes and power, without an emergency stop. */
  public static ConveyorStartSequence.Motion demand(ConveyorRedstoneMode[] modes,
      boolean[] powered) {
    boolean stop = false;
    boolean hasEnable = false;
    boolean enabled = false;
    boolean reverse = false;
    for (int i = 0; i < modes.length; i++) {
      switch (modes[i]) {
        case STOP:
          stop |= powered[i];
          break;
        case ENABLE:
          hasEnable = true;
          enabled |= powered[i];
          break;
        case REVERSE:
          reverse |= powered[i];
          break;
        default:
          break;
      }
    }
    if (stop || (hasEnable && !enabled)) {
      return ConveyorStartSequence.Motion.STOPPED;
    }
    return reverse ? ConveyorStartSequence.Motion.REVERSE : ConveyorStartSequence.Motion.FORWARD;
  }
}
