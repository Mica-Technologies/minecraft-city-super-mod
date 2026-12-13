package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nullable;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A door whose glass leaf can carry a card hung on it, such as Furnishings' flip OPEN/CLOSED sign
 * (#423). Building Materials' glazed swinging doors implement it; a module whose block hangs a card
 * on a door looks for this interface on the block beside it and never names a door class, so each
 * module still loads without the other.
 *
 * <p>The card is its own block in the cell in front of the door, on the side it was hung from. It
 * asks the door where the leaf is at this moment ({@link #leafPose}) and draws itself there, so it
 * swings with the leaf and keeps to a door that is centred between panes.</p>
 *
 * @since 2026.12
 */
public interface ICsmDoorLeaf {

  /**
   * Where the leaf of the door at {@code pos} is, or null if this door takes no card: it has no
   * glass, or it slides rather than swings.
   *
   * @param world        the world
   * @param pos          either half of the door
   * @param partialTicks how far into the tick, for a door part way through its swing (0 on the
   *                     server, or for a box)
   *
   * @return the pose, or null
   */
  @Nullable
  DoorLeafPose leafPose(IBlockAccess world, BlockPos pos, float partialTicks);

  /**
   * A door leaf's pose, in the door's own model space: the door seen facing north, its inside to
   * the north. A point on the shut leaf is carried to the world by turning it {@link #angle} about
   * the hinge's pivot, moving it {@link #shiftZ} along the depth (a door centred between panes),
   * then turning the whole cell {@link #facingTurn} about its centre. These are the transforms the
   * door's own swing renderer makes, in that order.
   */
  final class DoorLeafPose {

    /** The way to the door's inside. */
    public final EnumFacing facing;
    /** How far the cell is turned about its centre, in degrees, as {@code GlStateManager}. */
    public final float facingTurn;
    /** How far a centred door moves along its depth, in blocks. */
    public final double shiftZ;
    /** The hinge's pivot, in blocks. */
    public final double pivotX;
    public final double pivotZ;
    /** How far the leaf has turned about the pivot, in degrees, as {@code GlStateManager}. */
    public final float angle;
    /** The shut leaf's inside (north) face and outside (south) face, in blocks. */
    public final double insideZ;
    public final double outsideZ;
    /** The middle of the shut leaf's width, in blocks: 0.5, or off to one side on a narrow leaf. */
    public final double centreX;

    public DoorLeafPose(EnumFacing facing, float facingTurn, double shiftZ, double pivotX,
        double pivotZ, float angle, double insideZ, double outsideZ, double centreX) {
      this.facing = facing;
      this.facingTurn = facingTurn;
      this.shiftZ = shiftZ;
      this.pivotX = pivotX;
      this.pivotZ = pivotZ;
      this.angle = angle;
      this.insideZ = insideZ;
      this.outsideZ = outsideZ;
      this.centreX = centreX;
    }

    /**
     * Carries a point from the door's model space to its cell, in blocks from the cell's corner.
     *
     * @param x the point's x in model space
     * @param y its y
     * @param z its z
     *
     * @return the point in the cell
     */
    public double[] apply(double x, double y, double z) {
      double[] p = turn(x - pivotX, z - pivotZ, angle);
      double px = p[0] + pivotX;
      double pz = p[1] + pivotZ + shiftZ;
      double[] q = turn(px - 0.5, pz - 0.5, facingTurn);
      return new double[]{q[0] + 0.5, y, q[1] + 0.5};
    }

    /** A turn about +Y by {@code degrees}, as {@code GlStateManager.rotate(degrees, 0, 1, 0)}. */
    private static double[] turn(double x, double z, double degrees) {
      double r = Math.toRadians(degrees);
      double c = Math.cos(r);
      double s = Math.sin(r);
      return new double[]{x * c + z * s, -x * s + z * c};
    }
  }
}
