package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.SpanWireCableGeometry;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

/**
 * Draws a signal cluster pedestal mount ({@link TileEntitySignalClusterPedestal}): the pole up
 * through its block to a level top bar over the tallest head, an arm out to each head with a drop
 * onto its top, and a lower arm from the pole to each head's underside, at that head's own height.
 *
 * <p>Baked into one display list keyed on the hardware state and the light, with the white texture
 * bound outside it every frame; see "Display lists: one texture, no cached state" in
 * {@code assets/docs/TRAFFIC_SIGNAL_SYSTEM.md}.</p>
 *
 * @since 2026.12
 */
public class TileEntitySignalClusterPedestalRenderer
    extends TileEntitySpecialRenderer<TileEntitySignalClusterPedestal> {

  private static final CsmDisplayListCache LISTS =
      new CsmDisplayListCache("signal_cluster_pedestal");

  private static final ResourceLocation WHITE_TEXTURE =
      new ResourceLocation("csm", "textures/blocks/white1px.png");

  /**
   * The top bar and the arms: about two thirds of the post's thickness, as in the photographed
   * Boston and New England clusters, where a 12-inch head is some six times the post's width.
   */
  private static final double ARM_RADIUS = 1.0 / 16.0;

  /** The drops onto each head's top. */
  private static final double DROP_RADIUS = 0.85 / 16.0;

  /** The lower arms, a little lighter than the top bar that carries the weight. */
  private static final double LOWER_RADIUS = 0.8 / 16.0;

  /** The fittings where the arms meet the pole and turn down into the drops. */
  private static final double FITTING_RADIUS = 1.4 / 16.0;
  private static final double FITTING_HALF_HEIGHT = 0.06;

  /** How far the top bar stands over the tallest head's top. */
  private static final double BAR_CLEARANCE = 0.14;

  /** The shortest drop drawn: a head whose top is at the bar still gets a short stub. */
  private static final double MIN_DROP = 0.05;

  /** How tall the pole stands with no heads round it yet, from the block's floor. */
  private static final double EMPTY_HEIGHT = 0.9;

  /**
   * The widest the post through the mount is drawn, in 1/16 block: a slim tube between the heads,
   * a little stouter than the arms, whatever pole it stands on; the reducer at its foot covers the
   * step down from a wider pole.
   */
  private static final double MAX_POLE_RADIUS = 1.5;

  /** How tall the reducer at the pole's foot stands over a wider pole below. */
  private static final double REDUCER_HEIGHT = 0.16;

  /** Arms shorter than this are left out: a tube inside a tube. */
  private static final double EPSILON = 0.02;

  /**
   * The six-sided tubes' flats are at cos 30 of their radius; the pole is drawn that much fatter so
   * its flats meet the round pole below rather than standing inside it.
   */
  private static final double PRISM_FLAT = Math.cos(Math.PI / 6.0);

  /** Releases the geometry for a position. Called from the tile entity's lifecycle. */
  public static void cleanup(BlockPos pos) {
    LISTS.invalidate(pos);
  }

  @Override
  public void render(TileEntitySignalClusterPedestal te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {
    if (te.getWorld() == null || CsmRenderToggles.skipSignalMount) {
      return;
    }
    final BlockPos pos = te.getPos();
    final int combinedLight = te.getWorld().getCombinedLight(pos, 0);
    final int skyLight = (combinedLight >> 16) & 0xFFFF;
    final int blockLight = combinedLight & 0xFFFF;

    GlStateManager.disableLighting();
    GlStateManager.disableCull();
    GL11.glPushMatrix();
    GL11.glTranslated(x, y, z);

    final long stateKey = te.getHardwareStateKey() * 31L + combinedLight;
    int displayList = LISTS.get(pos, stateKey);
    if (displayList == CsmDisplayListCache.NO_LIST) {
      displayList = LISTS.allocate(pos, stateKey);
      if (displayList != CsmDisplayListCache.NO_LIST) {
        GL11.glNewList(displayList, GL11.GL_COMPILE);
        draw(te, skyLight, blockLight);
        GL11.glEndList();
      }
    }
    Minecraft.getMinecraft().getTextureManager().bindTexture(WHITE_TEXTURE);
    if (displayList == CsmDisplayListCache.NO_LIST) {
      draw(te, skyLight, blockLight);
    } else {
      GL11.glCallList(displayList);
    }

    GL11.glPopMatrix();
    GlStateManager.resetColor();
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    GlStateManager.enableCull();
    GlStateManager.enableLighting();
  }

  private static void draw(TileEntitySignalClusterPedestal te, int skyLight, int blockLight) {
    final Tessellator tessellator = Tessellator.getInstance();
    final BufferBuilder buffer = tessellator.getBuffer();
    buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);

    final BlockPos pos = te.getPos();
    final Vec3d origin = new Vec3d(pos.getX(), pos.getY(), pos.getZ());
    final TrafficSignalBodyColor color = te.getColor();
    final float r = color.getRed();
    final float g = color.getGreen();
    final float b = color.getBlue();
    final double cx = pos.getX() + 0.5;
    final double cz = pos.getZ() + 0.5;
    final double belowRadius = te.getPoleRadius() / 16.0 / PRISM_FLAT;
    final double poleRadius = Math.min(te.getPoleRadius(), MAX_POLE_RADIUS) / 16.0 / PRISM_FLAT;
    final List<TileEntitySignalClusterPedestal.Payload> payloads = te.getPayloads();

    double barY = pos.getY() + EMPTY_HEIGHT;
    if (!payloads.isEmpty()) {
      barY = Double.NEGATIVE_INFINITY;
      for (TileEntitySignalClusterPedestal.Payload payload : payloads) {
        barY = Math.max(barY, payload.topY + BAR_CLEARANCE);
      }
    }
    final Vec3d hub = new Vec3d(cx, barY, cz);

    // The pole, up from the block's floor (where the pole below ends) to a cap over the bar.
    SpanWireCableGeometry.emitCappedTube(buffer, new Vec3d(cx, pos.getY() - 0.01, cz),
        hub.add(0.0, FITTING_HALF_HEIGHT * 1.5, 0.0), origin, poleRadius, r, g, b, skyLight,
        blockLight);
    fitting(buffer, hub, Math.max(FITTING_RADIUS, poleRadius * 1.15), origin, r, g, b, skyLight,
        blockLight);
    if (belowRadius > poleRadius + 1.0e-3) {
      // A reducer where the slim post stands on a wider pole: the pole's width for a step, then
      // halfway between the two.
      SpanWireCableGeometry.emitCappedTube(buffer, new Vec3d(cx, pos.getY() - 0.01, cz),
          new Vec3d(cx, pos.getY() + REDUCER_HEIGHT * 0.5, cz), origin, belowRadius, r, g, b,
          skyLight, blockLight);
      SpanWireCableGeometry.emitCappedTube(buffer, new Vec3d(cx, pos.getY(), cz),
          new Vec3d(cx, pos.getY() + REDUCER_HEIGHT, cz), origin,
          (belowRadius + poleRadius) * 0.5, r, g, b, skyLight, blockLight);
    }

    for (TileEntitySignalClusterPedestal.Payload payload : payloads) {
      final Vec3d over = new Vec3d(payload.point.x, barY, payload.point.z);
      if (horizontal(hub, over) > EPSILON) {
        SpanWireCableGeometry.emitStraightTube(buffer, hub, over, origin, ARM_RADIUS, r, g, b,
            skyLight, blockLight);
        fitting(buffer, over, ARM_RADIUS * 1.3, origin, r, g, b, skyLight, blockLight);
      }
      final double footY = Math.min(barY - MIN_DROP, payload.topY);
      SpanWireCableGeometry.emitStraightTube(buffer, over,
          new Vec3d(payload.point.x, footY, payload.point.z), origin, DROP_RADIUS, r, g, b,
          skyLight, blockLight);

      // The lower arm at this head's own underside, from a collar on the pole.
      if (!Double.isNaN(payload.tieY)) {
        final Vec3d collar = new Vec3d(cx, payload.tieY, cz);
        final Vec3d end = new Vec3d(payload.point.x, payload.tieY, payload.point.z);
        fitting(buffer, collar, Math.max(FITTING_RADIUS, poleRadius * 1.15) * 0.9, origin, r, g,
            b, skyLight, blockLight);
        if (horizontal(collar, end) > EPSILON) {
          SpanWireCableGeometry.emitStraightTube(buffer, collar, end, origin, LOWER_RADIUS, r, g,
              b, skyLight, blockLight);
          fitting(buffer, end, LOWER_RADIUS * 1.4, origin, r, g, b, skyLight, blockLight);
        }
      }
    }
    tessellator.draw();
  }

  /** A short vertical collar, fatter than what it joins. */
  private static void fitting(BufferBuilder buffer, Vec3d at, double radius, Vec3d origin,
      float r, float g, float b, int skyLight, int blockLight) {
    SpanWireCableGeometry.emitCappedTube(buffer, at.add(0.0, FITTING_HALF_HEIGHT, 0.0),
        at.subtract(0.0, FITTING_HALF_HEIGHT, 0.0), origin, radius, r, g, b, skyLight,
        blockLight);
  }

  private static double horizontal(Vec3d a, Vec3d b) {
    final double dx = a.x - b.x;
    final double dz = a.z - b.z;
    return Math.sqrt(dx * dx + dz * dz);
  }

  @Override
  public boolean isGlobalRenderer(TileEntitySignalClusterPedestal te) {
    return false;
  }
}
