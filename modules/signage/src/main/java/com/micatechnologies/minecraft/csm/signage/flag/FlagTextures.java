package com.micatechnologies.minecraft.csm.signage.flag;

import com.micatechnologies.minecraft.csm.signage.IdleBudget;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The textures a flag's cloth is drawn from: the one sheet every preset is on (a texture of its
 * own, never in the block atlas, so 220 flags cost the atlas nothing), and a small texture for
 * each custom design in sight, made the first time it is drawn. Past {@link #MAX_CUSTOM} of them,
 * those not drawn for a while are dropped.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
final class FlagTextures {

  static final ResourceLocation SHEET = new ResourceLocation("csm", "textures/flags/flags.png");

  /** A custom design's texture size: the cloth's 3 to 5. */
  private static final int CUSTOM_W = 48;
  private static final int CUSTOM_H = 80;
  private static final int MAX_CUSTOM = 64;
  /** The most kept even with all of them in sight: 30 KB each, so about 15 MB. */
  private static final int MAX_CUSTOM_IN_SIGHT = 512;
  private static final long IDLE_MILLIS = 1000;

  /** Design text to its texture. */
  private static final Map<String, DynamicTexture> CUSTOM = new HashMap<>();
  /** Which design goes next. Were one in sight to go, it would be drawn afresh every frame. */
  private static final IdleBudget<String> KEPT =
      new IdleBudget<>(MAX_CUSTOM, MAX_CUSTOM_IN_SIGHT, IDLE_MILLIS);

  private static final float[] WHOLE = {0f, 0f, 1f, 1f};

  private FlagTextures() {
  }

  /** Binds the preset sheet and returns the flag's rectangle on it (u0, v0, u1, v1). */
  static float[] bindPreset(String preset) {
    Minecraft.getMinecraft().getTextureManager().bindTexture(SHEET);
    FlagCatalogue catalogue = FlagCatalogue.get();
    return catalogue.uv(catalogue.orDefault(preset).cell);
  }

  /** Binds a custom design's texture, making it if this is the first sight of it. */
  static float[] bindCustom(FlagDesign design) {
    long now = System.currentTimeMillis();
    DynamicTexture texture = CUSTOM.get(design.text());
    if (texture != null) {
      KEPT.touch(design.text(), now);
    } else {
      texture = new DynamicTexture(CUSTOM_W, CUSTOM_H);
      int[] pixels = design.raster(CUSTOM_W, CUSTOM_H);
      System.arraycopy(pixels, 0, texture.getTextureData(), 0, pixels.length);
      texture.updateDynamicTexture();
      CUSTOM.put(design.text(), texture);
      KEPT.use(design.text(), 1, now);
      String unused;
      while ((unused = KEPT.next(now)) != null) {
        CUSTOM.remove(unused).deleteGlTexture();
      }
    }
    GlStateManager.bindTexture(texture.getGlTextureId());
    return WHOLE;
  }
}
