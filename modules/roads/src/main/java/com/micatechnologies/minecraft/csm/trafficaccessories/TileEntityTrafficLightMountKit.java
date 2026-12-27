package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import javax.annotation.Nullable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * Tile entity for the dynamic signal mount kit. Caches the computed bounding box so the block
 * doesn't recompute it every frame, and holds the player-selected color scheme so the TESR
 * can paint the bracket in one of several finishes. The BB cache is invalidated when a
 * neighbor changes (via {@link #invalidateCachedBB()}).
 */
public class TileEntityTrafficLightMountKit extends AbstractTileEntity {

  private static final String NBT_KEY_COLOR_SCHEME = "colorScheme";

  private final SignalHeadNeighbours heads = new SignalHeadNeighbours();

  private MountKitColorScheme colorScheme = MountKitColorScheme.DEFAULT;

  /**
   * Returns the cached bounding box, or null if it needs to be recomputed.
   */
  @Nullable
  public AxisAlignedBB getCachedBoundingBox() {
    return heads.getBox(now());
  }

  /**
   * Stores a computed bounding box for reuse until invalidated or too old.
   */
  public void setCachedBoundingBox(AxisAlignedBB bb) {
    heads.setBox(bb, now());
  }

  private long now() {
    return getWorld() != null ? getWorld().getTotalWorldTime() : 0L;
  }

  /** Tells the clients, at the end of the tick, if the signal heads beside this block changed. */
  void onNeighbourChanged() {
    invalidateCachedBB();
    if (getWorld() != null && !getWorld().isRemote) {
      heads.syncIfHeadsChanged(this);
    }
  }

  /**
   * Clears the cached bounding box so it will be recomputed on next access.
   * Called from {@link BlockTrafficLightMountKit#neighborChanged} when adjacent blocks change.
   */
  public void invalidateCachedBB() {
    heads.dropBox();
    this.boomCheckedAt = Long.MIN_VALUE;
    this.renderScan = null;
  }

  /** How long the renderer's neighbour scan is trusted for, in ticks; as for the boom. */
  private static final long RENDER_SCAN_RECHECK_TICKS = 20L;

  private long renderScanAt = Long.MIN_VALUE;

  /** The renderer's last neighbour scan, opaque here; {@code null} when it must be redone. */
  @Nullable
  private Object renderScan;

  /**
   * The renderer's cached scan of the signal heads around this bracket, or {@code null} if it
   * must scan again.
   *
   * <p>The renderer asked for it every frame, and answering means reading up to seven cells of
   * signal heads and their tile entities. It is dropped by {@link #invalidateCachedBB()} and
   * expires after {@link #RENDER_SCAN_RECHECK_TICKS} like the boom: a head's own settings (its
   * section count and sizes) change without a neighbour update, and so does a head placed two or
   * three cells along the column. Neighbour updates are only delivered to the server's copy of the
   * world, so on the client the expiry is what picks up any change.</p>
   *
   * @return the cached scan, or {@code null}
   */
  @Nullable
  public Object getRenderScan() {
    long now = getWorld() != null ? getWorld().getTotalWorldTime() : 0L;
    if (renderScan == null || renderScanAt == Long.MIN_VALUE
        || now - renderScanAt >= RENDER_SCAN_RECHECK_TICKS) {
      return null;
    }
    return renderScan;
  }

  /**
   * Stores the renderer's neighbour scan until it expires or is invalidated.
   *
   * @param scan the scan
   */
  public void setRenderScan(Object scan) {
    renderScan = scan;
    renderScanAt = getWorld() != null ? getWorld().getTotalWorldTime() : 0L;
  }

  /** How long a boom lookup is trusted for, in ticks. */
  private static final long BOOM_RECHECK_TICKS = 20L;

  private long boomCheckedAt = Long.MIN_VALUE;

  @Nullable
  private SignalTrailerBoom boom;

  /**
   * The portable signal trailer boom running through this block, or {@code null} if there is
   * none.
   *
   * <p>Cached, because the renderer asks every frame and answering means walking up to eight
   * cells back along the boom to the trailer that owns it — the boom is geometry rather than
   * blocks, so there is nothing nearer to ask.</p>
   *
   * <p>The cache expires on a timer rather than only on {@link #invalidateCachedBB()}, and that
   * is not laziness: the trailer is eight cells out and eight down, so placing or breaking it
   * never reaches this block as a neighbour change. A mount kit put up before its trailer would
   * otherwise cache "no boom" and keep clamping thin air until something else disturbed it.</p>
   *
   * @param facing which way the mount kit faces; the boom is looked for across it
   * @since 1.0
   */
  @Nullable
  public SignalTrailerBoom getBoom(EnumFacing facing) {
    long now = getWorld() != null ? getWorld().getTotalWorldTime() : 0L;
    if (now - boomCheckedAt >= BOOM_RECHECK_TICKS || boomCheckedAt == Long.MIN_VALUE) {
      boom = SignalTrailerBoom.findAt(getWorld(), getPos(), facing);
      boomCheckedAt = now;
    }
    return boom;
  }

  /** Returns the current color scheme. Never null. */
  public MountKitColorScheme getColorScheme() {
    return colorScheme;
  }

  /**
   * Advances to the next color scheme in declaration order (wraps at the end) and returns the
   * new scheme. Called when a player sneak+right-clicks the block.
   */
  public MountKitColorScheme cycleColorScheme() {
    this.colorScheme = colorScheme.next();
    return this.colorScheme;
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    super.readNBT(compound);
    // A sync arrives when a neighbour changed (see the block's neighborChanged), so the cached
    // neighbour scan is out of date.
    invalidateCachedBB();
    if (compound.hasKey(NBT_KEY_COLOR_SCHEME)) {
      this.colorScheme = MountKitColorScheme.fromOrdinal(compound.getInteger(NBT_KEY_COLOR_SCHEME));
    }
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setInteger(NBT_KEY_COLOR_SCHEME, colorScheme.ordinal());
    return super.writeNBT(compound);
  }

  /**
   * Returns an expanded render bounding box so Minecraft's frustum culling doesn't hide
   * the bracket when only the extended portion (below/above/beside the block) is on screen.
   * Covers up to 4 blocks in each direction from the block center, which is enough for
   * the maximum scan distance (3 blocks) plus knuckle/collar overshoot.
   */
  @Override
  public AxisAlignedBB getRenderBoundingBox() {
    return new AxisAlignedBB(
        pos.getX() - 4.0, pos.getY() - 4.0, pos.getZ() - 4.0,
        pos.getX() + 5.0, pos.getY() + 5.0, pos.getZ() + 5.0);
  }

  /** The bracket holds a head; a head still drawn on a bracket that is not is the wrong picture. */
  @Override
  public double getMaxRenderDistanceSquared() {
    return CsmPerformance.capRenderDistanceSq(LONG_RANGE_RENDER_DISTANCE_SQUARED);
  }
}
