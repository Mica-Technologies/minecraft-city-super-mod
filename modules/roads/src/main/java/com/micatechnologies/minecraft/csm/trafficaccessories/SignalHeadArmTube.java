package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockTrafficPole;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;

/**
 * Finds the tube a signal head's built-in mount reaches for: the arm behind a face-mounted head
 * ({@code PLUMBIZER}) or over a hanging one ({@code OVERHEAD}).
 *
 * <p>The head's own brackets were drawn for the straight arm, whose tube runs through the middle
 * of its block. An angled mast arm's tube crosses each cell somewhere else, up to half a block
 * off the middle, and a curve's or truss's is somewhere else again; those arms describe their
 * pipes ({@link BlockTrafficPoleMastArmCurve#getWorldRails}), so the mount can stop on the pipe
 * rather than in the air beside it or inside it.
 *
 * <p>Every answer is {@code {x, y, z, radius}} in sixteenths of a block, in world axes, relative
 * to the head block's lower north-west corner: the head's renderer turns it into its own model
 * space. Callers cache it: it costs a few block lookups.
 *
 * @since 2026.12.10
 */
public final class SignalHeadArmTube {

  /**
   * How many blocks above the head's own block an arm may be and still be what it hangs from:
   * a three-section head's body reaches a block and a half above its block.
   */
  private static final int MAX_BLOCKS_ABOVE = 3;

  private SignalHeadArmTube() {
  }

  /**
   * The tube behind a face-mounted head: in the block behind it, at its own height first, then
   * one block up, then one down. Where the tube crosses the head's centre line (the line through
   * the head's block centre, along the direction the head faces) is the point the mount's stem
   * runs back to.
   *
   * @param world  the world
   * @param head   the head's position
   * @param facing the way the head faces; its mount reaches the other way
   *
   * @return {@code {x, y, z, radius}}, or {@code null} if there is no arm or pole behind
   */
  @Nullable
  public static float[] behind(IBlockAccess world, BlockPos head, EnumFacing facing) {
    EnumFacing rear = facing.getOpposite();
    BlockPos back = head.offset(rear);
    for (int dy : new int[]{0, 1, -1}) {
      float[] found = behindAt(world, back.up(dy), rear, dy);
      if (found != null) {
        return found;
      }
    }
    return null;
  }

  @Nullable
  private static float[] behindAt(IBlockAccess world, BlockPos cell, EnumFacing rear, int dy) {
    IBlockState state = world.getBlockState(cell);
    Block block = state.getBlock();
    float ox = 16.0F * rear.getXOffset();
    float oz = 16.0F * rear.getZOffset();
    float oy = 16.0F * dy;
    // Along the head's centre line the lateral coordinate is fixed at the block centre: z for a
    // head facing east or west, x for one facing north or south.
    boolean lateralIsZ = rear.getAxis() == EnumFacing.Axis.X;
    if (block instanceof BlockTrafficPoleMastArmCurve) {
      float[][] rails = ((BlockTrafficPoleMastArmCurve) block).getWorldRails(world, cell, state);
      if (rails == null) {
        return null;
      }
      float[] best = null;
      float bestDepth = Float.MAX_VALUE;
      for (float[] r : rails) {
        float la = lateralIsZ ? r[2] : r[0];
        float lb = lateralIsZ ? r[5] : r[3];
        float t = Math.abs(lb - la) < 1.0E-4F ? 0.5F
            : MathHelper.clamp((8.0F - la) / (lb - la), 0.0F, 1.0F);
        float x = r[0] + t * (r[3] - r[0]);
        float y = r[1] + t * (r[4] - r[1]);
        float z = r[2] + t * (r[5] - r[2]);
        // How far back from the head this pipe is: the nearest one is what the mount meets.
        float depth = lateralIsZ ? Math.abs(ox + x - 8.0F) : Math.abs(oz + z - 8.0F);
        if (depth < bestDepth) {
          bestDepth = depth;
          best = new float[]{ox + (lateralIsZ ? x : 8.0F), oy + y, oz + (lateralIsZ ? 8.0F : z),
              r[6]};
        }
      }
      return best;
    }
    if (block instanceof AbstractBlockTrafficPole) {
      return new float[]{ox + 8.0F, oy + 8.0F, oz + 8.0F,
          (float) ((AbstractBlockTrafficPole) block).getPoleRadius()};
    }
    return null;
  }

  /**
   * The tube over a hanging head: the first arm or pole in the column above it, from
   * {@code firstDy} blocks up, at the point of its pipe nearest the column's centre.
   *
   * @param world   the world
   * @param head    the head's position
   * @param firstDy the first block above the head that can hold the arm: the one the head's body
   *                does not reach into
   *
   * @return {@code {x, y, z, radius}}, or {@code null} if there is no arm or pole above
   */
  @Nullable
  public static float[] above(IBlockAccess world, BlockPos head, int firstDy) {
    for (int dy = Math.max(1, firstDy); dy <= Math.max(1, firstDy) + MAX_BLOCKS_ABOVE - 1; dy++) {
      BlockPos cell = head.up(dy);
      IBlockState state = world.getBlockState(cell);
      Block block = state.getBlock();
      float oy = 16.0F * dy;
      if (block instanceof BlockTrafficPoleMastArmCurve) {
        float[][] rails = ((BlockTrafficPoleMastArmCurve) block).getWorldRails(world, cell, state);
        if (rails == null) {
          return null;
        }
        float[] best = null;
        float bestY = Float.MAX_VALUE;
        for (float[] r : rails) {
          float dx = r[3] - r[0];
          float dz = r[5] - r[2];
          float lenSq = dx * dx + dz * dz;
          float t = lenSq < 1.0E-4F ? 0.5F
              : MathHelper.clamp(((8.0F - r[0]) * dx + (8.0F - r[2]) * dz) / lenSq, 0.0F, 1.0F);
          float y = r[1] + t * (r[4] - r[1]);
          // The lowest pipe over the head is the one it hangs from (a truss's bottom chord).
          if (y - r[6] < bestY) {
            bestY = y - r[6];
            best = new float[]{r[0] + t * dx, oy + y, r[2] + t * dz, r[6]};
          }
        }
        return best;
      }
      if (block instanceof AbstractBlockTrafficPole) {
        return new float[]{8.0F, oy + 8.0F, 8.0F,
            (float) ((AbstractBlockTrafficPole) block).getPoleRadius()};
      }
      if (!world.isAirBlock(cell)) {
        return null;
      }
    }
    return null;
  }
}
