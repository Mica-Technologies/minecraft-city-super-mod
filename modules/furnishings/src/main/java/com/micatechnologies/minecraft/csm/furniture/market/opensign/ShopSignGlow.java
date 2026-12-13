package com.micatechnologies.minecraft.csm.furniture.market.opensign;

import com.micatechnologies.minecraft.csm.codeutils.CsmEmissiveOverlay;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Makes the lit OPEN signs glow without OptiFine (#423): each lit face's {@code _on_e}
 * companion, the tubes or the LEDs alone, is drawn over it at full brightness by
 * {@link CsmEmissiveOverlay}. An unlit sign shows its {@code _off} face, which has no
 * companion, so it goes dark with the switch. The cards are printed and do not glow.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class ShopSignGlow {

  /** The lit faces, as {@code gen_shop_open_signs.py} names them. */
  private static final String[] LIT_FACES = {"neon_red_blue_on", "neon_red_on",
      "neon_pink_blue_on", "neon_green_on", "led_on", "led_chase_on"};

  private static final String FOLDER = "blocks/furniture/market/opensign/";

  private ShopSignGlow() {
  }

  /**
   * Registers the overlay. Call from the module's client {@code preInit}.
   */
  public static void register() {
    List<ResourceLocation> textures = new ArrayList<>();
    for (String face : LIT_FACES) {
      textures.add(new ResourceLocation("csm", FOLDER + face));
    }
    CsmEmissiveOverlay.register(textures,
        location -> "csm".equals(location.getNamespace())
            && location.getPath().startsWith("open_sign_"));
  }
}
