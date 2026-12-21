package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * An Escalator Module: a crated truss section with its steps, what an escalator or moving walkway
 * is built from in survival. The Escalator Planner spends one for each cell of a run (outside
 * creative), and a run taken down gives them back. Made in the CSM Fabricator like any block of
 * its tab; placed on its own it is only a crate.
 *
 * @version 1.0
 * @since 2026.12
 */
public class BlockEscalatorModule extends AbstractBlock {

  public static final String REGISTRY_NAME = "escalator_module";

  public BlockEscalatorModule() {
    super(Material.IRON, SoundType.METAL, "pickaxe", 1, 3.0F, 10.0F, 0F, 255);
  }

  @Override
  public String getBlockRegistryName() {
    return "escalator_module";
  }

  @Override
  @Nonnull
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    return FULL_BLOCK_AABB;
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return true;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return true;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.SOLID;
  }

  @Override
  @SideOnly(Side.CLIENT)
  public void addInformation(@Nonnull ItemStack stack, @Nullable World world,
      @Nonnull List<String> tooltip, @Nonnull ITooltipFlag flag) {
    tooltip.add(I18n.format("csm.escalator.module.tooltip"));
  }
}
