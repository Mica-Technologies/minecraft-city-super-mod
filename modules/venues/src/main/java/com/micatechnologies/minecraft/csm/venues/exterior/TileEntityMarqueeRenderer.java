package com.micatechnologies.minecraft.csm.venues.exterior;

import static com.micatechnologies.minecraft.csm.codeutils.CsmLitFace.quad;
import static com.micatechnologies.minecraft.csm.codeutils.CsmLitFace.text;

import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmFontRenderer;
import com.micatechnologies.minecraft.csm.codeutils.CsmLitFace;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.venues.av.VenueColours;
import com.micatechnologies.minecraft.csm.venues.av.VenueVideo;
import java.util.Locale;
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
 * Draws what an exterior marquee board shows, once across the whole board, fullbright, over the
 * dark screens its cells' baked models draw (so past this renderer's range the board is still
 * there, its screens off). Two pictures, shown in turn eight seconds each or one alone: the
 * <b>text</b>, three centred lines (the first biggest) between two thin rules on the background
 * colour, and the <b>video</b>, the centre-hung scoreboard's idle video cropped to the board's
 * shape from its middle. A double-sided board shows the same on its back.
 *
 * <p>Per face and frame: one or two untextured quads, the video frame (a sheet bound on its own,
 * its frame picked from the time, so no animation optimiser can stop it) or one display list
 * holding every glyph of the text (one {@code POSITION_TEX_COLOR} draw, compiled when the words,
 * their colour or the board's size change). Following "Display lists: one texture, no cached
 * state", the list holds geometry only. Global, since a board reaches past its controller's chunk
 * section; its range is the tile entity's.</p>
 *
 * <p>The screen's depth in its cell is {@code gen_venues_exterior.py}'s ({@code MARQUEE_*}):
 * change one, change both.</p>
 *
 * @since 2026.10
 */
@SideOnly(Side.CLIENT)
public class TileEntityMarqueeRenderer extends TileEntitySpecialRenderer<TileEntityMarquee> {

  private static final CsmDisplayListCache LISTS = new CsmDisplayListCache("venue_marquee");

  /** The screen's front: a single-sided cabinet's, a double-sided one's two, pixels in z. */
  private static final float SINGLE_FACE_Z = 9f;
  private static final float DOUBLE_FRONT_Z = 4f;
  private static final float DOUBLE_BACK_Z = 12f;
  /** In front of the baked screen, pixels; then the layers in front of each other. */
  private static final float LIFT = 0.45f;
  private static final float TEXT_Z = 0.15f;
  /** The frame's lip round the board, pixels: the picture stops inside it. */
  private static final float INSET = 1f;

  /** Each line's share of the text's height, and the gap between lines. */
  private static final float[] WEIGHT = {0.42f, 0.32f, 0.2f};
  private static final float GAP = 0.06f;

  static void release(BlockPos pos) {
    LISTS.invalidate(pos);
  }

  @Override
  public boolean isGlobalRenderer(TileEntityMarquee te) {
    return true;
  }

  @Override
  public void render(TileEntityMarquee te, double x, double y, double z, float partialTicks,
      int destroyStage, float alpha) {
    if (te == null || te.getWorld() == null || CsmRenderToggles.skipVenueMarquee
        || te.state() == null) {
      return;
    }
    if (te.takeTextChange()) {
      release(te.getPos());
    }
    int cols = te.width();
    int rows = te.height();
    float w = cols * 16f - 2 * INSET;
    float h = rows * 16f - 2 * INSET;
    boolean text = te.showsText(te.getWorld().getTotalWorldTime());
    int frame = VenueVideo.frame(te.getWorld(), partialTicks);
    boolean both = te.isDoubleSided();

    GlStateManager.pushMatrix();
    GlStateManager.translate(x + 0.5, y, z + 0.5);
    GlStateManager.rotate(-(te.getFacing().getHorizontalAngle() + 180.0F), 0F, 1F, 0F);

    long light = CsmLitFace.begin(true);

    // the front: its top-left as the reader sees it is the far top corner, x to the reader's
    // right (the model's -x), y down, pixels
    GlStateManager.pushMatrix();
    float frontZ = both ? DOUBLE_FRONT_Z : SINGLE_FACE_Z;
    GlStateManager.translate(0.5, rows, (frontZ - 8f - LIFT) / 16.0);
    GlStateManager.rotate(180F, 0F, 1F, 0F);
    GlStateManager.scale(1 / 16.0, -1 / 16.0, 1 / 16.0);
    GlStateManager.translate(INSET, INSET, 0);
    face(te, text, frame, w, h);
    GlStateManager.popMatrix();
    if (both) {
      // the back, read from behind: its top-left is the controller's end
      GlStateManager.pushMatrix();
      GlStateManager.translate(0.5 - cols, rows, (DOUBLE_BACK_Z - 8f + LIFT) / 16.0);
      GlStateManager.scale(1 / 16.0, -1 / 16.0, 1 / 16.0);
      GlStateManager.translate(INSET, INSET, 0);
      face(te, text, frame, w, h);
      GlStateManager.popMatrix();
    }

    CsmLitFace.end(light);
    GlStateManager.popMatrix();
  }

  /** One face, w x h pixels from its top-left. */
  private void face(TileEntityMarquee te, boolean text, int frame, float w, float h) {
    BufferBuilder buf = CsmLitFace.beginQuads();
    if (text) {
      int bg = VenueColours.rgb(te.getBackground());
      quad(buf, 0, 0, w, h, bg, 0);
      int rule = mix(VenueColours.rgb(te.getForeground()), bg, 0.55f);
      float th = Math.max(0.5f, 0.022f * h);
      quad(buf, 0.05f * w, 0.06f * h, 0.95f * w, 0.06f * h + th, rule, VenueVideo.Z);
      quad(buf, 0.05f * w, 0.94f * h - th, 0.95f * w, 0.94f * h, rule, VenueVideo.Z);
    } else {
      quad(buf, 0, 0, w, h, 0x05070A, 0);
    }
    CsmLitFace.endQuads();
    if (!text) {
      VenueVideo.draw(frame, w, h);
      return;
    }
    CsmFontRenderer fr = CsmFontRenderer.electronicSign();
    GlStateManager.pushMatrix();
    CsmLitFace.beginText(fr, TEXT_Z);
    long key = (long) Math.round(w) << 16 | Math.round(h);
    if (!LISTS.call(te.getPos(), key)) {
      int list = LISTS.begin(te.getPos(), key);
      glyphs(te, fr, w, h);
      LISTS.end(list);
    }
    GlStateManager.popMatrix();
    CsmLitFace.endText();
  }

  /** The lines with text, stacked and centred between the rules, each shrunk to fit across. */
  private static void glyphs(TileEntityMarquee te, CsmFontRenderer fr, float w, float h) {
    float total = 0f;
    int count = 0;
    for (int i = 0; i < 3; i++) {
      if (!te.getLine(i).isEmpty()) {
        total += WEIGHT[i];
        count++;
      }
    }
    if (count == 0) {
      return;
    }
    float room = 0.76f * h;
    float gap = GAP * h;
    float k = (room - gap * (count - 1)) / total;
    float y = (h - room) / 2f;
    int ink = VenueColours.rgb(te.getForeground());
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
    for (int i = 0; i < 3; i++) {
      String line = te.getLine(i);
      if (line.isEmpty()) {
        continue;
      }
      float lh = WEIGHT[i] * k;
      text(buf, fr, line.toUpperCase(Locale.ROOT), w / 2f, y, lh, 0.92f * w, ink, 0);
      y += lh + gap;
    }
    tess.draw();
  }

  /** {@code a} mixed towards {@code b} by {@code t}. */
  private static int mix(int a, int b, float t) {
    int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
    int g = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
    int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
    return r << 16 | g << 8 | bl;
  }
}
