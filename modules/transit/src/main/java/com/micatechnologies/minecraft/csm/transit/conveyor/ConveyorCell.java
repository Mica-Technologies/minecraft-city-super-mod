package com.micatechnologies.minecraft.csm.transit.conveyor;

import javax.annotation.Nullable;

/**
 * What the transport needs to know about one conveyor cell, already resolved for its state: which
 * way items leave it ({@link #exit}, turned round when the line runs in reverse), its surface's
 * height along that way, whether it is stopped, and its router if it routes. Built by the world
 * side from a block ({@link IConveyorBlock#describe}) and by hand in the tests; immutable, so a
 * cell's description can be shared.
 *
 * <p>Heights are in blocks above the cell's floor. A flat belt's surface is at {@link #BELT}
 * (half a block, a real baggage belt's knee height); an incline rises half a block a cell, so
 * every surface stays inside its own cell, which is what lets the cell an item is in be the one
 * that moves it.</p>
 *
 * @since 2026.12
 */
public final class ConveyorCell {

  /** A flat belt's surface: half a block. */
  public static final double BELT = 0.5;

  /** The highest an item rides in a cell, a hair under the cell above. */
  static final double TOP = 1 - 1.0E-4;

  /**
   * What rides a carousel rides level with the belt feeding it, a hair over its plates
   * ({@link #CAROUSEL_TOP}): let down onto them it would still be half over the higher belt, and
   * inside its collision box.
   */
  public static final double CAROUSEL = BELT;

  /** The top of a carousel's collision box, its skirt's. */
  public static final double CAROUSEL_TOP = 7.6 / 16.0;

  /** The ways a cell carries an item. */
  public enum Kind {
    /** Flat, or sloping when {@link #rise} is not zero: carried along {@link #exit}. */
    FLAT,
    /** A lift going up: carried up the cell's middle, out along {@link #exit} at the top cell. */
    LIFT_UP,
    /** A lift going down: carried down, out along {@link #exit} at the bottom cell. */
    LIFT_DOWN
  }

  public final Kind kind;
  /** Which way items leave, {@link ConveyorDirs}; {@link ConveyorDirs#NONE} holds them. */
  public final int exit;
  /** The surface's height where an item enters (along {@link #exit}, at 0). */
  public final double base;
  /** How much the surface rises from entry to exit: 0.5, -0.5 on inclines, else 0. */
  public final double rise;
  public final boolean stopped;
  /** Whether items are drawn to the middle of the belt (a one-wide belt) or keep their lane. */
  public final boolean centring;
  /** An end stop: items wait at its end rather than leave it. */
  public final boolean holds;
  /** Whether players and mobs standing on it are carried too. */
  public final boolean carriesLiving;
  @Nullable
  public final ConveyorRouter router;
  /** A right-angle transfer: an item routed off to a side stops in the middle first. */
  public final boolean transfer;
  /**
   * A slope: whether the slope goes on past the cell's entry edge (it is the second piece of
   * its pair) and past its exit edge (the first), rather than meeting a level belt there.
   */
  public final boolean slopeBefore;
  public final boolean slopeAfter;
  /** A carousel's piece: items circulate on it, and one already on it is never refused. */
  public final boolean carousel;

  public ConveyorCell(Kind kind, int exit, double base, double rise, boolean stopped,
      boolean centring, boolean holds, boolean carriesLiving, @Nullable ConveyorRouter router) {
    this(kind, exit, base, rise, stopped, centring, holds, carriesLiving, router, false);
  }

  public ConveyorCell(Kind kind, int exit, double base, double rise, boolean stopped,
      boolean centring, boolean holds, boolean carriesLiving, @Nullable ConveyorRouter router,
      boolean transfer) {
    this(kind, exit, base, rise, stopped, centring, holds, carriesLiving, router, transfer, false,
        false);
  }

  public ConveyorCell(Kind kind, int exit, double base, double rise, boolean stopped,
      boolean centring, boolean holds, boolean carriesLiving, @Nullable ConveyorRouter router,
      boolean transfer, boolean slopeBefore, boolean slopeAfter) {
    this(kind, exit, base, rise, stopped, centring, holds, carriesLiving, router, transfer,
        slopeBefore, slopeAfter, false);
  }

  private ConveyorCell(Kind kind, int exit, double base, double rise, boolean stopped,
      boolean centring, boolean holds, boolean carriesLiving, @Nullable ConveyorRouter router,
      boolean transfer, boolean slopeBefore, boolean slopeAfter, boolean carousel) {
    this.carousel = carousel;
    this.slopeBefore = slopeBefore;
    this.slopeAfter = slopeAfter;
    this.transfer = transfer;
    this.kind = kind;
    this.exit = exit;
    this.base = base;
    this.rise = rise;
    this.stopped = stopped;
    this.centring = centring;
    this.holds = holds;
    this.carriesLiving = carriesLiving;
    this.router = router;
  }

  /** A flat one-wide belt carrying items toward {@code exit}. */
  public static ConveyorCell belt(int exit, boolean stopped) {
    return new ConveyorCell(Kind.FLAT, exit, BELT, 0, stopped, true, false, true, null);
  }

  /**
   * A carousel's piece. It draws items to the middle of its plates as a belt does, and so round
   * its corners: left where they came on, at the outer edge, the first corner would put them at
   * the inner one, half over the island.
   */
  public static ConveyorCell carousel(int exit, boolean stopped) {
    return new ConveyorCell(Kind.FLAT, exit, CAROUSEL, 0, stopped, true, false, false, null,
        false, false, false, true);
  }

  /** The surface's height at {@code along} (0 where items enter, 1 where they leave). */
  public double surfaceAt(double along) {
    if (kind != Kind.FLAT) {
      return BELT;
    }
    return base + rise * Math.max(0, Math.min(1, along));
  }

  /**
   * The height an item {@code half} wide rides at, its middle at {@code along}: the highest the
   * surface is anywhere under its box. An entity's box is level, so on a slope it rests on the
   * slope's high side, and over the top of a slope on the level belt beyond: riding any lower
   * puts its box inside that belt's, and vanilla then pushes it out through the floor (see
   * {@link ConveyorCollision}). Under the box past the cell's edges the surface goes on as the
   * slope or the level belt it meets there.
   */
  public double rideAt(double along, double half) {
    if (kind != Kind.FLAT) {
      return BELT;
    }
    if (rise == 0) {
      return base;
    }
    double lo = slopeBefore ? -1 : 0;
    double hi = slopeAfter ? 2 : 1;
    double back = base + rise * Math.max(lo, Math.min(hi, along - half));
    double front = base + rise * Math.max(lo, Math.min(hi, along + half));
    // never past the top of the cell: the cell an item's feet are in is the one that moves it
    return Math.min(Math.max(back, front), TOP);
  }

  public boolean isLift() {
    return kind != Kind.FLAT;
  }

  /** The same cell with another exit, for a router's choice. */
  public ConveyorCell withExit(int newExit) {
    return new ConveyorCell(kind, newExit, base, rise, stopped, centring, holds, carriesLiving,
        router);
  }
}
