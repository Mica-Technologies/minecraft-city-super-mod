package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Standalone, pole-mounted solar ALPR (automatic license-plate reader) camera. Includes its own
 * tall black ground pole with a tilted solar panel over the top and a matte-black "Flock"-style
 * teardrop camera clamped to the side, aiming outward (toward the unrotated -Z / north face). A
 * drooping power cable links the panel to the camera. Renders from the procedural OBJ model
 * {@code alpr_camera_solar.obj} (see {@code dev-env-utils/scripts/gen_alpr_obj.py}).
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class BlockAlprCameraSolar extends AbstractBlockRotatableNSEW
    implements ICsmOpenModelBlock, ICsmNoSnowAccumulation {

  public BlockAlprCameraSolar() {
    super(Material.ROCK, SoundType.METAL, "pickaxe", 1, 2F, 10F, 0F, 0);
  }

  /**
   * Retrieves the registry name of the block.
   *
   * @return The registry name of the block.
   *
   * @since 1.0
   */
  @Override
  public String getBlockRegistryName() {
    return "alprcamerasolar";
  }

  /**
   * Retrieves the bounding box of the block. Covers the pole's base column; the panel and camera
   * render above it (the model is much taller than one block, like other mast-style accessories).
   *
   * @since 1.0
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return new AxisAlignedBB(0.38, 0.0, 0.18, 0.62, 1.0, 0.42);
  }
}
