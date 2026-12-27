package com.micatechnologies.minecraft.csm.trafficaccessories;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A painted steel pole, thin or thick, in one colour.
 *
 * @since 2026.12
 */
public class BlockTrafficPolePainted extends AbstractBlockTrafficPoleFooted {

  private final double poleRadius;
  private final TRAFFIC_POLE_COLOR color;
  private final AxisAlignedBB boundingBox;

  /**
   * Constructs a painted pole.
   *
   * @param registryName its registry name
   * @param poleRadius   the tube's radius in sixteenths: 4 for a thin pole, 6 for a thick one
   * @param color        its colour
   */
  public BlockTrafficPolePainted(String registryName, double poleRadius,
      TRAFFIC_POLE_COLOR color) {
    super(registryName, Material.ROCK);
    this.poleRadius = poleRadius;
    this.color = color;
    this.boundingBox = centredBox(poleRadius);
  }

  @Override
  public Class<?>[] getIgnoreBlock() {
    return null;
  }

  @Override
  public TRAFFIC_POLE_COLOR getTrafficPoleColor() {
    return color;
  }

  @Override
  public double getPoleRadius() {
    return poleRadius;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return boundingBox;
  }
}
