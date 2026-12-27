package com.micatechnologies.minecraft.csm.parks.amenities;

import com.micatechnologies.minecraft.csm.codeutils.BlockRotatableNSEWUDFactory;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.PotionTypes;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A water bubbler, short or tall. Right-clicking with a glass bottle fills it with water;
 * anything else plays a dispensing sound.
 *
 * @since 2026.12
 */
public class BlockWaterBubbler extends BlockRotatableNSEWUDFactory.Bystander {

  /**
   * @param registryName its registry name
   * @param settings     everything else about it
   */
  public BlockWaterBubbler(String registryName, CsmBlockSettings settings) {
    super(registryName, settings);
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    if (!world.isRemote) {
      ItemStack held = player.getHeldItem(hand);
      if (held.getItem() == Items.GLASS_BOTTLE) {
        held.shrink(1);
        ItemStack waterBottle = PotionUtils.addPotionToItemStack(
            new ItemStack(Items.POTIONITEM), PotionTypes.WATER);
        if (!player.addItemStackToInventory(waterBottle)) {
          player.dropItem(waterBottle, false);
        }
        world.playSound(null, pos, SoundEvents.ITEM_BOTTLE_FILL, SoundCategory.BLOCKS, 1.0F, 1.0F);
      } else {
        world.playSound(null, pos, SoundEvents.ITEM_BOTTLE_FILL, SoundCategory.BLOCKS, 0.5F, 1.2F);
      }
    }
    return true;
  }
}
