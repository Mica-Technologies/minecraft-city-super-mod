package com.micatechnologies.minecraft.csm.codeutils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * <p>Server side only.</p>
 *
 * @since 2026.12
 */
public class CsmRadioRepeaters extends WorldSavedData {

  private static final String NAME = "csm_radio_repeaters";
  /** More than any city needs; a list past it stops growing. */
  private static final int MAX_REPEATERS = 4096;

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
   * Puts a repeater in the list, or updates its range.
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
    CsmRadioRepeaters data = of(world);
    Repeater old = data.repeaters.get(pos.toLong());
    if (old != null && old.range == range) {
      return true;
    }
    if (old == null && data.repeaters.size() >= MAX_REPEATERS) {
      return false;
    }
    data.repeaters.put(pos.toLong(), new Repeater(pos.toImmutable(), range));
    data.markDirty();
    return true;
  }

  /** Takes a repeater out of the list. */
  public static void remove(World world, BlockPos pos) {
    if (world.isRemote) {
      return;
    }
    CsmRadioRepeaters data = of(world);
    if (data.repeaters.remove(pos.toLong()) != null) {
      data.markDirty();
    }
  }

  /**
   * The repeaters in a dimension. One whose chunk is loaded and no longer holds a repeater (it
   * was replaced by a command or another mod) is dropped as it is found.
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
      if (world.isBlockLoaded(pos)) {
        Block block = world.getBlockState(pos).getBlock();
        if (!(block instanceof ICsmRadioRepeater)) {
          if (stale == null) {
            stale = new ArrayList<>();
          }
          stale.add(e.getKey());
          continue;
        }
      }
      out.add(e.getValue());
    }
    if (stale != null) {
      for (Long key : stale) {
        data.repeaters.remove(key);
      }
      data.markDirty();
    }
    return out;
  }

  @Override
  public void readFromNBT(@Nonnull NBTTagCompound nbt) {
    repeaters.clear();
    NBTTagList list = nbt.getTagList("r", Constants.NBT.TAG_COMPOUND);
    for (int i = 0; i < list.tagCount() && i < MAX_REPEATERS; i++) {
      NBTTagCompound tag = list.getCompoundTagAt(i);
      BlockPos pos = BlockPos.fromLong(tag.getLong("p"));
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
    return nbt;
  }
}
