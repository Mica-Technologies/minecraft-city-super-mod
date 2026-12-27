package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.CsmSectionPalette;
import com.micatechnologies.minecraft.csm.codeutils.CsmServerThread;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Turns the Kidde smoke alarm and the Nest Protect already placed in a world to the facing
 * convention every other fire alarm device uses, once per chunk.
 *
 * <p>Until 2026-12 these two were drawn as a plate already lying on the ceiling of their cell, so
 * a horizontal facing (meta 2-5) was their ceiling mount and facing {@code DOWN} (meta 0) stood
 * them up as a plate on a wall: the opposite of every detector, strobe and speaker, where
 * {@code DOWN} is the ceiling. Their models now have the usual back plate at the block's south face,
 * so {@code DOWN} is the ceiling for them too. A block placed before then keeps the metadata it was
 * saved with and would turn over, so each one is rewritten to the facing that draws it where it
 * was:</p>
 *
 * <ul>
 *   <li>north, south, west or east (the old ceiling mount) becomes {@code DOWN};</li>
 *   <li>{@code DOWN} (the old plate on the north side of its cell) becomes {@code SOUTH};</li>
 *   <li>{@code UP} (the old plate on the south side) becomes {@code NORTH}.</li>
 * </ul>
 *
 * <p>A chunk saved by this version carries the {@link #MARK} key, so it is never converted twice
 * (a converted horizontal alarm is a deliberate wall mount and must stay one). A chunk that loads
 * from disk without the key was last saved before the change and is converted as it loads, on the
 * server thread, the way {@code CsmTileEntityBackfillHandler} does its walk. A chunk generated
 * fresh never reads from disk, holds no alarms, and is simply marked when it is first saved.
 * The tile entities stay: the block is the same, only its state changes.</p>
 *
 * <p>Not covered: a schematic or FAWE clipboard copied from a world before the change carries the
 * old metadata and pastes as it was saved.</p>
 *
 * @since 2026.12
 */
public final class ResidentialAlarmFacingFix {

  /** The chunk-NBT key saying this chunk's alarms already use the new convention. */
  static final String MARK = "csmResidentialAlarmFacing";

  private static final ResourceLocation[] BLOCK_IDS = {
      new ResourceLocation("csm", "kiddesmoke"), new ResourceLocation("csm", "nestprotect")};

  /** Chunks loaded from a save without the mark, by dimension, still to be converted. */
  private static final Map<Integer, Set<Long>> PENDING = new ConcurrentHashMap<>();

  private static final int SECTION_EDGE = 16;

  private ResidentialAlarmFacingFix() {
  }

  private static Set<Long> pending(World world) {
    return PENDING.computeIfAbsent(world.provider.getDimension(),
        d -> ConcurrentHashMap.newKeySet());
  }

  private static boolean isAlarm(Block block) {
    ResourceLocation id = block.getRegistryName();
    if (id == null) {
      return false;
    }
    for (ResourceLocation alarm : BLOCK_IDS) {
      if (alarm.equals(id)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The facing that draws an alarm saved under the old convention where it was.
   *
   * @param old the facing it was saved with
   *
   * @return its facing under the new convention
   */
  static EnumFacing converted(EnumFacing old) {
    switch (old) {
      case DOWN:
        return EnumFacing.SOUTH;
      case UP:
        return EnumFacing.NORTH;
      default:
        return EnumFacing.DOWN;
    }
  }

  /**
   * Rewrites every old-convention alarm in the chunk.
   *
   * @return how many were turned
   */
  static int convert(World world, Chunk chunk) {
    int turned = 0;
    BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
      if (section == Chunk.NULL_BLOCK_STORAGE || section.isEmpty()
          || !CsmSectionPalette.mayContain(section.getData(), s -> isAlarm(s.getBlock()))) {
        continue;
      }
      int baseY = section.getYLocation();
      for (int y = 0; y < SECTION_EDGE; y++) {
        for (int z = 0; z < SECTION_EDGE; z++) {
          for (int x = 0; x < SECTION_EDGE; x++) {
            IBlockState state = section.get(x, y, z);
            if (!isAlarm(state.getBlock())) {
              continue;
            }
            EnumFacing old = state.getValue(AbstractBlockRotatableNSEWUD.FACING);
            pos.setPos((chunk.x << 4) + x, baseY + y, (chunk.z << 4) + z);
            // Flag 2: send it to clients, no neighbour updates. Same block, so its tile entity
            // (the alarm's link and zone) stays.
            world.setBlockState(pos.toImmutable(),
                state.withProperty(AbstractBlockRotatableNSEWUD.FACING, converted(old)), 2);
            turned++;
          }
        }
      }
    }
    return turned;
  }

  /** The chunk events that drive the conversion. */
  public static final class Events {

    @SubscribeEvent
    public void onChunkDataLoad(ChunkDataEvent.Load event) {
      World world = event.getWorld();
      if (world == null || world.isRemote || event.getData().hasKey(MARK)) {
        return;
      }
      pending(world).add(ChunkPos.asLong(event.getChunk().x, event.getChunk().z));
    }

    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
      Chunk loaded = event.getChunk();
      World world = loaded.getWorld();
      if (world == null || world.isRemote) {
        return;
      }
      long key = ChunkPos.asLong(loaded.x, loaded.z);
      if (!pending(world).contains(key)) {
        return;
      }
      int cx = loaded.x;
      int cz = loaded.z;
      // An async world editor may load chunks on its own thread (#375): write on the server's.
      CsmServerThread.run(world, () -> {
        Chunk chunk = world.getChunkProvider().getLoadedChunk(cx, cz);
        if (chunk == null || !pending(world).remove(key)) {
          return;
        }
        int turned = convert(world, chunk);
        chunk.markDirty();
        if (turned > 0) {
          CsmLifeSafety.getLogger().info("Turned {} Kidde / Nest alarm{} in chunk [{}, {}] of"
                  + " dimension {} to the standard facing (DOWN is the ceiling mount).", turned,
              turned == 1 ? "" : "s", cx, cz, world.provider.getDimension());
        }
      });
    }

    @SubscribeEvent
    public void onChunkDataSave(ChunkDataEvent.Save event) {
      World world = event.getWorld();
      if (world == null || world.isRemote) {
        return;
      }
      // A chunk still waiting for its conversion is saved unmarked, so it converts next time.
      if (!pending(world).contains(ChunkPos.asLong(event.getChunk().x, event.getChunk().z))) {
        event.getData().setByte(MARK, (byte) 1);
      }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
      // Its chunks have been saved by now, and the next world opened has chunks of its own
      if (!event.getWorld().isRemote) {
        PENDING.remove(event.getWorld().provider.getDimension());
      }
    }
  }
}
