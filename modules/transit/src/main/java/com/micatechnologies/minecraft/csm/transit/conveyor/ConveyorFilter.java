package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

/**
 * A diverter's or screening machine's filter: up to {@link #MAX_ENTRIES} entries, each naming an
 * item and how to match it. An item that matches any entry takes the divert (or suspect) exit;
 * everything else goes straight on. An empty filter matches nothing.
 *
 * <ul>
 *   <li>{@link Mode#ITEM}: the same item, and the same metadata unless the entry's is
 *   {@link #ANY_META};</li>
 *   <li>{@link Mode#ORE}: any item sharing one of the entry's ore dictionary names (an entry
 *   whose item has none matches nothing);</li>
 *   <li>{@link Mode#MOD}: any item from the entry item's mod.</li>
 * </ul>
 *
 * <p>NBT is not compared: two bags of the same colour are the same bag to a filter.</p>
 *
 * @since 2026.12
 */
public final class ConveyorFilter {

  /** How many entries a filter holds: the GUI's rows, and the packet's cap. */
  public static final int MAX_ENTRIES = 9;

  /** An entry's metadata that matches any metadata. */
  public static final int ANY_META = 32767;

  /** Longest item id or ore name accepted, the packet's cap too. */
  public static final int MAX_NAME_LENGTH = 128;

  /** Most ore names kept for one entry. */
  public static final int MAX_ORE_NAMES = 16;

  /** How an entry matches. */
  public enum Mode {
    ITEM, ORE, MOD;

    public static Mode of(int ordinal) {
      Mode[] all = values();
      return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
    }

    public Mode next() {
      return values()[(ordinal() + 1) % values().length];
    }
  }

  /** One entry. */
  public static final class Entry {

    public final Mode mode;
    public final ConveyorItemKey item;

    public Entry(Mode mode, ConveyorItemKey item) {
      this.mode = mode;
      this.item = item;
    }

    public boolean matches(ConveyorItemKey key) {
      switch (mode) {
        case ITEM:
          return item.itemId.equals(key.itemId)
              && (item.meta == ANY_META || item.meta == key.meta);
        case ORE:
          for (String ore : item.oreNames) {
            if (key.oreNames.contains(ore)) {
              return true;
            }
          }
          return false;
        case MOD:
          return item.modId.equals(key.modId);
        default:
          return false;
      }
    }
  }

  private final List<Entry> entries = new ArrayList<>();

  public List<Entry> getEntries() {
    return Collections.unmodifiableList(entries);
  }

  /**
   * Replaces the entries, keeping at most {@link #MAX_ENTRIES}.
   *
   * @param next the new entries
   */
  public void set(List<Entry> next) {
    entries.clear();
    for (Entry e : next) {
      if (e != null && e.mode != null && e.item != null && entries.size() < MAX_ENTRIES) {
        entries.add(e);
      }
    }
  }

  public boolean matches(ConveyorItemKey key) {
    for (Entry e : entries) {
      if (e.matches(key)) {
        return true;
      }
    }
    return false;
  }

  public boolean isEmpty() {
    return entries.isEmpty();
  }

  /** Writes the entries to a list under {@code key}. */
  public void write(NBTTagCompound tag, String key) {
    NBTTagList list = new NBTTagList();
    for (Entry e : entries) {
      NBTTagCompound c = new NBTTagCompound();
      c.setByte("m", (byte) e.mode.ordinal());
      c.setString("i", e.item.itemId);
      c.setShort("d", (short) e.item.meta);
      if (!e.item.oreNames.isEmpty()) {
        NBTTagList ores = new NBTTagList();
        for (String o : e.item.oreNames) {
          ores.appendTag(new NBTTagString(o));
        }
        c.setTag("o", ores);
      }
      list.appendTag(c);
    }
    tag.setTag(key, list);
  }

  /** Reads entries written by {@link #write}; anything malformed is left out. */
  public void read(NBTTagCompound tag, String key) {
    List<Entry> next = new ArrayList<>();
    NBTTagList list = tag.getTagList(key, 10);
    for (int i = 0; i < list.tagCount() && next.size() < MAX_ENTRIES; i++) {
      NBTTagCompound c = list.getCompoundTagAt(i);
      Mode mode = Mode.of(c.getByte("m"));
      String id = c.getString("i");
      if (mode == null || id.isEmpty() || id.length() > MAX_NAME_LENGTH) {
        continue;
      }
      Set<String> ores = new LinkedHashSet<>();
      NBTTagList o = c.getTagList("o", 8);
      for (int j = 0; j < o.tagCount() && ores.size() < MAX_ORE_NAMES; j++) {
        String name = o.getStringTagAt(j);
        if (!name.isEmpty() && name.length() <= MAX_NAME_LENGTH) {
          ores.add(name);
        }
      }
      next.add(new Entry(mode, new ConveyorItemKey(id, c.getShort("d") & 0xFFFF, ores)));
    }
    set(next);
  }
}
