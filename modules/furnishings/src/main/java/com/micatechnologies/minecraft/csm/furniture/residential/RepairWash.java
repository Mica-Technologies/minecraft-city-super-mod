package com.micatechnologies.minecraft.csm.furniture.residential;

import com.micatechnologies.minecraft.csm.furniture.appliance.ApplianceRecipe;
import java.util.function.Predicate;
import javax.annotation.Nonnull;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * The wash of a machine that repairs by washing: a damaged thing comes out of each wash a
 * twenty-fifth less worn, and stays in until it is whole.
 *
 * @since 2026.12
 */
final class RepairWash implements ApplianceRecipe {

  /** How much of a thing's durability a wash restores: one twenty-fifth. */
  private static final int REPAIR_PARTS = 25;

  private final Predicate<Item> washes;

  /**
   * Constructs a wash.
   *
   * @param washes which damageable items the machine takes
   */
  RepairWash(Predicate<Item> washes) {
    this.washes = washes;
  }

  @Override
  public boolean matches(@Nonnull ItemStack input) {
    return input.getCount() == 1 && input.isItemStackDamageable() && input.isItemDamaged()
        && washes.test(input.getItem());
  }

  @Nonnull
  @Override
  public ItemStack getResult(@Nonnull ItemStack input) {
    ItemStack out = input.copy();
    int part = Math.max(1, (out.getMaxDamage() + REPAIR_PARTS - 1) / REPAIR_PARTS);
    out.setItemDamage(Math.max(0, out.getItemDamage() - part));
    return out;
  }

  @Override
  public int getTicks(@Nonnull ItemStack input) {
    return 240;
  }

  @Override
  public boolean staysInInput(@Nonnull ItemStack result) {
    return result.isItemDamaged();
  }
}
