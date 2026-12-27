package com.micatechnologies.minecraft.csm.venues.av;

/**
 * A scoreboard with a game clock that a click or a redstone pulse starts and stops
 * ({@link AbstractBlockClockBoard}).
 *
 * @since 2026.12
 */
public abstract class AbstractClockBoardTile extends AbstractVenueBoardTile {

  /** Whether any of the board's cells had redstone power when last asked. */
  protected boolean powered;

  /** Whether any of the board's cells had redstone power when last asked. */
  public boolean isPowered() {
    return powered;
  }

  /** Starts a stopped clock or stops a running one; returns whether it runs now. */
  public abstract boolean toggleClock();

  /** The clock as the board shows it at a world time. */
  public abstract String clockText(long worldTime, float partial);

  /**
   * The board's redstone level, over all its cells: a rising edge starts or stops the clock.
   *
   * @param on whether any cell is powered
   */
  public void redstone(boolean on) {
    if (on && !powered) {
      powered = true;
      toggleClock();
    } else if (!on && powered) {
      powered = false;
      markDirty();
    }
  }
}
