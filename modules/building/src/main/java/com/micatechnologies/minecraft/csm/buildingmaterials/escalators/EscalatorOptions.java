package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import java.util.Locale;
import java.util.Objects;
import javax.annotation.Nullable;

/**
 * What the Escalator Planner's screen picks for a run: its kind, width, which way it runs and
 * what redstone does to it, its slope and speed, and its three finishes. Immutable; packed into
 * one int for the build packet and each cell's tile entity ({@link #pack}, {@link #unpack}).
 *
 * <p>The packed layout, low bit first: kind (2 bits), two lanes (1), second lane to the left (1),
 * runs down (1), redstone reverses (1), balustrade (2), step finish (2), trim (2), steep 1:1
 * escalator (1), speed (2). A run built before the slope and speed existed has those three bits
 * clear, which reads as the 1 in 2 slope at normal speed, so it keeps its layout and pace.
 * {@link #unpack} refuses any value outside the enums and any combination the planner does not
 * offer (a steep walkway, an express escalator), so a hostile packet cannot name a run that does
 * not exist.</p>
 *
 * @version 1.1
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
      return name().toLowerCase(Locale.ROOT);
    }

    /** Whether this is a moving walkway (level or inclined), which may run at express speed. */
    public boolean walkway() {
      return this != ESCALATOR;
    }
  }

  /**
   * How fast a run carries its riders. The ordinals are the packed values, so {@link #NORMAL} is
   * 0 and an older run with no speed stored reads as normal; {@link #ORDER} is the screen's.
   */
  public enum Speed {
    /** 0.5 m/s, a real escalator's usual speed. */
    NORMAL(0.025, ""),
    /** 0.4 m/s. */
    SLOW(0.02, "_slow"),
    /** 0.65 m/s, a real moving walk's usual speed. */
    FAST(0.0325, "_fast"),
    /** 0.9 m/s, an airport's express walkway: moving walkways only. */
    EXPRESS(0.045, "_express");

    /** The order the planner's screen cycles through. */
    public static final Speed[] ORDER = {SLOW, NORMAL, FAST, EXPRESS};

    private final double blocksPerTick;
    private final String suffix;

    Speed(double blocksPerTick, String suffix) {
      this.blocksPerTick = blocksPerTick;
      this.suffix = suffix;
    }

    /** The belt speed along the run, blocks a tick. */
    public double blocksPerTick() {
      return blocksPerTick;
    }

    /** The belt speed, metres a second. */
    public double metresPerSecond() {
      return blocksPerTick * 20;
    }

    /** The moving tread sprite's name suffix after {@code _moving}. */
    public String spriteSuffix() {
      return suffix;
    }

    public String key() {
      return name().toLowerCase(Locale.ROOT);
    }

    /** Whether a run of this kind may go this fast. */
    public boolean allowedFor(Kind kind) {
      return this != EXPRESS || kind.walkway();
    }
  }

  /** The panels between the skirt and the handrail. */
  public enum Balustrade {
    GLASS, STEEL, PANELLED;

    public String key() {
      return name().toLowerCase(Locale.ROOT);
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
      return name().toLowerCase(Locale.ROOT);
    }
  }

  /** The colour of the handrails and comb plates. */
  public enum Trim {
    BLACK, RED, BLUE;

    public String key() {
      return name().toLowerCase(Locale.ROOT);
    }
  }

  /** The default run: a one-person glass escalator going up, stopped by redstone. */
  public static final EscalatorOptions DEFAULT = new EscalatorOptions(Kind.ESCALATOR, false,
      false, false, false, Balustrade.GLASS, Finish.ALUMINIUM, Trim.BLACK);

  private static final int BITS_USED = 15;

  private final Kind kind;
  private final boolean twoLanes;
  private final boolean laneLeft;
  private final boolean runsDown;
  private final boolean redstoneReverses;
  private final Balustrade balustrade;
  private final Finish finish;
  private final Trim trim;
  private final boolean steep;
  private final Speed speed;

  /** A run at the 1 in 2 slope and normal speed. */
  public EscalatorOptions(Kind kind, boolean twoLanes, boolean laneLeft, boolean runsDown,
      boolean redstoneReverses, Balustrade balustrade, Finish finish, Trim trim) {
    this(kind, twoLanes, laneLeft, runsDown, redstoneReverses, balustrade, finish, trim, false,
        Speed.NORMAL);
  }

  public EscalatorOptions(Kind kind, boolean twoLanes, boolean laneLeft, boolean runsDown,
      boolean redstoneReverses, Balustrade balustrade, Finish finish, Trim trim, boolean steep,
      Speed speed) {
    this.kind = Objects.requireNonNull(kind);
    this.twoLanes = twoLanes;
    this.laneLeft = laneLeft;
    this.runsDown = runsDown;
    this.redstoneReverses = redstoneReverses;
    this.balustrade = Objects.requireNonNull(balustrade);
    this.finish = Objects.requireNonNull(finish);
    this.trim = Objects.requireNonNull(trim);
    this.steep = steep;
    this.speed = Objects.requireNonNull(speed);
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

  /**
   * Whether the escalator climbs 1 in 1 ({@link EscalatorPlanner#STEEP_RUN}) rather than 1 in 2.
   * Only an escalator is steep.
   */
  public boolean steep() {
    return steep;
  }

  public Speed speed() {
    return speed;
  }

  /** Whether this is a combination the planner offers: a steep escalator, express walkways. */
  public boolean valid() {
    return (!steep || kind == Kind.ESCALATOR) && speed.allowedFor(kind);
  }

  /**
   * These options made valid: a slope or speed the kind cannot have is dropped (a steep walkway
   * goes back to 1 in 2, an express escalator to fast). The screen applies it on every change of
   * kind, so cycling the type never leaves a choice that cannot be built.
   */
  public EscalatorOptions normalised() {
    if (valid()) {
      return this;
    }
    return new EscalatorOptions(kind, twoLanes, laneLeft, runsDown, redstoneReverses, balustrade,
        finish, trim, steep && kind == Kind.ESCALATOR,
        speed.allowedFor(kind) ? speed : Speed.FAST);
  }

  /**
   * Whether a run with these options has the same cells in the same places as one with
   * {@code o}: the same type, slope and lanes. What else differs can be changed on a built run.
   */
  public boolean sameLayout(EscalatorOptions o) {
    return kind == o.kind && steep == o.steep && twoLanes == o.twoLanes
        && laneLeft == o.laneLeft;
  }

  public EscalatorOptions withKind(Kind k) {
    return new EscalatorOptions(k, twoLanes, laneLeft, runsDown, redstoneReverses, balustrade,
        finish, trim, steep, speed);
  }

  public EscalatorOptions withTwoLanes(boolean v) {
    return new EscalatorOptions(kind, v, laneLeft, runsDown, redstoneReverses, balustrade,
        finish, trim, steep, speed);
  }

  public EscalatorOptions withLaneLeft(boolean v) {
    return new EscalatorOptions(kind, twoLanes, v, runsDown, redstoneReverses, balustrade,
        finish, trim, steep, speed);
  }

  public EscalatorOptions withRunsDown(boolean v) {
    return new EscalatorOptions(kind, twoLanes, laneLeft, v, redstoneReverses, balustrade,
        finish, trim, steep, speed);
  }

  public EscalatorOptions withRedstoneReverses(boolean v) {
    return new EscalatorOptions(kind, twoLanes, laneLeft, runsDown, v, balustrade, finish,
        trim, steep, speed);
  }

  public EscalatorOptions withBalustrade(Balustrade b) {
    return new EscalatorOptions(kind, twoLanes, laneLeft, runsDown, redstoneReverses, b, finish,
        trim, steep, speed);
  }

  public EscalatorOptions withFinish(Finish f) {
    return new EscalatorOptions(kind, twoLanes, laneLeft, runsDown, redstoneReverses, balustrade,
        f, trim, steep, speed);
  }

  public EscalatorOptions withTrim(Trim t) {
    return new EscalatorOptions(kind, twoLanes, laneLeft, runsDown, redstoneReverses, balustrade,
        finish, t, steep, speed);
  }

  public EscalatorOptions withSteep(boolean v) {
    return new EscalatorOptions(kind, twoLanes, laneLeft, runsDown, redstoneReverses, balustrade,
        finish, trim, v, speed);
  }

  public EscalatorOptions withSpeed(Speed s) {
    return new EscalatorOptions(kind, twoLanes, laneLeft, runsDown, redstoneReverses, balustrade,
        finish, trim, steep, s);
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
        | trim.ordinal() << 10
        | (steep ? 1 : 0) << 12
        | speed.ordinal() << 13;
  }

  /**
   * Reads packed options, or {@code null} if the value has bits set past the layout, names an
   * enum value that does not exist, or is a combination the planner does not offer (read off the
   * wire, so never trusted).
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
    Speed s = pick(Speed.values(), packed >> 13 & 3);
    if (k == null || b == null || f == null || t == null || s == null) {
      return null;
    }
    EscalatorOptions o = new EscalatorOptions(k, (packed >> 2 & 1) != 0, (packed >> 3 & 1) != 0,
        (packed >> 4 & 1) != 0, (packed >> 5 & 1) != 0, b, f, t, (packed >> 12 & 1) != 0, s);
    return o.valid() ? o : null;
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
    return "EscalatorOptions{" + kind + (steep ? " 1:1" : "") + (twoLanes ? ", 2 lanes"
        + (laneLeft ? " left" : " right") : "") + (runsDown ? ", down" : ", up")
        + (redstoneReverses ? ", reverses" : ", stops") + ", " + speed + ", " + balustrade + ", "
        + finish + ", " + trim + "}";
  }
}
