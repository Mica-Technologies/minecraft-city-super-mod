package com.micatechnologies.minecraft.csm.codeutils;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * Display lists keyed by what a block looks like rather than where it is, so every copy of a block
 * that looks the same replays one list.
 *
 * <p><b>Why not {@link CsmDisplayListCache}.</b> That cache holds a list per position, which is
 * right when the geometry depends on the block's own state or light and wrong when it does not: a
 * hundred emergency lights would compile a hundred identical lists and fill a hundred cache slots.
 * Geometry that depends only on a handful of appearance fields (a block class, a colour, a mode)
 * belongs here instead, keyed on those fields packed into a {@code long}. A display list does not
 * capture the model-view matrix, so one list is replayed under each block's own transform.</p>
 *
 * <p><b>Light.</b> A list shared between positions must not bake a position's light into its
 * vertices. Either the geometry is fullbright, or the renderer draws it in a vertex format without
 * a lightmap and sets the lightmap coordinates as GL state before {@code glCallList}.</p>
 *
 * <p>The rules in {@code TRAFFIC_SIGNAL_SYSTEM.md} ("Display lists: one texture, no cached state")
 * apply unchanged: bind the texture and set blend, depth mask, cull and colour outside the list,
 * every frame.</p>
 *
 * <p>Every key a renderer can produce is an appearance, not a position, so the number of lists is
 * bounded by the number of distinct looks, not by the size of the world. Some keys carry the light
 * level too, which multiplies the looks met on a long trip through a city, so once a store holds
 * more than {@link #SOFT_LIMIT} lists those not drawn for {@link #IDLE_MILLIS} are released. A list
 * name from {@link #get} is good for the frame it was asked in and no longer: ask again each frame,
 * and never call one of these lists from inside another list that outlives the frame.
 * {@link #clearAll()} releases them all on disconnect and when the block atlas is stitched, with
 * the position caches.</p>
 *
 * @author Mica Technologies
 * @since 2026.9
 */
@SideOnly(Side.CLIENT)
public final class CsmSharedDisplayLists {

  /** Every instance, so {@link #clearAll()} and {@link #describeAll()} reach them all. */
  private static final List<CsmSharedDisplayLists> ALL = new ArrayList<>();

  /** Human-readable name, used only in diagnostics. */
  private final String name;

  /** A store this small or smaller is never swept: it is not worth compiling a list twice. */
  static final int SOFT_LIMIT = 512;

  /** How long a list must have gone undrawn before a store over the limit releases it. */
  static final long IDLE_MILLIS = 180_000L;

  /** How often the stores are looked over. */
  private static final long SWEEP_EVERY_MILLIS = 10_000L;

  /** The time of the current frame, and of the last sweep, on the clock the frames are told in. */
  private static long now;
  private static long lastSweep;

  /** A compiled list and when it was last asked for. */
  private static final class SharedList {

    private final int id;
    private long lastUsed;

    private SharedList(int id, long lastUsed) {
      this.id = id;
      this.lastUsed = lastUsed;
    }
  }

  /** Appearance key to display list. */
  private final Long2ObjectOpenHashMap<SharedList> lists = new Long2ObjectOpenHashMap<>();

  /** Lists released by the sweep since the last clear. Diagnostics only. */
  private int released;

  /**
   * Creates a store.
   *
   * @param name human-readable name for diagnostics
   */
  public CsmSharedDisplayLists(String name) {
    this.name = name;
    ALL.add(this);
  }

  /**
   * Returns the list compiled for an appearance, or {@link CsmDisplayListCache#NO_LIST} if the
   * caller must compile it with {@link #allocate(long)}.
   *
   * @param key the appearance key
   *
   * @return the display list name, or {@code NO_LIST}
   */
  public int get(long key) {
    SharedList list = lists.get(key);
    if (list == null) {
      return CsmDisplayListCache.NO_LIST;
    }
    list.lastUsed = now;
    return list.id;
  }

  /**
   * Reserves a list name for an appearance. The caller follows it with
   * {@code glNewList(id, GL_COMPILE)} ... {@code glEndList()}, and draws directly instead if this
   * returns {@link CsmDisplayListCache#NO_LIST}.
   *
   * @param key the appearance key
   *
   * @return a display list name to compile into, or {@code NO_LIST} if the driver refused one
   */
  public int allocate(long key) {
    int existing = get(key);
    if (existing != CsmDisplayListCache.NO_LIST) {
      return existing;
    }
    int listId = GL11.glGenLists(1);
    if (listId != CsmDisplayListCache.NO_LIST) {
      lists.put(key, new SharedList(listId, now));
    }
    return listId;
  }

  /**
   * Draws an appearance's list if it is compiled; see {@link CsmDisplayListCache#call} for the
   * shape and the rules.
   *
   * @return whether it was drawn; if not, compile it
   */
  public boolean call(long key) {
    return CsmDisplayListCache.replay(get(key));
  }

  /** Starts compiling an appearance's list; see {@link CsmDisplayListCache#begin}. */
  public int begin(long key) {
    return CsmDisplayListCache.open(allocate(key), false);
  }

  /** Finishes what {@link #begin} started and draws it; see {@link CsmDisplayListCache#end}. */
  public boolean end(int listId) {
    return CsmDisplayListCache.close(listId);
  }

  /** Releases every list this store holds. */
  public void clear() {
    for (SharedList list : lists.values()) {
      GL11.glDeleteLists(list.id, 1);
    }
    lists.clear();
    released = 0;
  }

  /**
   * Tells the stores the time, and now and then releases what has gone undrawn for a while. Called
   * once per render frame, before any tile entity renders, from {@link CsmRenderUtils.FrameClock},
   * so no list is released between being asked for and being drawn.
   *
   * @param millis the time, on a clock that never runs back
   */
  static void onFrameStart(long millis) {
    now = millis;
    if (now - lastSweep < SWEEP_EVERY_MILLIS) {
      return;
    }
    lastSweep = now;
    for (CsmSharedDisplayLists store : ALL) {
      store.sweep();
    }
  }

  private void sweep() {
    if (lists.size() <= SOFT_LIMIT) {
      return;
    }
    for (Iterator<SharedList> iterator = lists.values().iterator(); iterator.hasNext(); ) {
      SharedList list = iterator.next();
      if (now - list.lastUsed > IDLE_MILLIS) {
        GL11.glDeleteLists(list.id, 1);
        iterator.remove();
        released++;
      }
    }
  }

  /** Releases every list in every store: on client disconnect, and when the atlas is stitched. */
  public static void clearAll() {
    for (CsmSharedDisplayLists store : ALL) {
      store.clear();
    }
  }

  /**
   * Returns one line per store, for {@code /csm displaylists}. Read from the server thread, so it
   * reads only the counts, never the map's contents.
   *
   * @return a human-readable line per store
   */
  public static List<String> describeAll() {
    List<String> out = new ArrayList<>();
    for (CsmSharedDisplayLists store : new ArrayList<>(ALL)) {
      out.add(String.format("%-24s %5d shared lists (one per appearance), %d idle released",
          store.name, store.lists.size(), store.released));
    }
    return out;
  }
}
