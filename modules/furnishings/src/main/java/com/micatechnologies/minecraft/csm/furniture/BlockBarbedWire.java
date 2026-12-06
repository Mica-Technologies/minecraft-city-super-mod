package com.micatechnologies.minecraft.csm.furniture;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmFenceJoins;
import com.micatechnologies.minecraft.csm.codeutils.ICsmFence;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Barbed wire: the chain-link barbed-wire top's sleeve, V arms and strands, as a block of its own
 * to lay along a wall or a fence. It joins barbed wire beside it, its own and Building's
 * chain-link top (one stack group, {@link #BARBED_GROUP}), as a fence joins: strands run out to
 * each side it joins and the arms turn with the run, so a run turns a corner or a T and ends
 * where it ends (#400). A length on its own runs along its facing, as it always has.
 *
 * <p><b>State</b>: the facing is stored, as before; the four sides are actual state.</p>
 */
public class BlockBarbedWire extends AbstractBlockRotatableNSEWUD implements ICsmFence {

  /** The barbed-wire stack group, the same string as Building's chain-link top's. */
  public static final String BARBED_GROUP = "barbed";

  public static final PropertyBool NORTH = PropertyBool.create("north");
  public static final PropertyBool EAST = PropertyBool.create("east");
  public static final PropertyBool SOUTH = PropertyBool.create("south");
  public static final PropertyBool WEST = PropertyBool.create("west");

  public BlockBarbedWire() {
    super(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0);
  }

  @Override
  public String getBlockRegistryName() {
    return "barbedwire";
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, NORTH, EAST, SOUTH, WEST);
  }

  @Override
  public String getFenceStackGroup() {
    return BARBED_GROUP;
  }

  /** Only barbed wire runs into barbed wire. */
  @Override
  public boolean acceptsFenceJoin(IBlockAccess world, BlockPos pos, IBlockState state,
      EnumFacing side) {
    return CsmFenceJoins.stacksWith(world, pos.offset(side), BARBED_GROUP);
  }

  @Override
  public boolean canBeConnectedTo(IBlockAccess world, BlockPos pos, EnumFacing facing) {
    return CsmFenceJoins.canBeConnectedTo(this, world, pos, facing);
  }

  @Override
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
    return super.getActualState(state, worldIn, pos)
        .withProperty(NORTH, CsmFenceJoins.stacksWith(worldIn, pos.north(), BARBED_GROUP))
        .withProperty(EAST, CsmFenceJoins.stacksWith(worldIn, pos.east(), BARBED_GROUP))
        .withProperty(SOUTH, CsmFenceJoins.stacksWith(worldIn, pos.south(), BARBED_GROUP))
        .withProperty(WEST, CsmFenceJoins.stacksWith(worldIn, pos.west(), BARBED_GROUP));
  }

  /**
   * The cell the chain-link barbed-wire top model it draws fills: its V arms reach the cell's
   * edges, and its top strand is 14.5 pixels up.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return new AxisAlignedBB(0.000000, 0.000000, 0.000000, 1.000000, 0.906250, 1.000000);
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

  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }
}
