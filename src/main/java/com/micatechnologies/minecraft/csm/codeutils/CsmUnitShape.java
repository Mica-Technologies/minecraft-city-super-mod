package com.micatechnologies.minecraft.csm.codeutils;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * The fixed footprint and boxes of a unit of several blocks ({@link ICsmUnitMaster}), worked out
 * once for each of the four facings.
 *
 * <p>Everything is given in the model frame: facing north, relative to the master's cell, +x east,
 * +y up, +z south (away from the unit's front). A cell is named by its index, its place in the
 * footprint given to the constructor. Immutable, so any thread may ask.</p>
 *
 * @since 2026.12
 */
public final class CsmUnitShape {

  /** The box of a cell none of the unit's boxes reach, and of a part that has lost its master. */
  public static final AxisAlignedBB SLAB = new AxisAlignedBB(0, 0, 0, 1, 0.0625, 1);

  /** Offsets are looked up by a key of ten bits an axis. */
  private static final int REACH = 512;

  private final int cellCount;
  private final int topLayer;
  private final AxisAlignedBB masterBox;
  /** By horizontal facing index. */
  private final Turned[] turned = new Turned[4];

  /** The shape turned to one facing. */
  private static final class Turned {

    private final BlockPos[] offsets;
    private final EnumFacing[] steps;
    private final AxisAlignedBB[] boxes;
    private final Long2ObjectOpenHashMap<Integer> indices = new Long2ObjectOpenHashMap<>();
    private final AxisAlignedBB outline;

    private Turned(int[][] cells, EnumFacing[] modelSteps, AxisAlignedBB[] modelBoxes,
        AxisAlignedBB whole, double shareTop, EnumFacing facing) {
      int n = cells.length;
      offsets = new BlockPos[n];
      steps = new EnumFacing[n];
      boxes = new AxisAlignedBB[n];
      outline = RotationUtils.rotateBoundingBoxByFacing(whole, facing);
      AxisAlignedBB[] all = new AxisAlignedBB[modelBoxes.length];
      for (int i = 0; i < all.length; i++) {
        all[i] = RotationUtils.rotateBoundingBoxByFacing(modelBoxes[i], facing);
      }
      for (int i = 0; i < n; i++) {
        BlockPos at = turn(cells[i][0], cells[i][1], cells[i][2], facing);
        offsets[i] = at;
        steps[i] = turn(modelSteps[i], facing);
        boxes[i] = share(all, at, shareTop);
        indices.put(key(at.getX(), at.getY(), at.getZ()), Integer.valueOf(i));
      }
    }
  }

  /**
   * Constructs a shape.
   *
   * @param cells    the footprint without the master: {dx, dy, dz} triples, each cell connected to
   *                 the master through others
   * @param boxes    the unit's solid boxes in blocks, at least one, which may reach past the cells
   * @param shareTop how high above its floor a cell's share of the boxes may reach: 1 for the cell
   *                 itself, up to 1.5 for a rim that must not be jumped over
   */
  public CsmUnitShape(int[] cells, AxisAlignedBB[] boxes, double shareTop) {
    int[][] triples = new int[cells.length / 3][];
    int top = 0;
    for (int i = 0; i < triples.length; i++) {
      triples[i] = new int[]{cells[i * 3], cells[i * 3 + 1], cells[i * 3 + 2]};
      top = Math.max(top, triples[i][1]);
    }
    AxisAlignedBB whole = boxes[0];
    for (AxisAlignedBB b : boxes) {
      whole = whole.union(b);
    }
    this.cellCount = triples.length;
    this.topLayer = top;
    this.masterBox = share(boxes, BlockPos.ORIGIN, shareTop);
    EnumFacing[] steps = steps(triples);
    for (EnumFacing facing : EnumFacing.HORIZONTALS) {
      turned[facing.getHorizontalIndex()] =
          new Turned(triples, steps, boxes, whole, shareTop, facing);
    }
  }

  /**
   * Boxes given in sixteenths of a block.
   *
   * @param pixels {x0, y0, z0, x1, y1, z1} sextuples
   *
   * @return the boxes, in blocks
   */
  public static AxisAlignedBB[] pixelBoxes(int... pixels) {
    AxisAlignedBB[] out = new AxisAlignedBB[pixels.length / 6];
    for (int i = 0; i < out.length; i++) {
      int o = i * 6;
      out[i] = new AxisAlignedBB(pixels[o] / 16.0, pixels[o + 1] / 16.0, pixels[o + 2] / 16.0,
          pixels[o + 3] / 16.0, pixels[o + 4] / 16.0, pixels[o + 5] / 16.0);
    }
    return out;
  }

  // --- asking --------------------------------------------------------------------------------

  /** How many cells there are besides the master. */
  public int cellCount() {
    return cellCount;
  }

  /** How many cells the footprint reaches above the master. */
  public int topLayer() {
    return topLayer;
  }

  /** The master cell's share of the boxes, facing north: what a rotatable base class turns. */
  public AxisAlignedBB masterBox() {
    return masterBox;
  }

  /** The world positions of the cells, in index order. */
  public List<BlockPos> cells(BlockPos master, EnumFacing facing) {
    BlockPos[] offsets = turned[facing.getHorizontalIndex()].offsets;
    List<BlockPos> out = new ArrayList<>(offsets.length);
    for (BlockPos offset : offsets) {
      out.add(master.add(offset));
    }
    return out;
  }

  /** A cell's offset from the master in the world. */
  public BlockPos offset(int cell, EnumFacing facing) {
    return turned[facing.getHorizontalIndex()].offsets[cell];
  }

  /** The step in the world from a cell to the next one on the shortest way to the master. */
  public EnumFacing stepToMaster(int cell, EnumFacing facing) {
    return turned[facing.getHorizontalIndex()].steps[cell];
  }

  /** The index of the cell at a world position, or -1 (for the master too) if there is none. */
  public int indexOf(BlockPos master, EnumFacing facing, BlockPos cell) {
    int x = cell.getX() - master.getX();
    int y = cell.getY() - master.getY();
    int z = cell.getZ() - master.getZ();
    if (x < -REACH || x >= REACH || y < -REACH || y >= REACH || z < -REACH || z >= REACH) {
      return -1;
    }
    Integer i = turned[facing.getHorizontalIndex()].indices.get(key(x, y, z));
    return i == null ? -1 : i;
  }

  /**
   * The share of the unit's boxes in the cell at a world position: {@link #SLAB} if none reach it.
   *
   * @return the box in the cell's own frame, or {@code null} if the unit has no such cell
   */
  @Nullable
  public AxisAlignedBB cellBox(BlockPos master, EnumFacing facing, BlockPos cell) {
    int i = indexOf(master, facing, cell);
    return i < 0 ? null : turned[facing.getHorizontalIndex()].boxes[i];
  }

  /** The outline of all the boxes, in world coordinates. */
  public AxisAlignedBB outline(BlockPos master, EnumFacing facing) {
    return turned[facing.getHorizontalIndex()].outline.offset(master);
  }

  /**
   * Which cell of a unit a position is, found by looking for a master at each place it could be.
   * For parts that store their unit's facing rather than a step towards the master.
   *
   * @param world    the world
   * @param part     the position, which need not hold a part any more
   * @param facing   the unit's facing
   * @param isMaster whether a state is a master of this unit, facing that way
   *
   * @return the first cell that fits, or -1
   */
  public int findCell(IBlockAccess world, BlockPos part, EnumFacing facing,
      Predicate<IBlockState> isMaster) {
    BlockPos[] offsets = turned[facing.getHorizontalIndex()].offsets;
    for (int i = 0; i < offsets.length; i++) {
      if (isMaster.test(world.getBlockState(part.subtract(offsets[i])))) {
        return i;
      }
    }
    return -1;
  }

  // --- working it out ------------------------------------------------------------------------

  /** The boxes' share in the cell at {@code at}, in the cell's own frame. */
  private static AxisAlignedBB share(AxisAlignedBB[] boxes, BlockPos at, double shareTop) {
    AxisAlignedBB cell = new AxisAlignedBB(at.getX(), at.getY(), at.getZ(), at.getX() + 1,
        at.getY() + shareTop, at.getZ() + 1);
    AxisAlignedBB out = null;
    for (AxisAlignedBB b : boxes) {
      if (b.intersects(cell)) {
        AxisAlignedBB c = b.intersect(cell);
        out = out == null ? c : out.union(c);
      }
    }
    return out == null ? SLAB : out.offset(-at.getX(), -at.getY(), -at.getZ());
  }

  /** Each cell's step to the master, breadth first through the footprint. */
  private static EnumFacing[] steps(int[][] cells) {
    Map<Long, Integer> index = new HashMap<>();
    for (int i = 0; i < cells.length; i++) {
      index.put(key(cells[i][0], cells[i][1], cells[i][2]), i);
    }
    // The order of the faces decides between ways of equal length, and parts store the result.
    EnumFacing[] step = new EnumFacing[cells.length];
    Deque<int[]> queue = new ArrayDeque<>();
    queue.add(new int[]{0, 0, 0});
    while (!queue.isEmpty()) {
      int[] at = queue.poll();
      for (EnumFacing f : EnumFacing.values()) {
        int[] next = {at[0] + f.getXOffset(), at[1] + f.getYOffset(), at[2] + f.getZOffset()};
        Integer i = index.get(key(next[0], next[1], next[2]));
        if (i != null && step[i] == null) {
          step[i] = f.getOpposite();
          queue.add(next);
        }
      }
    }
    for (int i = 0; i < step.length; i++) {
      if (step[i] == null) {
        throw new IllegalArgumentException("unit cell " + i + " is not connected to the master");
      }
    }
    return step;
  }

  private static long key(int x, int y, int z) {
    return ((long) (x + REACH) << 20) | ((long) (y + REACH) << 10) | (z + REACH);
  }

  private static BlockPos turn(int dx, int dy, int dz, EnumFacing facing) {
    AxisAlignedBB b = RotationUtils.rotateBoundingBoxByFacing(
        new AxisAlignedBB(dx, dy, dz, dx + 1, dy + 1, dz + 1), facing);
    return new BlockPos((int) Math.round(b.minX), (int) Math.round(b.minY),
        (int) Math.round(b.minZ));
  }

  private static EnumFacing turn(EnumFacing step, EnumFacing facing) {
    if (step.getAxis() == EnumFacing.Axis.Y) {
      return step;
    }
    BlockPos p = turn(step.getXOffset(), 0, step.getZOffset(), facing);
    return EnumFacing.getFacingFromVector(p.getX(), 0, p.getZ());
  }
}
