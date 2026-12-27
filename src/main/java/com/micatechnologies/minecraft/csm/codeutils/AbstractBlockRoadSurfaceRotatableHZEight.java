package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;

/**
 * Abstract block class which provides the same common methods and properties as
 * {@link AbstractBlockRotatableHZEight} and settles the block onto the surface below it.
 *
 * <p>The eight-direction counterpart of {@link AbstractBlockRoadSurfaceRotatableNSEW}, for work
 * zone devices laid along a line that does not run with the block grid. See
 * {@link RoadSurfaceHeight} for how the surface height is worked out.</p>
 *
 * <p>The offset is applied <em>after</em> the facing rotation the superclass performs, which is
 * why this overrides {@code getBoundingBox} rather than the rotated
 * {@code getBlockBoundingBox}: a vertical shift is unchanged by a horizontal rotation, but a
 * subclass box passed through the rotation twice is not.</p>
 *
 * @version 1.0
 * @see AbstractBlockRotatableHZEight
 * @see AbstractBlockRoadSurfaceRotatableNSEW
 * @see RoadSurfaceHeight
 * @since 2026.9
 */
public abstract class AbstractBlockRoadSurfaceRotatableHZEight
    extends AbstractBlockRotatableHZEight implements ICsmRoadSurfaceAware {

  /**
   * Constructs an {@link AbstractBlockRoadSurfaceRotatableHZEight} instance.
   *
   * @param material The material of the block.
   *
   * @since 1.0
   */
  public AbstractBlockRoadSurfaceRotatableHZEight(Material material) {
    super(material);
  }

  /**
   * Constructs an {@link AbstractBlockRoadSurfaceRotatableHZEight} instance.
   *
   * @param material         The material of the block.
   * @param soundType        The sound type of the block.
   * @param harvestToolClass The harvest tool class of the block.
   * @param harvestLevel     The harvest level of the block.
   * @param hardness         The block's hardness.
   * @param resistance       The block's resistance to explosions.
   * @param lightLevel       The block's light level.
   * @param lightOpacity     The block's light opacity.
   *
   * @since 1.0
   */
  public AbstractBlockRoadSurfaceRotatableHZEight(Material material,
      SoundType soundType,
      String harvestToolClass,
      int harvestLevel,
      float hardness,
      float resistance,
      float lightLevel,
      int lightOpacity) {
    this(null, material, soundType, harvestToolClass, harvestLevel, hardness, resistance,
        lightLevel, lightOpacity);
  }

  /**
   * Constructs an instance of a class that is used for more than one block.
   *
   * @param registryName     The registry name, or {@code null} if the class overrides
   *                         {@link #getBlockRegistryName()}.
   * @param material         The material of the block.
   * @param soundType        The sound type of the block.
   * @param harvestToolClass The harvest tool class of the block.
   * @param harvestLevel     The harvest level of the block.
   * @param hardness         The block's hardness.
   * @param resistance       The block's resistance to explosions.
   * @param lightLevel       The block's light level.
   * @param lightOpacity     The block's light opacity.
   *
   * @since 2026.12
   */
  public AbstractBlockRoadSurfaceRotatableHZEight(@Nullable String registryName,
      Material material,
      SoundType soundType,
      String harvestToolClass,
      int harvestLevel,
      float hardness,
      float resistance,
      float lightLevel,
      int lightOpacity) {
    super(registryName, material, soundType, harvestToolClass, harvestLevel, hardness, resistance,
        lightLevel, lightOpacity);
  }

  /**
   * Overridden method from {@link Block} which declares that this block renders at an offset from
   * its own cell.
   *
   * @return the offset type of the block
   *
   * @see AbstractBlockRoadSurface#getOffsetType()
   * @since 1.0
   */
  @Override
  @Nonnull
  public Block.EnumOffsetType getOffsetType() {
    return Block.EnumOffsetType.XYZ;
  }

  /**
   * Overridden method from {@link Block} which offsets the block's rendering downward onto the
   * surface below it.
   *
   * @param state the block state
   * @param world the block access
   * @param pos   the block position
   *
   * @return the render offset of the block
   *
   * @since 1.0
   */
  @Override
  @Nonnull
  public Vec3d getOffset(IBlockState state, IBlockAccess world, BlockPos pos) {
    return getRoadSurfaceOffsetVector(world, pos);
  }

  /**
   * Overridden method from {@link AbstractBlockRotatableHZEight} which applies the same downward
   * offset to the rotated bounding box that {@link #getOffset} applies to the rendering, so that
   * the block is selected and collided with where it is drawn.
   *
   * @param state  the block state
   * @param source the block access
   * @param pos    the block position
   *
   * @return the bounding box of the block, rotated and settled onto the surface below it
   *
   * @since 1.0
   */
  @Override
  @Nonnull
  public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return settleOntoRoad(super.getBoundingBox(state, source, pos), source, pos);
  }
}
