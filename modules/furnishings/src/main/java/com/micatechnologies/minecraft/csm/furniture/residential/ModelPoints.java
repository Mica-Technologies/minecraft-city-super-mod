package com.micatechnologies.minecraft.csm.furniture.residential;

import net.minecraft.util.EnumFacing;

/**
 * Turns a point of a model, drawn facing north in sixteenths, to the way its block faces and back
 * again: where a piece's steam, smoke, water and flames come from, and which of its keys a click
 * is on.
 *
 * @since 2026.12
 */
public final class ModelPoints {

  private ModelPoints() {
  }

  /**
   * A point of a model drawn facing north, turned about the block's middle to face
   * {@code facing}, as a blockstate's y rotation turns the model.
   *
   * @param x      x in sixteenths
   * @param z      z in sixteenths
   * @param facing the way the block faces
   *
   * @return {x, z} in sixteenths
   */
  public static double[] turn(double x, double z, EnumFacing facing) {
    switch (facing) {
      case EAST:
        return new double[]{16 - z, x};
      case SOUTH:
        return new double[]{16 - x, 16 - z};
      case WEST:
        return new double[]{z, 16 - x};
      default:
        return new double[]{x, z};
    }
  }

  /**
   * The point of the model, drawn facing north, that is at a place in a block facing
   * {@code facing}: {@link #turn} undone.
   *
   * @param x      x in the block, in sixteenths
   * @param z      z in the block, in sixteenths
   * @param facing the way the block faces
   *
   * @return {x, z} in sixteenths
   */
  public static double[] turnBack(double x, double z, EnumFacing facing) {
    return turn(x, z, facing.getAxis() == EnumFacing.Axis.X ? facing.getOpposite() : facing);
  }
}
