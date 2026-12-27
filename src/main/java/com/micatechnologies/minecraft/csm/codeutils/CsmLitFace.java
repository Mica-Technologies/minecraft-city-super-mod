package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * What a tile entity renderer needs to draw on a flat lit face: the frame that puts it on a
 * block's screen, the GL state around it, coloured quads, the block atlas's picture and text.
 *
 * <p>Every board draws the same way: {@link #enterScreen} (or its own transform), {@link #begin},
 * the quads or the picture, {@link #beginText}, the text, {@link #endText}, {@link #end}, and
 * {@code popMatrix}. A display list may hold only what goes between a pair, the {@link #quad} and
 * {@link #text} calls and the {@code Tessellator}'s begin and draw: the state in the pairs is set
 * outside the list, every frame.</p>
 *
 * <p>Nothing here allocates. Render thread only.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class CsmLitFace {

  private CsmLitFace() {
  }

  /**
   * Pushes the matrix and moves into a block's screen: the origin at the screen's top left corner
   * as its reader sees it, x to the reader's right and y down in sixteenths, and +z towards them.
   * The caller pops the matrix.
   *
   * @param x      the renderer's x, y and z
   * @param facing the way the block faces, horizontal
   * @param leftX  the screen's left edge as its reader sees it (its higher x), on the model facing
   *               north, in sixteenths
   * @param topY   its top edge, in sixteenths
   * @param faceZ  its surface, in sixteenths
   */
  public static void enterScreen(double x, double y, double z, EnumFacing facing, float leftX,
      float topY, float faceZ) {
    GlStateManager.pushMatrix();
    GlStateManager.translate(x + 0.5, y, z + 0.5);
    // Turned so the model's front (north) faces +z: the model's point (mx, my, mz) is
    // (8 - mx, my, 8 - mz) / 16 here, and the reader's right is +x.
    GlStateManager.rotate(-facing.getHorizontalAngle(), 0F, 1F, 0F);
    GlStateManager.translate((8 - leftX) / 16.0, topY / 16.0, (8 - faceZ) / 16.0);
    GlStateManager.scale(1 / 16.0, -1 / 16.0, 1 / 16.0);
  }

  /**
   * Sets the state a lit face is drawn in: no lighting, no culling, textured, white.
   *
   * @param fullbright whether to draw at full light; otherwise the light stays the block's own
   *
   * @return the light to give {@link #end}
   */
  public static long begin(boolean fullbright) {
    long light = (long) Float.floatToRawIntBits(OpenGlHelper.lastBrightnessX) << 32
        | Float.floatToRawIntBits(OpenGlHelper.lastBrightnessY) & 0xFFFFFFFFL;
    if (fullbright) {
      OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240f, 240f);
    }
    GlStateManager.disableLighting();
    GlStateManager.disableCull();
    GlStateManager.enableTexture2D();
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    return light;
  }

  /**
   * Puts back what {@link #begin} changed.
   *
   * @param light what {@link #begin} returned
   */
  public static void end(long light) {
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    GlStateManager.enableCull();
    GlStateManager.enableLighting();
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,
        Float.intBitsToFloat((int) (light >>> 32)), Float.intBitsToFloat((int) light));
  }

  /** Starts a draw of untextured coloured quads, for {@link #quad}. */
  public static BufferBuilder beginQuads() {
    GlStateManager.disableTexture2D();
    BufferBuilder buf = Tessellator.getInstance().getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
    return buf;
  }

  /** Draws what was added since {@link #beginQuads} and goes back to textures and white. */
  public static void endQuads() {
    Tessellator.getInstance().draw();
    GlStateManager.enableTexture2D();
    // The colours were per vertex, which leaves GL's own where the state manager does not know it.
    GlStateManager.resetColor();
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
  }

  /**
   * Sets the state text is drawn in (blended, no depth writes, the font's atlas bound) and moves
   * out from the face. {@link #endText} does not move back.
   *
   * @param fr   the font
   * @param lift how far towards the reader to move, in the current units
   */
  public static void beginText(CsmFontRenderer fr, float lift) {
    GlStateManager.enableBlend();
    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    GlStateManager.depthMask(false);
    fr.bindAtlas();
    GlStateManager.translate(0, 0, lift);
  }

  /** Puts back the state {@link #beginText} set, and white. */
  public static void endText() {
    GlStateManager.resetColor();
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    GlStateManager.depthMask(true);
    GlStateManager.disableBlend();
  }

  /** Adds an opaque quad on the face to a {@code POSITION_COLOR} buffer. */
  public static void quad(BufferBuilder buf, float x0, float y0, float x1, float y1, int rgb) {
    quad(buf, x0, y0, x1, y1, rgb, 0f);
  }

  /** Adds an opaque quad {@code z} in front of the face to a {@code POSITION_COLOR} buffer. */
  public static void quad(BufferBuilder buf, float x0, float y0, float x1, float y1, int rgb,
      float z) {
    int r = rgb >> 16 & 0xFF;
    int g = rgb >> 8 & 0xFF;
    int b = rgb & 0xFF;
    buf.pos(x0, y1, z).color(r, g, b, 255).endVertex();
    buf.pos(x1, y1, z).color(r, g, b, 255).endVertex();
    buf.pos(x1, y0, z).color(r, g, b, 255).endVertex();
    buf.pos(x0, y0, z).color(r, g, b, 255).endVertex();
  }

  /**
   * Adds one line of text to a {@code POSITION_TEX_COLOR} buffer, made smaller when it is too wide
   * and kept in the middle of its height.
   *
   * @param text   the text; null or empty adds nothing
   * @param x      its left edge, middle or right edge, as {@code align} says
   * @param top    the top of the line
   * @param height the line's height
   * @param maxW   the widest it may be
   * @param rgb    its colour
   * @param align  -1 for left, 0 for centred, 1 for right
   */
  public static void text(BufferBuilder buf, CsmFontRenderer fr, String text, float x, float top,
      float height, float maxW, int rgb, int align) {
    if (text == null || text.isEmpty()) {
      return;
    }
    float scale = height / fr.FONT_HEIGHT;
    int width = fr.getStringWidth(text);
    if (width * scale > maxW && width > 0) {
      scale = maxW / width;
    }
    float drawn = width * scale;
    float left = align < 0 ? x : align == 0 ? x - drawn / 2 : x - drawn;
    fr.addString(buf, text, 0, 0, left, top + (height - fr.FONT_HEIGHT * scale) / 2, scale, rgb);
  }

  /**
   * Draws the top of a block atlas sprite over the face, {@code w} by {@code h}. Binds the block
   * atlas.
   *
   * @param v1 where the picture ends down the sprite, 0 to 16
   * @param z  how far in front of the face
   */
  public static void atlasSprite(TextureAtlasSprite sprite, float w, float h, double v1,
      float z) {
    Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
    float left = sprite.getMinU();
    float right = sprite.getMaxU();
    float top = sprite.getMinV();
    float bottom = sprite.getInterpolatedV(v1);
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
    buf.pos(0, h, z).tex(left, bottom).endVertex();
    buf.pos(w, h, z).tex(right, bottom).endVertex();
    buf.pos(w, 0, z).tex(right, top).endVertex();
    buf.pos(0, 0, z).tex(left, top).endVertex();
    tess.draw();
  }

  /** Sets the current colour, opaque, from {@code 0xRRGGBB}. */
  public static void colour(int rgb) {
    GlStateManager.color((rgb >> 16 & 0xFF) / 255f, (rgb >> 8 & 0xFF) / 255f, (rgb & 0xFF) / 255f,
        1f);
  }
}
