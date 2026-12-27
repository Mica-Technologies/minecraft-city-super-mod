package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A block that faces any of the six ways and has no behaviour of its own, made from a name and
 * settings, so that blocks which differ only in data need no class each.
 *
 * @see CsmBlockSettings
 * @since 2026.4
 */
public class BlockRotatableNSEWUDFactory extends AbstractBlockRotatableNSEWUD
    implements ICsmSettingsBlock {

  private static final CsmPending<CsmBlockSettings> SETTINGS = new CsmPending<>();

  private final CsmBlockSettings settings;

  /**
   * Constructs a block.
   *
   * @param registryName its registry name
   * @param settings     everything else about it
   */
  public BlockRotatableNSEWUDFactory(String registryName, CsmBlockSettings settings) {
    super(registryName, SETTINGS.stash(settings, settings.material), settings.soundType,
        settings.harvestTool, settings.harvestLevel, settings.hardness, settings.resistance,
        settings.getLightLevel(), settings.getLightOpacity());
    this.settings = settings;
    SETTINGS.clear();
  }

  /**
   * Full constructor with all configurable properties.
   */
  public BlockRotatableNSEWUDFactory(String registryName, Material material, SoundType soundType,
      String harvestToolClass, int harvestLevel, float hardness, float resistance,
      float lightLevel, int lightOpacity, AxisAlignedBB boundingBox,
      boolean opaqueCube, boolean fullCube, boolean connectsRedstone,
      BlockRenderLayer renderLayer, boolean passable, boolean nullCollision) {
    this(registryName, settings(material, soundType, harvestToolClass, harvestLevel, hardness,
        resistance, lightLevel, lightOpacity, boundingBox, opaqueCube, fullCube,
        connectsRedstone, renderLayer, passable, nullCollision));
  }

  /**
   * Convenience constructor for standard non-opaque, non-full-cube blocks with no redstone,
   * CUTOUT_MIPPED render layer, and custom bounding box.
   */
  public BlockRotatableNSEWUDFactory(String registryName, AxisAlignedBB boundingBox) {
    this(registryName, CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F)
        .box(boundingBox));
  }

  private static CsmBlockSettings settings(Material material, SoundType soundType,
      String harvestToolClass, int harvestLevel, float hardness, float resistance,
      float lightLevel, int lightOpacity, AxisAlignedBB boundingBox, boolean opaqueCube,
      boolean fullCube, boolean connectsRedstone, BlockRenderLayer renderLayer, boolean passable,
      boolean nullCollision) {
    CsmBlockSettings s = CsmBlockSettings.of(material, soundType, harvestToolClass, harvestLevel,
        hardness, resistance).light(lightLevel, lightOpacity).box(boundingBox).layer(renderLayer);
    s = opaqueCube ? s.opaqueCube() : s;
    s = fullCube ? s.fullCube() : s;
    s = connectsRedstone ? s.connectsRedstone() : s;
    s = passable ? s.passable() : s;
    return nullCollision ? s.noCollision() : s;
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
   * @since 2026.9
   */
  public static class PoleFitted extends BlockRotatableNSEWUDFactory implements ICsmPoleFitted {

    public PoleFitted(String registryName, Material material, SoundType soundType,
        String harvestToolClass, int harvestLevel, float hardness, float resistance,
        float lightLevel, int lightOpacity, AxisAlignedBB boundingBox,
        boolean opaqueCube, boolean fullCube, boolean connectsRedstone,
        BlockRenderLayer renderLayer, boolean passable, boolean nullCollision) {
      super(registryName, material, soundType, harvestToolClass, harvestLevel, hardness,
          resistance, lightLevel, lightOpacity, boundingBox, opaqueCube, fullCube,
          connectsRedstone, renderLayer, passable, nullCollision);
    }

    public PoleFitted(String registryName, CsmBlockSettings settings) {
      super(registryName, settings);
    }
  }

  /**
   * The same block, ignored by traffic poles beside it.
   *
   * @see ICsmTrafficPoleBystander
   */
  public static class Bystander extends BlockRotatableNSEWUDFactory
      implements ICsmTrafficPoleBystander {

    public Bystander(String registryName, CsmBlockSettings settings) {
      super(registryName, settings);
    }
  }
}
