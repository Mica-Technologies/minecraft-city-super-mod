package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Marks a flat marking painted onto a road: a block placed in the cell above the road and drawn
 * down onto it, with no height of its own.
 *
 * <p>A marking differs from an {@link ICsmRoadSurfaceAware} device in what it lets stand on it.
 * {@link RoadSurfaceHeight} refuses to settle anything onto a device, so devices stack as placed.
 * A marking is the opposite: a device placed on it settles down onto the paint (a bollard stands
 * on the road through the stop bar painted under it), and a second marking painted over it is
 * drawn on the same road just above the first (a stop bar across a lane line). The marking is
 * what tells the blocks above it where that is.</p>
 *
 * <p>All heights are in this block's own frame: {@code 0} is the bottom of its cell, so the road
 * it is painted on is at or below {@code 0}, by a whole extra block when the marking is the
 * second layer of a stack.</p>
 *
 * @version 1.0
 * @see RoadSurfaceHeight
 * @since 2026.12
 */
public interface ICsmRoadMarking {

  /**
   * Gets the height of the road surface this marking is painted on, in this block's frame.
   *
   * @param world the block access to read from
   * @param pos   the position of this marking
   *
   * @return the road's height, at most {@code 0}
   *
   * @since 1.0
   */
  double getMarkingRoadSurface(IBlockAccess world, BlockPos pos);

  /**
   * Gets which layer of a stack this marking is: {@code 0} painted on the road itself,
   * {@code 1} painted over another marking.
   *
   * @param world the block access to read from
   * @param pos   the position of this marking
   *
   * @return the layer index
   *
   * @since 1.0
   */
  int getMarkingLayer(IBlockAccess world, BlockPos pos);

  /**
   * Gets the height of the paint as it is drawn, in this block's frame: the road plus this
   * layer's lift. A device standing on the marking stands here.
   *
   * @param world the block access to read from
   * @param pos   the position of this marking
   *
   * @return the height of the top of the paint
   *
   * @since 1.0
   */
  default double getMarkingTop(IBlockAccess world, BlockPos pos) {
    return getMarkingRoadSurface(world, pos)
        + RoadSurfaceHeight.markingLift(getMarkingLayer(world, pos));
  }
}
