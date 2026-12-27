package com.micatechnologies.minecraft.csm.codeutils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagLongArray;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

/**
 * Utility methods for serialization and deserialization of Minecraft NBT data.
 *
 * @author Mica Technologies
 * @version 1.0
 * @since 2023.2.0
 */
public class SerializationUtils {
  // region: Static Methods

  /**
   * Gets a {@link BlockPos} from the given {@link NBTTagCompound} and {@link String} key. If the
   * {@link NBTTagCompound} is null or does not contain the given key, null is returned.
   *
   * @param compound The {@link NBTTagCompound} to get the {@link BlockPos} from.
   * @param nbtKey   The {@link String} key to get the {@link BlockPos} from.
   *
   * @return A {@link BlockPos} from the given {@link NBTTagCompound} and {@link String} key. If the
   *     {@link NBTTagCompound} is null or does not contain the given key, null is returned.
   *
   * @since 1.0
   */
  public static BlockPos getBlockPosFromNBTOrNull(NBTTagCompound compound, String nbtKey) {
    BlockPos returnVal = null;
    if (compound != null && compound.hasKey(nbtKey)) {
      returnVal = BlockPos.fromLong(compound.getLong(nbtKey));
    }
    return returnVal;
  }

  /**
   * Sets the given {@link BlockPos} in the given {@link NBTTagCompound} with the given
   * {@link String} key. If the {@link BlockPos} is null, the key is removed from the
   * {@link NBTTagCompound}.
   *
   * @param compound The {@link NBTTagCompound} to set the {@link BlockPos} in.
   * @param nbtKey   The {@link String} key to set the {@link BlockPos} in.
   * @param blockPos The {@link BlockPos} to set in the {@link NBTTagCompound}. If null, the key is
   *                 removed from the {@link NBTTagCompound}.
   *
   * @since 1.0
   */
  public static void setBlockPosInNBTOrRemoveIfNull(NBTTagCompound compound, String nbtKey,
      BlockPos blockPos) {
    if (blockPos != null) {
      compound.setLong(nbtKey, blockPos.toLong());
    } else {
      compound.removeTag(nbtKey);
    }
  }

  /**
   * Gets a {@link NBTTagLongArray} of serialized {@link BlockPos} long values from the given
   * {@link List} of {@link BlockPos}es.
   *
   * @param list The {@link List} of {@link BlockPos}es to serialize.
   *
   * @return A {@link NBTTagLongArray} of serialized {@link BlockPos} long values from the given
   *     {@link List} of {@link BlockPos}es.
   *
   * @since 1.0
   */
  public static NBTTagLongArray getBlockPosNBTArrayFromBlockPosList(List<BlockPos> list) {
    // Convert list of block pos to longs
    long[] longs = list.stream().mapToLong(BlockPos::toLong).toArray();
    return new NBTTagLongArray(longs);
  }

  /**
   * Gets a {@link List} of {@link BlockPos}es from the given {@link NBTBase} containing serialized
   * {@link BlockPos} long values.
   *
   * @param nbtBase The {@link NBTBase} containing serialized {@link BlockPos} long values to
   *                deserialize.
   *
   * @return A {@link List} of {@link BlockPos}es from the given {@link NBTBase} containing
   *     serialized {@link BlockPos} long values.
   *
   * @since 1.0
   */
  public static List<BlockPos> getBlockPosListFromBlockPosNBTArray(NBTBase nbtBase) {
    List<BlockPos> returnList;
    if (!(nbtBase instanceof NBTTagLongArray)) {
      returnList = new ArrayList<>();
    } else {
      long[] blockPosLongArray = ObfuscationReflectionHelper.getPrivateValue(NBTTagLongArray.class,
          (NBTTagLongArray) nbtBase, 0);
      blockPosLongArray = blockPosLongArray == null ? new long[0] : blockPosLongArray;
      returnList = new ArrayList<>(blockPosLongArray.length);
      for (long blockPosLong : blockPosLongArray) {
        returnList.add(BlockPos.fromLong(blockPosLong));
      }
    }
    return returnList;
  }

  /**
   * Writes longs as one int array, two ints each and the high half first. This version's NBT can
   * hold a long array but not read one back.
   *
   * @param compound the compound to write to
   * @param key      the key
   * @param values   the longs
   *
   * @since 2026.12
   */
  public static void setLongs(NBTTagCompound compound, String key, long[] values) {
    int[] ints = new int[values.length * 2];
    for (int i = 0; i < values.length; i++) {
      ints[2 * i] = (int) (values[i] >>> 32);
      ints[2 * i + 1] = (int) values[i];
    }
    compound.setIntArray(key, ints);
  }

  /**
   * Reads what {@link #setLongs} writes.
   *
   * @param compound the compound to read from
   * @param key      the key
   *
   * @return the longs, none if the key is not there
   *
   * @since 2026.12
   */
  public static long[] getLongs(NBTTagCompound compound, String key) {
    int[] ints = compound.getIntArray(key);
    long[] values = new long[ints.length / 2];
    for (int i = 0; i < values.length; i++) {
      values[i] = ((long) ints[2 * i] << 32) | (ints[2 * i + 1] & 0xFFFFFFFFL);
    }
    return values;
  }

  /**
   * Writes positions as {@link #setLongs} does, each as {@link BlockPos#toLong}.
   *
   * @param compound  the compound to write to
   * @param key       the key
   * @param positions the positions
   *
   * @since 2026.12
   */
  public static void setPositionLongs(NBTTagCompound compound, String key,
      Collection<BlockPos> positions) {
    setLongs(compound, key, positions.stream().mapToLong(BlockPos::toLong).toArray());
  }

  /**
   * Reads what {@link #setPositionLongs} writes.
   *
   * @param compound the compound to read from
   * @param key      the key
   *
   * @return the positions in their saved order, repeats included, in a new list
   *
   * @since 2026.12
   */
  public static List<BlockPos> getPositionLongs(NBTTagCompound compound, String key) {
    long[] longs = getLongs(compound, key);
    List<BlockPos> positions = new ArrayList<>(longs.length);
    for (long l : longs) {
      positions.add(BlockPos.fromLong(l));
    }
    return positions;
  }

  /**
   * Writes positions as one int array, x, y and z in turn.
   *
   * @param compound  the compound to write to
   * @param key       the key
   * @param positions the positions
   *
   * @since 2026.12
   */
  public static void setPositionInts(NBTTagCompound compound, String key,
      Collection<BlockPos> positions) {
    int[] ints = new int[positions.size() * 3];
    int i = 0;
    for (BlockPos pos : positions) {
      ints[i++] = pos.getX();
      ints[i++] = pos.getY();
      ints[i++] = pos.getZ();
    }
    compound.setIntArray(key, ints);
  }

  /**
   * Reads what {@link #setPositionInts} writes.
   *
   * @param compound the compound to read from
   * @param key      the key
   *
   * @return the positions in their saved order, repeats included, in a new list
   *
   * @since 2026.12
   */
  public static List<BlockPos> getPositionInts(NBTTagCompound compound, String key) {
    int[] ints = compound.getIntArray(key);
    List<BlockPos> positions = new ArrayList<>(ints.length / 3);
    for (int i = 0; i + 2 < ints.length; i += 3) {
      positions.add(new BlockPos(ints[i], ints[i + 1], ints[i + 2]));
    }
    return positions;
  }

  /**
   * The world's saved data of one kind, made and stored if there is none yet. Server side.
   *
   * @param storage {@code world.getPerWorldStorage()} for data of one dimension,
   *                {@code world.getMapStorage()} for data all dimensions share
   * @param type    the data's class, which needs a public constructor taking its name
   * @param name    the name it is saved under
   * @param create  that constructor, as {@code Type::new}
   *
   * @return the data
   *
   * @since 2026.12
   */
  public static <T extends WorldSavedData> T getSavedData(MapStorage storage, Class<T> type,
      String name, Function<String, T> create) {
    T data = type.cast(storage.getOrLoadData(type, name));
    if (data == null) {
      data = create.apply(name);
      storage.setData(name, data);
    }
    return data;
  }

  // endregion
}
