package com.micatechnologies.minecraft.csm.biomes;

import java.lang.reflect.Method;
import net.minecraft.world.chunk.Chunk;

/**
 * Reads and writes a chunk's 16 x 16 biome ids, whether or not RoughlyEnoughIDs is installed.
 *
 * <p>Vanilla stores a chunk's biomes as 256 bytes, so it cannot hold an id above 255. With
 * every climate on, CSM: Biomes needs ~205 ids on top of vanilla's and other mods', which is
 * why a full install requires RoughlyEnoughIDs (mod id {@code jeid}). RoughlyEnoughIDs stores
 * ints instead and publishes {@code tff.reid.api.BiomeApi} for reading and writing them; this
 * class calls that API by reflection so CSM needs no compile-time dependency on it, and falls
 * back to the vanilla byte array without it.</p>
 *
 * <p>Index layout (both stores): {@code (z & 15) << 4 | (x & 15)}. An entry of -1 (255 in the
 * vanilla bytes) means "not computed yet"; the game fills it from the world's biome provider on
 * first use. Undo keeps those entries as they were.</p>
 *
 * @since 2026.12
 */
final class BiomeAccess {

  private static final Object REID_API;
  private static final Method REID_GET_ACCESSOR;
  private static final Method REID_ACCESSOR_GET_BIOMES;
  private static final Method REID_REPLACE_BIOMES;

  static {
    Object api = null;
    Method getAccessor = null;
    Method accessorGetBiomes = null;
    Method replaceBiomes = null;
    try {
      Class<?> apiClass = Class.forName("tff.reid.api.BiomeApi");
      Class<?> accessorClass = Class.forName("tff.reid.api.biome.BiomeAccessor");
      api = apiClass.getField("INSTANCE").get(null);
      getAccessor = apiClass.getMethod("getBiomeAccessor", Chunk.class);
      accessorGetBiomes = accessorClass.getMethod("getBiomes");
      replaceBiomes = apiClass.getMethod("replaceBiomes", Chunk.class, int[].class);
    } catch (ReflectiveOperationException | LinkageError e) {
      api = null;
    }
    REID_API = api;
    REID_GET_ACCESSOR = getAccessor;
    REID_ACCESSOR_GET_BIOMES = accessorGetBiomes;
    REID_REPLACE_BIOMES = replaceBiomes;
  }

  private BiomeAccess() {
  }

  /** @return whether biome ids above 255 can be stored (RoughlyEnoughIDs' API was found) */
  static boolean extendedIds() {
    return REID_API != null;
  }

  /**
   * @param chunk the chunk
   *
   * @return a copy of the chunk's 256 biome ids
   */
  static int[] read(Chunk chunk) {
    if (REID_API != null) {
      try {
        Object accessor = REID_GET_ACCESSOR.invoke(REID_API, chunk);
        return ((int[]) REID_ACCESSOR_GET_BIOMES.invoke(accessor)).clone();
      } catch (ReflectiveOperationException e) {
        throw new IllegalStateException("RoughlyEnoughIDs' biome API failed", e);
      }
    }
    byte[] bytes = chunk.getBiomeArray();
    int[] ids = new int[bytes.length];
    for (int i = 0; i < bytes.length; i++) {
      int id = bytes[i] & 255;
      ids[i] = id == 255 ? -1 : id;
    }
    return ids;
  }

  /**
   * Replaces the chunk's 256 biome ids and marks it dirty so the change is saved.
   *
   * @param chunk the chunk
   * @param ids   the new ids (-1 = not computed yet)
   *
   * @throws IllegalArgumentException without RoughlyEnoughIDs, for an id above 254
   */
  static void write(Chunk chunk, int[] ids) {
    if (REID_API != null) {
      try {
        REID_REPLACE_BIOMES.invoke(REID_API, chunk, ids.clone());
      } catch (ReflectiveOperationException e) {
        throw new IllegalStateException("RoughlyEnoughIDs' biome API failed", e);
      }
    } else {
      byte[] bytes = chunk.getBiomeArray();
      for (int i = 0; i < bytes.length; i++) {
        int id = ids[i];
        if (id > 254) {
          throw new IllegalArgumentException(
              "biome id " + id + " needs RoughlyEnoughIDs to be stored in a chunk");
        }
        bytes[i] = (byte) (id < 0 ? 255 : id);
      }
    }
    chunk.markDirty();
  }
}
