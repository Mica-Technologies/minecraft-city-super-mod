package com.micatechnologies.minecraft.csm.technology.intercom;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

/**
 * The intercoms in one dimension, in its saved data, so the music in a far wing goes on playing
 * when nobody has the chunk with the intercom in it loaded. While that chunk is loaded the entry
 * here is the tile entity's own {@link IntercomData}: as it loads the two are joined, and the one
 * changed last counts. Speakers can so be linked with the intercom's chunk unloaded, and nothing
 * here ever loads a chunk. Server side only.
 *
 * @since 2026.12
 */
public class IntercomNetwork extends WorldSavedData {

  private static final String NAME = "csm_intercoms";
  private static final int MAX_INTERCOMS = 4096;

  private final Map<Long, IntercomData> intercoms = new LinkedHashMap<>();

  public IntercomNetwork(String name) {
    super(name);
  }

  static IntercomNetwork of(World world) {
    MapStorage storage = world.getPerWorldStorage();
    IntercomNetwork data =
        (IntercomNetwork) storage.getOrLoadData(IntercomNetwork.class, NAME);
    if (data == null) {
      data = new IntercomNetwork(NAME);
      storage.setData(NAME, data);
    }
    return data;
  }

  /** Puts a loaded intercom here, in place of what was saved for its position. */
  void put(IntercomData data) {
    long key = data.getPos().toLong();
    if (intercoms.containsKey(key) || intercoms.size() < MAX_INTERCOMS) {
      intercoms.put(key, data);
      markDirty();
    }
  }

  /**
   * Joins a loaded intercom to what is saved here for its position. Only one that is new here, or
   * has changed since, has to be saved: every intercom does this each time its chunk loads, and
   * the whole file is written if anything in it has changed.
   *
   * @return whichever changed last, which both then share
   */
  IntercomData join(IntercomData loaded) {
    IntercomData saved = get(loaded.getPos());
    if (saved != null && saved.getRevision() > loaded.getRevision()) {
      return saved;
    }
    if (saved != null && saved.getRevision() == loaded.getRevision()) {
      intercoms.put(loaded.getPos().toLong(), loaded);
    } else {
      put(loaded);
    }
    return loaded;
  }

  void remove(BlockPos pos) {
    if (intercoms.remove(pos.toLong()) != null) {
      markDirty();
    }
  }

  @Nullable
  IntercomData get(BlockPos pos) {
    return intercoms.get(pos.toLong());
  }

  Collection<IntercomData> all() {
    return intercoms.values();
  }

  boolean isEmpty() {
    return intercoms.isEmpty();
  }

  /** The intercom a speaker is linked to, or null. */
  @Nullable
  IntercomData ownerOf(BlockPos speaker) {
    for (IntercomData data : intercoms.values()) {
      if (data.zoneOf(speaker) >= 0) {
        return data;
      }
    }
    return null;
  }

  /** Whether a speaker is linked to an intercom at any other position than one. */
  boolean isElsewhere(BlockPos speaker, BlockPos intercom) {
    for (IntercomData data : intercoms.values()) {
      if (data.zoneOf(speaker) >= 0 && !data.getPos().equals(intercom)) {
        return true;
      }
    }
    return false;
  }

  /** Drops intercoms whose loaded chunk no longer holds one (replaced by a command, say). */
  void prune(World world) {
    List<BlockPos> stale = new ArrayList<>();
    for (IntercomData data : intercoms.values()) {
      if (world.isBlockLoaded(data.getPos())
          && !(world.getBlockState(data.getPos()).getBlock() instanceof BlockIntercom)) {
        stale.add(data.getPos());
      }
    }
    for (BlockPos pos : stale) {
      remove(pos);
    }
  }

  @Override
  public void readFromNBT(@Nonnull NBTTagCompound nbt) {
    intercoms.clear();
    NBTTagList list = nbt.getTagList("i", Constants.NBT.TAG_COMPOUND);
    for (int i = 0; i < list.tagCount() && i < MAX_INTERCOMS; i++) {
      NBTTagCompound tag = list.getCompoundTagAt(i);
      IntercomData data = new IntercomData();
      data.setPos(BlockPos.fromLong(tag.getLong("p")));
      data.read(tag);
      data.settle(p -> false);
      intercoms.put(data.getPos().toLong(), data);
    }
  }

  @Nonnull
  @Override
  public NBTTagCompound writeToNBT(@Nonnull NBTTagCompound nbt) {
    NBTTagList list = new NBTTagList();
    for (IntercomData data : intercoms.values()) {
      NBTTagCompound tag = data.write(new NBTTagCompound());
      tag.setLong("p", data.getPos().toLong());
      list.appendTag(tag);
    }
    nbt.setTag("i", list);
    return nbt;
  }
}
