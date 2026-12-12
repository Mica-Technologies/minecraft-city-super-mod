package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.codeutils.RenderHelper;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.BannerPosition;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.CornerStyle;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.ExitTabData;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignArrowType;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignAtlas;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignColor;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignData;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignElement;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignPanel;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignRow;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignShieldType;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignSymbolType;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.PostType;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.RowAlignment;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.SignLightMode;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.SignLightType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import org.lwjgl.opengl.GL11;

public class TileEntityDynamicGuideSignRenderer
    extends TileEntitySpecialRenderer<TileEntityDynamicGuideSign> {

  private static final float SIGN_DEPTH = 1.5f;
  // The sign's painted plates -- colored face, border, exit tab -- are only this deep, and
  // the aluminum back slab is drawn slightly LARGER than their outline and starting just
  // behind their front, so it sleeves them: their side and rear faces end up inside it and
  // only their front faces are ever seen.
  //
  // That sleeve is what confines the lit-sign effect to the face. A box lights all six of its
  // faces the same, so a fullbright plate spanning the sign's full depth glows along its
  // edges and reverse -- a lit sign read from behind became a bright outline in the dark.
  // Hiding every face but the front is the only fix that keeps per-box lighting.
  private static final float LIT_FACE_DEPTH = 0.35f;
  // How far the back slab's front sits behind the border plate's, and how far it oversizes
  // the painted outline. Both are sub-pixel at any normal viewing distance; the visible
  // result is a hairline of bare aluminum around the sign's edge, which is what a real
  // panel's edge looks like anyway.
  private static final float BACK_SLEEVE_LIP = 0.05f;
  private static final float BACK_SLEEVE_MARGIN = 0.06f;
  // How far the border plate and the back slab are pushed behind the face, in depth-buffer
  // units (polygon offset); see renderSignBackground.
  private static final float BORDER_DEPTH_OFFSET = 1.0f;
  private static final float BACK_DEPTH_OFFSET = 3.0f;
  private static final float BORDER_INSET = 0.4f;
  private static final float CX = 8.0f;
  private static final float CY = 8.0f;

  private static final float PANEL_PADDING_TOP = 2.5f;
  private static final float PANEL_PADDING_BOTTOM = 2.5f;
  private static final float PANEL_PADDING_SIDE = 3.0f;
  private static final float ROW_HEIGHT = 10.0f;
  private static final float ROW_MIN_HEIGHT = 6.0f;
  private static final float ROW_SPACING = 1.5f;
  private static final float ELEMENT_SPACING = 2.0f;
  // Sized against SignMaker/MUTCD ratios: shield and arrow are ~2.4x the destination
  // text's cap height (MC font caps at TEXT_BASE_SCALE are ~5.6px).
  private static final float SHIELD_SIZE = 12.0f;
  private static final float ARROW_SIZE = 12.0f;
  // A legend symbol's height at scale 1.0: 1.5 x the legend's cap height, the bicycle's
  // proportion to the destination on the MUTCD D1-1b. Its width is that times the symbol's
  // aspect, plus SYMBOL_MARGIN of clear space each side (the figure keeps about a cap height
  // between the symbol and the arrow or legend beside it; ELEMENT_SPACING adds the rest).
  private static final float SYMBOL_SIZE = 8.4f;
  private static final float SYMBOL_MARGIN = 1.5f;
  // Extra horizontal room reserved around a banner word so adjacent shields' banners
  // don't visually collide.
  private static final float BANNER_CELL_PADDING = 2.0f;
  private static final float EXIT_TAB_HEIGHT = 8.0f;
  private static final float EXIT_TAB_PADDING = 3.0f;
  private static final float EXIT_TAB_PADDING_WIDE = 9.0f;
  // Margin the white backing plate extends past the shield graphic on each side.
  private static final float SHIELD_BACK_MARGIN = 0.75f;
  private static final float PANEL_GAP = 4.0f;
  private static final float PANEL_DIVIDER_THICKNESS = 0.7f;
  private static final float DIVIDER_ELEMENT_WIDTH = 0.8f;

  private static final float POST_WIDTH = 2.5f;
  private static final float POST_DEPTH = 1.5f;
  /**
   * Where a tilted sign turns, in depth: the middle of its posts, which stand just behind the
   * panel's back (renderPost: the face at 16 - SIGN_DEPTH, the posts from 0.1 behind its back).
   */
  private static final float TILT_PIVOT_Z = 16.0f + 0.1f + POST_DEPTH / 2.0f;
  /** A truss hanger bracket's width and depth, and the clamp at its top. */
  private static final float HANGER_WIDTH = 1.5f;
  private static final float HANGER_DEPTH = 0.6f;
  /**
   * Where the hanger brackets of a {@link PostType#TRUSS} sign reach to, in the sign's pixel
   * space: the top of the truss behind it, or {@code NaN} with none there (the brackets then stop
   * at the sign's top). Set per sign in {@link #render} before it is drawn, from the tile
   * entity's cached look ({@link TileEntityDynamicGuideSign#getTrussTop}).
   */
  private float trussTop = Float.NaN;
  /** How far behind the sign's block face that truss's front chords are, set with trussTop. */
  private float trussInset = 0.5f;

  // Legend text renders in the FHWA-style highway font (GuideSignFontRenderer); all
  // text sizes below are CAP HEIGHTS in sign pixel units.
  private static final float TEXT_CAP_HEIGHT = 5.6f;
  // Row-height factor over cap height, making room for lowercase descenders.
  private static final float TEXT_VISUAL_FACTOR = 1.3f;
  // Vertical breathing room added above+below a text element when sizing its row.
  private static final float TEXT_LEADING = 2.0f;
  private static final float EXIT_TAB_CAP_HEIGHT = 4.5f;
  // Purple TOLL segment prepended to a toll exit tab.
  private static final float EXIT_TAB_TOLL_CAP_HEIGHT = 3.2f;
  private static final float EXIT_TAB_TOLL_PADDING = 2.0f;
  // MUTCD-ish ratio against the shield: banner words ~33% of shield height. The route
  // numeral's height and placement are per shield (GuideSignShieldType).
  private static final float BANNER_CAP_FRACTION = 0.33f;
  private static final float BANNER_AREA_HEIGHT = 5.5f;

  // Arrow-per-lane (MUTCD APL) band, drawn below a panel's rows: one up arrow per lane,
  // evenly pitched across the sign's content width. The band is zoned vertically:
  // arrows live in the top zone, and the bottom APL_TEXT_ZONE strip is reserved for the
  // EXIT ONLY legend so text and arrow tails can never overlap.
  private static final float APL_HEIGHT = 19.0f;
  private static final float APL_TEXT_ZONE = 5.5f;
  // Breathing room between the panel's last row and the band (scales with the band),
  // so legend never sits directly against the EXIT ONLY patch's top edge.
  private static final float APL_TOP_GAP = 2.5f;
  private static final float APL_ARROW_WIDTH = 9.0f;
  // Minimum horizontal room reserved per lane, so the sign widens instead of cramming
  // arrows together. Consumed by computeTotalSignWidth.
  private static final float APL_LANE_MIN_PITCH = 11.0f;
  // An EXIT ONLY patch narrower than this has no room for its legend.
  private static final float APL_EXIT_TEXT_MIN_WIDTH = 20.0f;
  // Sized like real patches: the legend reads at roughly half the destination text.
  private static final float APL_EXIT_TEXT_CAP_HEIGHT = 3.6f;
  private static final String APL_EXIT_TEXT = "EXIT ONLY";

  // Per-step chamfer for ROUND corners. Two stair steps approximate a small radius.
  private static final float CORNER_STEP = 0.6f;

  // Beyond CsmPerformance.signDetailDistanceSq() (64 blocks on HIGH) the sign renders as a cheap
  // LOD (body, back, and posts only — no text, shields, or arrows). The TE's render distance is
  // 128 to match traffic signals; full detail is unreadable past ~64 blocks anyway.

  private static final int LEGEND_DARK = 0x101010;
  private static final int LEGEND_WHITE = 0xFFFFFF;

  // ---- Sign lighting -------------------------------------------------------------
  // One luminaire per this many sign pixels of width (2.5 blocks), clamped to the range
  // below. Real installs space sign lights roughly every 8-12 ft along the sign.
  private static final float LIGHT_FIXTURE_SPACING = 40.0f;
  private static final int LIGHT_FIXTURE_MIN = 1;
  private static final int LIGHT_FIXTURE_MAX = 12;
  // How far in FRONT of the sign face (toward the reader, i.e. decreasing Z) the
  // luminaires stand off. Positive; subtracted from faceZ.
  private static final float LIGHT_ARM_REACH = 7.0f;
  private static final float LIGHT_ARM_THICKNESS = 1.2f;
  private static final float LIGHT_RAIL_THICKNESS = 1.1f;
  private static final float LIGHT_HOUSING_WIDTH = 7.0f;
  private static final float LIGHT_HOUSING_HEIGHT = 3.2f;
  private static final float LIGHT_HOUSING_DEPTH = 4.4f;
  private static final float LIGHT_LENS_INSET = 0.9f;
  // Members of the lighting assembly overlap each other by this much so no two faces are
  // ever coplanar (coplanar faces z-fight).
  private static final float JOINT_OVERLAP = 0.3f;
  // Effective sky light (0-15) at or below which SignLightMode.NIGHT energizes the
  // lights. 8 is vanilla's own darkness threshold, which lands the switch-on at dusk.
  private static final int LIGHT_NIGHT_SKY_THRESHOLD = 8;
  /**
   * The sign's blank face: its border, its painted background and its backing. None of it changes
   * unless the sign is reconfigured or the light moves, yet it was rebuilt every frame. Keyed on
   * the illumination state as well as the block light, because a lit sign draws its face
   * fullbright and that can follow the sky without the tile entity being marked dirty.
   *
   * <p>The legend was first left drawing per frame, on a measurement that put it at 0.4% of the
   * frame at the dense verification pose. A filled sign measured alone later cost ten times an
   * empty one, most of it the legend, so it now has lists of its own ({@link #LEGEND_LISTS}).</p>
   */
  private static final CsmDisplayListCache BACKGROUND_LISTS =
      new CsmDisplayListCache("guide_sign_background");

  /**
   * The legend -- exit tab, yellow patches, text, shields, arrows, the APL band and the panel
   * dividers -- as an ordered run of one-texture lists per position (see
   * {@link DynamicSignLegendLists} for why the run keeps the draw order). Keyed like the
   * background: the legend draws at the face light, fullbright when lit, and the exit tab's back
   * at the ambient light. Near detail only; the far LOD never draws it.
   */
  private static final DynamicSignLegendLists LEGEND_LISTS =
      new DynamicSignLegendLists("guide_sign_legend");

  /**
   * Posts and luminaires, drawn after the legend as before, against the white pixel. Keyed on
   * the background key plus the two measurement toggles that leave either part out, so a list
   * compiled without posts is never replayed once they are drawn again.
   */
  private static final CsmDisplayListCache HARDWARE_LISTS =
      new CsmDisplayListCache("guide_sign_hardware");

  /**
   * The sign's layout, worked out once per change of its data rather than every frame: the
   * auto-fit scale and the sizes that follow from it measure every string on the sign, several
   * times over. Held on the tile entity, which drops it wherever its data changes; the data
   * reference is checked as well, so a memo can never outlive the document it was measured on.
   * Also carries the legend's recorded texture run, which depends on the data alone.
   */
  static final class Memo {

    final GuideSignData data;
    final float contentScale;
    final float totalSignWidth;
    final float contentWidth;
    final float naturalHeight;
    final float totalSignHeight;
    byte[] legendKinds;

    private Memo(GuideSignData data, float contentScale, float totalSignWidth,
        float contentWidth, float naturalHeight, float totalSignHeight) {
      this.data = data;
      this.contentScale = contentScale;
      this.totalSignWidth = totalSignWidth;
      this.contentWidth = contentWidth;
      this.naturalHeight = naturalHeight;
      this.totalSignHeight = totalSignHeight;
    }
  }

  private static final int FULLBRIGHT = 240;

  // Cached per-frame lightmap split from the block's actual combined light, used so
  // text/shield/banner overlays respect day-night cycle and nearby light sources rather
  // than rendering at fullbright. Baked per-vertex via the BLOCK vertex format for shader
  // compatibility (shaders ignore OpenGlHelper.setLightmapTextureCoords global state).
  private int worldSkyLight;
  private int worldBlockLight;

  // The block's real light, kept aside because a lit sign forces worldSky/BlockLight to
  // fullbright for the face and legend. Structural metal that the fixtures do NOT wash --
  // posts, brackets, housings -- keeps this ambient light so a night scene still reads as
  // night around a glowing sign.
  private int ambientSkyLight;
  private int ambientBlockLight;

  // Whether this sign's lighting is energized for the frame being drawn. Resolved once per
  // render from the sign's light mode plus redstone / sky light, then used by both the
  // fullbright face pass and the luminaire lenses.
  private boolean lightOn;

  // Uniform content scale for the sign being rendered (1.0 unless auto-fit is on).
  // Set by computeContentScale before any layout math; every content metric (text,
  // shields, arrows, spacing, exit tab) multiplies by it, in COMPUTE AND RENDER BOTH.
  private float contentScale = 1.0f;

  private static final ResourceLocation WHITE_TEXTURE =
      new ResourceLocation("csm", "textures/blocks/white1px.png");

  @Override
  public void render(TileEntityDynamicGuideSign te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {
    if (te == null || te.getWorld() == null) {
      return;
    }

    GuideSignData data = te.getSignData();
    if (data == null) {
      return;
    }

    // A tile entity can outlive its block by a frame or more on a multiplayer client (the block
    // change arrives before the tile entity's removal), leaving air with no FACING to read.
    IBlockState blockState = te.getWorld().getBlockState(te.getPos());
    if (!blockState.getPropertyKeys().contains(BlockHorizontal.FACING)) {
      return;
    }

    int combinedLight = te.getWorld().getCombinedLight(te.getPos(), 0);
    worldSkyLight = (combinedLight >> 16) & 0xFFFF;
    worldBlockLight = combinedLight & 0xFFFF;
    ambientSkyLight = worldSkyLight;
    ambientBlockLight = worldBlockLight;
    lightOn = resolveLightOn(data, te);

    EnumFacing facing = blockState.getValue(BlockHorizontal.FACING);
    if (data.getPostType() == PostType.TRUSS) {
      // cached on the tile entity: up to 13 block reads, at most once a second
      trussTop = te.getTrussTop(facing);
      trussInset = te.getTrussInset();
    } else {
      trussTop = Float.NaN;
    }

    GlStateManager.pushMatrix();
    GlStateManager.translate(x, y, z);
    GlStateManager.translate(0.5, 0.0, 0.5);

    // The panel is modelled on the block's +Z side reading toward -Z, so an unrotated draw faces
    // NORTH. Assigning 0 degrees to SOUTH therefore rendered the north/south pair backwards --
    // a sign set to face south showed its blank back to a viewer standing south of it -- while
    // east and west, being a quarter turn either side, came out right and hid the error.
    float rotY = 0;
    switch (facing) {
      case NORTH:
        rotY = 0;
        break;
      case WEST:
        rotY = 90;
        break;
      case SOUTH:
        rotY = 180;
        break;
      case EAST:
        rotY = 270;
        break;
      default:
        break;
    }
    GlStateManager.rotate(rotY, 0, 1, 0);
    // A post-mounted sign turned toward a road's bearing: the heads' tilt, the same angle and
    // sense as AbstractBlockControllableSignalHead.getTiltedRotation, about the vertical line
    // through its posts (the block's middle across, the posts' middle in depth), so the panel
    // swings on its post and the block, hitbox and footprint stay put.
    float tiltDegrees = data.getEffectiveTilt().getDegrees();
    if (tiltDegrees != 0.0f) {
      float pivotZ = TILT_PIVOT_Z / 16.0f - 0.5f;
      GlStateManager.translate(0.0, 0.0, pivotZ);
      GlStateManager.rotate(tiltDegrees, 0, 1, 0);
      GlStateManager.translate(0.0, 0.0, -pivotZ);
    }
    GlStateManager.translate(-0.5, 0.0, -0.5);
    GlStateManager.scale(0.0625, 0.0625, 0.0625);
    // Mirror pixel-space X about the block center so +X in the layout math below is the
    // READER's right. Without this every position (element order, row alignment, exit tab
    // and post sides) renders mirrored: the local +X axis points to the reader's left on
    // the readable face. Consequence for overlays drawn inside this space: text and atlas
    // quads map u0 to their LEFT edge and advance toward +X, exactly as unmirrored 2D
    // drawing would (see GuideSignFontRenderer).
    GlStateManager.translate(16.0f, 0.0f, 0.0f);
    GlStateManager.scale(-1.0f, 1.0f, 1.0f);

    // x/y/z are camera-relative, so this is the squared camera distance. Past the
    // full-detail range, draw the cheap silhouette LOD.
    if (CsmRenderToggles.skipGuideSign) {
      GlStateManager.popMatrix();
      return;
    }
    boolean farLod = x * x + y * y + z * z > CsmPerformance.signDetailDistanceSq()
        || CsmRenderToggles.guideSignForceFarLod;
    Object cached = te.getRenderCache();
    Memo memo = cached instanceof Memo && ((Memo) cached).data == data
        ? (Memo) cached : null;
    if (memo == null) {
      memo = computeMemo(data);
      te.setRenderCache(memo);
    }
    renderSign(data, farLod, te.getPos(), te.isStateDirty(), combinedLight, memo);
    te.clearStateDirty();

    GlStateManager.popMatrix();
  }

  /**
   * Draws the sign flat for a GUI preview, fullbright, using the exact world render
   * path. The caller owns the matrix: sign pixel space is +X reader-right and +Y UP
   * (flip Y from GUI space), centered horizontally on x=8 with the sign's vertical
   * center at y=8; quads land at z ~14-16 plus small negative offsets.
   */
  public void renderForGui(GuideSignData data) {
    trussTop = Float.NaN;   // the preview has no world, so no truss behind it
    trussInset = 0.5f;
    worldSkyLight = FULLBRIGHT;
    worldBlockLight = FULLBRIGHT;
    ambientSkyLight = FULLBRIGHT;
    ambientBlockLight = FULLBRIGHT;
    // The preview has no world to read redstone or time of day from, so show the fixtures
    // energized whenever the sign is wired for light at all. That is what the player is
    // trying to see when they pick a lighting type.
    lightOn = data.hasLighting();
    renderSign(data, false, null, true, 0, computeMemo(data));
  }

  /** Measures a sign: exactly the layout renderSign used to work out at the top of every frame. */
  private Memo computeMemo(GuideSignData data) {
    contentScale = computeContentScale(data);
    List<GuideSignPanel> panels = data.getPanels();
    int borderWidth = data.getBorderWidth();
    // Width first: the APL band scales with lane pitch, so height depends on width.
    float totalSignWidth = computeTotalSignWidth(panels, data);
    float borderInsetForContent = borderWidth > 0 ? borderWidth * BORDER_INSET : 0;
    float contentWidth = totalSignWidth - 2 * (PANEL_PADDING_SIDE + borderInsetForContent);
    float naturalHeight = computeNaturalSignHeight(panels, data, contentWidth);
    float totalSignHeight = Math.max(Math.max(16.0f, data.getMinHeight()), naturalHeight);
    return new Memo(data, contentScale, totalSignWidth, contentWidth, naturalHeight,
        totalSignHeight);
  }

  /**
   * Whether the sign's lighting is energized right now.
   *
   * <p>NIGHT is a photocell: it reads the sky light actually reaching the sign, minus the
   * world's current skylight subtraction, so the lights come on at dusk, in a storm, and
   * inside a tunnel -- and stay off at noon in the open. A dimension with no sky (the
   * Nether) reads 0 and the lights simply stay on.</p>
   */
  private boolean resolveLightOn(GuideSignData data, TileEntityDynamicGuideSign te) {
    if (data.getLightType() == SignLightType.NONE) {
      return false;
    }
    SignLightMode mode = data.getLightMode();
    if (mode == SignLightMode.ON) {
      return true;
    }
    if (mode == SignLightMode.REDSTONE) {
      return te.isPowered();
    }
    if (mode == SignLightMode.NIGHT) {
      // calculateSkylightSubtracted, NOT getSkylightSubtracted: the cached field behind the
      // getter is written once in the WorldClient constructor and never updated again, so on
      // the client it forever reports the sky as it was when the player joined. The
      // calculating call derives it from the celestial angle and the weather every time.
      int skyLevel = te.getWorld().getLightFor(EnumSkyBlock.SKY, te.getPos())
          - te.getWorld().calculateSkylightSubtracted(1.0f);
      return skyLevel <= LIGHT_NIGHT_SKY_THRESHOLD;
    }
    return false;
  }

  /** {width, height} of the sign body in sign pixels, for preview fit math. */
  public float[] computeSignDimensions(GuideSignData data) {
    contentScale = computeContentScale(data);
    float width = computeTotalSignWidth(data.getPanels(), data);
    float borderInset =
        data.getBorderWidth() > 0 ? data.getBorderWidth() * BORDER_INSET : 0;
    float contentWidth = width - 2 * (PANEL_PADDING_SIDE + borderInset);
    float height = Math.max(Math.max(16.0f, data.getMinHeight()),
        computeNaturalSignHeight(data.getPanels(), data, contentWidth));
    return new float[]{width, height};
  }

  /**
   * The auto-fit content scale for this sign: 1.0 when auto-fit is off; otherwise the
   * factor that grows the content to fill whichever of min-width/min-height actually
   * exceeds the natural size (the smaller ratio when both do, so nothing overflows).
   * Paddings and gaps don't scale, so the result lands slightly under the target and
   * the min-height surplus centering absorbs the rest.
   */
  public float computeContentScale(GuideSignData data) {
    if (!data.isAutoFit()) {
      return 1.0f;
    }
    contentScale = 1.0f;
    List<GuideSignPanel> panels = data.getPanels();
    float naturalW = computeNaturalSignWidth(panels, data);
    float borderInset =
        data.getBorderWidth() > 0 ? data.getBorderWidth() * BORDER_INSET : 0;
    float naturalH = computeNaturalSignHeight(panels, data,
        naturalW - 2 * (PANEL_PADDING_SIDE + borderInset));
    float ws = data.getMinWidth() / Math.max(1.0f, naturalW);
    float hs = data.getMinHeight() / Math.max(1.0f, naturalH);
    float s = Float.MAX_VALUE;
    if (ws > 1.0f) {
      s = Math.min(s, ws);
    }
    if (hs > 1.0f) {
      s = Math.min(s, hs);
    }
    if (s == Float.MAX_VALUE) {
      return 1.0f;
    }
    return Math.min(8.0f, s);
  }

  private void renderSign(GuideSignData data, boolean farLod, BlockPos pos,
      boolean stateDirty, int combinedLight, Memo memo) {
    contentScale = memo.contentScale;
    // A lit sign reads at full brightness however dark the world is -- that is the whole
    // point of sign lighting, and it matches how a real lit guide sign looks at night.
    // Only the face and legend go fullbright; renderPost and renderSignLighting draw their
    // structural metal with the ambient light kept aside above.
    if (lightOn) {
      worldSkyLight = FULLBRIGHT;
      worldBlockLight = FULLBRIGHT;
    }
    GuideSignColor signColor = data.getSignColor();
    int borderWidth = data.getBorderWidth();
    CornerStyle cornerStyle = data.getCornerStyle();

    // Legend (border, dividers, default text) contrasts with the sign background:
    // white on green/blue/brown/black/purple/red, near-black on white/yellow/orange/
    // fluorescent yellow-green/coral (GuideSignColor.isLight).
    boolean lightSign = signColor.isLight();
    float legendR = lightSign ? 0.06f : 0.92f;
    float legendG = lightSign ? 0.06f : 0.92f;
    float legendB = lightSign ? 0.06f : 0.90f;
    int legendTextColor = lightSign ? LEGEND_DARK : LEGEND_WHITE;

    // Measured once per change of the sign's data (computeMemo), not per frame.
    float totalSignWidth = memo.totalSignWidth;
    float contentWidth = memo.contentWidth;
    float naturalHeight = memo.naturalHeight;
    float totalSignHeight = memo.totalSignHeight;
    // Extra height from the min-height floor centers the content vertically.
    float heightSurplus = totalSignHeight - naturalHeight;

    float signLeft = CX - totalSignWidth / 2.0f;
    float signTop = CY + totalSignHeight / 2.0f;
    float signBottom = CY - totalSignHeight / 2.0f;
    float faceZ = 16.0f - SIGN_DEPTH;

    GlStateManager.disableLighting();
    GL11.glDisable(GL11.GL_LIGHTING);
    GlStateManager.disableCull();
    GlStateManager.enableBlend();
    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    // Bind 1x1 white texture instead of disableTexture2D — shaders ignore disableTexture2D.
    Minecraft.getMinecraft().getTextureManager().bindTexture(WHITE_TEXTURE);
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);

    // The white pixel is already bound, just above and outside any list. A bind inside a display
    // list is dropped at compile time whenever TextureManager believes the texture is current, and
    // at replay time glCallList moves the real binding without GlStateManager noticing, leaving
    // its shadow state stale for everything drawn afterwards. See
    // TileEntityTrafficSignalHeadRenderer for the full account.
    //
    // The per-frame toggle covers every list this renderer keeps -- background, legend and
    // hardware -- so one switch compares the whole bake against the immediate path.
    boolean bakeable = pos != null && !CsmRenderToggles.guideSignBackgroundPerFrame;
    long backgroundKey = (combinedLight & 0xFFFFFFFFL) | (lightOn ? 1L << 32 : 0L);
    if (stateDirty && pos != null) {
      cleanupDisplayList(pos);
    }
    int backgroundList = bakeable
        ? BACKGROUND_LISTS.get(pos, backgroundKey)
        : CsmDisplayListCache.NO_LIST;
    if (backgroundList == CsmDisplayListCache.NO_LIST && bakeable) {
      backgroundList = BACKGROUND_LISTS.allocate(pos, backgroundKey);
      if (backgroundList != CsmDisplayListCache.NO_LIST) {
        GL11.glNewList(backgroundList, GL11.GL_COMPILE);
        renderSignBackground(signLeft, signBottom, totalSignWidth, totalSignHeight,
            faceZ, signColor, borderWidth, cornerStyle, legendR, legendG, legendB);
        GL11.glEndList();
      }
    }
    if (backgroundList == CsmDisplayListCache.NO_LIST) {
      renderSignBackground(signLeft, signBottom, totalSignWidth, totalSignHeight,
          faceZ, signColor, borderWidth, cornerStyle, legendR, legendG, legendB);
    } else {
      GL11.glCallList(backgroundList);
      // The list's vertices carry colour; a replay leaves GL's current colour at the last one
      // without GlStateManager knowing, where a direct draw would have reset it.
      GlStateManager.resetColor();
    }
    // The background sets polygon offset through raw GL and leaves it off at zero, so bring
    // GlStateManager's cache to the same: enable then disable forces the real glDisable whatever
    // the cache held, and a (0, 0) offset either matches the cache or is sent.
    GlStateManager.enablePolygonOffset();
    GlStateManager.disablePolygonOffset();
    GlStateManager.doPolygonOffset(0.0f, 0.0f);

    // Far LOD (64-128 blocks): just the body silhouette and posts. Legend detail is
    // unreadable at that distance and the font/atlas passes are the expensive part.
    if (!farLod) {
      // Replayed when the run compiled for this sign and light is resident; otherwise compiled
      // (in draw order, one list per texture change) and then replayed. Live when there is no
      // position, the per-frame toggle is on, or the driver refuses a list.
      if (!bakeable) {
        LEGEND_LISTS.beginLive();
        renderLegend(data, signLeft, signTop, signBottom, totalSignWidth, contentWidth,
            heightSurplus, faceZ, legendTextColor, legendR, legendG, legendB);
        LEGEND_LISTS.endLive();
      } else if (!LEGEND_LISTS.replay(pos, backgroundKey, memo.legendKinds)) {
        LEGEND_LISTS.beginRecording(pos, backgroundKey);
        renderLegend(data, signLeft, signTop, signBottom, totalSignWidth, contentWidth,
            heightSurplus, faceZ, legendTextColor, legendR, legendG, legendB);
        memo.legendKinds = LEGEND_LISTS.endRecording();
        if (!LEGEND_LISTS.replay(pos, backgroundKey, memo.legendKinds)) {
          LEGEND_LISTS.beginLive();
          renderLegend(data, signLeft, signTop, signBottom, totalSignWidth, contentWidth,
              heightSurplus, faceZ, legendTextColor, legendR, legendG, legendB);
          LEGEND_LISTS.endLive();
        }
      }
    }

    renderHardware(data, signLeft, signBottom, signTop, totalSignWidth, faceZ, borderWidth,
        pos, bakeable, backgroundKey);

    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
    GlStateManager.enableLighting();
    GL11.glEnable(GL11.GL_LIGHTING);
    GlStateManager.enableCull();
    GlStateManager.disableBlend();
  }

  /**
   * Posts and luminaires, after the legend as they always drew: from a per-position list when
   * {@code bakeable}, otherwise immediate. Honours the two measurement toggles that skip them.
   */
  private void renderHardware(GuideSignData data, float signLeft, float signBottom,
      float signTop, float totalSignWidth, float faceZ, int borderWidth, BlockPos pos,
      boolean bakeable, long backgroundKey) {
    boolean skipPost = CsmRenderToggles.skipGuideSignPost;
    boolean skipLighting = CsmRenderToggles.skipGuideSignLighting;
    if (skipPost && skipLighting) {
      return;
    }
    // Bits 0-31 the combined light, 32 lit, 33 and 34 the skip toggles.
    long hardwareKey = backgroundKey | (skipPost ? 1L << 33 : 0L) | (skipLighting ? 1L << 34 : 0L)
        | (Float.isNaN(trussTop) ? 0L : ((long) (trussTop * 2 + 256) & 0x3FFL) << 35)
        | ((long) (trussInset * 2) & 0xFL) << 45;
    // Bound outside the list, every frame (the legend pass leaves it bound; this is a no-op then).
    Minecraft.getMinecraft().getTextureManager().bindTexture(WHITE_TEXTURE);
    int hardwareList = bakeable
        ? HARDWARE_LISTS.get(pos, hardwareKey)
        : CsmDisplayListCache.NO_LIST;
    if (hardwareList == CsmDisplayListCache.NO_LIST && bakeable) {
      hardwareList = HARDWARE_LISTS.allocate(pos, hardwareKey);
      if (hardwareList != CsmDisplayListCache.NO_LIST) {
        GL11.glNewList(hardwareList, GL11.GL_COMPILE);
        renderHardwareGeometry(data, signLeft, signBottom, signTop, totalSignWidth, faceZ,
            borderWidth, skipPost, skipLighting);
        GL11.glEndList();
      }
    }
    if (hardwareList == CsmDisplayListCache.NO_LIST) {
      renderHardwareGeometry(data, signLeft, signBottom, signTop, totalSignWidth, faceZ,
          borderWidth, skipPost, skipLighting);
    } else {
      GL11.glCallList(hardwareList);
      GlStateManager.resetColor();
    }
  }

  private void renderHardwareGeometry(GuideSignData data, float signLeft, float signBottom,
      float signTop, float totalSignWidth, float faceZ, int borderWidth, boolean skipPost,
      boolean skipLighting) {
    if (!skipPost) {
      renderPost(data.getPostType(), signLeft, signBottom, signTop, totalSignWidth, faceZ);
    }
    if (!skipLighting) {
      renderSignLighting(data, signLeft, signBottom, signTop, totalSignWidth, faceZ,
          borderWidth);
    }
  }

  /**
   * Everything drawn over the sign's face, in its original order: exit tab, then each panel's
   * rows (yellow patches, text, shields, arrows, dividers), APL band and divider. Every draw
   * declares its texture through {@link #LEGEND_LISTS} and draws through it, so the same code runs
   * live or compiles.
   */
  private void renderLegend(GuideSignData data, float signLeft, float signTop,
      float signBottom, float totalSignWidth, float contentWidth, float heightSurplus,
      float faceZ, int legendTextColor, float legendR, float legendG, float legendB) {
    int borderWidth = data.getBorderWidth();
    CornerStyle cornerStyle = data.getCornerStyle();
    List<GuideSignPanel> panels = data.getPanels();
    float borderInset = borderWidth > 0 ? borderWidth * BORDER_INSET : 0;
    float contentLeft = signLeft + PANEL_PADDING_SIDE + borderInset;
    float contentRight = signLeft + totalSignWidth - PANEL_PADDING_SIDE - borderInset;

    float panelY = signTop - PANEL_PADDING_TOP - borderInset - heightSurplus / 2.0f;

    for (int pi = 0; pi < panels.size(); pi++) {
      GuideSignPanel panel = panels.get(pi);

      // Only the top panel's exit tab is rendered: the tab hangs above the sign's top
      // edge, and stacked lower panels have no free edge for one (they would all pile
      // up at the sign top and overlap).
      if (pi == 0 && panel.hasExitTab()) {
        renderExitTab(panel.getExitTab(), exitTabScale(panel), signLeft, signTop,
            totalSignWidth, faceZ, borderWidth, cornerStyle, legendR, legendG, legendB);
      }

      List<GuideSignRow> panelRows = panel.getRows();
      for (int ri = 0; ri < panelRows.size(); ri++) {
        GuideSignRow row = panelRows.get(ri);
        panelY -= row.getVerticalSpacing() * contentScale;

        float bannerExtra = rowBannerExtra(row);
        panelY -= bannerExtra;

        float rowHeight = computeRowHeight(row);
        float rowWidth = computeRowWidth(row, data);
        float rowX = computeRowX(row, contentLeft, contentRight, rowWidth);
        // A row with fill spaces spans the content: its leftover width is shared among them,
        // so it starts at the left whatever its alignment.
        float fillExtra = rowFillExtra(row, contentRight - contentLeft - rowWidth);
        if (fillExtra >= 0) {
          rowX = contentLeft;
        }

        if (row.isYellowPatch()) {
          // MUTCD "EXIT ONLY"-style patch: a yellow band across the sign behind this
          // row, with dark legend drawn over it. On real signs the patch bleeds to the
          // sign's bottom edge, so when this row is the sign's bottom-most content the
          // band extends to the border instead of stopping at the row.
          boolean bottomMost = pi == panels.size() - 1 && ri == panelRows.size() - 1
              && !panel.hasApl();
          float patchBottom = bottomMost
              ? signBottom + borderInset
              : panelY - rowHeight - ROW_SPACING / 2.0f;
          renderYellowPatch(signLeft, panelY, patchBottom, totalSignWidth, faceZ,
              borderInset);
        }
        renderRow(row, rowX, panelY, rowHeight, faceZ, legendTextColor,
            legendR, legendG, legendB, row.isYellowPatch(), Math.max(0, fillExtra));

        panelY -= rowHeight + ROW_SPACING;
      }
      // The loop above adds ROW_SPACING after the panel's last row too; give it back so
      // rendering stays in lockstep with computeTotalSignHeight (which only counts
      // spacing BETWEEN rows). Without this the content drifts lower with every panel.
      if (!panel.getRows().isEmpty()) {
        panelY += ROW_SPACING;
      }

      // Arrow-per-lane band, below the panel's rows. It spends exactly
      // ROW_SPACING + APL_HEIGHT, which computeTotalSignHeight adds back for any panel
      // with APL on — keep the two in lockstep.
      if (panel.hasApl()) {
        float aplS = aplScale(panel, contentWidth);
        panelY -= ROW_SPACING + APL_TOP_GAP * aplS;
        renderAplBand(panel, contentLeft, contentRight,
            signLeft + borderInset, signLeft + totalSignWidth - borderInset, panelY, faceZ,
            pi == panels.size() - 1 ? signBottom + borderInset : Float.NaN, aplS);
        panelY -= aplBandHeight(panel, contentWidth);
      }

      if (pi < panels.size() - 1) {
        panelY -= PANEL_GAP;
        renderPanelDivider(signLeft, panelY + PANEL_GAP / 2, totalSignWidth,
            faceZ, borderWidth, legendR, legendG, legendB);
      }
    }
  }

  private void renderSignBackground(float left, float bottom, float width, float height,
      float faceZ, GuideSignColor color, int borderWidth, CornerStyle cornerStyle,
      float legendR, float legendG, float legendB) {
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();

    float frontZ = faceZ + SIGN_DEPTH;

    // The three plates stack a tenth of a pixel or less apart, under the depth buffer's
    // resolution from about sixty blocks out, where the border and the back slab banded through
    // the face. So the plates behind the face are pushed back by polygon offset, in depth-buffer
    // units, which hold at any distance: the border one unit, the back slab three. The face is
    // not moved, so the legend drawn over it keeps its place. Units only, no slope factor: a
    // factor grows at glancing angles and would push the slab behind the plates it sleeves, and
    // three units is still less than the 1.2 px between the slab's back and the plates' at 128
    // blocks. Raw GL, since this is compiled into a display list; renderSign resyncs
    // GlStateManager after it.
    GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
    if (borderWidth > 0) {
      float bw = borderWidth * BORDER_INSET;
      List<RenderHelper.Box> border = new ArrayList<>();
      addRectBoxes(border, left - bw, bottom - bw, left + width + bw, bottom + height + bw,
          faceZ, faceZ + LIT_FACE_DEPTH, cornerStyle);

      GL11.glPolygonOffset(0.0f, BORDER_DEPTH_OFFSET);
      buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
      RenderHelper.addBoxesToBufferLit(border, buf, legendR, legendG, legendB, 1.0f, 0, 0, 0,
          worldSkyLight, worldBlockLight);
      tess.draw();
    }

    float inset = borderWidth > 0 ? borderWidth * BORDER_INSET : 0;
    List<RenderHelper.Box> face = new ArrayList<>();
    addRectBoxes(face, left + inset, bottom + inset, left + width - inset, bottom + height - inset,
        faceZ - 0.1f, faceZ + LIT_FACE_DEPTH - 0.1f, cornerStyle);

    GL11.glPolygonOffset(0.0f, 0.0f);
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    RenderHelper.addBoxesToBufferLit(face, buf,
        color.getRed(), color.getGreen(), color.getBlue(), 1.0f, 0, 0, 0,
        worldSkyLight, worldBlockLight);
    tess.draw();

    // Aluminum back: real guide signs are unpainted on the reverse, so the reverse of the
    // assembly is a gray slab rather than the legend color. It is drawn a hair OVERSIZE and
    // starting just behind the border plate's front, so it sleeves the painted plates (see
    // LIT_FACE_DEPTH): their side and rear faces sit inside it and only their front faces
    // show. That is what keeps a lit sign's fullbright on its face -- this slab always draws
    // at ambient light, so from behind, from the side, and along the top edge a lit sign is
    // as dark as the night around it.
    float bw = borderWidth > 0 ? borderWidth * BORDER_INSET : 0;
    List<RenderHelper.Box> back = new ArrayList<>();
    addRectBoxes(back, left - bw - BACK_SLEEVE_MARGIN, bottom - bw - BACK_SLEEVE_MARGIN,
        left + width + bw + BACK_SLEEVE_MARGIN, bottom + height + bw + BACK_SLEEVE_MARGIN,
        faceZ + BACK_SLEEVE_LIP, frontZ + 0.05f, cornerStyle);
    GL11.glPolygonOffset(0.0f, BACK_DEPTH_OFFSET);
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    RenderHelper.addBoxesToBufferLit(back, buf, 0.55f, 0.56f, 0.58f, 1.0f, 0, 0, 0,
        ambientSkyLight, ambientBlockLight);
    tess.draw();
    GL11.glPolygonOffset(0.0f, 0.0f);
    GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
  }

  // Voxel-style approximation of a rounded corner: split the rect into a horizontal
  // and vertical strip that overlap in the middle, leaving a CORNER_STEP square gap
  // at each of the 4 outer corners. Falls back to a single box if the rect is too
  // small for the notch or if the style is SHARP.
  private void addRectBoxes(List<RenderHelper.Box> boxes, float l, float b, float r, float t,
      float z1, float z2, CornerStyle style) {
    boolean canNotch = style == CornerStyle.ROUND
        && (r - l) > 2 * CORNER_STEP
        && (t - b) > 2 * CORNER_STEP;
    if (!canNotch) {
      boxes.add(new RenderHelper.Box(new float[]{l, b, z1}, new float[]{r, t, z2}));
      return;
    }
    float s = CORNER_STEP;
    boxes.add(new RenderHelper.Box(
        new float[]{l, b + s, z1}, new float[]{r, t - s, z2}));
    boxes.add(new RenderHelper.Box(
        new float[]{l + s, b, z1}, new float[]{r - s, t, z2}));
  }

  private float computeRowX(GuideSignRow row, float contentLeft, float contentRight,
      float rowWidth) {
    RowAlignment align = row.getAlignment();
    switch (align) {
      case LEFT:
        return contentLeft;
      case RIGHT:
        return contentRight - rowWidth;
      case CENTER:
      default:
        return (contentLeft + contentRight - rowWidth) / 2.0f;
    }
  }

  private void renderExitTab(ExitTabData tab, float scale, float signLeft, float signTop,
      float signWidth, float faceZ, int borderWidth, CornerStyle cornerStyle,
      float legendR, float legendG, float legendB) {
    String tabText = tab.getText();
    if (tabText == null || tabText.isEmpty()) {
      tabText = "EXIT";
    }

    // The tab scales with the panel's legend (exitTabScale), auto-fit included.
    float tabCap = EXIT_TAB_CAP_HEIGHT * scale;
    float tabTextW = GuideSignFontRenderer.getStringWidth(tabText, tabCap);
    float tabPad = (tab.isWide() ? EXIT_TAB_PADDING_WIDE : EXIT_TAB_PADDING) * scale;
    float tabWidth = tabTextW + tabPad * 2;
    // Toll exits get a purple TOLL segment prepended to the tab.
    float tollCap = EXIT_TAB_TOLL_CAP_HEIGHT * scale;
    float tollSegW = 0;
    float tollTextW = 0;
    if (tab.isToll()) {
      tollTextW = GuideSignFontRenderer.getStringWidth("TOLL", tollCap);
      tollSegW = tollTextW + EXIT_TAB_TOLL_PADDING * 2 * scale;
      tabWidth += tollSegW;
    }
    float tabHeight = EXIT_TAB_HEIGHT * scale;

    float tabX;
    switch (tab.getPosition()) {
      case ExitTabData.POS_LEFT:
        tabX = signLeft + PANEL_PADDING_SIDE;
        break;
      case ExitTabData.POS_CENTER:
        tabX = signLeft + signWidth / 2.0f - tabWidth / 2.0f;
        break;
      case ExitTabData.POS_RIGHT:
      default:
        tabX = signLeft + signWidth - PANEL_PADDING_SIDE - tabWidth;
        break;
    }

    float bw = borderWidth > 0 ? borderWidth * BORDER_INSET : 0;
    // Flush-mounted: the tab background starts at the sign border's outer edge, so its
    // own border band overlaps the sign's and the two read as one attached assembly
    // (no sliver of sky between tab and sign).
    float tabBottom = signTop + bw;
    float tabTop = tabBottom + tabHeight;

    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();

    float tabFaceZ = faceZ - 0.2f;
    float tabFrontZ = faceZ + SIGN_DEPTH - 0.2f;

    LEGEND_LISTS.use(DynamicSignLegendLists.WHITE);

    if (borderWidth > 0) {
      List<RenderHelper.Box> tabBorder = new ArrayList<>();
      addRectBoxes(tabBorder, tabX - bw, tabBottom - bw, tabX + tabWidth + bw, tabTop + bw,
          tabFaceZ + 0.1f, tabFaceZ + 0.1f + LIT_FACE_DEPTH, cornerStyle);
      buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
      RenderHelper.addBoxesToBufferLit(tabBorder, buf, legendR, legendG, legendB, 1.0f,
          0, 0, 0, worldSkyLight, worldBlockLight);
      LEGEND_LISTS.draw(tess);
    }

    GuideSignColor tabColor = tab.getGuideSignColor();
    List<RenderHelper.Box> tabBg = new ArrayList<>();
    addRectBoxes(tabBg, tabX, tabBottom, tabX + tabWidth, tabTop, tabFaceZ,
        tabFaceZ + LIT_FACE_DEPTH, cornerStyle);
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    RenderHelper.addBoxesToBufferLit(tabBg, buf,
        tabColor.getRed(), tabColor.getGreen(), tabColor.getBlue(), 1.0f, 0, 0, 0,
        worldSkyLight, worldBlockLight);
    LEGEND_LISTS.draw(tess);

    // Aluminum back for the tab, matching the sign body's unpainted reverse -- and, like
    // it, drawn oversize and sleeving the tab's painted plates so a lit tab shows its
    // fullbright on the face only.
    List<RenderHelper.Box> tabBack = new ArrayList<>();
    addRectBoxes(tabBack, tabX - bw - BACK_SLEEVE_MARGIN, tabBottom - bw - BACK_SLEEVE_MARGIN,
        tabX + tabWidth + bw + BACK_SLEEVE_MARGIN, tabTop + bw + BACK_SLEEVE_MARGIN,
        tabFaceZ + 0.1f + BACK_SLEEVE_LIP, tabFrontZ + 0.15f, cornerStyle);
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    // Ambient, like the sign body's back slab: the tab is lit on its face only.
    RenderHelper.addBoxesToBufferLit(tabBack, buf, 0.55f, 0.56f, 0.58f, 1.0f, 0, 0, 0,
        ambientSkyLight, ambientBlockLight);
    LEGEND_LISTS.draw(tess);

    if (tollSegW > 0) {
      // Thin purple plate over the left end of the tab face, with white TOLL text.
      GuideSignColor purple = GuideSignColor.PURPLE;
      List<RenderHelper.Box> tollSeg = new ArrayList<>();
      tollSeg.add(new RenderHelper.Box(
          new float[]{tabX, tabBottom, tabFaceZ - 0.05f},
          new float[]{tabX + tollSegW, tabTop, tabFaceZ - 0.02f}));
      buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
      RenderHelper.addBoxesToBufferLit(tollSeg, buf,
          purple.getRed(), purple.getGreen(), purple.getBlue(), 1.0f, 0, 0, 0,
          worldSkyLight, worldBlockLight);
      LEGEND_LISTS.draw(tess);

      LEGEND_LISTS.text("TOLL",
          tabX + tollSegW / 2.0f - tollTextW / 2.0f, tabBottom + tabHeight / 2.0f,
          tabFaceZ - 0.1f, tollCap, LEGEND_WHITE,
          worldSkyLight, worldBlockLight);
    }

    float textCenterX = tabX + tollSegW + (tabWidth - tollSegW) / 2.0f;
    float textCenterY = tabBottom + tabHeight / 2.0f;
    int tabTextColor = tabColor.isLight() ? LEGEND_DARK : LEGEND_WHITE;
    LEGEND_LISTS.text(tabText, textCenterX - tabTextW / 2.0f, textCenterY,
        tabFaceZ - 0.1f, tabCap, tabTextColor, worldSkyLight, worldBlockLight);
  }

  private void renderRow(GuideSignRow row, float startX, float topY, float rowHeight,
      float faceZ, int legendTextColor, float legendR, float legendG, float legendB,
      boolean onYellowPatch, float fillExtra) {
    float curX = startX;

    // On a yellow patch the legend flips dark regardless of the sign color, and arrows
    // (white in the atlas) are tinted near-black.
    int textColor = onYellowPatch ? LEGEND_DARK : legendTextColor;
    float barR = onYellowPatch ? 0.08f : legendR;
    float barG = onYellowPatch ? 0.08f : legendG;
    float barB = onYellowPatch ? 0.08f : legendB;
    float arrowTint = onYellowPatch ? 0.08f : 1.0f;

    // Lightmap is baked per-vertex; sub-element renderers use worldSkyLight / worldBlockLight.
    for (GuideSignElement elem : row.getElements()) {
      switch (elem.getType()) {
        case GuideSignElement.TYPE_TEXT:
          renderTextElement(elem, curX, topY, rowHeight, faceZ, textColor);
          curX += getTextWidth(elem) + ELEMENT_SPACING * contentScale;
          break;
        case GuideSignElement.TYPE_SHIELD:
          renderShieldElement(elem, curX, topY, rowHeight, faceZ, textColor);
          curX += getShieldWidth(elem) + ELEMENT_SPACING * contentScale;
          break;
        case GuideSignElement.TYPE_ARROW:
          renderArrowElement(elem, curX, topY, rowHeight, faceZ, arrowTint);
          curX += ARROW_SIZE * elem.getTextScale() * contentScale
              + ELEMENT_SPACING * contentScale;
          break;
        case GuideSignElement.TYPE_DIVIDER:
          renderDividerElement(curX, topY, rowHeight, faceZ, barR, barG, barB);
          curX += (DIVIDER_ELEMENT_WIDTH + ELEMENT_SPACING) * contentScale;
          break;
        case GuideSignElement.TYPE_SPACING:
          curX += elem.getSpacingWidth() * contentScale + (elem.isFill() ? fillExtra : 0);
          break;
        case GuideSignElement.TYPE_SYMBOL:
          renderSymbolElement(elem, curX, topY, rowHeight, faceZ, arrowTint);
          curX += getSymbolWidth(elem) + ELEMENT_SPACING * contentScale;
          break;
      }
    }
  }

  /**
   * The width each of a row's fill spaces takes beyond its own, given the room the row leaves
   * in the content ({@code slack}, which may be negative on a sign narrower than the row); -1 for
   * a row with no fill space, which keeps its alignment.
   *
   * <p>{@code computeRowWidth} puts an {@code ELEMENT_SPACING} gap before every element after
   * the first, but {@code renderRow} advances a space by its width alone: each space that is not
   * the row's last is measured one gap wider than it draws. That is given back to the fills here,
   * or a fill row would stop a gap short of the right edge.
   */
  private float rowFillExtra(GuideSignRow row, float slack) {
    List<GuideSignElement> elems = row.getElements();
    int fills = 0;
    int innerSpaces = 0;
    for (int i = 0; i < elems.size(); i++) {
      GuideSignElement elem = elems.get(i);
      if (elem.isFill()) {
        fills++;
      }
      if (elem.getType() == GuideSignElement.TYPE_SPACING && i < elems.size() - 1) {
        innerSpaces++;
      }
    }
    if (fills == 0) {
      return -1;
    }
    return Math.max(0, slack + innerSpaces * ELEMENT_SPACING * contentScale) / fills;
  }

  private void renderYellowPatch(float signLeft, float topY, float patchBottom,
      float signWidth, float faceZ, float borderInset) {
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    List<RenderHelper.Box> band = new ArrayList<>();
    // Full sign width inside the border; the caller decides the bottom edge (row band,
    // or the sign's bottom border for a bottom-most patch row).
    float pad = ROW_SPACING / 2.0f;
    band.add(new RenderHelper.Box(
        new float[]{signLeft + borderInset, patchBottom, faceZ - 0.15f},
        new float[]{signLeft + signWidth - borderInset, topY + pad, faceZ - 0.05f}));
    GuideSignColor y = GuideSignColor.YELLOW;
    LEGEND_LISTS.use(DynamicSignLegendLists.WHITE);
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    RenderHelper.addBoxesToBufferLit(band, buf, y.getRed(), y.getGreen(), y.getBlue(), 1.0f,
        0, 0, 0, worldSkyLight, worldBlockLight);
    LEGEND_LISTS.draw(tess);
  }

  /**
   * MUTCD arrow-per-lane band: one upward arrow per lane, evenly pitched across the
   * sign's content width, with the panel's rightmost {@code aplExitLanes} lanes sitting
   * on an EXIT ONLY yellow patch and drawn in dark legend. The band's top edge is
   * {@code topY} and it is {@code APL_HEIGHT} tall.
   */
  private void renderAplBand(GuideSignPanel panel, float contentLeft, float contentRight,
      float edgeLeft, float edgeRight, float topY, float faceZ, float bottomEdgeOverride,
      float s) {
    int lanes = panel.getAplLanes();
    if (lanes <= 0) {
      return;
    }
    int exitLanes = Math.max(0, Math.min(lanes, panel.getAplExitLanes()));
    float pitch = (contentRight - contentLeft) / lanes;
    float bandHeight = APL_HEIGHT * s;
    float bandBottom = topY - bandHeight;
    // Exit lanes occupy one contiguous end of the band: the right by default, or the
    // left when the panel says so. The patch bleeds past the content padding to the
    // sign's inner border edge on its exit side, like a real sign.
    boolean exitLeft = panel.isAplExitLeft();
    int firstExitLane = exitLeft ? 0 : lanes - exitLanes;
    int lastExitLane = exitLeft ? exitLanes - 1 : lanes - 1;
    float patchLeft = exitLeft ? edgeLeft : contentLeft + firstExitLane * pitch;
    float patchRight = exitLeft ? contentLeft + exitLanes * pitch : edgeRight;

    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();

    if (exitLanes > 0) {
      // Behind the arrows (less negative Z), like the row-level yellow patch. On the
      // last panel the patch bleeds to the sign's bottom border like a real sign
      // (bottomEdgeOverride, NaN when this is not the bottom-most band).
      float patchBottom = Float.isNaN(bottomEdgeOverride) ? bandBottom : bottomEdgeOverride;
      List<RenderHelper.Box> patch = new ArrayList<>();
      patch.add(new RenderHelper.Box(
          new float[]{patchLeft, patchBottom, faceZ - 0.15f},
          new float[]{patchRight, topY, faceZ - 0.05f}));
      GuideSignColor yellow = GuideSignColor.YELLOW;
      LEGEND_LISTS.use(DynamicSignLegendLists.WHITE);
      buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
      RenderHelper.addBoxesToBufferLit(patch, buf, yellow.getRed(), yellow.getGreen(),
          yellow.getBlue(), 1.0f, 0, 0, 0, worldSkyLight, worldBlockLight);
      LEGEND_LISTS.draw(tess);
    }

    // Through lanes and exit lanes can use different arrow glyphs (both default UP).
    float[] uvThrough = GuideSignAtlas.getArrowUV(panel.getAplArrowType());
    float[] uvExit = GuideSignAtlas.getArrowUV(panel.getAplExitArrowType());
    float halfW = APL_ARROW_WIDTH * s / 2.0f;
    // Exit arrows occupy only the zone above the reserved legend strip; through arrows
    // (which have no legend below them) center on the FULL band height, so their
    // middles line up with the exit section's overall middle.
    float arrowZone = exitLanes > 0 ? bandHeight - APL_TEXT_ZONE * s : bandHeight;
    float halfH = (arrowZone - 1.5f * s) / 2.0f;
    float exitCenterY = topY - arrowZone / 2.0f;
    float throughCenterY = topY - bandHeight / 2.0f;
    float qZ = faceZ - 0.3f;

    LEGEND_LISTS.use(DynamicSignLegendLists.ATLAS);
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    for (int lane = 0; lane < lanes; lane++) {
      float centerX = contentLeft + (lane + 0.5f) * pitch;
      // The atlas arrow is white; exit-only lanes tint it near-black over the patch.
      boolean isExit = exitLanes > 0 && lane >= firstExitLane && lane <= lastExitLane;
      float tint = isExit ? 0.08f : 1.0f;
      float[] uv = isExit ? uvExit : uvThrough;
      float centerY = isExit ? exitCenterY : throughCenterY;
      // u0 on the left edge: the enclosing transform already un-mirrors pixel space.
      atlasVertex(buf, centerX + halfW, centerY + halfH, qZ, uv[2], uv[1], tint);
      atlasVertex(buf, centerX - halfW, centerY + halfH, qZ, uv[0], uv[1], tint);
      atlasVertex(buf, centerX - halfW, centerY - halfH, qZ, uv[0], uv[3], tint);
      atlasVertex(buf, centerX + halfW, centerY - halfH, qZ, uv[2], uv[3], tint);
    }
    LEGEND_LISTS.draw(tess);

    float patchWidth = patchRight - patchLeft;
    if (exitLanes > 0 && patchWidth >= APL_EXIT_TEXT_MIN_WIDTH) {
      // Shrink to fit so the legend never spills past the patch it labels.
      float capPx = APL_EXIT_TEXT_CAP_HEIGHT * s;
      float w = GuideSignFontRenderer.getStringWidth(APL_EXIT_TEXT, capPx);
      float avail = patchWidth - 2.0f;
      if (w > avail) {
        capPx *= avail / w;
        w = avail;
      }
      // Centered in the reserved bottom strip, clear of the arrow tails above it.
      LEGEND_LISTS.text(APL_EXIT_TEXT,
          patchLeft + patchWidth / 2.0f - w / 2.0f, bandBottom + APL_TEXT_ZONE * s / 2.0f,
          faceZ - 0.4f, capPx, LEGEND_DARK, worldSkyLight, worldBlockLight);
    }
  }

  private void renderTextElement(GuideSignElement elem,
      float x, float topY, float rowHeight, float faceZ, int color) {
    String text = elem.getText();
    if (text == null || text.isEmpty()) {
      return;
    }

    float capPx = TEXT_CAP_HEIGHT * elem.getTextScale() * contentScale;
    float centerY = topY - rowHeight / 2.0f;

    LEGEND_LISTS.text(text, x, centerY, faceZ - 0.2f, capPx, color,
        worldSkyLight, worldBlockLight);
  }

  private void renderDividerElement(float x, float topY, float rowHeight, float faceZ,
      float legendR, float legendG, float legendB) {
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    List<RenderHelper.Box> bar = new ArrayList<>();
    bar.add(new RenderHelper.Box(
        new float[]{x, topY - rowHeight, faceZ - 0.2f},
        new float[]{x + DIVIDER_ELEMENT_WIDTH * contentScale, topY, faceZ - 0.1f}));
    LEGEND_LISTS.use(DynamicSignLegendLists.WHITE);
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    RenderHelper.addBoxesToBufferLit(bar, buf, legendR, legendG, legendB, 1.0f, 0, 0, 0,
        worldSkyLight, worldBlockLight);
    LEGEND_LISTS.draw(tess);
  }

  private void renderShieldElement(GuideSignElement elem,
      float x, float topY, float rowHeight, float faceZ, int legendTextColor) {
    GuideSignShieldType shieldType = elem.getGuideSignShieldType();
    // 3+ digit routes on types with a wide variant use the wide atlas cell, drawn at
    // its true aspect (the atlas stores it stretched into a square cell).
    boolean wide = shieldType.usesWideVariant(elem.getRouteNumber());
    float[] uv = wide ? GuideSignAtlas.getShieldWideUV(shieldType)
        : GuideSignAtlas.getShieldUV(shieldType);
    // The element's scale (times the sign's auto-fit scale) sizes the whole shield,
    // so gigantic signs can carry proportionally large markers.
    float sSize = SHIELD_SIZE * elem.getTextScale() * contentScale;
    float shieldW = wide ? sSize * shieldType.getWideAspect() : sSize;

    // The cell may be wider than the shield: an ABOVE banner wider than the shield
    // centers both in the cell; a LEFT/RIGHT banner sits beside the shield.
    BannerPosition bannerPos = elem.getBannerPosition();
    String bannerText = elem.getGuideSignBannerType().getBannerText();
    boolean besideBanner = !bannerText.isEmpty() && bannerPos != BannerPosition.ABOVE;
    float cellWidth = getShieldWidth(elem);
    float shieldCenterX;
    if (!besideBanner) {
      shieldCenterX = x + cellWidth / 2.0f;
    } else if (bannerPos == BannerPosition.LEFT) {
      // Banner occupies the left of the cell, shield the right.
      shieldCenterX = x + cellWidth - shieldW / 2.0f;
    } else {
      shieldCenterX = x + shieldW / 2.0f;
    }
    float shieldCenterY = topY - rowHeight / 2.0f;
    float halfSize = sSize / 2.0f;
    float halfW = shieldW / 2.0f;

    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();

    if (elem.hasShieldBack()) {
      // White backing plate behind the shield graphic (between the sign face at
      // faceZ - 0.1 and the shield quad at faceZ - 0.3).
      float mx = halfW + SHIELD_BACK_MARGIN;
      float my = halfSize + SHIELD_BACK_MARGIN;
      List<RenderHelper.Box> back = new ArrayList<>();
      addRectBoxes(back, shieldCenterX - mx, shieldCenterY - my, shieldCenterX + mx,
          shieldCenterY + my, faceZ - 0.25f, faceZ - 0.2f, CornerStyle.ROUND);
      LEGEND_LISTS.use(DynamicSignLegendLists.WHITE);
      buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
      RenderHelper.addBoxesToBufferLit(back, buf, 0.95f, 0.95f, 0.93f, 1.0f, 0, 0, 0,
          worldSkyLight, worldBlockLight);
      LEGEND_LISTS.draw(tess);
    }

    LEGEND_LISTS.use(DynamicSignLegendLists.ATLAS);
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);

    float qLeft = shieldCenterX - halfW;
    float qRight = shieldCenterX + halfW;
    float qTop = shieldCenterY + halfSize;
    float qBottom = shieldCenterY - halfSize;
    float qZ = faceZ - 0.3f;

    // u0 on the left edge: the enclosing transform already un-mirrors pixel space.
    atlasVertex(buf, qRight, qTop, qZ, uv[2], uv[1]);
    atlasVertex(buf, qLeft, qTop, qZ, uv[0], uv[1]);
    atlasVertex(buf, qLeft, qBottom, qZ, uv[0], uv[3]);
    atlasVertex(buf, qRight, qBottom, qZ, uv[2], uv[3]);

    LEGEND_LISTS.draw(tess);

    String routeNum = elem.getRouteNumber();
    if (routeNum != null && !routeNum.isEmpty()) {
      // Shrink to fit: long route numbers scale down so they stay inside the
      // shield's legend area instead of spilling over its edges.
      float capPx = sSize * shieldType.getRouteTextCapFraction();
      float avail = shieldW * shieldType.getRouteTextMaxFraction();
      float w = GuideSignFontRenderer.getStringWidth(routeNum, capPx);
      if (w > avail) {
        capPx *= avail / w;
        w = avail;
      }
      // Centred where the marker leaves room for it (above TEXAS, below Colorado's flag). The
      // offset is measured top-down in the atlas cell, and pixel space here runs upwards.
      float textCenterX = shieldCenterX + (shieldType.getRouteTextCenterX() - 0.5f) * shieldW;
      float textCenterY = shieldCenterY - (shieldType.getRouteTextCenterY() - 0.5f) * sSize;
      LEGEND_LISTS.text(routeNum, textCenterX - w / 2.0f, textCenterY,
          faceZ - 0.4f, capPx, shieldType.getRouteTextColor(),
          worldSkyLight, worldBlockLight);
    }

    if (!bannerText.isEmpty()) {
      float capPx = sSize * BANNER_CAP_FRACTION;
      float w = GuideSignFontRenderer.getStringWidth(bannerText, capPx);
      float bannerLeftX;
      float bannerY;
      if (!besideBanner) {
        // Centered in the row's reserved banner zone, which sits ABOVE the row's
        // content band and scales with the element (see rowBannerExtra).
        bannerLeftX = shieldCenterX - w / 2.0f;
        bannerY = topY + BANNER_AREA_HEIGHT * elem.getTextScale() * contentScale / 2.0f;
      } else if (bannerPos == BannerPosition.LEFT) {
        bannerLeftX = x;
        bannerY = shieldCenterY;
      } else {
        bannerLeftX = shieldCenterX + halfW + ELEMENT_SPACING;
        bannerY = shieldCenterY;
      }
      LEGEND_LISTS.text(bannerText, bannerLeftX, bannerY,
          faceZ - 0.4f, capPx, legendTextColor, worldSkyLight, worldBlockLight);
    }
  }

  private void renderArrowElement(GuideSignElement elem, float x, float topY,
      float rowHeight, float faceZ, float tint) {
    GuideSignArrowType arrowType = elem.getGuideSignArrowType();
    float[] uv = GuideSignAtlas.getArrowUV(arrowType);

    float aSize = ARROW_SIZE * elem.getTextScale() * contentScale;
    float centerX = x + aSize / 2.0f;
    float centerY = topY - rowHeight / 2.0f;
    float halfSize = aSize / 2.0f;

    LEGEND_LISTS.use(DynamicSignLegendLists.ATLAS);

    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);

    float qZ = faceZ - 0.3f;
    // u0 on the left edge: the enclosing transform already un-mirrors pixel space.
    // The atlas arrow is white; the tint turns it dark on yellow-patch rows.
    atlasVertex(buf, centerX + halfSize, centerY + halfSize, qZ, uv[2], uv[1], tint);
    atlasVertex(buf, centerX - halfSize, centerY + halfSize, qZ, uv[0], uv[1], tint);
    atlasVertex(buf, centerX - halfSize, centerY - halfSize, qZ, uv[0], uv[3], tint);
    atlasVertex(buf, centerX + halfSize, centerY - halfSize, qZ, uv[2], uv[3], tint);

    LEGEND_LISTS.draw(tess);
  }

  // A legend symbol: its atlas cell holds it stretched square, so the quad is drawn at the
  // symbol's own aspect, inset by its clear space. White in the atlas and tinted like an arrow.
  private void renderSymbolElement(GuideSignElement elem, float x, float topY,
      float rowHeight, float faceZ, float tint) {
    GuideSignSymbolType symbol = elem.getGuideSignSymbolType();
    float[] uv = GuideSignAtlas.getSymbolUV(symbol);
    float s = elem.getTextScale() * contentScale;
    float h = SYMBOL_SIZE * s;
    float w = h * symbol.getAspect();
    float left = x + SYMBOL_MARGIN * s;
    float centerY = topY - rowHeight / 2.0f;

    LEGEND_LISTS.use(DynamicSignLegendLists.ATLAS);
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    float qZ = faceZ - 0.3f;
    atlasVertex(buf, left + w, centerY + h / 2, qZ, uv[2], uv[1], tint);
    atlasVertex(buf, left, centerY + h / 2, qZ, uv[0], uv[1], tint);
    atlasVertex(buf, left, centerY - h / 2, qZ, uv[0], uv[3], tint);
    atlasVertex(buf, left + w, centerY - h / 2, qZ, uv[2], uv[3], tint);
    LEGEND_LISTS.draw(tess);
  }

  private float getSymbolWidth(GuideSignElement elem) {
    float s = elem.getTextScale() * contentScale;
    return (SYMBOL_SIZE * elem.getGuideSignSymbolType().getAspect() + 2 * SYMBOL_MARGIN) * s;
  }

  private void atlasVertex(BufferBuilder buf, float x, float y, float z, float u, float v) {
    atlasVertex(buf, x, y, z, u, v, 1.0f);
  }

  private void atlasVertex(BufferBuilder buf, float x, float y, float z, float u, float v,
      float tint) {
    buf.pos(x, y, z).color(tint, tint, tint, 1.0f).tex(u, v)
        .lightmap(worldSkyLight, worldBlockLight).endVertex();
  }

  private void renderPanelDivider(float signLeft, float y, float signWidth,
      float faceZ, int borderWidth, float legendR, float legendG, float legendB) {
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    List<RenderHelper.Box> divider = new ArrayList<>();
    float borderInset = borderWidth > 0 ? borderWidth * BORDER_INSET : 0;
    float inset = PANEL_PADDING_SIDE + borderInset;
    float half = PANEL_DIVIDER_THICKNESS / 2.0f;
    divider.add(new RenderHelper.Box(
        new float[]{signLeft + inset, y - half, faceZ - 0.25f},
        new float[]{signLeft + signWidth - inset, y + half, faceZ - 0.05f}));
    LEGEND_LISTS.use(DynamicSignLegendLists.WHITE);
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    RenderHelper.addBoxesToBufferLit(divider, buf, legendR, legendG, legendB, 1.0f, 0, 0, 0,
        worldSkyLight, worldBlockLight);
    LEGEND_LISTS.draw(tess);
  }

  private void renderPost(PostType postType, float signLeft, float signBottom,
      float signTop, float signWidth, float faceZ) {
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();

    float postBottom = signBottom - 48.0f;
    // Posts run up behind the panel like a real sign's; overlap the sign vertically so
    // there is no gap under the border, but sit entirely BEHIND the assembly in depth
    // (past the aluminum back slab at frontZ + 0.05) so nothing z-fights.
    float postTop = signBottom + 2.0f;
    float postFrontZ = faceZ + SIGN_DEPTH + 0.1f;
    float postBackZ = postFrontZ + POST_DEPTH;

    List<RenderHelper.Box> posts = new ArrayList<>();

    switch (postType) {
      case OVERHEAD:
        break;
      case LEFT:
        posts.add(new RenderHelper.Box(
            new float[]{signLeft + 2.0f, postBottom, postFrontZ},
            new float[]{signLeft + 2.0f + POST_WIDTH, postTop, postBackZ}));
        break;
      case RIGHT:
        float rX = signLeft + signWidth - 2.0f - POST_WIDTH;
        posts.add(new RenderHelper.Box(
            new float[]{rX, postBottom, postFrontZ},
            new float[]{rX + POST_WIDTH, postTop, postBackZ}));
        break;
      case CENTER:
        float cX = signLeft + signWidth / 2.0f - POST_WIDTH / 2.0f;
        posts.add(new RenderHelper.Box(
            new float[]{cX, postBottom, postFrontZ},
            new float[]{cX + POST_WIDTH, postTop, postBackZ}));
        break;
      case TRUSS:
        // Hanger brackets on the back of the sign, up to the truss (or the sign's top with no
        // truss found), each with a clamp over the truss's front chord.
        float top = Float.isNaN(trussTop) ? signTop - 1.0f : trussTop;
        int count = Math.max(2, 1 + Math.round(signWidth / 64.0f));
        float inset = Math.min(6.0f, signWidth / 4.0f);
        for (int i = 0; i < count; i++) {
          float hx = signLeft + inset + (signWidth - 2 * inset) * i / (count - 1)
              - HANGER_WIDTH / 2.0f;
          float hTop = Math.max(top, signTop);
          posts.add(new RenderHelper.Box(
              new float[]{hx, signBottom + 1.0f, postFrontZ},
              new float[]{hx + HANGER_WIDTH, hTop, postFrontZ + HANGER_DEPTH}));
          if (!Float.isNaN(trussTop)) {
            posts.add(new RenderHelper.Box(
                new float[]{hx - 0.5f, hTop - 1.5f, postFrontZ},
                new float[]{hx + HANGER_WIDTH + 0.5f, hTop,
                    16.0f + trussInset + 1.7f}));
          }
        }
        break;
      case RURAL:
        float r1 = signLeft + signWidth * 0.25f - POST_WIDTH / 2.0f;
        float r2 = signLeft + signWidth * 0.75f - POST_WIDTH / 2.0f;
        posts.add(new RenderHelper.Box(
            new float[]{r1, postBottom, postFrontZ},
            new float[]{r1 + POST_WIDTH, postTop, postBackZ}));
        posts.add(new RenderHelper.Box(
            new float[]{r2, postBottom, postFrontZ},
            new float[]{r2 + POST_WIDTH, postTop, postBackZ}));
        break;
    }

    if (!posts.isEmpty()) {
      // Ambient, not worldSkyLight: a lit sign forces the face fullbright, but its posts
      // are still standing in the dark.
      buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
      RenderHelper.addBoxesToBufferLit(posts, buf, 0.45f, 0.45f, 0.47f, 1.0f, 0, 0, 0,
          ambientSkyLight, ambientBlockLight);
      tess.draw();
    }
  }

  /**
   * Draws the sign's luminaires: a stand-off rail in front of the sign carrying evenly
   * spaced housings, below the sign for {@link SignLightType#BOTTOM} and above it for
   * {@link SignLightType#TOP}. {@link SignLightType#INTERNAL} and {@link SignLightType#NONE}
   * draw nothing here -- internal illumination is entirely the fullbright face in
   * {@link #renderSign}.
   *
   * <p>The bracketry is drawn at ambient light so it stays dark at night; only the lens
   * quad on each housing goes fullbright, and only while {@link #lightOn}.</p>
   */
  private void renderSignLighting(GuideSignData data, float signLeft, float signBottom,
      float signTop, float signWidth, float faceZ, int borderWidth) {
    SignLightType type = data.getLightType();
    if (!type.hasFixtures()) {
      return;
    }

    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();

    boolean below = type == SignLightType.BOTTOM;
    float bw = borderWidth > 0 ? borderWidth * BORDER_INSET : 0;
    // Where the bracketry leaves the sign, just outside the border on the relevant edge.
    float edgeY = below ? signBottom - bw : signTop + bw;
    // Rail centerline, standing off the edge far enough that the housings clear the border.
    float railY = below ? edgeY - 2.6f : edgeY + 2.6f;
    // Front of the sign is DECREASING Z (see the mirror note in render()).
    float railFrontZ = faceZ - LIGHT_ARM_REACH;
    float railBackZ = railFrontZ + LIGHT_RAIL_THICKNESS;

    int fixtures = fixtureCount(signWidth);

    List<RenderHelper.Box> metal = new ArrayList<>();

    // Continuous rail spanning the sign, inset slightly from the corners.
    float railLeft = signLeft + 1.0f;
    float railRight = signLeft + signWidth - 1.0f;
    metal.add(new RenderHelper.Box(
        new float[]{railLeft, railY - LIGHT_RAIL_THICKNESS / 2.0f, railFrontZ},
        new float[]{railRight, railY + LIGHT_RAIL_THICKNESS / 2.0f, railBackZ}));

    // One arm per fixture, running from the sign face out to the rail.
    for (int i = 0; i < fixtures; i++) {
      float cx = fixtureCenterX(signLeft, signWidth, fixtures, i);
      // Every member here overlaps its neighbor rather than butting flush against it:
      // coplanar faces z-fight, and the sign already learned that lesson with its posts.
      metal.add(new RenderHelper.Box(
          new float[]{cx - LIGHT_ARM_THICKNESS / 2.0f, railY - LIGHT_ARM_THICKNESS / 2.0f,
              railFrontZ + JOINT_OVERLAP},
          new float[]{cx + LIGHT_ARM_THICKNESS / 2.0f, railY + LIGHT_ARM_THICKNESS / 2.0f,
              faceZ + SIGN_DEPTH}));
      // Short drop/riser tying the arm back to the sign edge so it does not float. Its
      // inboard end runs a little way INTO the sign body, where it is hidden.
      metal.add(new RenderHelper.Box(
          new float[]{cx - LIGHT_ARM_THICKNESS / 2.0f,
              below ? railY : edgeY - JOINT_OVERLAP,
              faceZ + SIGN_DEPTH - LIGHT_ARM_THICKNESS},
          new float[]{cx + LIGHT_ARM_THICKNESS / 2.0f,
              below ? edgeY + JOINT_OVERLAP : railY,
              faceZ + SIGN_DEPTH}));
    }

    // Housings: bodies sit on the rail (BOTTOM) or hang from it (TOP), aimed at the face.
    float housingNear = below
        ? railY + LIGHT_RAIL_THICKNESS / 2.0f - JOINT_OVERLAP
        : railY - LIGHT_RAIL_THICKNESS / 2.0f + JOINT_OVERLAP - LIGHT_HOUSING_HEIGHT;
    float housingFar = housingNear + LIGHT_HOUSING_HEIGHT;
    float housingFrontZ = railFrontZ - (LIGHT_HOUSING_DEPTH - LIGHT_RAIL_THICKNESS) / 2.0f;
    float housingBackZ = housingFrontZ + LIGHT_HOUSING_DEPTH;

    List<RenderHelper.Box> housings = new ArrayList<>();
    for (int i = 0; i < fixtures; i++) {
      float cx = fixtureCenterX(signLeft, signWidth, fixtures, i);
      housings.add(new RenderHelper.Box(
          new float[]{cx - LIGHT_HOUSING_WIDTH / 2.0f, housingNear, housingFrontZ},
          new float[]{cx + LIGHT_HOUSING_WIDTH / 2.0f, housingFar, housingBackZ}));
    }

    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    RenderHelper.addBoxesToBufferLit(metal, buf, 0.42f, 0.42f, 0.44f, 1.0f, 0, 0, 0,
        ambientSkyLight, ambientBlockLight);
    tess.draw();

    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    RenderHelper.addBoxesToBufferLit(housings, buf, 0.26f, 0.26f, 0.28f, 1.0f, 0, 0, 0,
        ambientSkyLight, ambientBlockLight);
    tess.draw();

    // Lens: a thin slab on the face of the housing that points at the sign -- the top of a
    // bottom-mounted fixture, the underside of a top-mounted one. Warm white and fullbright
    // when energized, dull gray glass when not.
    float lensFar = below ? housingFar + JOINT_OVERLAP : housingNear + 0.35f - JOINT_OVERLAP;
    float lensNear = lensFar - 0.35f;
    List<RenderHelper.Box> lenses = new ArrayList<>();
    for (int i = 0; i < fixtures; i++) {
      float cx = fixtureCenterX(signLeft, signWidth, fixtures, i);
      lenses.add(new RenderHelper.Box(
          new float[]{cx - LIGHT_HOUSING_WIDTH / 2.0f + LIGHT_LENS_INSET, lensNear,
              housingFrontZ + LIGHT_LENS_INSET},
          new float[]{cx + LIGHT_HOUSING_WIDTH / 2.0f - LIGHT_LENS_INSET, lensFar,
              housingBackZ - LIGHT_LENS_INSET}));
    }

    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    if (lightOn) {
      RenderHelper.addBoxesToBufferLit(lenses, buf, 1.0f, 0.96f, 0.80f, 1.0f, 0, 0, 0,
          FULLBRIGHT, FULLBRIGHT);
    } else {
      RenderHelper.addBoxesToBufferLit(lenses, buf, 0.50f, 0.50f, 0.46f, 1.0f, 0, 0, 0,
          ambientSkyLight, ambientBlockLight);
    }
    tess.draw();
  }

  /** How many luminaires a sign of this width carries. */
  private static int fixtureCount(float signWidth) {
    int n = Math.round(signWidth / LIGHT_FIXTURE_SPACING);
    return Math.max(LIGHT_FIXTURE_MIN, Math.min(LIGHT_FIXTURE_MAX, n));
  }

  /** Center X of fixture {@code i} of {@code count}, spread evenly across the sign. */
  private static float fixtureCenterX(float signLeft, float signWidth, int count, int i) {
    return signLeft + signWidth * (i + 0.5f) / count;
  }

  /**
   * How far the sign's lighting hardware reaches beyond the sign body, in sign pixels, on
   * the edge it is mounted to. Used by the GUI preview to fit the fixtures in its box.
   */
  public static float lightingOverhang(GuideSignData data) {
    return data.getLightType().hasFixtures()
        ? 2.6f + LIGHT_RAIL_THICKNESS / 2.0f + LIGHT_HOUSING_HEIGHT
        : 0.0f;
  }

  /**
   * Height of one row's content band. Text rows grow/shrink with their largest
   * text scale (plus leading) so scaled text never overflows its band; shield and
   * arrow rows are at least as tall as the graphic.
   */
  private float computeRowHeight(GuideSignRow row) {
    if (row.getElements().isEmpty()) {
      return ROW_HEIGHT * contentScale;
    }
    float h = ROW_MIN_HEIGHT * contentScale;
    for (GuideSignElement elem : row.getElements()) {
      float es = elem.getTextScale() * contentScale;
      switch (elem.getType()) {
        case GuideSignElement.TYPE_TEXT:
          float th = TEXT_CAP_HEIGHT * es * TEXT_VISUAL_FACTOR + TEXT_LEADING;
          if (th > h) {
            h = th;
          }
          break;
        case GuideSignElement.TYPE_SHIELD:
          h = Math.max(h, SHIELD_SIZE * es);
          break;
        case GuideSignElement.TYPE_ARROW:
          h = Math.max(h, ARROW_SIZE * es);
          break;
        case GuideSignElement.TYPE_SYMBOL:
          h = Math.max(h, SYMBOL_SIZE * es);
          break;
        default:
          break;
      }
    }
    return h;
  }

  /**
   * How much the APL band grows on wide signs: arrows and band scale with lane pitch
   * so a sign stretched over real lanes doesn't render spindly arrows, but never past the
   * panel's legend, so arrows keep the proportion to the text they have at 1.0 (over
   * real lanes the pitch alone always reached the cap, putting 3x arrows under a 2x
   * legend, #266). 1.0 at the classic minimum pitch; capped at 3x.
   */
  private float aplScale(GuideSignPanel panel, float contentWidth) {
    float pitch = contentWidth / Math.max(1, panel.getAplLanes());
    float s = pitch / 13.0f;
    float legend = panelLegendScale(panel);
    if (legend > 0) {
      s = Math.min(s, legend * contentScale);
    }
    return Math.max(1.0f, Math.min(3.0f, s));
  }

  /**
   * The exit tab's scale: the panel's legend, so the tab keeps the 0.8 ratio of its cap
   * height to the legend's that it has at text scale 1.0 (MUTCD sets the tab's letters a
   * size or so under the destinations) instead of staying small beside large legends.
   * Never below the auto-fit content scale, so a sign of small text keeps its tab.
   */
  private float exitTabScale(GuideSignPanel panel) {
    return Math.max(1.0f, panelLegendScale(panel)) * contentScale;
  }

  /** The largest text scale among the panel's text elements, or 0 when it has none. */
  private static float panelLegendScale(GuideSignPanel panel) {
    float max = 0;
    for (GuideSignRow row : panel.getRows()) {
      for (GuideSignElement e : row.getElements()) {
        if (e.getType() == GuideSignElement.TYPE_TEXT && e.getTextScale() > max) {
          max = e.getTextScale();
        }
      }
    }
    return max;
  }

  private float aplBandHeight(GuideSignPanel panel, float contentWidth) {
    return APL_HEIGHT * aplScale(panel, contentWidth);
  }

  private float computeNaturalSignHeight(List<GuideSignPanel> panels, GuideSignData data,
      float contentWidth) {
    float h = PANEL_PADDING_TOP + PANEL_PADDING_BOTTOM;
    for (int pi = 0; pi < panels.size(); pi++) {
      GuideSignPanel panel = panels.get(pi);
      for (GuideSignRow row : panel.getRows()) {
        h += computeRowHeight(row) + ROW_SPACING + row.getVerticalSpacing() * contentScale;
        h += rowBannerExtra(row);
      }
      if (!panel.getRows().isEmpty()) {
        h -= ROW_SPACING;
      }
      // Mirrors exactly what the render loop spends on the arrow-per-lane band.
      if (panel.hasApl()) {
        h += aplBandHeight(panel, contentWidth) + ROW_SPACING
            + APL_TOP_GAP * aplScale(panel, contentWidth);
      }
      if (pi < panels.size() - 1) {
        h += PANEL_GAP;
      }
    }
    float borderInset = data.getBorderWidth() > 0 ? data.getBorderWidth() * BORDER_INSET : 0;
    h += 2 * borderInset;
    // Natural (content-driven) height; callers apply the 16px and minHeight floors.
    return h;
  }

  // Only ABOVE banners occupy the reserved zone over the row; LEFT/RIGHT banners widen
  // the shield element instead and reserve no extra height.
  // Vertical space reserved ABOVE a row for its shields' banner words. Scales with the
  // largest banner-bearing shield's element scale; 0 when no ABOVE banner exists.
  private float rowBannerExtra(GuideSignRow row) {
    float extra = 0;
    for (GuideSignElement e : row.getElements()) {
      if (e.getType() == GuideSignElement.TYPE_SHIELD
          && !e.getGuideSignBannerType().getBannerText().isEmpty()
          && e.getBannerPosition() == BannerPosition.ABOVE) {
        extra = Math.max(extra, BANNER_AREA_HEIGHT * e.getTextScale() * contentScale);
      }
    }
    return extra;
  }

  private float computeTotalSignWidth(List<GuideSignPanel> panels, GuideSignData data) {
    return Math.max((float) data.getMinWidth(), computeNaturalSignWidth(panels, data));
  }

  // Content-driven width (paddings and border included) with no min-width floor;
  // the auto-fit scale is derived from this, so it must respect contentScale.
  private float computeNaturalSignWidth(List<GuideSignPanel> panels, GuideSignData data) {
    float maxRowW = 0;
    int maxAplLanes = 0;
    for (GuideSignPanel panel : panels) {
      for (GuideSignRow row : panel.getRows()) {
        float rw = computeRowWidth(row, data);
        if (rw > maxRowW) {
          maxRowW = rw;
        }
      }
      if (panel.getAplLanes() > maxAplLanes) {
        maxAplLanes = panel.getAplLanes();
      }
    }
    // Every lane needs its own slot, so an APL band widens the sign rather than packing
    // the arrows shoulder to shoulder.
    float aplW = maxAplLanes * APL_LANE_MIN_PITCH;
    if (aplW > maxRowW) {
      maxRowW = aplW;
    }
    float width = maxRowW + PANEL_PADDING_SIDE * 2;
    // Only the first panel's exit tab renders; the sign body just needs to be wide
    // enough that the tab (which sits between the sign's side edges) fits.
    if (!panels.isEmpty() && panels.get(0).hasExitTab()) {
      ExitTabData tab = panels.get(0).getExitTab();
      String tabText = tab.getText();
      if (tabText == null || tabText.isEmpty()) {
        tabText = "EXIT";
      }
      float tabPad = tab.isWide() ? EXIT_TAB_PADDING_WIDE : EXIT_TAB_PADDING;
      float ts = exitTabScale(panels.get(0));
      float tabW = GuideSignFontRenderer.getStringWidth(tabText,
          EXIT_TAB_CAP_HEIGHT * ts) + tabPad * 2 * ts;
      if (tab.isToll()) {
        // Must match renderExitTab's TOLL segment width.
        tabW += GuideSignFontRenderer.getStringWidth("TOLL",
            EXIT_TAB_TOLL_CAP_HEIGHT * ts)
            + EXIT_TAB_TOLL_PADDING * 2 * ts;
      }
      float tabNeed = tabW + PANEL_PADDING_SIDE * 2;
      if (tabNeed > width) {
        width = tabNeed;
      }
    }
    float borderInset = data.getBorderWidth() > 0 ? data.getBorderWidth() * BORDER_INSET : 0;
    return width + 2 * borderInset;
  }

  private float computeRowWidth(GuideSignRow row, GuideSignData data) {
    float w = 0;
    for (int i = 0; i < row.getElements().size(); i++) {
      if (i > 0) {
        w += ELEMENT_SPACING * contentScale;
      }
      GuideSignElement elem = row.getElements().get(i);
      switch (elem.getType()) {
        case GuideSignElement.TYPE_TEXT:
          w += getTextWidth(elem);
          break;
        case GuideSignElement.TYPE_SHIELD:
          w += getShieldWidth(elem);
          break;
        case GuideSignElement.TYPE_ARROW:
          w += ARROW_SIZE * elem.getTextScale() * contentScale;
          break;
        case GuideSignElement.TYPE_DIVIDER:
          w += DIVIDER_ELEMENT_WIDTH * contentScale;
          break;
        case GuideSignElement.TYPE_SPACING:
          // a fill space counts at its own width here; what it takes beyond that is the
          // room the sign has left over (rowFillExtra), never a reason to widen the sign
          w += elem.getSpacingWidth() * contentScale;
          break;
        case GuideSignElement.TYPE_SYMBOL:
          w += getSymbolWidth(elem);
          break;
      }
    }
    return w;
  }

  private float getTextWidth(GuideSignElement elem) {
    String text = elem.getText();
    if (text == null || text.isEmpty()) {
      return 0;
    }
    return GuideSignFontRenderer.getStringWidth(text,
        TEXT_CAP_HEIGHT * elem.getTextScale() * contentScale);
  }

  private float getShieldWidth(GuideSignElement elem) {
    GuideSignShieldType type = elem.getGuideSignShieldType();
    float sSize = SHIELD_SIZE * elem.getTextScale() * contentScale;
    float w = type.usesWideVariant(elem.getRouteNumber())
        ? sSize * type.getWideAspect()
        : sSize;
    String bannerText = elem.getGuideSignBannerType().getBannerText();
    if (!bannerText.isEmpty()) {
      // Must match the cap height renderShieldElement actually draws the banner at,
      // or the reserved cell width and the drawn banner disagree.
      float bannerW = GuideSignFontRenderer.getStringWidth(bannerText,
          sSize * BANNER_CAP_FRACTION) + BANNER_CELL_PADDING;
      if (elem.getBannerPosition() == BannerPosition.ABOVE) {
        w = Math.max(w, bannerW);
      } else {
        // Beside the shield: the cell holds shield + gap + banner word.
        w = w + ELEMENT_SPACING + bannerW;
      }
    }
    return w;
  }

  /**
   * Releases the compiled geometry for one sign.
   *
   * @param pos the block position
   */
  public static void cleanupDisplayList(BlockPos pos) {
    BACKGROUND_LISTS.invalidate(pos);
    LEGEND_LISTS.invalidate(pos);
    HARDWARE_LISTS.invalidate(pos);
  }
}
