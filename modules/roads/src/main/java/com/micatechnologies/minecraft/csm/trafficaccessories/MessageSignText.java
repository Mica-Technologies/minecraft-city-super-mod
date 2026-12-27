package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmFontRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/** The amber text of the message signs: up to three centred lines, always fullbright. */
final class MessageSignText {

  private static final int TEXT_COLOR_AMBER = 0xFFAA00;

  private MessageSignText() {
  }

  /**
   * Draws the page a sign is showing.
   *
   * @param te      the sign
   * @param centerY the height of the text's middle, in model units
   * @param z       the plane it is drawn in
   * @param scale   its size
   */
  static void draw(TileEntityPortableMessageSign te, float centerY, float z, float scale) {
    int pageIdx = te.getCurrentPageIndex();
    String[] page = te.getPage(pageIdx);
    String line1 = page[0];
    String line2 = page[1];
    String line3 = page[2];

    if (line1.isEmpty() && line2.isEmpty() && line3.isEmpty()) {
      return;
    }

    CsmFontRenderer fr = CsmFontRenderer.electronicSign();

    // Force the lightmap unit to fullbright for the text pass. CsmFontRenderer.drawString
    // uses POSITION_TEX (no per-vertex lightmap), so it inherits the GL lightmap state set
    // by the prior BLOCK-format draws — which is the world's combined-light. Without this
    // override the LED text dims with the surrounding world instead of glowing.
    float prevBX = OpenGlHelper.lastBrightnessX;
    float prevBY = OpenGlHelper.lastBrightnessY;
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,
        AbstractPanelSignRenderer.LIGHTMAP_FULLBRIGHT_SKY,
        AbstractPanelSignRenderer.LIGHTMAP_FULLBRIGHT_BLOCK);

    GlStateManager.pushMatrix();

    GlStateManager.translate(AbstractPanelSignRenderer.CX, centerY, z);
    GlStateManager.rotate(180, 0, 1, 0);
    GlStateManager.scale(scale, -scale, scale);

    GlStateManager.depthMask(false);

    float lineSpacing = fr.FONT_HEIGHT + 2;
    float totalHeight = 3 * lineSpacing;
    float startY = -totalHeight / 2.0f + 1;

    // What drawString did per line, done once: the atlas, texturing and the amber, then every
    // non-empty line in one draw.
    fr.bindAtlas();
    GlStateManager.enableTexture2D();
    GlStateManager.color(((TEXT_COLOR_AMBER >> 16) & 0xFF) / 255.0f,
        ((TEXT_COLOR_AMBER >> 8) & 0xFF) / 255.0f, (TEXT_COLOR_AMBER & 0xFF) / 255.0f, 1.0f);
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
    addLine(fr, buf, line1, startY);
    addLine(fr, buf, line2, startY + lineSpacing);
    addLine(fr, buf, line3, startY + 2 * lineSpacing);
    tess.draw();
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

    GlStateManager.depthMask(true);

    GlStateManager.popMatrix();

    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevBX, prevBY);
  }

  /** Adds one line centred on the sign's axis, where drawString used to put it. */
  private static void addLine(CsmFontRenderer fr, BufferBuilder buf, String line, float textY) {
    if (!line.isEmpty()) {
      int textWidth = fr.getStringWidth(line);
      float textX = -textWidth / 2.0f;
      fr.addString(buf, line, (int) textX, (int) textY);
    }
  }
}
