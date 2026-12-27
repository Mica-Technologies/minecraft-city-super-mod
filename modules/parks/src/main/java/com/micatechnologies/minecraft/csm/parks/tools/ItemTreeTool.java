package com.micatechnologies.minecraft.csm.parks.tools;

import com.micatechnologies.minecraft.csm.codeutils.AbstractItem;
import javax.annotation.Nonnull;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;

/**
 * A tree tool, fuelled or by hand: it wears out, cannot be repaired and, like every CSM tool,
 * cannot be enchanted.
 *
 * @since 2026.12
 */
public abstract class ItemTreeTool extends AbstractItem {

  /**
   * @param durability how many uses it lasts
   */
  protected ItemTreeTool(int durability) {
    super(durability, 1);
    setNoRepair();
    setFull3D();
  }

  @Override
  public boolean isEnchantable(@Nonnull ItemStack stack) {
    return false;
  }

  @Override
  public int getItemEnchantability() {
    return 0;
  }

  @Override
  public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
    return false;
  }

  @Override
  public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
    return false;
  }
}
