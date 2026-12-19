package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.codeutils.CsmCompileBudget;
import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmFontRenderer;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.transit.TransitSounds;
import com.micatechnologies.minecraft.csm.transit.panel.PanelLayout;
import com.micatechnologies.minecraft.csm.transit.panel.PanelRods;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * Draws a split-flap board, from its controller: the hanger rods, the flaps, a coloured frame if
 * the board has one, and a letter on every flap.
 *
 * <p><b>What is drawn, and how often.</b> A board holds two flat display lists on its
 * controller. The flaps and the frame ({@link #FLAPS_KEY}) are quads on the block atlas, compiled
 * again only when the board's size or frame changes, or the atlas is stitched again. The letters
 * ({@link #TEXT_KEY}) are glyph quads on the font atlas, coloured per vertex, compiled again when
 * what the board says changes and then only as {@link CsmCompileBudget} allows. Each row's hinge
 * line, which crosses its letters, is one untextured quad a row drawn every frame. Neither list
 * holds a state change or a bind (see "Display lists: one texture, no cached state" in
 * {@code TRAFFIC_SIGNAL_SYSTEM.md}).</p>
 *
 * <p><b>The flip.</b> What the board says is worked out once a game minute
 * ({@link SplitFlapText#grid}). On the {@code HIGH} graphics mode a change turns each flap
 * through its drum to the new letter, a row after the row above ({@link SplitFlapText#flapAt}),
 * with a clatter (one at a time, however many boards change together): the letters' list is then compiled once every
 * {@link SplitFlapText#STEP_TICKS} ticks until the last flap arrives. On every other mode the
 * letters change at once, with no sound and one compile.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class TileEntitySplitFlapBoardRenderer
    extends TileEntitySpecialRenderer<TileEntitySplitFlapBoard> {

  /** The slab's face (the model's z 13), toward the reader from the cell's middle, in blocks. */
  private static final float FACE_Z = -5f / 16f;
  /** The rods' centre line (the model's z 14.5), in blocks. */
  private static final float ROD_Z = -6.5f / 16f;

  /** A flap's size, in sixteenths: the pitch less the housing showing between flaps. */
  private static final float TILE_W = SplitFlapText.PITCH_X - 0.3f;
  private static final float TILE_H = SplitFlapText.PITCH_Y - 0.4f;
  /** A letter's height on its flap, in sixteenths, where the widest letter fits at that. */
  private static final float LETTER_H = 2.5f;
  /** How far in front of the slab the flaps, their letters and the hinge lines are. */
  private static final float TILE_LIFT = 0.1f;
  private static final float TEXT_LIFT = 0.15f;
  private static final float HINGE_LIFT = 0.18f;
  /** Half the hinge line's height, in sixteenths. */
  private static final float HINGE = 0.045f;

  /** The baked frame the coloured one covers: its width, and its front and back from the face. */
  private static final float FRAME = 0.8f;
  private static final float FRAME_FRONT = 0.6f;
  private static final float FRAME_BACK = -2.6f;
  private static final float FRAME_OVER = 0.02f;

  private static final int WHITE = 0xF1F0E8;
  private static final int YELLOW = 0xF2C230;
  private static final int[] FRAME_TINT = {0xFFFFFF, 0xB08A55, 0xA4A9AE};

  /** The least block light the letters are drawn in: a board is lit from its own lip. */
  private static final float LETTER_LIGHT = 176f;

  /** No clatter for a board farther than this, in blocks, squared. */
  private static final double SOUND_RANGE_SQ = 40.0 * 40.0;

  /** The fewest flaps turning that sound, and the ticks between one clatter and the next. */
  private static final int MIN_CLATTER_FLAPS = 4;
  private static final int CLATTER_GAP_TICKS = 30;
  private static long lastClatterTick = Long.MIN_VALUE / 2;

  private static final String FLAP_SPRITE = "csm:blocks/transit/airport/flap";
  private static final String FRAME_SPRITE = "csm:blocks/transit/airport/steel";

  /**
   * Puts the two sprites the boards are drawn with on the block atlas. The item models name
   * them too, but a model nobody has drawn yet is not loaded where models load on demand
   * (VintageFix's dynamic resources), and a sprite only such a model names is then missing.
   */
  public static final class Sprites {

    @SubscribeEvent
    public void onTextureStitch(TextureStitchEvent.Pre event) {
      event.getMap().registerSprite(new ResourceLocation(FLAP_SPRITE));
      event.getMap().registerSprite(new ResourceLocation(FRAME_SPRITE));
    }
  }

  private static final CsmDisplayListCache BOARDS =
      new CsmDisplayListCache("split-flap boards");
  private static final long TEXT_KEY = 0L;
  private static final long FLAPS_KEY = 1L;

  /** A string for each character, so a compile allocates none. */
  private static final String[] GLYPH = new String[128];
  /** Each character's width in the font's units; -1 until measured. */
  private static final float[] GLYPH_W = new float[128];
  /** The font units to sixteenths scale the letters are drawn at; 0 until measured. */
  private static float letterScale;

  static {
    for (int i = 0; i < GLYPH.length; i++) {
      GLYPH[i] = String.valueOf((char) i);
      GLYPH_W[i] = -1f;
    }
  }

  @Override
  public boolean isGlobalRenderer(TileEntitySplitFlapBoard te) {
    return true;
  }

  /** Releases a board's lists, when a cell's tile entity goes. */
  public static void release(BlockPos pos) {
    BOARDS.invalidate(pos);
  }

  @Override
  public void render(TileEntitySplitFlapBoard te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {
    if (te == null || te.getWorld() == null) {
      return;
    }
    te.refreshLayout();
    PanelLayout panel = te.getLayout();
    if (!panel.isController()) {
      return;
    }
    // Fetched before any list is opened, so its lazy constructor cannot bind during a compile.
    CsmFontRenderer fr = CsmFontRenderer.highwayGothic();
    measure(fr);
    int width = panel.getWidth();
    int height = panel.getHeight();
    int kind = te.getKind();
    boolean strip = kind == SplitFlapText.GATE;
    int cols = SplitFlapText.cols(width);
    int rows = SplitFlapText.rows(kind, height);
    // the board's height in sixteenths: a gate board is a strip along the top of its block
    float tall = strip ? BlockSplitFlapBoard.STRIP_HEIGHT : 16f * height;
    long total = te.getWorld().getTotalWorldTime();
    update(te, kind, cols, rows, total);
    long ticks = total - te.clientChangeTick;
    boolean turning = te.clientChangeTicks > 0 && ticks >= 0 && ticks < te.clientChangeTicks;
    long textKey = ((long) te.clientVersion << 20)
        | (turning ? 1 + ticks / SplitFlapText.STEP_TICKS : 0);

    GlStateManager.pushMatrix();
    GlStateManager.translate(x + 0.5, y, z + 0.5);
    // Turned so the model's front (north) faces +z: the model's point (mx, my, mz) is
    // (8 - mx, my, 8 - mz) / 16 here and the reader's right is +x; then moved to the board's
    // left edge as read (the model's x = 16).
    GlStateManager.rotate(-panel.getFacing().getHorizontalAngle(), 0F, 1F, 0F);
    GlStateManager.translate(-0.5, 0, 0);

    float lastX = OpenGlHelper.lastBrightnessX;
    float lastY = OpenGlHelper.lastBrightnessY;
    GlStateManager.disableLighting();
    GlStateManager.disableCull();
    GlStateManager.enableTexture2D();
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);

    PanelRods.draw(te.getWorld(), te.getPos(), panel, ROD_Z);
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);

    // to the board's top-left corner on the slab's face, in sixteenths with y down the board
    GlStateManager.translate(0, height, FACE_Z);
    GlStateManager.scale(1 / 16.0, -1 / 16.0, 1 / 16.0);
    float x0 = (16f * width - cols * SplitFlapText.PITCH_X) / 2f
        + (SplitFlapText.PITCH_X - TILE_W) / 2f;
    float y0 = (tall - rows * SplitFlapText.PITCH_Y) / 2f
        + (SplitFlapText.PITCH_Y - TILE_H) / 2f;

    // The flaps and the frame: compiled again when the board's shape or frame changes, or when
    // the atlas is stitched again and moves the sprites.
    Minecraft mc = Minecraft.getMinecraft();
    TextureAtlasSprite flap = mc.getTextureMapBlocks().getAtlasSprite(FLAP_SPRITE);
    TextureAtlasSprite metal = mc.getTextureMapBlocks().getAtlasSprite(FRAME_SPRITE);
    int frame = te.getFrame();
    if (CsmRenderToggles.sharedBakesPerFrame) {
      flaps(flap, metal, width, tall, cols, rows, x0, y0, frame);
    } else {
      long shape = (long) width | (long) height << 8 | (long) frame << 16
          | (strip ? 1L << 20 : 0L)
          | (long) Float.floatToIntBits(flap.getMinU() + 3f * flap.getMinV()
          + 7f * metal.getMinU() + 13f * metal.getMinV()) << 24;
      int list = BOARDS.get(te.getPos(), FLAPS_KEY);
      if (list == CsmDisplayListCache.NO_LIST || te.clientShapeKey != shape) {
        list = BOARDS.allocate(te.getPos(), FLAPS_KEY);
        if (list != CsmDisplayListCache.NO_LIST) {
          GL11.glNewList(list, GL11.GL_COMPILE);
          flaps(flap, metal, width, tall, cols, rows, x0, y0, frame);
          GL11.glEndList();
          te.clientShapeKey = shape;
        }
      }
      if (list != CsmDisplayListCache.NO_LIST) {
        GL11.glCallList(list);
      } else {
        flaps(flap, metal, width, tall, cols, rows, x0, y0, frame);
      }
    }
    GlStateManager.resetColor();

    // The letters, lit at least as a board's own lamps light them
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,
        Math.max(lastX, LETTER_LIGHT), lastY);
    GlStateManager.enableBlend();
    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    GlStateManager.depthMask(false);
    fr.bindAtlas();
    GlStateManager.translate(0, 0, TEXT_LIFT);
    int rgb = te.isYellow() ? YELLOW : WHITE;
    if (CsmRenderToggles.sharedBakesPerFrame) {
      letters(fr, te, turning, ticks, x0, y0, rgb);
    } else {
      int list = BOARDS.get(te.getPos(), TEXT_KEY);
      boolean stale = te.clientCompiledKey != textKey;
      if (list == CsmDisplayListCache.NO_LIST || stale && CsmCompileBudget.mayRecompile()) {
        list = BOARDS.allocate(te.getPos(), TEXT_KEY);
        if (list != CsmDisplayListCache.NO_LIST) {
          long started = CsmCompileBudget.begin();
          GL11.glNewList(list, GL11.GL_COMPILE);
          letters(fr, te, turning, ticks, x0, y0, rgb);
          GL11.glEndList();
          CsmCompileBudget.end(started);
          te.clientCompiledKey = textKey;
        }
      }
      if (list != CsmDisplayListCache.NO_LIST) {
        GL11.glCallList(list);
      } else {
        // The driver refused a list name: draw directly rather than calling list 0.
        letters(fr, te, turning, ticks, x0, y0, rgb);
      }
    }
    // The lists' colours are per vertex, which leaves GL's current colour where the state
    // manager's cache does not know it: make the next color() call reach GL.
    GlStateManager.resetColor();

    // Each row's hinge, across its letters: one dark line a row
    GlStateManager.disableTexture2D();
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
    float hingeZ = HINGE_LIFT - TEXT_LIFT;
    float left = x0;
    float right = x0 + (cols - 1) * SplitFlapText.PITCH_X + TILE_W;
    for (int r = 0; r < rows; r++) {
      float mid = y0 + r * SplitFlapText.PITCH_Y + TILE_H / 2f;
      buf.pos(left, mid - HINGE, hingeZ).color(8, 8, 9, 255).endVertex();
      buf.pos(right, mid - HINGE, hingeZ).color(8, 8, 9, 255).endVertex();
      buf.pos(right, mid + HINGE, hingeZ).color(8, 8, 9, 255).endVertex();
      buf.pos(left, mid + HINGE, hingeZ).color(8, 8, 9, 255).endVertex();
    }
    tess.draw();
    GlStateManager.enableTexture2D();

    GlStateManager.depthMask(true);
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    GlStateManager.enableCull();
    GlStateManager.disableBlend();
    GlStateManager.enableLighting();
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
    GlStateManager.popMatrix();
  }

  /**
   * Works out what the board says, once a game minute or when its settings or size change, and
   * starts it turning if that is new: on {@code HIGH} from what it shows this instant, so a
   * change arriving mid-turn carries on from where the flaps are; otherwise at once.
   */
  private static void update(TileEntitySplitFlapBoard te, int kind, int cols, int rows,
      long total) {
    long now = FlightSchedule.minuteOf(te.getWorld().getWorldTime());
    long key = now ^ (long) te.settingsVersion << 36 ^ (long) cols << 48 ^ (long) rows << 54
        ^ (long) kind << 60;
    if (key == te.clientInputKey && te.clientTarget != null) {
      return;
    }
    te.clientInputKey = key;
    char[][] grid = SplitFlapText.grid(kind, te.getRows(), te.getGate(), now, cols, rows);
    char[][] old = te.clientTarget;
    boolean sized = old != null && old.length == rows && old[0].length == cols;
    if (sized && same(old, grid)) {
      return;
    }
    te.clientVersion++;
    if (!sized || CsmPerformance.mode() != CsmPerformance.Mode.HIGH) {
      te.clientTarget = grid;
      te.clientFrom = grid;
      te.clientChangeTicks = 0;
      return;
    }
    long ticks = total - te.clientChangeTick;
    char[][] from = old;
    if (te.clientChangeTicks > 0 && ticks >= 0 && ticks < te.clientChangeTicks) {
      from = new char[rows][cols];
      for (int r = 0; r < rows; r++) {
        int step = SplitFlapText.stepAt(r, ticks);
        for (int c = 0; c < cols; c++) {
          from[r][c] = SplitFlapText.flapAt(te.clientFrom[r][c], old[r][c], step);
        }
      }
    }
    te.clientFrom = from;
    te.clientTarget = grid;
    te.clientChangeTick = total;
    te.clientChangeTicks = SplitFlapText.duration(from, grid);
    clatter(te, from, grid);
  }

  private static boolean same(char[][] a, char[][] b) {
    for (int r = 0; r < a.length; r++) {
      if (!java.util.Arrays.equals(a[r], b[r])) {
        return false;
      }
    }
    return true;
  }

  /** The flaps turning: louder the more of them turn, and silent out of earshot. */
  private static void clatter(TileEntitySplitFlapBoard te, char[][] from, char[][] to) {
    Minecraft mc = Minecraft.getMinecraft();
    BlockPos pos = te.getPos();
    if (mc.player == null || mc.player.getDistanceSq(pos) > SOUND_RANGE_SQ) {
      return;
    }
    int turning = 0;
    for (int r = 0; r < to.length; r++) {
      for (int c = 0; c < to[r].length; c++) {
        if (from[r][c] != to[r][c]) {
          turning++;
        }
      }
    }
    // A hall of boards changes on the same minute: one clatter stands for them all, and a
    // couple of flaps turning (a gate number) make none.
    long tick = te.getWorld().getTotalWorldTime();
    if (turning < MIN_CLATTER_FLAPS || Math.abs(tick - lastClatterTick) < CLATTER_GAP_TICKS) {
      return;
    }
    lastClatterTick = tick;
    SoundEvent sound = TransitSounds.SPLIT_FLAP.getSoundEvent();
    if (sound == null) {
      return;
    }
    float volume = Math.min(0.55f, 0.12f + turning / 260f);
    te.getWorld().playSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound,
        SoundCategory.BLOCKS, volume, 0.95f + (turning % 7) * 0.015f, false);
  }

  /** Measures the font once: each flap character's width, and the scale the widest fits at. */
  private static void measure(CsmFontRenderer fr) {
    if (letterScale > 0f) {
      return;
    }
    float widest = 1f;
    for (int i = 32; i < 127; i++) {
      GLYPH_W[i] = fr.getStringWidth(GLYPH[i]);
      if (SplitFlapText.FLAPS.indexOf((char) i) >= 0) {
        widest = Math.max(widest, GLYPH_W[i]);
      }
    }
    letterScale = Math.min(LETTER_H / fr.FONT_HEIGHT, (TILE_W - 0.25f) / widest);
  }

  /**
   * The flaps, and the coloured frame if the board has one: quads on the block atlas, placed in
   * the board's sixteenths. The geometry of a board's flap list, or drawn directly.
   */
  private static void flaps(TextureAtlasSprite flap, TextureAtlasSprite metal, int width,
      float tall, int cols, int rows, float x0, float y0, int frame) {
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
    float u0 = flap.getMinU();
    float u1 = flap.getMaxU();
    float v0 = flap.getMinV();
    float v1 = flap.getMaxV();
    for (int r = 0; r < rows; r++) {
      float top = y0 + r * SplitFlapText.PITCH_Y;
      float bottom = top + TILE_H;
      for (int c = 0; c < cols; c++) {
        float left = x0 + c * SplitFlapText.PITCH_X;
        float right = left + TILE_W;
        buf.pos(left, top, TILE_LIFT).tex(u0, v0).color(255, 255, 255, 255).endVertex();
        buf.pos(right, top, TILE_LIFT).tex(u1, v0).color(255, 255, 255, 255).endVertex();
        buf.pos(right, bottom, TILE_LIFT).tex(u1, v1).color(255, 255, 255, 255).endVertex();
        buf.pos(left, bottom, TILE_LIFT).tex(u0, v1).color(255, 255, 255, 255).endVertex();
      }
    }
    if (frame > 0 && frame < FRAME_TINT.length) {
      int rgb = FRAME_TINT[frame];
      float w = 16f * width;
      float h = tall;
      float o = FRAME_OVER;
      bar(buf, metal, -o, -o, w + o, FRAME + o, rgb);
      bar(buf, metal, -o, h - FRAME - o, w + o, h + o, rgb);
      bar(buf, metal, -o, FRAME, FRAME + o, h - FRAME, rgb);
      bar(buf, metal, w - FRAME - o, FRAME, w + o, h - FRAME, rgb);
    }
    tess.draw();
  }

  /** A bar of the frame: its front and its four sides, shaded by hand. */
  private static void bar(BufferBuilder buf, TextureAtlasSprite sprite, float xa, float ya,
      float xb, float yb, int rgb) {
    float zf = FRAME_FRONT + FRAME_OVER;
    float zb = FRAME_BACK;
    float u0 = sprite.getMinU();
    float u1 = sprite.getMaxU();
    float v0 = sprite.getMinV();
    float v1 = sprite.getMaxV();
    quad(buf, xa, ya, zf, xb, ya, zf, xb, yb, zf, xa, yb, zf, u0, u1, v0, v1, rgb, 1.0f);
    quad(buf, xa, ya, zb, xb, ya, zb, xb, ya, zf, xa, ya, zf, u0, u1, v0, v1, rgb, 0.95f);
    quad(buf, xa, yb, zf, xb, yb, zf, xb, yb, zb, xa, yb, zb, u0, u1, v0, v1, rgb, 0.55f);
    quad(buf, xa, ya, zb, xa, ya, zf, xa, yb, zf, xa, yb, zb, u0, u1, v0, v1, rgb, 0.7f);
    quad(buf, xb, ya, zf, xb, ya, zb, xb, yb, zb, xb, yb, zf, u0, u1, v0, v1, rgb, 0.7f);
  }

  private static void quad(BufferBuilder buf, float ax, float ay, float az, float bx, float by,
      float bz, float cx, float cy, float cz, float dx, float dy, float dz, float u0, float u1,
      float v0, float v1, int rgb, float shade) {
    int r = (int) (((rgb >> 16) & 0xFF) * shade);
    int g = (int) (((rgb >> 8) & 0xFF) * shade);
    int b = (int) ((rgb & 0xFF) * shade);
    buf.pos(ax, ay, az).tex(u0, v0).color(r, g, b, 255).endVertex();
    buf.pos(bx, by, bz).tex(u1, v0).color(r, g, b, 255).endVertex();
    buf.pos(cx, cy, cz).tex(u1, v1).color(r, g, b, 255).endVertex();
    buf.pos(dx, dy, dz).tex(u0, v1).color(r, g, b, 255).endVertex();
  }

  /**
   * A letter on every flap that has one, centred on it: glyph quads on the font atlas, coloured
   * per vertex, in one draw. The geometry of a board's letter list, or drawn directly.
   */
  private static void letters(CsmFontRenderer fr, TileEntitySplitFlapBoard te, boolean turning,
      long ticks, float x0, float y0, int rgb) {
    char[][] to = te.clientTarget;
    char[][] from = te.clientFrom;
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
    float s = letterScale;
    float dy = (TILE_H - fr.FONT_HEIGHT * s) / 2f;
    for (int r = 0; to != null && r < to.length; r++) {
      int step = turning ? SplitFlapText.stepAt(r, ticks) : Integer.MAX_VALUE;
      float top = y0 + r * SplitFlapText.PITCH_Y + dy;
      for (int c = 0; c < to[r].length; c++) {
        char ch = turning ? SplitFlapText.flapAt(from[r][c], to[r][c], step) : to[r][c];
        if (ch <= 32 || ch >= 127) {
          continue;
        }
        float left = x0 + c * SplitFlapText.PITCH_X + (TILE_W - GLYPH_W[ch] * s) / 2f;
        fr.addString(buf, GLYPH[ch], 0, 0, left, top, s, rgb);
      }
    }
    tess.draw();
  }
}
