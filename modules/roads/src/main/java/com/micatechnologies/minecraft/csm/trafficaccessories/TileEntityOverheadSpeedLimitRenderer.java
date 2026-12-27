package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmSharedDisplayLists;
import com.micatechnologies.minecraft.csm.codeutils.RenderHelper;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import java.util.List;
import net.minecraft.client.renderer.BufferBuilder;

/** Renderer for the overhead speed limit sign. */
public class TileEntityOverheadSpeedLimitRenderer
    extends AbstractHousedSpeedLimitRenderer<TileEntityOverheadSpeedLimit> {

  // Sign dimensions: proportions matched to portable speed limit sign (3:4 aspect)
  private static final float SIGN_WIDTH = 48.0f;
  private static final float SIGN_HEIGHT = 64.0f;
  private static final float SIGN_DEPTH = 12.0f;
  private static final float SIGN_FRAME = 2.0f;

  // Vertical positioning: centered on block
  private static final float CY = 8.0f;
  private static final float SIGN_TOP = CY + SIGN_HEIGHT / 2.0f;
  private static final float SIGN_BOTTOM = CY - SIGN_HEIGHT / 2.0f;

  // Z positioning: housing extends from front to back edge of block (Z=16)
  private static final float BACK_Z = 16.0f;
  private static final float FACE_Z = BACK_Z - SIGN_DEPTH;
  private static final float FACE_FRONT = FACE_Z - SIGN_FRAME - 0.1f;

  // Sign face zones: upper "SPEED LIMIT" area, lower speed number area (same 42% split as portable)
  private static final float SIGN_DIVIDER_Y = SIGN_BOTTOM + SIGN_HEIGHT * 0.42f;

  private static final float SCREEN_INSET = 4.0f;

  private static final List<RenderHelper.Box> FRAME_BOX = box(
      CX - SIGN_WIDTH / 2 - 0.5f, SIGN_BOTTOM - 0.5f, FACE_Z - 0.5f,
      CX + SIGN_WIDTH / 2 + 0.5f, SIGN_TOP + 0.5f, BACK_Z + 0.5f);

  private static final List<RenderHelper.Box> HOUSING_BOX = box(
      CX - SIGN_WIDTH / 2, SIGN_BOTTOM, FACE_Z, CX + SIGN_WIDTH / 2, SIGN_TOP, BACK_Z);

  public TileEntityOverheadSpeedLimitRenderer() {
    super(new CsmSharedDisplayLists("overhead_speed_body"),
        box(CX - SIGN_WIDTH / 2 - SIGN_FRAME, SIGN_BOTTOM - SIGN_FRAME, FACE_Z - SIGN_FRAME,
            CX + SIGN_WIDTH / 2 + SIGN_FRAME, SIGN_TOP + SIGN_FRAME, BACK_Z + SIGN_FRAME),
        box(CX - SIGN_WIDTH / 2 + 1.0f, SIGN_BOTTOM + 1.0f, FACE_FRONT - 0.3f,
            CX + SIGN_WIDTH / 2 - 1.0f, SIGN_TOP - 1.0f, FACE_FRONT),
        box(CX - SIGN_WIDTH / 2 + SCREEN_INSET, SIGN_BOTTOM + SCREEN_INSET, FACE_FRONT - 0.4f,
            CX + SIGN_WIDTH / 2 - SCREEN_INSET, SIGN_DIVIDER_Y - 1.0f, FACE_FRONT - 0.1f),
        // Text (scaled from portable: 1.35 * 1.778, 0.71 * 1.778)
        new SpeedLimitLegend("overhead_speed",
            2.4f, (SIGN_BOTTOM + 1.0f + SIGN_DIVIDER_Y) / 2.0f, FACE_Z - SIGN_FRAME - 0.6f,
            1.45f, (SIGN_DIVIDER_Y + SIGN_TOP - 1.0f) / 2.0f, FACE_Z - SIGN_FRAME - 0.5f));
  }

  @Override
  protected void addHousing(BufferBuilder buf, TrafficSignalBodyColor color, int sky, int block) {
    RenderHelper.addBoxesToBufferLit(FRAME_BOX, buf,
        color.getRed() * 0.85f, color.getGreen() * 0.85f, color.getBlue() * 0.85f, 1.0f,
        0, 0, 0, sky, block);
    RenderHelper.addBoxesToBufferLit(HOUSING_BOX, buf,
        color.getRed(), color.getGreen(), color.getBlue(), 1.0f, 0, 0, 0, sky, block);
  }
}
