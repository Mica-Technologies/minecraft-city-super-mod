package com.micatechnologies.minecraft.csm.healthcare;

import com.micatechnologies.minecraft.csm.healthcare.codeblue.CodeBlueNetwork;
import com.micatechnologies.minecraft.csm.healthcare.nursecall.NurseCallNetwork;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Brings the nurse call and code blue blocks of a chunk up to date when it loads.
 *
 * <p>An alarm that starts or ends changes only the blocks that are loaded. The rest kept their old
 * state, so an annunciator chimed for a code long reset and a call device stayed calling. Chunks
 * are noted as they load and looked at in the world's next tick, on the server thread: a world
 * editor may load a chunk on a thread of its own, and changing blocks while a chunk is still
 * loading is not safe.</p>
 *
 * @since 2026.12
 */
public final class HealthcareLinkCatchUp {

  /** Chunks loaded since the last tick, by dimension. */
  private static final Map<Integer, Set<Long>> LOADED = new ConcurrentHashMap<>();

  private HealthcareLinkCatchUp() {
  }

  /** Starts listening for chunks loading. */
  public static void register() {
    MinecraftForge.EVENT_BUS.register(HealthcareLinkCatchUp.class);
  }

  @SubscribeEvent
  public static void onChunkLoad(ChunkEvent.Load event) {
    World world = event.getWorld();
    if (!world.isRemote) {
      LOADED.computeIfAbsent(world.provider.getDimension(), d -> ConcurrentHashMap.newKeySet())
          .add(ChunkPos.asLong(event.getChunk().x, event.getChunk().z));
    }
  }

  @SubscribeEvent
  public static void onWorldUnload(WorldEvent.Unload event) {
    if (!event.getWorld().isRemote) {
      LOADED.remove(event.getWorld().provider.getDimension());
    }
  }

  @SubscribeEvent
  public static void onWorldTick(TickEvent.WorldTickEvent event) {
    if (event.phase != TickEvent.Phase.END || event.world.isRemote) {
      return;
    }
    Set<Long> loaded = LOADED.get(event.world.provider.getDimension());
    if (loaded == null || loaded.isEmpty()) {
      return;
    }
    NurseCallNetwork nurseCall = NurseCallNetwork.get(event.world);
    CodeBlueNetwork codeBlue = CodeBlueNetwork.get(event.world);
    // A concurrent set, so a chunk loading meanwhile can only add one more to look at.
    for (Iterator<Long> it = loaded.iterator(); it.hasNext(); ) {
      long chunk = it.next();
      it.remove();
      nurseCall.catchUp(event.world, chunk);
      codeBlue.catchUp(event.world, chunk);
    }
  }

  /**
   * Sorts positions by the chunks they depend on: the one each is in, and any within two blocks of
   * it, since whether a block is powered can only be told with those loaded too.
   *
   * @param positions positions, as longs
   *
   * @return the positions depending on each chunk, by {@link ChunkPos#asLong}
   */
  public static Map<Long, List<BlockPos>> byChunk(Collection<Long> positions) {
    Map<Long, List<BlockPos>> out = new HashMap<>();
    for (long l : positions) {
      BlockPos pos = BlockPos.fromLong(l);
      Set<Long> chunks = new HashSet<>();
      for (int dx = -2; dx <= 2; dx += 2) {
        for (int dz = -2; dz <= 2; dz += 2) {
          chunks.add(ChunkPos.asLong(pos.getX() + dx >> 4, pos.getZ() + dz >> 4));
        }
      }
      for (long chunk : chunks) {
        out.computeIfAbsent(chunk, k -> new ArrayList<>()).add(pos);
      }
    }
    return out;
  }
}
