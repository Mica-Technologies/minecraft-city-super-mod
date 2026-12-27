package com.micatechnologies.minecraft.csm.transit;

import com.micatechnologies.minecraft.csm.codeutils.CsmFontRenderer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Text placing shared by the flight and bus boards' renderers.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class BoardText {

  private BoardText() {
  }

  /** Sixteenths as whole font units at a scale. */
  public static int u(float sixteenths, float scale) {
    return Math.round(sixteenths / scale);
  }

  /** The text cut short to fit a width in font units. For compiling a list, not every frame. */
  public static String fit(CsmFontRenderer fr, String text, float width) {
    String out = text;
    while (out.length() > 1 && fr.getStringWidth(out) > width) {
      out = out.substring(0, out.length() - 1).trim();
    }
    return out;
  }
}
