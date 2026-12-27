package com.micatechnologies.minecraft.csm.healthcare.clinical;

import com.micatechnologies.minecraft.csm.codeutils.CsmCompileBudget;
import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmFontRenderer;
import com.micatechnologies.minecraft.csm.codeutils.CsmLitFace;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.healthcare.HealthcareScreenSprites;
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
 * Draws the ED tracking board's screen: its texture again, lit, and on it the title, the clock,
 * the column heads and {@link #ROWS} beds (bed, patient initials, status, time in the department,
 * nurse) from {@link EdTrackingSchedule}, starting at the board's page.
 *
 * <p><b>The board's list.</b> What a board shows changes only with the world's minute (about
 * every 17 ticks) and its page, so each board keeps its whole page of text, the clock included,
 * in one flat display list ({@link CsmDisplayListCache}, one a board): every glyph quad placed
 * and scaled into the screen's sixteenths and coloured per vertex
 * ({@link CsmFontRenderer#addString(BufferBuilder, String, int, int, float, float, float, int)}),
 * in one draw. Replaying some forty shared lists a board, each under its own matrix and colour,
 * was about 20 us a board; a page list holding those pieces as forty draws, each under its own
 * matrix and {@code glColor}, about 11 us. Following "Display lists: one texture, no cached
 * state" in {@code TRAFFIC_SIGNAL_SYSTEM.md}, the list holds the font atlas's geometry only: the
 * atlas, the depth mask and the fullbright lightmap are set outside it, every frame, and
 * {@code GlStateManager.resetColor()} follows it. The screen quad stays outside it, on the block
 * atlas: one texture a list. The screen's sprite is looked up once a stitch
 * ({@link HealthcareScreenSprites}). The tile entity's render range stops it past 32 blocks
 * ({@link TileEntityEdTrackingBoard#getMaxRenderDistanceSquared}).</p>
 *
 * <p>The list is compiled again in place when {@link #pageKey} moves. Every board in the world
 * moves to the next minute on the same tick, so a board whose list is out of date asks
 * {@link CsmCompileBudget} first and draws its old list until its turn comes, a frame or two
 * later. {@link CsmRenderToggles#sharedBakesPerFrame} draws the same geometry every frame
 * instead, with no list.</p>
 *
 * <p>The screen's place and bands are {@code gen_healthcare_clinical.py}'s ({@code ED_W},
 * {@code ED_H}, {@code ED_SCREEN_Z}, {@code ED_HEADER}, {@code ED_COLHEAD}, {@code ED_PITCH}):
 * change one, change both.</p>
 *
 * @since 2026.10
 */
@SideOnly(Side.CLIENT)
public class TileEntityEdTrackingBoardRenderer
    extends TileEntitySpecialRenderer<TileEntityEdTrackingBoard> {

  /** Beds a board lists: a page. */
  static final int ROWS = 7;

  private static final float SCREEN_LEFT_X = 15.0f;
  private static final float SCREEN_TOP_Y = 12.5f;
  private static final float SCREEN_Z = 13.7f;
  static final float WIDTH = 14.0f;
  private static final float HEIGHT = 9.0f;
  static final float HEADER = 1.5f;
  static final float COLHEAD = 0.8f;
  static final float PITCH = 0.95f;
  static final float TEXT_H = 0.5f;
  static final float HEAD_TEXT_H = 0.38f;
  static final float TITLE_TEXT_H = 0.62f;
  static final float EDGE = 0.35f;
  static final float GAP = 0.35f;
  private static final float SCREEN_LIFT = 0.02f;
  private static final float TEXT_LIFT = 0.02f;

  static final int TITLE_COLOUR = 0xFFFFFF;
  static final int HEAD_COLOUR = 0x9FC8D8;
  static final int CLOCK_COLOUR = 0xFFC830;
  static final int ROW_COLOUR = 0xF2F4F8;

  /**
   * Each board's whole page of text, one flat list a board at key 0, compiled again in place when
   * its {@link #pageKey} moves (the key it was compiled for is on the tile entity).
   */
  private static final CsmDisplayListCache PAGES = new CsmDisplayListCache("ed_board_page");

  private static final EdTrackingSchedule.Line LINE = new EdTrackingSchedule.Line();

  static float rowScale;
  static float headScale;
  static float titleScale;
  static float xBed;
  static float xPatient;
  static float xStatus;
  static float xTime;
  static float xNurse;

  @Override
  public void render(TileEntityEdTrackingBoard te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {
    if (te == null || te.getWorld() == null) {
      return;
    }
    te.refreshView();
    CsmFontRenderer fr = CsmFontRenderer.highwayGothic();
    layout(fr);
    long now = EdTrackingSchedule.minuteOf(te.getWorld().getWorldTime());

    CsmLitFace.enterScreen(x, y, z, te.getFacing(), SCREEN_LEFT_X, SCREEN_TOP_Y, SCREEN_Z);
    long light = CsmLitFace.begin(true);

    // The screen's texture, a hair in front of the baked one, looked up once a stitch
    CsmLitFace.atlasSprite(HealthcareScreenSprites.edBoard(), WIDTH, HEIGHT, 16.0 * HEIGHT / WIDTH,
        SCREEN_LIFT);

    CsmLitFace.beginText(fr, SCREEN_LIFT + TEXT_LIFT);

    // The whole page in one list for this board, rebuilt when the minute or the page changes, and
    // then only when this frame's compile budget allows.
    BlockPos pos = te.getPos();
    long key = pageKey(now, te.getPage(), te.getBeds());
    boolean bake = !CsmRenderToggles.sharedBakesPerFrame;
    if (!bake || !PAGES.callOrDefer(pos, 0L, te.clientPageKey != key)) {
      int list = bake ? PAGES.beginTimed(pos, 0L) : CsmDisplayListCache.NO_LIST;
      text(fr, te, now);
      if (PAGES.end(list)) {
        te.clientPageKey = key;
      }
    }
    CsmLitFace.endText();
    CsmLitFace.end(light);
    GlStateManager.popMatrix();
  }

  /**
   * The text: title, column heads, clock and the page's rows, every glyph placed in the screen's
   * sixteenths and coloured per vertex, in one draw: the geometry of a board's page list, or drawn
   * directly.
   */
  private static void text(CsmFontRenderer fr, TileEntityEdTrackingBoard te, long now) {
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
    float titleY = (HEADER - TITLE_TEXT_H) / 2;
    fr.addString(buf, "EMERGENCY DEPARTMENT", u(EDGE, titleScale), 0, 0, titleY, titleScale,
        TITLE_COLOUR);
    float h = headScale;
    float headY = HEADER + (COLHEAD - HEAD_TEXT_H) / 2;
    fr.addString(buf, "BED", u(xBed, h), 0, 0, headY, h, HEAD_COLOUR);
    fr.addString(buf, "PATIENT", u(xPatient, h), 0, 0, headY, h, HEAD_COLOUR);
    fr.addString(buf, "STATUS", u(xStatus, h), 0, 0, headY, h, HEAD_COLOUR);
    fr.addString(buf, "TIME", u(xTime, h), 0, 0, headY, h, HEAD_COLOUR);
    fr.addString(buf, "RN", u(xNurse, h), 0, 0, headY, h, HEAD_COLOUR);
    String clock = EdTrackingSchedule.clock((int) Math.floorMod(now, 24L * 60L));
    fr.addString(buf, clock, u(WIDTH - EDGE, titleScale) - fr.getStringWidth(clock), 0, 0,
        titleY, titleScale, CLOCK_COLOUR);

    float s = rowScale;
    int first = te.getPage() * ROWS;
    int beds = te.getBeds();
    for (int i = 0; i < ROWS && first + i < beds; i++) {
      int bed = first + i;
      EdTrackingSchedule.line(bed, te.getSeed(), now, LINE);
      float y = HEADER + COLHEAD + i * PITCH + (PITCH - TEXT_H) / 2;
      fr.addString(buf, EdTrackingSchedule.bedLabel(bed), u(xBed, s), 0, 0, y, s, ROW_COLOUR);
      fr.addString(buf, EdTrackingSchedule.nurse(LINE.nurse), u(xNurse, s), 0, 0, y, s,
          ROW_COLOUR);
      if (LINE.status.occupied()) {
        fr.addString(buf, EdTrackingSchedule.initials(LINE.patient), u(xPatient, s), 0, 0, y, s,
            ROW_COLOUR);
        fr.addString(buf, EdTrackingSchedule.elapsed(LINE.minutes), u(xTime, s), 0, 0, y, s,
            ROW_COLOUR);
      }
      fr.addString(buf, LINE.status.getText(), u(xStatus, s), 0, 0, y, s,
          LINE.status.getColour());
    }
    tess.draw();
  }

  /**
   * The key of a board's page list. The world's minute is the clock and every row's status and
   * time; the page picks the rows; the bed count ends them. The seed is not in it: a change of
   * seed or bed count through NBT releases the board's lists ({@link #release}).
   *
   * @param now  the world's minute, {@link EdTrackingSchedule#minuteOf}
   * @param page the board's page, under 256
   * @param beds the department's beds, at most {@link EdTrackingSchedule#MAX_BEDS}
   *
   * @return the key
   */
  static long pageKey(long now, int page, int beds) {
    return (now << 14) | ((long) (beds & 0x3F) << 8) | (page & 0xFF);
  }

  /**
   * Releases a board's page lists. Called on the client from the tile entity when it goes and
   * when its seed or bed count changes.
   *
   * @param pos the board's position
   */
  public static void release(BlockPos pos) {
    PAGES.invalidate(pos);
  }

  private static void layout(CsmFontRenderer fr) {
    if (rowScale != 0) {
      return;
    }
    float s = TEXT_H / fr.FONT_HEIGHT;
    xBed = EDGE;
    xPatient = xBed + fr.getStringWidth("HW4") * s + GAP;
    xStatus = xPatient + fr.getStringWidth("W.W.") * s + GAP * 2;
    xNurse = WIDTH - EDGE - fr.getStringWidth("WW") * s;
    xTime = xNurse - GAP * 2 - fr.getStringWidth("0:00") * s;
    headScale = HEAD_TEXT_H / fr.FONT_HEIGHT;
    titleScale = TITLE_TEXT_H / fr.FONT_HEIGHT;
    rowScale = s;
  }

  private static int u(float sixteenths, float scale) {
    return Math.round(sixteenths / scale);
  }
}
