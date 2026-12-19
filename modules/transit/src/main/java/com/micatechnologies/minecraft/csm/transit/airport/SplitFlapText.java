package com.micatechnologies.minecraft.csm.transit.airport;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What a split-flap board ({@link BlockSplitFlapBoard}) shows, as a grid of characters, one to a
 * flap, and how a flap turns from one character to the next. Nothing here touches the game, so
 * the same code lays a board out on the client and is checked by a plain test.
 *
 * <p>The flaps are one size whatever the board's, so a bigger board has more of them
 * ({@link #cols}, {@link #rows}). A flight board's first row is the column heads and each row after it a flight
 * from {@link FlightSchedule}; the columns it has room for are chosen by its width
 * ({@link #columns}). A gate board is a strip of one row: the next flight from one gate, its
 * city, and as much of its time and remark as the strip has room for. A board with rows of its
 * own shows them as written, a character a flap.</p>
 *
 * @since 2026.12
 */
public final class SplitFlapText {

  /** A flap's pitch across the board and down it, in sixteenths of a block. */
  public static final float PITCH_X = 2.2f;
  public static final float PITCH_Y = 3.5f;
  /** The housing left clear around the flaps, inside the frame, in sixteenths. */
  public static final float MARGIN = 1.0f;

  /** A board listing departures, arrivals, or the next flight from one gate. */
  public static final int DEPARTURES = 0;
  public static final int ARRIVALS = 1;
  public static final int GATE = 2;

  /**
   * The characters on a flap drum, in the order they turn past. A character that is not on the
   * drum is shown as it is and changes in one step.
   */
  public static final String FLAPS = " ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789:.-/";

  /** The most steps a flap takes to reach its character: a real drum turns faster than this. */
  public static final int MAX_STEPS = 10;
  /** Ticks a step takes. */
  public static final int STEP_TICKS = 2;
  /** Ticks each row starts after the one above it. */
  public static final int ROW_STAGGER = 2;

  /** The widths of the columns that have one: time, flight, gate, remarks. */
  private static final int TIME_W = 5;
  private static final int FLIGHT_W = 6;
  private static final int GATE_W = 4;
  private static final int REMARKS_W = 11;
  /** The city column is never narrower than this, and no wider than the longest city needs. */
  private static final int CITY_MIN = 8;
  private static final int CITY_MAX = 12;
  /** How many of the next flights a gate with none of its own picks from. */
  private static final int BORROWED = 6;

  private SplitFlapText() {
  }

  /**
   * Flaps across a board.
   *
   * @param width the board's width in blocks
   *
   * @return 6 for one block, 13 for two, 57 for eight
   */
  public static int cols(int width) {
    return Math.max(1, (int) ((16f * width - 2 * MARGIN) / PITCH_X + 1e-3f));
  }

  /**
   * Rows of flaps down a departures or arrivals board.
   *
   * @param height the board's height in blocks
   *
   * @return 4 for one block, 8 for two, 22 for five
   */
  public static int rows(int height) {
    return Math.max(1, (int) ((16f * height - 2 * MARGIN) / PITCH_Y + 1e-3f));
  }

  /**
   * Rows of flaps down a board of a kind: a gate board is a strip of one row.
   *
   * @param kind   {@link #DEPARTURES}, {@link #ARRIVALS} or {@link #GATE}
   * @param height the board's height in blocks
   *
   * @return the rows
   */
  public static int rows(int kind, int height) {
    return kind == GATE ? 1 : rows(height);
  }

  /**
   * Where a flight board's columns start, for a board {@code cols} flaps wide: time, flight,
   * city, the city's width, gate, remarks; -1 for a column the board has no room for. The city
   * is always there, and the time unless the board is one block wide; the gate comes next, then
   * the remarks, then the flight number, each only if the city keeps {@link #CITY_MIN} flaps.
   *
   * @param cols the board's width in flaps
   *
   * @return {time, flight, city, cityWidth, gate, remarks}
   */
  public static int[] columns(int cols) {
    if (cols < TIME_W + 1 + CITY_MIN) {
      return new int[]{-1, -1, 0, cols, -1, -1};
    }
    int fixed = TIME_W + 1;
    boolean gate = cols - fixed - (GATE_W + 1) >= CITY_MIN;
    if (gate) {
      fixed += GATE_W + 1;
    }
    boolean remarks = gate && cols - fixed - (REMARKS_W + 1) >= CITY_MIN;
    if (remarks) {
      fixed += REMARKS_W + 1;
    }
    boolean flight = remarks && cols - fixed - (FLIGHT_W + 1) >= CITY_MIN;
    if (flight) {
      fixed += FLIGHT_W + 1;
    }
    int city = Math.max(1, Math.min(CITY_MAX, cols - fixed));
    int x = TIME_W + 1;
    int flightX = -1;
    if (flight) {
      flightX = x;
      x += FLIGHT_W + 1;
    }
    int cityX = x;
    x += city + 1;
    int gateX = -1;
    if (gate) {
      gateX = x;
      x += GATE_W + 1;
    }
    int remarksX = remarks ? x : -1;
    return new int[]{0, flightX, cityX, city, gateX, remarksX};
  }

  /**
   * The grid a board shows.
   *
   * @param kind   {@link #DEPARTURES}, {@link #ARRIVALS} or {@link #GATE}
   * @param custom the board's own rows, or null or empty to show the schedule
   * @param gate   a gate board's gate, as {@link FlightSchedule#gateValue}
   * @param now    the minute, as {@link FlightSchedule#minuteOf}
   * @param cols   the board's width in flaps
   * @param rows   the board's height in flaps
   *
   * @return {@code rows} rows of {@code cols} characters
   */
  public static char[][] grid(int kind, List<String> custom, int gate, long now, int cols,
      int rows) {
    char[][] grid = new char[rows][cols];
    for (char[] row : grid) {
      Arrays.fill(row, ' ');
    }
    if (custom != null && !custom.isEmpty()) {
      for (int r = 0; r < rows && r < custom.size(); r++) {
        put(grid[r], 0, cols, custom.get(r));
      }
      return grid;
    }
    if (kind == GATE) {
      gateBoard(grid, gate, now, cols, rows);
      return grid;
    }
    boolean arrivals = kind == ARRIVALS;
    int[] c = columns(cols);
    int first = 0;
    if (rows > 1) {
      put(grid[0], c[0], TIME_W, "TIME");
      put(grid[0], c[1], FLIGHT_W, "FLIGHT");
      put(grid[0], c[2], c[3], arrivals ? "FROM" : c[3] >= 11 ? "DESTINATION" : "TO");
      // (a one-block board has no room for a time, and its head is the city's alone)
      put(grid[0], c[4], GATE_W, "GATE");
      put(grid[0], c[5], REMARKS_W, "REMARKS");
      first = 1;
    }
    long[] slots = new long[rows - first];
    int n = FlightSchedule.list(arrivals, now, 0, slots);
    for (int i = 0; i < n; i++) {
      char[] row = grid[first + i];
      long slot = slots[i];
      put(row, c[0], TIME_W, FlightSchedule.clock(FlightSchedule.scheduled(slot, arrivals)));
      put(row, c[1], FLIGHT_W, FlightSchedule.flight(slot, arrivals));
      put(row, c[2], c[3], FlightSchedule.city(slot, arrivals));
      put(row, c[4], GATE_W,
          FlightSchedule.gateName(FlightSchedule.gateValue(slot, arrivals)));
      put(row, c[5], REMARKS_W, FlightSchedule.status(slot, arrivals, now).getText());
    }
    return grid;
  }

  /**
   * A gate board's one row: the next flight from the gate that has not left (or a borrowed
   * one, when the day has none from that gate), its city, and its time and remark where the
   * strip is wide enough for them whole (four blocks for the time, six for the remark). The
   * gate itself is not on it: the board is at the gate.
   */
  private static void gateBoard(char[][] grid, int gate, long now, int cols, int rows) {
    long[] slots = new long[FlightSchedule.SLOTS_PER_DAY];
    int n = FlightSchedule.list(false, now, 0, slots);
    long slot = Long.MIN_VALUE;
    for (int i = 0; i < n; i++) {
      FlightSchedule.Status status = FlightSchedule.status(slots[i], false, now);
      if (FlightSchedule.gateValue(slots[i], false) == gate
          && status != FlightSchedule.Status.DEPARTED
          && status != FlightSchedule.Status.CANCELLED) {
        slot = slots[i];
        break;
      }
    }
    if (slot == Long.MIN_VALUE) {
      // No flight of its own today (there are more gates than flights): the gate borrows one
      // of the next few that have not left, the same one whoever looks, so no board is blank.
      int open = 0;
      for (int i = 0; i < n && open < BORROWED; i++) {
        FlightSchedule.Status status = FlightSchedule.status(slots[i], false, now);
        if (status != FlightSchedule.Status.DEPARTED
            && status != FlightSchedule.Status.CANCELLED) {
          if (open == gate % BORROWED) {
            slot = slots[i];
          }
          open++;
        }
      }
    }
    if (slot == Long.MIN_VALUE) {
      put(grid[0], 0, cols, "GATE " + FlightSchedule.gateName(gate));
      return;
    }
    String flight = FlightSchedule.flight(slot, false);
    String city = FlightSchedule.city(slot, false);
    String time = FlightSchedule.clock(FlightSchedule.scheduled(slot, false));
    String remark = FlightSchedule.status(slot, false, now).getText();
    // the flight and city always; the time, then the remark, only whole and in their own
    // columns, so they do not jump about as the city's length changes
    put(grid[0], 0, cols, flight + " " + city);
    int x = FLIGHT_W + 1 + CITY_MAX + 1;
    if (x + TIME_W <= cols) {
      put(grid[0], x, TIME_W, time);
      x += TIME_W + 1;
      if (x + REMARKS_W <= cols) {
        put(grid[0], x, REMARKS_W, remark);
      }
    }
  }

  /** Writes text into a row from {@code x}, in capitals, cut to {@code width}. */
  private static void put(char[] row, int x, int width, String text) {
    if (x < 0 || text == null) {
      return;
    }
    String upper = text.toUpperCase(Locale.ROOT);
    for (int i = 0; i < upper.length() && i < width && x + i < row.length; i++) {
      char ch = upper.charAt(i);
      row[x + i] = ch < 32 || ch > 126 ? ' ' : ch;
    }
  }

  /**
   * How many steps a flap takes from one character to another: the way round the drum, capped at
   * {@link #MAX_STEPS}; one step where either is not on the drum; none where they are the same.
   *
   * @param from the character showing
   * @param to   the character wanted
   *
   * @return the steps, 0 or more
   */
  public static int steps(char from, char to) {
    if (from == to) {
      return 0;
    }
    int a = FLAPS.indexOf(from);
    int b = FLAPS.indexOf(to);
    if (a < 0 || b < 0) {
      return 1;
    }
    return Math.min(MAX_STEPS, Math.floorMod(b - a, FLAPS.length()));
  }

  /**
   * The character a turning flap shows.
   *
   * @param from the character it started from
   * @param to   the character it is turning to
   * @param step how many steps it has taken; negative before it starts
   *
   * @return {@code from} before it starts, {@code to} once it has arrived, and between them the
   *     drum's characters leading up to {@code to}
   */
  public static char flapAt(char from, char to, int step) {
    if (step < 0) {
      return from;
    }
    int steps = steps(from, to);
    if (step >= steps) {
      return to;
    }
    int b = FLAPS.indexOf(to);
    if (b < 0) {
      return from;
    }
    return FLAPS.charAt(Math.floorMod(b - (steps - step), FLAPS.length()));
  }

  /**
   * The step a flap is on.
   *
   * @param row   the flap's row: each row starts {@link #ROW_STAGGER} ticks after the one above
   * @param ticks ticks since the board began to change
   *
   * @return the step, negative before the row starts
   */
  public static int stepAt(int row, long ticks) {
    long since = ticks - (long) row * ROW_STAGGER;
    return since < 0 ? -1 : (int) Math.min(Integer.MAX_VALUE, since / STEP_TICKS);
  }

  /**
   * How long a change takes, from the first flap moving to the last one arriving.
   *
   * @param from what the board showed
   * @param to   what it is changing to; the same size
   *
   * @return the ticks, 0 when nothing changes
   */
  public static int duration(char[][] from, char[][] to) {
    int longest = 0;
    for (int r = 0; r < to.length && r < from.length; r++) {
      for (int c = 0; c < to[r].length && c < from[r].length; c++) {
        int steps = steps(from[r][c], to[r][c]);
        if (steps > 0) {
          longest = Math.max(longest, r * ROW_STAGGER + steps * STEP_TICKS);
        }
      }
    }
    return longest;
  }
}
