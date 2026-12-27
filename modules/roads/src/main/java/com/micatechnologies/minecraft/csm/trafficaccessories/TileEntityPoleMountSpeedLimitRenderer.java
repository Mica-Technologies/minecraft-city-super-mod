package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmSharedDisplayLists;

/**
 * Renderer for {@link BlockPoleMountSpeedLimitSign}. Re-uses the overhead speed-limit
 * sign's two-zone face layout ("SPEED LIMIT" label over a fullbright LED screen
 * showing the digits) but at the smaller panel proportions of the portable trailer
 * variant. The panel's back face sits flush against the rear face of the placed
 * cell so it visually mounts directly to whatever pole/block sits behind it — no
 * bracket geometry of its own.
 */
public class TileEntityPoleMountSpeedLimitRenderer
    extends AbstractHousedSpeedLimitRenderer<TileEntityPoleMountSpeedLimit> {

  // Sign panel — matches the portable trailer's panel dimensions (3:4 aspect)
  private static final float SIGN_WIDTH = 27.0f;
  private static final float SIGN_HEIGHT = 36.0f;
  private static final float SIGN_DEPTH = 3.0f;
  private static final float SIGN_FRAME = 1.5f;

  // CZ is pushed back so the panel's back face is exactly at Z=16 (the cell's rear face) — the
  // sign mounts directly to whatever block sits behind, no separate bracket geometry.
  //   CZ = 16 - SIGN_DEPTH/2  →  14.5
  private static final float CZ = 14.5f;

  // Vertical positioning: panel centered on block
  private static final float CY = 8.0f;
  private static final float SIGN_TOP = CY + SIGN_HEIGHT / 2.0f;
  private static final float SIGN_BOTTOM = CY - SIGN_HEIGHT / 2.0f;

  // Sign face zones: upper "SPEED LIMIT" area, lower speed number area (matches the
  // portable / overhead variants).
  private static final float SIGN_DIVIDER_Y = SIGN_BOTTOM + SIGN_HEIGHT * 0.42f;

  private static final float SCREEN_INSET = 2.25f;

  public TileEntityPoleMountSpeedLimitRenderer() {
    super(new CsmSharedDisplayLists("pole_speed_panel"),
        box(CX - SIGN_WIDTH / 2 - SIGN_FRAME, SIGN_BOTTOM - SIGN_FRAME, CZ - SIGN_DEPTH / 2,
            CX + SIGN_WIDTH / 2 + SIGN_FRAME, SIGN_TOP + SIGN_FRAME, CZ + SIGN_DEPTH / 2),
        box(CX - SIGN_WIDTH / 2, SIGN_BOTTOM, CZ - SIGN_DEPTH / 2 - 0.05f,
            CX + SIGN_WIDTH / 2, SIGN_TOP, CZ - SIGN_DEPTH / 2 + 0.3f),
        box(CX - SIGN_WIDTH / 2 + SCREEN_INSET, SIGN_BOTTOM + SCREEN_INSET,
            CZ - SIGN_DEPTH / 2 - 0.1f,
            CX + SIGN_WIDTH / 2 - SCREEN_INSET, SIGN_DIVIDER_Y - 1.0f,
            CZ - SIGN_DEPTH / 2 + 0.25f),
        new SpeedLimitLegend("pole_speed",
            1.35f, (SIGN_BOTTOM + SIGN_DIVIDER_Y) / 2.0f, CZ - SIGN_DEPTH / 2 - 0.2f,
            0.82f, (SIGN_DIVIDER_Y + SIGN_TOP) / 2.0f, CZ - SIGN_DEPTH / 2 - 0.1f));
  }
}
