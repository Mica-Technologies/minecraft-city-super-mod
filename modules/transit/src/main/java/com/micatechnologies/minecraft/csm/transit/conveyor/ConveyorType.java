package com.micatechnologies.minecraft.csm.transit.conveyor;

/**
 * Every kind of conveyor cell {@link BlockConveyor} can be. A block's type fixes how it carries
 * items ({@link #describe}), which cells it connects to in a line, and which actual-state sides
 * its model reads.
 *
 * <p>The inclines rise half a block a cell, in pairs: an {@code _A} piece from belt height
 * (0.5) to the top of its cell, then a {@code _B} piece one block up from its floor back to belt
 * height. The {@code _B} pieces are hidden blocks the incline item places by itself when the
 * piece behind it calls for one. A decline is the same two shapes turned round, items running
 * downhill: {@code DECLINE_A} (0.5 down to the floor) at the level it starts from, then
 * {@code DECLINE_B} a block lower (the top of its cell down to 0.5).</p>
 *
 * @since 2026.12
 */
public enum ConveyorType {
  /** A one-wide belt; a belt fed into its side turns it into a corner (actual state). */
  BELT(1, false),
  /** The belt with tall side guards. */
  BELT_GUARDED(1, false),
  /** The belt hung from the ceiling on rods. */
  BELT_OVERHEAD(1, false),
  /** A belt with a bumper at its end: items wait there. */
  END_STOP(1, false),
  /** A junction open on both sides as well as behind. */
  MERGE(1, false),
  /** A claim carousel feed head: a belt with a chute lip over the carousel ahead. */
  FEED(1, false),
  /** Items leave left, straight and right in turn. */
  SPLITTER(1, false),
  /** Items a filter matches leave by one side; the rest go straight on. */
  DIVERTER(1, false),
  /** An inline EDS / CT machine: a diverter in a housing, its matches to a suspect side. */
  SCREENING(1, false),
  INCLINE_A(1, true),
  INCLINE_B(1, true),
  DECLINE_A(1, true),
  DECLINE_B(1, true),
  /** A vertical lift: up the cell, out forward at the top. */
  LIFT_UP(1, false),
  /** A vertical drop: down the cell, out forward at the bottom. */
  LIFT_DOWN(1, false),
  /** One lane of a two-wide belt; side by side cells of it join (actual state). */
  WIDE_BELT(2, false),
  /** The inside cell of a two-wide belt's turn. */
  WIDE_INSIDE_CORNER(2, false),
  /** The outside cell of a two-wide belt's turn. */
  WIDE_OUTSIDE_CORNER(2, false),
  WIDE_INCLINE_A(2, true),
  WIDE_INCLINE_B(2, true),
  WIDE_DECLINE_A(2, true),
  WIDE_DECLINE_B(2, true),
  /** The drive drum at a belt's head (exit) end: a belt whose end wraps round a roller. */
  HEAD_ROLLER(1, false),
  /** The return drum at a belt's tail (entry) end. */
  TAIL_ROLLER(1, false),
  WIDE_HEAD_ROLLER(2, false),
  WIDE_TAIL_ROLLER(2, false),
  /** Unpowered rollers: items roll on along them always; no motor, so no line stops them. */
  GRAVITY_ROLLER(1, false),
  /** A drop chute: items slide down it a block at a time and out forward at the bottom. */
  CHUTE(1, false),
  /**
   * A zero-pressure accumulation zone: a belt that holds its item at its end while the cell
   * ahead is occupied ({@link ConveyorAccumulation}).
   */
  ACCUMULATION(1, false),
  /**
   * A swing-arm diverter: an arm swings out of its side housing across the belt and sweeps the
   * item off to the side; by its filter, or every item while it is powered.
   */
  SWING_DIVERTER(1, false),
  /** A pop-up wheel diverter: angled wheels rise through the belt and steer the item off. */
  POPUP_DIVERTER(1, false),
  /**
   * A right-angle transfer: an item to go off sideways is carried to the middle, stops, the
   * transfer strips rise under it ({@link ConveyorMotion#TRANSFER_TICKS}) and it leaves at a
   * right angle; by filter, or every item while it is powered. Others pass straight through.
   */
  TRANSFER(1, false),
  /** A bag tag printer over the belt: every item carried through gets its destination tag. */
  TAG_PRINTER(1, false),
  /** A bag tag reader: items whose destination tag it lists leave by its divert side. */
  TAG_READER(1, false);

  public final int width;
  public final boolean ramp;

  ConveyorType(int width, boolean ramp) {
    this.width = width;
    this.ramp = ramp;
  }

  public boolean isWide() {
    return width == 2;
  }

  public boolean isLift() {
    return this == LIFT_UP || this == LIFT_DOWN || this == CHUTE;
  }

  /** Whether it has no motor: it runs whatever its line does, and has no vote in it. */
  public boolean isUnpowered() {
    return this == GRAVITY_ROLLER || this == CHUTE;
  }

  public boolean isRouter() {
    return this == SPLITTER || this == DIVERTER || this == SCREENING || isGate()
        || this == TAG_READER;
  }

  /** The animated diverters, whose moving part a renderer draws while they fire. */
  public boolean isGate() {
    return this == SWING_DIVERTER || this == POPUP_DIVERTER || this == TRANSFER;
  }

  /** Whether its redstone is its own (it fires or holds), not a vote in its line's motion. */
  public boolean ownsRedstone() {
    return isGate() || this == TAG_READER || this == ACCUMULATION;
  }

  /** Whether it has a diverter's filter and divert side (and so the filter GUI). */
  public boolean hasFilter() {
    return this == DIVERTER || this == SCREENING || isGate();
  }

  /** Whether a plain belt of this type turns into a corner when fed from its side. */
  public boolean turnsCorners() {
    return this == BELT || this == BELT_GUARDED || this == BELT_OVERHEAD
        || this == WIDE_OUTSIDE_CORNER;
  }

  /** Ramps: the surface's height where an item going the ramp's way enters. */
  public double rampBase() {
    switch (this) {
      case INCLINE_A:
      case WIDE_INCLINE_A:
      case DECLINE_A:
      case WIDE_DECLINE_A:
        return 0.5;
      case INCLINE_B:
      case WIDE_INCLINE_B:
        return 0.0;
      case DECLINE_B:
      case WIDE_DECLINE_B:
        return 1.0;
      default:
        return ConveyorCell.BELT;
    }
  }

  /** Ramps: how much the surface rises across the cell, going the ramp's way. */
  public double rampRise() {
    switch (this) {
      case INCLINE_A:
      case INCLINE_B:
      case WIDE_INCLINE_A:
      case WIDE_INCLINE_B:
        return 0.5;
      case DECLINE_A:
      case DECLINE_B:
      case WIDE_DECLINE_A:
      case WIDE_DECLINE_B:
        return -0.5;
      default:
        return 0;
    }
  }

  /** Ramps: how many blocks up (1), level (0) or down (-1) the next cell is. */
  public int rampNextDy() {
    switch (this) {
      case INCLINE_A:
      case WIDE_INCLINE_A:
        return 1;
      case DECLINE_A:
      case WIDE_DECLINE_A:
        return -1;
      default:
        return 0;
    }
  }

  /** Ramps: whether this is the second piece of its pair. */
  public boolean isSecondPiece() {
    return this == INCLINE_B || this == DECLINE_B || this == WIDE_INCLINE_B
        || this == WIDE_DECLINE_B;
  }

  /** Ramps: the other piece of the pair. */
  public ConveyorType partner() {
    switch (this) {
      case INCLINE_A:
        return INCLINE_B;
      case INCLINE_B:
        return INCLINE_A;
      case DECLINE_A:
        return DECLINE_B;
      case DECLINE_B:
        return DECLINE_A;
      case WIDE_INCLINE_A:
        return WIDE_INCLINE_B;
      case WIDE_INCLINE_B:
        return WIDE_INCLINE_A;
      case WIDE_DECLINE_A:
        return WIDE_DECLINE_B;
      case WIDE_DECLINE_B:
        return WIDE_DECLINE_A;
      default:
        return this;
    }
  }

  /** Ramps: whether it climbs (items going its way rise). */
  public boolean climbs() {
    return rampRise() > 0;
  }

  /**
   * How a cell of this type carries items, for its facing and motion.
   *
   * @param facing   its facing (the way items go when it runs forward)
   * @param stopped  stopped
   * @param reversed running backwards
   * @param reverseExit where items go when it runs backwards (a corner's feed side), for flat
   *                 cells; ignored otherwise
   * @param router   its router, for routing types
   *
   * @return the description
   */
  public ConveyorCell describe(int facing, boolean stopped, boolean reversed, int reverseExit,
      ConveyorRouter router) {
    // a one-wide belt draws items to its middle; so do the turns of a wide one, whose items go
    // round on the same line as a one-wide turn's
    boolean centring = !isWide() || this == WIDE_INSIDE_CORNER || this == WIDE_OUTSIDE_CORNER;
    if (isUnpowered()) {
      stopped = false;
      reversed = false;
    }
    if (isLift()) {
      boolean up = this != CHUTE && (this == LIFT_UP) != reversed;
      int exit = reversed ? ConveyorDirs.opposite(facing) : facing;
      return new ConveyorCell(up ? ConveyorCell.Kind.LIFT_UP : ConveyorCell.Kind.LIFT_DOWN,
          exit, ConveyorCell.BELT, 0, stopped, true, false, false, null);
    }
    if (ramp) {
      double base = rampBase();
      double rise = rampRise();
      int exit = facing;
      // the first piece's slope goes on into the second, past its exit; the second's back past
      // its entry, into the first
      boolean before = isSecondPiece();
      boolean after = !before;
      if (reversed) {
        base = base + rise;
        rise = -rise;
        exit = ConveyorDirs.opposite(facing);
        boolean b = before;
        before = after;
        after = b;
      }
      return new ConveyorCell(ConveyorCell.Kind.FLAT, exit, base, rise, stopped, centring, false,
          true, null, false, before, after);
    }
    int exit = reversed ? reverseExit : facing;
    if (isRouter() && reversed) {
      router = null;   // a router run backwards simply carries items back the way they came
    }
    return new ConveyorCell(ConveyorCell.Kind.FLAT, exit, ConveyorCell.BELT, 0, stopped,
        centring, this == END_STOP && !reversed, true, isRouter() ? router : null,
        this == TRANSFER && !reversed);
  }
}
