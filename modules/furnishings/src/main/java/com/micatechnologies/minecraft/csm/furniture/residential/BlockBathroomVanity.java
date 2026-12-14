package com.micatechnologies.minecraft.csm.furniture.residential;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * The bathroom vanity: a cabinet under a stone vanity top with a porcelain basin and a tap in
 * every block. Vanities side by side, in any finish, join like kitchen base cabinets
 * ({@link KitchenLine#VANITY}, a line of their own, so a vanity never runs on into a kitchen):
 * one vanity top across them, end panels only where the run stops. They turn L and T corners
 * by themselves ({@link BlockKitchenRun}); a corner is a plain vanity
 * top over the cabinet, with no basin and no tap, and plumbs no appliance beside it. Right-click with an empty bucket or a glass
 * bottle to fill it at the tap ({@link IWaterTap}), on any block but a corner; with anything else
 * the doors open on nine slots.
 *
 * @since 2026.9
 */
public class BlockBathroomVanity extends BlockKitchenRun implements IWaterTap {

  private static final int[] BOX = {0, 0, 3, 16, 15, 16};

  /**
   * Constructs a vanity.
   *
   * @param registryName its registry name, ending in its finish
   */
  public BlockBathroomVanity(String registryName) {
    super(registryName, BOX, KitchenLine.VANITY, 9, KitchenFront.DOORS);
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    return (!isCorner(state.getActualState(world, pos))
        && IWaterTap.fillAtTap(world, pos, player, hand))
        || super.onBlockActivated(world, pos, state, player, hand, side, hitX, hitY, hitZ);
  }

  /** A corner has no bowl and no tap, so plumbs nothing beside it. */
  @Override
  public boolean hasTap(IBlockAccess world, BlockPos pos) {
    return !isCorner(world.getBlockState(pos).getActualState(world, pos));
  }
}
