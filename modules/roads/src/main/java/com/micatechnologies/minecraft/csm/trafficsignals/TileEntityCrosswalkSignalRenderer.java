package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import org.lwjgl.opengl.GL11;

/**
 * TESR (TileEntitySpecialRenderer) for crosswalk signal blocks. Renders the countdown timer
 * overlay using 7-segment digit geometry on the signal face, with color and visibility driven
 * by the crosswalk signal state.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class TileEntityCrosswalkSignalRenderer extends
    TileEntitySpecialRenderer<TileEntityCrosswalkSignal> {

  @Override
  public void render(TileEntityCrosswalkSignal te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {

    int countdown = te.getCurrentCountdown();
    if (countdown < 0) return;

    IBlockState state = te.getWorld().getBlockState(te.getPos());
    if (!(state.getBlock() instanceof BlockRetiringCrosswalkSignal)) return;

    BlockRetiringCrosswalkSignal block =
        (BlockRetiringCrosswalkSignal) state.getBlock();

    int color = state.getValue(AbstractBlockControllableSignal.COLOR);
    if (color != 1) return;

    float zOffset = block.getCountdownZOffset();
    if (zOffset < 0) return;

    float yCenter = block.getCountdownYCenter();
    EnumFacing facing = state.getValue(AbstractBlockControllableSignal.FACING);

    GlStateManager.pushMatrix();
    GlStateManager.translate((float) x + 0.5f, (float) y + yCenter, (float) z + 0.5f);

    float rot = 0;
    switch (facing) {
      case NORTH: rot = 180; break;
      case EAST:  rot = 90;  break;
      case SOUTH: rot = 0;   break;
      case WEST:  rot = -90; break;
      default: break;
    }
    GlStateManager.rotate(rot, 0, 1, 0);

    // Position at the display face surface with small epsilon to prevent z-fighting
    GlStateManager.translate(0, 0, zOffset + CountdownDigits.Z_EPSILON);

    GlStateManager.disableLighting();
    GlStateManager.depthMask(false);
    GlStateManager.enableBlend();
    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    // Bind a 1x1 white pixel texture instead of disableTexture2D — OptiFine shaders ignore
    // disableTexture2D and sample whatever was last bound, so we explicitly bind a known
    // texture and feed UV(0.5, 0.5) through the BLOCK vertex format below. The fullbright
    // lightmap is now baked per-vertex (instead of using OpenGlHelper.setLightmapTextureCoords
    // global state, which shaders ignore).
    Minecraft.getMinecraft().getTextureManager().bindTexture(
        SignalCabinetDrawing.WHITE_TEXTURE);

    // Cap at 99 for two-digit display
    int displayValue = Math.min(countdown, 99);
    String text = String.valueOf(displayValue);
    int numDigits = text.length();

    float totalWidth = numDigits * CountdownDigits.WIDTH
        + (numDigits - 1) * CountdownDigits.GAP;
    // Shift two-digit values slightly left so they don't crowd the signal edge
    float centerX = numDigits > 1 ? CountdownDigits.AREA_CENTER_X - 0.03f
        : CountdownDigits.AREA_CENTER_X;
    float startX = centerX - totalWidth / 2;

    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);

    for (int i = 0; i < numDigits; i++) {
      int digit = text.charAt(i) - '0';
      float dx = startX + i * (CountdownDigits.WIDTH + CountdownDigits.GAP);
      CountdownDigits.add(buf, digit, dx, -CountdownDigits.HEIGHT / 2, CountdownDigits.WIDTH,
          CountdownDigits.HEIGHT, 0, false, CountdownDigits.LIT);
    }

    tess.draw();

    GlStateManager.enableLighting();
    GlStateManager.depthMask(true);
    GlStateManager.disableBlend();

    GlStateManager.popMatrix();
  }
}
