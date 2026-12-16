package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.codeutils.CsmSharedDisplayLists;
import com.micatechnologies.minecraft.csm.codeutils.RenderHelper;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalHeadPitch;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityBlankoutBox;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.BlankoutBoxVertexData;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.opengl.GL11;

/**
 * TESR for the dynamic signal mount kit (Pelco Astro-brac style). Detects adjacent
 * {@link TileEntityTrafficSignalHead} blocks and renders a bracket that adapts to the
 * signal's orientation, section count, and sizes. Scans up to {@link #MAX_SCAN_DISTANCE}
 * blocks in both directions along the facing axis to detect add-on signals.
 *
 * <p>The bracket consists of 3 elements:
 * <ul>
 *   <li>Two end bars at the top/bottom (vertical) or left/right (horizontal) edges</li>
 *   <li>A spine/rail connecting them at the back face</li>
 * </ul>
 *
 * <p>Color is aluminum alloy gray matching real-world Pelco Astro-brac cast aluminum finish.
 *
 * <p>The scan of the heads around the bracket is kept on the tile entity
 * ({@link TileEntityTrafficLightMountKit#getRenderScan()}) rather than redone every frame: it
 * is dropped on a neighbour change and otherwise refreshed once a second. The bracket's boxes
 * depend only on that scan, the colour scheme and the light, so they are compiled into a list
 * shared by every bracket that looks the same ({@link CsmSharedDisplayLists}) and replayed under
 * each bracket's own facing rotation. {@link CsmRenderToggles#sharedBakesPerFrame} draws them
 * per frame, for comparison.
 */
public class TileEntityTrafficLightMountKitRenderer
    extends TileEntitySpecialRenderer<TileEntityTrafficLightMountKit> {

  // Color palette lives on MountKitColorScheme — the scheme is read off the tile entity
  // each render so sneak+click re-coloring takes effect immediately.

  // --- Model-space constants (16 units = 1 block) ---
  private static final float CENTER_X = 8.0f;
  private static final float CENTER_Y = 6.0f;
  /** The block's centre on the depth axis — where a trailer's boom passes through it. */
  private static final float CENTER_Z = 8.0f;

  // --- C-channel arm cross-section ---
  // Real Astro-brac arms are aluminum C-channel (U-shape when viewed end-on).
  // We build this from 3 boxes: top flange, bottom flange, and web (back plate).
  private static final float CHANNEL_OUTER = 2.0f;   // total width/height of the C-channel
  private static final float FLANGE_THICK = 0.5f;    // thickness of each flange
  private static final float WEB_THICK = 0.5f;       // thickness of the web (back wall)
  private static final float CHANNEL_DEPTH = 2.0f;   // how deep the channel is (front to back of flanges)

  // Arm Z positioning — arms sit forward of the spine
  private static final float ARM_FRONT_Z = -2.0f;
  private static final float ARM_BACK_Z = ARM_FRONT_Z + CHANNEL_DEPTH;  // flanges only go this deep
  private static final float WEB_FRONT_Z = ARM_BACK_Z;                  // web starts where flanges end

  // --- Spine (round tube, approximated as box) ---
  private static final float SPINE_SIZE = 1.4f;      // width=height of spine tube
  private static final float SPINE_DEPTH = 2.0f;     // how far forward of the back face it reaches

  // How deep the bracket is: where its back face — spine, pivot hubs, and the far end of the
  // arms' webs — sits. Normally the back of the block, because the pole it clamps is the block
  // behind. On a portable signal trailer's boom it is not: the boom is a bar through the MIDDLE
  // of this block, so the whole bracket is shallower and its back moves forward to meet it.
  private static final float DEFAULT_BACK_Z = 16.0f;

  // --- Pivot joint hubs (where arms meet spine) ---
  private static final float PIVOT_SIZE = 3.5f;      // larger than both arm and spine
  private static final float PIVOT_DEPTH = 2.5f;     // depth along Z

  // --- Knuckle clamps (signal housing grip at arm tips) ---
  // Multi-part: a main clamp body + a smaller bolt plate on top
  private static final float KNUCKLE_MAIN_WIDE = 4.0f;
  private static final float KNUCKLE_MAIN_THIN = 2.0f;
  private static final float KNUCKLE_MAIN_DEPTH = 3.5f;
  private static final float BOLT_PLATE_WIDE = 2.5f;
  private static final float BOLT_PLATE_THIN = 0.5f;
  private static final float BOLT_PLATE_DEPTH = 2.0f;

  // --- Mounting collar (top of spine, mast arm attachment) ---
  private static final float COLLAR_SIZE = 2.5f;
  private static final float COLLAR_HEIGHT = 1.5f;

  // --- Boom saddle (the clamp that holds the bracket to a signal trailer's boom) ---
  // The collar's counterpart, and drawn instead of it: a collar wraps a vertical pole rising past
  // the top of the bracket, and on a boom there is no such pole — there is a bar through the
  // middle of the block, across the way the head faces. So the saddle is a band around that bar.
  private static final float SADDLE_ALONG_BOOM = 5.4f;  // how much of the bar it grips
  private static final float SADDLE_GRIP = 0.7f;        // how far it stands off the bar's faces
  // How far into the bar's front face the spine finishes. Flush would put two faces in one
  // plane; short of it would leave the bracket hanging off the boom with daylight between.
  private static final float SADDLE_BITE = 0.5f;

  // How many blocks to scan in each direction for signal heads (handles add-on signals)
  private static final int MAX_SCAN_DISTANCE = 3;

  private static final ResourceLocation WHITE_TEXTURE =
      new ResourceLocation("csm", "textures/blocks/white1px.png");

  /** The bracket drawn when no head is beside it: a 3-section 12-inch vertical signal. */
  private static final SignalInfo DEFAULT_SIGNAL_INFO = computeEnvelope(3,
      new int[]{12, 12, 12},
      new float[]{12.0f, 0.0f, -12.0f},
      new float[]{0, 0, 0},
      0.0f, false);

  /** Ids for the bracket shapes, which are too many floats to pack into a list key. */
  private static final RenderAppearanceIds APPEARANCES = new RenderAppearanceIds();

  /**
   * The bracket's boxes, one list per look. Key layout (a {@code long}):
   * <ul>
   *   <li>bits 0-31: the combined light at the block, as {@code getCombinedLight} returns it
   *   (baked into the vertices)</li>
   *   <li>bits 32-39: the colour scheme ordinal</li>
   *   <li>bits 40 and up: the shape's id from {@link #APPEARANCES}</li>
   * </ul>
   */
  private static final CsmSharedDisplayLists BRACKET_LISTS =
      new CsmSharedDisplayLists("mount_kit_bracket");

  @Override
  public void render(TileEntityTrafficLightMountKit te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {

    IBlockState blockState = te.getWorld().getBlockState(te.getPos());
    if (!(blockState.getBlock() instanceof BlockTrafficLightMountKit)) return;

    EnumFacing facing = blockState.getValue(AbstractBlockRotatableNSEWUD.FACING);
    BracketLayout layout = layoutFor(te, facing);

    GlStateManager.disableLighting();
    GlStateManager.disableCull();
    GlStateManager.enableBlend();
    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

    int combinedLight = te.getWorld().getCombinedLight(te.getPos(), 0);
    MountKitColorScheme scheme = te.getColorScheme();

    GL11.glPushMatrix();
    GL11.glTranslated(x, y, z);
    GL11.glScaled(0.0625, 0.0625, 0.0625);
    GL11.glTranslated(8, 8, 8);

    float rotationAngle = getRotationAngle(facing);
    GL11.glRotatef(rotationAngle, 0, 1, 0);
    GL11.glTranslated(-8, -8, -8);

    // A head tipped forward takes its bracket with it: the whole kit leans as one piece about the
    // line the head tips about, so the knuckles stay on the housing top and bottom.
    if (layout.pitchDegrees != 0f) {
      GL11.glTranslatef(0f, layout.pitchY, layout.pitchZ);
      GL11.glRotatef(-layout.pitchDegrees, 1f, 0f, 0f);
      GL11.glTranslatef(0f, -layout.pitchY, -layout.pitchZ);
    }

    Minecraft.getMinecraft().getTextureManager().bindTexture(WHITE_TEXTURE);
    if (CsmRenderToggles.sharedBakesPerFrame) {
      drawBracket(layout.info, scheme, combinedLight);
    } else {
      long key = ((long) layout.appearance << 40) | ((long) (scheme.ordinal() & 0xFF) << 32)
          | (combinedLight & 0xFFFFFFFFL);
      int list = BRACKET_LISTS.get(key);
      if (list == CsmDisplayListCache.NO_LIST) {
        list = BRACKET_LISTS.allocate(key);
        if (list != CsmDisplayListCache.NO_LIST) {
          GL11.glNewList(list, GL11.GL_COMPILE);
          drawBracket(layout.info, scheme, combinedLight);
          GL11.glEndList();
        }
      }
      if (list != CsmDisplayListCache.NO_LIST) {
        GL11.glCallList(list);
      } else {
        // The driver refused a list name: draw directly rather than calling list 0.
        drawBracket(layout.info, scheme, combinedLight);
      }
    }

    GL11.glPopMatrix();

    GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
    GlStateManager.resetColor();
    GlStateManager.disableBlend();
    GlStateManager.enableCull();
    GlStateManager.enableLighting();
  }

  /**
   * Renders the Astro-brac bracket with detailed geometry:
   * <ul>
   *   <li>C-channel arms (top flange, bottom flange, web) at top/bottom or left/right</li>
   *   <li>Pivot joint hubs where each arm meets the spine</li>
   *   <li>Knuckle clamps with bolt plates at each arm tip</li>
   *   <li>Spine tube connecting the pivot joints at the back</li>
   *   <li>Mounting collar at the top/right end of the spine</li>
   * </ul>
   *
   * <p>Geometry only: the caller binds the texture and owns every GL state.</p>
   */
  private void drawBracket(SignalInfo info, MountKitColorScheme scheme, int combinedLight) {
    int skyLight = (combinedLight >> 16) & 0xFFFF;
    int blockLight = combinedLight & 0xFFFF;

    List<RenderHelper.Box> aluBoxes = new ArrayList<>();
    List<RenderHelper.Box> aluDarkBoxes = new ArrayList<>();
    List<RenderHelper.Box> knuckleBoxes = new ArrayList<>();
    List<RenderHelper.Box> pivotBoxes = new ArrayList<>();

    if (info.horizontal) {
      buildHorizontalBracket(info, aluBoxes, aluDarkBoxes, knuckleBoxes, pivotBoxes);
    } else {
      buildVerticalBracket(info, aluBoxes, aluDarkBoxes, knuckleBoxes, pivotBoxes);
    }

    Tessellator tessellator = Tessellator.getInstance();
    BufferBuilder buffer = tessellator.getBuffer();

    buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);

    RenderHelper.addBoxesToBufferLit(aluBoxes, buffer,
        scheme.aluR, scheme.aluG, scheme.aluB, 1.0f, 0, 0, 0, skyLight, blockLight);
    RenderHelper.addBoxesToBufferLit(aluDarkBoxes, buffer,
        scheme.aluDarkR, scheme.aluDarkG, scheme.aluDarkB, 1.0f, 0, 0, 0, skyLight, blockLight);
    RenderHelper.addBoxesToBufferLit(knuckleBoxes, buffer,
        scheme.knuckleR, scheme.knuckleG, scheme.knuckleB, 1.0f, 0, 0, 0, skyLight, blockLight);
    RenderHelper.addBoxesToBufferLit(pivotBoxes, buffer,
        scheme.pivotR, scheme.pivotG, scheme.pivotB, 1.0f, 0, 0, 0, skyLight, blockLight);

    tessellator.draw();
  }

  // ==================== Vertical bracket (for vertical signals) ====================

  private void buildVerticalBracket(SignalInfo info,
      List<RenderHelper.Box> alu, List<RenderHelper.Box> aluDark,
      List<RenderHelper.Box> knuckle, List<RenderHelper.Box> pivot) {

    float topEdge = info.maxY;
    float bottomEdge = info.minY;

    // --- Top C-channel arm (horizontal, extending outward from top of signal) ---
    buildVerticalArm(topEdge, true, info.backZ, alu, aluDark);
    // --- Bottom C-channel arm ---
    buildVerticalArm(bottomEdge, false, info.backZ, alu, aluDark);

    // --- Top knuckle clamp ---
    buildVerticalKnuckle(topEdge, true, knuckle);
    // --- Bottom knuckle clamp ---
    buildVerticalKnuckle(bottomEdge, false, knuckle);

    // --- Pivot joint hubs (where arms meet spine) ---
    float topPivotCenter = topEdge + CHANNEL_OUTER / 2f;
    float bottomPivotCenter = bottomEdge - CHANNEL_OUTER / 2f;
    buildPivotHub(CENTER_X, topPivotCenter, info.backZ, pivot);
    buildPivotHub(CENTER_X, bottomPivotCenter, info.backZ, pivot);

    // --- Vertical spine connecting the two pivots ---
    float spineMinX = CENTER_X - SPINE_SIZE / 2f;
    float spineMaxX = CENTER_X + SPINE_SIZE / 2f;
    alu.add(new RenderHelper.Box(
        new float[]{spineMinX, bottomPivotCenter + PIVOT_SIZE / 2f, info.spineFrontZ()},
        new float[]{spineMaxX, topPivotCenter - PIVOT_SIZE / 2f, info.backZ}));

    if (info.boom != null) {
      // --- Saddle clamp around the boom, in place of the collar ---
      buildBoomSaddle(info, pivot);
      return;
    }

    // --- Mounting collar at top of spine ---
    float collarMin = CENTER_X - COLLAR_SIZE / 2f;
    float collarMax = CENTER_X + COLLAR_SIZE / 2f;
    float collarY = topPivotCenter + PIVOT_SIZE / 2f;
    pivot.add(new RenderHelper.Box(
        new float[]{collarMin, collarY, info.spineFrontZ()},
        new float[]{collarMax, collarY + COLLAR_HEIGHT, info.backZ}));
  }

  /**
   * Builds the band that grips a portable signal trailer's boom, drawn instead of the mounting
   * collar when the bracket is clamped to one.
   *
   * <p>The bar runs across the way the head faces, through the middle of this block, and its
   * underside is the block's floor — plus however far the trailer that owns it has settled onto
   * the road, because the whole trailer model moves with that and the boom with it.</p>
   */
  private void buildBoomSaddle(SignalInfo info, List<RenderHelper.Box> pivot) {
    SignalTrailerBoom boom = info.boom;
    float barY0 = (float) (boom.settleY * 16.0);
    float barY1 = barY0 + boom.thickness;
    float barZ0 = CENTER_Z - boom.halfWidth;
    float barZ1 = CENTER_Z + boom.halfWidth;

    pivot.add(new RenderHelper.Box(
        new float[]{CENTER_X - SADDLE_ALONG_BOOM / 2f, barY0 - SADDLE_GRIP, barZ0 - SADDLE_GRIP},
        new float[]{CENTER_X + SADDLE_ALONG_BOOM / 2f, barY1 + SADDLE_GRIP, barZ1 + SADDLE_GRIP}));
  }

  /**
   * Builds one horizontal C-channel arm for a vertical bracket.
   * The C-channel has: top flange, bottom flange (outer surfaces), and a web (back wall).
   *
   * @param signalEdge the Y coordinate of the signal envelope edge
   * @param isTop      true for top arm (extends upward), false for bottom (extends downward)
   * @param backZ      where the arm's web finishes; see {@link #DEFAULT_BACK_Z}
   */
  private void buildVerticalArm(float signalEdge, boolean isTop, float backZ,
      List<RenderHelper.Box> alu, List<RenderHelper.Box> aluDark) {
    float armMinX = CENTER_X - CHANNEL_OUTER / 2f;
    float armMaxX = CENTER_X + CHANNEL_OUTER / 2f;

    // Arm Y range: extends outward from signal edge by CHANNEL_OUTER
    float armOuterY, armInnerY;
    if (isTop) {
      armInnerY = signalEdge;
      armOuterY = signalEdge + CHANNEL_OUTER;
    } else {
      armOuterY = signalEdge - CHANNEL_OUTER;
      armInnerY = signalEdge;
    }
    float yMin = Math.min(armOuterY, armInnerY);
    float yMax = Math.max(armOuterY, armInnerY);

    // Top flange (outer edge of channel)
    alu.add(new RenderHelper.Box(
        new float[]{armMinX, yMax - FLANGE_THICK, ARM_FRONT_Z},
        new float[]{armMaxX, yMax, backZ}));

    // Bottom flange (inner edge of channel, toward signal)
    alu.add(new RenderHelper.Box(
        new float[]{armMinX, yMin, ARM_FRONT_Z},
        new float[]{armMaxX, yMin + FLANGE_THICK, backZ}));

    // Web (back wall of the C-channel, connecting flanges)
    aluDark.add(new RenderHelper.Box(
        new float[]{armMinX, yMin + FLANGE_THICK, WEB_FRONT_Z},
        new float[]{armMaxX, yMax - FLANGE_THICK, backZ}));
  }

  /**
   * Builds knuckle clamp where the arm meets the signal housing.
   * The clamp grips the signal body at the inner end of the arm (near the signal edge),
   * not at the outer tip. Consists of a main clamp body and a smaller bolt plate.
   */
  private void buildVerticalKnuckle(float signalEdge, boolean isTop,
      List<RenderHelper.Box> knuckle) {
    float cx = CENTER_X;

    // Knuckle spans from 0.01 inside the signal housing to 0.01 past the outer
    // edge of the C-channel arm, so no face is coplanar with either the housing
    // or the arm flanges.
    float knuckleHeight = CHANNEL_OUTER + 0.02f; // full arm height + anti-flicker margin
    float knuckleY;
    if (isTop) {
      knuckleY = signalEdge - 0.01f;             // 0.01 into signal housing
    } else {
      knuckleY = signalEdge - knuckleHeight + 0.01f;
    }

    // Main clamp body
    knuckle.add(new RenderHelper.Box(
        new float[]{cx - KNUCKLE_MAIN_WIDE / 2f - 0.01f, knuckleY, ARM_FRONT_Z - 0.01f},
        new float[]{cx + KNUCKLE_MAIN_WIDE / 2f + 0.01f, knuckleY + knuckleHeight,
            ARM_FRONT_Z + KNUCKLE_MAIN_DEPTH}));

    // Bolt plate (smaller, on the outward-facing side of the clamp)
    float boltY = isTop ? knuckleY + knuckleHeight : knuckleY - BOLT_PLATE_THIN;
    knuckle.add(new RenderHelper.Box(
        new float[]{cx - BOLT_PLATE_WIDE / 2f, boltY, ARM_FRONT_Z + 0.5f},
        new float[]{cx + BOLT_PLATE_WIDE / 2f, boltY + BOLT_PLATE_THIN,
            ARM_FRONT_Z + 0.5f + BOLT_PLATE_DEPTH}));
  }

  // ==================== Horizontal bracket (for horizontal signals) ====================

  private void buildHorizontalBracket(SignalInfo info,
      List<RenderHelper.Box> alu, List<RenderHelper.Box> aluDark,
      List<RenderHelper.Box> knuckle, List<RenderHelper.Box> pivot) {

    float leftEdge = info.minX;
    float rightEdge = info.maxX;

    // --- Left C-channel arm (vertical, extending outward from left of signal) ---
    buildHorizontalArm(leftEdge, true, info.backZ, alu, aluDark);
    // --- Right C-channel arm ---
    buildHorizontalArm(rightEdge, false, info.backZ, alu, aluDark);

    // --- Left knuckle clamp ---
    buildHorizontalKnuckle(leftEdge, true, knuckle);
    // --- Right knuckle clamp ---
    buildHorizontalKnuckle(rightEdge, false, knuckle);

    // --- Pivot joint hubs ---
    float leftPivotCenter = leftEdge - CHANNEL_OUTER / 2f;
    float rightPivotCenter = rightEdge + CHANNEL_OUTER / 2f;
    buildPivotHub(leftPivotCenter, CENTER_Y, info.backZ, pivot);
    buildPivotHub(rightPivotCenter, CENTER_Y, info.backZ, pivot);

    // --- Horizontal spine connecting the two pivots ---
    float spineMinY = CENTER_Y - SPINE_SIZE / 2f;
    float spineMaxY = CENTER_Y + SPINE_SIZE / 2f;
    alu.add(new RenderHelper.Box(
        new float[]{leftPivotCenter + PIVOT_SIZE / 2f, spineMinY, info.spineFrontZ()},
        new float[]{rightPivotCenter - PIVOT_SIZE / 2f, spineMaxY, info.backZ}));

    // --- Mounting collar at right end of spine ---
    float collarMin = CENTER_Y - COLLAR_SIZE / 2f;
    float collarMax = CENTER_Y + COLLAR_SIZE / 2f;
    float collarX = rightPivotCenter + PIVOT_SIZE / 2f;
    pivot.add(new RenderHelper.Box(
        new float[]{collarX, collarMin, info.spineFrontZ()},
        new float[]{collarX + COLLAR_HEIGHT, collarMax, info.backZ}));
  }

  /**
   * Builds one vertical C-channel arm for a horizontal bracket.
   */
  private void buildHorizontalArm(float signalEdge, boolean isLeft, float backZ,
      List<RenderHelper.Box> alu, List<RenderHelper.Box> aluDark) {
    float armMinY = CENTER_Y - CHANNEL_OUTER / 2f;
    float armMaxY = CENTER_Y + CHANNEL_OUTER / 2f;

    float armOuterX, armInnerX;
    if (isLeft) {
      armOuterX = signalEdge - CHANNEL_OUTER;
      armInnerX = signalEdge;
    } else {
      armInnerX = signalEdge;
      armOuterX = signalEdge + CHANNEL_OUTER;
    }
    float xMin = Math.min(armOuterX, armInnerX);
    float xMax = Math.max(armOuterX, armInnerX);

    // Left flange (outer edge)
    alu.add(new RenderHelper.Box(
        new float[]{xMin, armMinY, ARM_FRONT_Z},
        new float[]{xMin + FLANGE_THICK, armMaxY, backZ}));

    // Right flange (inner edge, toward signal)
    alu.add(new RenderHelper.Box(
        new float[]{xMax - FLANGE_THICK, armMinY, ARM_FRONT_Z},
        new float[]{xMax, armMaxY, backZ}));

    // Web (back wall)
    aluDark.add(new RenderHelper.Box(
        new float[]{xMin + FLANGE_THICK, armMinY, WEB_FRONT_Z},
        new float[]{xMax - FLANGE_THICK, armMaxY, backZ}));
  }

  /**
   * Builds knuckle clamp where the arm meets the signal housing (horizontal variant).
   */
  private void buildHorizontalKnuckle(float signalEdge, boolean isLeft,
      List<RenderHelper.Box> knuckle) {
    float cy = CENTER_Y;

    // Knuckle spans from 0.01 inside signal housing to 0.01 past outer arm edge
    float knuckleWidth = CHANNEL_OUTER + 0.02f;
    float knuckleX;
    if (isLeft) {
      knuckleX = signalEdge - knuckleWidth + 0.01f;
    } else {
      knuckleX = signalEdge - 0.01f;
    }

    // Main clamp body
    knuckle.add(new RenderHelper.Box(
        new float[]{knuckleX, cy - KNUCKLE_MAIN_WIDE / 2f - 0.01f, ARM_FRONT_Z - 0.01f},
        new float[]{knuckleX + knuckleWidth, cy + KNUCKLE_MAIN_WIDE / 2f + 0.01f,
            ARM_FRONT_Z + KNUCKLE_MAIN_DEPTH}));

    // Bolt plate (on the outward-facing side)
    float boltX = isLeft ? knuckleX - BOLT_PLATE_THIN : knuckleX + knuckleWidth;
    knuckle.add(new RenderHelper.Box(
        new float[]{boltX, cy - BOLT_PLATE_WIDE / 2f, ARM_FRONT_Z + 0.5f},
        new float[]{boltX + BOLT_PLATE_THIN, cy + BOLT_PLATE_WIDE / 2f,
            ARM_FRONT_Z + 0.5f + BOLT_PLATE_DEPTH}));
  }

  // ==================== Shared geometry helpers ====================

  /**
   * Builds a pivot joint hub — a thick block at the point where an arm meets the spine.
   * Sits slightly forward and larger than the spine to fully enclose it without Z-fighting.
   */
  private void buildPivotHub(float centerX, float centerY, float backZ,
      List<RenderHelper.Box> pivot) {
    pivot.add(new RenderHelper.Box(
        new float[]{centerX - PIVOT_SIZE / 2f, centerY - PIVOT_SIZE / 2f,
            backZ - SPINE_DEPTH - PIVOT_DEPTH / 2f},
        new float[]{centerX + PIVOT_SIZE / 2f, centerY + PIVOT_SIZE / 2f,
            backZ + 0.01f}));
  }

  /**
   * The bracket's shape: the tile entity's cached scan if it is still good and was made for this
   * facing, otherwise a fresh scan, which is then cached.
   */
  private BracketLayout layoutFor(TileEntityTrafficLightMountKit te, EnumFacing facing) {
    Object cached = te.getRenderScan();
    if (cached instanceof BracketLayout && ((BracketLayout) cached).facing == facing) {
      return (BracketLayout) cached;
    }
    SignalInfo info = detectSignals(te, facing);
    float pitchDegrees = 0f;
    float pitchY = 0f;
    float pitchZ = 0f;
    // Only for a head in front of the kit and facing the way the kit does: that is the frame the
    // bracket is drawn in. The head's block is one block forward, which is -16 in depth here.
    BlockPos headPos = te.getPos().offset(facing);
    IBlockState headState = te.getWorld().getBlockState(headPos);
    if (facing.getAxis() != EnumFacing.Axis.Y
        && headState.getBlock() instanceof AbstractBlockControllableSignalHead
        && headState.getValue(AbstractBlockControllableSignalHead.FACING) == facing) {
      SignalHeadPitch.Pose pitch = SignalHeadPitch.at(te.getWorld(), headPos);
      if (pitch != null) {
        pitchDegrees = pitch.degrees;
        pitchY = pitch.pivotY + ((AbstractBlockControllableSignalHead) headState.getBlock())
            .getSignalYOffset(te.getWorld(), headPos);
        pitchZ = pitch.pivotZ - 16f;
      }
    }
    BracketLayout layout = new BracketLayout(facing, info, APPEARANCES.idOf(info.bits()),
        pitchDegrees, pitchY, pitchZ);
    te.setRenderScan(layout);
    return layout;
  }

  /**
   * Detects adjacent signal heads and merges their bounding envelopes. First finds the
   * primary signal in front of or behind the mount (along the facing axis), then scans
   * vertically (up/down) from that column for add-on signals which are typically placed
   * 1-2 blocks below the main signal block.
   * Falls back to a default 3-section 12-inch vertical bracket if no signals are found.
   */
  private SignalInfo detectSignals(TileEntityTrafficLightMountKit te, EnumFacing facing) {
    BlockPos origin = te.getPos();

    // Find the primary signal: check forward first, then backward
    BlockPos signalColumn = null;
    if (isSignalHead(te, origin.offset(facing))) {
      signalColumn = origin.offset(facing);
    } else if (isSignalHead(te, origin.offset(facing.getOpposite()))) {
      signalColumn = origin.offset(facing.getOpposite());
    }

    if (signalColumn == null) {
      return withBoom(te, facing, DEFAULT_SIGNAL_INFO);
    }

    // Scan the signal column vertically: start at the found position, then scan
    // up and down for additional signal heads (add-on signals)
    SignalInfo merged = readSignalAt(te, signalColumn);

    // Scan downward from signal column (add-on signals are placed 1-2 blocks below).
    // Don't break on gaps — double add-on signals may be 2 blocks below with an empty
    // block in between (legacy placement for world compatibility).
    for (int dy = 1; dy <= MAX_SCAN_DISTANCE; dy++) {
      BlockPos below = signalColumn.down(dy);
      SignalInfo addon = readSignalAt(te, below);
      if (addon != null) {
        float yShift = -dy * 16.0f;
        merged = mergeInfo(merged, addon, yShift);
      }
    }

    // Scan upward as well (unusual but possible)
    for (int dy = 1; dy <= MAX_SCAN_DISTANCE; dy++) {
      BlockPos above = signalColumn.up(dy);
      SignalInfo addon = readSignalAt(te, above);
      if (addon != null) {
        float yShift = dy * 16.0f;
        merged = mergeInfo(merged, addon, yShift);
      }
    }

    return withBoom(te, facing, merged != null ? merged : DEFAULT_SIGNAL_INFO);
  }

  /**
   * Looks for a portable signal trailer's boom running through this block and, if there is one,
   * moves the back of the bracket forward onto it.
   *
   * <p>The boom is a bar through the MIDDLE of the block rather than a pole in the block behind,
   * so a bracket left at its normal depth reaches straight past it and clamps thin air. Cached
   * on the tile entity, because finding it means walking back up to eight cells to the trailer
   * that owns it and this runs every frame.</p>
   *
   * <p>{@link #DEFAULT_SIGNAL_INFO} is shared, so it is copied before the boom is written in.</p>
   */
  private SignalInfo withBoom(TileEntityTrafficLightMountKit te, EnumFacing facing,
      SignalInfo info) {
    SignalTrailerBoom boom = te.getBoom(facing);
    if (boom != null) {
      if (info == DEFAULT_SIGNAL_INFO) {
        info = info.copy();
      }
      info.boom = boom;
      info.backZ = CENTER_Z - boom.halfWidth + SADDLE_BITE;
    }
    return info;
  }

  private boolean isSignalHead(TileEntityTrafficLightMountKit te, BlockPos pos) {
    TileEntity check = te.getWorld().getTileEntity(pos);
    return check instanceof TileEntityTrafficSignalHead
        || check instanceof TileEntityBlankoutBox
        || check instanceof TileEntityLaneControlSignal;
  }

  /**
   * Reads signal info from a single block position. Returns null if the block is not a
   * valid signal head.
   */
  @Nullable
  private SignalInfo readSignalAt(TileEntityTrafficLightMountKit te, BlockPos pos) {
    TileEntity checkTe = te.getWorld().getTileEntity(pos);

    if (checkTe instanceof TileEntityBlankoutBox
            || checkTe instanceof TileEntityLaneControlSignal) {
      SignalInfo info = new SignalInfo();
      info.minX = BlankoutBoxVertexData.BODY_X_MIN;
      info.maxX = BlankoutBoxVertexData.BODY_X_MAX;
      info.minY = BlankoutBoxVertexData.BODY_Y_MIN;
      info.maxY = BlankoutBoxVertexData.BODY_Y_MAX;
      info.horizontal = false;
      return info;
    }

    if (!(checkTe instanceof TileEntityTrafficSignalHead)) return null;

    TileEntityTrafficSignalHead signalHead = (TileEntityTrafficSignalHead) checkTe;
    IBlockState signalState = te.getWorld().getBlockState(pos);
    if (!(signalState.getBlock() instanceof AbstractBlockControllableSignalHead)) return null;

    AbstractBlockControllableSignalHead signalBlock =
        (AbstractBlockControllableSignalHead) signalState.getBlock();

    int sectionCount = signalHead.getSectionCount();
    if (sectionCount == 0) return null;

    return computeEnvelope(sectionCount,
        signalBlock.getSectionSizes(sectionCount),
        signalBlock.getSectionYPositions(sectionCount, te.getWorld(), pos),
        signalBlock.getSectionXPositions(sectionCount, te.getWorld(), pos),
        signalBlock.getSignalYOffset(te.getWorld(), pos),
        signalBlock.isHorizontal(te.getWorld(), pos));
  }

  /**
   * Merges two signal infos, applying a Y shift to the second one (for signals at different
   * block positions vertically). Horizontal flag is inherited from the primary signal.
   */
  private SignalInfo mergeInfo(@Nullable SignalInfo primary, @Nullable SignalInfo addon,
      float yShift) {
    if (addon == null) return primary;
    if (primary == null) {
      addon.minY += yShift;
      addon.maxY += yShift;
      return addon;
    }
    primary.minX = Math.min(primary.minX, addon.minX);
    primary.maxX = Math.max(primary.maxX, addon.maxX);
    primary.minY = Math.min(primary.minY, addon.minY + yShift);
    primary.maxY = Math.max(primary.maxY, addon.maxY + yShift);
    return primary;
  }

  /**
   * Computes the min/max X and Y envelope across all signal sections, using the same
   * coordinate system as the signal head renderer.
   */
  private static SignalInfo computeEnvelope(int sectionCount, int[] sectionSizes,
      float[] sectionYPositions, float[] sectionXPositions,
      float signalYOffset, boolean horizontal) {
    float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
    float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;

    for (int i = 0; i < sectionCount; i++) {
      float size = sectionSizes[i];
      float scale = size / 12.0f;

      float localMinX = CENTER_X + (2.0f - CENTER_X) * scale;
      float localMaxX = CENTER_X + (14.0f - CENTER_X) * scale;
      float localMinY = CENTER_Y + (0.0f - CENTER_Y) * scale;
      float localMaxY = CENTER_Y + (12.0f - CENTER_Y) * scale;

      float sMinX = localMinX + sectionXPositions[i];
      float sMaxX = localMaxX + sectionXPositions[i];
      float sMinY = localMinY + sectionYPositions[i];
      float sMaxY = localMaxY + sectionYPositions[i];

      minX = Math.min(minX, sMinX);
      maxX = Math.max(maxX, sMaxX);
      minY = Math.min(minY, sMinY);
      maxY = Math.max(maxY, sMaxY);
    }

    minY += signalYOffset;
    maxY += signalYOffset;

    SignalInfo info = new SignalInfo();
    info.minX = minX;
    info.maxX = maxX;
    info.minY = minY;
    info.maxY = maxY;
    info.horizontal = horizontal;
    return info;
  }

  private static float getRotationAngle(EnumFacing facing) {
    switch (facing) {
      case NORTH: return 0f;
      case WEST:  return 90f;
      case SOUTH: return 180f;
      case EAST:  return 270f;
      default:    return 0f;
    }
  }

  private static class SignalInfo {
    float minX, maxX, minY, maxY;
    boolean horizontal;

    /**
     * The trailer boom this bracket is clamped to, or {@code null} for the usual case of a pole
     * in the block behind.
     */
    SignalTrailerBoom boom;

    /** Where the back of the bracket sits: {@link #DEFAULT_BACK_Z}, or the boom's near face. */
    float backZ = DEFAULT_BACK_Z;

    float spineFrontZ() {
      return backZ - SPINE_DEPTH;
    }

    SignalInfo copy() {
      SignalInfo copy = new SignalInfo();
      copy.minX = minX;
      copy.maxX = maxX;
      copy.minY = minY;
      copy.maxY = maxY;
      copy.horizontal = horizontal;
      copy.boom = boom;
      copy.backZ = backZ;
      return copy;
    }

    /** Every value the bracket's boxes are built from, as exact bits, for an appearance id. */
    int[] bits() {
      long settle = boom == null ? 0L : Double.doubleToLongBits(boom.settleY);
      return new int[]{
          Float.floatToIntBits(minX), Float.floatToIntBits(maxX),
          Float.floatToIntBits(minY), Float.floatToIntBits(maxY),
          horizontal ? 1 : 0, Float.floatToIntBits(backZ),
          boom == null ? 0 : 1, (int) settle, (int) (settle >>> 32),
          boom == null ? 0 : Float.floatToIntBits(boom.thickness),
          boom == null ? 0 : Float.floatToIntBits(boom.halfWidth)};
    }
  }

  /** A cached scan: the facing it was made for, its result and that result's appearance id. */
  private static final class BracketLayout {

    final EnumFacing facing;
    final SignalInfo info;
    final int appearance;
    /** The head's forward pitch, zero for a plumb one, and its pivot line in the kit's frame. */
    final float pitchDegrees;
    final float pitchY;
    final float pitchZ;

    BracketLayout(EnumFacing facing, SignalInfo info, int appearance, float pitchDegrees,
        float pitchY, float pitchZ) {
      this.facing = facing;
      this.info = info;
      this.appearance = appearance;
      this.pitchDegrees = pitchDegrees;
      this.pitchY = pitchY;
      this.pitchZ = pitchZ;
    }
  }
}
