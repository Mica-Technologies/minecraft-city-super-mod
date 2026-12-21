package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * An incline's or decline's item. Inclines rise half a block a cell, in pairs of pieces
 * ({@link ConveyorType}); this places whichever piece the one behind calls for, so a player just
 * lays inclines one after another, a block up every second one: the second piece of a pair goes
 * where the piece behind is a first piece (a block down for an incline, up for a decline), facing
 * the same way; anything else gets a first piece. The second pieces are hidden blocks named
 * {@code <first>_b}.
 *
 * @since 2026.12
 */
public class ItemBlockConveyorRamp extends ItemBlock {

  /** The second piece's registry name for a first piece's. */
  public static String secondPieceName(String first) {
    return first + "_b";
  }

  /** The first piece's registry name for a second piece's. */
  public static String firstPieceName(String second) {
    return second.endsWith("_b") ? second.substring(0, second.length() - 2) : second;
  }

  public ItemBlockConveyorRamp(Block block) {
    super(block);
  }

  @Override
  public boolean placeBlockAt(@Nonnull ItemStack stack, @Nonnull EntityPlayer player,
      @Nonnull World world, @Nonnull BlockPos pos, @Nonnull EnumFacing side, float hitX,
      float hitY, float hitZ, @Nonnull IBlockState newState) {
    IBlockState chosen = newState;
    if (block instanceof BlockConveyor && newState.getBlock() == block) {
      BlockConveyor first = (BlockConveyor) block;
      EnumFacing facing = newState.getValue(BlockConveyor.FACING);
      BlockPos behind = pos.offset(facing.getOpposite()).up(first.getType().climbs() ? -1 : 1);
      IBlockState back = world.getBlockState(behind);
      if (back.getBlock() == first && back.getValue(BlockConveyor.FACING) == facing) {
        Block second = CsmRegistry.getBlock(secondPieceName(first.getBlockRegistryName()));
        if (second instanceof BlockConveyor) {
          chosen = second.getDefaultState().withProperty(BlockConveyor.FACING, facing);
        }
      }
    }
    return super.placeBlockAt(stack, player, world, pos, side, hitX, hitY, hitZ, chosen);
  }
}
