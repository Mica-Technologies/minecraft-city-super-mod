package com.micatechnologies.minecraft.csm.transit.conveyor;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Draws a status panel's three lines (state, items a minute, total) on its screen, lit as a
 * screen is (full brightness). Only within {@link #RANGE} blocks: past that the text is too small
 * to read, and the panel is its baked model alone.
 *
 * <p>The screen's place is {@code gen_transit_conveyors.py}'s ({@code PANEL_SCREEN_*}): change
 * one, change both.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class TileEntityConveyorStatusPanelRenderer
    extends TileEntitySpecialRenderer<TileEntityConveyorStatusPanel> {

  private static final double RANGE = 24;
  /** The screen's middle (x, y) and front (z), facing north, in sixteenths. */
  private static final float SCREEN_X = 8f;
  private static final float SCREEN_Y = 10.5f;
  private static final float SCREEN_Z = 10.9f;
  /** Font units to sixteenths. */
  private static final float TEXT_SCALE = 0.17f;

  private static final int GREEN = 0x5CFF7A;
  private static final int AMBER = 0xFFC23A;
  private static final int RED = 0xFF4A3A;
  private static final int WHITE = 0xE8EEF5;

  @Override
  public void render(TileEntityConveyorStatusPanel te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {
    if (te == null || te.getWorld() == null || x * x + y * y + z * z > RANGE * RANGE) {
      return;
    }
    IBlockState state = te.getWorld().getBlockState(te.getPos());
    if (!(state.getBlock() instanceof BlockConveyorStatusPanel)) {
      return;
    }
    EnumFacing facing = state.getValue(BlockConveyorStatusPanel.FACING);
    ConveyorLineStatus status = te.getStatus();
    ConveyorLineStatus.State s = status.getState();
    int colour = s == ConveyorLineStatus.State.RUNNING || s == ConveyorLineStatus.State.REVERSED
        ? GREEN : s == ConveyorLineStatus.State.ESTOP || s == ConveyorLineStatus.State.JAMMED
        ? RED : AMBER;
    FontRenderer font = getFontRenderer();
    if (font == null) {
      return;
    }
    float lastX = OpenGlHelper.lastBrightnessX;
    float lastY = OpenGlHelper.lastBrightnessY;
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240f, 240f);
    GlStateManager.pushMatrix();
    GlStateManager.translate(x + 0.5, y, z + 0.5);
    // the model's front (north) turned to face +z: its point (mx, my, mz) is
    // (8 - mx, my, 8 - mz) / 16 here, with the reader's right at +x
    GlStateManager.rotate(-facing.getHorizontalAngle(), 0F, 1F, 0F);
    GlStateManager.translate((8 - SCREEN_X) / 16.0, SCREEN_Y / 16.0, (8 - SCREEN_Z) / 16.0);
    float k = TEXT_SCALE / 16f;
    GlStateManager.scale(k, -k, k);
    GlStateManager.disableLighting();
    GlStateManager.depthMask(false);
    String line1 = I18n.format("csm.conveyor.status." + s.key());
    String line2 = I18n.format("csm.conveyor.status.rate", status.getPerMinute());
    String line3 = I18n.format("csm.conveyor.status.total", status.getTotal());
    font.drawString(line1, -font.getStringWidth(line1) / 2, -14, colour);
    font.drawString(line2, -font.getStringWidth(line2) / 2, -3, WHITE);
    font.drawString(line3, -font.getStringWidth(line3) / 2, 8, WHITE);
    GlStateManager.depthMask(true);
    GlStateManager.enableLighting();
    GlStateManager.popMatrix();
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
  }
}
