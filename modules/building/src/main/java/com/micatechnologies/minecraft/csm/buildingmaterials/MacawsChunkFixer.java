package com.micatechnologies.minecraft.csm.buildingmaterials;

import java.util.Collections;
import java.util.Map;
import javax.annotation.Nonnull;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.datafix.IFixableData;
import net.minecraftforge.common.util.Constants;

/**
 * Turns the Macaw's doors and windows in a chunk, as it is read from disk, into the CSM blocks
 * {@link MacawsMigration} maps them to: each cell's block id and metadata, and for a window a
 * glazing window's tile entity (its pattern and open state) and, for a two-tall one, a tick that
 * grows it into the cell above.
 *
 * <p>The old blocks' numeric ids are this world's, recorded when their names went missing
 * ({@link MacawsMigrationHandler}); a chunk is read whether it is in the vanilla layout
 * ({@code Blocks}, {@code Add}, {@code Data}, and RoughlyEnoughIDs' {@code Add2}) or in
 * RoughlyEnoughIDs' palette layout ({@code Palette} of {@code id << 4 | meta}, with
 * {@code Blocks} and {@code Data} holding each cell's palette index).</p>
 *
 * <p>Registered as a Forge data fixer for one mod's blocks, and only while that mod is not
 * installed, so a chunk is stamped as done only once its mod's blocks have been converted (or
 * there were none). One fixer per mod: either can be removed first.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class MacawsChunkFixer implements IFixableData {

  /** The fix version: a chunk stamped below it (or not at all) is converted. */
  public static final int VERSION = 1;

  /** One old block's conversion in this world. */
  public static final class Resolved {

    final MacawsMigration.Target target;
    /** The CSM block's numeric id in this world. */
    final int newId;
    /** The CSM block's registry name, for a scheduled tick. */
    final String blockName;

    public Resolved(MacawsMigration.Target target, int newId, String blockName) {
      this.target = target;
      this.newId = newId;
      this.blockName = blockName;
    }
  }

  private final String namespace;
  /** The glazing window tile entity's id, as a chunk saves it. */
  private volatile String windowTileId = "minecraft:tileentityglazingwindow";
  /** Old numeric id -> conversion, for this mod's blocks in the world being played. */
  private volatile Map<Integer, Resolved> byOldId = Collections.emptyMap();
  /** Whether {@link #byOldId} has been set for the world being played. */
  private volatile boolean ready;
  /**
   * Called on the first chunk read while not {@link #ready}, to set this fixer from what the
   * world's block registry already says (the old names' ids survive as dummy blocks), so no chunk
   * read before the world's load event is stamped unconverted.
   */
  private volatile Runnable resolver;

  /**
   * Constructs a {@link MacawsChunkFixer}.
   *
   * @param namespace the mod whose blocks it converts
   *
   * @since 1.0
   */
  public MacawsChunkFixer(String namespace) {
    this.namespace = namespace;
  }

  /** The mod whose blocks this converts. */
  public String getNamespace() {
    return namespace;
  }

  /**
   * Sets what to convert, for the world now loaded.
   *
   * @param byOldId      old numeric id -> conversion
   * @param windowTileId the glazing window tile entity's id
   */
  public void set(Map<Integer, Resolved> byOldId, String windowTileId) {
    this.windowTileId = windowTileId;
    this.byOldId = byOldId;
    this.ready = true;
  }

  /**
   * Forgets the last world: the next chunk read asks the resolver again.
   */
  public void clear() {
    this.byOldId = Collections.emptyMap();
    this.ready = false;
  }

  /**
   * Sets what resolves this fixer on its first chunk, if nothing has set it yet.
   *
   * @param resolver calls {@link #set} (or leaves the fixer empty)
   */
  public void setResolver(Runnable resolver) {
    this.resolver = resolver;
  }

  @Override
  public int getFixVersion() {
    return VERSION;
  }

  @Override
  @Nonnull
  public NBTTagCompound fixTagCompound(@Nonnull NBTTagCompound compound) {
    Runnable r = resolver;
    if (!ready && r != null) {
      r.run();
    }
    Map<Integer, Resolved> map = byOldId;
    if (map.isEmpty() || !compound.hasKey("Level", Constants.NBT.TAG_COMPOUND)) {
      return compound;
    }
    fixLevel(compound.getCompoundTag("Level"), map, windowTileId);
    return compound;
  }

  /**
   * Converts one chunk's {@code Level} compound in place.
   *
   * @param level        the chunk's {@code Level}
   * @param map          old numeric id -> conversion
   * @param windowTileId the glazing window tile entity's id
   *
   * @return how many cells were converted
   */
  static int fixLevel(NBTTagCompound level, Map<Integer, Resolved> map, String windowTileId) {
    NBTTagList sections = level.getTagList("Sections", Constants.NBT.TAG_COMPOUND);
    int cx = level.getInteger("xPos") << 4;
    int cz = level.getInteger("zPos") << 4;
    int converted = 0;
    for (int i = 0; i < sections.tagCount(); i++) {
      NBTTagCompound section = sections.getCompoundTagAt(i);
      int cy = (section.getByte("Y") & 255) << 4;
      converted += section.hasKey("Palette", Constants.NBT.TAG_INT_ARRAY)
          ? fixPalette(level, section, map, windowTileId, cx, cy, cz)
          : fixVanilla(level, section, map, windowTileId, cx, cy, cz);
    }
    return converted;
  }

  /** A palette section: rewrite the palette's entries, then find the windows' cells. */
  private static int fixPalette(NBTTagCompound level, NBTTagCompound section,
      Map<Integer, Resolved> map, String tileId, int cx, int cy, int cz) {
    int[] palette = section.getIntArray("Palette");
    Resolved[] windowAt = new Resolved[palette.length];
    int[] oldMeta = new int[palette.length];
    boolean any = false;
    boolean windows = false;
    for (int p = 0; p < palette.length; p++) {
      Resolved r = map.get(palette[p] >>> 4);
      if (r == null) {
        continue;
      }
      int meta = palette[p] & 15;
      palette[p] = r.newId << 4 | MacawsMigration.meta(r.target, meta);
      any = true;
      if (r.target.kind == MacawsMigration.Kind.WINDOW) {
        windowAt[p] = r;
        oldMeta[p] = meta;
        windows = true;
      }
    }
    if (!any) {
      return 0;
    }
    section.setIntArray("Palette", palette);
    int count = 0;
    if (windows) {
      byte[] blocks = section.getByteArray("Blocks");
      byte[] data = section.getByteArray("Data");
      for (int n = 0; n < 4096 && n < blocks.length; n++) {
        int index = (blocks[n] & 255) << 4 | nibble(data, n);
        if (index < windowAt.length && windowAt[index] != null) {
          addWindow(level, windowAt[index], oldMeta[index], tileId, cx, cy, cz, n);
          count++;
        }
      }
    }
    return Math.max(count, 1);
  }

  /** A vanilla section: each cell's id from Blocks, Add and Add2, its meta from Data. */
  private static int fixVanilla(NBTTagCompound level, NBTTagCompound section,
      Map<Integer, Resolved> map, String tileId, int cx, int cy, int cz) {
    if (!section.hasKey("Blocks", Constants.NBT.TAG_BYTE_ARRAY)) {
      return 0;
    }
    byte[] blocks = section.getByteArray("Blocks");
    byte[] data = section.getByteArray("Data");
    byte[] add = section.hasKey("Add", Constants.NBT.TAG_BYTE_ARRAY)
        ? section.getByteArray("Add") : null;
    byte[] add2 = section.hasKey("Add2", Constants.NBT.TAG_BYTE_ARRAY)
        ? section.getByteArray("Add2") : null;
    int count = 0;
    for (int n = 0; n < 4096 && n < blocks.length; n++) {
      int id = (blocks[n] & 255) | (add == null ? 0 : nibble(add, n) << 8)
          | (add2 == null ? 0 : nibble(add2, n) << 12);
      Resolved r = map.get(id);
      if (r == null) {
        continue;
      }
      int meta = nibble(data, n);
      int newId = r.newId;
      blocks[n] = (byte) (newId & 255);
      if ((newId >> 8 & 15) != 0 || add != null) {
        if (add == null) {
          add = new byte[2048];
        }
        setNibble(add, n, newId >> 8 & 15);
      }
      if ((newId >> 12 & 15) != 0 || add2 != null) {
        if (add2 == null) {
          add2 = new byte[2048];
        }
        setNibble(add2, n, newId >> 12 & 15);
      }
      setNibble(data, n, MacawsMigration.meta(r.target, meta));
      if (r.target.kind == MacawsMigration.Kind.WINDOW) {
        addWindow(level, r, meta, tileId, cx, cy, cz, n);
      }
      count++;
    }
    if (count > 0) {
      section.setByteArray("Blocks", blocks);
      section.setByteArray("Data", data);
      if (add != null) {
        section.setByteArray("Add", add);
      }
      if (add2 != null) {
        section.setByteArray("Add2", add2);
      }
    }
    return count;
  }

  /** A converted window's tile entity, and a two-tall one's tick to grow. */
  private static void addWindow(NBTTagCompound level, Resolved r, int oldMeta, String tileId,
      int cx, int cy, int cz, int n) {
    int x = cx + (n & 15);
    int y = cy + (n >> 8 & 15);
    int z = cz + (n >> 4 & 15);
    NBTTagCompound te = new NBTTagCompound();
    te.setString("id", tileId);
    te.setInteger("x", x);
    te.setInteger("y", y);
    te.setInteger("z", z);
    te.setByte(TileEntityGlazingWindow.KEY_PATTERN, (byte) r.target.pattern);
    te.setByte(TileEntityGlazingWindow.KEY_OPEN,
        (byte) (MacawsMigration.windowOpen(oldMeta) ? 1 : 0));
    if (r.target.tall) {
      te.setByte(TileEntityGlazingWindow.KEY_GROW, (byte) 1);
    }
    list(level, "TileEntities").appendTag(te);
    if (r.target.tall) {
      NBTTagCompound tick = new NBTTagCompound();
      tick.setString("i", r.blockName);
      tick.setInteger("x", x);
      tick.setInteger("y", y);
      tick.setInteger("z", z);
      tick.setInteger("t", 1);
      tick.setInteger("p", 0);
      list(level, "TileTicks").appendTag(tick);
    }
  }

  private static NBTTagList list(NBTTagCompound level, String key) {
    if (!level.hasKey(key, Constants.NBT.TAG_LIST)) {
      level.setTag(key, new NBTTagList());
    }
    return level.getTagList(key, Constants.NBT.TAG_COMPOUND);
  }

  static int nibble(byte[] arr, int n) {
    int b = arr[n >> 1];
    return (n & 1) == 0 ? b & 15 : b >> 4 & 15;
  }

  static void setNibble(byte[] arr, int n, int value) {
    int i = n >> 1;
    if ((n & 1) == 0) {
      arr[i] = (byte) (arr[i] & 0xF0 | value & 15);
    } else {
      arr[i] = (byte) (arr[i] & 0x0F | (value & 15) << 4);
    }
  }
}
