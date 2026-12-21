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

  /** The carousel's plates (7.6 sixteenths, the existing carousel's skirt top). */
  public static final double CAROUSEL = 7.6 / 16.0;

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

  public ConveyorCell(Kind kind, int exit, double base, double rise, boolean stopped,
      boolean centring, boolean holds, boolean carriesLiving, @Nullable ConveyorRouter router) {
    this(kind, exit, base, rise, stopped, centring, holds, carriesLiving, router, false);
  }

  public ConveyorCell(Kind kind, int exit, double base, double rise, boolean stopped,
      boolean centring, boolean holds, boolean carriesLiving, @Nullable ConveyorRouter router,
      boolean transfer) {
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

  /** The surface's height at {@code along} (0 where items enter, 1 where they leave). */
  public double surfaceAt(double along) {
    if (kind != Kind.FLAT) {
      return BELT;
    }
    return base + rise * Math.max(0, Math.min(1, along));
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
