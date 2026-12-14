package com.micatechnologies.minecraft.csm.furniture.residential;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmJoinFamilies;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import javax.annotation.Nonnull;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A commercial restroom's trough sink: a solid surface or stainless trough hung on the wall
 * with a sensor faucet over every block. Troughs placed side by side, in either finish, join
 * into one long trough, its end caps drawn only where the run stops, and turn L and T corners
 * by themselves as stairs do (#428): its one {@link #SHAPE} property (actual state, never stored,
 * worked out by {@link CsmRunCorners}) says whether it is a straight piece, where its run stops,
 * and which corner it turns, the lip, floor and back wall turning round the L into one trough.
 * Two troughs back to back, or side by side facing opposite ways, stay apart. Every straight
 * block's faucet fills a bucket or a bottle ({@link IWaterTap}) and runs for a moment for an
 * empty hand ({@link SensorFaucet}); a corner has no faucet. An appliance beside a straight block is plumbed; one beside a corner is
 * not.
 * Only the facing is stored, as it was when the trough joined only left and right, so a world
 * saved then loads unchanged.
 *
 * @since 2026.9
 */
public class BlockTroughSink extends BlockResidentialRun implements IWaterTap {

  /** The trough's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  private final double[] spout;

  /**
   * Constructs a trough sink.
   *
   * @param registryName its registry name, ending in its finish ({@code _stainless} is steel,
   *                     anything else solid surface)
   * @param box          one block's box facing north, in sixteenths
   * @param spout        the spout's outlet, {x, y, z} facing north in sixteenths
   */
  public BlockTroughSink(String registryName, int[] box, double[] spout) {
    super(registryName, box, registryName.endsWith("_stainless") ? FixtureMaterial.METAL
        : FixtureMaterial.PORCELAIN);
    this.spout = spout.clone();
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  /** Joins any trough sink in either finish ({@link CsmJoinFamilies#same}). */
  @Override
  protected IBlockState joinRun(IBlockState s, IBlockAccess world, BlockPos pos) {
    return s.withProperty(SHAPE, CsmRunCorners.shape(world, pos, this, FACING));
  }

  /**
   * A straight piece keeps the trough's box; a corner's is {@link BlockKitchenRun#cornerBox}. The
   * state is the actual one, turned to the block's facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    AxisAlignedBB box = super.getBlockBoundingBox(state, source, pos);
    if (state.getPropertyKeys().contains(SHAPE) && !state.getValue(SHAPE).isStraight()) {
      return BlockKitchenRun.cornerBox(box, state.getValue(SHAPE));
    }
    return box;
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (!state.getActualState(world, pos).getValue(SHAPE).isStraight()) {
      return false;
    }
    if (IWaterTap.fillAtTap(world, pos, player, hand)) {
      return true;
    }
    if (player.isSneaking() || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    SensorFaucet.run(world, pos, state.getValue(FACING), spout);
    return true;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }

  /** A corner has no bowl and no tap, so plumbs nothing beside it. */
  @Override
  public boolean hasTap(IBlockAccess world, BlockPos pos) {
    return world.getBlockState(pos).getActualState(world, pos).getValue(SHAPE).isStraight();
  }
}
