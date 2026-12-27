package com.micatechnologies.minecraft.csm.furniture.market.shop;

import com.micatechnologies.minecraft.csm.codeutils.CsmContainer;

/**
 * The counter screen's container: no slots at all. It exists because FML opens a screen from the
 * server only when there is a container to go with it; trades go by {@link ShopActionPacket}.
 *
 * @since 2026.10
 */
public class ContainerShopCounter extends CsmContainer {

  private final TileEntityShop shop;

  public ContainerShopCounter(TileEntityShop shop) {
    super(shop);
    this.shop = shop;
  }

  public TileEntityShop getShop() {
    return shop;
  }
}
