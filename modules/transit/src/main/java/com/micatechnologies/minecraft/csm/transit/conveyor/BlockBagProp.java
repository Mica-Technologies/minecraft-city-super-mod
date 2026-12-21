package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.transit.platform.BlockPlatformFixture;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/**
 * A bag: a suitcase, duffel, backpack, garment bag, golf bag or box. Placed, it is a prop that
 * faces the player; dropped or put on a belt it is an {@link EntityBaggage}, which rides the belt
 * drawn as this block's model at full size rather than as a small spinning item. One to a stack,
 * as a bag on a belt is one bag.
 *
 * @since 2026.12
 */
public class BlockBagProp extends BlockPlatformFixture {

  /**
   * Constructs a bag.
   *
   * @param registryName its registry name
   * @param box          its box facing north: x0, y0, z0, x1, y1, z1 in sixteenths
   */
  public BlockBagProp(String registryName, double[] box) {
    super(registryName, box);
  }

  @Override
  protected ItemBlock createItemBlock() {
    ItemBlock item = new ItemBlock(this) {
      @Override
      public boolean hasCustomEntity(@Nonnull ItemStack stack) {
        return true;
      }

      @Nullable
      @Override
      public Entity createEntity(@Nonnull World world, @Nonnull Entity location,
          @Nonnull ItemStack itemstack) {
        return EntityBaggage.replacing(world, location, itemstack);
      }
    };
    item.setMaxStackSize(1);
    return item;
  }
}
