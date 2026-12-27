package com.micatechnologies.minecraft.csm.transit.conveyor;

import javax.annotation.Nullable;

/**
 * The start-up warning, as a line's state machine. A real baggage belt flashes its beacon and
 * sounds its buzzer for a few seconds before it moves; so a line with a warning device beside it
 * that is told to start (its stop signal goes, its enable signal comes, or it is told to run the
 * other way) stays stopped through the warning and starts when it ends. Stopping is never
 * delayed, and a stop during the warning cancels the start.
 *
 * <p>World-free: {@link ConveyorLines} evaluates a line's demand from its cells' redstone and
 * asks {@link #decide} what to do, keeping a {@link Pending} for each line that is warning.</p>
 *
 * @since 2026.12
 */
public final class ConveyorStartSequence {

  /** How a line is moving, or is told to move. */
  public enum Motion {
    STOPPED, FORWARD, REVERSE,
    /** Cells in different states: a line just joined from two, or one part not yet updated. */
    MIXED
  }

  /** A line waiting out its warning before it moves. */
  public static final class Pending {

    public final Motion target;
    public final long due;

    public Pending(Motion target, long due) {
      this.target = target;
      this.due = due;
    }
  }

  /** What to do with a line. */
  public static final class Action {

    /** The motion to give every cell now, or null to leave the cells as they are. */
    @Nullable
    public final Motion apply;
    /** The pending start the line has after this, or null for none. */
    @Nullable
    public final Pending pending;
    /** Whether a new warning starts now (the devices should flash and sound). */
    public final boolean warn;

    Action(@Nullable Motion apply, @Nullable Pending pending, boolean warn) {
      this.apply = apply;
      this.pending = pending;
      this.warn = warn;
    }
  }

  private ConveyorStartSequence() {
  }

  /**
   * Adds the pieces of a line that run one way only (a carousel) to how the rest of it moves:
   * running, they agree with a line running either way.
   *
   * @param rest    how the reversible cells move, or null if there are none
   * @param running whether any one-way piece runs
   * @param stopped whether any one-way piece is stopped
   *
   * @return how the whole line moves, or null if it has no cell that moves
   */
  @Nullable
  public static Motion withOneWay(@Nullable Motion rest, boolean running, boolean stopped) {
    if (running && stopped) {
      return Motion.MIXED;
    }
    if (running) {
      return rest == null ? Motion.FORWARD : rest == Motion.STOPPED ? Motion.MIXED : rest;
    }
    if (stopped) {
      return rest == null || rest == Motion.STOPPED ? Motion.STOPPED : Motion.MIXED;
    }
    return rest;
  }

  /**
   * Whether a line looked at only because part of it loaded must be left as it was saved: some of
   * it is still unloaded, perhaps the very lever that stops or reverses it, so its redstone may
   * not be taken to say go. Stopping needs no such care, nor does a start already warning.
   */
  public static boolean waitsForRest(boolean complete, Motion current, Motion demanded,
      @Nullable Pending pending) {
    return !complete && pending == null && demanded != Motion.STOPPED && demanded != current;
  }

  /**
   * Decides what a line does.
   *
   * @param current   how its cells are moving now
   * @param demanded  how its redstone says it should move ({@link Motion#MIXED} is not a demand)
   * @param pending   its pending start, if it is warning
   * @param warnTicks how long its devices warn before it starts; 0 for no warning
   * @param now       the world's time
   *
   * @return the action
   */
  public static Action decide(Motion current, Motion demanded, @Nullable Pending pending,
      int warnTicks, long now) {
    if (demanded == Motion.STOPPED || demanded == Motion.MIXED) {
      // stopping is never delayed, and cancels any start under way
      return new Action(current == Motion.STOPPED ? null : Motion.STOPPED, null, false);
    }
    if (pending != null && pending.target == demanded) {
      if (now >= pending.due) {
        return new Action(demanded, null, false);
      }
      // still warning: anything that started moving meanwhile (a cell just added) waits too
      return new Action(current == Motion.STOPPED ? null : Motion.STOPPED, pending, false);
    }
    if (current == demanded) {
      return new Action(null, null, false);
    }
    if (warnTicks <= 0) {
      return new Action(demanded, null, false);
    }
    // a start, or a change of direction: stop (if moving), warn, then go
    return new Action(current == Motion.STOPPED ? null : Motion.STOPPED,
        new Pending(demanded, now + warnTicks), true);
  }
}
