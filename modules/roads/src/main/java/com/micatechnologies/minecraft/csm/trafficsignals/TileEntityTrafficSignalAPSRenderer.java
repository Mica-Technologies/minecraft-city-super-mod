package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.trafficaccessories.GuideSignFontRenderer;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalAPS;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalAPSEuro;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import org.lwjgl.opengl.GL11;

/**
 * Draws the street name on a US push button's street-name plate (R10-3f to R10-3i), and nothing
 * else: the plate's face, with the drawing's sample name painted out, is baked into the button's
 * model like every other plate ({@link PushButtonPlateModels}).
 *
 * <p>Only a button with a street-name plate and a name set renders at all: its tile entity's
 * {@code shouldRenderInPass} turns every other one away before the frustum test, so binding this
 * renderer costs the thousands of plain buttons nothing. The name is drawn in the guide sign
 * font ({@link GuideSignFontRenderer}), in the drawing's ink, centred where the drawing's own
 * name was, at its cap height, widened by the face's stretch to match the words around it and
 * condensed to fit a long name ({@link PushButtonStreetNameLayout}). Its width is measured once
 * per name and kept on the tile entity. A name is a few dozen vertices, drawn straight, with no
 * display list: there is nothing worth caching for so few, and the light is in the vertices.</p>
 *
 * @since 2026.12
 */
public class TileEntityTrafficSignalAPSRenderer
    extends TileEntitySpecialRenderer<TileEntityTrafficSignalAPS> {

  /** A sixteenth of a block: the model's units. */
  private static final float PIXEL = 1.0f / 16.0f;

  @Override
  public void render(TileEntityTrafficSignalAPS te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {
    if (te == null || destroyStage >= 0 || te.getWorld() == null || !te.hasStreetNameToDraw()) {
      return;
    }
    // The performance mode's sign detail distance, as for every other sign legend
    double distanceSq = x * x + y * y + z * z;
    if (distanceSq > CsmPerformance.signDetailDistanceSq()) {
      return;
    }
    IBlockState state = te.getWorld().getBlockState(te.getPos());
    if (!(state.getBlock() instanceof AbstractBlockTrafficSignalAPS)
        || state.getBlock() instanceof AbstractBlockTrafficSignalAPSEuro
        || !state.getPropertyKeys().contains(BlockHorizontal.FACING)) {
      return;
    }
    PushButtonPlate plate = te.getPlate();
    String name = te.getStreetName();
    float unitWidth = te.getStreetNameUnitWidth();
    if (unitWidth < 0) {
      unitWidth = GuideSignFontRenderer.getStringWidth(name, 1.0f);
      te.setStreetNameUnitWidth(unitWidth);
    }
    if (unitWidth <= 0) {
      return;
    }
    float cap = PushButtonStreetNameLayout.capHeight(plate);
    float scaleX = PushButtonStreetNameLayout.scaleX(plate, unitWidth);

    int combined = te.getWorld().getCombinedLight(te.getPos(), 0);
    int sky = (combined >> 16) & 0xFFFF;
    int block = combined & 0xFFFF;

    GlStateManager.pushMatrix();
    GlStateManager.translate(x + 0.5, y, z + 0.5);
    GlStateManager.rotate(
        PushButtonStreetNameLayout.rotationFor(state.getValue(BlockHorizontal.FACING)), 0, 1, 0);
    GlStateManager.translate(-0.5, 0, -0.5);
    GlStateManager.scale(PIXEL, PIXEL, PIXEL);
    GlStateManager.translate(PushButtonStreetNameLayout.centreX(plate),
        PushButtonStreetNameLayout.centreY(plate),
        PushButtonStreetNameLayout.PLATE_FACE_Z - PushButtonStreetNameLayout.NAME_OFFSET);
    // Half a turn: +x is now the reader's right and +z toward the reader, the font's frame
    GlStateManager.rotate(180, 0, 1, 0);
    GlStateManager.scale(scaleX, 1.0f, 1.0f);

    GlStateManager.disableLighting();
    GlStateManager.disableCull();
    GlStateManager.enableBlend();
    GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    GlStateManager.depthMask(false);
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    GuideSignFontRenderer.drawString(name, -unitWidth * cap / 2.0f, 0.0f, 0.0f, cap,
        PushButtonPlate.NAME_INK, sky, block);
    // The vertex colours leave GL's colour at the ink without the state manager knowing
    GlStateManager.resetColor();
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    GlStateManager.depthMask(true);
    GlStateManager.disableBlend();
    GlStateManager.enableCull();
    GlStateManager.enableLighting();
    GlStateManager.popMatrix();
  }
}
