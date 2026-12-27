package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead;
import javax.annotation.Nullable;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * The tile entity behind a signal backplate.
 *
 * <p>It saves nothing, and that is deliberate. Its whole job is to exist: a block without a tile
 * entity cannot have a tile entity renderer, and a plate needs one the moment it has to be drawn
 * anywhere other than exactly where its block sits -- lifted with a head that has risen to meet a
 * span wire, and in time rotated or offset in its own right.
 *
 * <p>Everything the renderer needs it reads from the block state and from the head next door, both
 * of which are already the authority on it. Keeping this empty means no new NBT, nothing to
 * synchronise, and nothing that can fall out of step with the blocks around it.
 */
public class TileEntitySignalBackplate extends AbstractTileEntity {

  /**
   * A plate reaches well past its own block -- the models run from a block below it to nearly two
   * above -- and it is drawn wherever its head has gone on top of that. A box of one block would
   * cull it while it was still plainly on screen.
   *
   * <p>Two blocks for the geometry, plus the same displacement allowance the head's own box uses,
   * so the two boxes cannot disagree about whether a hung pair is on screen.
   */
  private static final double RENDER_MARGIN =
      2.0 + TileEntityTrafficSignalHead.MAX_DISPLACEMENT_BLOCKS;

  /** What the renderer last read of the head this plate is on. Client only, never saved. */
  @Nullable
  private Object renderScan;

  /**
   * The renderer's last reading of the head next door, which it dates and checks itself, or
   * {@code null} when it has not made one.
   */
  @Nullable
  Object getRenderScan() {
    return renderScan;
  }

  void setRenderScan(Object scan) {
    renderScan = scan;
  }

  @Override
  public AxisAlignedBB getRenderBoundingBox() {
    return new AxisAlignedBB(pos).grow(RENDER_MARGIN);
  }

  /**
   * As far as the head it is bolted to. The head draws to {@link #LONG_RANGE_RENDER_DISTANCE};
   * a plate that dropped out at vanilla's 64 blocks would leave the head hanging in front of
   * nothing for the next 64, which is the same complaint a span cable answered by adopting this
   * distance.
   */
  @Override
  public double getMaxRenderDistanceSquared() {
    return CsmPerformance.capRenderDistanceSq(LONG_RANGE_RENDER_DISTANCE_SQUARED);
  }

  /**
   * Releases the plate's baked geometry when this block goes or its chunk unloads.
   *
   * <p>Without this the cache would hold a display list for every plate a player has ever walked
   * past, which is the leak the cache was built to avoid.
   */
  @Override
  public void invalidate() {
    super.invalidate();
    if (world != null && world.isRemote) {
      TileEntitySignalBackplateRenderer.cleanupDisplayList(pos);
    }
  }

  @Override
  public void onChunkUnload() {
    super.onChunkUnload();
    if (world != null && world.isRemote) {
      TileEntitySignalBackplateRenderer.cleanupDisplayList(pos);
    }
  }
}
