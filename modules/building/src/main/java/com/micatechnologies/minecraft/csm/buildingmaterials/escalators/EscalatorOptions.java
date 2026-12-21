package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import java.util.Objects;
import javax.annotation.Nullable;

/**
 * What the Escalator Planner's screen picks for a run: its kind, width, which way it runs and
 * what redstone does to it, and its three finishes. Immutable; packed into one int for the build
 * packet and each cell's tile entity ({@link #pack}, {@link #unpack}).
 *
 * <p>The packed layout, low bit first: kind (2 bits), two lanes (1), second lane to the left (1),
 * runs down (1), redstone reverses (1), balustrade (2), step finish (2), trim (2). {@link #unpack}
 * refuses any value outside the enums, so a hostile packet cannot name a style that does not
 * exist.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public final class EscalatorOptions {

  /** What is built between the two landings. */
  public enum Kind {
    /** Moving stairs at the escalator slope ({@link EscalatorPlanner#ESCALATOR_RUN}). */
    ESCALATOR,
    /** A level moving walkway (a travelator): both landings at the same height. */
    WALKWAY,
    /** A moving walkway on a gentle ramp ({@link EscalatorPlanner#RAMP_RUN}). */
    RAMP;

    public String key() {
      return name().toLowerCase();
    }
  }

  /** The panels between the skirt and the handrail. */
  public enum Balustrade {
    GLASS, STEEL, PANELLED;

    public String key() {
      return name().toLowerCase();
    }
  }

  /** The finish of the moving steps or pallets. */
  public enum Finish {
    /** Grooved natural aluminium. */
    ALUMINIUM,
    /** Grooved aluminium with yellow demarcation at each step's edges. */
    SAFETY,
    /** Black powder-coated. */
    BLACK;

    public String key() {
      return name().toLowerCase();
    }
  }

  /** The colour of the handrails and comb plates. */
  public enum Trim {
    BLACK, RED, BLUE;

    public String key() {
      return name().toLowerCase();
    }
  }

  /** The default run: a one-person glass escalator going up, stopped by redstone. */
  public static final EscalatorOptions DEFAULT = new EscalatorOptions(Kind.ESCALATOR, false,
      false, false, false, Balustrade.GLASS, Finish.ALUMINIUM, Trim.BLACK);

  private static final int BITS_USED = 12;

  private final Kind kind;
  private final boolean twoLanes;
  private final boolean laneLeft;
  private final boolean runsDown;
  private final boolean redstoneReverses;
  private final Balustrade balustrade;
  private final Finish finish;
  private final Trim trim;

  public EscalatorOptions(Kind kind, boolean twoLanes, boolean laneLeft, boolean runsDown,
      boolean redstoneReverses, Balustrade balustrade, Finish finish, Trim trim) {
    this.kind = Objects.requireNonNull(kind);
    this.twoLanes = twoLanes;
    this.laneLeft = laneLeft;
    this.runsDown = runsDown;
    this.redstoneReverses = redstoneReverses;
    this.balustrade = Objects.requireNonNull(balustrade);
    this.finish = Objects.requireNonNull(finish);
    this.trim = Objects.requireNonNull(trim);
  }

  public Kind kind() {
    return kind;
  }

  /** Two people wide (two lanes of steps side by side), rather than one. */
  public boolean twoLanes() {
    return twoLanes;
  }

  /** The second lane is to the left of the first, looking from the first landing to the second. */
  public boolean laneLeft() {
    return laneLeft;
  }

  /** It runs down (toward the first landing clicked) rather than up. */
  public boolean runsDown() {
    return runsDown;
  }

  /** Redstone reverses it, rather than stopping it. */
  public boolean redstoneReverses() {
    return redstoneReverses;
  }

  public Balustrade balustrade() {
    return balustrade;
  }

  public Finish finish() {
    return finish;
  }

  public Trim trim() {
    return trim;
  }

  public EscalatorOptions withKind(Kind k) {
    return new EscalatorOptions(k, twoLanes, laneLeft, runsDown, redstoneReverses, balustrade,
        finish, trim);
  }

  public EscalatorOptions withTwoLanes(boolean v) {
    return new EscalatorOptions(kind, v, laneLeft, runsDown, redstoneReverses, balustrade,
        finish, trim);
  }

  public EscalatorOptions withLaneLeft(boolean v) {
    return new EscalatorOptions(kind, twoLanes, v, runsDown, redstoneReverses, balustrade,
        finish, trim);
  }

  public EscalatorOptions withRunsDown(boolean v) {
    return new EscalatorOptions(kind, twoLanes, laneLeft, v, redstoneReverses, balustrade,
        finish, trim);
  }

  public EscalatorOptions withRedstoneReverses(boolean v) {
    return new EscalatorOptions(kind, twoLanes, laneLeft, runsDown, v, balustrade, finish,
        trim);
  }

  public EscalatorOptions withBalustrade(Balustrade b) {
    return new EscalatorOptions(kind, twoLanes, laneLeft, runsDown, redstoneReverses, b, finish,
        trim);
  }

  public EscalatorOptions withFinish(Finish f) {
    return new EscalatorOptions(kind, twoLanes, laneLeft, runsDown, redstoneReverses, balustrade,
        f, trim);
  }

  public EscalatorOptions withTrim(Trim t) {
    return new EscalatorOptions(kind, twoLanes, laneLeft, runsDown, redstoneReverses, balustrade,
        finish, t);
  }

  /** The options packed into the low {@value #BITS_USED} bits of an int. */
  public int pack() {
    return kind.ordinal()
        | (twoLanes ? 1 : 0) << 2
        | (laneLeft ? 1 : 0) << 3
        | (runsDown ? 1 : 0) << 4
        | (redstoneReverses ? 1 : 0) << 5
        | balustrade.ordinal() << 6
        | finish.ordinal() << 8
        | trim.ordinal() << 10;
  }

  /**
   * Reads packed options, or {@code null} if the value has bits set past the layout or names an
   * enum value that does not exist (read off the wire, so never trusted).
   */
  @Nullable
  public static EscalatorOptions unpack(int packed) {
    if ((packed & ~((1 << BITS_USED) - 1)) != 0) {
      return null;
    }
    Kind k = pick(Kind.values(), packed & 3);
    Balustrade b = pick(Balustrade.values(), packed >> 6 & 3);
    Finish f = pick(Finish.values(), packed >> 8 & 3);
    Trim t = pick(Trim.values(), packed >> 10 & 3);
    if (k == null || b == null || f == null || t == null) {
      return null;
    }
    return new EscalatorOptions(k, (packed >> 2 & 1) != 0, (packed >> 3 & 1) != 0,
        (packed >> 4 & 1) != 0, (packed >> 5 & 1) != 0, b, f, t);
  }

  @Nullable
  private static <T> T pick(T[] values, int i) {
    return i >= 0 && i < values.length ? values[i] : null;
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof EscalatorOptions && ((EscalatorOptions) o).pack() == pack();
  }

  @Override
  public int hashCode() {
    return pack();
  }

  @Override
  public String toString() {
    return "EscalatorOptions{" + kind + (twoLanes ? ", 2 lanes" + (laneLeft ? " left" : " right")
        : "") + (runsDown ? ", down" : ", up") + (redstoneReverses ? ", reverses" : ", stops")
        + ", " + balustrade + ", " + finish + ", " + trim + "}";
  }
}
