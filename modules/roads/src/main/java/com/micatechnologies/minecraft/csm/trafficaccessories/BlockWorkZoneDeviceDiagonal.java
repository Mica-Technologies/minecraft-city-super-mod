package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRoadSurfaceRotatableHZEight;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A work zone channelizing device that can be laid at forty-five degrees as well as square to the
 * grid: the zebra delineator.
 *
 * <p>Four facings are enough for anything that stands up and faces traffic, and not enough for
 * something laid ALONG a line. A lane edge, a taper into a work zone or a bike lane running away
 * from the grid all need the in-between angles, and a line of long devices that can only lie
 * north-south or east-west has to staircase across a diagonal instead of following it.</p>
 *
 * <p>The eight-direction counterpart of {@link BlockWorkZoneDeviceRotatable}; see
 * {@link BlockWorkZoneDevice} for why one class covers many devices.</p>
 *
 * @version 1.0
 * @see AbstractBlockRoadSurfaceRotatableHZEight
 * @since 2026.9
 */
public class BlockWorkZoneDeviceDiagonal extends AbstractBlockRoadSurfaceRotatableHZEight
    implements ICsmOpenModelBlock, ICsmNoSnowAccumulation, ICsmTrafficPoleIgnored {

  /**
   * The bounding box of this device, before it settles onto the surface below it.
   *
   * @since 1.0
   */
  private final AxisAlignedBB boundingBox;

  /**
   * Constructs a {@link BlockWorkZoneDeviceDiagonal} instance.
   *
   * @param registryName the registry name of the device
   * @param boundingBox  the bounding box of the device, in block space
   *
   * @since 1.0
   */
  public BlockWorkZoneDeviceDiagonal(String registryName, AxisAlignedBB boundingBox) {
    super(registryName, Material.ROCK, SoundType.STONE, "pickaxe", 0, 0.6F, 3F, 0F, 0);
    this.boundingBox = boundingBox;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return boundingBox;
  }
}
