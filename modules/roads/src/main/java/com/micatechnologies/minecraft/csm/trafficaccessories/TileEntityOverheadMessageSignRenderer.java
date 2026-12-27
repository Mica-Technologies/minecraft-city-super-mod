package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmDisplayListCache;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.codeutils.CsmSharedDisplayLists;
import com.micatechnologies.minecraft.csm.codeutils.RenderHelper;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import java.util.List;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * Renderer for the overhead dynamic message sign.
 *
 * <p>The housing and the dark face, all in the white swatch, are compiled once per look into a list
 * shared by every sign that looks the same ({@link CsmSharedDisplayLists}), keyed on the housing
 * colour and the combined light, which stays in the vertices exactly as before (at most 256 lights
 * per look), and replayed under each sign's own facing. The pages stay live: their text cannot be
 * packed into a key, and a hash could collide and show another sign's message.
 * {@link CsmRenderToggles#sharedBakesPerFrame} draws the body per frame, for comparison.</p>
 */
public class TileEntityOverheadMessageSignRenderer
    extends AbstractPanelSignRenderer<TileEntityOverheadMessageSign> {

  // Sign housing dimensions (model units, 16 = 1 block)
  private static final float SIGN_WIDTH = 144.0f;
  private static final float SIGN_HEIGHT = 64.02f;
  private static final float SIGN_DEPTH = 20.0f;
  private static final float SIGN_FRAME = 2.0f;

  private static final float TEXT_SCALE = 1.55f;

  // Vertical positioning: centered on block
  private static final float CY = 8.0f;
  private static final float SIGN_TOP = CY + SIGN_HEIGHT / 2.0f;
  private static final float SIGN_BOTTOM = CY - SIGN_HEIGHT / 2.0f;

  // Z positioning: housing extends from front to back edge of block (Z=16)
  private static final float BACK_Z = 16.0f;
  private static final float FACE_Z = BACK_Z - SIGN_DEPTH;
  private static final float FACE_FRONT = FACE_Z - SIGN_FRAME - 0.1f;

  private static final float[] COL_SIGN_FACE = {0.06f, 0.06f, 0.06f, 1.0f};

  // Frame (slightly larger than housing)
  private static final List<RenderHelper.Box> FRAME_BOX = box(
      CX - SIGN_WIDTH / 2 - SIGN_FRAME, SIGN_BOTTOM - SIGN_FRAME, FACE_Z - SIGN_FRAME,
      CX + SIGN_WIDTH / 2 + SIGN_FRAME, SIGN_TOP + SIGN_FRAME, BACK_Z + SIGN_FRAME);

  // Main housing body
  private static final List<RenderHelper.Box> HOUSING_BOX = box(
      CX - SIGN_WIDTH / 2, SIGN_BOTTOM, FACE_Z, CX + SIGN_WIDTH / 2, SIGN_TOP, BACK_Z);

  private static final List<RenderHelper.Box> FACE_BOX = box(
      CX - SIGN_WIDTH / 2 + 1.0f, SIGN_BOTTOM + 1.0f, FACE_FRONT - 0.3f,
      CX + SIGN_WIDTH / 2 - 1.0f, SIGN_TOP - 1.0f, FACE_FRONT);

  /** The housing and face, in the white swatch. Key, see {@link #bodyKey}. */
  private static final CsmSharedDisplayLists BODY_LISTS =
      new CsmSharedDisplayLists("overhead_message_body");

  @Override
  protected void drawSign(TileEntityOverheadMessageSign te, int combinedLight) {
    TrafficSignalBodyColor color = te.getHousingColor();
    boolean bake = !CsmRenderToggles.sharedBakesPerFrame;
    long key = bodyKey(color, combinedLight);
    if (!bake || !BODY_LISTS.call(key)) {
      int list = bake ? BODY_LISTS.begin(key) : CsmDisplayListCache.NO_LIST;
      drawBody(color, combinedLight);
      BODY_LISTS.end(list);
    }

    MessageSignText.draw(te, CY, FACE_Z - SIGN_FRAME - 0.5f, TEXT_SCALE);
  }

  /**
   * Packs everything the housing and face depend on. Facing is not in it: it is the matrix the
   * list is replayed under.
   *
   * <pre>
   *  bits  0-31  combined light, as getCombinedLight returns it (sky in the high half)
   *  bits 32-39  housing colour ordinal
   * </pre>
   */
  private static long bodyKey(TrafficSignalBodyColor color, int combinedLight) {
    return (combinedLight & 0xFFFFFFFFL)
        | ((long) (color.ordinal() & 0xFF) << 32);
  }

  /**
   * Draws the frame, the housing body and the face in one draw, in the order they were once drawn
   * one by one. All opaque, all world lit and in one texture, so one draw changes no pixel.
   * Geometry only: the caller binds the texture and owns every GL state.
   */
  private static void drawBody(TrafficSignalBodyColor color, int combinedLight) {
    int skyLight = (combinedLight >> 16) & 0xFFFF;
    int blockLight = combinedLight & 0xFFFF;

    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);

    RenderHelper.addBoxesToBufferLit(FRAME_BOX, buf,
        color.getRed() * 0.85f, color.getGreen() * 0.85f, color.getBlue() * 0.85f, 1.0f,
        0, 0, 0, skyLight, blockLight);

    RenderHelper.addBoxesToBufferLit(HOUSING_BOX, buf,
        color.getRed(), color.getGreen(), color.getBlue(), 1.0f, 0, 0, 0,
        skyLight, blockLight);

    addBoxes(buf, FACE_BOX, COL_SIGN_FACE, skyLight, blockLight);

    tess.draw();
  }
}
