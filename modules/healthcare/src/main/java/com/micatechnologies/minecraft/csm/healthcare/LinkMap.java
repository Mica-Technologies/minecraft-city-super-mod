package com.micatechnologies.minecraft.csm.healthcare;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;

/**
 * Links between linked blocks, looked up from either end: each child has one parent, and a parent
 * keeps its children in the order they were linked. Positions are {@code BlockPos.toLong}.
 *
 * @since 2026.12
 */
public final class LinkMap {

  private static final String KEY_PARENT = "p";

  /** child -> parent */
  private final Map<Long, Long> parents = new HashMap<>();
  /** parent -> children, in link order */
  private final Map<Long, List<Long>> children = new LinkedHashMap<>();

  /** Links a child to a parent, taking it from the one it had. */
  public void link(long parent, long child) {
    unlink(child);
    parents.put(child, parent);
    children.computeIfAbsent(parent, k -> new ArrayList<>()).add(child);
  }

  /** Takes a child from its parent, if it has one. */
  public void unlink(long child) {
    Long parent = parents.remove(child);
    List<Long> list = parent == null ? null : children.get(parent);
    if (list != null) {
      list.remove(Long.valueOf(child));
      if (list.isEmpty()) {
        children.remove(parent);
      }
    }
  }

  /**
   * Takes every child from a parent.
   *
   * @return whether it had any
   */
  public boolean unlinkChildren(long parent) {
    List<Long> list = children.remove(parent);
    if (list == null) {
      return false;
    }
    for (long child : list) {
      parents.remove(child);
    }
    return true;
  }

  public void clear() {
    parents.clear();
    children.clear();
  }

  public boolean isLinked(long parent, long child) {
    return Long.valueOf(parent).equals(parents.get(child));
  }

  public boolean isChild(long pos) {
    return parents.containsKey(pos);
  }

  public boolean isParent(long pos) {
    return children.containsKey(pos);
  }

  /** The parent of a child, or null. */
  @Nullable
  public Long parentOf(long child) {
    return parents.get(child);
  }

  /** The children of a parent, in link order. Not a copy. */
  public List<Long> childrenOf(long parent) {
    return children.getOrDefault(parent, Collections.emptyList());
  }

  /** Adds every position that is linked to {@code into}. */
  public void addPositions(Collection<Long> into) {
    into.addAll(parents.keySet());
    into.addAll(children.keySet());
  }

  /** Adds every parent to {@code into}. */
  public void addParents(Collection<Long> into) {
    into.addAll(children.keySet());
  }

  /** Adds every child to {@code into}. */
  public void addChildren(Collection<Long> into) {
    into.addAll(parents.keySet());
  }

  // --- saving --------------------------------------------------------------------------------

  /** Reads one parent's children, a list of longs. */
  public void read(long parent, NBTTagList saved) {
    List<Long> list = new ArrayList<>();
    readLongs(saved, list);
    for (long child : list) {
      parents.put(child, parent);
    }
    if (!list.isEmpty()) {
      children.put(parent, list);
    }
  }

  /** Reads every link from what {@link #writeAll} wrote. */
  public void readAll(NBTTagList saved, String childrenKey) {
    for (int i = 0; i < saved.tagCount(); i++) {
      NBTTagCompound l = saved.getCompoundTagAt(i);
      read(l.getLong(KEY_PARENT), l.getTagList(childrenKey, 4));
    }
  }

  /** Every link: a compound a parent, its position in {@code p} and its children in a list. */
  public NBTTagList writeAll(String childrenKey) {
    NBTTagList saved = new NBTTagList();
    for (Map.Entry<Long, List<Long>> e : children.entrySet()) {
      NBTTagCompound l = new NBTTagCompound();
      l.setLong(KEY_PARENT, e.getKey());
      l.setTag(childrenKey, writeLongs(e.getValue()));
      saved.appendTag(l);
    }
    return saved;
  }

  /** Positions as a list of longs. */
  public static NBTTagList writeLongs(Collection<Long> positions) {
    NBTTagList saved = new NBTTagList();
    for (long l : positions) {
      saved.appendTag(new NBTTagLong(l));
    }
    return saved;
  }

  /** Adds the positions of a list of longs to {@code into}. */
  public static void readLongs(NBTTagList saved, Collection<Long> into) {
    for (int i = 0; i < saved.tagCount(); i++) {
      into.add(((NBTTagLong) saved.get(i)).getLong());
    }
  }
}
