package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.RotationUtils;
import com.micatechnologies.minecraft.csm.trafficsignals.SignalHeadPitch;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHeadRenderer;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.util.math.Vec3i;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;
import org.lwjgl.opengl.GL11;


/**
 * Draws a signal backplate.
 *
 * <p><b>All</b> of them, not just the shifted ones. The block itself renders nothing, so this is
 * the only thing drawing a plate. That was a deliberate swap away from the obvious design -- keep
 * the cheap chunk geometry for a plate sitting still, and only take over when one has to move --
 * because the property that would have selected between them does not survive contact with the
 * blockstates: four families across two dialects, twenty of which enumerate all one hundred and
 * twenty property combinations by hand, and a fitted subclass building its own state container.
 * One path is less code and less to get wrong, and it is the path that can shift, tilt or rotate a
 * plate freely.
 *
 * <p>It re-renders the plate's own baked model rather than rebuilding the shape in code. There are
 * nineteen backplate models across shapes and section counts, with ninety-odd blocks pointing at
 * them and their own textures; reproducing that here would put all of it at risk in one step. The
 * geometry and every texture stay exactly as authored, and only the transform is new.
 *
 * <p>Nineteen rather than the eighty-three there once were, because the transform absorbed the
 * tilt: a plate is turned here instead of being drawn from a model authored pre-tilted, so the
 * sixty-four pre-tilted files went with the approximation they encoded.
 *
 * <p>The vertices are baked into a display list, keyed on the plate's state and how far it has been
 * lifted, so the common case costs one {@code glCallList} rather than a model re-walk every frame.
 * The texture is bound <b>outside</b> the list, unconditionally, immediately before the call -- see
 * "Display lists: one texture, no cached state" in {@code TRAFFIC_SIGNAL_SYSTEM.md}.
 */
public class TileEntitySignalBackplateRenderer
    extends TileEntitySpecialRenderer<TileEntitySignalBackplate> {

  /** Model units per block, matching the scale the signal head renderer works in. */
  private static final float MODEL_UNITS_PER_BLOCK = 16.0f;

  private static final CsmDisplayListCache DISPLAY_LISTS =
      new CsmDisplayListCache("signal_backplate");

  /**
   * How bright the band goes at its very best: dead ahead, on the darkest night.
   *
   * <p>Sheeting throws a lot of light back but it is not a lamp, and this is added on top of a
   * plate that is already lit. There is a ceiling somewhere above which it stops reading as paint
   * catching headlights and starts reading as a light source; this sits below it.
   */
  private static final float MAX_GLOW = 0.88f;

  /**
   * How sharply the effect falls away as you move off the plate's axis.
   *
   * <p>Retroreflective sheeting returns light along the line it arrived on, so it is bright to a
   * driver whose headlights are beside their eyes and almost invisible to anyone off to the side.
   * A fourth power is a narrow enough lobe to read as that rather than as a general sheen.
   */
  private static final double GLOW_FOCUS = 4.0;

  /** Below this the pass is skipped outright, which in daylight is always. */
  private static final float GLOW_CUTOFF = 0.012f;

  /** Releases the cached geometry for a position. Called from the tile entity's lifecycle. */
  public static void cleanupDisplayList(BlockPos pos) {
    DISPLAY_LISTS.invalidate(pos);
  }

  /** Most ticks a {@link HeadScan} is used for; each plate adds up to seven of its own. */
  private static final long SCAN_TICKS = 20L;

  /**
   * Everything a plate takes from the head it is on, read once and kept: finding the head and
   * asking it takes ten or more world lookups, and the answer only changes when somebody adjusts
   * the signal or its mounting. {@link SignalMountEpoch} says when that has happened; the short
   * expiry is a net under it.
   */
  private static final class HeadScan {

    /** The plate's own state this was read for: another state is another plate. */
    final IBlockState state;
    final int stamp;
    final long tick;

    final EnumFacing facing;
    /** The state drawn: the plate's actual state with the tilt taken out of its model. */
    final IBlockState renderState;
    /** The head's position, or {@code null} for a plate on its own. */
    @Nullable
    final BlockPos signalPos;
    final Vec3d spanOffset;
    final TrafficSignalBodyTilt tilt;
    /** The way the head faces; the plate's own facing where the head has none. */
    final EnumFacing headFacing;
    /** The head's pitch, or {@code null} when it is not pitched. */
    @Nullable
    final SignalHeadPitch.Pose pitch;
    final float headYOffset;
    /** Where an add-on plate takes over from this one; see {@link BackplateAddOnTrim}. */
    final float cut;
    /** The model drawn, without what an add-on plate covers. Built when it is first needed. */
    @Nullable
    private IBakedModel model;

    HeadScan(IBlockAccess world, BlockPos pos, IBlockState state, int stamp, long tick) {
      this.state = state;
      this.stamp = stamp;
      this.tick = tick;
      final IBlockState actual = state.getActualState(world, pos);
      facing = actual.getValue(AbstractBlockSignalBackplate.FACING);
      renderState = actual.withProperty(AbstractBlockSignalBackplate.MODEL_VARIANT,
          actual.getValue(AbstractBlockSignalBackplate.MODEL_VARIANT).untilted());
      signalPos = AbstractBlockSignalBackplate.findSignalFor(world, pos, facing);
      EnumFacing theHeadFaces = facing;
      SignalHeadPitch.Pose pose = null;
      float yOffset = 0.0f;
      if (signalPos == null) {
        spanOffset = Vec3d.ZERO;
        tilt = TrafficSignalBodyTilt.NONE;
      } else {
        spanOffset = AbstractBlockSignalBackplate.spanOffsetOf(world, signalPos);
        tilt = AbstractBlockSignalBackplate.tiltOf(world, signalPos);
        final IBlockState headState = world.getBlockState(signalPos);
        if (headState.getPropertyKeys().contains(AbstractBlockControllableSignalHead.FACING)) {
          theHeadFaces = headState.getValue(AbstractBlockControllableSignalHead.FACING);
        }
        if (headState.getBlock() instanceof AbstractBlockControllableSignalHead) {
          pose = SignalHeadPitch.at(world, signalPos);
          yOffset = ((AbstractBlockControllableSignalHead) headState.getBlock())
              .getSignalYOffset(world, signalPos);
        }
      }
      headFacing = theHeadFaces;
      pitch = pose;
      headYOffset = yOffset;
      cut = BackplateAddOnTrim.findCut(world, pos, facing, isHorizontal(), tilt, spanOffset, pose);
    }

    private boolean isHorizontal() {
      return renderState.getValue(AbstractBlockSignalBackplate.MODEL_VARIANT).isHorizontal();
    }

    IBakedModel model() {
      if (model == null) {
        model = BackplateAddOnTrim.trim(
            Minecraft.getMinecraft().getBlockRendererDispatcher().getModelForState(renderState),
            renderState, facing, isHorizontal(), cut);
      }
      return model;
    }
  }

  /** The plate's kept {@link HeadScan} while it is good, or a new one. */
  private static HeadScan scanFor(TileEntitySignalBackplate te, BlockPos pos, IBlockState state) {
    final long now = te.getWorld().getTotalWorldTime();
    final Object kept = te.getRenderScan();
    if (kept instanceof HeadScan) {
      final HeadScan scan = (HeadScan) kept;
      if (scan.state == state && SignalMountEpoch.isFresh(scan.stamp, scan.tick, now, pos)
          && now - scan.tick < SCAN_TICKS + (pos.hashCode() & 7)) {
        return scan;
      }
    }
    // The stamp is taken before the world is read, so a change that lands meanwhile ends it.
    final HeadScan scan =
        new HeadScan(te.getWorld(), pos, state, SignalMountEpoch.current(), now);
    te.setRenderScan(scan);
    return scan;
  }

  @Override
  public void render(TileEntitySignalBackplate te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {
    if (te.getWorld() == null) {
      return;
    }
    final BlockPos pos = te.getPos();
    final IBlockState state = te.getWorld().getBlockState(pos);
    if (!(state.getBlock() instanceof AbstractBlockSignalBackplate)) {
      return;
    }
    final HeadScan scan = scanFor(te, pos, state);

    // How far the head next door has been lifted by a span wire, if there is one. This is the
    // whole reason a plate is drawn from here rather than baked into the chunk with everything
    // else: a plate is a block model and cannot follow a head a fraction of a block on its own.
    final Vec3d spanOffset = scan.spanOffset;
    final float rise = (float) spanOffset.y;

    // The plate is drawn from the untilted model and turned here. The tilted variants stay in
    // getActualState -- they are how the tilt reaches this renderer -- but they no longer choose
    // geometry, so a tilt is now an exact transform rather than a model authored to approximate one.
    final IBlockState renderState = scan.renderState;

    // The light is baked into the compiled vertices, so a change in it has to compile a new list.
    // Day and night do not need this -- those move the lightmap texture under a fixed coordinate --
    // but a torch going up next door changes the coordinate itself.
    final int combinedLight = te.getWorld().getCombinedLight(pos, 0);

    // Keyed on the state actually compiled. The tilt is a matrix outside the list, so two tilts of
    // one plate share a list rather than evicting each other.
    long key = renderState.hashCode() * 31L + Math.round(rise * 64.0f);
    key = key * 31L + Math.round(spanOffset.x * 64.0);
    key = key * 31L + Math.round(spanOffset.z * 64.0);
    key = key * 31L + combinedLight;
    key = key * 31L + Float.floatToIntBits(scan.cut);

    GlStateManager.pushMatrix();
    GlStateManager.disableLighting();
    GlStateManager.translate(x, y, z);
    // Sideways with the head. The rise goes into the compiled geometry below because it is baked
    // per position anyway; this is a plain world-axis shift and belongs in the matrix.
    if (spanOffset.x != 0.0 || spanOffset.z != 0.0) {
      GlStateManager.translate(spanOffset.x / MODEL_UNITS_PER_BLOCK, 0.0,
          spanOffset.z / MODEL_UNITS_PER_BLOCK);
    }
    applyPitch(pos, scan);
    applyTilt(pos, scan);

    // Bound outside the list, unconditionally, immediately before the call. A bind recorded inside
    // a display list can silently record nothing at all.
    bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
    if (!DISPLAY_LISTS.call(pos, key)) {
      int displayList = DISPLAY_LISTS.begin(pos, key);
      emit(te, pos, scan, rise);
      DISPLAY_LISTS.end(displayList);
    }

    emitRetroreflection(te, pos, scan, rise, partialTicks);

    GlStateManager.enableLighting();
    GlStateManager.popMatrix();
  }

  /**
   * The band catching headlights.
   *
   * <p>Backplates carry a retroreflective border, and until now the only thing standing in for it
   * was an emissive texture that needs a shader pack to mean anything. This draws it directly: the
   * plate's own geometry again, added on top of itself, scaled by how squarely it is being looked
   * at and how dark it is.
   *
   * <p><b>Why adding the whole face is right, and not a cheat.</b> Sheeting returns a fraction of
   * what lands on it, so how brightly a patch comes back is its own colour -- which is exactly what
   * addition does. The black body adds nothing because black is nothing, and the band brightens
   * because it is bright. Nothing has to know which quads are the band, so this works on all
   * nineteen models and every colour pairing without a list of which is which.
   *
   * <p><b>Only the front, though.</b> The sheeting is applied to the face of the plate; the back
   * and the edges are paint. That distinction was invisible while every plate had a black back,
   * but the all-yellow plate is yellow on both sides and only retroreflective on one, and drawing
   * its whole model here made the edges catch the light at a glance and the back at a grazing
   * angle. So the pass keeps only the quads that face the way the plate faces -- a direction
   * test, not a list of quads, so it still needs nothing per model.
   *
   * <p><b>Cost.</b> Nothing at all in daylight or off-axis, which is nearly always: the factor
   * falls under the cutoff and the method returns before touching GL. When it does draw it is one
   * {@code glCallList} against a list that compiles once, because the brightness rides on
   * {@code glColor} rather than on the vertices.
   */
  private void emitRetroreflection(TileEntitySignalBackplate te, BlockPos pos,
      HeadScan scan, float rise, float partialTicks) {
    final float strength = glowStrength(te, pos, scan.facing, scan.tilt, partialTicks);
    if (strength < GLOW_CUTOFF) {
      return;
    }

    GlStateManager.enableBlend();
    // Additive: what comes back is added to what is already lit, never subtracted from it.
    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
    GlStateManager.depthMask(false);

    // The lightmap unit has to come off, and it is not optional. This pass draws in a format with
    // no lightmap coordinate, so the unit would sample whatever coordinate happened to be current
    // -- at night, near black -- and multiply the effect away to nothing. Switching the unit off
    // rather than forcing it to full bright leaves the shared lightmap state alone, which the
    // signal head renderer sets per vertex and relies on.
    OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
    GlStateManager.disableTexture2D();
    OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);

    bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);

    // Pulled a hair toward the camera. The plate's own geometry goes through a buffer translated by
    // the block's world position and the glow through the matrix alone, so far from the origin the
    // two copies of the face stop being exactly coplanar. Without the offset the depth test then
    // passed the glow in slivers, and a plate seen squarely at night had a sawtooth border.
    GlStateManager.enablePolygonOffset();
    GlStateManager.doPolygonOffset(-1.0f, -4.0f);

    GlStateManager.pushMatrix();
    GlStateManager.translate(0.0, rise / MODEL_UNITS_PER_BLOCK, 0.0);
    emitGlow(scan.model(), scan.renderState, scan.facing, strength);
    GlStateManager.popMatrix();

    GlStateManager.doPolygonOffset(0.0f, 0.0f);
    GlStateManager.disablePolygonOffset();

    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

    OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
    GlStateManager.enableTexture2D();
    OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);

    GlStateManager.depthMask(true);
    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    GlStateManager.disableBlend();
  }

  /**
   * The plate's front again, in one buffer, with the strength written into the vertex colours.
   *
   * <p>This is vanilla's {@code renderModelBrightnessColor} with the batching it does not do.
   * That method begins and draws a buffer <em>per quad</em>, which for a plate is around fifty
   * draw calls a frame; there is no reason for that, since every quad here takes the same colour.
   * One begin, every quad, one draw.
   *
   * <p>The strength has to go into the vertex colours rather than {@code glColor}: a format with a
   * colour attribute ignores glColor, and a format without one drew nothing at all here. That is
   * also why the geometry cannot simply live in a display list -- the colour it is compiled with
   * would be frozen into it, and the whole point is that the colour changes as you move.
   */
  private void emitGlow(IBakedModel model, IBlockState renderState, EnumFacing front,
      float strength) {
    final Tessellator tessellator = Tessellator.getInstance();
    final BufferBuilder buffer = tessellator.getBuffer();
    buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.ITEM);
    for (EnumFacing side : EnumFacing.values()) {
      appendGlowQuads(buffer, model.getQuads(renderState, side, 0L), front, strength);
    }
    appendGlowQuads(buffer, model.getQuads(renderState, null, 0L), front, strength);
    tessellator.draw();
  }

  /**
   * Appends the quads that face {@code front}. A model's front is its north face, and the
   * blockstate turns that to the block's facing, so a baked quad's own face is the test: the
   * face of the plate is exactly the set of quads pointing the way the block does.
   */
  private static void appendGlowQuads(BufferBuilder buffer, List<BakedQuad> quads,
      EnumFacing front, float strength) {
    for (BakedQuad quad : quads) {
      if (quad.getFace() != front) {
        continue;
      }
      buffer.addVertexData(quad.getVertexData());
      buffer.putColorRGB_F4(strength, strength, strength);
      final Vec3i normal = quad.getFace().getDirectionVec();
      buffer.putNormal(normal.getX(), normal.getY(), normal.getZ());
    }
  }

  /**
   * How hard the band is throwing light back, from zero to {@link #MAX_GLOW}.
   *
   * <p>Two terms. How squarely the plate is being looked at, because sheeting returns light along
   * the line it came in on. And how dark it is, because a retroreflector in daylight is just a
   * yellow stripe -- the effect people picture is the one they have seen at night.
   *
   * <p>The plate's normal is the direction it is actually drawn facing, which is the head's tilted
   * facing, not the blockstate's cardinal one. {@link #applyTilt} turns the plate by the tilt, so
   * measuring alignment against the untilted facing made an angled plate glow as though it were
   * square to the road: brightest from the wrong lane, and dim from the one it was turned toward.
   */
  private float glowStrength(TileEntitySignalBackplate te, BlockPos pos, EnumFacing facing,
      TrafficSignalBodyTilt tilt, float partialTicks) {
    if (te.getWorld() == null) {
      return 0.0f;
    }
    final double toCameraX = TileEntityRendererDispatcher.staticPlayerX - (pos.getX() + 0.5);
    final double toCameraY = TileEntityRendererDispatcher.staticPlayerY - (pos.getY() + 0.5);
    final double toCameraZ = TileEntityRendererDispatcher.staticPlayerZ - (pos.getZ() + 0.5);
    final double distance =
        Math.sqrt(toCameraX * toCameraX + toCameraY * toCameraY + toCameraZ * toCameraZ);
    if (distance < 1.0e-4) {
      return 0.0f;
    }

    // The band is on the face the plate points at, so anyone behind it sees nothing come back.
    double normalX = facing.getXOffset();
    double normalY = facing.getYOffset();
    double normalZ = facing.getZOffset();
    if (tilt != TrafficSignalBodyTilt.NONE && facing.getAxis() != EnumFacing.Axis.Y) {
      // Same rotation applyTilt draws the plate under. glRotate about +Y takes the model's
      // forward (0, 0, -1) to (-sin θ, 0, -cos θ): north is θ=0, east is θ=270.
      final double radians = Math.toRadians(
          AbstractBlockControllableSignalHead.getTiltedRotation(tilt, facing));
      normalX = -Math.sin(radians);
      normalY = 0.0;
      normalZ = -Math.cos(radians);
    }
    final double alignment = (toCameraX * normalX
        + toCameraY * normalY
        + toCameraZ * normalZ) / distance;
    if (alignment <= 0.0) {
      return 0.0f;
    }

    final float darkness = 1.0f - te.getWorld().getSunBrightness(partialTicks);
    return (float) (Math.pow(alignment, GLOW_FOCUS) * darkness * MAX_GLOW);
  }

  /**
   * Tips the plate forward with the head it is mounted to, about the line the head tips about.
   *
   * <p>The head's pitch is the innermost turn of its transform: it tips in its own frame, and the
   * tilt and facing then turn the result. The plate's model is not in that frame (its facing is
   * baked in by the blockstate, and {@link #applyTilt} turns it by the tilt alone), so the pitch
   * is applied here from outside instead: step into the head's frame, tip, and step back out,
   * which moves a point of the plate exactly as the same point of the head moves. It goes on
   * before {@link #applyTilt} because it has to act on the plate after the tilt has.</p>
   *
   * <p>Everything about the pitch comes from {@link SignalHeadPitch}, as the head's own renderer
   * takes it, so the two cannot disagree about the angle or the pivot.</p>
   */
  private void applyPitch(BlockPos pos, HeadScan scan) {
    final SignalHeadPitch.Pose pitch = scan.pitch;
    final BlockPos signalPos = scan.signalPos;
    if (pitch == null || signalPos == null || scan.facing.getAxis() == EnumFacing.Axis.Y) {
      return;
    }
    final TrafficSignalBodyTilt tilt = scan.tilt;
    final float headAngle =
        AbstractBlockControllableSignalHead.getTiltedRotation(tilt, scan.headFacing);
    final double nudge =
        TileEntityTrafficSignalHeadRenderer.getLateralTiltOffset(tilt) / MODEL_UNITS_PER_BLOCK;
    // The pivot is measured inside the head's height offset, in the head's own block.
    final double pivotY = (pitch.pivotY + scan.headYOffset) / MODEL_UNITS_PER_BLOCK;
    final double pivotZ = pitch.pivotZ / MODEL_UNITS_PER_BLOCK;
    final double headX = signalPos.getX() - pos.getX();
    final double headY = signalPos.getY() - pos.getY();
    final double headZ = signalPos.getZ() - pos.getZ();

    GlStateManager.translate(headX + 0.5, headY, headZ + 0.5);
    GlStateManager.rotate(headAngle, 0.0f, 1.0f, 0.0f);
    GlStateManager.translate(nudge - 0.5, pivotY, pivotZ - 0.5);
    // The lenses look along -Z in the head's frame, so looking down is a negative turn about +X.
    GlStateManager.rotate(-pitch.degrees, 1.0f, 0.0f, 0.0f);
    GlStateManager.translate(0.5 - nudge, -pivotY, 0.5 - pivotZ);
    GlStateManager.rotate(-headAngle, 0.0f, 1.0f, 0.0f);
    GlStateManager.translate(-headX - 0.5, -headY, -headZ - 0.5);
  }

  /**
   * Turns the plate to match the head it is mounted to.
   *
   * <p>A plate bolts to the back of a head, so when the head swings the plate has to swing with it
   * -- about the <em>head's</em> centre, not its own. That is the whole bug this replaces: a
   * blockstate can only bake one rotation origin into a model, and the right origin sits a block
   * away in the facing direction, differently for every facing. The pre-tilted models were authored
   * for whichever facing looked best and the rest drifted, which is the gap between a tilted signal
   * and its plate.
   *
   * <p>Two things have to match the head exactly, and both are read from its renderer rather than
   * copied, so they cannot drift apart later:
   *
   * <ul>
   *   <li>the angle -- as a <em>delta</em> from the facing, because unlike the head's model the
   *       plate's already has its facing baked in by the blockstate;</li>
   *   <li>the sideways nudge a tilted head makes to stay visually centred. The head applies it in
   *       its own turned frame, so it is rotated into world axes here and applied outside the
   *       rotation, which comes to the same place.</li>
   * </ul>
   *
   * <p>Only horizontal facings tilt. A plate lying flat has no left or right for a tilt to mean,
   * and the head's own facing-angle table reads UP and DOWN as zero, so it is left alone.
   */
  private void applyTilt(BlockPos pos, HeadScan scan) {
    final BlockPos signalPos = scan.signalPos;
    final EnumFacing facing = scan.facing;
    final TrafficSignalBodyTilt tilt = scan.tilt;
    if (signalPos == null || tilt == TrafficSignalBodyTilt.NONE
        || facing.getAxis() == EnumFacing.Axis.Y) {
      return;
    }

    final float absoluteAngle =
        AbstractBlockControllableSignalHead.getTiltedRotation(tilt, facing);
    final float delta = absoluteAngle - RotationUtils.getAngleFromNorth(facing);
    if (delta == 0.0f) {
      return;
    }
    // The nudge is along the head's own frame, so it takes the head's heading. A plate behind its
    // head faces the other way: its own heading is 180 degrees off, which would push the plate
    // sideways against the head's nudge and leave it twice the nudge off centre.
    final float headAngle =
        AbstractBlockControllableSignalHead.getTiltedRotation(tilt, scan.headFacing);

    // The head's centre, in blocks relative to this plate's own corner. Only X and Z matter to a
    // rotation about Y.
    final double pivotX = (signalPos.getX() - pos.getX()) + 0.5;
    final double pivotZ = (signalPos.getZ() - pos.getZ()) + 0.5;

    // The head's lateral nudge, turned from its frame into world axes. glRotate about +Y sends
    // (t, 0, 0) to (t*cos, 0, -t*sin).
    final double nudge =
        TileEntityTrafficSignalHeadRenderer.getLateralTiltOffset(tilt) / MODEL_UNITS_PER_BLOCK;
    final double radians = Math.toRadians(headAngle);

    GlStateManager.translate(nudge * Math.cos(radians), 0.0, -nudge * Math.sin(radians));
    GlStateManager.translate(pivotX, 0.0, pivotZ);
    GlStateManager.rotate(delta, 0.0f, 1.0f, 0.0f);
    GlStateManager.translate(-pivotX, 0.0, -pivotZ);
  }

  /**
   * Builds the plate's geometry, lifted by the head's rise.
   *
   * <p>Emitted relative to the block's own corner, so the list stays valid wherever the camera is
   * and only the translate above has to change per frame.
   */
  private void emit(TileEntitySignalBackplate te, BlockPos pos, HeadScan scan, float rise) {
    final BlockRendererDispatcher dispatcher = Minecraft.getMinecraft().getBlockRendererDispatcher();
    final IBakedModel model = scan.model();

    final Tessellator tessellator = Tessellator.getInstance();
    final BufferBuilder buffer = tessellator.getBuffer();
    buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    // renderModel works in world coordinates, so shift its output back to the block's own origin
    // and add the lift. Without the first part every plate would be drawn at its absolute world
    // position on top of the translate already applied, and end up a very long way away.
    buffer.setTranslation(-pos.getX(), -pos.getY() + rise / MODEL_UNITS_PER_BLOCK, -pos.getZ());
    // Flat, not the default smooth path, and this is the fix for the blotches on a plate's back.
    //
    // Smooth lighting computes ambient occlusion per vertex from the blocks around the face -- the
    // *block's* face. A plate's geometry is nowhere near its block: the model runs from -2 to 18
    // across and -16 to 28 up, so most of it hangs a block and a half outside the position whose
    // neighbours are being sampled. The head and the pole next door therefore cast occlusion onto
    // parts of the plate that are not next to them at all. On a plate mounted in the usual way, in
    // full daylight, that put patches of pure black and near-black across a face whose lit value is
    // 23 -- measured along one scanline as 0, 7, 10, 19 and 23 side by side.
    //
    // The flat path takes one brightness per quad instead, and since none of these quads lie on a
    // block boundary they all resolve to this block's own light -- a single uniform value across
    // the whole plate, which is what every other renderer in CSM already does by hand. The same
    // scanline now reads 23 with 25 on the side rails. Face shading still comes through: the
    // per-direction multiplier is baked into the quad colours at model bake time, so the plate
    // keeps its depth. (An isolated plate with no neighbours looked fine either way -- which is why
    // it is a useless control, and why this was checked on a mounted one.)
    dispatcher.getBlockModelRenderer()
        .renderModelFlat(te.getWorld(), model, scan.renderState, pos, buffer, false,
            MathHelper.getPositionRandom(pos));
    buffer.setTranslation(0.0, 0.0, 0.0);
    tessellator.draw();
  }
}
