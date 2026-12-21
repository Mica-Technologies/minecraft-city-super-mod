package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

/**
 * What one block of a run is. Everything is drawn and collided in the cell's own frame: {@code u}
 * runs along the run from the first (lower) landing toward the second, 0 to 16 px, {@code w}
 * across it from the left edge to the right looking that way, and {@code y} up from the block's
 * floor.
 *
 * <p>Every shape is described by its <b>nosing line</b> N(u), the line through the step nosings
 * (or the walking surface of a pallet): its height at u = 0 and at u = 16. The skirt, balustrade
 * and handrail follow it at fixed offsets, so neighbouring cells meet exactly.</p>
 *
 * <ul>
 *   <li>Landings and flat steps or pallets are full blocks, their surface at 16 (flush with the
 *   floor they replace).</li>
 *   <li>An escalator's incline climbs half a block a cell ({@link EscalatorPlanner#ESCALATOR_RUN}
 *   cells a block), so a cell is one of two phases, each holding two steps 8 px deep and 4 px
 *   high.</li>
 *   <li>An inclined walkway climbs a fifth of a block a cell ({@link EscalatorPlanner#RAMP_RUN}),
 *   so a cell is one of five phases of a smooth ramp.</li>
 * </ul>
 *
 * @version 1.0
 * @since 2026.12
 */
public enum CellShape {

  /** The first (lower) landing: a floor plate with the comb plate at its far edge. */
  LANDING_LOW(16, 16, false, false),
  /** The second (upper) landing: the comb plate at its near edge. */
  LANDING_HIGH(16, 16, false, false),
  /** A flat moving step or pallet, flush with the floor. */
  FLAT(16, 16, true, false),
  /** The lower half block of an escalator incline: treads at 4 and 8 px. */
  STEP_0(0, 8, true, true),
  /** The upper half block of an escalator incline: treads at 12 and 16 px. */
  STEP_1(8, 16, true, true),
  /** An inclined walkway's ramp, phase 0 of 5 (0 to 3.2 px). */
  RAMP_0(0, 3.2f, true, false),
  RAMP_1(3.2f, 6.4f, true, false),
  RAMP_2(6.4f, 9.6f, true, false),
  RAMP_3(9.6f, 12.8f, true, false),
  /** The last phase of a ramp, ending flush with the block's top. */
  RAMP_4(12.8f, 16, true, false);

  private static final CellShape[] VALUES = values();

  private final float nose0;
  private final float nose1;
  private final boolean moving;
  private final boolean stepped;

  CellShape(float nose0, float nose1, boolean moving, boolean stepped) {
    this.nose0 = nose0;
    this.nose1 = nose1;
    this.moving = moving;
    this.stepped = stepped;
  }

  /** The nosing line's height at u = 0, px. */
  public float nose0() {
    return nose0;
  }

  /** The nosing line's height at u = 16, px. */
  public float nose1() {
    return nose1;
  }

  /** The nosing line at {@code u} px along the cell. */
  public float nose(float u) {
    return nose0 + (nose1 - nose0) * u / 16f;
  }

  /** Whether the cell carries riders (everything but the two landings). */
  public boolean moving() {
    return moving;
  }

  /** Whether the surface is stepped (an escalator incline) rather than smooth. */
  public boolean stepped() {
    return stepped;
  }

  /** Whether the cell climbs: an incline step or a ramp. */
  public boolean sloped() {
    return nose1 != nose0;
  }

  /** Whether this is the last phase of its climb, ending at the block's top (its far end shows). */
  public boolean endsBlock() {
    return sloped() && nose1 == 16;
  }

  /** The escalator incline phase for the {@code k}th incline cell. */
  public static CellShape step(int k) {
    return (k & 1) == 0 ? STEP_0 : STEP_1;
  }

  /** The ramp phase for the {@code k}th ramp cell. */
  public static CellShape ramp(int k) {
    return VALUES[RAMP_0.ordinal() + Math.floorMod(k, EscalatorPlanner.RAMP_RUN)];
  }

  /** A shape by ordinal, or {@code FLAT} for one that does not exist (read from saved data). */
  public static CellShape byIndex(int i) {
    return i >= 0 && i < VALUES.length ? VALUES[i] : FLAT;
  }
}
