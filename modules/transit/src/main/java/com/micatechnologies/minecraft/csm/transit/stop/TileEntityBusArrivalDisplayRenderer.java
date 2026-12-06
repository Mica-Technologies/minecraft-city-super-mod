package com.micatechnologies.minecraft.csm.transit.stop;

import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmFontRenderer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.codeutils.CsmSharedDisplayLists;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * Draws a bus arrival display's text: three lines a page, each a route, where it is going and how
 * many minutes away it is, in amber dot-matrix, lit. At a numbered bay the first line of every
 * page is the bay ("BAY 7") and the arrivals take the other two.
 *
 * <p><b>What is listed.</b> The next two buses of each route the display lists
 * ({@link TileEntityBusArrivalDisplay}), soonest first, from {@link BusDepartures}: a route's
 * headway and destination are fixed by its number, and where in its cycle it is by the world's
 * clock and the column of the stop's post, so the bay display over the same stop and the
 * departure board across the concourse count down the same buses. The page turns every
 * {@link #PAGE_TICKS} ticks. A bus under a minute away reads DUE.</p>
 *
 * <p><b>How it is drawn.</b> The route numbers, the destinations and the minute readings are each
 * compiled once into a display list shared by every display ({@link CsmSharedDisplayLists}), laid
 * out within its column (the reading already right-aligned), so a line is three list calls under
 * one translation, and a frame's text is at most nine. The routes are keyed on their route key
 * ({@link TransitRoute}: a stop has at most a handful), with 16 destinations and 33 readings, so
 * the lists stay few. The atlas, the colour, the fullbright lightmap and the
 * depth mask are set outside the lists, every frame. {@link #drawPanel} is the whole panel, which
 * the bay display ({@code transit.board}) draws on its own screen of the same size.</p>
 *
 * @since 2026.9
 */
public class TileEntityBusArrivalDisplayRenderer
    extends TileEntitySpecialRenderer<TileEntityBusArrivalDisplay> {

  /** How long a page shows, in ticks. */
  public static final int PAGE_TICKS = 100;

  /** Lines a page. */
  public static final int LINES = 3;

  /**
   * The panel's screen, in sixteenths: 12.8 wide and 4.4 high, the arrival display's
   * ({@link BlockBusArrivalDisplay#SCREEN_WIDTH}). A screen that shares {@link #drawPanel} must be
   * this size, because the shared lists are laid out for it.
   */
  public static final float PANEL_WIDTH = BlockBusArrivalDisplay.SCREEN_WIDTH;
  public static final float PANEL_HEIGHT = BlockBusArrivalDisplay.SCREEN_HEIGHT;

  /** Text height, line pitch and the margins at the screen's sides and top, in sixteenths. */
  private static final float TEXT_HEIGHT = 1.2f;
  private static final float LINE_PITCH = 1.5f;
  private static final float EDGE_X = 0.35f;
  private static final float EDGE_Y = 0.2f;
  /** How far in front of the screen the text sits, in sixteenths. */
  private static final float LIFT = 0.03f;

  private static final String[] MINUTE_TEXT = new String[BusDepartures.MAX_MINUTES + 1];

  static {
    MINUTE_TEXT[0] = "DUE";
    for (int i = 1; i < MINUTE_TEXT.length; i++) {
      MINUTE_TEXT[i] = i + " MIN";
    }
  }

  private static final CsmSharedDisplayLists ROUTE_LISTS =
      new CsmSharedDisplayLists("bus_arrival_routes");
  private static final CsmSharedDisplayLists DESTINATION_LISTS =
      new CsmSharedDisplayLists("bus_arrival_destinations");
  private static final CsmSharedDisplayLists MINUTE_LISTS =
      new CsmSharedDisplayLists("bus_arrival_minutes");
  private static final CsmSharedDisplayLists BAY_LISTS =
      new CsmSharedDisplayLists("bus_arrival_bay_numbers");

  /** The arrivals being drawn: scratch, render thread only. Two per route. */
  private static final int[] ARRIVAL_ROUTE =
      new int[TransitRoute.MAX_PER_LINE * BusDepartures.PER_ROUTE];
  private static final int[] ARRIVAL_MINUTES =
      new int[TransitRoute.MAX_PER_LINE * BusDepartures.PER_ROUTE];

  /** The layout in font units, worked out once the font exists. */
  private static float scale;
  private static float left;
  private static float right;
  private static float top;
  private static float destinationX;
  private static float destinationWidth;
  private static float lineStep;

  @Override
  public void render(TileEntityBusArrivalDisplay te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {
    if (te == null || te.getWorld() == null) {
      return;
    }
    te.refreshView();
    long time = te.getWorld().getTotalWorldTime();
    int count = arrivals(te, BusDepartures.minuteOf(time));

    GlStateManager.pushMatrix();
    GlStateManager.translate(x + 0.5, y, z + 0.5);
    TileEntityBusStopFlagRenderer.enterSignFrame(te);
    // the screen at the depth the sign system's shift draws the display, in the sign frame
    // (model z at 16 - z), read with +x to the reader's right
    GlStateManager.translate(16.0f - BlockBusArrivalDisplay.SCREEN_MIDDLE_X,
        BlockBusArrivalDisplay.SCREEN_MIDDLE_Y,
        16.0f - (BlockBusArrivalDisplay.SCREEN_Z + BusStopSigns.shiftZ(te.getViewShift())));
    drawPanel(ARRIVAL_ROUTE, ARRIVAL_MINUTES, count, time, te.getBay());
    GlStateManager.popMatrix();
  }

  /**
   * Draws a panel of arrivals, three lines a page, turning the page every {@link #PAGE_TICKS}.
   * The current matrix must be at the middle of a {@link #PANEL_WIDTH} x {@link #PANEL_HEIGHT}
   * screen's face, in sixteenths, with +x to the reader's right, +y up and +z toward the reader.
   * Leaves the GL state as a tile entity renderer found it.
   *
   * @param routes  each arrival's route, soonest first
   * @param minutes each arrival's minutes
   * @param count   how many arrivals there are
   * @param time    the world's total time, which turns the pages
   * @param bay     a bay number to lead every page with ("BAY 17"), leaving a line fewer for
   *                the arrivals, or 0 for none
   */
  public static void drawPanel(int[] routes, int[] minutes, int count, long time, int bay) {
    if (count <= 0 && bay <= 0) {
      return;
    }
    // Fetched before any list is opened, so its lazy constructor cannot bind during a compile.
    CsmFontRenderer fr = CsmFontRenderer.electronicSign();
    layout(fr);
    int head = bay > 0 ? 1 : 0;
    int perPage = LINES - head;
    int pages = Math.max(1, (count + perPage - 1) / perPage);
    int first = (int) ((time / PAGE_TICKS) % pages) * perPage;

    GlStateManager.pushMatrix();
    GlStateManager.translate(0, 0, LIFT);
    GlStateManager.scale(scale, -scale, scale);

    float lastX = OpenGlHelper.lastBrightnessX;
    float lastY = OpenGlHelper.lastBrightnessY;
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240f, 240f);
    GlStateManager.disableLighting();
    GlStateManager.disableCull();
    GlStateManager.enableBlend();
    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    GlStateManager.enableTexture2D();
    GlStateManager.depthMask(false);
    fr.bindAtlas();
    GlStateManager.color(1.0f, 0.64f, 0.1f, 1.0f);

    if (head > 0) {
      GlStateManager.pushMatrix();
      GlStateManager.translate(left, top, 0);
      draw(BAY_LISTS, bay, fr, 3, bay);
      GlStateManager.popMatrix();
    }
    for (int line = 0; line < perPage && first + line < count; line++) {
      int route = routes[first + line];
      int destination = BusDepartures.destinationOf(route);
      int reading = Math.min(minutes[first + line], BusDepartures.MAX_MINUTES);
      GlStateManager.pushMatrix();
      GlStateManager.translate(left, top + (line + head) * lineStep, 0);
      draw(ROUTE_LISTS, route, fr, 0, route);
      GlStateManager.translate(destinationX, 0, 0);
      draw(DESTINATION_LISTS, destination, fr, 1, destination);
      GlStateManager.translate(right - left - destinationX, 0, 0);
      draw(MINUTE_LISTS, reading, fr, 2, reading);
      GlStateManager.popMatrix();
    }

    GlStateManager.depthMask(true);
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    GlStateManager.enableCull();
    GlStateManager.disableBlend();
    GlStateManager.enableLighting();
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
    GlStateManager.popMatrix();
  }

  /**
   * Fills the scratch arrays with the next two buses of every route, soonest first, counted at
   * the display's own post: the flag it lists is on that post, in the same column.
   *
   * @return how many arrivals there are
   */
  private static int arrivals(TileEntityBusArrivalDisplay te, long minute) {
    return BusDepartures.arrivals(te.getRoutes(), te.getRouteCount(), te.getPos().getX(),
        te.getPos().getZ(), minute, ARRIVAL_ROUTE, ARRIVAL_MINUTES);
  }

  private static void layout(CsmFontRenderer fr) {
    if (scale != 0) {
      return;
    }
    float s = TEXT_HEIGHT / fr.FONT_HEIGHT;
    float width = PANEL_WIDTH / s;
    float height = PANEL_HEIGHT / s;
    left = -width / 2 + EDGE_X / s;
    right = width / 2 - EDGE_X / s;
    top = -height / 2 + EDGE_Y / s;
    lineStep = LINE_PITCH / s;
    float space = fr.getStringWidth(" ");
    // room for the longest route id (three characters, "M15")
    destinationX = fr.getStringWidth("M88") + space;
    destinationWidth = right - left - destinationX
        - fr.getStringWidth(MINUTE_TEXT[BusDepartures.MAX_MINUTES]) - space;
    scale = s;
  }

  /**
   * Replays a text's list, compiling it the first time. kind 0 is a route number, 1 a
   * destination, 2 a minute reading, 3 a bay heading.
   */
  private static void draw(CsmSharedDisplayLists lists, long key, CsmFontRenderer fr, int kind,
      int value) {
    if (CsmRenderToggles.sharedBakesPerFrame) {
      add(fr, kind, value);
      return;
    }
    int list = lists.get(key);
    if (list == CsmDisplayListCache.NO_LIST) {
      list = lists.allocate(key);
      if (list != CsmDisplayListCache.NO_LIST) {
        GL11.glNewList(list, GL11.GL_COMPILE);
        add(fr, kind, value);
        GL11.glEndList();
      }
    }
    if (list != CsmDisplayListCache.NO_LIST) {
      GL11.glCallList(list);
    } else {
      // The driver refused a list name: draw directly rather than calling list 0.
      add(fr, kind, value);
    }
  }

  /** One text at the origin, its top-left there (a reading's top-right). Geometry only. */
  private static void add(CsmFontRenderer fr, int kind, int value) {
    String text;
    int x = 0;
    if (kind == 0) {
      text = TransitRoute.label(value);
    } else if (kind == 1) {
      text = fit(fr, BusDepartures.DESTINATIONS[value], destinationWidth);
    } else if (kind == 3) {
      text = "BAY " + value;
    } else {
      text = MINUTE_TEXT[Math.min(value, BusDepartures.MAX_MINUTES)];
      x = -fr.getStringWidth(text);
    }
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
    fr.addString(buf, text, x, 0);
    tess.draw();
  }

  /** The text cut short to fit a width. Compile time only. */
  private static String fit(CsmFontRenderer fr, String text, float width) {
    String out = text;
    while (out.length() > 1 && fr.getStringWidth(out) > width) {
      out = out.substring(0, out.length() - 1).trim();
    }
    return out;
  }
}
