package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/**
 * A planned run, from {@link EscalatorPlanner#plan}: either the cells to build, or why the two
 * landings cannot carry one ({@link #error()}, a translation key with its arguments).
 *
 * @version 1.0
 * @since 2026.12
 */
public final class RunPlan {

  /** Balustrade bit: along the cell's left edge (w = 0). */
  public static final int LEFT = 1;
  /** Balustrade bit: along the cell's right edge (w = 16). */
  public static final int RIGHT = 2;

  /** One block of a run. */
  public static final class Cell {

    public final BlockPos pos;
    public final CellShape shape;
    /** 0 for the lane the landings were clicked in, 1 for the second lane. */
    public final int lane;
    /** Which edges carry a balustrade: {@link #LEFT}, {@link #RIGHT}, or both. */
    public final int sides;
    /** How far along the run, 0 at the first landing. */
    public final int along;

    Cell(BlockPos pos, CellShape shape, int lane, int sides, int along) {
      this.pos = pos;
      this.shape = shape;
      this.lane = lane;
      this.sides = sides;
      this.along = along;
    }

    @Override
    public String toString() {
      return shape + "@" + pos.getX() + "," + pos.getY() + "," + pos.getZ() + " lane " + lane;
    }
  }

  /** Why a run cannot be built: a translation key, its arguments and the place it is about. */
  public static final class Problem {

    public final String key;
    public final Object[] args;
    @Nullable
    public final BlockPos pos;

    Problem(String key, @Nullable BlockPos pos, Object... args) {
      this.key = key;
      this.pos = pos;
      this.args = args;
    }

    @Override
    public String toString() {
      return key + (pos == null ? "" : " at " + pos);
    }
  }

  private final Problem error;
  private final BlockPos low;
  private final BlockPos high;
  private final EnumFacing facing;
  private final EscalatorOptions options;
  private final int rise;
  private final int length;
  private final List<Cell> cells;
  private final List<BlockPos> headroom;

  private RunPlan(Problem error, BlockPos low, BlockPos high, EnumFacing facing,
      EscalatorOptions options, int rise, int length, List<Cell> cells, List<BlockPos> headroom) {
    this.error = error;
    this.low = low;
    this.high = high;
    this.facing = facing;
    this.options = options;
    this.rise = rise;
    this.length = length;
    this.cells = cells;
    this.headroom = headroom;
  }

  static RunPlan fail(String key, Object... args) {
    return new RunPlan(new Problem(key, null, args), null, null, null, null, 0, 0,
        Collections.emptyList(), Collections.emptyList());
  }

  static RunPlan of(BlockPos low, BlockPos high, EnumFacing facing, EscalatorOptions options,
      int rise, int length, List<Cell> cells, List<BlockPos> headroom) {
    return new RunPlan(null, low, high, facing, options, rise, length,
        Collections.unmodifiableList(cells), Collections.unmodifiableList(headroom));
  }

  public boolean ok() {
    return error == null;
  }

  @Nullable
  public Problem error() {
    return error;
  }

  /** The first landing (the lower, for a climbing run), in lane 0. */
  public BlockPos low() {
    return low;
  }

  /** The second landing, in lane 0. */
  public BlockPos high() {
    return high;
  }

  /** The way the run climbs (or, level, runs from the first landing to the second). */
  public EnumFacing facing() {
    return facing;
  }

  public EscalatorOptions options() {
    return options;
  }

  /** Blocks of rise between the landings. */
  public int rise() {
    return rise;
  }

  /** Blocks from one landing to the other, both counted. */
  public int length() {
    return length;
  }

  /** Every cell, lane 0 first, each lane from the first landing to the second. */
  public List<Cell> cells() {
    return cells;
  }

  /** The blocks above the cells that must stay clear for a rider's head. */
  public List<BlockPos> headroom() {
    return headroom;
  }
}
