package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A thermostat on a wall: the primary one and the zone thermostat. Right-clicking opens its
 * configuration GUI to set the comfort temperature range; it gives redstone power while it calls
 * for heating or cooling.
 *
 * @since 2026.12
 */
public abstract class AbstractBlockHvacThermostat extends AbstractBlockRotatableNSEWUD
    implements ICsmTileEntityProvider {

  private static final AxisAlignedBB BOX =
      new AxisAlignedBB(0.1875, 0.1875, 0.9, 0.8125, 0.625, 1.0);

  private final int guiId;

  /**
   * Constructs a thermostat.
   *
   * @param guiId its GUI's id, as {@link HvacGuiProvider} knows it
   */
  protected AbstractBlockHvacThermostat(int guiId) {
    super(Material.IRON, SoundType.METAL, "pickaxe", 1, 3F, 15F, 0F, 0);
    this.guiId = guiId;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return BOX;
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
  public boolean getBlockConnectsRedstone(IBlockState state,
      IBlockAccess access,
      BlockPos pos,
      @Nullable
      EnumFacing facing) {
    return true;
  }

  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  @Override
  public boolean canProvidePower(IBlockState state) {
    return true;
  }

  @Override
  public int getWeakPower(IBlockState state, IBlockAccess blockAccess, BlockPos pos,
      EnumFacing side) {
    TileEntity te = blockAccess.getTileEntity(pos);
    return te instanceof TileEntityHvacThermostatBase
        && ((TileEntityHvacThermostatBase) te).isCalling() ? 15 : 0;
  }

  @Override
  public int getStrongPower(IBlockState state, IBlockAccess blockAccess, BlockPos pos,
      EnumFacing side) {
    return getWeakPower(state, blockAccess, pos, side);
  }

  @Override
  public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state,
      EntityPlayer playerIn, EnumHand hand, EnumFacing facing,
      float hitX, float hitY, float hitZ) {
    if (hand != EnumHand.MAIN_HAND) {
      return true;
    }
    // Don't open GUI when using the HVAC linker tool — let the item handle the click
    if (playerIn.getHeldItem(hand).getItem() instanceof ItemHvacLinker) {
      return false;
    }
    playerIn.openGui(Csm.instance, guiId, worldIn, pos.getX(), pos.getY(), pos.getZ());
    return true;
  }

  @Override
  public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
    TileEntityHvacThermostatBase.onBlockBroken(worldIn, pos);
    super.breakBlock(worldIn, pos, state);
  }
}
