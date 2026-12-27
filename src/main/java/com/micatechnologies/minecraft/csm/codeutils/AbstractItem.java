package com.micatechnologies.minecraft.csm.codeutils;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.CsmConstants;
import com.micatechnologies.minecraft.csm.CsmRegistry;
import javax.annotation.Nullable;
import mcp.MethodsReturnNonnullByDefault;
import net.minecraft.item.Item;

/**
 * Abstract item class which provides common methods and properties for all items in this mod.
 *
 * @version 1.0
 * @see Item
 * @since 2023.3
 */
@MethodsReturnNonnullByDefault
public abstract class AbstractItem extends Item implements IHasModel, ICsmItem {

  /** The name given to the constructor; {@code null} for a class that names itself. */
  @Nullable
  private final String givenName;

  /**
   * Constructs an AbstractItem using default values (0 damage, 64 stack size).
   *
   * @since 1.0
   */
  public AbstractItem() {
    this(0, 64);
  }

  /**
   * Constructs an AbstractItem.
   *
   * @param maxDamage    The maximum damage of the item.
   * @param maxStackSize The maximum stack size of the item.
   *
   * @since 1.0
   */
  public AbstractItem(int maxDamage, int maxStackSize) {
    this(null, maxDamage, maxStackSize);
  }

  /**
   * Constructs an AbstractItem whose class is used for more than one item, with default values
   * (0 damage, 64 stack size).
   *
   * @param registryName The registry name of the item.
   *
   * @since 2026.12
   */
  public AbstractItem(String registryName) {
    this(registryName, 0, 64);
  }

  /**
   * Constructs an AbstractItem whose class is used for more than one item.
   *
   * @param registryName The registry name, or {@code null} if the class overrides
   *                     {@link #getItemRegistryName()}.
   * @param maxDamage    The maximum damage of the item.
   * @param maxStackSize The maximum stack size of the item.
   *
   * @since 2026.12
   */
  public AbstractItem(@Nullable String registryName, int maxDamage, int maxStackSize) {
    this.givenName = registryName;
    setTranslationKey(getItemRegistryName());
    setRegistryName(CsmConstants.MOD_NAMESPACE, getItemRegistryName());
    setMaxDamage(maxDamage);
    setMaxStackSize(maxStackSize);
    CsmRegistry.registerItem(this);
  }

  /**
   * The name given to the constructor. A class that is only ever one item overrides this with its
   * name instead.
   */
  @Override
  public String getItemRegistryName() {
    if (givenName == null) {
      throw new IllegalStateException(getClass().getName()
          + " needs a registry name: pass one to the constructor or override"
          + " getItemRegistryName()");
    }
    return givenName;
  }

  /**
   * Registers the block's model.
   *
   * @since 1.0
   */
  @Override
  public void registerModels() {
    Csm.proxy.setCustomModelResourceLocation(this, 0, "inventory");
  }
}
