package com.micatechnologies.minecraft.csm.streetscape;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRoadSurfaceRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import com.micatechnologies.minecraft.csm.trafficaccessories.ICsmOpenModelBlock;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A cover set flush in the road or sidewalk: a manhole, a utility vault lid, a valve box, a
 * drainage grate, a storm drain marker.
 *
 * <p>One class serves every one of them; they differ only in registry name and footprint. The
 * cover itself is a single upward face a fraction of a pixel above the surface, with a cutout
 * texture, so a round cover is drawn round rather than as a polygon. {@code
 * gen_streetscape_covers.py} generates the textures, models and blockstates.</p>
 *
 * <p>It settles onto the surface below it like the work zone devices, and it turns four ways so
 * that a cast legend reads the right way up for the player who placed it. Its box is a sliver,
 * so it is walked straight over.</p>
 *
 * @version 1.0
 */
public class BlockStreetCover extends AbstractBlockRoadSurfaceRotatableNSEW
    implements ICsmOpenModelBlock, ICsmNoSnowAccumulation, ICsmTrafficPoleIgnored {

  /**
   * The footprint of this cover facing north, before it settles onto the surface below it.
   */
  private final AxisAlignedBB boundingBox;

  /**
   * Constructs a {@link BlockStreetCover} instance.
   *
   * @param registryName the registry name of the cover
   * @param boundingBox  the footprint of the cover facing north, in block space
   */
  public BlockStreetCover(String registryName, AxisAlignedBB boundingBox) {
    super(registryName, Material.IRON, SoundType.METAL, "pickaxe", 0, 1.5F, 10F, 0F, 0);
    this.boundingBox = boundingBox;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return boundingBox;
  }
}
