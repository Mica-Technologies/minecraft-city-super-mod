package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Kind;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/**
 * Lays out a run between two clicked landings, world-free: which blocks become which cells, and
 * which blocks above them must be clear. {@link #check} then asks a {@link Probe} about the world.
 * The same plan is made on the client (the planner screen's live status and preview), on the
 * server (the build) and again from any cell's tile entity (redstone, and taking the run down),
 * so it must depend on nothing but its arguments.
 *
 * <h3>The block grid</h3>
 * <p>A real escalator climbs at 30 degrees, one up for 1.73 along. On the block grid that is
 * either an irregular pattern of cells (4 up in 7 is 29.7 degrees, but needs seven different
 * shapes) or a clean ratio. The run here is <b>1 up in 2 along</b> (26.6 degrees,
 * {@link #ESCALATOR_RUN}): every incline cell is one of two shapes, each two steps 8 px deep and
 * 4 px high (a real step is 400 mm by 200 mm, so the steps are to scale and only the angle is
 * off). An inclined walkway climbs <b>1 in 5</b> (11.3 degrees, {@link #RAMP_RUN}), inside the
 * 12 degrees the standards allow a moving walk.</p>
 *
 * <p>An escalator may instead be <b>steep</b>, 1 up in 1 along ({@link #STEEP_RUN}, 45 degrees,
 * steeper than any real one but compact): every incline cell is {@link CellShape#STEEP}, four
 * steps 4 px deep and 4 px high.</p>
 *
 * <p>The landings are the two blocks clicked, which become the run's end plates flush with the
 * floor. Between them along the run come {@code flats} flat moving steps (at least
 * {@link #MIN_FLATS}, real escalators have two to four at each end), split between the two ends,
 * and the incline: {@code rise * run} cells, the first a block above the lower floor. So the
 * landings of an escalator rising H must be at least {@code 2H + 3} blocks apart, or
 * {@code H + 3} if it is steep, and at most {@link #MAX_ESCALATOR_FLATS} flats more.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public final class EscalatorPlanner {

  /** Escalator incline cells a block of rise (1 in 2). */
  public static final int ESCALATOR_RUN = 2;
  /** A steep escalator's incline cells a block of rise (1 in 1). */
  public static final int STEEP_RUN = 1;
  /** Inclined walkway cells a block of rise (1 in 5). */
  public static final int RAMP_RUN = 5;
  /** The highest escalator, blocks of rise. */
  public static final int MAX_ESCALATOR_RISE = 64;
  /** The fewest flat moving cells between the landings and the incline (both ends together). */
  public static final int MIN_FLATS = 2;
  /** The most flat steps an escalator may have (both ends together); past that, use a walkway. */
  public static final int MAX_ESCALATOR_FLATS = 32;
  /**
   * The longest run, blocks from landing to landing: what a server at the usual view distance of
   * 10 has loaded around a player at its middle, since a run is built and changed only whole.
   */
  public static final int MAX_LENGTH = 256;
  /** The highest inclined walkway, blocks of rise: what fits in the longest run. */
  public static final int MAX_RAMP_RISE = (MAX_LENGTH - 1 - MIN_FLATS) / RAMP_RUN;
  /** Blocks above every cell that a rider's head needs clear. */
  public static final int HEADROOM = 2;

  private static final String ERR = "csm.escalator.err.";
  /** The problem of a block the player may not change. */
  static final String PROTECTED = ERR + "protected";

  /** What a {@link Probe} finds at a block. */
  public enum Space {
    /** Air, or something a block may be placed over (grass, snow). */
    CLEAR,
    /** A plain full solid block: a floor a cell may replace (and put back when it goes). */
    FLOOR,
    /** Anything else: a block with a tile entity, a partial block, an unbreakable one. */
    BLOCKED,
    /** Not loaded: nothing is known, and a plan never loads it to find out. */
    UNLOADED
  }

  /** The world, as far as a plan needs it. */
  public interface Probe {

    Space space(BlockPos pos);

    /**
     * Whether the player may change this block, as far as the world itself says (spawn protection,
     * adventure mode). A claim is asked by the block place event as the run is built.
     */
    boolean mayEdit(BlockPos pos);
  }

  private EscalatorPlanner() {
  }

  /** The incline cells a block of rise for a run, 0 for a level walkway. */
  public static int runPerRise(EscalatorOptions options) {
    return options.kind() == Kind.ESCALATOR && options.steep() ? STEEP_RUN
        : runPerRise(options.kind());
  }

  /** The incline cells a block of rise for a kind of run at its usual slope. */
  public static int runPerRise(Kind kind) {
    switch (kind) {
      case ESCALATOR:
        return ESCALATOR_RUN;
      case RAMP:
        return RAMP_RUN;
      default:
        return 0;
    }
  }

  /** The fewest blocks from landing to landing a run of this kind and rise needs. */
  public static int minLength(Kind kind, int rise) {
    return minLength(EscalatorOptions.DEFAULT.withKind(kind), rise);
  }

  /** The most blocks from landing to landing a run of this kind and rise may have. */
  public static int maxLength(Kind kind, int rise) {
    return maxLength(EscalatorOptions.DEFAULT.withKind(kind), rise);
  }

  /** The fewest blocks from landing to landing a run with these options and rise needs. */
  public static int minLength(EscalatorOptions options, int rise) {
    return runPerRise(options) * rise + 1 + MIN_FLATS;
  }

  /** The most blocks from landing to landing a run with these options and rise may have. */
  public static int maxLength(EscalatorOptions options, int rise) {
    if (options.kind() == Kind.ESCALATOR) {
      return Math.min(MAX_LENGTH, runPerRise(options) * rise + 1 + MAX_ESCALATOR_FLATS);
    }
    return MAX_LENGTH;
  }

  /**
   * Plans a run between two clicked landings. An escalator or ramp may be clicked either way up
   * (the lower landing is always its first); a level walkway runs from {@code first} to
   * {@code second}.
   */
  public static RunPlan plan(BlockPos first, BlockPos second, EscalatorOptions options) {
    Kind kind = options.kind();
    BlockPos low = first;
    BlockPos high = second;
    int rise = second.getY() - first.getY();
    if (kind == Kind.WALKWAY) {
      if (rise != 0) {
        return RunPlan.fail(ERR + "level", Math.abs(rise));
      }
    } else {
      if (rise < 0) {
        low = second;
        high = first;
        rise = -rise;
      }
      if (rise == 0) {
        return RunPlan.fail(ERR + "norise");
      }
      int max = kind == Kind.ESCALATOR ? MAX_ESCALATOR_RISE : MAX_RAMP_RISE;
      if (rise > max) {
        return RunPlan.fail(ERR + "toohigh", max, rise);
      }
    }
    int dx = high.getX() - low.getX();
    int dz = high.getZ() - low.getZ();
    if (dx == 0 && dz == 0) {
      return RunPlan.fail(ERR + "same");
    }
    if (dx != 0 && dz != 0) {
      return RunPlan.fail(ERR + "inline", Math.min(Math.abs(dx), Math.abs(dz)));
    }
    EnumFacing facing = dx > 0 ? EnumFacing.EAST : dx < 0 ? EnumFacing.WEST
        : dz > 0 ? EnumFacing.SOUTH : EnumFacing.NORTH;
    int length = Math.abs(dx) + Math.abs(dz);
    int min = minLength(options, rise);
    int max = maxLength(options, rise);
    if (length < min) {
      return RunPlan.fail(ERR + "short", rise, min, max, length);
    }
    if (length > max) {
      return RunPlan.fail(ERR + "long", rise, min, max, length);
    }

    int lanes = options.twoLanes() ? 2 : 1;
    List<RunPlan.Cell> cells = new ArrayList<>(lanes * (length + 1));
    List<BlockPos> headroom = new ArrayList<>(lanes * (length + 1) * HEADROOM);
    for (int lane = 0; lane < lanes; lane++) {
      for (int i = 0; i <= length; i++) {
        RunPlan.Cell cell = cell(low, high, facing, options, length, lane, i);
        cells.add(cell);
        for (int h = 1; h <= HEADROOM; h++) {
          headroom.add(cell.pos.up(h));
        }
      }
    }
    return RunPlan.of(low, high, facing, options, rise, length, cells, headroom);
  }

  /** The cell {@code i} along a lane of a run, without laying out the rest of it. */
  private static RunPlan.Cell cell(BlockPos low, BlockPos high, EnumFacing facing,
      EscalatorOptions options, int length, int lane, int i) {
    int run = runPerRise(options);
    int incline = run * (high.getY() - low.getY());
    int flats = length - 1 - incline;
    int bottomFlats = flats - flats / 2;
    CellShape shape;
    int y;
    if (i == 0) {
      shape = CellShape.LANDING_LOW;
      y = low.getY();
    } else if (i == length) {
      shape = CellShape.LANDING_HIGH;
      y = high.getY();
    } else {
      int k = i - 1 - bottomFlats;
      if (k < 0) {
        shape = CellShape.FLAT;
        y = low.getY();
      } else if (k < incline) {
        shape = options.kind() != Kind.ESCALATOR ? CellShape.ramp(k)
            : run == STEEP_RUN ? CellShape.STEEP : CellShape.step(k);
        y = low.getY() + 1 + k / run;
      } else {
        shape = CellShape.FLAT;
        y = high.getY();
      }
    }
    BlockPos at = low.offset(facing, i).offset(across(facing, options), lane);
    return new RunPlan.Cell(new BlockPos(at.getX(), y, at.getZ()), shape, lane,
        sides(options.twoLanes() ? 2 : 1, lane, options.laneLeft()), i);
  }

  /** Which way the second lane lies from the first. */
  private static EnumFacing across(EnumFacing facing, EscalatorOptions options) {
    return options.laneLeft() ? facing.rotateYCCW() : facing.rotateY();
  }

  /** Whether a run between these landings has a cell at {@code pos}. */
  public static boolean contains(BlockPos low, BlockPos high, EscalatorOptions options,
      BlockPos pos) {
    // Any cell of a run has one beside it, since a run is at least three long.
    return !neighbours(low, high, options, pos).isEmpty();
  }

  /**
   * The cells next to the one at {@code pos} in a built run: before it, after it and in the other
   * lane. A run with a cell missing always has a cell that finds its neighbour gone, so looking at
   * these keeps the check of a run ({@link EscalatorRuns#verify}) the same small cost at any
   * length. Empty if {@code pos} is not in the run.
   */
  public static List<BlockPos> neighbours(BlockPos low, BlockPos high, EscalatorOptions options,
      BlockPos pos) {
    List<BlockPos> found = new ArrayList<>(3);
    int dx = high.getX() - low.getX();
    int dz = high.getZ() - low.getZ();
    if ((dx == 0) == (dz == 0)) {
      return found;
    }
    EnumFacing facing = dx > 0 ? EnumFacing.EAST : dx < 0 ? EnumFacing.WEST
        : dz > 0 ? EnumFacing.SOUTH : EnumFacing.NORTH;
    int length = Math.abs(dx) + Math.abs(dz);
    int along = (pos.getX() - low.getX()) * facing.getXOffset()
        + (pos.getZ() - low.getZ()) * facing.getZOffset();
    int lane = pos.getX() == low.getX() + facing.getXOffset() * along
        && pos.getZ() == low.getZ() + facing.getZOffset() * along ? 0 : 1;
    int lanes = options.twoLanes() ? 2 : 1;
    if (along < 0 || along > length || lane >= lanes
        || !cell(low, high, facing, options, length, lane, along).pos.equals(pos)) {
      return found;
    }
    if (along > 0) {
      found.add(cell(low, high, facing, options, length, lane, along - 1).pos);
    }
    if (along < length) {
      found.add(cell(low, high, facing, options, length, lane, along + 1).pos);
    }
    if (lanes == 2) {
      found.add(cell(low, high, facing, options, length, 1 - lane, along).pos);
    }
    return found;
  }

  /** The balustrade edges of a lane: both for one lane; the outer edge of each of two. */
  static int sides(int lanes, int lane, boolean laneLeft) {
    if (lanes == 1) {
      return RunPlan.LEFT | RunPlan.RIGHT;
    }
    // The second lane is to the right (or left) of the first: the first keeps the other edge.
    boolean firstLane = lane == 0;
    boolean left = laneLeft ? !firstLane : firstLane;
    return left ? RunPlan.LEFT : RunPlan.RIGHT;
  }

  /**
   * Checks a plan against the world: every landing a plain solid floor block, every other cell
   * clear or a plain block, every block above them clear, all of it loaded and editable. Returns
   * the first problem, or {@code null} if the run can be built.
   */
  @Nullable
  public static RunPlan.Problem check(RunPlan plan, Probe probe) {
    List<RunPlan.Problem> found = problems(plan, probe, 1);
    return found.isEmpty() ? null : found.get(0);
  }

  /** What {@link #check} finds wrong, up to {@code most} of them: a block at most once. */
  public static List<RunPlan.Problem> problems(RunPlan plan, Probe probe, int most) {
    List<RunPlan.Problem> found = new ArrayList<>();
    if (!plan.ok()) {
      found.add(plan.error());
      return found;
    }
    for (RunPlan.Cell cell : plan.cells()) {
      if (found.size() >= most) {
        return found;
      }
      Space space = probe.space(cell.pos);
      boolean landing = !cell.shape.moving();
      if (space == Space.UNLOADED) {
        found.add(new RunPlan.Problem(ERR + "unloaded", cell.pos, fmt(cell.pos)));
      } else if (!probe.mayEdit(cell.pos)) {
        found.add(new RunPlan.Problem(PROTECTED, cell.pos, fmt(cell.pos)));
      } else if (landing ? space != Space.FLOOR : space == Space.BLOCKED) {
        found.add(new RunPlan.Problem(ERR + (landing ? "landing" : "blocked"), cell.pos,
            fmt(cell.pos)));
      }
    }
    for (BlockPos pos : plan.headroom()) {
      if (found.size() >= most) {
        return found;
      }
      Space space = probe.space(pos);
      if (space != Space.CLEAR) {
        found.add(new RunPlan.Problem(ERR + (space == Space.UNLOADED ? "unloaded" : "headroom"),
            pos, fmt(pos)));
      }
    }
    return found;
  }

  /** A position as the messages print it. */
  public static String fmt(BlockPos pos) {
    return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
  }
}
