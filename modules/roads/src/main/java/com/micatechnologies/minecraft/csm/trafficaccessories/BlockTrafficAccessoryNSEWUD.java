package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmPoleFitted;
import com.micatechnologies.minecraft.csm.codeutils.ICsmRetiringBlock;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

public class BlockTrafficAccessoryNSEWUD extends AbstractBlockRotatableNSEWUD
    implements ICsmRetiringBlock, ICsmNoSnowAccumulation, ICsmTrafficPoleIgnored {

  /**
   * ThreadLocal used to pass the registry name to the superclass constructor. The AbstractBlock
   * constructor calls getBlockRegistryName() before subclass fields are initialized, so we
   * store the name here before calling super() and read it in getBlockRegistryName().
   */
  private static final ThreadLocal<String> PENDING_REGISTRY_NAME = new ThreadLocal<>();

  private final String registryName;
  private final AxisAlignedBB boundingBox;
  private final BlockRenderLayer renderLayer;
  private final boolean fullCube;
  /**
   * Optional registry id this block retires into when randomTick'd. Non-null means the block
   * is deprecated and will auto-replace itself with the named block (see
   * {@link ICsmRetiringBlock}). Null means this is a live block and retirement is skipped.
   */
  @Nullable
  private final String replacementBlockId;

  public BlockTrafficAccessoryNSEWUD(String registryName, AxisAlignedBB boundingBox,
      BlockRenderLayer renderLayer, float hardness, boolean fullCube) {
    this(registryName, boundingBox, renderLayer, hardness, fullCube, null);
  }

  public BlockTrafficAccessoryNSEWUD(String registryName, AxisAlignedBB boundingBox,
      BlockRenderLayer renderLayer, float hardness, boolean fullCube,
      @Nullable String replacementBlockId) {
    super(initRegistryName(registryName), SoundType.STONE, "pickaxe", 1, hardness, 10F, 0F, 0);
    this.registryName = registryName;
    this.boundingBox = boundingBox;
    this.renderLayer = renderLayer;
    this.fullCube = fullCube;
    this.replacementBlockId = replacementBlockId;
  }

  @Nullable
  @Override
  public String getReplacementBlockId() {
    return replacementBlockId;
  }

  private static Material initRegistryName(String name) {
    PENDING_REGISTRY_NAME.set(name);
    return Material.ROCK;
  }

  @Override
  public String getBlockRegistryName() {
    if (registryName != null) {
      return registryName;
    }
    return PENDING_REGISTRY_NAME.get();
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return boundingBox;
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return fullCube;
  }

  /** True for every one of these but a whole cube, whatever {@code fullCube} says. */
  @Override
  protected boolean leavesRoomInCell(IBlockState state) {
    return !FULL_BLOCK_AABB.equals(boundingBox);
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return renderLayer;
  }

  /**
   * The same accessory, drawn to meet the pole behind it: the light mounts. A separate class
   * because the opt-in is a marker interface, which has to be known inside the {@code Block}
   * constructor.
   *
   * @see ICsmPoleFitted
   * @since 2026.9
   */
  public static class PoleFitted extends BlockTrafficAccessoryNSEWUD implements ICsmPoleFitted {

    public PoleFitted(String registryName, AxisAlignedBB boundingBox,
        BlockRenderLayer renderLayer, float hardness, boolean fullCube) {
      super(registryName, boundingBox, renderLayer, hardness, fullCube);
    }
  }
}
