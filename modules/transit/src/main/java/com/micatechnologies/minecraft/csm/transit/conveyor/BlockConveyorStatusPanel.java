package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A line status panel on a short post: put it on a belt (or beside one) and it shows its line's
 * state (running, reversed, stopped, starting, emergency stop, jammed), the items a minute
 * passing the cell under it and the total ({@link TileEntityConveyorStatusPanel}). It faces the
 * player who places it.
 *
 * @since 2026.12
 */
public class BlockConveyorStatusPanel extends AbstractBlockRotatableNSEW
    implements ICsmTileEntityProvider {

  private static final ThreadLocal<String> PENDING = new ThreadLocal<>();
  private static final AxisAlignedBB BOX = new AxisAlignedBB(1 / 16.0, 0, 10 / 16.0, 15 / 16.0,
      15 / 16.0, 15 / 16.0);

  private final String registryName;

  public BlockConveyorStatusPanel(String registryName) {
    super(stash(registryName), SoundType.METAL, "pickaxe", 1, 1.0F, 4.0F, 0F, 0);
    this.registryName = registryName;
    PENDING.remove();
  }

  private static Material stash(String registryName) {
    PENDING.set(registryName);
    return Material.IRON;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING.get();
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return BOX;
  }

  @Nullable
  @Override
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    return NULL_AABB;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityConveyorStatusPanel.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityconveyorstatuspanel";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityConveyorStatusPanel();
  }
}
