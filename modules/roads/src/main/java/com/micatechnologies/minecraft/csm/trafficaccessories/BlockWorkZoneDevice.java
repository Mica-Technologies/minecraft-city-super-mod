package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRoadSurface;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A work zone channelizing device with no rotation: a cone, a channelizer, a delineator post, a
 * sand barrel.
 *
 * <p>One class serves every one of them. They differ only in registry name and bounding box —
 * the shape and the markings live in the model and the texture, which
 * {@code gen_work_zone_devices.py} generates along with the blockstate that pairs them. A class
 * per device would be a class per line of difference.</p>
 *
 * <p>Extends {@link AbstractBlockRoadSurface}, so the device settles onto the surface below it:
 * a cone on a road that climbs in sixteenths sits on the road rather than floating above it.</p>
 *
 * @version 1.0
 * @see AbstractBlockRoadSurface
 * @since 2026.9
 */
public class BlockWorkZoneDevice extends AbstractBlockRoadSurface
    implements ICsmOpenModelBlock, ICsmNoSnowAccumulation, ICsmTrafficPoleIgnored {

  /**
   * The bounding box of this device, before it settles onto the surface below it.
   *
   * @since 1.0
   */
  private final AxisAlignedBB boundingBox;

  /**
   * Constructs a {@link BlockWorkZoneDevice} instance.
   *
   * @param registryName the registry name of the device
   * @param boundingBox  the bounding box of the device, in block space
   *
   * @since 1.0
   */
  public BlockWorkZoneDevice(String registryName, AxisAlignedBB boundingBox) {
    super(registryName, Material.ROCK, SoundType.STONE, "pickaxe", 0, 0.6F, 3F, 0F, 0);
    this.boundingBox = boundingBox;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return boundingBox;
  }
}
