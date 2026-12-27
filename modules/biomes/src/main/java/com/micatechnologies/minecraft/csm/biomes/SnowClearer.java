package com.micatechnologies.minecraft.csm.biomes;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockOre;
import net.minecraft.block.BlockRedstoneOre;
import net.minecraft.block.BlockVine;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/**
 * Clears natural snow from one column for {@code /csm biome set ... clearsnow}: the snow layers on
 * the surface, and the solid snow blocks that weather piled up (Weather 2 Remastered's drifts) but
 * not snow someone built with.
 *
 * <p>A snow block counts as natural only when all 26 blocks around it are terrain (see
 * {@link #isTerrain}) and it is not part of a long straight placed line. Anything else touching it
 * (a road, a wall, a roof, any CSM block) marks it as built, and it stays. This is the rule the
 * Altodena clean-up used by hand in 2026-11, where it kept every placed snow surface and white line
 * and removed 5,199 drift blocks.</p>
 *
 * <p>A natural snow stack is replaced so the ground keeps its height: on the surface it becomes dirt
 * topped with grass, or air where it sat on grass, plants or water; buried under something it
 * becomes dirt. Like snow layers, cleared snow is not part of a paint's undo.</p>
 *
 * @since 2026.12
 */
final class SnowClearer {

  /** How far below the surface a column is searched for snow blocks. */
  static final int DEPTH = 16;

  /** A straight run of snow at least this long and at most {@link #LINE_WIDTH} wide is placed. */
  static final int LINE_LENGTH = 12;

  static final int LINE_WIDTH = 3;

  /** What one column gave up. */
  static final class Result {

    int layers;
    int blocksCleared;
    int blocksKept;
  }

  /**
   * The snow blocks a paint has cleared so far. The line test still counts them as snow, so what is
   * kept depends on the shape of the snow and not on the order the columns are visited in.
   */
  static final class Cleared {

    private final Map<Long, LongSet> byChunk = new HashMap<>();

    void add(BlockPos pos) {
      byChunk.computeIfAbsent(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4),
          k -> new LongOpenHashSet()).add(pos.toLong());
    }

    boolean contains(BlockPos pos) {
      LongSet set = byChunk.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
      return set != null && set.contains(pos.toLong());
    }

    /** Drops chunks west of {@code chunkX}: a run reaches less than one chunk back. */
    void forgetWestOf(int chunkX) {
      byChunk.keySet().removeIf(key -> (int) (long) key < chunkX);
    }
  }

  private SnowClearer() {
  }

  static void clearColumn(World world, Chunk chunk, int x, int z, Result result,
      Cleared cleared) {
    int top = chunk.getHeightValue(x & 15, z & 15);
    BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    // Snow layers on the surface (ground, roof or leaves).
    for (int y = Math.min(255, top + 1); y >= Math.max(0, top - 1); y--) {
      pos.setPos(x, y, z);
      if (chunk.getBlockState(pos).getBlock() == Blocks.SNOW_LAYER) {
        world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
        result.layers++;
      }
    }

    // Solid snow blocks near the surface, top down, grouped into stacks.
    List<int[]> stacks = new ArrayList<>();
    int[] current = null;
    for (int y = Math.min(255, top); y >= Math.max(1, top - DEPTH); y--) {
      pos.setPos(x, y, z);
      if (chunk.getBlockState(pos).getBlock() != Blocks.SNOW) {
        current = null;
        continue;
      }
      if (!isNatural(world, pos.toImmutable(), cleared)) {
        result.blocksKept++;
        current = null;
        continue;
      }
      if (current != null && current[0] == y + 1) {
        current[0] = y; // extend the stack downwards: [bottom, top]
      } else {
        current = new int[]{y, y};
        stacks.add(current);
      }
    }

    for (int[] stack : stacks) {
      int bottom = stack[0];
      int stackTop = stack[1];
      IBlockState above = world.getBlockState(new BlockPos(x, stackTop + 1, z));
      IBlockState below = world.getBlockState(new BlockPos(x, bottom - 1, z));
      boolean open = above.getBlock().isAir(above, world, new BlockPos(x, stackTop + 1, z))
          || above.getBlock() instanceof BlockBush;
      for (int y = bottom; y <= stackTop; y++) {
        IBlockState with;
        if (!open) {
          with = Blocks.DIRT.getDefaultState();
        } else if (sitsOnSurface(below)) {
          with = Blocks.AIR.getDefaultState();
        } else {
          with = y == stackTop ? Blocks.GRASS.getDefaultState() : Blocks.DIRT.getDefaultState();
        }
        BlockPos at = new BlockPos(x, y, z);
        world.setBlockState(at, with, 2);
        cleared.add(at);
        result.blocksCleared++;
      }
    }
  }

  /** A stack on one of these was a pile on the ground: removing it leaves the ground as it was. */
  private static boolean sitsOnSurface(IBlockState below) {
    Block b = below.getBlock();
    Material m = below.getMaterial();
    return b == Blocks.GRASS || b == Blocks.MYCELIUM || b == Blocks.GRASS_PATH
        || m == Material.AIR || m == Material.WATER || m == Material.PLANTS || m == Material.VINE
        || b instanceof BlockBush;
  }

  /** Whether the snow block at pos was left by the weather rather than placed. */
  static boolean isNatural(World world, BlockPos pos, Cleared cleared) {
    for (int dx = -1; dx <= 1; dx++) {
      for (int dy = -1; dy <= 1; dy++) {
        for (int dz = -1; dz <= 1; dz++) {
          if (dx == 0 && dy == 0 && dz == 0) {
            continue;
          }
          BlockPos n = pos.add(dx, dy, dz);
          if (n.getY() < 0 || n.getY() > 255) {
            continue;
          }
          if (!world.isBlockLoaded(n)) {
            return false; // can't tell: keep it
          }
          if (!isTerrain(world.getBlockState(n))) {
            return false;
          }
        }
      }
    }
    return !inPlacedLine(world, pos, cleared);
  }

  /**
   * Terrain a natural snow drift can touch: air, snow, ice, earth, sand, clay, natural stone and
   * ores, logs, leaves, plants and water, vanilla's or another mod's of the same kind (by material,
   * class or block). Built materials (planks, bricks, concrete, glass, metal, any road or CSM
   * block) are not terrain.
   */
  static boolean isTerrain(IBlockState state) {
    Block b = state.getBlock();
    if (b == Blocks.CONCRETE_POWDER) {
      return false; // sand material, but placed
    }
    Material m = state.getMaterial();
    if (m == Material.AIR || m == Material.SNOW || m == Material.CRAFTED_SNOW || m == Material.ICE
        || m == Material.PACKED_ICE || m == Material.GROUND || m == Material.GRASS
        || m == Material.SAND || m == Material.CLAY || m == Material.LEAVES
        || m == Material.PLANTS || m == Material.VINE || m == Material.WATER) {
      return true;
    }
    if (b instanceof BlockLog || b instanceof BlockLeaves || b instanceof BlockBush
        || b instanceof BlockVine || b instanceof BlockOre || b instanceof BlockRedstoneOre) {
      return true;
    }
    return b == Blocks.STONE || b == Blocks.COBBLESTONE || b == Blocks.MOSSY_COBBLESTONE
        || b == Blocks.GRAVEL || b == Blocks.SANDSTONE || b == Blocks.RED_SANDSTONE
        || b == Blocks.HARDENED_CLAY || b == Blocks.STAINED_HARDENED_CLAY || b == Blocks.BEDROCK
        || b == Blocks.MONSTER_EGG;
  }

  /**
   * A straight run of snow blocks at least {@link #LINE_LENGTH} long along x or z and at most
   * {@link #LINE_WIDTH} wide across it, at this height: a painted white line or a low wall, not a
   * drift (drifts pile against walls and spread, they do not run dead straight).
   */
  static boolean inPlacedLine(World world, BlockPos pos, Cleared cleared) {
    int alongX = run(world, pos, 1, 0, cleared) + run(world, pos, -1, 0, cleared) + 1;
    int alongZ = run(world, pos, 0, 1, cleared) + run(world, pos, 0, -1, cleared) + 1;
    return (alongX >= LINE_LENGTH && alongZ <= LINE_WIDTH)
        || (alongZ >= LINE_LENGTH && alongX <= LINE_WIDTH);
  }

  private static int run(World world, BlockPos pos, int dx, int dz, Cleared cleared) {
    int n = 0;
    BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
    for (int i = 1; i < LINE_LENGTH; i++) {
      p.setPos(pos.getX() + dx * i, pos.getY(), pos.getZ() + dz * i);
      if (!world.isBlockLoaded(p)
          || world.getBlockState(p).getBlock() != Blocks.SNOW && !cleared.contains(p)) {
        break;
      }
      n++;
    }
    return n;
  }
}
