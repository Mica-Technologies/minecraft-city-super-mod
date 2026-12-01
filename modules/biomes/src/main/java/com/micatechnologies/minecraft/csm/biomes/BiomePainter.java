package com.micatechnologies.minecraft.csm.biomes;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Paints biomes over a box of columns, a few chunks per server tick, and keeps each player's
 * last paint so it can be undone.
 *
 * <p>Everything runs on the server thread from the tick handler: chunks are loaded the ordinary
 * synchronous way and never off-thread (a district-wide FAWE {@code //setbiome} once raced
 * CSM's chunk audits through its async chunk loads, #375). Chunks that were never generated are
 * skipped rather than generated. Each changed chunk is saved (marked dirty) and its new ids sent
 * to the players watching it ({@link BiomeSyncPacket}).</p>
 *
 * @since 2026.12
 */
public final class BiomePainter {

  /** Chunks processed per server tick, across all running jobs. */
  static final int CHUNKS_PER_TICK = 16;

  /** Undo memory per player, in chunks (each holds 256 ints, 1 KiB). */
  static final int UNDO_CHUNK_LIMIT = 16384;

  /** Most columns one paint may cover (about a 4,096 x 4,096 area). */
  static final long MAX_COLUMNS = 4096L * 4096L;

  /** One paint (or undo) in progress. */
  static final class Job {

    final WorldServer world;
    final ICommandSender sender;
    final UUID owner;
    final int minX;
    final int minZ;
    final int maxX;
    final int maxZ;
    /** The biome to paint, or null for an undo (ids come from {@link #restore}). */
    final Biome biome;
    /** Only columns whose current biome passes this are painted; null for every column. */
    final Predicate<Biome> replace;
    final boolean clearSnow;
    /** For an undo: the saved ids by chunk. */
    final Map<Long, int[]> restore;
    final Iterator<Long> chunks;
    final Map<Long, int[]> undo = new LinkedHashMap<>();
    boolean undoOverflow;
    int chunksDone;
    int chunksSkipped;
    int chunksChanged;
    long columnsChanged;
    int snowCleared;
    final int chunksTotal;

    Job(WorldServer world, ICommandSender sender, UUID owner, int minX, int minZ, int maxX,
        int maxZ, Biome biome, Predicate<Biome> replace, boolean clearSnow,
        Map<Long, int[]> restore) {
      this.world = world;
      this.sender = sender;
      this.owner = owner;
      this.minX = minX;
      this.minZ = minZ;
      this.maxX = maxX;
      this.maxZ = maxZ;
      this.biome = biome;
      this.replace = replace;
      this.clearSnow = clearSnow;
      this.restore = restore;
      if (restore != null) {
        this.chunks = restore.keySet().iterator();
        this.chunksTotal = restore.size();
      } else {
        java.util.List<Long> keys = new java.util.ArrayList<>();
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
          for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
            keys.add(ChunkPos.asLong(cx, cz));
          }
        }
        this.chunks = keys.iterator();
        this.chunksTotal = keys.size();
      }
    }
  }

  /** A finished paint, kept for {@code /csm biome undo}. */
  static final class UndoRecord {

    final int dimension;
    final Map<Long, int[]> ids;
    final String description;

    UndoRecord(int dimension, Map<Long, int[]> ids, String description) {
      this.dimension = dimension;
      this.ids = ids;
      this.description = description;
    }
  }

  private static final Deque<Job> JOBS = new ArrayDeque<>();
  private static final Map<UUID, UndoRecord> LAST_PAINT = new HashMap<>();

  /** The server-console sender's undo slot. */
  static final UUID CONSOLE = new UUID(0L, 0L);

  private BiomePainter() {
  }

  static synchronized void submit(Job job) {
    JOBS.addLast(job);
  }

  static synchronized int pendingJobs() {
    return JOBS.size();
  }

  static synchronized UndoRecord takeUndo(UUID owner) {
    return LAST_PAINT.remove(owner);
  }

  /** Forgets every job and undo record (server stopping). */
  static synchronized void reset() {
    JOBS.clear();
    LAST_PAINT.clear();
  }

  /** Runs on the server thread at the end of every tick. */
  public static final class TickHandler {

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
      if (event.phase == TickEvent.Phase.END) {
        tick();
      }
    }
  }

  private static synchronized void tick() {
    int budget = CHUNKS_PER_TICK;
    while (budget > 0 && !JOBS.isEmpty()) {
      Job job = JOBS.peekFirst();
      while (budget > 0 && job.chunks.hasNext()) {
        long key = job.chunks.next();
        processChunk(job, key);
        job.chunksDone++;
        budget--;
        if (job.chunksDone % 1024 == 0 && job.chunks.hasNext()) {
          message(job.sender, TextFormatting.GRAY, String.format("Biome paint: %d of %d chunks...",
              job.chunksDone, job.chunksTotal));
        }
      }
      if (!job.chunks.hasNext()) {
        JOBS.pollFirst();
        finish(job);
      }
    }
  }

  private static void processChunk(Job job, long key) {
    int cx = (int) key;
    int cz = (int) (key >> 32);
    WorldServer world = job.world;
    if (!world.getChunkProvider().isChunkGeneratedAt(cx, cz)) {
      job.chunksSkipped++;
      return;
    }
    Chunk chunk = world.getChunk(cx, cz);
    int[] before = BiomeAccess.read(chunk);
    int[] after;
    if (job.restore != null) {
      after = job.restore.get(key);
    } else {
      after = before.clone();
      int paintId = Biome.getIdForBiome(job.biome);
      int x0 = Math.max(job.minX, cx << 4);
      int x1 = Math.min(job.maxX, (cx << 4) + 15);
      int z0 = Math.max(job.minZ, cz << 4);
      int z1 = Math.min(job.maxZ, (cz << 4) + 15);
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      for (int x = x0; x <= x1; x++) {
        for (int z = z0; z <= z1; z++) {
          int i = (z & 15) << 4 | (x & 15);
          if (job.replace != null) {
            int currentId = before[i];
            Biome current;
            if (currentId < 0) {
              // Not computed yet: ask the chunk, which fills it from the biome provider.
              pos.setPos(x, 64, z);
              current = chunk.getBiome(pos, world.getBiomeProvider());
            } else {
              current = Biome.getBiome(currentId);
            }
            if (current == null || !job.replace.test(current)) {
              continue;
            }
          }
          if (after[i] != paintId) {
            after[i] = paintId;
            job.columnsChanged++;
          }
          if (job.clearSnow) {
            job.snowCleared += clearSnowColumn(world, chunk, x, z);
          }
        }
      }
    }
    if (after == null || java.util.Arrays.equals(before, after)) {
      return;
    }
    if (job.restore != null) {
      for (int i = 0; i < 256; i++) {
        if (before[i] != after[i]) {
          job.columnsChanged++;
        }
      }
    } else if (job.undo.size() < UNDO_CHUNK_LIMIT) {
      job.undo.put(key, before);
    } else {
      job.undoOverflow = true;
    }
    BiomeAccess.write(chunk, after);
    job.chunksChanged++;
    sync(world, cx, cz, after);
  }

  /**
   * Removes natural snow cover from the top of one column: snow layers lying on the highest
   * surface (ground, roof or leaves). Placed snow blocks are left alone; telling a placed one
   * from a natural one needs a look at its neighbours, which the Altodena clean-up did by hand.
   *
   * @return how many snow layers were removed
   */
  private static int clearSnowColumn(WorldServer world, Chunk chunk, int x, int z) {
    int top = chunk.getHeightValue(x & 15, z & 15);
    int removed = 0;
    for (int y = top + 1; y >= Math.max(0, top - 1); y--) {
      BlockPos pos = new BlockPos(x, y, z);
      IBlockState state = chunk.getBlockState(pos);
      if (state.getBlock() == Blocks.SNOW_LAYER) {
        world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
        removed++;
      }
    }
    return removed;
  }

  private static void sync(WorldServer world, int cx, int cz, int[] ids) {
    PlayerChunkMapEntry entry = world.getPlayerChunkMap().getEntry(cx, cz);
    if (entry == null || !entry.isSentToPlayers()) {
      return; // nobody has the chunk; they get the new ids with the chunk itself
    }
    BiomeSyncPacket packet = new BiomeSyncPacket(cx, cz, ids);
    for (EntityPlayerMP player : world.getMinecraftServer().getPlayerList().getPlayers()) {
      if (player.world == world && entry.containsPlayer(player)) {
        CsmBiomes.NETWORK.sendTo(packet, player);
      }
    }
  }

  private static void finish(Job job) {
    if (job.restore != null) {
      message(job.sender, TextFormatting.GREEN, String.format(
          "Undo done: %d columns in %d chunks restored%s.", job.columnsChanged, job.chunksChanged,
          skippedNote(job)));
      return;
    }
    if (!job.undo.isEmpty()) {
      LAST_PAINT.put(job.owner, new UndoRecord(job.world.provider.getDimension(), job.undo,
          nameOf(job.biome)));
    }
    StringBuilder msg = new StringBuilder(String.format(
        "Painted %s: %d columns in %d chunks changed (%d chunks covered)%s.",
        nameOf(job.biome), job.columnsChanged, job.chunksChanged, job.chunksTotal,
        skippedNote(job)));
    if (job.clearSnow) {
      msg.append(String.format(" %d snow layers cleared.", job.snowCleared));
    }
    if (job.undoOverflow) {
      msg.append(" Too big to undo in full: only the first ").append(UNDO_CHUNK_LIMIT)
          .append(" chunks can be restored.");
    }
    message(job.sender, TextFormatting.GREEN, msg.toString());
  }

  private static String skippedNote(Job job) {
    return job.chunksSkipped == 0 ? ""
        : String.format("; %d never-generated chunks skipped", job.chunksSkipped);
  }

  /**
   * A biome's name for chat, safe on a dedicated server: {@code Biome.getBiomeName()} is
   * client-only in 1.12.2 and does not exist there. A city biome gives its display name, any
   * other biome its registry name.
   */
  static String nameOf(Biome biome) {
    if (biome instanceof CityBiome) {
      return ((CityBiome) biome).getSpec().name;
    }
    return String.valueOf(biome.getRegistryName());
  }

  static void message(ICommandSender sender, TextFormatting colour, String text) {
    TextComponentString c = new TextComponentString(text);
    c.getStyle().setColor(colour);
    sender.sendMessage(c);
  }
}
