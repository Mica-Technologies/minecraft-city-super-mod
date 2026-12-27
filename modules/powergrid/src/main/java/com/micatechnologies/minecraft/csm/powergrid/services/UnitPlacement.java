package com.micatechnologies.minecraft.csm.powergrid.services;

import com.micatechnologies.minecraft.csm.codeutils.CsmUnitGuard;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * What the pieces of several cells share when one is placed where it has no room: the tanks, the
 * pedestal column, the access hatches and the sidewalk doors.
 *
 * @since 2026.12
 */
public final class UnitPlacement {

  private UnitPlacement() {
  }

  /**
   * Takes a placed unit back when something is in its way: the block the item placed goes, the
   * item comes back to a survival player, and the player is told where it was blocked.
   *
   * @param guard     the unit's guard, up while the placed block goes
   * @param placed    where the item placed its block
   * @param unit      the block to give back
   * @param blockedBy what is in the way
   * @param message   the translation key, given the position in the way
   */
  public static void refuse(CsmUnitGuard guard, World world, BlockPos placed,
      EntityLivingBase placer, Block unit, BlockPos blockedBy, String message) {
    guard.run(() -> world.setBlockToAir(placed));
    if (placer instanceof EntityPlayer) {
      EntityPlayer player = (EntityPlayer) placer;
      if (!player.capabilities.isCreativeMode) {
        ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(unit));
      }
      player.sendStatusMessage(new TextComponentTranslation(message, blockedBy.getX(),
          blockedBy.getY(), blockedBy.getZ()), true);
    }
  }
}
