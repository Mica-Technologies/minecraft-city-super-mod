package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Half a folding grille that is not at rest: exists only on its pocket's block on the grille's
 * bottom course, only while that half moves or stands stopped part-way.
 *
 * <p>The half is a path: the pocket, the half's blocks from the pocket out, and the block beyond
 * them if there is one (the renderer turns the last block toward it). Where the half is is one
 * number, 0 closed to 1 folded away, worked out from the world time as a garage door's is -- the
 * position at the last command, the direction since and the tick of that command -- so the server
 * and every client agree without sending positions. On the server, when it reaches the end it is
 * heading for, every block of the half is set to rest and the pocket with it, and this tile entity
 * goes with the pocket's moving state. See {@link BlockFoldingGrille}.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class TileEntityFoldingGrille extends AbstractTickableTileEntity {

  /** Blocks a second, as the garage doors move. */
  static final double SPEED = 1.5;

  /** The pocket, the half's blocks, and the block beyond them, if any. */
  private List<BlockPos> path = Collections.emptyList();
  /** How many blocks of {@link #path}, after the pocket, are the half's. */
  private int mine;
  private int height = 1;
  private double from;
  private int dir;
  private int lastDir = 1;
  private long startTick;

  void begin(List<BlockPos> path, int mine, int height, double from, int dir, long now) {
    this.path = new ArrayList<>(path);
    this.mine = mine;
    this.height = height;
    this.from = from;
    this.dir = dir;
    this.lastDir = dir;
    this.startTick = now;
    // Queued, not sent at once: the tile entity was created this tick with its block, and an
    // update sent ahead of that block change is dropped by the client ("null tile entity").
    markDirtyQueueSync(world, pos);
  }

  /**
   * Obeys a command given while the half is not at rest: as a garage door's, a toggle stops a
   * moving half and reverses a stopped one.
   */
  void command(BlockGarageDoor.Command command, long now) {
    double at = positionAt(now);
    int next;
    switch (command) {
      case OPEN:
        next = 1;
        break;
      case CLOSE:
        next = -1;
        break;
      case STOP:
        next = 0;
        break;
      default:
        next = dir != 0 ? 0 : -lastDir;
        break;
    }
    if (next == dir) {
      return;
    }
    from = at;
    dir = next;
    if (next != 0) {
      lastDir = next;
    }
    startTick = now;
    markDirtySync(world, pos, true);
    world.playSound(null, pos, next == 0 ? SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE
        : SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, SoundCategory.BLOCKS, 0.5F, 0.8F);
  }

  public List<BlockPos> getPath() {
    return path;
  }

  public int getMine() {
    return mine;
  }

  public int getHeight() {
    return height;
  }

  /**
   * Whether this half's grille still stands across a block of its bottom course: false once its
   * leading edge has folded back past the block's start, so a half stopped part-way lets people
   * through the part it has cleared, and one opening clears the way as it goes. The same leading
   * edge the renderer draws its lead post at, with a corner block's arc counted as a quarter
   * circle of radius one half (SHARED with {@link TileEntityFoldingGrilleRenderer}).
   *
   * @param cell a block of the run's bottom course
   *
   * @return whether the grille covers it, or null when it is not one of this half's
   */
  @Nullable
  Boolean covers(BlockPos cell) {
    int idx = -1;
    for (int i = 1; i <= mine && i < path.size(); i++) {
      BlockPos c = path.get(i);
      if (c.getX() == cell.getX() && c.getZ() == cell.getZ()) {
        idx = i;
        break;
      }
    }
    if (idx < 0) {
      return null;
    }
    double start = 0;
    double total = 0;
    for (int i = 1; i <= mine && i < path.size(); i++) {
      if (i == idx) {
        start = total;
      }
      total += turns(i) ? Math.PI / 4 : 1.0;
    }
    double p = position(0F);
    double eased = p * p * (3 - 2 * p);
    return start < total * (1 - eased) - 1e-3;
  }

  /** Whether the path turns a corner in its block {@code i}, as the renderer rounds it. */
  private boolean turns(int i) {
    BlockPos prev = path.get(i - 1);
    BlockPos cell = path.get(i);
    if (i + 1 >= path.size()) {
      return false;
    }
    BlockPos next = path.get(i + 1);
    int ex = cell.getX() - prev.getX();
    int ez = cell.getZ() - prev.getZ();
    int xx = next.getX() - cell.getX();
    int xz = next.getZ() - cell.getZ();
    return Math.abs(xx) + Math.abs(xz) == 1 && (xx != ex || xz != ez);
  }

  /** The ticks a full move takes. */
  long duration() {
    return Math.max(10L, Math.round(Math.max(1, mine) / SPEED * 20.0));
  }

  private double positionAt(double tick) {
    return TileEntityGarageDoor.positionAt(from, dir, startTick, duration(), tick);
  }

  /**
   * How far the half is folded away, 0 closed to 1 open.
   *
   * @param partialTicks the partial tick
   *
   * @return the position
   */
  public double position(float partialTicks) {
    if (startTick == 0L) {
      return from;
    }
    return positionAt(TileEntityGarageDoor.clock(world.getTotalWorldTime(), partialTicks));
  }

  @Override
  public boolean doClientTick() {
    return false;
  }

  @Override
  public boolean pauseTicking() {
    return dir == 0;
  }

  @Override
  public long getTickRate() {
    return 1L;
  }

  @Override
  public void onTick() {
    double p = positionAt(world.getTotalWorldTime());
    if ((dir > 0 && p >= 1.0) || (dir < 0 && p <= 0.0)) {
      finishCells(dir > 0);
      IBlockState state = world.getBlockState(pos);
      if (state.getBlock() instanceof BlockFoldingGrillePocket) {
        world.setBlockState(pos, state.withProperty(BlockFoldingGrillePocket.MOVING, false), 3);
      }
    }
  }

  /** The pocket is going mid-move: its half goes to the end it was heading for, or the nearer. */
  void finishNow() {
    finishCells(dir != 0 ? dir > 0 : from >= 0.5);
  }

  private void finishCells(boolean opened) {
    if (path.size() < 2) {
      return;
    }
    IBlockState first = world.getBlockState(path.get(1));
    if (first.getBlock() instanceof BlockFoldingGrille) {
      ((BlockFoldingGrille) first.getBlock()).finish(world, path, mine, height, opened);
    } else {
      // The first block was broken: find the grille further along.
      for (int i = 2; i <= mine && i < path.size(); i++) {
        IBlockState s = world.getBlockState(path.get(i));
        if (s.getBlock() instanceof BlockFoldingGrille) {
          ((BlockFoldingGrille) s.getBlock()).finish(world, path, mine, height, opened);
          return;
        }
      }
    }
  }

  /** Goes when the half comes to rest (or the block is no longer a pocket). */
  @Override
  public boolean shouldRefresh(World world, BlockPos pos, @Nonnull IBlockState oldState,
      @Nonnull IBlockState newState) {
    return oldState.getBlock() != newState.getBlock()
        || !newState.getValue(BlockFoldingGrillePocket.MOVING);
  }

  private static final String KEY_PATH = "c";
  private static final String KEY_MINE = "m";
  private static final String KEY_H = "h";
  private static final String KEY_FROM = "p";
  private static final String KEY_DIR = "d";
  private static final String KEY_LAST_DIR = "l";
  private static final String KEY_START = "t";

  @Override
  public void readNBT(NBTTagCompound compound) {
    int[] xyz = compound.getIntArray(KEY_PATH);
    List<BlockPos> p = new ArrayList<>(xyz.length / 3);
    for (int i = 0; i + 2 < xyz.length && p.size() < BlockFoldingGrille.MAX_RUN + 2; i += 3) {
      p.add(new BlockPos(xyz[i], xyz[i + 1], xyz[i + 2]));
    }
    path = p;
    mine = Math.max(0, Math.min(p.size() - 1, compound.getInteger(KEY_MINE)));
    height = Math.max(1, Math.min(BlockFoldingGrille.MAX_HEIGHT, compound.getInteger(KEY_H)));
    double f = compound.getDouble(KEY_FROM);
    from = Double.isFinite(f) ? Math.max(0.0, Math.min(1.0, f)) : 0.0;
    dir = Integer.signum(compound.getInteger(KEY_DIR));
    lastDir = compound.getInteger(KEY_LAST_DIR) < 0 ? -1 : 1;
    startTick = compound.getLong(KEY_START);
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    int[] xyz = new int[path.size() * 3];
    for (int i = 0; i < path.size(); i++) {
      BlockPos p = path.get(i);
      xyz[i * 3] = p.getX();
      xyz[i * 3 + 1] = p.getY();
      xyz[i * 3 + 2] = p.getZ();
    }
    compound.setIntArray(KEY_PATH, xyz);
    compound.setInteger(KEY_MINE, mine);
    compound.setInteger(KEY_H, height);
    compound.setDouble(KEY_FROM, from);
    compound.setInteger(KEY_DIR, dir);
    compound.setInteger(KEY_LAST_DIR, lastDir);
    compound.setLong(KEY_START, startTick);
    return compound;
  }

  /** The whole half. */
  @Override
  @SideOnly(Side.CLIENT)
  @Nonnull
  public AxisAlignedBB getRenderBoundingBox() {
    AxisAlignedBB box = new AxisAlignedBB(pos);
    for (BlockPos p : path) {
      box = box.union(new AxisAlignedBB(p, p.add(1, height, 1)));
    }
    return box.grow(0.5);
  }
}
