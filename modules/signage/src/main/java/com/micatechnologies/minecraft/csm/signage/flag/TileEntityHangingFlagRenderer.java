package com.micatechnologies.minecraft.csm.signage.flag;

import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.codeutils.light.CsmLightupAir;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * Draws a hanging flag's cloth below its rod: one textured sheet, seen from both sides (the back
 * is the front mirrored, as a real flag's is), at the mount's own light.
 *
 * <p>The cloth sways, slowly and a little, more at the foot than at the rod and each flag out of
 * step with the next, so a row is not a chorus line. It is {@value #ROWS} strips of
 * {@value #COLS} quads drawn straight from the tessellator: there is nothing to cache, since a
 * swaying cloth is new every frame and a still one is cheaper to draw than a list is to look up.
 * On the Low performance preset, and past {@link #SWAY_RANGE_SQ}, it hangs still and is drawn as
 * a single quad.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class TileEntityHangingFlagRenderer
    extends TileEntitySpecialRenderer<TileEntityHangingFlag> {

  private static final int ROWS = 10;
  private static final int COLS = 3;

  /** The cloth's top, in blocks up the mount cell: the underside of the rod. */
  private static final float TOP = 14.4f / 16f;
  /** How far the foot swings, as a part of the cloth's height. */
  private static final float SWAY = 0.022f;
  /** Radians a tick: one swing in about six seconds. */
  private static final float SPEED = 0.052f;
  /** No sway past this distance (48 blocks), squared. */
  private static final double SWAY_RANGE_SQ = 48.0 * 48.0;

  /** The farthest a ceiling may be above the mount for the cables to reach it, in blocks. */
  static final int MAX_DROP = 12;
  /** Ticks between looks at what is above the mount. */
  private static final int DROP_CHECK_TICKS = 40;
  /** The rod's top, in blocks above the cloth's; half a cable's width. */
  private static final float ROD_TOP = 1.2f / 16f;
  private static final float CABLE = 0.02f;

  @Override
  public void render(TileEntityHangingFlag te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {
    if (te == null || te.getWorld() == null) {
      return;
    }
    BlockPos pos = te.getPos();
    net.minecraft.block.state.IBlockState state = te.getWorld().getBlockState(pos);
    if (!(state.getBlock() instanceof BlockHangingFlag)) {
      return;
    }
    boolean large = ((BlockHangingFlag) state.getBlock()).isLarge();
    EnumFacing facing = state.getValue(BlockHangingFlag.FACING);
    float w = large ? BlockHangingFlag.LARGE_WIDTH : BlockHangingFlag.SMALL_WIDTH;
    float h = large ? BlockHangingFlag.LARGE_HEIGHT : BlockHangingFlag.SMALL_HEIGHT;

    GlStateManager.pushMatrix();
    GlStateManager.translate(x + 0.5, y + TOP, z + 0.5);
    // Turned so the flag's front (the way the block faces) is +z here and its observer's right
    // is +x: the hoist, the sheet's left edge, goes at -x.
    GlStateManager.rotate(-facing.getHorizontalAngle(), 0F, 1F, 0F);
    GlStateManager.disableLighting();
    GlStateManager.disableCull();
    GlStateManager.disableBlend();
    GlStateManager.enableTexture2D();
    GlStateManager.color(1f, 1f, 1f, 1f);

    int drop = drop(te);
    if (drop > 0) {
      cables(w, drop);
    }
    float[] uv = bind(te);
    boolean sway = CsmPerformance.mode() != CsmPerformance.Mode.LOW
        && x * x + y * y + z * z < SWAY_RANGE_SQ;
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
    if (sway) {
      float t = (te.getWorld().getTotalWorldTime() % 1_000_000L + partialTicks) * SPEED
          + phase(pos);
      cloth(buf, w, h, uv, t);
    } else {
      float x0 = -w / 2f;
      buf.pos(x0, -h, 0).tex(uv[0], uv[3]).color(240, 240, 240, 255).endVertex();
      buf.pos(x0 + w, -h, 0).tex(uv[2], uv[3]).color(240, 240, 240, 255).endVertex();
      buf.pos(x0 + w, 0, 0).tex(uv[2], uv[1]).color(240, 240, 240, 255).endVertex();
      buf.pos(x0, 0, 0).tex(uv[0], uv[1]).color(240, 240, 240, 255).endVertex();
    }
    tess.draw();

    GlStateManager.enableCull();
    GlStateManager.enableLighting();
    GlStateManager.popMatrix();
  }

  /**
   * How many open cells are between the mount and the ceiling: none when the flag is hung
   * straight under a block, as it mostly is. Light-up air counts as open, so a bright hall's
   * flags do not hang from nothing. Looked at every {@value #DROP_CHECK_TICKS} ticks.
   */
  private static int drop(TileEntityHangingFlag te) {
    long now = te.getWorld().getTotalWorldTime();
    if (te.clientDropTick < 0 || now - te.clientDropTick >= DROP_CHECK_TICKS
        || now < te.clientDropTick) {
      te.clientDropTick = now;
      int n = 0;
      BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(te.getPos());
      while (n <= MAX_DROP) {
        at.setY(te.getPos().getY() + 1 + n);
        if (!CsmLightupAir.isOpen(te.getWorld(), at)) {
          break;
        }
        n++;
      }
      // nothing above within reach: the flag hangs from its rod alone
      te.clientDrop = n > MAX_DROP ? 0 : n;
    }
    return te.clientDrop;
  }

  /** Two cables from the rod up to the ceiling, each a pair of crossed dark strips. */
  private static void cables(float w, int drop) {
    GlStateManager.disableTexture2D();
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
    float y0 = ROD_TOP;
    float y1 = 1f - TOP + drop;
    for (int side = -1; side <= 1; side += 2) {
      float cx = side * w * 0.36f;
      strip(buf, cx - CABLE, 0, cx + CABLE, 0, y0, y1);
      strip(buf, cx, -CABLE, cx, CABLE, y0, y1);
    }
    tess.draw();
    GlStateManager.enableTexture2D();
  }

  private static void strip(BufferBuilder buf, float xa, float za, float xb, float zb, float y0,
      float y1) {
    buf.pos(xa, y0, za).color(58, 60, 64, 255).endVertex();
    buf.pos(xb, y0, zb).color(58, 60, 64, 255).endVertex();
    buf.pos(xb, y1, zb).color(58, 60, 64, 255).endVertex();
    buf.pos(xa, y1, za).color(58, 60, 64, 255).endVertex();
  }

  /** Binds the flag's texture and returns its rectangle. */
  private static float[] bind(TileEntityHangingFlag te) {
    String custom = te.getCustom();
    if (!custom.isEmpty()) {
      if (!custom.equals(te.clientDesignText)) {
        te.clientDesign = FlagDesign.parse(custom);
        te.clientDesignText = custom;
      }
      if (te.clientDesign != null) {
        return FlagTextures.bindCustom(te.clientDesign);
      }
    }
    return FlagTextures.bindPreset(te.getPreset());
  }

  /** A flag's own place in the swing, from where it hangs. */
  private static float phase(BlockPos pos) {
    return (MathHelper.getPositionRandom(pos) & 0xFFFF) / 65535f * 6.2832f;
  }

  /** How far a point of the cloth is from hanging straight, in blocks. */
  private static float offset(float u, float v, float h, float t) {
    // nothing at the rod, most at the foot; a slow swing with a faster, smaller ripple on it
    float reach = SWAY * h * v * (0.35f + 0.65f * v);
    return reach * (MathHelper.sin(t - 2.4f * v + 0.7f * u)
        + 0.35f * MathHelper.sin(2.3f * t - 5.1f * v - 1.9f * u));
  }

  private static void cloth(BufferBuilder buf, float w, float h, float[] uv, float t) {
    float x0 = -w / 2f;
    for (int r = 0; r < ROWS; r++) {
      float v0 = (float) r / ROWS;
      float v1 = (float) (r + 1) / ROWS;
      for (int c = 0; c < COLS; c++) {
        float u0 = (float) c / COLS;
        float u1 = (float) (c + 1) / COLS;
        float z00 = offset(u0, v0, h, t);
        float z10 = offset(u1, v0, h, t);
        float z01 = offset(u0, v1, h, t);
        float z11 = offset(u1, v1, h, t);
        // lit by how the strip leans: a fold toward the observer is a little brighter
        float lean = ((z01 + z11) - (z00 + z10)) / (2f * (v1 - v0) * h);
        int shade = (int) (236f + MathHelper.clamp(lean * 900f, -34f, 19f));
        float tu0 = uv[0] + (uv[2] - uv[0]) * u0;
        float tu1 = uv[0] + (uv[2] - uv[0]) * u1;
        float tv0 = uv[1] + (uv[3] - uv[1]) * v0;
        float tv1 = uv[1] + (uv[3] - uv[1]) * v1;
        buf.pos(x0 + u0 * w, -v1 * h, z01).tex(tu0, tv1).color(shade, shade, shade, 255)
            .endVertex();
        buf.pos(x0 + u1 * w, -v1 * h, z11).tex(tu1, tv1).color(shade, shade, shade, 255)
            .endVertex();
        buf.pos(x0 + u1 * w, -v0 * h, z10).tex(tu1, tv0).color(shade, shade, shade, 255)
            .endVertex();
        buf.pos(x0 + u0 * w, -v0 * h, z00).tex(tu0, tv0).color(shade, shade, shade, 255)
            .endVertex();
      }
    }
  }
}
