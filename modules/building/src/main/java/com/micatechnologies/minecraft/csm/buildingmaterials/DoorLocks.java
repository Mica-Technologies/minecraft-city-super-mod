package com.micatechnologies.minecraft.csm.buildingmaterials;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

/**
 * Which doors are locked -- linked to a keypad -- in one world, and by which keypads. A locked door
 * opens from outside only with a keypad's code, and from inside as ever. A door may have several
 * keypads, one each side of it say, and is locked while any of them is linked to it. Each keypad's
 * owner is kept with it, so that nobody else can link a control of their own to the door.
 *
 * <p>Kept here, in the world's saved data, rather than on the door: a door's two halves have used
 * all eight of their state bits, and a lock is rare enough that a tile entity on every door to
 * hold one bit would be a poor trade. Server side only: only the server decides who may open a
 * door. Keyed by the door's lower half.</p>
 *
 * <p><b>A lock heals itself when its keypad is gone</b> ({@link #holds}). A keypad unlocks its door
 * when it is broken, but one removed some other way (a command, an editor, or any keypad broken
 * before that worked) left its door locked for good. So whenever a lock is about to stop someone,
 * the keypad it names is looked at, and if its chunk is loaded and there is no keypad there linked
 * to this door any more, the lock is cleared and the door opens as an unlocked one would. Only
 * then: never on a tick, and never loading a chunk to look.</p>
 *
 * @version 1.1
 * @since 2026.9
 */
public class DoorLocks extends WorldSavedData {

  private static final String NAME = "csm_door_locks";

  /** The keypad of a lock saved before locks named their keypad. */
  static final long UNKNOWN_KEYPAD = Long.MIN_VALUE;

  /** How far round the door, in chunks, a lock with no known keypad needs loaded to be judged. */
  static final int UNKNOWN_KEYPAD_CHUNK_REACH = 1;

  /**
   * Door (lower half) to the keypads that lock it and each one's owner, positions as
   * {@link BlockPos#toLong()}. An owner is null if it is not known; a door here has a keypad.
   */
  private final Map<Long, Map<Long, UUID>> locked = new HashMap<>();

  /**
   * For the world's storage, which constructs it by name.
   *
   * @param name the data's name
   *
   * @since 1.0
   */
  public DoorLocks(String name) {
    super(name);
  }

  /**
   * The locks of a world (per dimension).
   *
   * @param world the world
   *
   * @return its locks
   *
   * @since 1.0
   */
  public static DoorLocks get(World world) {
    MapStorage storage = world.getPerWorldStorage();
    DoorLocks data = (DoorLocks) storage.getOrLoadData(DoorLocks.class, NAME);
    if (data == null) {
      data = new DoorLocks(NAME);
      storage.setData(NAME, data);
    }
    return data;
  }

  public boolean isLocked(BlockPos lowerPos) {
    return locked.containsKey(lowerPos.toLong());
  }

  /**
   * The keypads that lock a door.
   *
   * @return their positions as {@link BlockPos#toLong()}, {@link #UNKNOWN_KEYPAD} for a lock saved
   *     before locks named their keypad; empty if the door is not locked
   */
  Set<Long> keypadsOf(BlockPos lowerPos) {
    return Collections.unmodifiableSet(
        locked.getOrDefault(lowerPos.toLong(), Collections.emptyMap()).keySet());
  }

  void lock(BlockPos lowerPos, BlockPos keypad, @Nullable UUID owner) {
    locked.computeIfAbsent(lowerPos.toLong(), d -> new HashMap<>()).put(keypad.toLong(), owner);
    markDirty();
  }

  /** The door has gone, and every lock on it with it. */
  void unlock(BlockPos lowerPos) {
    if (locked.remove(lowerPos.toLong()) != null) {
      markDirty();
    }
  }

  /** One keypad has gone, or been linked elsewhere: the others still lock the door. */
  void unlock(BlockPos lowerPos, BlockPos keypad) {
    remove(lowerPos.toLong(), keypad.toLong());
  }

  private void remove(long door, long keypad) {
    Map<Long, UUID> keypads = locked.get(door);
    if (keypads != null && keypads.containsKey(keypad)) {
      keypads.remove(keypad);
      if (keypads.isEmpty()) {
        locked.remove(door);
      }
      markDirty();
    }
  }

  /**
   * A keypad that has just loaded puts itself and its owner on its door's lock, if the door is
   * locked and they are not there: a lock saved by an older version named one keypad or none, and
   * no owner. A door that is not locked is not locked by this.
   *
   * @since 1.1
   */
  void adopt(BlockPos lowerPos, BlockPos keypad, @Nullable UUID owner) {
    Map<Long, UUID> keypads = locked.get(lowerPos.toLong());
    if (keypads == null) {
      return;
    }
    boolean named = keypads.containsKey(keypad.toLong());
    if (keypads.containsKey(UNKNOWN_KEYPAD)) {
      keypads.remove(UNKNOWN_KEYPAD);
      markDirty();
    }
    if (!named || owner != null && !owner.equals(keypads.get(keypad.toLong()))) {
      keypads.put(keypad.toLong(), owner);
      markDirty();
    }
  }

  /**
   * Whether a door is locked by someone else's keypad, and by none of this player's: they may not
   * link a control to it, which would open it past the lock. A keypad with no known owner does not
   * count.
   *
   * @param lowerPos the door's lower half
   * @param player   the player
   *
   * @return whether the door is another player's
   */
  boolean isAnothers(BlockPos lowerPos, UUID player) {
    Map<Long, UUID> keypads = locked.get(lowerPos.toLong());
    if (keypads == null || keypads.containsValue(player)) {
      return false;
    }
    for (UUID owner : keypads.values()) {
      if (owner != null) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether a door's lock still stops someone from outside. Called only as it is about to: a
   * click on the shut door from outside, or someone outside in a locked sensor door's zone. A lock
   * whose keypads are all gone is cleared here, and the answer is then no.
   *
   * @param world    the world, server side
   * @param lowerPos the door's lower half
   *
   * @return whether the door is locked
   *
   * @since 1.1
   */
  public static boolean holds(World world, BlockPos lowerPos) {
    DoorLocks locks = get(world);
    for (long keypad : new ArrayList<>(locks.keypadsOf(lowerPos))) {
      if (stale(keypad, lowerPos, world::isBlockLoaded, k -> linkedKeypadAt(world, k, lowerPos))) {
        locks.remove(lowerPos.toLong(), keypad);
      }
    }
    return locks.isLocked(lowerPos);
  }

  /**
   * Whether a lock's keypad is gone, so the lock can be cleared. Never when the chunk that would
   * answer is not loaded. A lock saved before locks named their keypad has had every keypad that
   * loaded since name itself on it ({@link #adopt}); if it is still nameless, no keypad linked to
   * it has been loaded, and it is judged gone once the chunks round the door, where a keypad is put
   * up, are all loaded.
   *
   * @param keypad       the lock's keypad, or {@link #UNKNOWN_KEYPAD}
   * @param door         the door's lower half
   * @param loaded       whether the chunk holding a position is loaded
   * @param linkedKeypad whether a keypad linked to this door stands at a (loaded) position
   *
   * @return whether the lock's keypad is gone
   *
   * @since 1.1
   */
  static boolean stale(long keypad, BlockPos door, Predicate<BlockPos> loaded,
      Predicate<BlockPos> linkedKeypad) {
    if (keypad == UNKNOWN_KEYPAD) {
      int reach = UNKNOWN_KEYPAD_CHUNK_REACH * 16;
      for (int dx = -reach; dx <= reach; dx += 16) {
        for (int dz = -reach; dz <= reach; dz += 16) {
          if (!loaded.test(door.add(dx, 0, dz))) {
            return false;
          }
        }
      }
      return true;
    }
    BlockPos at = BlockPos.fromLong(keypad);
    return loaded.test(at) && !linkedKeypad.test(at);
  }

  /** Whether a keypad linked to {@code door} stands at {@code at}; the chunk must be loaded. */
  private static boolean linkedKeypadAt(World world, BlockPos at, BlockPos door) {
    IBlockState state = world.getBlockState(at);
    if (!(state.getBlock() instanceof BlockGarageDoorControl)
        || ((BlockGarageDoorControl) state.getBlock()).kind()
        != BlockGarageDoorControl.Kind.KEYPAD) {
      return false;
    }
    TileEntity te = world.getTileEntity(at);
    return te instanceof TileEntityGarageDoorControl
        && door.equals(((TileEntityGarageDoorControl) te).target());
  }

  // Positions are stored as pairs of ints: 1.12's long array tag cannot be read back. "l" holds
  // the doors alone, as every version has written it, so a world opened in an older version keeps
  // its locks; "k" holds door and keypad, two pairs to an entry, an entry a keypad; "o" holds door,
  // keypad and the four ints of the keypad's owner.
  private static final String KEY_DOORS = "l";
  private static final String KEY_KEYPADS = "k";
  private static final String KEY_OWNERS = "o";

  @Override
  public void readFromNBT(@Nonnull NBTTagCompound nbt) {
    locked.clear();
    int[] a = nbt.getIntArray(KEY_DOORS);
    for (int i = 0; i + 1 < a.length; i += 2) {
      named(locked, join(a[i], a[i + 1])).put(UNKNOWN_KEYPAD, null);
    }
    int[] k = nbt.getIntArray(KEY_KEYPADS);
    for (int i = 0; i + 3 < k.length; i += 4) {
      Map<Long, UUID> keypads = named(locked, join(k[i], k[i + 1]));
      long keypad = join(k[i + 2], k[i + 3]);
      if (keypad != UNKNOWN_KEYPAD) {
        keypads.remove(UNKNOWN_KEYPAD);
      }
      keypads.put(keypad, null);
    }
    int[] o = nbt.getIntArray(KEY_OWNERS);
    for (int i = 0; i + 7 < o.length; i += 8) {
      Map<Long, UUID> keypads = locked.get(join(o[i], o[i + 1]));
      long keypad = join(o[i + 2], o[i + 3]);
      if (keypads != null && keypads.containsKey(keypad)) {
        keypads.put(keypad, new UUID(join(o[i + 4], o[i + 5]), join(o[i + 6], o[i + 7])));
      }
    }
  }

  private static Map<Long, UUID> named(Map<Long, Map<Long, UUID>> doors, long door) {
    return doors.computeIfAbsent(door, d -> new HashMap<>());
  }

  @Override
  @Nonnull
  public NBTTagCompound writeToNBT(@Nonnull NBTTagCompound compound) {
    List<Integer> doors = new ArrayList<>();
    List<Integer> keypads = new ArrayList<>();
    List<Integer> owners = new ArrayList<>();
    for (Map.Entry<Long, Map<Long, UUID>> e : locked.entrySet()) {
      long door = e.getKey();
      split(doors, door);
      for (Map.Entry<Long, UUID> k : e.getValue().entrySet()) {
        long keypad = k.getKey();
        if (keypad == UNKNOWN_KEYPAD && e.getValue().size() == 1) {
          continue; // "l" alone says that
        }
        split(keypads, door);
        split(keypads, keypad);
        if (k.getValue() != null) {
          split(owners, door);
          split(owners, keypad);
          split(owners, k.getValue().getMostSignificantBits());
          split(owners, k.getValue().getLeastSignificantBits());
        }
      }
    }
    compound.setIntArray(KEY_DOORS, ints(doors));
    compound.setIntArray(KEY_KEYPADS, ints(keypads));
    compound.setIntArray(KEY_OWNERS, ints(owners));
    return compound;
  }

  private static void split(List<Integer> out, long value) {
    out.add((int) (value >> 32));
    out.add((int) value);
  }

  private static int[] ints(List<Integer> values) {
    return values.stream().mapToInt(Integer::intValue).toArray();
  }

  private static long join(int high, int low) {
    return ((long) high << 32) | (low & 0xFFFFFFFFL);
  }
}
