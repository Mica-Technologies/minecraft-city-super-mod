package com.micatechnologies.minecraft.csm.transit.conveyor;

/**
 * Moves one item one tick along the cell it is in. Pure: it reads cells through a
 * {@link ConveyorGrid} and changes only the {@link BeltItem}, so it runs the same on the server,
 * on the client (which predicts the same motion, so items glide between the server's position
 * updates) and in the tests.
 *
 * <p>An item is described in the cell's own frame: how far along it is toward the exit
 * ({@code along}, 0 at the entry edge, 1 at the exit edge) and how far off the middle line
 * ({@code lateral}, positive to the right). Each tick it goes {@link #SPEED} further along; a
 * one-wide belt also draws it toward the middle by up to the same amount, which is what turns an
 * item fed in from the side (a corner, a merge) onto the belt's line. At the exit edge it goes
 * into the next conveyor, into an inventory, waits, or falls off the end.</p>
 *
 * @since 2026.12
 */
public final class ConveyorMotion {

  /** How far an item goes a tick: a sixteenth of a block, 1.25 blocks a second. */
  public static final double SPEED = 1.0 / 16.0;

  /** Where along an item waits at a belt's end that it cannot leave. */
  public static final double HOLD_AT = 1.0 - SPEED / 2;
  /**
   * The most items that gather on one cell where the line is backed up: once this many are on it
   * the cell before holds its own, so the queue goes back along the line instead of growing
   * without end in one block.
   */
  public static final int MAX_ITEMS = 8;
  /** How long an item waits in a right-angle transfer's middle while the strips lift it. */
  public static final int TRANSFER_TICKS = 10;

  /**
   * The radius an item turns a corner on, about the cell's inner corner: the belt's middle line
   * through a turn, from the middle of the side it comes in at to the middle of the exit edge.
   */
  public static final double TURN_RADIUS = 0.5;

  /** How far past a cell's exit edge an item handed on is put, to be in the next cell. */
  static final double EDGE = 1.0E-4;

  /** How far short of a block in the way an item's box stops. */
  static final double END_GAP = 1.0E-3;

  /** How far above a belt's surface an item is still caught by it rather than left to fall. */
  public static final double CAPTURE_ABOVE = 0.3;

  /** How far below a belt's surface an item is left alone (it is under the belt). */
  public static final double CAPTURE_BELOW = 0.3;

  /** What a step did. */
  public enum Outcome {
    /** The item is not this cell's to move (falling onto it, or under it). */
    IGNORED,
    /** Moved along, possibly into the next cell. */
    MOVED,
    /** Kept where it is: the belt is stopped, or its end is blocked or full. */
    HELD,
    /** Off the end of the belt, into the open: the world side lets it fall from here. */
    DROPPED,
    /** All of it went into an inventory; the world side removes the item. */
    CONSUMED
  }

  private ConveyorMotion() {
  }

  /**
   * Whether a cell has hold of an item in it: on its surface, or near enough to be put there.
   *
   * @param fx  where the item is in the cell, 0 to 1 eastward
   * @param rel the same upward
   * @param fz  the same southward
   */
  static boolean carries(ConveyorCell cell, double fx, double rel, double fz) {
    if (cell.isLift()) {
      return true;
    }
    double surface = cell.surfaceAt(ConveyorDirs.valid(cell.exit) ? along(fx, fz, cell.exit) : 0);
    return rel <= surface + CAPTURE_ABOVE && rel >= surface - CAPTURE_BELOW;
  }

  /**
   * Which way an item that has left a belt's end still has to go: its middle is off the end, but
   * its back rests on the belt, and what little speed it left with friction soon takes. Without
   * help it stays there.
   *
   * @param cell the belt
   * @param dx   the item's middle, from the belt's cell's west side
   * @param rel  its height, from the cell's floor
   * @param dz   its middle, from the cell's north side
   * @param half half its width
   *
   * @return the direction, or {@link ConveyorDirs#NONE} when this belt is not what holds it
   */
  static int overhang(ConveyorCell cell, double dx, double rel, double dz, double half) {
    if (cell.stopped || cell.isLift() || rel < 0) {
      return ConveyorDirs.NONE;
    }
    for (int dir = 0; dir < 4; dir++) {
      // a routing belt lets items off to either side too; never out the way they came in
      if (cell.router == null ? dir != cell.exit : dir == ConveyorDirs.opposite(cell.exit)) {
        continue;
      }
      double past = along(dx, dz, dir) - 1;
      if (past >= 0 && past <= half && Math.abs(lateral(dx, dz, dir)) <= 0.5
          && Math.abs(rel - cell.surfaceAt(dir == cell.exit ? 1 : 0.5)) <= 0.2) {
        return dir;
      }
    }
    return ConveyorDirs.NONE;
  }

  /**
   * Steps an item in the cell at {@code (cx, cy, cz)}.
   *
   * @param it     the item
   * @param grid   the cells
   * @param cell   the cell's description
   * @param server whether this is the server, which alone routes and inserts
   *
   * @return what happened
   */
  public static Outcome step(BeltItem it, ConveyorGrid grid, int cx, int cy, int cz,
      ConveyorCell cell, boolean server) {
    int exit = cell.exit;
    if (cell.router != null) {
      exit = route(it, grid, cx, cy, cz, cell, server);
    }
    if (exit == ConveyorDirs.NONE) {
      return Outcome.HELD;
    }
    double fx = it.x - cx;
    double fz = it.z - cz;
    double rel = it.y - cy;
    double along = along(fx, fz, exit);
    double lateral = lateral(fx, fz, exit);
    if (cell.isLift()) {
      return lift(it, grid, cx, cy, cz, cell, exit, along, lateral, rel, server);
    }
    double surface = cell.surfaceAt(along);
    if (rel > surface + CAPTURE_ABOVE || rel < surface - CAPTURE_BELOW) {
      return Outcome.IGNORED;
    }
    if (cell.stopped) {
      place(it, cx, cy, cz, exit, along, lateral, cy + cell.rideAt(along, it.half));
      return Outcome.HELD;
    }
    if (cell.transfer && exit != cell.exit && it.dwell < TRANSFER_TICKS) {
      // a right-angle transfer: to the middle first, wait for the strips to lift it, then off
      // sideways (the steps below, once it has waited)
      double a = along(fx, fz, cell.exit);
      double l = lateral(fx, fz, cell.exit);
      if (Math.abs(a - 0.5) > 1e-9 || Math.abs(l) > 1e-9) {
        place(it, cx, cy, cz, cell.exit, towardValue(a, 0.5, SPEED), towardZero(l, SPEED),
            cy + surface);
        return Outcome.MOVED;
      }
      it.dwell++;
      it.dwellChanged = true;
      place(it, cx, cy, cz, cell.exit, 0.5, 0, cy + surface);
      return Outcome.HELD;
    }
    double next = along + SPEED;
    double nextLateral = cell.centring ? towardZero(lateral, SPEED) : lateral;
    if (cell.centring && onTurn(along, lateral)) {
      // a turn: round a quarter circle about the cell's inner corner at the belt's speed
      double side = Math.signum(lateral);
      double ra = 1 - along;
      double rl = 0.5 - Math.abs(lateral);
      double r = Math.sqrt(ra * ra + rl * rl);
      double theta = Math.atan2(rl, ra);
      double r2 = towardValue(r, TURN_RADIUS, SPEED / 2);
      double theta2 = Math.min(Math.PI / 2, theta + SPEED / Math.max(r, SPEED));
      next = theta2 >= Math.PI / 2 ? 1 : 1 - r2 * Math.cos(theta2);
      nextLateral = side * (0.5 - r2 * Math.sin(theta2));
    }
    double exitY = cy + cell.surfaceAt(1);
    if (next < 1 && !reachesBlock(it, grid, cx, cz, exit, next, exitY)) {
      place(it, cx, cy, cz, exit, next, nextLateral, cy + cell.rideAt(next, it.half));
      return Outcome.MOVED;
    }
    return leave(it, grid, cx, cy, cz, cell, exit, along, next, nextLateral, exitY, server);
  }

  private static Outcome lift(BeltItem it, ConveyorGrid grid, int cx, int cy, int cz,
      ConveyorCell cell, int exit, double along, double lateral, double rel, boolean server) {
    double a = towardValue(along, 0.5, SPEED);
    double l = towardZero(lateral, SPEED);
    if (cell.stopped) {
      place(it, cx, cy, cz, exit, along, lateral, it.y);
      return Outcome.HELD;
    }
    boolean up = cell.kind == ConveyorCell.Kind.LIFT_UP;
    ConveyorCell beyond = grid.cellAt(cx, up ? cy + 1 : cy - 1, cz);
    boolean continues = beyond != null && beyond.kind == cell.kind;
    if (continues) {
      // down: to the middle of the shaft first, clear of the belt it came in from (a bag that
      // starts down while its box is still over that belt is pushed out of the shaft)
      boolean inside = Math.abs(a - 0.5) < 1e-9 && Math.abs(l) < 1e-9;
      double r = up ? rel + SPEED : inside ? rel - SPEED : rel;
      if ((r >= 1 || r < 0) && isFull(grid, cx, up ? cy + 1 : cy - 1, cz, beyond, false)) {
        place(it, cx, cy, cz, exit, a, l, it.y);
        return Outcome.HELD;
      }
      place(it, cx, cy, cz, exit, a, l, cy + r);
      return Outcome.MOVED;
    }
    // the last cell: up or down to belt height, then out forward
    if (Math.abs(rel - ConveyorCell.BELT) > 1e-9) {
      double r = up ? Math.min(ConveyorCell.BELT, rel + SPEED)
          : Math.max(ConveyorCell.BELT, rel - SPEED);
      if (up && rel > ConveyorCell.BELT) {
        r = ConveyorCell.BELT;
      }
      if (!up && rel < ConveyorCell.BELT) {
        r = ConveyorCell.BELT;
      }
      place(it, cx, cy, cz, exit, a, l, cy + r);
      return Outcome.MOVED;
    }
    double next = along + SPEED;
    if (next < 1 && !reachesBlock(it, grid, cx, cz, exit, next, cy + ConveyorCell.BELT)) {
      place(it, cx, cy, cz, exit, next, l, cy + ConveyorCell.BELT);
      return Outcome.MOVED;
    }
    return leave(it, grid, cx, cy, cz, cell, exit, along, next, l, cy + ConveyorCell.BELT,
        server);
  }

  /** At the exit edge: on into the next conveyor, into an inventory, wait, or off the end. */
  private static Outcome leave(BeltItem it, ConveyorGrid grid, int cx, int cy, int cz,
      ConveyorCell cell, int exit, double along, double next, double lateral, double exitY,
      boolean server) {
    double holdAt = Math.min(Math.max(along, 0), HOLD_AT);
    // short of a block in the way by the item's own reach, so its box never enters the block's
    double blockedAt = Math.min(holdAt, 1 - it.half - END_GAP);
    int nx = cx + ConveyorDirs.dx(exit);
    int nz = cz + ConveyorDirs.dz(exit);
    int ny0 = (int) Math.floor(exitY + 1e-9);
    int ny = nextLevel(grid, nx, nz, exitY);
    ConveyorCell nextCell = grid.cellAt(nx, ny, nz);
    if (cell.holds) {
      boolean against = nextCell == null
          && grid.beyond(nx, ny0, nz, exit, exitY - ny0) != ConveyorGrid.Beyond.OPEN;
      hold(it, cx, cy, cz, cell, exit, against ? blockedAt : holdAt, lateral);
      return Outcome.HELD;
    }
    if (nextCell != null) {
      if (nextCell.router == null && !nextCell.isLift()
          && nextCell.exit == ConveyorDirs.opposite(exit)) {
        // two belts running into each other: wait
        hold(it, cx, cy, cz, cell, exit, holdAt, lateral);
        return Outcome.HELD;
      }
      if (isFull(grid, nx, ny, nz, nextCell, nextCell.carousel && !cell.carousel)) {
        hold(it, cx, cy, cz, cell, exit, holdAt, lateral);
        return Outcome.HELD;
      }
      // strictly past the edge: going west or north, along 1 is x or z exactly on the block
      // line, which floor() still counts as this cell
      place(it, cx, cy, cz, exit, Math.max(next, 1 + EDGE), lateral, exitY);
      // on the next cell's surface where it now is: a slope's is not quite where this one
      // ended, and an item below a slope's surface has its box in the slope's steps
      double onto = nextCell.isLift() || !ConveyorDirs.valid(nextCell.exit) ? exitY - ny
          : nextCell.rideAt(along(it.x - nx, it.z - nz, nextCell.exit), it.half);
      it.y = ny + Math.min(Math.max(onto, 0), 0.9999);
      if (it.routeCell != BeltItem.NO_ROUTE) {
        it.routeCell = BeltItem.NO_ROUTE;
        it.routeExit = ConveyorDirs.NONE;
        it.routeChanged = true;
      }
      if (it.dwell != 0) {
        it.dwell = 0;
        it.dwellChanged = true;
      }
      return Outcome.MOVED;
    }
    ConveyorGrid.Beyond what = grid.beyond(nx, ny0, nz, exit, exitY - ny0);
    if (what == ConveyorGrid.Beyond.INVENTORY) {
      if (server && it.count > 0) {
        int took = grid.insert(nx, ny0, nz, ConveyorDirs.opposite(exit), it, it.count);
        it.count -= Math.max(0, Math.min(took, it.count));
        if (it.count <= 0) {
          return Outcome.CONSUMED;
        }
      }
      hold(it, cx, cy, cz, cell, exit, blockedAt, lateral);
      return Outcome.HELD;
    }
    if (what == ConveyorGrid.Beyond.SOLID) {
      hold(it, cx, cy, cz, cell, exit, blockedAt, lateral);
      return Outcome.HELD;
    }
    place(it, cx, cy, cz, exit, Math.max(next, 1 + EDGE), lateral, exitY);
    if (it.dwell != 0) {
      it.dwell = 0;
      it.dwellChanged = true;
    }
    return Outcome.DROPPED;
  }

  /**
   * Whether a cell can take no more items: {@link #MAX_ITEMS} are on it and it is stopped or
   * backed up. Items merely passing through never fill it, however thick they come, so a loop
   * keeps going; but one {@code joining} a carousel waits for a gap, as nothing ever leaves it
   * by itself.
   */
  static boolean isFull(ConveyorGrid grid, int x, int y, int z, ConveyorCell cell,
      boolean joining) {
    return grid.items(x, y, z) >= MAX_ITEMS
        && (cell.stopped || joining || !cell.carousel && grid.backedUp(x, y, z));
  }

  /** Keeps an item at {@code along} on the cell, riding its surface there. */
  private static void hold(BeltItem it, int cx, int cy, int cz, ConveyorCell cell, int exit,
      double along, double lateral) {
    place(it, cx, cy, cz, exit, along, lateral, cy + cell.rideAt(along, it.half));
  }

  /**
   * Whether an item on a centring cell is going round a turn: off the middle line, in the half
   * toward the exit, and no further from the turn's inner corner (the middle of the side it is
   * on, at the exit edge) than the turn's radius. An item fed in from the side enters on that
   * circle, half way along; one further out (fed in early by a merge, or a hair off the middle
   * of a straight run) is drawn to the middle line instead.
   */
  static boolean onTurn(double along, double lateral) {
    if (Math.abs(lateral) < 1e-9 || along < 0.5 - 1e-9 || along > 1) {
      return false;
    }
    double ra = 1 - along;
    double rl = 0.5 - Math.abs(lateral);
    return ra * ra + rl * rl <= (TURN_RADIUS + 1e-6) * (TURN_RADIUS + 1e-6);
  }

  /** The level of the conveyor an item leaving at {@code exitY} goes on to, if there is one. */
  private static int nextLevel(ConveyorGrid grid, int nx, int nz, double exitY) {
    int ny0 = (int) Math.floor(exitY + 1e-9);
    if (grid.cellAt(nx, ny0, nz) == null && exitY - ny0 < 1e-6
        && grid.cellAt(nx, ny0 - 1, nz) != null) {
      // a surface ending exactly on a block line belongs to the cell below as much as above
      return ny0 - 1;
    }
    return ny0;
  }

  /**
   * Whether an item going on to {@code next} would reach its box into a block at the end of the
   * belt (an inventory, a wall): no conveyor follows, the way out is not open, and its front
   * would be past the end. The belt's end then deals with it where it is, so it goes into the
   * inventory, or waits, with its box still clear of the block's.
   */
  private static boolean reachesBlock(BeltItem it, ConveyorGrid grid, int cx, int cz, int exit,
      double next, double exitY) {
    if (next + it.half <= 1 - END_GAP) {
      return false;
    }
    int nx = cx + ConveyorDirs.dx(exit);
    int nz = cz + ConveyorDirs.dz(exit);
    if (grid.cellAt(nx, nextLevel(grid, nx, nz, exitY), nz) != null) {
      return false;
    }
    int ny0 = (int) Math.floor(exitY + 1e-9);
    return grid.beyond(nx, ny0, nz, exit, exitY - ny0) != ConveyorGrid.Beyond.OPEN;
  }

  /** The exit a routing cell gives an item: the one it chose on entry, or a new choice. */
  private static int route(BeltItem it, ConveyorGrid grid, int cx, int cy, int cz,
      ConveyorCell cell, boolean server) {
    long here = BeltItem.pack(cx, cy, cz);
    if (it.routeCell == here && ConveyorDirs.valid(it.routeExit)) {
      return it.routeExit;
    }
    if (!server) {
      return cell.exit;   // the server's choice arrives by packet; straight on until then
    }
    if (cell.exit == ConveyorDirs.NONE) {
      return ConveyorDirs.NONE;
    }
    int chosen = cell.router.route(it.key, cell.exit,
        dir -> leadsSomewhere(grid, cx, cy, cz, dir));
    it.routeCell = here;
    it.routeExit = chosen;
    it.routeChanged = true;
    return chosen;
  }

  /** Whether an exit leads to a conveyor (level, or a block up or down) or an inventory. */
  static boolean leadsSomewhere(ConveyorGrid grid, int cx, int cy, int cz, int dir) {
    int nx = cx + ConveyorDirs.dx(dir);
    int nz = cz + ConveyorDirs.dz(dir);
    for (int dy = 0; dy >= -1; dy--) {
      ConveyorCell c = grid.cellAt(nx, cy + dy, nz);
      if (c != null && (c.router != null || c.isLift() || c.exit != ConveyorDirs.opposite(dir))) {
        return true;
      }
    }
    return grid.beyond(nx, cy, nz, dir, ConveyorCell.BELT) == ConveyorGrid.Beyond.INVENTORY;
  }

  static double along(double fx, double fz, int dir) {
    return 0.5 + (fx - 0.5) * ConveyorDirs.dx(dir) + (fz - 0.5) * ConveyorDirs.dz(dir);
  }

  static double lateral(double fx, double fz, int dir) {
    int r = ConveyorDirs.right(dir);
    return (fx - 0.5) * ConveyorDirs.dx(r) + (fz - 0.5) * ConveyorDirs.dz(r);
  }

  private static void place(BeltItem it, int cx, int cy, int cz, int dir, double along,
      double lateral, double y) {
    int r = ConveyorDirs.right(dir);
    it.x = cx + 0.5 + (along - 0.5) * ConveyorDirs.dx(dir) + lateral * ConveyorDirs.dx(r);
    it.z = cz + 0.5 + (along - 0.5) * ConveyorDirs.dz(dir) + lateral * ConveyorDirs.dz(r);
    it.y = y;
  }

  private static double towardZero(double v, double by) {
    return towardValue(v, 0, by);
  }

  private static double towardValue(double v, double target, double by) {
    if (Math.abs(v - target) <= by) {
      return target;
    }
    return v > target ? v - by : v + by;
  }
}
