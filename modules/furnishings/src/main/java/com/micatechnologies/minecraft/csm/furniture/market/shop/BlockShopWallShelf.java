package com.micatechnologies.minecraft.csm.furniture.market.shop;

/**
 * A shop wall shelf: store shelving hung against a wall, its item drawn on its shelves by
 * {@link TileEntityShopRenderer}. Shelves side by side join into one run, brackets only at its
 * ends ({@link #LEFT}, {@link #RIGHT}).
 *
 * @since 2026.10
 */
public class BlockShopWallShelf extends AbstractBlockShopShelving {

  /**
   * Constructs a shop wall shelf.
   *
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths
   * @param display      where its item is drawn
   */
  public BlockShopWallShelf(String registryName, int[] box, ShopDisplay display) {
    super(registryName, box, display);
  }
}
