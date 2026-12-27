package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/**
 * Whether a position's chunk is really there, on either side.
 *
 * <p>{@link World#isBlockLoaded(BlockPos)} is the right test on the server and the wrong one on
 * the client: the client's chunk provider answers for a chunk it has never been sent with a blank,
 * empty chunk, which counts as loaded, and every block in it reads as air. Code that runs on the
 * client and asks "is the device still there?" then calls everything past the player's view
 * missing (#260). This treats that blank chunk as not loaded.</p>
 *
 * <p>Also the redstone test for code that must not load chunks.</p>
 *
 * @since 2026.10
 */
public final class CsmChunks {

  private CsmChunks() {
  }

  /**
   * Whether the chunk holding {@code pos} is loaded and holds real data.
   *
   * @param world the world, either side
   * @param pos   the position
   *
   * @return {@code true} if the block there can be trusted
   */
  public static boolean isReallyLoaded(World world, BlockPos pos) {
    if (!world.isBlockLoaded(pos)) {
      return false;
    }
    if (!world.isRemote) {
      return true;
    }
    Chunk chunk = world.getChunkProvider().getLoadedChunk(pos.getX() >> 4, pos.getZ() >> 4);
    return chunk != null && !chunk.isEmpty();
  }

  /**
   * Whether the block at {@code pos} gets redstone power, without ever loading a chunk.
   *
   * @param world the world
   * @param pos   the position
   *
   * @return {@code true} if it is powered, {@code false} if it is not or part of its surroundings
   *     is not loaded
   */
  public static boolean isBlockPoweredIfLoaded(World world, BlockPos pos) {
    return isBlockPoweredIfLoaded(world, pos, false);
  }

  /**
   * Whether the block at {@code pos} gets redstone power, without ever loading a chunk. A block
   * that remembers its power should pass what it last saw as {@code ifUnknown}, or a neighbouring
   * chunk unloading would look like the signal ending.
   *
   * <p>{@link World#isBlockPowered} reads the six neighbours, and through a solid neighbour the
   * blocks beyond it, so everything within two blocks has to be loaded.</p>
   *
   * @param world     the world
   * @param pos       the position
   * @param ifUnknown the answer when part of the surroundings is not loaded
   *
   * @return whether it is powered, or {@code ifUnknown}
   */
  public static boolean isBlockPoweredIfLoaded(World world, BlockPos pos, boolean ifUnknown) {
    return world.isAreaLoaded(pos, 2) ? world.isBlockPowered(pos) : ifUnknown;
  }
}
