package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;

/**
 * Marks a small piece that stands on the working surface of the furniture under it rather than
 * at the bottom of its own cell: a computer, a monitor, a keyboard or a radio set on a reception
 * desk. How far it drops, and onto what, comes from {@link CsmSurfaceRest}.
 *
 * <p>As with {@link ICsmRoadSurfaceAware}, three things must agree: the block's
 * {@code getOffset} (its drawing), its bounding box (selection and collision) and its
 * {@code neighborChanged} (a redraw when what is under it changes, through
 * {@link RoadSurfaceHeight#markSurfaceRenderUpdate}). A block that draws with a tile entity
 * renderer must apply the offset there too.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public interface ICsmSurfaceRested {

  /**
   * The vertical offset this piece is drawn at, in blocks: at most zero.
   *
   * @param world the block access to read from
   * @param pos   this piece's position
   *
   * @return the offset in blocks
   *
   * @since 1.0
   */
  default double getSurfaceRestOffset(IBlockAccess world, BlockPos pos) {
    return CsmSurfaceRest.offsetAt(world, pos);
  }

  /**
   * The offset as a vector, for {@code Block#getOffset}.
   *
   * @param world the block access to read from
   * @param pos   this piece's position
   *
   * @return the offset, only vertical
   *
   * @since 1.0
   */
  default Vec3d getSurfaceRestOffsetVector(IBlockAccess world, BlockPos pos) {
    return CsmSurfaceRest.offsetVectorAt(world, pos);
  }
}
