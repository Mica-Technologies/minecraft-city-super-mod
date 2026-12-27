package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmFontRenderer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.codeutils.CsmSharedDisplayLists;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * What a variable speed limit sign says: "SPEED LIMIT" over the posted speed. Two shared lists in
 * the font atlas, the speed's keyed on its value, each coloured from outside because the two are
 * drawn in different blacks. {@link CsmRenderToggles#sharedBakesPerFrame} draws them per frame,
 * for comparison.
 */
final class SpeedLimitLegend {

  private static final int TEXT_COLOR_BLACK = 0x111111;

  private final float speedScale;
  private final float speedY;
  private final float speedZ;
  private final float labelScale;
  private final float labelY;
  private final float labelZ;

  /** The posted speed, in the font atlas, keyed on its value. */
  private final CsmSharedDisplayLists speedLists;

  /** The constant "SPEED LIMIT" label, in the font atlas; one list, key 0. */
  private final CsmSharedDisplayLists labelLists;

  /**
   * Constructs one kind of sign's legend.
   *
   * @param name       what its list stores are called, ahead of {@code _digits} and {@code _label}
   * @param speedScale the speed's size
   * @param speedY     the height of the speed's middle, in model units
   * @param speedZ     the plane the speed is drawn in
   * @param labelScale the label's size
   * @param labelY     the height of the label's middle
   * @param labelZ     the plane the label is drawn in
   */
  SpeedLimitLegend(String name, float speedScale, float speedY, float speedZ, float labelScale,
      float labelY, float labelZ) {
    this.speedScale = speedScale;
    this.speedY = speedY;
    this.speedZ = speedZ;
    this.labelScale = labelScale;
    this.labelY = labelY;
    this.labelZ = labelZ;
    speedLists = new CsmSharedDisplayLists(name + "_digits");
    labelLists = new CsmSharedDisplayLists(name + "_label");
  }

  /**
   * Draws the speed and then the label, as drawString did: the atlas bound, texturing on, the
   * depth mask off and each in its own black, all set here outside the lists.
   */
  void draw(int speed) {
    // Fetched before any list is opened, so its lazy constructor cannot bind during a compile.
    CsmFontRenderer fr = CsmFontRenderer.highwayGothic();
    boolean bake = !CsmRenderToggles.sharedBakesPerFrame;

    GlStateManager.depthMask(false);
    fr.bindAtlas();
    GlStateManager.enableTexture2D();

    GlStateManager.color(((TEXT_COLOR_BLACK >> 16) & 0xFF) / 255.0f,
        ((TEXT_COLOR_BLACK >> 8) & 0xFF) / 255.0f, (TEXT_COLOR_BLACK & 0xFF) / 255.0f, 1.0f);
    if (!bake || !speedLists.call(speed)) {
      int list = bake ? speedLists.begin(speed) : CsmDisplayListCache.NO_LIST;
      drawSpeedText(fr, speed);
      speedLists.end(list);
    }

    GlStateManager.color(0.0f, 0.0f, 0.0f, 1.0f);
    if (!bake || !labelLists.call(0L)) {
      int list = bake ? labelLists.begin(0L) : CsmDisplayListCache.NO_LIST;
      drawLabelText(fr);
      labelLists.end(list);
    }

    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    GlStateManager.depthMask(true);
  }

  /**
   * Draws "SPEED" over "LIMIT". Geometry and matrix only (the matrix calls are not cached by
   * {@code GlStateManager}, so they compile into a list): the caller binds the atlas and sets the
   * colour.
   */
  private void drawLabelText(CsmFontRenderer fr) {
    GlStateManager.pushMatrix();

    GlStateManager.translate(AbstractPanelSignRenderer.CX, labelY, labelZ);
    GlStateManager.rotate(180, 0, 1, 0);
    GlStateManager.scale(labelScale, -labelScale, labelScale);

    String line1 = "SPEED";
    String line2 = "LIMIT";
    int w1 = fr.getStringWidth(line1);
    int w2 = fr.getStringWidth(line2);

    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
    fr.addString(buf, line1, -w1 / 2, -fr.FONT_HEIGHT - 1);
    fr.addString(buf, line2, -w2 / 2, 1);
    tess.draw();

    GlStateManager.popMatrix();
  }

  /**
   * Draws the posted speed centred in the lower zone. Geometry and matrix only: the caller binds
   * the atlas and sets the colour.
   */
  private void drawSpeedText(CsmFontRenderer fr, int speed) {
    String speedStr = String.valueOf(speed);

    GlStateManager.pushMatrix();

    GlStateManager.translate(AbstractPanelSignRenderer.CX, speedY, speedZ);
    GlStateManager.rotate(180, 0, 1, 0);
    GlStateManager.scale(speedScale, -speedScale, speedScale);

    int textWidth = fr.getStringWidth(speedStr);
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
    fr.addString(buf, speedStr, -textWidth / 2, -fr.FONT_HEIGHT / 2);
    tess.draw();

    GlStateManager.popMatrix();
  }
}
