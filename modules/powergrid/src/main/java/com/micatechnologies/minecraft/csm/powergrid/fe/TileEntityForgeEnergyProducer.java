package com.micatechnologies.minecraft.csm.powergrid.fe;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmChunks;
import javax.annotation.Nullable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Tile entity for the Forge Energy producer block. Pushes energy to adjacent IEnergyStorage
 * capabilities at a configurable tick rate, with cached neighbor lookups for performance.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class TileEntityForgeEnergyProducer extends AbstractTickableTileEntity implements
    IEnergyStorage {

  /**
   * Maximum energy per transfer. Used as both the per-tick output amount and the reported
   * storage capacity. Large enough to satisfy any reasonable consumer without risking integer
   * overflow when adjacent blocks add this to their stored energy.
   */
  private static final int MAX_ENERGY_TRANSFER = 10000;

  private static final String NBT_TICK_RATE_KEY = "tickRate";
  private static final int NEIGHBOR_CACHE_REFRESH_TICKS = 100;
  private int tickRate = 1;

  /**
   * Cached array of adjacent IEnergyStorage capabilities (one per EnumFacing, null if absent).
   * Refreshed periodically to avoid 6-face capability probes every tick.
   */
  private transient IEnergyStorage[] cachedAdjacentStorage = null;
  private transient long lastNeighborRefreshTick = 0L;
  /** The redstone power last seen, kept while part of the surroundings is not loaded. */
  private transient boolean powered = false;

  /**
   * Abstract method which must be implemented to process the reading of the tile entity's NBT data
   * from the supplied NBT tag compound.
   *
   * @param compound the NBT tag compound to read the tile entity's NBT data from
   */
  @Override
  public void readNBT(NBTTagCompound compound) {
    if (compound.hasKey(NBT_TICK_RATE_KEY)) {
      tickRate = compound.getInteger(NBT_TICK_RATE_KEY);
    } else {
      tickRate = 1;
    }
  }

  /**
   * Abstract method which must be implemented to return the NBT tag compound with the tile entity's
   * NBT data.
   *
   * @param compound the NBT tag compound to write the tile entity's NBT data to
   *
   * @return the NBT tag compound with the tile entity's NBT data
   */
  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setInteger(NBT_TICK_RATE_KEY, tickRate);
    return compound;
  }

  @Override
  public boolean hasCapability(Capability<?> p_hasCapability_1_,
      @Nullable
      EnumFacing p_hasCapability_2_) {
    return p_hasCapability_1_ == CapabilityEnergy.ENERGY ||
        super.hasCapability(p_hasCapability_1_, p_hasCapability_2_);
  }

  @Nullable
  @Override
  public <T> T getCapability(Capability<T> p_getCapability_1_,
      @Nullable
      EnumFacing p_getCapability_2_) {
    return p_getCapability_1_ == CapabilityEnergy.ENERGY ?
        CapabilityEnergy.ENERGY.cast(this) :
        super.getCapability(p_getCapability_1_, p_getCapability_2_);
  }

  @Override
  public int receiveEnergy(int i, boolean b) {
    return 0;
  }

  @Override
  public int extractEnergy(int i, boolean b) {
    return offer(i, isPowered());
  }

  /** What is given to something asking for energy: nothing without a redstone signal. */
  static int offer(int asked, boolean powered) {
    return powered ? Math.max(0, Math.min(asked, MAX_ENERGY_TRANSFER)) : 0;
  }

  private boolean isPowered() {
    powered = world != null && CsmChunks.isBlockPoweredIfLoaded(world, pos, powered);
    return powered;
  }

  @Override
  public int getEnergyStored() {
    return MAX_ENERGY_TRANSFER;
  }

  @Override
  public int getMaxEnergyStored() {
    return MAX_ENERGY_TRANSFER;
  }

  @Override
  public boolean canExtract() {
    return true;
  }

  @Override
  public boolean canReceive() {
    return false;
  }

  public int incrementTickRate() {
    if (tickRate == 1) {
      tickRate += 9;
    } else {
      tickRate += 10;
    }
    if (tickRate > 200) {
      tickRate = 1;
    }
    invalidateTickRateCache();
    invalidateNeighborCache();
    markDirty();
    return tickRate;
  }

  /**
   * Abstract method which must be implemented to return a boolean indicating if the tile entity
   * should also tick on the client side. By default, the tile entity will always tick on the server
   * side, and in the event of singleplayer/local mode, the host client is considered the server.
   *
   * @return a boolean indicating if the tile entity should also tick on the client side
   */
  @Override
  public boolean doClientTick() {
    return false;
  }

  /**
   * Abstract method which must be implemented to return a boolean indicating if the tile entity
   * ticking should be paused. If the tile entity is paused, the tick event will not be called.
   *
   * @return a boolean indicating if the tile entity ticking should be paused
   */
  @Override
  public boolean pauseTicking() {
    return false;
  }

  /**
   * Abstract method which must be implemented to return the tick rate of the tile entity.
   *
   * @return the tick rate of the tile entity
   */
  @Override
  public long getTickRate() {
    return tickRate;
  }

  /**
   * Refreshes the cached adjacent energy storage references by probing all 6 faces.
   */
  private void refreshNeighborCache() {
    cachedAdjacentStorage = new IEnergyStorage[EnumFacing.values().length];
    for (EnumFacing facing : EnumFacing.values()) {
      BlockPos offset = pos.offset(facing);
      TileEntity tileEntity =
          world.isBlockLoaded(offset) ? world.getTileEntity(offset) : null;
      if (tileEntity != null &&
          tileEntity.hasCapability(CapabilityEnergy.ENERGY, facing.getOpposite())) {
        cachedAdjacentStorage[facing.ordinal()] =
            tileEntity.getCapability(CapabilityEnergy.ENERGY, facing.getOpposite());
      }
    }
  }

  /**
   * Invalidates the cached adjacent energy storage references, forcing a refresh on the next tick.
   */
  public void invalidateNeighborCache() {
    cachedAdjacentStorage = null;
  }

  /**
   * Abstract method which must be implemented to handle the tick event of the tile entity.
   */
  @Override
  public void onTick() {
    try {
      // Only provide power if redstone enabled
      if (isPowered()) {
        // Refresh neighbor cache periodically (by world time, so the interval is independent of the
        // configurable tick rate) or on first tick
        long now = getWorld().getTotalWorldTime();
        if (cachedAdjacentStorage == null
            || now - lastNeighborRefreshTick >= NEIGHBOR_CACHE_REFRESH_TICKS) {
          refreshNeighborCache();
          lastNeighborRefreshTick = now;
        }
        for (IEnergyStorage storage : cachedAdjacentStorage) {
          if (storage != null) {
            storage.receiveEnergy(MAX_ENERGY_TRANSFER, false);
          }
        }
      }
    } catch (NullPointerException | ClassCastException e) {
      Csm.getLogger().error("Error ticking Forge energy producer at {}", pos, e);
      // Invalidate cache on error in case a neighbor TE was removed
      cachedAdjacentStorage = null;
    }
  }
}
