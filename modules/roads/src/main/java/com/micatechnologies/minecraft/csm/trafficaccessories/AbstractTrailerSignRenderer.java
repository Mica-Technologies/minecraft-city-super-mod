package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderUtils;
import com.micatechnologies.minecraft.csm.codeutils.CsmSharedDisplayLists;
import com.micatechnologies.minecraft.csm.codeutils.RenderHelper;
import com.micatechnologies.minecraft.csm.codeutils.RoadSurfaceHeight;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBulbColor;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBulbStyle;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBulbType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalTextureMap;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalTextureMap.TextureInfo;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalVertexData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

/**
 * Renders a sign on a road trailer: trailer, wheels, outriggers, mast and the optional flasher
 * sections, round a panel the subclass draws.
 *
 * <p>Everything but the text and the flasher lenses is the same for every sign that shares a
 * trailer colour, a flasher setting and a world light level, so it is compiled into a list shared
 * by all of them ({@link CsmSharedDisplayLists}, keyed by {@link #structureKey}) and replayed under
 * each sign's own facing and angle transform. The vertices keep the world lightmap they always had,
 * which is why the light is part of the key. The flasher lenses (their phase follows the clock) are
 * drawn live every frame. {@link CsmRenderToggles#sharedBakesPerFrame} draws the structure per
 * frame, for comparison.</p>
 *
 * @param <T> the sign's tile entity
 */
abstract class AbstractTrailerSignRenderer<T extends TileEntity>
    extends AbstractPanelSignRenderer<T> {

  // =====================================================================
  // SCALE CONSTANTS, in model units (16 = 1 Minecraft block).
  // =====================================================================

  // Sign panel
  static final float SIGN_DEPTH = 3.0f;
  static final float SIGN_FRAME = 1.5f;

  private static final float MAST_SIZE = 4.5f;

  // Trailer body
  private static final float TRAILER_LENGTH = 36.0f;
  private static final float TRAILER_WIDTH = 19.5f;
  private static final float TRAILER_HEIGHT = 6.0f;
  private static final float TRAILER_GROUND_CLEARANCE = 4.5f;

  // Wheels
  private static final float WHEEL_DIAMETER = 7.5f;
  private static final float WHEEL_WIDTH = 2.25f;

  // Outrigger legs (stabilizer jacks)
  private static final float OUTRIGGER_SPREAD = 27.0f;
  private static final float OUTRIGGER_LEG_SIZE = 1.5f;
  private static final float OUTRIGGER_FOOT_SIZE = 3.75f;

  static final float CZ = 8.0f;

  private static final float TRAILER_BOTTOM = TRAILER_GROUND_CLEARANCE;
  static final float TRAILER_TOP = TRAILER_BOTTOM + TRAILER_HEIGHT;

  // =====================================================================
  // COLORS (RGBA floats)
  // =====================================================================
  private static final float[] COL_DARK_GRAY = {0.18f, 0.18f, 0.18f, 1.0f};
  static final float[] COL_FRAME = {0.45f, 0.45f, 0.47f, 1.0f};
  private static final float[] COL_RUBBER = {0.10f, 0.10f, 0.10f, 1.0f};
  private static final float[] COL_SILVER = {0.50f, 0.50f, 0.52f, 1.0f};

  // Trailer color palette (indexed by tile entity trailerColor value)
  private static final float[][] TRAILER_COLORS = {
      {0.93f, 0.45f, 0.08f, 1.0f},  // 0: Orange
      {0.95f, 0.85f, 0.10f, 1.0f},  // 1: Yellow
      {0.12f, 0.12f, 0.12f, 1.0f},  // 2: Black
      {0.70f, 0.70f, 0.72f, 1.0f},  // 3: Silver
      {0.92f, 0.92f, 0.92f, 1.0f},  // 4: White
  };

  // Angle rotation offsets (degrees, indexed by tile entity signAngle value)
  private static final float[] ANGLE_ROTATIONS = {
      0f,    // 0: Normal
      -15f,  // 1: Left Tilt
      15f,   // 2: Right Tilt
      -45f,  // 3: Left Angle
      45f,   // 4: Right Angle
  };

  // =====================================================================
  // Flasher signal section constants (reuses traffic signal 8-inch geometry)
  // =====================================================================
  private static final ResourceLocation SIGNAL_ATLAS =
      new ResourceLocation("csm", "textures/blocks/trafficsignals/lights/atlas.png");

  private static final float FLASHER_BODY_R = 0.094f;
  private static final float FLASHER_BODY_G = 0.094f;
  private static final float FLASHER_BODY_B = 0.094f;

  private static final float VISOR_TINT_SCALE = 1.04f;
  private static final float VISOR_TINT_BASE = 0.01f;
  private static final float VISOR_OUTER_R =
      Math.min(1.0f, FLASHER_BODY_R * VISOR_TINT_SCALE + VISOR_TINT_BASE);
  private static final float VISOR_OUTER_G =
      Math.min(1.0f, FLASHER_BODY_G * VISOR_TINT_SCALE + VISOR_TINT_BASE);
  private static final float VISOR_OUTER_B =
      Math.min(1.0f, FLASHER_BODY_B * VISOR_TINT_SCALE + VISOR_TINT_BASE);

  private static final float VISOR_TILT_DEGREES = 9.0f;
  private static final float VISOR_PIVOT_Z = 11.0f;
  private static final float VISOR_CENTER_X = 8.0f;
  private static final float VISOR_CENTER_Y = 6.0f;

  // Signal body face is at Z=11 in vertex data; align it with the sign face
  private static final float FLASHER_Z_OFF = (CZ - SIGN_DEPTH / 2) - 11.0f;

  // The same on every trailer, built once rather than per frame
  private static final List<RenderHelper.Box> TRAILER_BOXES = trailerBoxes();
  private static final List<RenderHelper.Box> WHEEL_BOXES = wheelBoxes();
  private static final List<RenderHelper.Box> AXLE_BOXES = axleBoxes();
  private static final List<RenderHelper.Box> OUTRIGGER_LEG_BOXES = outriggerBoxes(false);
  private static final List<RenderHelper.Box> OUTRIGGER_FOOT_BOXES = outriggerBoxes(true);

  private final List<RenderHelper.Box> mastBoxes;
  private final List<RenderHelper.Box> flasherArmBoxes;

  /** Where the two flashers' geometry, centered at (8, 6) in its own space, is moved to. */
  private final float flasherLeftX;
  private final float flasherRightX;
  private final float flasherY;

  /** The constant structure, one list per look; see {@link #structureKey}. */
  private final CsmSharedDisplayLists structureLists;

  /**
   * Constructs the renderer.
   *
   * @param structureLists the store for the structure's lists
   * @param signWidth      the panel's width, inside its frame
   * @param signBottom     the panel's bottom, where the mast ends
   * @param signTop        the panel's top
   */
  AbstractTrailerSignRenderer(CsmSharedDisplayLists structureLists, float signWidth,
      float signBottom, float signTop) {
    this.structureLists = structureLists;
    mastBoxes = box(CX - MAST_SIZE / 2, TRAILER_TOP, CZ - MAST_SIZE / 2,
        CX + MAST_SIZE / 2, signBottom, CZ + MAST_SIZE / 2);

    // The flashers sit just outside the top corners of the sign frame, on short arms.
    float leftEdge = CX - signWidth / 2 - SIGN_FRAME;
    float rightEdge = CX + signWidth / 2 + SIGN_FRAME;
    float centerY = signTop + SIGN_FRAME - 6.0f;
    flasherLeftX = (leftEdge - 4.0f) - VISOR_CENTER_X;
    flasherRightX = (rightEdge + 4.0f) - VISOR_CENTER_X;
    flasherY = centerY - VISOR_CENTER_Y;

    float armZ1 = CZ - SIGN_DEPTH / 2;
    float armZ2 = armZ1 + 2.0f;
    flasherArmBoxes = new ArrayList<>();
    flasherArmBoxes.addAll(
        box(leftEdge - 4.0f, centerY - 0.5f, armZ1, leftEdge, centerY + 0.5f, armZ2));
    flasherArmBoxes.addAll(
        box(rightEdge, centerY - 0.5f, armZ1, rightEdge + 4.0f, centerY + 0.5f, armZ2));
  }

  /** The trailer's colour, an index into {@link #TRAILER_COLORS}. */
  protected abstract int trailerColor(T te);

  /** The sign's angle on its mast, an index into {@link #ANGLE_ROTATIONS}. */
  protected abstract int signAngle(T te);

  /** Whether the flashers are fitted. */
  protected abstract boolean hasFlashers(T te);

  /** Whether fitted flashers flash. */
  protected abstract boolean flashersOn(T te);

  /** Adds the sign panel's boxes. Called while the structure's list is compiled. */
  protected abstract void addPanel(BufferBuilder buf, int sky, int block);

  /** Draws what the panel says, live every frame. */
  protected abstract void drawText(T te);

  // A renderer draws in world space and knows nothing about the block's render offset, so the
  // settle onto the road below has to be applied here too. See RoadSurfaceHeight.
  @Override
  protected double lift(T te) {
    return RoadSurfaceHeight.offsetFor(te.getWorld(), te.getPos());
  }

  @Override
  protected float turn(T te) {
    int angle = signAngle(te);
    return ANGLE_ROTATIONS[angle < 0 || angle >= ANGLE_ROTATIONS.length ? 0 : angle];
  }

  @Override
  protected void drawSign(T te, int combinedLight) {
    int color = trailerColor(te);
    if (color < 0 || color >= TRAILER_COLORS.length) {
      color = 0;
    }
    boolean flashers = hasFlashers(te);

    renderStructure(color, flashers, (combinedLight >> 16) & 0xFFFF, combinedLight & 0xFFFF);
    if (flashers) {
      renderFlasherBulbs(te.getWorld(), flashersOn(te));
    }
    drawText(te);
  }

  /**
   * Packs everything the structure's vertices depend on. Bits 0-15: the sky lightmap coordinate;
   * bits 16-31: the block lightmap coordinate; bits 32-34: the trailer colour index (0-4); bit 35:
   * the flasher housings and arms are drawn (flasher mode is not NONE). Never a position.
   */
  private static long structureKey(int colorIdx, boolean flashers, int sky, int block) {
    return (sky & 0xFFFFL)
        | ((long) (block & 0xFFFF) << 16)
        | ((long) (colorIdx & 0x7) << 32)
        | (flashers ? 1L << 35 : 0L);
  }

  /** Draws the constant structure from its shared list, compiling it on first use. */
  private void renderStructure(int colorIdx, boolean flashers, int sky, int block) {
    boolean bake = !CsmRenderToggles.sharedBakesPerFrame;
    long key = structureKey(colorIdx, flashers, sky, block);
    if (!bake || !structureLists.call(key)) {
      int list = bake ? structureLists.begin(key) : CsmDisplayListCache.NO_LIST;
      drawStructure(colorIdx, flashers, sky, block);
      structureLists.end(list);
    }
  }

  /**
   * Draws the trailer, wheels, outriggers, mast, sign panel and, when fitted, the flasher housings
   * and their arms, in one draw and in the order they were always drawn. Geometry only: the caller
   * binds the white texture and owns every GL state.
   */
  private void drawStructure(int colorIdx, boolean flashers, int sky, int block) {
    float[] col = TRAILER_COLORS[colorIdx];
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);

    addBoxes(buf, TRAILER_BOXES, col, sky, block);
    addBoxes(buf, WHEEL_BOXES, COL_RUBBER, sky, block);
    addBoxes(buf, AXLE_BOXES, COL_DARK_GRAY, sky, block);
    // Outriggers: legs and arms in the trailer colour, silver feet
    addBoxes(buf, OUTRIGGER_LEG_BOXES, col, sky, block);
    addBoxes(buf, OUTRIGGER_FOOT_BOXES, COL_SILVER, sky, block);
    addBoxes(buf, mastBoxes, COL_DARK_GRAY, sky, block);

    addPanel(buf, sky, block);

    if (flashers) {
      // Signal housings, then the mounting arms connecting them to the sign frame
      addFlasherHousing(buf, flasherLeftX, flasherY, FLASHER_Z_OFF, sky, block);
      addFlasherHousing(buf, flasherRightX, flasherY, FLASHER_Z_OFF, sky, block);
      addBoxes(buf, flasherArmBoxes, COL_FRAME, sky, block);
    }

    tess.draw();
  }

  private static List<RenderHelper.Box> trailerBoxes() {
    List<RenderHelper.Box> boxes = new ArrayList<>();

    // Main body
    boxes.add(new RenderHelper.Box(
        new float[]{CX - TRAILER_WIDTH / 2, TRAILER_BOTTOM, CZ - TRAILER_LENGTH / 2 + 4},
        new float[]{CX + TRAILER_WIDTH / 2, TRAILER_TOP, CZ + TRAILER_LENGTH / 2 + 4}));

    // Tongue (hitch arm extending back)
    boxes.add(new RenderHelper.Box(
        new float[]{CX - 1.0f, TRAILER_BOTTOM + 1, CZ + TRAILER_LENGTH / 2 + 4},
        new float[]{CX + 1.0f, TRAILER_BOTTOM + 2.5f, CZ + TRAILER_LENGTH / 2 + 10}));
    return boxes;
  }

  private static List<RenderHelper.Box> wheelBoxes() {
    List<RenderHelper.Box> boxes = new ArrayList<>();

    float wheelY = TRAILER_GROUND_CLEARANCE - WHEEL_DIAMETER / 2 + 1;
    float wheelZ = CZ + 4;

    // Left wheel
    boxes.add(new RenderHelper.Box(
        new float[]{CX - TRAILER_WIDTH / 2 - WHEEL_WIDTH, wheelY, wheelZ - WHEEL_DIAMETER / 2},
        new float[]{CX - TRAILER_WIDTH / 2, wheelY + WHEEL_DIAMETER,
            wheelZ + WHEEL_DIAMETER / 2}));

    // Right wheel
    boxes.add(new RenderHelper.Box(
        new float[]{CX + TRAILER_WIDTH / 2, wheelY, wheelZ - WHEEL_DIAMETER / 2},
        new float[]{CX + TRAILER_WIDTH / 2 + WHEEL_WIDTH, wheelY + WHEEL_DIAMETER,
            wheelZ + WHEEL_DIAMETER / 2}));
    return boxes;
  }

  private static List<RenderHelper.Box> axleBoxes() {
    float wheelY = TRAILER_GROUND_CLEARANCE - WHEEL_DIAMETER / 2 + 1;
    float wheelZ = CZ + 4;

    return box(CX - TRAILER_WIDTH / 2 - WHEEL_WIDTH, wheelY + WHEEL_DIAMETER / 2 - 0.5f,
        wheelZ - 0.5f,
        CX + TRAILER_WIDTH / 2 + WHEEL_WIDTH, wheelY + WHEEL_DIAMETER / 2 + 0.5f,
        wheelZ + 0.5f);
  }

  /** The outrigger legs with their arms (interleaved, as drawn), or the foot pads. */
  private static List<RenderHelper.Box> outriggerBoxes(boolean feetOnly) {
    List<RenderHelper.Box> legs = new ArrayList<>();
    List<RenderHelper.Box> feet = new ArrayList<>();

    float legZ1 = CZ - TRAILER_LENGTH / 2 + 6;
    float legZ2 = CZ + TRAILER_LENGTH / 2 + 2;

    float[][] legPositions = {
        {CX - OUTRIGGER_SPREAD / 2, legZ1},
        {CX + OUTRIGGER_SPREAD / 2, legZ1},
        {CX - OUTRIGGER_SPREAD / 2, legZ2},
        {CX + OUTRIGGER_SPREAD / 2, legZ2}
    };

    for (float[] p : legPositions) {
      // Vertical leg
      legs.add(new RenderHelper.Box(
          new float[]{p[0] - OUTRIGGER_LEG_SIZE / 2, 0, p[1] - OUTRIGGER_LEG_SIZE / 2},
          new float[]{p[0] + OUTRIGGER_LEG_SIZE / 2, TRAILER_BOTTOM,
              p[1] + OUTRIGGER_LEG_SIZE / 2}));

      // Foot pad
      feet.add(new RenderHelper.Box(
          new float[]{p[0] - OUTRIGGER_FOOT_SIZE / 2, 0, p[1] - OUTRIGGER_FOOT_SIZE / 2},
          new float[]{p[0] + OUTRIGGER_FOOT_SIZE / 2, 0.5f, p[1] + OUTRIGGER_FOOT_SIZE / 2}));

      // Horizontal arm connecting leg to trailer
      float armEndX = p[0] > CX ? CX + TRAILER_WIDTH / 2 : CX - TRAILER_WIDTH / 2;
      legs.add(new RenderHelper.Box(
          new float[]{Math.min(p[0], armEndX) - 0.25f, TRAILER_BOTTOM - 0.5f,
              p[1] - OUTRIGGER_LEG_SIZE / 2},
          new float[]{Math.max(p[0], armEndX) + 0.25f, TRAILER_BOTTOM + 0.5f,
              p[1] + OUTRIGGER_LEG_SIZE / 2}));
    }

    return feetOnly ? feet : legs;
  }

  /**
   * Draws the two flasher lenses, live every frame: their phase follows the clock. The housings
   * and arms behind them are part of the structure list.
   */
  private void renderFlasherBulbs(World world, boolean on) {
    // The game clock is read once per frame and shared, rather than once per visible sign.
    boolean bulbLit = on && (CsmRenderUtils.gameMillis(world) / 500) % 2 == 0;

    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();

    // Bulb face — atlas texture, fullbright per-vertex
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    Minecraft.getMinecraft().getTextureManager().bindTexture(SIGNAL_ATLAS);

    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    addFlasherBulb(buf, flasherLeftX, flasherY, FLASHER_Z_OFF, bulbLit);
    addFlasherBulb(buf, flasherRightX, flasherY, FLASHER_Z_OFF, bulbLit);
    tess.draw();
  }

  private static void addFlasherHousing(BufferBuilder buf, float xOff, float yOff, float zOff,
      int sky, int block) {
    // Body
    RenderHelper.addBoxesToBufferLit(
        TrafficSignalVertexData.SIGNAL_BODY_8INCH_VERTEX_DATA, buf,
        FLASHER_BODY_R, FLASHER_BODY_G, FLASHER_BODY_B, 1.0f, xOff, yOff, zOff,
        sky, block);

    // Door
    RenderHelper.addBoxesToBufferLit(
        TrafficSignalVertexData.SIGNAL_DOOR_8INCH_VERTEX_DATA, buf,
        FLASHER_BODY_R, FLASHER_BODY_G, FLASHER_BODY_B, 1.0f, xOff, yOff, zOff,
        sky, block);

    // Circle visor with tilt
    RenderHelper.addTiltedBoxesToBufferDualColorLit(
        TrafficSignalVertexData.CIRCLE_VISOR_8INCH_VERTEX_DATA, buf,
        VISOR_OUTER_R, VISOR_OUTER_G, VISOR_OUTER_B,
        0f, 0f, 0f, 1.0f,
        xOff, yOff, zOff, VISOR_PIVOT_Z + zOff, VISOR_TILT_DEGREES,
        VISOR_CENTER_X, VISOR_CENTER_Y, 0f, sky, block);
  }

  private static void addFlasherBulb(BufferBuilder buf, float xOff, float yOff, float zOff,
      boolean lit) {
    TextureInfo texInfo = TrafficSignalTextureMap.getTextureInfoForBulb(
        TrafficSignalBulbStyle.LED, TrafficSignalBulbType.BALL,
        TrafficSignalBulbColor.YELLOW, lit);

    float fullSize = 8.0f;
    float sizeScale = fullSize / 12f;
    float inset = fullSize * 0.02f;
    float size = fullSize - inset * 2f;
    float sectionOffset = (12f - fullSize) / 2f;
    float baseX = 2f + inset + xOff + sectionOffset;
    float baseY = yOff + inset + sectionOffset;
    float z = VISOR_PIVOT_Z + (10.4f - VISOR_PIVOT_Z) * sizeScale + zOff;

    float u1 = texInfo.getU1();
    float v1 = texInfo.getV1();
    float u2 = texInfo.getU2();
    float v2 = texInfo.getV2();

    bulbVertex(buf, baseX, baseY, z, u2, v2);
    bulbVertex(buf, baseX + size, baseY, z, u1, v2);
    bulbVertex(buf, baseX + size, baseY + size, z, u1, v1);
    bulbVertex(buf, baseX, baseY + size, z, u2, v1);
  }

  private static void bulbVertex(BufferBuilder buf, float x, float y, float z,
      float u, float v) {
    buf.pos(x, y, z).color(1.0f, 1.0f, 1.0f, 1.0f).tex(u, v)
        .lightmap(LIGHTMAP_FULLBRIGHT_SKY, LIGHTMAP_FULLBRIGHT_BLOCK).endVertex();
  }
}
