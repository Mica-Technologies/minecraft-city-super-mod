package com.micatechnologies.minecraft.csm.furniture.residential;

import static com.micatechnologies.minecraft.csm.furniture.residential.BlockResidentialTall.UPPER;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * What a piece two blocks tall shares, whatever it extends: placed as one piece, as a door is,
 * into its block and the one above it, and broken as one piece from either. {@link #UPPER} tells
 * the halves apart, and only the lower one drops the item.
 *
 * @see WidePieces
 * @since 2026.12
 */
final class TallPieces {

  private TallPieces() {
  }

  /** Whether there is room for the upper half over a lower half at {@code pos}. */
  static boolean hasRoomAbove(World world, BlockPos pos) {
    return pos.getY() < world.getHeight() - 1
        && world.getBlockState(pos.up()).getBlock().isReplaceable(world, pos.up());
  }

  /** Places the upper half over the lower half just placed at {@code pos}. */
  static void placeUpper(World world, BlockPos pos, IBlockState state) {
    world.setBlockState(pos.up(), state.withProperty(UPPER, true), 3);
  }

  /** A creative player breaking the upper half takes the lower with it, dropping nothing. */
  static void harvested(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
    if (state.getValue(UPPER) && player.capabilities.isCreativeMode
        && isBlock(world, pos.down(), state.getBlock())) {
      world.setBlockToAir(pos.down());
    }
  }

  /**
   * The other half goes with this one: the lower half clears the upper; an upper half broken on
   * its own breaks the lower, which drops the piece.
   */
  static void broken(World world, BlockPos pos, IBlockState state) {
    if (state.getValue(UPPER)) {
      if (isBlock(world, pos.down(), state.getBlock())) {
        world.destroyBlock(pos.down(), true);
      }
    } else if (isBlock(world, pos.up(), state.getBlock())) {
      world.setBlockToAir(pos.up());
    }
  }

  private static boolean isBlock(World world, BlockPos pos, Block block) {
    return world.getBlockState(pos).getBlock() == block;
  }
}
