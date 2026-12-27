package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A block with its fence, slab and stairs, made from a name and settings. The settings are the
 * whole block's; the variants take what {@link AbstractBlockSetBasic} gives them.
 *
 * @see CsmBlockSettings
 * @since 2026.12
 */
public class BlockSetFactory extends AbstractBlockSetBasic implements ICsmSettingsBlock {

  private static final CsmPending<CsmBlockSettings> SETTINGS = new CsmPending<>();

  private final CsmBlockSettings settings;

  /**
   * Constructs a set.
   *
   * @param registryName its registry name
   * @param settings     everything else about it
   */
  public BlockSetFactory(String registryName, CsmBlockSettings settings) {
    super(registryName, SETTINGS.stash(settings, settings.material), settings.soundType,
        settings.harvestTool, settings.harvestLevel, settings.hardness, settings.resistance,
        settings.getLightLevel(), settings.getLightOpacity());
    this.settings = settings;
    SETTINGS.clear();
  }

  @Override
  public CsmBlockSettings getBlockSettings() {
    return SETTINGS.resolve(settings);
  }

  @Override
  protected boolean leavesRoomInCell(IBlockState state) {
    return getBlockSettings().leavesRoomInCell();
  }

  @Override
  public boolean isPassable(IBlockAccess world, BlockPos pos) {
    return getBlockSettings().isPassable() || super.isPassable(world, pos);
  }

  @Override
  @Nullable
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world,
      BlockPos pos) {
    return getBlockSettings().hasCollision() ? super.getCollisionBoundingBox(state, world, pos)
        : NULL_AABB;
  }
}
