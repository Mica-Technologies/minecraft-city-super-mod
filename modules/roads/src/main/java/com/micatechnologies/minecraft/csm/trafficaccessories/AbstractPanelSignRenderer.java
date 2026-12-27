package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.RenderHelper;
import com.micatechnologies.minecraft.csm.codeutils.RotationUtils;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Renders a message or speed limit sign: turns to the sign's facing, sets the state and the white
 * swatch its boxes are drawn in, and hands over to {@link #drawSign} in model units (16 to a
 * block), facing north.
 *
 * @param <T> the sign's tile entity
 */
abstract class AbstractPanelSignRenderer<T extends TileEntity>
    extends TileEntitySpecialRenderer<T> {

  static final float CX = 8.0f;

  static final int LIGHTMAP_FULLBRIGHT_SKY = 240;
  static final int LIGHTMAP_FULLBRIGHT_BLOCK = 240;

  private static final ResourceLocation WHITE_TEXTURE =
      new ResourceLocation("csm", "textures/blocks/white1px.png");

  @Override
  public final void render(T te, double x, double y, double z, float partialTicks,
      int destroyStage, float alpha) {
    if (te == null || te.getWorld() == null) {
      return;
    }

    // A tile entity can outlive its block by a frame or more on a multiplayer client (the block
    // change arrives before the tile entity's removal), leaving air with no FACING to read.
    IBlockState blockState = te.getWorld().getBlockState(te.getPos());
    if (!blockState.getPropertyKeys().contains(BlockHorizontal.FACING)) {
      return;
    }

    GlStateManager.pushMatrix();
    GlStateManager.translate(x, y + lift(te), z);
    GlStateManager.translate(0.5, 0.0, 0.5);
    GlStateManager.rotate(RotationUtils.getAngleFromNorth(
        blockState.getValue(BlockHorizontal.FACING)) + turn(te), 0, 1, 0);
    GlStateManager.translate(-0.5, 0.0, -0.5);
    GlStateManager.scale(0.0625, 0.0625, 0.0625);

    GlStateManager.disableLighting();
    GlStateManager.disableCull();
    GlStateManager.enableBlend();
    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    // Bind 1x1 white texture instead of disableTexture2D — shaders ignore disableTexture2D. Bound
    // outside any list, every frame: a bind inside a list may never be recorded.
    Minecraft.getMinecraft().getTextureManager().bindTexture(WHITE_TEXTURE);

    drawSign(te, te.getWorld().getCombinedLight(te.getPos(), 0));

    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    GlStateManager.enableLighting();
    GlStateManager.enableCull();
    GlStateManager.disableBlend();

    GlStateManager.popMatrix();
  }

  /** How far the sign is raised from its cell, in blocks. */
  protected double lift(T te) {
    return 0.0;
  }

  /** How far the sign is turned from its facing, in degrees. */
  protected float turn(T te) {
    return 0.0f;
  }

  /**
   * Draws the sign. The white swatch is bound on entry.
   *
   * @param te            the sign
   * @param combinedLight the light at the sign, as {@code getCombinedLight} returns it
   */
  protected abstract void drawSign(T te, int combinedLight);

  static List<RenderHelper.Box> box(float x0, float y0, float z0, float x1, float y1, float z1) {
    return Collections.singletonList(
        new RenderHelper.Box(new float[]{x0, y0, z0}, new float[]{x1, y1, z1}));
  }

  static void addBoxes(BufferBuilder buf, List<RenderHelper.Box> boxes, float[] rgba, int sky,
      int block) {
    RenderHelper.addBoxesToBufferLit(boxes, buf, rgba[0], rgba[1], rgba[2], rgba[3], 0, 0, 0,
        sky, block);
  }
}
