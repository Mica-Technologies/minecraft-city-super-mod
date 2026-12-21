package com.micatechnologies.minecraft.csm.powergrid.telecom;

import com.micatechnologies.minecraft.csm.codeutils.ICsmPoleFitted;
import com.micatechnologies.minecraft.csm.powergrid.services.BlockUtilityFixture;
import net.minecraft.util.BlockRenderLayer;
import com.micatechnologies.minecraft.csm.codeutils.ICsmRadioRepeater;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A small cell's radio unit on the side of a street pole, below its canister antenna: a finned
 * radio on a two-strap bracket whose straps reach back to the pole's skin. It is
 * {@link ICsmPoleFitted}, so its actual state carries the width of the pole behind it and the
 * blockstate picks the bracket drawn for that pole; against anything that is not a pole it takes
 * the widest pole's bracket, which reaches least far. Placed against the pole's side, facing the
 * player. Twelve states, no tile entity.
 *
 * @since 2026.9
 */
public class BlockPoleRadio extends BlockUtilityFixture implements ICsmPoleFitted, ICsmRadioRepeater {

  /**
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths
   */
  public BlockPoleRadio(String registryName, double[] box) {
    super(registryName, box);
  }

  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.SOLID;
  }

  /** A two-way radio repeater (small cell radio: a street-level site). */
  @Override
  public int getRepeaterRange(World world, BlockPos pos) {
    return TelecomRepeaters.range(pos, 500, 4, 1000);
  }

  @Override
  public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    super.onBlockAdded(world, pos, state);
    TelecomRepeaters.added(this, world, pos);
  }

  @Override
  public void breakBlock(World world, BlockPos pos, IBlockState state) {
    TelecomRepeaters.broken(world, pos);
    super.breakBlock(world, pos, state);
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY,
      float hitZ) {
    return TelecomRepeaters.activated(this, world, pos, player, hand)
        || super.onBlockActivated(world, pos, state, player, hand, facing, hitX, hitY, hitZ);
  }
}
