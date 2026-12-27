package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmSharedDisplayLists;
import com.micatechnologies.minecraft.csm.codeutils.RenderHelper;
import java.util.List;
import net.minecraft.client.renderer.BufferBuilder;

/**
 * Renders the portable variable speed limit sign: the panel with its LED screen on a trailer, and
 * the legend.
 */
public class TileEntityPortableSpeedLimitRenderer
    extends AbstractTrailerSignRenderer<TileEntityVariableSpeedLimit> {

  // Sign panel — narrower and taller than the DMS for a speed limit sign shape
  private static final float SIGN_WIDTH = 27.0f;
  private static final float SIGN_HEIGHT = 36.0f;

  // Mast
  private static final float MAST_HEIGHT = 24.0f;

  private static final float SIGN_BOTTOM = TRAILER_TOP + MAST_HEIGHT;
  private static final float SIGN_TOP = SIGN_BOTTOM + SIGN_HEIGHT;

  // Sign face zones: upper "SPEED LIMIT" text area, lower speed number area
  private static final float SIGN_DIVIDER_Y = SIGN_BOTTOM + SIGN_HEIGHT * 0.42f;

  private static final float SCREEN_INSET = 2.25f;

  private static final float[] COL_SIGN_BG = {0.85f, 0.85f, 0.85f, 1.0f};
  private static final float[] COL_SCREEN_WHITE = {0.95f, 0.95f, 0.95f, 1.0f};
  private static final float[] COL_SIGN_BORDER = {0.05f, 0.05f, 0.05f, 1.0f};

  private static final List<RenderHelper.Box> SIGN_BORDER_BOXES = box(
      CX - SIGN_WIDTH / 2 - SIGN_FRAME, SIGN_BOTTOM - SIGN_FRAME, CZ - SIGN_DEPTH / 2,
      CX + SIGN_WIDTH / 2 + SIGN_FRAME, SIGN_TOP + SIGN_FRAME, CZ + SIGN_DEPTH / 2);

  // Subtle gray sign background (full sign face — "SPEED LIMIT" area + behind screen)
  private static final List<RenderHelper.Box> SIGN_BG_BOXES = box(
      CX - SIGN_WIDTH / 2, SIGN_BOTTOM, CZ - SIGN_DEPTH / 2 - 0.05f,
      CX + SIGN_WIDTH / 2, SIGN_TOP, CZ - SIGN_DEPTH / 2 + 0.3f);

  // Bright white LED screen (inset from sign edges)
  private static final List<RenderHelper.Box> SIGN_SCREEN_BOXES = box(
      CX - SIGN_WIDTH / 2 + SCREEN_INSET, SIGN_BOTTOM + SCREEN_INSET,
      CZ - SIGN_DEPTH / 2 - 0.1f,
      CX + SIGN_WIDTH / 2 - SCREEN_INSET, SIGN_DIVIDER_Y - 1.0f,
      CZ - SIGN_DEPTH / 2 + 0.25f);

  private final SpeedLimitLegend legend = new SpeedLimitLegend("portable_speed",
      1.35f, (SIGN_BOTTOM + SIGN_DIVIDER_Y) / 2.0f, CZ - SIGN_DEPTH / 2 - 0.2f,
      0.82f, (SIGN_DIVIDER_Y + SIGN_TOP) / 2.0f, CZ - SIGN_DEPTH / 2 - 0.1f);

  public TileEntityPortableSpeedLimitRenderer() {
    super(new CsmSharedDisplayLists("portable_speed_limit_sign"), SIGN_WIDTH, SIGN_BOTTOM,
        SIGN_TOP);
  }

  @Override
  protected int trailerColor(TileEntityVariableSpeedLimit te) {
    return te.getTrailerColor();
  }

  @Override
  protected int signAngle(TileEntityVariableSpeedLimit te) {
    return te.getSignAngle();
  }

  @Override
  protected boolean hasFlashers(TileEntityVariableSpeedLimit te) {
    return te.getFlasherMode() != TileEntityVariableSpeedLimit.FLASHER_NONE;
  }

  @Override
  protected boolean flashersOn(TileEntityVariableSpeedLimit te) {
    return te.getFlasherMode() == TileEntityVariableSpeedLimit.FLASHER_ON;
  }

  /**
   * The border, the background and the screen, which is fullbright. The screen stays last, ahead
   * of any flasher housings: the legend inherits its lightmap when no flasher lens is drawn.
   */
  @Override
  protected void addPanel(BufferBuilder buf, int sky, int block) {
    addBoxes(buf, SIGN_BORDER_BOXES, COL_SIGN_BORDER, sky, block);
    addBoxes(buf, SIGN_BG_BOXES, COL_SIGN_BG, sky, block);
    addBoxes(buf, SIGN_SCREEN_BOXES, COL_SCREEN_WHITE, LIGHTMAP_FULLBRIGHT_SKY,
        LIGHTMAP_FULLBRIGHT_BLOCK);
  }

  @Override
  protected void drawText(TileEntityVariableSpeedLimit te) {
    legend.draw(te.getSpeedValue());
  }
}
