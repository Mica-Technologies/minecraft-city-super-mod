package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.AbstractPoweredBlockRotatableNSEWUD;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Interface for emergency light blocks that have light bulb elements which should render
 * a glow/halo effect via {@link TileEntityEmergencyLightRenderer} when active (no power).
 *
 * <p>Each bulb's position is specified in the 0-16 model coordinate system matching the Blockbench
 * model.
 *
 * <p>The defaults describe the emergency light blocks: a {@link AbstractPoweredBlockRotatableNSEWUD}
 * whose bulbs never change. A block whose bulbs depend on its setup -- an exit sign with
 * emergency heads -- overrides the methods that take a world and position, and the renderer
 * keeps one glow display list per {@link #getGlowVariant variant}.
 */
public interface IEmergencyLightBlock {

  /**
   * Whether the bulbs are lit: an emergency light lights when it loses mains power, which is
   * when its {@code POWERED} property is false.
   */
  default boolean isEmergencyLightActive(IBlockAccess world, BlockPos pos, IBlockState state) {
    return state.getPropertyKeys().contains(AbstractPoweredBlockRotatableNSEWUD.POWERED)
        && !state.getValue(AbstractPoweredBlockRotatableNSEWUD.POWERED)
        && state.getPropertyKeys().contains(AbstractBlockRotatableNSEWUD.FACING);
  }

  /** The way the bulbs face: the glow is drawn facing north and turned to this. */
  default EnumFacing getEmergencyLightFacing(IBlockState state) {
    return state.getValue(AbstractBlockRotatableNSEWUD.FACING);
  }

  /**
   * Which bulb layout this block shows at {@code pos}, from 0 to 255. Blocks of one class with
   * the same variant share one glow display list, so it must be the same whenever
   * {@link #getBulbs} is.
   */
  default int getGlowVariant(IBlockAccess world, BlockPos pos, IBlockState state) {
    return 0;
  }

  /**
   * Every bulb as {@code {fromX, fromY, fromZ, toX, toY, toZ}} in model coordinates, facing north.
   * The glow's bright face is drawn just in front of each bulb's low-z face.
   */
  float[][] getBulbs(IBlockAccess world, BlockPos pos, IBlockState state);

  /**
   * Whether the light cone is narrow: less than half the spread, for bulbs beside a surface the
   * wide cone would wash out, such as an exit sign's face. Part of the glow list, so constant per
   * block class.
   */
  default boolean hasNarrowCone() {
    return false;
  }
}
