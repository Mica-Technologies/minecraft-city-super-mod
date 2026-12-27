package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import javax.annotation.Nullable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * Tile entity for the dynamic traffic signal cover. Caches the computed bounding box so the
 * block doesn't recompute it every frame, and holds the player-selected color scheme so the
 * TESR can paint the cover in one of several finishes. The BB cache is invalidated when a
 * neighbor changes (via {@link #invalidateCachedBB()}).
 */
public class TileEntityTrafficLightCover extends AbstractTileEntity {

  private static final String NBT_KEY_COLOR_SCHEME = "colorScheme";

  /** The {@link SignalCoverStyle} ordinal. Written only for a style other than the fitted cover. */
  private static final String NBT_KEY_STYLE = "coverStyle";

  /** The {@link SignalCoverStyle.Tie} ordinal. Written only for a tie other than the first. */
  private static final String NBT_KEY_TIE = "coverTie";

  private final SignalHeadNeighbours heads = new SignalHeadNeighbours();

  /** Covers are flat black by default (DOT finish), unlike the aluminum mount kit. */
  private MountKitColorScheme colorScheme = MountKitColorScheme.BLACK;

  /** Whether this is the fitted cover or a bag, and which kind of bag. */
  private SignalCoverStyle style = SignalCoverStyle.PANEL;

  /** What a bagged cover is tied on with. */
  private SignalCoverStyle.Tie tie = SignalCoverStyle.Tie.BLACK_TAPE;

  /**
   * Transient flag tracking whether this TE has been pushed to clients since server start.
   * Used by {@link BlockTrafficLightCover#randomTick} to one-time sync tile entities that
   * were lazily created for legacy (pre-TESR) cover placements.
   */
  private boolean legacyClientSyncSent = false;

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
   * Called from {@link BlockTrafficLightCover#neighborChanged} when adjacent blocks change.
   */
  public void invalidateCachedBB() {
    heads.dropBox();
    this.renderScan = null;
  }

  /** How long the renderer's neighbour scan is trusted for, in ticks. */
  private static final long RENDER_SCAN_RECHECK_TICKS = 20L;

  private long renderScanAt = Long.MIN_VALUE;

  /** The renderer's last neighbour scan, opaque here; {@code null} when it must be redone. */
  @Nullable
  private Object renderScan;

  /**
   * The renderer's cached scan of the signal head behind this cover (its envelope, add-ons and
   * body tilt), or {@code null} if it must scan again.
   *
   * <p>The renderer asked for it every frame, and answering means reading up to seven cells of
   * signal heads and their tile entities. It is dropped by {@link #invalidateCachedBB()} and
   * expires after {@link #RENDER_SCAN_RECHECK_TICKS}, as the mount kit's boom lookup does: a
   * head's own settings (sections, sizes, tilt) change without a neighbour update, and so does a
   * head placed two or three cells along the column. Neighbour updates are only delivered to the
   * server's copy of the world, so on the client the expiry is what picks up any change.</p>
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

  /** Returns the cover's style. Never null. */
  public SignalCoverStyle getStyle() {
    return style;
  }

  /** Steps to the next style and returns it. The caller syncs. */
  public SignalCoverStyle cycleStyle() {
    this.style = style.next();
    return this.style;
  }

  /** Returns what a bagged cover is tied with. Never null. */
  public SignalCoverStyle.Tie getTie() {
    return tie;
  }

  /** Steps to the next tie and returns it. The caller syncs. */
  public SignalCoverStyle.Tie cycleTie() {
    this.tie = tie.next();
    return this.tie;
  }

  /** Returns whether the one-time legacy client sync has been sent this server session. */
  public boolean isLegacyClientSyncSent() {
    return legacyClientSyncSent;
  }

  /** Marks the one-time legacy client sync as sent for this server session. */
  public void setLegacyClientSyncSent() {
    this.legacyClientSyncSent = true;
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
    // Written only when set, so a missing tag is the default rather than "keep what was there".
    this.style = SignalCoverStyle.fromOrdinal(compound.getInteger(NBT_KEY_STYLE));
    this.tie = SignalCoverStyle.Tie.fromOrdinal(compound.getInteger(NBT_KEY_TIE));
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setInteger(NBT_KEY_COLOR_SCHEME, colorScheme.ordinal());
    if (style != SignalCoverStyle.PANEL) {
      compound.setInteger(NBT_KEY_STYLE, style.ordinal());
    }
    if (tie != SignalCoverStyle.Tie.BLACK_TAPE) {
      compound.setInteger(NBT_KEY_TIE, tie.ordinal());
    }
    return super.writeNBT(compound);
  }

  /**
   * Returns an expanded render bounding box so Minecraft's frustum culling doesn't hide
   * the cover when only the extended portion (below/above/beside the block) is on screen.
   * Covers up to 4 blocks in each direction from the block center, which is enough for
   * the maximum add-on scan distance (3 blocks) plus panel overshoot.
   */
  @Override
  public AxisAlignedBB getRenderBoundingBox() {
    return new AxisAlignedBB(
        pos.getX() - 4.0, pos.getY() - 4.0, pos.getZ() - 4.0,
        pos.getX() + 5.0, pos.getY() + 5.0, pos.getZ() + 5.0);
  }

  /** A cover is on a head; it has to stay in view exactly as long as the head does. */
  @Override
  public double getMaxRenderDistanceSquared() {
    return CsmPerformance.capRenderDistanceSq(LONG_RANGE_RENDER_DISTANCE_SQUARED);
  }
}
