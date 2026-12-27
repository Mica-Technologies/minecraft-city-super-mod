package com.micatechnologies.minecraft.csm.biomes;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;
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
 * to the players watching it ({@link BiomeSyncPacket}). A chunk the painter loaded itself is queued
 * to unload once it is done with, so a district-wide paint does not pile up loaded chunks until the
 * next autosave.</p>
 *
 * @since 2026.12
 */
public final class BiomePainter {

  /** Most chunks processed per server tick, across all running jobs. */
  static final int CHUNKS_PER_TICK = 16;

  /** No further chunk is started in a tick after this long (each may be read from disk). */
  static final long NANOS_PER_TICK = 8_000_000L;

  /** In an undo record's ids: a column the paint did not change. */
  static final int NOT_PAINTED = Integer.MIN_VALUE;

  /** Undo memory per player, in chunks (each holds 256 ints, 1 KiB). */
  static final int UNDO_CHUNK_LIMIT = 16384;

  /** Most columns one paint may cover (about a 4,096 x 4,096 area). */
  static final long MAX_COLUMNS = 4096L * 4096L;

  /** Largest radius whose square (2r + 1 columns a side) fits in {@link #MAX_COLUMNS}. */
  static final int MAX_RADIUS = 2047;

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
    /** For an undo: the paint to take back. */
    final UndoRecord restore;
    final Iterator<Long> chunks;
    /** The ids this paint replaced by chunk, {@link #NOT_PAINTED} where it changed nothing. */
    final Map<Long, int[]> undo = new LinkedHashMap<>();
    /** Chunks this job had to load and has not let go of yet. */
    final Set<Long> held = new HashSet<>();
    final SnowClearer.Cleared snowCleared = new SnowClearer.Cleared();
    int lastChunkX = Integer.MIN_VALUE;
    boolean undoOverflow;
    int chunksDone;
    int chunksSkipped;
    int chunksChanged;
    long columnsChanged;
    final SnowClearer.Result snow = new SnowClearer.Result();
    final int chunksTotal;

    Job(WorldServer world, ICommandSender sender, UUID owner, int minX, int minZ, int maxX,
        int maxZ, Biome biome, Predicate<Biome> replace, boolean clearSnow,
        UndoRecord restore) {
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
        this.chunks = restore.ids.keySet().iterator();
        this.chunksTotal = restore.ids.size();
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
    /** The replaced ids by chunk, {@link #NOT_PAINTED} where the paint changed nothing. */
    final Map<Long, int[]> ids;
    final int paintedId;
    final String description;

    UndoRecord(int dimension, Map<Long, int[]> ids, int paintedId, String description) {
      this.dimension = dimension;
      this.ids = ids;
      this.paintedId = paintedId;
      this.description = description;
    }

    static UndoRecord of(Job paint) {
      return new UndoRecord(paint.world.provider.getDimension(), paint.undo,
          Biome.getIdForBiome(paint.biome), nameOf(paint.biome));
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

  /**
   * Stops a sender's newest paint that has not finished, whether it is running or still queued.
   *
   * @param owner the sender's undo slot
   *
   * @return the stopped paint, whose {@link Job#undo} holds what it had changed; null if none
   */
  static synchronized Job cancelPaint(UUID owner) {
    Iterator<Job> newestFirst = JOBS.descendingIterator();
    while (newestFirst.hasNext()) {
      Job job = newestFirst.next();
      if (job.restore == null && job.owner.equals(owner)) {
        newestFirst.remove();
        releaseAll(job);
        return job;
      }
    }
    return null;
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
    long start = System.nanoTime();
    while (budget > 0 && !JOBS.isEmpty()) {
      Job job = JOBS.peekFirst();
      while (budget > 0 && job.chunks.hasNext()) {
        long key = job.chunks.next();
        processChunk(job, key);
        job.chunksDone++;
        budget = System.nanoTime() - start < NANOS_PER_TICK ? budget - 1 : 0;
        if (job.chunksDone % 1024 == 0 && job.chunks.hasNext()) {
          message(job.sender, TextFormatting.GRAY, String.format("Biome paint: %d of %d chunks...",
              job.chunksDone, job.chunksTotal));
        }
      }
      if (!job.chunks.hasNext()) {
        JOBS.pollFirst();
        releaseAll(job);
        finish(job);
      }
    }
  }

  private static void processChunk(Job job, long key) {
    int cx = (int) key;
    int cz = (int) (key >> 32);
    WorldServer world = job.world;
    Chunk chunk = load(job, cx, cz);
    if (chunk == null) {
      job.chunksSkipped++;
      return;
    }
    if (job.clearSnow) {
      // Whether snow is natural depends on what is around it, so have the neighbours in first
      for (int dx = -1; dx <= 1; dx++) {
        for (int dz = -1; dz <= 1; dz++) {
          load(job, cx + dx, cz + dz);
        }
      }
    }
    release(job, cx, cz);
    int[] before = BiomeAccess.read(chunk);
    int[] after;
    if (job.restore != null) {
      after = restored(before, job.restore.ids.get(key), job.restore.paintedId);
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
            SnowClearer.clearColumn(world, chunk, x, z, job.snow, job.snowCleared);
          }
        }
      }
    }
    if (java.util.Arrays.equals(before, after)) {
      return;
    }
    if (job.restore != null) {
      for (int i = 0; i < 256; i++) {
        if (before[i] != after[i]) {
          job.columnsChanged++;
        }
      }
    } else if (job.undo.size() < UNDO_CHUNK_LIMIT) {
      job.undo.put(key, replacedIds(before, after));
    } else {
      job.undoOverflow = true;
    }
    BiomeAccess.write(chunk, after);
    job.chunksChanged++;
    sync(world, cx, cz, after);
  }

  /** The ids a paint replaced, with {@link #NOT_PAINTED} for the columns it left alone. */
  static int[] replacedIds(int[] before, int[] after) {
    int[] replaced = new int[before.length];
    for (int i = 0; i < before.length; i++) {
      replaced[i] = before[i] == after[i] ? NOT_PAINTED : before[i];
    }
    return replaced;
  }

  /**
   * A chunk's ids with a paint taken back: only columns the paint changed that still hold its
   * biome, so anything painted over them since stays.
   *
   * @param current   the chunk's ids now
   * @param replaced  the ids the paint replaced ({@link #replacedIds})
   * @param paintedId the biome it painted
   *
   * @return the ids to store
   */
  static int[] restored(int[] current, int[] replaced, int paintedId) {
    int[] ids = current.clone();
    for (int i = 0; i < ids.length; i++) {
      if (replaced[i] != NOT_PAINTED && ids[i] == paintedId) {
        ids[i] = replaced[i];
      }
    }
    return ids;
  }

  /** A chunk, loaded if need be; null if it was never generated. */
  private static Chunk load(Job job, int cx, int cz) {
    ChunkProviderServer provider = job.world.getChunkProvider();
    long key = ChunkPos.asLong(cx, cz);
    Chunk chunk = provider.loadedChunks.get(key);
    boolean leaving = chunk == null || chunk.unloadQueued;
    if (chunk == null && !provider.isChunkGeneratedAt(cx, cz)) {
      return null;
    }
    chunk = provider.loadChunk(cx, cz); // also takes a loaded one off the unload queue
    if (chunk != null && leaving) {
      job.held.add(key);
    }
    return chunk;
  }

  /**
   * Lets go of the chunks the job is past. The one in hand is kept, so a dimension with nobody in it
   * always has a chunk loaded and is not unloaded under the job; clearing snow keeps the rows its
   * next chunks look at too.
   */
  private static void release(Job job, int cx, int cz) {
    if (job.clearSnow) {
      if (cx == job.lastChunkX) {
        return;
      }
      job.lastChunkX = cx;
      job.snowCleared.forgetWestOf(cx - 1);
    }
    long inHand = ChunkPos.asLong(cx, cz);
    job.held.removeIf(key -> {
      if (key == inHand || (job.clearSnow && (int) (long) key >= cx - 1)) {
        return false;
      }
      queueUnload(job.world, key);
      return true;
    });
  }

  private static void releaseAll(Job job) {
    for (long key : job.held) {
      queueUnload(job.world, key);
    }
    job.held.clear();
  }

  private static void queueUnload(WorldServer world, long key) {
    int cx = (int) key;
    int cz = (int) (key >> 32);
    Chunk chunk = world.getChunkProvider().loadedChunks.get(key);
    if (chunk != null && !world.getPlayerChunkMap().contains(cx, cz)) {
      world.getChunkProvider().queueUnload(chunk);
    }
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
      LAST_PAINT.put(job.owner, UndoRecord.of(job));
    }
    StringBuilder msg = new StringBuilder(String.format(
        "Painted %s: %d columns in %d chunks changed (%d chunks covered)%s.",
        nameOf(job.biome), job.columnsChanged, job.chunksChanged, job.chunksTotal,
        skippedNote(job)));
    if (job.clearSnow) {
      msg.append(String.format(" Snow cleared: %d layers and %d natural snow blocks", job.snow.layers,
          job.snow.blocksCleared));
      if (job.snow.blocksKept > 0) {
        msg.append(String.format("; %d snow blocks kept as built (touching a non-terrain block, or in"
            + " a straight placed line)", job.snow.blocksKept));
      }
      msg.append('.');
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
