package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/**
 * The item of an {@link ICsmUnitMaster} block: places the unit only where every one of its cells
 * is free, and otherwise tells the player which is not.
 *
 * <p>An item that puts the master somewhere other than the cell it is given overrides
 * {@link #placeBlockAt}, checks the new position with {@link #isRefusedAt} and calls
 * {@code super} with it.</p>
 *
 * @since 2026.12
 */
public class ItemMultiCellUnit extends ItemBlock {

  private final boolean protectsCells;

  /**
   * Constructs the item.
   *
   * @param block         the master
   * @param protectsCells whether spawn protection and claim mods are asked about every cell, not
   *                      only the master's
   */
  public <T extends Block & ICsmUnitMaster> ItemMultiCellUnit(T block, boolean protectsCells) {
    super(block);
    this.protectsCells = protectsCells;
  }

  /** What the player is told when {@code cell} is in the way. */
  protected ITextComponent blockedMessage(BlockPos cell) {
    return new TextComponentString(String.format("Not enough room -- blocked at %d, %d, %d",
        cell.getX(), cell.getY(), cell.getZ()));
  }

  /** Whether the unit may not fill {@code cell}; the player is told so. */
  protected final boolean isRefusedAt(World world, EntityPlayer player, BlockPos cell,
      EnumFacing side, ItemStack stack) {
    if (cell.getY() >= 0 && cell.getY() < world.getHeight()
        && world.getBlockState(cell).getBlock().isReplaceable(world, cell)
        && player.canPlayerEdit(cell, side, stack)
        && (!protectsCells || world.isBlockModifiable(player, cell))) {
      return false;
    }
    if (!world.isRemote) {
      player.sendStatusMessage(blockedMessage(cell), true);
    }
    return true;
  }

  @Override
  public boolean placeBlockAt(@Nonnull ItemStack stack, @Nonnull EntityPlayer player, World world,
      @Nonnull BlockPos pos, EnumFacing side, float hitX, float hitY, float hitZ,
      @Nonnull IBlockState newState) {
    for (BlockPos cell : ((ICsmUnitMaster) block).unitCells(pos, newState)) {
      if (isRefusedAt(world, player, cell, side, stack)) {
        return false;
      }
    }
    if (!super.placeBlockAt(stack, player, world, pos, side, hitX, hitY, hitZ, newState)) {
      return false;
    }
    // While Forge records a placement, onBlockAdded waits for its event unless the block has a
    // tile entity. Filling now puts every cell in that event, so a claim mod can refuse them.
    if (protectsCells && !world.isRemote && world.captureBlockSnapshots) {
      IBlockState placed = world.getBlockState(pos);
      if (placed.getBlock() == block) {
        CsmUnits.fillParts(world, pos, placed);
      }
    }
    return true;
  }
}
