package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants;

/**
 * Abstract tile entity implementation. This class is based on the {@link TileEntity} class.
 *
 * @author Mica Technologies
 * @since 2023.2.0
 */
public abstract class AbstractTileEntity extends TileEntity {

  /**
   * How far, in blocks, the mod's long-range renderers draw: signal heads, crosswalk and lane
   * signals, blank-out boxes, the dynamic signs, and everything that hangs beside them.
   *
   * <p>One number rather than one per class because these things are seen together. A cable that
   * dropped out at vanilla's 64 blocks left the heads on it hanging from nothing for the next 64,
   * which is worse than either drawing or not drawing the lot. Anything that should stay in view
   * as long as a signal does returns {@link #LONG_RANGE_RENDER_DISTANCE_SQUARED} from
   * {@code getMaxRenderDistanceSquared}, or builds on it.
   */
  public static final double LONG_RANGE_RENDER_DISTANCE = 128.0;

  /** {@link #LONG_RANGE_RENDER_DISTANCE} squared, in the form the tile entity API wants it. */
  public static final double LONG_RANGE_RENDER_DISTANCE_SQUARED =
      LONG_RANGE_RENDER_DISTANCE * LONG_RANGE_RENDER_DISTANCE;

  /**
   * Helper method which marks the tile entity as dirty, and schedules a world update for the
   * block/tile entity. This method does not trigger re-rendering of the block.
   *
   * @param world the block/tile entity's world
   * @param pos   the block/tile entity's position
   */
  public void markDirtySync(World world, BlockPos pos) {
    boolean defaultSendClientUpdate = false;
    markDirtySync(world, pos, defaultSendClientUpdate);
  }

  /**
   * Helper method which marks the tile entity as dirty, and schedules a world update for the
   * block/tile entity. This method does not trigger re-rendering of the block.
   *
   * @param world            the block/tile entity's world
   * @param pos              the block/tile entity's position
   * @param sendClientUpdate whether to send a client update packet or not
   */
  public void markDirtySync(World world, BlockPos pos, boolean sendClientUpdate) {
    // Only schedule a block update for blocks that actually act on one. Scheduling costs a
    // NextTickListEntry allocation plus an insert and removal on the server's pending-tick set,
    // and vanilla's Block.updateTick is empty -- so for every tile entity whose block does not
    // override it (which is nearly all of ours) this was buying nothing on every state sync.
    Block blockType = this.getBlockType();
    if (blockType instanceof ICsmScheduledTickConsumer) {
      world.scheduleBlockUpdate(pos, blockType, 0, 0);
    }
    markDirty();
    if (sendClientUpdate) {
      syncServerToClient(world);
    }
  }

  /**
   * Marks the tile entity changed and queues it to be sent to the clients with the block changes
   * of this tick, rather than at once as {@link #markDirtySync(World, BlockPos, boolean)} does.
   *
   * <p>Use it for anything written while blocks are being placed in the same tick: a cell added to
   * a multi-cell panel that refreshes or copies into the cells around it, or a {@code /setblock}
   * with NBT whose tile entity spreads the edit. Sent at once, those updates reach a client ahead
   * of the cells' own block changes, which it drops as updates "for null tile entity" (an error
   * line each). Queued, the chunk's changed-block list sends each one once, after its block, with
   * the tile entity as it ends the tick, however many times it was queued.
   *
   * <p>Riding the chunk's own changed-block list is what keeps the order whatever placed the
   * block: {@link CsmDeferredSync} sends at the end of the server tick, which is ahead of the block
   * change when the block was set by a command (players' commands run after the worlds have
   * flushed their changes for the tick).
   *
   * @param world the block/tile entity's world
   * @param pos   the block/tile entity's position
   */
  public void markDirtyQueueSync(World world, BlockPos pos) {
    markDirty();
    if (!world.isRemote) {
      IBlockState state = world.getBlockState(pos);
      world.notifyBlockUpdate(pos, state, state, 2);
    }
  }

  /**
   * Processes the reading of the tile entity's NBT data from the supplied NBT tag compound.
   * Subclasses may override this method to read custom NBT data. The default implementation does
   * nothing.
   *
   * @param compound the NBT tag compound to read the tile entity's NBT data from
   */
  public void readNBT(NBTTagCompound compound) {
    // Default: no custom NBT data to read
  }

  /**
   * Helper method which sends a data packet to the client to update the tile entity's NBT data.
   * This method is similar to {@link #markDirtySync(World, BlockPos)}, but is used when it is
   * necessary to send the tile entity's NBT data to the client.
   *
   * @param world the block/tile entity's world
   */
  public void syncServerToClient(World world) {
    if (!world.isRemote) {
      SPacketUpdateTileEntity packet = getUpdatePacket();
      if (packet != null && world instanceof WorldServer) {
        // Send only to players tracking this chunk (avoids "null tile entity" errors
        // for players who don't have the chunk loaded)
        PlayerChunkMapEntry entry = ((WorldServer) world).getPlayerChunkMap()
            .getEntry(pos.getX() >> 4, pos.getZ() >> 4);
        if (entry != null) {
          entry.sendPacket(packet);
        }
      }
    }
  }

  /**
   * Method which processes the reading of the tile entity's NBT data from the supplied NBT tag
   * compound.
   *
   * @param compound the NBT tag compound to read the tile entity's NBT data from
   */
  @Override
  public void readFromNBT(NBTTagCompound compound) {
    super.readFromNBT(compound);
    readNBT(compound);
  }

  /**
   * Returns the NBT tag compound with the tile entity's NBT data. Subclasses may override this
   * method to write custom NBT data. The default implementation returns the compound unchanged.
   *
   * @param compound the NBT tag compound to write the tile entity's NBT data to
   *
   * @return the NBT tag compound with the tile entity's NBT data
   */
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    return compound;
  }

  /**
   * Method which processes the writing of the tile entity's NBT data to the supplied NBT tag
   * compound.
   *
   * @param compound the NBT tag compound to write the tile entity's NBT data to
   *
   * @return the NBT tag compound with the tile entity's NBT data
   */
  @Override
  public NBTTagCompound writeToNBT(NBTTagCompound compound) {
    return writeNBT(super.writeToNBT(compound));
  }

  /**
   * Helper method which marks the tile entity as dirty, and schedules a world update for the
   * block/tile entity. This method triggers re-rendering of the block.
   *
   * @param world the block/tile entity's world
   * @param pos   the block/tile entity's position
   * @param state the block/tile entity's state
   */
  public void markDirtySync(World world, BlockPos pos, IBlockState state) {
    boolean defaultSendClientUpdate = false;
    markDirtySync(world, pos, state, defaultSendClientUpdate);
  }

  /**
   * Overridden handler which returns whether the tile entity should be refreshed or not. In this
   * case, we return false, as we don't want to refresh the tile entity, unless the block has
   * changed.
   *
   * @param world    the block/tile entity's world
   * @param pos      the block/tile entity's position
   * @param oldState the old state of the block/tile entity
   * @param newState the new state of the block/tile entity
   *
   * @return false, always
   */
  @Override
  public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState,
      IBlockState newState) {
    return oldState.getBlock() != newState.getBlock();
  }

  /**
   * Helper method which marks the tile entity as dirty, and schedules a world update for the
   * block/tile entity. This method triggers re-rendering of the block, and the block update it
   * queues carries the tile entity's data to the clients at the end of the tick.
   *
   * @param world            the block/tile entity's world
   * @param pos              the block/tile entity's position
   * @param state            the block/tile entity's state
   * @param sendClientUpdate whether the clients need the data; it is sent either way
   */
  public void markDirtySync(World world, BlockPos pos, IBlockState state,
      boolean sendClientUpdate) {
    world.markBlockRangeForRenderUpdate(pos, pos);
    world.notifyBlockUpdate(pos, state, state, Constants.BlockFlags.DEFAULT);
    // The block update above already queues this tile entity's data: the chunk map sends it with the
    // tick's block changes. Sending it here too would send it twice and rebuild the section twice.
    markDirtySync(world, pos, false);
  }


  /**
   * Prepares a tile entity update packet for syncing the tile entity to the client. The tile entity
   * update packet is populated with the tile entity's NBT data. This method is similar to
   * {@link #getUpdateTag()}, but is used when the tile entity is being synced to the client.
   *
   * @return the tile entity update packet for syncing the tile entity to the client
   */
  @Override
  @Nullable
  public SPacketUpdateTileEntity getUpdatePacket() {
    // Create a new update packet with the new NBT tag compound
    return new SPacketUpdateTileEntity(getPos(), 0, getUpdateTag());
  }

  /**
   * Handler for when a tile entity update packet is received from the server. This method applies
   * the tile entity's update packet data to the tile entity NBT data. This method is similar to
   * {@link #handleUpdateTag(NBTTagCompound)}, but is used when the tile entity is being synced to
   * the client.
   *
   * @param networkManager the network manager
   * @param pkt            the tile entity update packet for reading the tile entity NBT data
   */
  @Override
  public void onDataPacket(NetworkManager networkManager, SPacketUpdateTileEntity pkt) {
    long bakedBefore = getBakedModelKey();

    // Read the update packet data NBT tag compound in to the tile entity NBT data
    this.readFromNBT(pkt.getNbtCompound());

    // Trigger a re-render on the client so that getActualState properties (which are
    // computed from tile entity data) are visually updated immediately. That re-render rebuilds
    // the whole chunk section, so it is skipped when nothing a baked model reads has changed:
    // see getBakedModelKey.
    if (world != null
        && (bakedBefore == ALWAYS_REBUILD_ON_SYNC || bakedBefore != getBakedModelKey())) {
      IBlockState state = world.getBlockState(pos);
      world.notifyBlockUpdate(pos, state, state, Constants.BlockFlags.DEFAULT);
    }
  }

  /**
   * Returned by {@link #getBakedModelKey()} to rebuild the chunk section on every sync.
   */
  protected static final long ALWAYS_REBUILD_ON_SYNC = Long.MIN_VALUE;

  /**
   * Returns a value that changes whenever something a baked block model reads from this tile
   * entity changes -- this block's own {@code getActualState} or {@code getExtendedState}, or a
   * neighbour's (a signal backplate reads the head's tilt).
   *
   * <p>A sync packet rebuilds the client's chunk section so those models catch up, and a rebuild
   * is not free: in a section holding heavy baked geometry a tile entity syncing a few times a
   * second produced 445 ms hitches, and once exhausted direct buffer memory. Most tile entities
   * that sync on a cadence (a countdown, a thermostat ramp, a radar reading, a signal aspect) feed
   * only their own special renderer, which reads the tile entity every frame anyway. Such a tile
   * entity overrides this to return the fields a baked model does read, packed into a
   * {@code long}, or a constant when there are none. The default rebuilds on every sync, which is
   * always correct.</p>
   *
   * @return the baked model key, or {@link #ALWAYS_REBUILD_ON_SYNC}
   */
  protected long getBakedModelKey() {
    return ALWAYS_REBUILD_ON_SYNC;
  }

  /**
   * Prepares a tile entity update tag for syncing the tile entity to the client. The tile entity
   * update tag is populated with the tile entity's NBT data. This method is similar to
   * {@link #getUpdatePacket()}, but is used when chunk data is sent to the client.
   *
   * @return the tile entity update tag for syncing the tile entity to the client
   */
  @Override
  public NBTTagCompound getUpdateTag() {
    // Create a new NBT tag compound and write the tile entity NBT data to it
    return this.writeToNBT(new NBTTagCompound());
  }

  /**
   * Handler for when a tile entity update tag is received from the server. This method applies the
   * tile entity's update tag data to the tile entity NBT data. This method is similar to
   * {@link #onDataPacket(NetworkManager, SPacketUpdateTileEntity)}, but is used when chunk data is
   * sent to the client.
   *
   * @param nbtTagCompound the tile entity update tag for reading the tile entity NBT data
   */
  @Override
  public void handleUpdateTag(NBTTagCompound nbtTagCompound) {
    // Read the update tag data NBT tag compound in to the tile entity NBT data
    this.readFromNBT(nbtTagCompound);
  }
}
