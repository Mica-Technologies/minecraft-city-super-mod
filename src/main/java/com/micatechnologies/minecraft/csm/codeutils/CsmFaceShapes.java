package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * What a side of a block smaller than its cell is to the block beside it, from its bounding box.
 *
 * <p>Vanilla answers {@code SOLID} for every side of every block that does not say otherwise.
 * Blocks that hide their own side against a solid one (another mod's road deck) then left a hole
 * round a CSM ceiling light under them, because the light claimed to cover the whole cell.</p>
 *
 * @since 2026.12
 */
final class CsmFaceShapes {

  /** How far short of the cell's edge still covers it: half a pixel. */
  private static final double SLACK = 1.0 / 32.0;

  private CsmFaceShapes() {
  }

  /**
   * The shape of one side.
   *
   * <ul>
   *   <li>top: solid if the box fills the cell's plan at any height, so what stands on a table or a
   *   cabinet stays there; else {@code CENTER_BIG}, which still carries a torch or a sign's post,
   *   if the box is under the middle of the cell;</li>
   *   <li>bottom: solid if the box fills the plan and rests on the cell's floor;</li>
   *   <li>sides: solid if the box fills them; else {@code MIDDLE_POLE_THICK}, which fences and walls
   *   join, for a box the full height of the cell that takes in its middle: a pole;</li>
   *   <li>anything else is undefined.</li>
   * </ul>
   *
   * @param box  the block's bounding box, which may reach past its cell
   * @param face the side
   *
   * @return its shape
   */
  static BlockFaceShape of(AxisAlignedBB box, EnumFacing face) {
    boolean fillsX = fills(box.minX, box.maxX);
    boolean fillsY = fills(box.minY, box.maxY);
    boolean fillsZ = fills(box.minZ, box.maxZ);
    boolean overMiddle = box.minX < 0.5 && box.maxX > 0.5 && box.minZ < 0.5 && box.maxZ > 0.5;
    switch (face) {
      case UP:
        return fillsX && fillsZ ? BlockFaceShape.SOLID
            : overMiddle ? BlockFaceShape.CENTER_BIG : BlockFaceShape.UNDEFINED;
      case DOWN:
        return fillsX && fillsZ && box.minY <= SLACK ? BlockFaceShape.SOLID
            : BlockFaceShape.UNDEFINED;
      default:
        boolean alongX = face.getAxis() == EnumFacing.Axis.X;
        boolean reaches = face.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE
            ? (alongX ? box.maxX : box.maxZ) >= 1.0 - SLACK
            : (alongX ? box.minX : box.minZ) <= SLACK;
        return fillsY && reaches && (alongX ? fillsZ : fillsX) ? BlockFaceShape.SOLID
            : fillsY && overMiddle ? BlockFaceShape.MIDDLE_POLE_THICK : BlockFaceShape.UNDEFINED;
    }
  }

  private static boolean fills(double min, double max) {
    return min <= SLACK && max >= 1.0 - SLACK;
  }
}
