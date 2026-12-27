package com.micatechnologies.minecraft.csm.healthcare.queue;

import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmFontRenderer;
import com.micatechnologies.minecraft.csm.codeutils.CsmLitFace;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.codeutils.CsmSharedDisplayLists;
import com.micatechnologies.minecraft.csm.healthcare.HealthcareScreenSprites;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * Draws the now-serving display's screen: its texture again, lit, and on it NOW SERVING across
 * the header band, the number in big figures, and the desk under it.
 *
 * <p>Built as the ED tracking board's renderer is: each piece of text is a display list shared by
 * every display ({@link CsmSharedDisplayLists}), compiled the first time it is shown and keyed by
 * a bounded value (the number 0-999, the desk 0-99), centred on the screen in the font's units.
 * Following "Display lists: one texture, no cached state" in {@code TRAFFIC_SIGNAL_SYSTEM.md},
 * the lists hold geometry only: the font atlas, the colours, the depth mask and the fullbright
 * lightmap are set outside them, every frame. The tile entity's render range stops it past 48
 * blocks ({@link TileEntityNowServingDisplay#getMaxRenderDistanceSquared}).</p>
 *
 * <p>The screen's place and bands are {@code gen_healthcare_patient_areas.py}'s ({@code NS_W},
 * {@code NS_H}, {@code NS_SCREEN_Z}, {@code NS_HEADER}): change one, change both.</p>
 *
 * @since 2026.10
 */
@SideOnly(Side.CLIENT)
public class TileEntityNowServingDisplayRenderer
    extends TileEntitySpecialRenderer<TileEntityNowServingDisplay> {

  private static final float SCREEN_LEFT_X = 15.0f;
  private static final float SCREEN_TOP_Y = 12.5f;
  private static final float SCREEN_Z = 13.7f;
  static final float WIDTH = 14.0f;
  private static final float HEIGHT = 9.0f;
  static final float HEADER = 2.0f;
  static final float HEAD_TEXT_H = 1.1f;
  static final float NUMBER_TEXT_H = 4.6f;
  static final float NUMBER_TOP = 2.6f;
  static final float DESK_TEXT_H = 1.0f;
  static final float DESK_TOP = 7.55f;
  private static final float SCREEN_LIFT = 0.02f;
  private static final float TEXT_LIFT = 0.02f;

  static final int HEAD_COLOUR = 0xFFFFFF;
  static final int NUMBER_COLOUR = 0xFFB428;
  static final int DESK_COLOUR = 0xBFE4F2;

  private static final CsmSharedDisplayLists LISTS = new CsmSharedDisplayLists(
      "now_serving_text");

  private static final int KIND_HEAD = 0;
  private static final int KIND_NUMBER = 1;
  private static final int KIND_DESK = 2;

  @Override
  public void render(TileEntityNowServingDisplay te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {
    if (te == null || te.getWorld() == null) {
      return;
    }
    CsmFontRenderer fr = CsmFontRenderer.highwayGothic();

    CsmLitFace.enterScreen(x, y, z, te.getFacing(), SCREEN_LEFT_X, SCREEN_TOP_Y, SCREEN_Z);
    long light = CsmLitFace.begin(true);

    // The screen's texture, a hair in front of the baked one, looked up once a stitch
    CsmLitFace.atlasSprite(HealthcareScreenSprites.nowServing(), WIDTH, HEIGHT,
        16.0 * HEIGHT / WIDTH, SCREEN_LIFT);

    CsmLitFace.beginText(fr, SCREEN_LIFT + TEXT_LIFT);

    CsmLitFace.colour(HEAD_COLOUR);
    at((HEADER - HEAD_TEXT_H) / 2, HEAD_TEXT_H, fr);
    draw(fr, KIND_HEAD, 0);
    GlStateManager.popMatrix();
    CsmLitFace.colour(NUMBER_COLOUR);
    at(NUMBER_TOP, NUMBER_TEXT_H, fr);
    draw(fr, KIND_NUMBER, te.getNumber());
    GlStateManager.popMatrix();
    if (te.getDesk() > 0) {
      CsmLitFace.colour(DESK_COLOUR);
      at(DESK_TOP, DESK_TEXT_H, fr);
      draw(fr, KIND_DESK, te.getDesk());
      GlStateManager.popMatrix();
    }

    CsmLitFace.endText();
    CsmLitFace.end(light);
    GlStateManager.popMatrix();
  }

  /** Moves to a line's top and scales the font to its height; the caller pops. */
  private static void at(float top, float height, CsmFontRenderer fr) {
    float scale = height / fr.FONT_HEIGHT;
    GlStateManager.pushMatrix();
    GlStateManager.translate(0, top, 0);
    GlStateManager.scale(scale, scale, 1);
  }

  /** Replays a text's list, compiling it the first time. */
  private static void draw(CsmFontRenderer fr, int kind, int value) {
    long key = ((long) kind << 32) | (value & 0xFFFFFFFFL);
    boolean bake = !CsmRenderToggles.sharedBakesPerFrame;
    if (!bake || !LISTS.call(key)) {
      int list = bake ? LISTS.begin(key) : CsmDisplayListCache.NO_LIST;
      add(fr, kind, value);
      LISTS.end(list);
    }
  }

  /** The text a kind and value show. */
  static String text(int kind, int value) {
    switch (kind) {
      case KIND_HEAD:
        return "NOW SERVING";
      case KIND_NUMBER:
        return value <= 0 ? "---" : String.format("%03d", value);
      default:
        return "DESK " + value;
    }
  }

  private static float height(int kind) {
    return kind == KIND_HEAD ? HEAD_TEXT_H : kind == KIND_NUMBER ? NUMBER_TEXT_H : DESK_TEXT_H;
  }

  /** One line centred across the screen, in the font's units at its height. Geometry only. */
  private static void add(CsmFontRenderer fr, int kind, int value) {
    String s = text(kind, value);
    float scale = height(kind) / fr.FONT_HEIGHT;
    int width = fr.getStringWidth(s);
    int x = Math.round(WIDTH / 2 / scale - width / 2.0f);
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
    fr.addString(buf, s, x, 0);
    tess.draw();
  }
}
