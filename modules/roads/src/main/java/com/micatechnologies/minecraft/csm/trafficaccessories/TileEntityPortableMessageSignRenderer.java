package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmSharedDisplayLists;
import com.micatechnologies.minecraft.csm.codeutils.RenderHelper;
import java.util.List;
import net.minecraft.client.renderer.BufferBuilder;

/**
 * Renders the portable changeable message sign: the panel and the solar panel above it on their
 * trailer, and the page text.
 */
public class TileEntityPortableMessageSignRenderer
    extends AbstractTrailerSignRenderer<TileEntityPortableMessageSign> {

  private static final float SIGN_WIDTH = 66.0f;
  private static final float SIGN_HEIGHT = 33.0f;

  // Mast (vertical pole from trailer top to sign bottom)
  private static final float MAST_HEIGHT = 30.0f;

  private static final float SIGN_BOTTOM = TRAILER_TOP + MAST_HEIGHT;
  private static final float SIGN_TOP = SIGN_BOTTOM + SIGN_HEIGHT;
  private static final float SIGN_CENTER_Y = (SIGN_BOTTOM + SIGN_TOP) / 2.0f;

  // Solar panel (on top of sign)
  private static final float SOLAR_WIDTH = SIGN_WIDTH * 0.55f;
  private static final float SOLAR_DEPTH = 12.0f;
  private static final float SOLAR_THICKNESS = 0.75f;
  private static final float SOLAR_Y = SIGN_TOP + SIGN_FRAME + 3.0f;

  private static final float TEXT_SCALE = 0.975f;

  private static final float[] COL_SIGN_FACE = {0.06f, 0.06f, 0.06f, 1.0f};
  private static final float[] COL_SOLAR = {0.08f, 0.10f, 0.20f, 1.0f};

  // Frame (slightly larger than the face)
  private static final List<RenderHelper.Box> SIGN_FRAME_BOXES = box(
      CX - SIGN_WIDTH / 2 - SIGN_FRAME, SIGN_BOTTOM - SIGN_FRAME, CZ - SIGN_DEPTH / 2,
      CX + SIGN_WIDTH / 2 + SIGN_FRAME, SIGN_TOP + SIGN_FRAME, CZ + SIGN_DEPTH / 2);

  // Sign face (black, inset slightly from frame)
  private static final List<RenderHelper.Box> SIGN_FACE_BOXES = box(
      CX - SIGN_WIDTH / 2, SIGN_BOTTOM, CZ - SIGN_DEPTH / 2 - 0.05f,
      CX + SIGN_WIDTH / 2, SIGN_TOP, CZ - SIGN_DEPTH / 2 + 0.3f);

  // Solar panel bracket (small post above sign)
  private static final List<RenderHelper.Box> SOLAR_BRACKET_BOXES = box(
      CX - 1.0f, SIGN_TOP + SIGN_FRAME, CZ - 1.0f,
      CX + 1.0f, SOLAR_Y, CZ + 1.0f);

  private static final List<RenderHelper.Box> SOLAR_PANEL_BOXES = box(
      CX - SOLAR_WIDTH / 2, SOLAR_Y, CZ - SOLAR_DEPTH / 2,
      CX + SOLAR_WIDTH / 2, SOLAR_Y + SOLAR_THICKNESS, CZ + SOLAR_DEPTH / 2);

  public TileEntityPortableMessageSignRenderer() {
    super(new CsmSharedDisplayLists("portable_message_sign"), SIGN_WIDTH, SIGN_BOTTOM, SIGN_TOP);
  }

  @Override
  protected int trailerColor(TileEntityPortableMessageSign te) {
    return te.getTrailerColor();
  }

  @Override
  protected int signAngle(TileEntityPortableMessageSign te) {
    return te.getSignAngle();
  }

  @Override
  protected boolean hasFlashers(TileEntityPortableMessageSign te) {
    return te.getFlasherMode() != TileEntityPortableMessageSign.FLASHER_NONE;
  }

  @Override
  protected boolean flashersOn(TileEntityPortableMessageSign te) {
    return te.getFlasherMode() == TileEntityPortableMessageSign.FLASHER_ON;
  }

  @Override
  protected void addPanel(BufferBuilder buf, int sky, int block) {
    addBoxes(buf, SIGN_FRAME_BOXES, COL_FRAME, sky, block);
    addBoxes(buf, SIGN_FACE_BOXES, COL_SIGN_FACE, sky, block);
    addBoxes(buf, SOLAR_BRACKET_BOXES, COL_FRAME, sky, block);
    addBoxes(buf, SOLAR_PANEL_BOXES, COL_SOLAR, sky, block);
  }

  @Override
  protected void drawText(TileEntityPortableMessageSign te) {
    MessageSignText.draw(te, SIGN_CENTER_Y, CZ - SIGN_DEPTH / 2 - 0.1f, TEXT_SCALE);
  }
}
