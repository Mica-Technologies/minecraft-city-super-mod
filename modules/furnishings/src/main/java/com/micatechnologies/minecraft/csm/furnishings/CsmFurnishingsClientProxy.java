package com.micatechnologies.minecraft.csm.furnishings;

import com.micatechnologies.minecraft.csm.furniture.market.opensign.ShopSignGlow;
import com.micatechnologies.minecraft.csm.furniture.market.opensign.TileEntityShopDoorCard;
import com.micatechnologies.minecraft.csm.furniture.market.opensign.TileEntityShopDoorCardRenderer;
import com.micatechnologies.minecraft.csm.furniture.market.shop.TileEntityShop;
import com.micatechnologies.minecraft.csm.furniture.market.shop.TileEntityShopRenderer;
import com.micatechnologies.minecraft.csm.furniture.office.TileEntityCubicleNamePlate;
import com.micatechnologies.minecraft.csm.furniture.office.TileEntityCubicleNamePlateRenderer;
import com.micatechnologies.minecraft.csm.furniture.residential.TileEntityCeilingFan;
import com.micatechnologies.minecraft.csm.furniture.residential.TileEntityCeilingFanRenderer;
import com.micatechnologies.minecraft.csm.furniture.residential.TileEntityResidentialClock;
import com.micatechnologies.minecraft.csm.furniture.residential.TileEntityResidentialClockRenderer;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * Client proxy for the Furniture &amp; Novelties module: binds this module's tile-entity special
 * renderers once Forge reaches initialization -- the Residential clocks' time, the ceiling
 * fan's turning blades, the words on a cubicle panel's name plate, the goods on a shop's
 * shelves and a card hung on a door's swinging glass. Before the models are baked it has the lit
 * OPEN signs glow without OptiFine.
 *
 * @since 2026.9
 */
public class CsmFurnishingsClientProxy extends CsmFurnishingsCommonProxy {

  @Override
  public void preInit(FMLPreInitializationEvent event) {
    ShopSignGlow.register();
  }

  @Override
  public void init(FMLInitializationEvent event) {
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityResidentialClock.class,
        new TileEntityResidentialClockRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityCeilingFan.class,
        new TileEntityCeilingFanRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityCubicleNamePlate.class,
        new TileEntityCubicleNamePlateRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityShop.class,
        new TileEntityShopRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityShopDoorCard.class,
        new TileEntityShopDoorCardRenderer());
  }
}
