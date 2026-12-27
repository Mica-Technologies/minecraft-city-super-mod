package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.SerializationUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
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
public class TileEntityFoldingGrille extends AbstractTileEntityMovingDoor {

  /** Blocks a second, as the garage doors move. */
  static final double SPEED = 1.5;

  /** The pocket, the half's blocks, and the block beyond them, if any. */
  private List<BlockPos> path = Collections.emptyList();
  /** How many blocks of {@link #path}, after the pocket, are the half's. */
  private int mine;
  private int height = 1;

  void begin(List<BlockPos> path, int mine, int height, double from, int dir, long now) {
    this.path = new ArrayList<>(path);
    this.mine = mine;
    this.height = height;
    begin(from, dir, now);
  }

  /**
   * Obeys a command given while the half is not at rest: as a garage door's, a toggle stops a
   * moving half and reverses a stopped one.
   */
  void command(BlockGarageDoor.Command command, long now) {
    command(command, now, SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, 0.8F);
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

  @Override
  public long duration() {
    return Math.max(10L, Math.round(Math.max(1, mine) / SPEED * 20.0));
  }

  @Override
  void arrived(boolean open) {
    finishCells(open);
    IBlockState state = world.getBlockState(pos);
    if (state.getBlock() instanceof BlockFoldingGrillePocket) {
      world.setBlockState(pos, state.withProperty(BlockFoldingGrillePocket.MOVING, false), 3);
    }
  }

  /** The pocket is going mid-move: its half goes to the end it was heading for, or the nearer. */
  void finishNow() {
    finishCells(endsOpen());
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

  @Override
  public void readNBT(NBTTagCompound compound) {
    super.readNBT(compound);
    List<BlockPos> p = SerializationUtils.getPositionInts(compound, KEY_PATH);
    if (p.size() > BlockFoldingGrille.MAX_RUN + 2) {
      p = new ArrayList<>(p.subList(0, BlockFoldingGrille.MAX_RUN + 2));
    }
    path = p;
    mine = Math.max(0, Math.min(p.size() - 1, compound.getInteger(KEY_MINE)));
    height = Math.max(1, Math.min(BlockFoldingGrille.MAX_HEIGHT, compound.getInteger(KEY_H)));
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    SerializationUtils.setPositionInts(compound, KEY_PATH, path);
    compound.setInteger(KEY_MINE, mine);
    compound.setInteger(KEY_H, height);
    return super.writeNBT(compound);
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
