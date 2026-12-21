package com.micatechnologies.minecraft.csm.codeutils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

/**
 * The two-way radio repeaters standing in one dimension, kept in the dimension's saved data so a
 * repeater on a tower far out of anyone's loaded chunks still carries the city's talkgroups.
 *
 * <p>Core's, so the module that has the towers (Utilities) and the module that has the radios
 * (Technology) never name each other. A block that is a repeater implements
 * {@link ICsmRadioRepeater} and puts itself here when placed (and when clicked, so towers placed
 * before repeaters existed can be switched on), and takes itself out when broken. Every repeater
 * here is linked to every other, as the sites of a trunked system are: a radio that reaches one
 * is heard by radios any of them reaches.</p>
 *
 * <p>A repeater block can also be taken off the air and left as decor only (a pole carrying
 * three arrays for the look needs only one of them working). Those positions are kept here too,
 * in their own set, so the choice outlasts a chunk unload and a restart; a position in it is
 * never in the repeater list, and {@link #put} refuses it until it is put back on the air. Like
 * the list, a decor-only position whose loaded chunk no longer holds a repeater is dropped as it
 * is found, and breaking the block clears it, so a new block placed there starts on the air.</p>
 *
 * <p>Server side only.</p>
 *
 * @since 2026.12
 */
public class CsmRadioRepeaters extends WorldSavedData {

  private static final String NAME = "csm_radio_repeaters";
  /** More than any city needs; a list past it stops growing. */
  static final int MAX_REPEATERS = 4096;

  /** One repeater: where it stands and how far it reaches, in blocks. */
  public static final class Repeater {

    public final BlockPos pos;
    public final int range;

    Repeater(BlockPos pos, int range) {
      this.pos = pos;
      this.range = range;
    }
  }

  private final Map<Long, Repeater> repeaters = new LinkedHashMap<>();
  /** The repeater blocks taken off the air: decor only. Never in {@link #repeaters}. */
  private final Set<Long> offAir = new LinkedHashSet<>();

  public CsmRadioRepeaters(String name) {
    super(name);
  }

  private static CsmRadioRepeaters of(World world) {
    MapStorage storage = world.getPerWorldStorage();
    CsmRadioRepeaters data = (CsmRadioRepeaters) storage.getOrLoadData(CsmRadioRepeaters.class,
        NAME);
    if (data == null) {
      data = new CsmRadioRepeaters(NAME);
      storage.setData(NAME, data);
    }
    return data;
  }

  /**
   * Puts a repeater in the list, or updates its range. A position taken off the air is refused.
   *
   * @param world the world it stands in (server side)
   * @param pos   where it stands
   * @param range how far it reaches, in blocks
   *
   * @return whether it is in the list now
   */
  public static boolean put(World world, BlockPos pos, int range) {
    if (world.isRemote) {
      return false;
    }
    return of(world).putAt(pos, range);
  }

  /** Takes a repeater out of the list, and forgets it was off the air: its block is gone. */
  public static void remove(World world, BlockPos pos) {
    if (world.isRemote) {
      return;
    }
    of(world).removeAt(pos);
  }

  /**
   * Whether the repeater block at a position has been taken off the air (decor only).
   *
   * @param world the world it stands in (server side)
   * @param pos   where it stands
   *
   * @return whether it is decor only
   */
  public static boolean isOffAir(World world, BlockPos pos) {
    return !world.isRemote && of(world).isOffAirAt(pos);
  }

  /**
   * Takes the repeater block at a position off the air (out of the list, and kept out until it is
   * put back), or lets it back on. Letting it back on does not list it: the block does that with
   * {@link ICsmRadioRepeater#registerRepeater}, at its range.
   *
   * @param world  the world it stands in (server side)
   * @param pos    where it stands
   * @param offAir whether it is to be decor only
   */
  public static void setOffAir(World world, BlockPos pos, boolean offAir) {
    if (world.isRemote) {
      return;
    }
    of(world).setOffAirAt(pos, offAir);
  }

  /**
   * The repeaters in a dimension. One whose chunk is loaded and no longer holds a repeater (it
   * was replaced by a command or another mod) is dropped as it is found, and so is a decor-only
   * position the same way.
   *
   * @param world the dimension's world (server side)
   *
   * @return the repeaters
   */
  public static List<Repeater> list(World world) {
    if (world.isRemote) {
      return Collections.emptyList();
    }
    CsmRadioRepeaters data = of(world);
    List<Repeater> out = new ArrayList<>(data.repeaters.size());
    List<Long> stale = null;
    for (Map.Entry<Long, Repeater> e : data.repeaters.entrySet()) {
      BlockPos pos = e.getValue().pos;
      if (!holdsRepeater(world, pos)) {
        if (stale == null) {
          stale = new ArrayList<>();
        }
        stale.add(e.getKey());
        continue;
      }
      out.add(e.getValue());
    }
    boolean dirty = false;
    if (stale != null) {
      for (Long key : stale) {
        data.repeaters.remove(key);
      }
      dirty = true;
    }
    for (Iterator<Long> it = data.offAir.iterator(); it.hasNext(); ) {
      if (!holdsRepeater(world, BlockPos.fromLong(it.next()))) {
        it.remove();
        dirty = true;
      }
    }
    if (dirty) {
      data.markDirty();
    }
    return out;
  }

  /** False only where the chunk is loaded and the block there is not a repeater. */
  private static boolean holdsRepeater(World world, BlockPos pos) {
    if (!world.isBlockLoaded(pos)) {
      return true;
    }
    Block block = world.getBlockState(pos).getBlock();
    return block instanceof ICsmRadioRepeater;
  }

  // ---------------------------------------------------------------------------------------------
  // The data itself, world-free (and so testable)
  // ---------------------------------------------------------------------------------------------

  /** {@link #put}, on this dimension's data. */
  boolean putAt(BlockPos pos, int range) {
    long key = pos.toLong();
    if (offAir.contains(key)) {
      return false;
    }
    Repeater old = repeaters.get(key);
    if (old != null && old.range == range) {
      return true;
    }
    if (old == null && repeaters.size() >= MAX_REPEATERS) {
      return false;
    }
    repeaters.put(key, new Repeater(pos.toImmutable(), range));
    markDirty();
    return true;
  }

  /** {@link #remove}, on this dimension's data. */
  void removeAt(BlockPos pos) {
    long key = pos.toLong();
    boolean listed = repeaters.remove(key) != null;
    boolean decor = offAir.remove(key);
    if (listed || decor) {
      markDirty();
    }
  }

  /** {@link #setOffAir}, on this dimension's data. */
  void setOffAirAt(BlockPos pos, boolean off) {
    long key = pos.toLong();
    if (off) {
      boolean listed = repeaters.remove(key) != null;
      boolean added = offAir.size() < MAX_REPEATERS && offAir.add(key);
      if (listed || added) {
        markDirty();
      }
    } else if (offAir.remove(key)) {
      markDirty();
    }
  }

  /** {@link #isOffAir}, on this dimension's data. */
  boolean isOffAirAt(BlockPos pos) {
    return offAir.contains(pos.toLong());
  }

  /** Whether a position is in the repeater list. */
  boolean isListedAt(BlockPos pos) {
    return repeaters.containsKey(pos.toLong());
  }

  @Override
  public void readFromNBT(@Nonnull NBTTagCompound nbt) {
    repeaters.clear();
    offAir.clear();
    NBTTagList decor = nbt.getTagList("d", Constants.NBT.TAG_COMPOUND);
    for (int i = 0; i < decor.tagCount() && i < MAX_REPEATERS; i++) {
      offAir.add(decor.getCompoundTagAt(i).getLong("p"));
    }
    NBTTagList list = nbt.getTagList("r", Constants.NBT.TAG_COMPOUND);
    for (int i = 0; i < list.tagCount() && repeaters.size() < MAX_REPEATERS; i++) {
      NBTTagCompound tag = list.getCompoundTagAt(i);
      BlockPos pos = BlockPos.fromLong(tag.getLong("p"));
      if (offAir.contains(pos.toLong())) {
        continue;
      }
      int range = Math.max(1, Math.min(100_000, tag.getInteger("r")));
      repeaters.put(pos.toLong(), new Repeater(pos, range));
    }
  }

  @Nonnull
  @Override
  public NBTTagCompound writeToNBT(@Nonnull NBTTagCompound nbt) {
    NBTTagList list = new NBTTagList();
    for (Repeater r : repeaters.values()) {
      NBTTagCompound tag = new NBTTagCompound();
      tag.setLong("p", r.pos.toLong());
      tag.setInteger("r", r.range);
      list.appendTag(tag);
    }
    nbt.setTag("r", list);
    NBTTagList decor = new NBTTagList();
    for (long key : offAir) {
      NBTTagCompound tag = new NBTTagCompound();
      tag.setLong("p", key);
      decor.appendTag(tag);
    }
    nbt.setTag("d", decor);
    return nbt;
  }
}
