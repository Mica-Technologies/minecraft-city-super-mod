package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.CsmChunks;
import com.micatechnologies.minecraft.csm.codeutils.CsmRedstoneEdge;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;
import javax.annotation.Nonnull;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

/**
 * Which door, grille, opener and blind blocks of one world were last seen powered, so each acts
 * only when its signal changes.
 *
 * <p>Kept in the world's saved data, per dimension, as {@link DoorLocks} is: these blocks have no
 * room in their state and no tile entity at rest. Kept only in memory, a restart made a steady
 * signal look like a new one, so a garage door beside a lever moved by itself, and a door held open
 * by a lever stayed open once the lever was off. Only powered blocks are stored.</p>
 *
 * <p>A garage door, a grille or a blind is many blocks and one device. {@link #update} tells its
 * edges apart from its blocks': the device's signal starts when the first of its blocks is powered
 * and ends when the last one is not. Server side only.</p>
 *
 * @since 2026.12
 */
public class DoorPower extends WorldSavedData {

  private static final String NAME = "csm_door_power";

  // Positions as pairs of ints: 1.12's long array tag cannot be read back.
  private static final String KEY_POWERED = "p";

  private final Set<Long> powered = new HashSet<>();

  /**
   * For the world's storage, which constructs it by name.
   *
   * @param name the data's name
   */
  public DoorPower(String name) {
    super(name);
  }

  /**
   * The power memory of a world (per dimension).
   *
   * @param world the world, server side
   *
   * @return its memory
   */
  static DoorPower get(World world) {
    MapStorage storage = world.getPerWorldStorage();
    DoorPower data = (DoorPower) storage.getOrLoadData(DoorPower.class, NAME);
    if (data == null) {
      data = new DoorPower(NAME);
      storage.setData(NAME, data);
    }
    return data;
  }

  /**
   * Whether a block was powered when it was last looked at.
   */
  boolean wasPowered(BlockPos pos) {
    return powered.contains(pos.toLong());
  }

  /**
   * Whether a block is powered now, without loading a chunk to find out: with part of what could
   * power it unloaded, the answer is what was last seen.
   */
  static boolean isPowered(World world, BlockPos pos) {
    return CsmChunks.isBlockPoweredIfLoaded(world, pos, get(world).wasPowered(pos));
  }

  /**
   * Looks at one block's power and says what that makes of its device's signal.
   *
   * @param world  the world, server side
   * @param pos    the block whose neighbour changed
   * @param device the blocks of the device it is part of; asked for only when the block's own power
   *               has changed, since following a large door costs a look at every block of it
   *
   * @return the change in the device's signal
   */
  static CsmRedstoneEdge.Change look(World world, BlockPos pos,
      Supplier<? extends Iterable<BlockPos>> device) {
    return get(world).update(pos, isPowered(world, pos), device);
  }

  /**
   * Records one block's power and says what that makes of its device's signal.
   *
   * @param pos    the block
   * @param now    whether it is powered
   * @param device the blocks of its device, itself among them or not
   *
   * @return {@code RISING} if it is the first powered block of the device, {@code FALLING} if it
   *     was the last, else {@code NONE}
   */
  CsmRedstoneEdge.Change update(BlockPos pos, boolean now,
      Supplier<? extends Iterable<BlockPos>> device) {
    if (!set(pos, now)) {
      return CsmRedstoneEdge.Change.NONE;
    }
    for (BlockPos other : device.get()) {
      if (!other.equals(pos) && wasPowered(other)) {
        return CsmRedstoneEdge.Change.NONE;
      }
    }
    return now ? CsmRedstoneEdge.Change.RISING : CsmRedstoneEdge.Change.FALLING;
  }

  /**
   * Records a block's power without anything acting on it.
   *
   * @return whether that is a change
   */
  boolean set(BlockPos pos, boolean now) {
    boolean changed = now ? powered.add(pos.toLong()) : powered.remove(pos.toLong());
    if (changed) {
      markDirty();
    }
    return changed;
  }

  /**
   * A block that toggles on a signal has been put down, perhaps beside one that is already on:
   * records it, so that it does not move at the next change beside it.
   */
  static void placed(World world, BlockPos pos) {
    if (!world.isRemote && isPowered(world, pos)) {
      get(world).set(pos, true);
    }
  }

  /**
   * A block has gone: the next one put there starts afresh.
   */
  static void forget(World world, BlockPos pos) {
    if (!world.isRemote) {
      get(world).set(pos, false);
    }
  }

  @Override
  public void readFromNBT(@Nonnull NBTTagCompound nbt) {
    powered.clear();
    int[] a = nbt.getIntArray(KEY_POWERED);
    for (int i = 0; i + 1 < a.length; i += 2) {
      powered.add(((long) a[i] << 32) | (a[i + 1] & 0xFFFFFFFFL));
    }
  }

  @Override
  @Nonnull
  public NBTTagCompound writeToNBT(@Nonnull NBTTagCompound compound) {
    int[] a = new int[powered.size() * 2];
    int i = 0;
    for (long pos : powered) {
      a[i++] = (int) (pos >> 32);
      a[i++] = (int) pos;
    }
    compound.setIntArray(KEY_POWERED, a);
    return compound;
  }
}
