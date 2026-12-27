package com.micatechnologies.minecraft.csm.venues.av;

import static com.micatechnologies.minecraft.csm.codeutils.CsmLitFace.quad;
import static com.micatechnologies.minecraft.csm.codeutils.CsmLitFace.text;

import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmFontRenderer;
import com.micatechnologies.minecraft.csm.codeutils.CsmLitFace;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * Draws what a centre-hung scoreboard's four screens show, fullbright, over the dark screens its
 * baked model draws (so past this renderer's range the board is still there, its screens off).
 *
 * <p>Two layouts. <b>Score</b>: the home and away names on bars in the teams' colours, the
 * scores under them, the clock in a panel in the middle, the period under it, the shots at the
 * foot. <b>Video</b>: the idle video over the top four-fifths and a strip along the foot with
 * the score, period and clock. Each face is drawn in its own frame: x to the right as seen, y
 * down, in pixels from the screen's top-left (16 to a block).</p>
 *
 * <p>Per face and frame: the panels as untextured quads, the video frame (a sheet bound on its
 * own and its frame picked from the time, so no animation optimiser can stop it), one display
 * list holding every glyph of the static text (names, scores, shots, period and labels: one
 * {@code POSITION_TEX_COLOR} draw, compiled when the text changes, a list for the long faces and
 * one for the short), and the clock drawn as it is, since it changes ten times a second under a
 * minute. Following "Display lists: one texture, no cached state", the lists hold geometry only:
 * the font atlas, blending and the depth mask are set outside them.</p>
 *
 * @since 2026.10
 */
@SideOnly(Side.CLIENT)
public class TileEntityScoreboardRenderer extends TileEntitySpecialRenderer<TileEntityScoreboard> {

  private static final CsmDisplayListCache LONG = new CsmDisplayListCache(
      "venue_scoreboard_long");
  private static final CsmDisplayListCache SHORT = new CsmDisplayListCache(
      "venue_scoreboard_short");

  private static final int BG = 0x06080C;
  private static final int PANEL = 0x121722;
  private static final int AMBER = 0xFFB428;
  private static final int YELLOW = 0xFFDC3C;
  private static final int PALE = 0xBFE4F2;
  private static final int WHITE = 0xFFFFFF;

  /** In front of the baked screen, blocks; then the layers in front of each other, pixels. */
  private static final float FACE_LIFT = 0.03f;
  private static final float TEXT_Z = 0.15f;

  /** The share of a screen the video takes in the video layout; the strip has the rest. */
  private static final float VIDEO_SHARE = 0.8f;

  /** The game clock's figures, one list per face kind, compiled when the reading changes. */
  private static final CsmDisplayListCache CLOCK_LONG = new CsmDisplayListCache(
      "venue_scoreboard_clock_long");
  private static final CsmDisplayListCache CLOCK_SHORT = new CsmDisplayListCache(
      "venue_scoreboard_clock_short");

  /** The panels' keys in the text caches, beside the static text's 0 (video) and 1 (score). */
  private static final long PANELS_VIDEO = 2L;
  private static final long PANELS_SCORE = 3L;

  /** Releases a board's lists. */
  static void release(BlockPos pos) {
    LONG.invalidate(pos);
    SHORT.invalidate(pos);
    CLOCK_LONG.invalidate(pos);
    CLOCK_SHORT.invalidate(pos);
  }

  @Override
  public boolean isGlobalRenderer(TileEntityScoreboard te) {
    return false;
  }

  @Override
  public void render(TileEntityScoreboard te, double x, double y, double z, float partialTicks,
      int destroyStage, float alpha) {
    if (te == null || te.getWorld() == null || CsmRenderToggles.skipVenueScoreboard) {
      return;
    }
    ScoreboardSize size = te.getSize();
    long now = te.getWorld().getTotalWorldTime();
    boolean score = te.showsScore(now);
    String clock = te.clockText(now, partialTicks);
    if (te.takeTextChange()) {
      release(te.getPos());
    }
    int frame = VenueVideo.frame(te.getWorld(), partialTicks);
    CsmFontRenderer fr = CsmFontRenderer.electronicSign();

    GlStateManager.pushMatrix();
    GlStateManager.translate(x + 0.5, y, z + 0.5);
    GlStateManager.rotate(-(te.getFacing().getHorizontalAngle() + 180.0F), 0F, 1F, 0F);

    long light = CsmLitFace.begin(true);

    for (int face = 0; face < 4; face++) {
      boolean longFace = face % 2 == 0;
      float hw = (longFace ? size.width : size.depth) / 2f;
      float hd = (longFace ? size.depth : size.width) / 2f;
      float w = (longFace ? size.longScreen() : size.shortScreen()) * 16f;
      float h = size.screenHeight() * 16f;
      GlStateManager.pushMatrix();
      GlStateManager.rotate(face * 90f, 0F, 1F, 0F);
      GlStateManager.translate(-hw + size.post, size.screenTop, hd + FACE_LIFT);
      GlStateManager.scale(1 / 16.0, -1 / 16.0, 1 / 16.0);

      GlStateManager.disableTexture2D();
      cachedPanels(te, score, longFace, w, h);
      GlStateManager.enableTexture2D();
      // a colour array leaves GL's current colour undefined, where the state cache cannot see
      GlStateManager.resetColor();
      GlStateManager.color(1f, 1f, 1f, 1f);
      if (!score) {
        VenueVideo.draw(frame, w, VIDEO_SHARE * h);
      }
      CsmLitFace.beginText(fr, TEXT_Z);
      staticText(te, fr, score, longFace, w, h);
      cachedClock(te, fr, clock, score, longFace, w, h);
      CsmLitFace.endText();
      GlStateManager.popMatrix();
    }

    CsmLitFace.end(light);
    GlStateManager.popMatrix();
  }

  // --- panels ----------------------------------------------------------------------

  /**
   * The panels from this face kind's list (beside its static text, released with it when the
   * text version moves, which the team colours are part of).
   */
  private static void cachedPanels(TileEntityScoreboard te, boolean score, boolean longFace,
      float w, float h) {
    if (CsmRenderToggles.venueScoreboardPerFrame) {
      panels(te, score, w, h);
      return;
    }
    CsmDisplayListCache cache = longFace ? LONG : SHORT;
    long key = score ? PANELS_SCORE : PANELS_VIDEO;
    if (!cache.call(te.getPos(), key)) {
      int list = cache.begin(te.getPos(), key);
      panels(te, score, w, h);
      cache.end(list);
    }
  }

  /**
   * The clock from this face kind's list, compiled again only when the reading changes (once a
   * second, ten times a second under a minute) rather than tessellated for every face every frame.
   */
  private static void cachedClock(TileEntityScoreboard te, CsmFontRenderer fr, String clock,
      boolean score, boolean longFace, float w, float h) {
    long key = clockKey(clock, score);
    boolean bake = key >= 0 && !CsmRenderToggles.venueScoreboardPerFrame;
    CsmDisplayListCache cache = longFace ? CLOCK_LONG : CLOCK_SHORT;
    if (!bake || !cache.call(te.getPos(), key)) {
      int list = CsmDisplayListCache.NO_LIST;
      if (bake) {
        // One reading at a time: the last one is never shown again.
        cache.invalidate(te.getPos());
        list = cache.begin(te.getPos(), key);
      }
      clockText(fr, clock, score, w, h);
      cache.end(list);
    }
  }

  /**
   * The clock reading and layout packed exactly into a key: seven bits a character, up to eight,
   * then the length and the layout. -1 for a reading too long to pack (drawn as it is).
   */
  static long clockKey(String clock, boolean score) {
    int n = clock.length();
    if (n > 8) {
      return -1L;
    }
    long key = 0;
    for (int i = 0; i < n; i++) {
      char c = clock.charAt(i);
      if (c > 0x7F) {
        return -1L;
      }
      key |= ((long) c) << (7 * i);
    }
    return key | ((long) n << 56) | (score ? 1L << 60 : 0L);
  }

  private static void panels(TileEntityScoreboard te, boolean score, float w, float h) {
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
    if (score) {
      quad(buf, 0, 0, w, h, BG, 0);
      quad(buf, 0.03f * w, 0.06f * h, 0.31f * w, 0.22f * h,
          VenueColours.rgb(te.getHomeColour()), 0.02f);
      quad(buf, 0.69f * w, 0.06f * h, 0.97f * w, 0.22f * h,
          VenueColours.rgb(te.getAwayColour()), 0.02f);
      quad(buf, 0.35f * w, 0.04f * h, 0.65f * w, 0.42f * h, PANEL, 0.02f);
    } else {
      float s = VIDEO_SHARE * h;
      quad(buf, 0, s, w, h, BG, 0);
      float bh = h - s;
      quad(buf, 0.012f * w, s + 0.2f * bh, 0.012f * w + 0.6f * bh, h - 0.2f * bh,
          VenueColours.rgb(te.getHomeColour()), 0.02f);
      quad(buf, 0.988f * w - 0.6f * bh, s + 0.2f * bh, 0.988f * w, h - 0.2f * bh,
          VenueColours.rgb(te.getAwayColour()), 0.02f);
    }
    tess.draw();
  }

  // --- text ----------------------------------------------------------------------------------

  /** The static text's list for this face's kind, compiled when missing. */
  private static void staticText(TileEntityScoreboard te, CsmFontRenderer fr, boolean score,
      boolean longFace, float w, float h) {
    CsmDisplayListCache cache = longFace ? LONG : SHORT;
    long key = score ? 1L : 0L;
    if (!cache.call(te.getPos(), key)) {
      int list = cache.begin(te.getPos(), key);
      drawStatic(te, fr, score, w, h);
      cache.end(list);
    }
  }

  private static void drawStatic(TileEntityScoreboard te, CsmFontRenderer fr, boolean score,
      float w, float h) {
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
    int homeInk = VenueColours.isLight(te.getHomeColour()) ? 0x101010 : WHITE;
    int awayInk = VenueColours.isLight(te.getAwayColour()) ? 0x101010 : WHITE;
    if (score) {
      float hx = 0.17f * w;
      float ax = 0.83f * w;
      float colW = 0.26f * w;
      text(buf, fr, upper(te.getHome()), hx, 0.08f * h, 0.12f * h, colW, homeInk, 0);
      text(buf, fr, upper(te.getAway()), ax, 0.08f * h, 0.12f * h, colW, awayInk, 0);
      text(buf, fr, Integer.toString(te.getHomeScore()), hx, 0.28f * h, 0.36f * h, colW, AMBER,
          0);
      text(buf, fr, Integer.toString(te.getAwayScore()), ax, 0.28f * h, 0.36f * h, colW, AMBER,
          0);
      text(buf, fr, "SHOTS " + te.getHomeShots(), hx, 0.76f * h, 0.1f * h, colW, PALE, 0);
      text(buf, fr, "SHOTS " + te.getAwayShots(), ax, 0.76f * h, 0.1f * h, colW, PALE, 0);
      text(buf, fr, "PERIOD", 0.5f * w, 0.5f * h, 0.08f * h, 0.28f * w, PALE, 0);
      text(buf, fr, upper(te.getPeriod()), 0.5f * w, 0.61f * h, 0.24f * h, 0.28f * w, AMBER,
          0);
    } else {
      float s = VIDEO_SHARE * h;
      float bh = h - s;
      float th = 0.56f * bh;
      float ty = s + (bh - th) / 2f;
      float sq = 0.012f * w + 0.6f * bh;
      text(buf, fr, upper(te.getHome()) + " " + te.getHomeScore(), sq + 0.02f * w, ty, th,
          0.36f * w - sq, WHITE, -1);
      text(buf, fr, te.getAwayScore() + " " + upper(te.getAway()), w - sq - 0.02f * w, ty, th,
          0.36f * w - sq, WHITE, 1);
      text(buf, fr, "PER " + upper(te.getPeriod()), 0.43f * w, ty, th, 0.11f * w, PALE, 0);
    }
    tess.draw();
  }

  /** The clock: the score layout's big yellow figures, or in the strip. Drawn every frame. */
  private static void clockText(CsmFontRenderer fr, String clock, boolean score, float w,
      float h) {
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
    if (score) {
      text(buf, fr, clock, 0.5f * w, 0.08f * h, 0.3f * h, 0.28f * w, YELLOW, 0);
    } else {
      float s = VIDEO_SHARE * h;
      float bh = h - s;
      float th = 0.56f * bh;
      text(buf, fr, clock, 0.57f * w, s + (bh - th) / 2f, th, 0.13f * w, YELLOW, 0);
    }
    tess.draw();
  }

  private static String upper(String s) {
    return s.toUpperCase(java.util.Locale.ROOT);
  }
}
