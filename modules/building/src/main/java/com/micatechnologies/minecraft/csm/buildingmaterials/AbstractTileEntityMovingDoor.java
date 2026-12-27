package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;

/**
 * A door that is not at rest: the movement a garage door and a folding grille share.
 *
 * <p>Where the door is is one number, its <em>position</em>, 0 closed to 1 open. The tile entity
 * holds the position at the last change, the direction since then (+1 opening, -1 closing, 0
 * stopped) and the world tick of that change, so the position at any moment is worked out from the
 * world time: the server and every client agree without sending positions. A command sets a new
 * starting point. On the server, {@link #arrived} is called once the position reaches the end it
 * is heading for.</p>
 *
 * @since 2026.12
 */
public abstract class AbstractTileEntityMovingDoor extends AbstractTickableTileEntity {

  private static final String KEY_FROM = "p";
  private static final String KEY_DIR = "d";
  private static final String KEY_LAST_DIR = "l";
  private static final String KEY_START = "t";

  /** The position at {@link #startTick}. */
  private double from;
  /** +1 opening, -1 closing, 0 stopped. */
  private int dir;
  /** The last direction it moved in, which a toggle of a stopped door reverses. */
  private int lastDir = 1;
  private long startTick;

  /** The ticks a full move takes. */
  public abstract long duration();

  /**
   * The door has reached the end it was heading for. Server side.
   *
   * @param open whether that is the open end
   */
  abstract void arrived(boolean open);

  /**
   * Starts the door moving from rest. Called on the server as the door leaves its resting state.
   *
   * @param from where it starts: 0 closed, 1 open
   * @param dir  +1 to open, -1 to close
   * @param now  the world tick
   */
  void begin(double from, int dir, long now) {
    this.from = from;
    this.dir = dir;
    this.lastDir = dir;
    this.startTick = now;
    // Queued, not sent at once: the tile entity was created this tick with its block, and an
    // update sent ahead of that block change is dropped by the client ("null tile entity").
    markDirtyQueueSync(world, pos);
  }

  /**
   * Obeys a command given while the door is not at rest.
   *
   * @param command what was asked
   * @param now     the world tick
   * @param moving  the sound of its setting off
   * @param pitch   the pitch of that sound, and of its stopping
   */
  void command(BlockGarageDoor.Command command, long now, SoundEvent moving, float pitch) {
    int next = command.whileMoving(dir, lastDir);
    if (next == dir) {
      return;
    }
    from = positionAt(now);
    dir = next;
    if (next != 0) {
      lastDir = next;
    }
    startTick = now;
    markDirtySync(world, pos, true);
    world.playSound(null, pos, next == 0 ? SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE : moving,
        SoundCategory.BLOCKS, 0.5F, pitch);
  }

  /**
   * Which way a move cut short should end: the way it was going, or, stopped, the nearer end.
   *
   * @return whether the door should end up open
   */
  boolean endsOpen() {
    return dir != 0 ? dir > 0 : from >= 0.5;
  }

  private double positionAt(double tick) {
    return positionAt(from, dir, startTick, duration(), tick);
  }

  /**
   * The position a door has reached: where it was at {@code startTick}, plus how far it has gone
   * since at {@code dir}, held inside 0..1.
   *
   * <p>{@code tick} is a {@code double} and has to be built as one. A world's total time plus a
   * partial tick, written {@code long + float}, is a {@code float} in Java, and a float holds a
   * whole tick only up to 16,777,216 of them -- ten days of a world's life. Past that the sum
   * moves in steps: 256 ticks at a time on a server a few years old, so the door a client drew
   * sat still for thirteen seconds and then jumped, while the server, which has no partial tick
   * and so never left {@code long}, ran the real door correctly underneath it.</p>
   *
   * @param from      the position at {@code startTick}
   * @param dir       +1 opening, -1 closing, 0 stopped
   * @param startTick the world tick the move began on
   * @param duration  the ticks a full move takes
   * @param tick      the world tick to answer for, partial tick included
   *
   * @return the position, 0 closed to 1 open
   */
  static double positionAt(double from, int dir, long startTick, long duration, double tick) {
    double p = from + dir * (tick - startTick) / duration;
    return Math.max(0.0, Math.min(1.0, p));
  }

  /**
   * Where the door is, 0 closed to 1 open.
   *
   * @param partialTicks the partial tick
   *
   * @return the position
   */
  public double position(float partialTicks) {
    if (startTick == 0L) {
      return from; // not yet synced
    }
    return positionAt(clock(world.getTotalWorldTime(), partialTicks));
  }

  /**
   * The moment a frame is drawn for, in ticks: the world's total time and the partial tick, as a
   * {@code double}. Every renderer that places something by world time takes its clock from here
   * rather than writing the sum out, because the sum written out is the bug
   * {@link #positionAt(double, int, long, long, double)} describes.
   *
   * @param worldTime    the world's total time
   * @param partialTicks the partial tick
   *
   * @return the two together, exact for any world a {@code long} can count
   */
  static double clock(long worldTime, float partialTicks) {
    return (double) worldTime + partialTicks;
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
      arrived(dir > 0);
    }
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    double f = compound.getDouble(KEY_FROM);
    from = Double.isFinite(f) ? Math.max(0.0, Math.min(1.0, f)) : 0.0;
    dir = Integer.signum(compound.getInteger(KEY_DIR));
    lastDir = compound.getInteger(KEY_LAST_DIR) < 0 ? -1 : 1;
    startTick = compound.getLong(KEY_START);
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setDouble(KEY_FROM, from);
    compound.setInteger(KEY_DIR, dir);
    compound.setInteger(KEY_LAST_DIR, lastDir);
    compound.setLong(KEY_START, startTick);
    return compound;
  }
}
