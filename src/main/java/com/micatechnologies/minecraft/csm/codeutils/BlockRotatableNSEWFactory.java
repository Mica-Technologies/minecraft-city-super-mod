package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A block that faces north, south, east or west and has no behaviour of its own, made from a name
 * and settings. A block that carries a marker interface is a nested class here, or in the module
 * that needs it, since a marker has to be known inside the {@code Block} constructor.
 *
 * @see CsmBlockSettings
 * @since 2026.12
 */
public class BlockRotatableNSEWFactory extends AbstractBlockRotatableNSEW
    implements ICsmSettingsBlock {

  private static final CsmPending<CsmBlockSettings> SETTINGS = new CsmPending<>();

  private final CsmBlockSettings settings;

  /**
   * Constructs a block.
   *
   * @param registryName its registry name
   * @param settings     everything else about it
   */
  public BlockRotatableNSEWFactory(String registryName, CsmBlockSettings settings) {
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

  /**
   * The same block, drawn to meet the pole behind it. A separate class because the opt-in is a
   * marker interface, which has to be known inside the {@code Block} constructor.
   *
   * @see ICsmPoleFitted
   */
  public static class PoleFitted extends BlockRotatableNSEWFactory implements ICsmPoleFitted {

    public PoleFitted(String registryName, CsmBlockSettings settings) {
      super(registryName, settings);
    }
  }

  /**
   * The same block, ignored by traffic poles beside it.
   *
   * @see ICsmTrafficPoleBystander
   */
  public static class Bystander extends BlockRotatableNSEWFactory
      implements ICsmTrafficPoleBystander {

    public Bystander(String registryName, CsmBlockSettings settings) {
      super(registryName, settings);
    }
  }
}
