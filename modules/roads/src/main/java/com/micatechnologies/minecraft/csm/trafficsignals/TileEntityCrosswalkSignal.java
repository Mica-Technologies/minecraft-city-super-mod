package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkCountdown;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * Tile entity for the retired crosswalk signals, holding their countdown
 * ({@link CrosswalkCountdown}).
 */
public class TileEntityCrosswalkSignal extends AbstractTickableTileEntity {

  private final CrosswalkCountdown countdown = new CrosswalkCountdown();

  @Override
  public void readNBT(NBTTagCompound compound) {
    countdown.readNBT(compound);
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    countdown.writeNBT(compound);
    return compound;
  }

  @Override
  public boolean doClientTick() {
    return false; // Server-side only, synced to client via NBT
  }

  @Override
  public boolean pauseTicking() {
    return false;
  }

  @Override
  public long getTickRate() {
    return 1; // Tick every game tick for accurate counting
  }

  @Override
  public void onTick() {
    if (world == null || world.isRemote) return;

    IBlockState state = world.getBlockState(pos);
    if (!(state.getBlock() instanceof AbstractBlockControllableSignal)) return;

    if (countdown.tick(state.getValue(AbstractBlockControllableSignal.COLOR),
        world.getTotalWorldTime())) {
      markDirtySync(world, pos, true);
    }
  }

  /**
   * Returns the current countdown value in seconds. -1 means no countdown active.
   * 0 means countdown just finished. Positive = seconds remaining.
   */
  public int getCurrentCountdown() {
    return countdown.getSeconds();
  }

  /**
   * Returns whether this signal has learned a clearance duration yet.
   */
  public boolean hasLearnedTiming() {
    return countdown.hasLearnedTiming();
  }

  /**
   * Returns a render bounding box covering the block plus a 1-block margin on all sides.
   * Without this override the TE inherits {@code INFINITE_EXTENT_AABB}, which disables
   * vanilla's frustum culling and forces the TESR to run every frame even when the signal
   * is offscreen.
   */
  @Override
  public AxisAlignedBB getRenderBoundingBox() {
    return new AxisAlignedBB(
        pos.getX() - 1.0, pos.getY() - 1.0, pos.getZ() - 1.0,
        pos.getX() + 2.0, pos.getY() + 2.0, pos.getZ() + 2.0);
  }

  /** Same reach as the new-style crosswalk signal and the heads it shares a pole with. */
  @Override
  public double getMaxRenderDistanceSquared() {
    return CsmPerformance.capRenderDistanceSq(LONG_RANGE_RENDER_DISTANCE_SQUARED);
  }

  /**
   * No baked model reads this tile entity -- only its special renderer, which reads it every
   * frame -- so a sync never needs the chunk section rebuilt.
   */
  @Override
  protected long getBakedModelKey() {
    return 0L;
  }
}
