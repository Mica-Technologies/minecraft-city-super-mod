package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.BlockUtils;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractTileEntitySignalCabinet;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.BlankoutBoxVertexData;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * The rectangle a signal's housing fills, in model units (16 to a block), in the coordinates the
 * signal head renderer draws it in: what a mount kit's bracket holds and a cover fits over.
 *
 * @since 2026.12
 */
final class SignalEnvelope {

  /**
   * How many blocks above and below a head to look for add-on signals. Gaps are looked past:
   * double add-ons may be two blocks away with an empty block between them (legacy placement,
   * kept for older worlds).
   */
  static final int MAX_SCAN_DISTANCE = 3;

  /** The middle of a 12 inch section at offset zero. */
  private static final float CENTER_X = 8.0f;
  private static final float CENTER_Y = 6.0f;
  /** Half a 12 inch section. */
  private static final float HALF_SECTION = 6.0f;

  float minX;
  float maxX;
  float minY;
  float maxY;
  final boolean horizontal;

  private SignalEnvelope(float minX, float maxX, float minY, float maxY, boolean horizontal) {
    this.minX = minX;
    this.maxX = maxX;
    this.minY = minY;
    this.maxY = maxY;
    this.horizontal = horizontal;
  }

  /** The envelope of a head's sections, or null if it has none. */
  @Nullable
  static SignalEnvelope of(int[] sizes, float[] yPositions, float[] xPositions, float yOffset,
      boolean horizontal) {
    int count = Math.min(sizes.length, Math.min(yPositions.length, xPositions.length));
    if (count == 0) {
      return null;
    }
    float minX = Float.MAX_VALUE;
    float maxX = -Float.MAX_VALUE;
    float minY = Float.MAX_VALUE;
    float maxY = -Float.MAX_VALUE;
    for (int i = 0; i < count; i++) {
      float half = HALF_SECTION * (sizes[i] / 12.0f);
      minX = Math.min(minX, CENTER_X - half + xPositions[i]);
      maxX = Math.max(maxX, CENTER_X + half + xPositions[i]);
      minY = Math.min(minY, CENTER_Y - half + yPositions[i]);
      maxY = Math.max(maxY, CENTER_Y + half + yPositions[i]);
    }
    return new SignalEnvelope(minX, maxX, minY + yOffset, maxY + yOffset, horizontal);
  }

  /** The envelope of the signal at a position, or null if there is none to read. */
  @Nullable
  static SignalEnvelope read(IBlockAccess world, BlockPos pos) {
    TileEntity te = BlockUtils.getTileEntitySafe(world, pos);
    if (te instanceof AbstractTileEntitySignalCabinet) {
      return new SignalEnvelope(
          BlankoutBoxVertexData.BODY_X_MIN, BlankoutBoxVertexData.BODY_X_MAX,
          BlankoutBoxVertexData.BODY_Y_MIN, BlankoutBoxVertexData.BODY_Y_MAX, false);
    }
    if (!(te instanceof TileEntityTrafficSignalHead)) {
      return null;
    }
    IBlockState state = world.getBlockState(pos);
    int sections = ((TileEntityTrafficSignalHead) te).getSectionCount();
    if (sections == 0 || !(state.getBlock() instanceof AbstractBlockControllableSignalHead)) {
      return null;
    }
    AbstractBlockControllableSignalHead block =
        (AbstractBlockControllableSignalHead) state.getBlock();
    return of(block.getSectionSizes(sections),
        block.getSectionYPositions(sections, world, pos),
        block.getSectionXPositions(sections, world, pos),
        block.getSignalYOffset(world, pos), block.isHorizontal(world, pos));
  }

  /**
   * Widens a head's envelope over the add-on signals stacked below and above it.
   *
   * @param primary the head's envelope, or null if it could not be read
   *
   * @return the envelope of them all, or null if there is nothing to read
   */
  @Nullable
  static SignalEnvelope withAddOns(@Nullable SignalEnvelope primary, IBlockAccess world,
      BlockPos pos) {
    SignalEnvelope merged = primary;
    for (int dy = 1; dy <= MAX_SCAN_DISTANCE; dy++) {
      merged = merge(merged, read(world, pos.down(dy)), -dy * 16.0f);
    }
    for (int dy = 1; dy <= MAX_SCAN_DISTANCE; dy++) {
      merged = merge(merged, read(world, pos.up(dy)), dy * 16.0f);
    }
    return merged;
  }

  /** Joins an add-on to an envelope. Whether it lies on its side is the first one's to say. */
  @Nullable
  static SignalEnvelope merge(@Nullable SignalEnvelope primary, @Nullable SignalEnvelope addOn,
      float rise) {
    if (addOn == null) {
      return primary;
    }
    addOn.minY += rise;
    addOn.maxY += rise;
    if (primary == null) {
      return addOn;
    }
    primary.minX = Math.min(primary.minX, addOn.minX);
    primary.maxX = Math.max(primary.maxX, addOn.maxX);
    primary.minY = Math.min(primary.minY, addOn.minY);
    primary.maxY = Math.max(primary.maxY, addOn.maxY);
    return primary;
  }
}
