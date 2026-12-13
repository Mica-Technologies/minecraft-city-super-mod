package com.micatechnologies.minecraft.csm.buildingmaterials;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * What every block and item of Macaw's Doors ({@code mcwdoors}) and Macaw's Windows
 * ({@code mcwwindows}) becomes in CSM, and how its metadata reads there. Pure: the table and the
 * metadata sums, unit tested; {@link MacawsMigrationHandler} applies them to a world.
 *
 * <p><b>Doors.</b> Every wood door style maps onto the CSM style it was drawn after, in the same
 * wood ({@code mcwdoors:<wood>_<style>_door} to {@code csm:door_<style>_<wood>}); the metal doors
 * onto CSM's own metal doors, two of them onto doors CSM already had. A Macaw's door stores
 * vanilla door metadata, which CSM's doors read differently ({@link #doorMeta}).</p>
 *
 * <p><b>Windows.</b> The cross-barred windows (log or plank frame) become the four-light
 * casement ({@code glass_window_<wood>_divided}), the plain ones a casement pair
 * ({@code glass_window_<wood>}). A two-tall Macaw's window is one block drawn two high; it comes
 * over as the bottom of a two-block window and grows into the cell above on its first tick, if
 * that cell is free ({@link Target#tall}). The window's facing and whether it is open come from
 * its metadata ({@link #windowMeta}, {@link #windowOpen}); the pattern and open state go into the
 * glazing window's tile entity.</p>
 *
 * <p><b>Items</b> are renamed to the item of the block they became; the door prints and the window
 * frame parts, which CSM has no use for, to paper and sticks.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public final class MacawsMigration {

  /** The two mods' ids. */
  public static final String DOORS_MOD = "mcwdoors";
  public static final String WINDOWS_MOD = "mcwwindows";

  /** What a Macaw's block becomes. */
  public enum Kind {
    /** A door half: vanilla door metadata, turned into CSM's. */
    DOOR,
    /** A window: its facing in the metadata, its pattern and open state in a tile entity. */
    WINDOW
  }

  /** One Macaw's block's CSM block, and how it converts. */
  public static final class Target {

    /** The CSM block's registry path. */
    public final String block;
    public final Kind kind;
    /** A window's glazing pattern ({@link WindowLayout}). */
    public final int pattern;
    /** A window drawn two blocks high from one cell: it grows into the cell above. */
    public final boolean tall;

    Target(String block, Kind kind, int pattern, boolean tall) {
      this.block = block;
      this.kind = kind;
      this.pattern = pattern;
      this.tall = tall;
    }

    @Override
    public String toString() {
      return block + (kind == Kind.WINDOW ? " pattern " + pattern + (tall ? " tall" : "") : "");
    }
  }

  /** Macaw's woods, as they name them, and CSM's door finish for each (the same names). */
  static final String[] WOODS = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"};

  /** Macaw's door style -> CSM door style. */
  static final Map<String, String> DOOR_STYLES;
  /** The styles Macaw's made in five woods, and the wood each lacks. */
  static final Map<String, String> MISSING_WOOD;

  static {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("barn", "barn");
    m.put("barn_glass", "barn_glass");
    m.put("stable", "dutch");
    m.put("stable_head", "stall");
    m.put("cottage", "cottage");
    m.put("classic", "classic");
    m.put("four_panel", "four_panel");
    m.put("glass", "glass");
    m.put("bark_glass", "log_glass");
    m.put("beach", "louvred");
    m.put("tropical", "slatted");
    m.put("western", "saloon");
    m.put("modern", "modern");
    m.put("japanese", "shoji");
    m.put("japanese2", "shoji_full");
    m.put("paper", "paper");
    DOOR_STYLES = Collections.unmodifiableMap(m);
    Map<String, String> w = new LinkedHashMap<>();
    w.put("cottage", "spruce");
    w.put("classic", "oak");
    w.put("beach", "jungle");
    w.put("paper", "birch");
    w.put("four_panel", "dark_oak");
    w.put("tropical", "acacia");
    MISSING_WOOD = Collections.unmodifiableMap(w);
  }

  /** The metal doors, Macaw's name -> CSM block. */
  static final Map<String, String> METAL_DOORS;

  static {
    Map<String, String> m = new LinkedHashMap<>();
    m.put("metal_door", "door_metal_grey");
    m.put("metal_hospital_door", "door_hosp_metal_blue_lite");
    m.put("metal_reinforced_door", "door_metal_reinforced");
    m.put("metal_warning_door", "door_metal_warning");
    m.put("metal_windowed_door", "door_metal_windowed");
    m.put("jail_door", "door_metal_jail");
    METAL_DOORS = Collections.unmodifiableMap(m);
  }

  /** Macaw's window kinds (after the wood) -> (cross-barred, tall). */
  static final Map<String, boolean[]> WINDOW_KINDS;

  static {
    Map<String, boolean[]> m = new LinkedHashMap<>();
    m.put("window", new boolean[]{true, false});
    m.put("plank_window", new boolean[]{true, false});
    m.put("window2", new boolean[]{false, false});
    m.put("plank_window2", new boolean[]{false, false});
    m.put("win_2tall", new boolean[]{true, true});
    m.put("planks_win_2tall", new boolean[]{true, true});
    m.put("window2_2tall", new boolean[]{false, true});
    m.put("plank_window2_2tall", new boolean[]{false, true});
    WINDOW_KINDS = Collections.unmodifiableMap(m);
  }

  /** The items that are not a block's, Macaw's name -> vanilla item. */
  static final Map<String, String> LOOSE_ITEMS;

  static {
    Map<String, String> m = new LinkedHashMap<>();
    for (String wood : WOODS) {
      m.put(DOORS_MOD + ":print_" + wood, "minecraft:paper");
    }
    m.put(WINDOWS_MOD + ":window_base", "minecraft:stick");
    m.put(WINDOWS_MOD + ":window_centre_bar_base", "minecraft:stick");
    LOOSE_ITEMS = Collections.unmodifiableMap(m);
  }

  /** Every Macaw's block, {@code namespace:path} -> its target, in table order. */
  private static final Map<String, Target> BLOCKS;

  static {
    Map<String, Target> m = new LinkedHashMap<>();
    for (Map.Entry<String, String> e : DOOR_STYLES.entrySet()) {
      for (String wood : WOODS) {
        if (wood.equals(MISSING_WOOD.get(e.getKey()))) {
          continue;
        }
        m.put(DOORS_MOD + ":" + wood + "_" + e.getKey() + "_door",
            new Target("door_" + e.getValue() + "_" + wood, Kind.DOOR, 0, false));
      }
    }
    for (Map.Entry<String, String> e : METAL_DOORS.entrySet()) {
      m.put(DOORS_MOD + ":" + e.getKey(), new Target(e.getValue(), Kind.DOOR, 0, false));
    }
    for (String wood : WOODS) {
      String finish = windowFinish(wood);
      for (Map.Entry<String, boolean[]> e : WINDOW_KINDS.entrySet()) {
        boolean cross = e.getValue()[0];
        boolean tall = e.getValue()[1];
        m.put(WINDOWS_MOD + ":" + wood + "_" + e.getKey(), new Target(
            "glass_window_" + finish + (cross ? "_divided" : ""), Kind.WINDOW,
            cross ? WindowLayout.DIVIDED : WindowLayout.CASEMENT, tall));
      }
    }
    BLOCKS = Collections.unmodifiableMap(m);
  }

  private MacawsMigration() {
  }

  /** The glazing window finish for a Macaw's wood: the windows spell dark oak as one word. */
  static String windowFinish(String wood) {
    return wood.replace("_", "");
  }

  /**
   * Every Macaw's block this migration knows.
   *
   * @return {@code namespace:path} -> target, read-only
   */
  public static Map<String, Target> blocks() {
    return BLOCKS;
  }

  /**
   * What a Macaw's block becomes.
   *
   * @param name its {@code namespace:path}
   *
   * @return the target, or null for a name this migration does not know
   */
  @Nullable
  public static Target block(String name) {
    return BLOCKS.get(name);
  }

  /**
   * What a Macaw's item becomes: the item of the block of the same name's target, or a vanilla
   * item for the crafting parts.
   *
   * @param name its {@code namespace:path}
   *
   * @return the item's registry name ({@code csm:...} or {@code minecraft:...}), or null
   */
  @Nullable
  public static String item(String name) {
    Target t = BLOCKS.get(name);
    if (t != null) {
      return "csm:" + t.block;
    }
    return LOOSE_ITEMS.get(name);
  }

  /** Whether a namespace is one of the two mods. */
  public static boolean ours(String namespace) {
    return DOORS_MOD.equals(namespace) || WINDOWS_MOD.equals(namespace);
  }

  /**
   * A Macaw's door half's metadata, as vanilla stores it, read as a CSM door's.
   *
   * <p>Lower half: vanilla stores {@code facing.rotateY()} in bits 0-1 (E0 S1 W2 N3), CSM the
   * facing itself (S0 W1 N2 E3), so it turns back a quarter; open stays bit 4. The facing means
   * the same in both: the way the placer looked, the leaf on the near face swinging in. Upper
   * half: bit 8 and the hinge (bit 1, right) stay; vanilla's powered bit (2) would read as a
   * fitted closer and is cleared, and bit 4 (CSM's reversed swing) is never set.</p>
   *
   * @param meta the vanilla metadata
   *
   * @return CSM's
   */
  public static int doorMeta(int meta) {
    if ((meta & 8) != 0) {
      return 8 | (meta & 1);
    }
    return (meta & 4) | ((meta & 3) + 3) & 3;
  }

  /**
   * A Macaw's window's metadata as a glazing window's: the facing the other way about, centred in
   * the wall. Macaw's facing (N0 S1 W2 E3 in bits 0-1) points at the room, where the placer stood;
   * a glazing window's (S0 W1 N2 E3) points at the outside, where the placer looked.
   *
   * @param meta the Macaw's metadata
   *
   * @return the glazing window's: {@code facing | depth << 2}, depth centred
   */
  public static int windowMeta(int meta) {
    switch (meta & 3) {
      case 0:
        return 0;   // faces the room to the north: the outside is south
      case 1:
        return 2;   // room south, outside north
      case 2:
        return 3;   // room west, outside east
      default:
        return 1;   // room east, outside west
    }
  }

  /**
   * Whether a Macaw's window was open (bit 4).
   *
   * @param meta the Macaw's metadata
   *
   * @return whether it was open
   */
  public static boolean windowOpen(int meta) {
    return (meta & 4) != 0;
  }

  /**
   * A Macaw's block's metadata as its target's.
   *
   * @param target the target
   * @param meta   the Macaw's metadata
   *
   * @return the target's
   */
  public static int meta(Target target, int meta) {
    return target.kind == Kind.DOOR ? doorMeta(meta) : windowMeta(meta);
  }
}
