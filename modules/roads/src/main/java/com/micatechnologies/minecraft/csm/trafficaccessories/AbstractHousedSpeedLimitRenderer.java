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
 * Renders the speed limit signs that hang in a housing: a "SPEED LIMIT" label over a fullbright LED
 * screen showing the digits, or the whole face lit in full-screen mode.
 *
 * <p>Nothing here animates. The housing and face, all in the white swatch, are compiled once per
 * look into a list shared by every sign that looks the same ({@link CsmSharedDisplayLists}), keyed
 * on the housing colour, the full-screen setting and the combined light, which stays in the
 * vertices exactly as before (at most 256 lights per look), and replayed under each sign's own
 * facing. {@link CsmRenderToggles#sharedBakesPerFrame} draws it per frame, for comparison.</p>
 *
 * @param <T> the sign's tile entity
 */
abstract class AbstractHousedSpeedLimitRenderer<T extends TileEntityOverheadSpeedLimit>
    extends AbstractPanelSignRenderer<T> {

  private static final float[] COL_SIGN_BG = {0.85f, 0.85f, 0.85f, 1.0f};
  private static final float[] COL_SCREEN_WHITE = {0.95f, 0.95f, 0.95f, 1.0f};

  private final CsmSharedDisplayLists bodyLists;
  private final List<RenderHelper.Box> borderBox;
  private final List<RenderHelper.Box> faceBox;
  private final List<RenderHelper.Box> screenBox;
  private final SpeedLimitLegend legend;

  /**
   * Constructs the renderer.
   *
   * @param bodyLists the store for the housing and face's lists. Key, see {@link #bodyKey}
   * @param borderBox the housing-coloured border round the face
   * @param faceBox   the whole face
   * @param screenBox the inset LED screen for the digits
   * @param legend    what the sign says
   */
  AbstractHousedSpeedLimitRenderer(CsmSharedDisplayLists bodyLists,
      List<RenderHelper.Box> borderBox, List<RenderHelper.Box> faceBox,
      List<RenderHelper.Box> screenBox, SpeedLimitLegend legend) {
    this.bodyLists = bodyLists;
    this.borderBox = borderBox;
    this.faceBox = faceBox;
    this.screenBox = screenBox;
    this.legend = legend;
  }

  /** Adds what the housing has behind its border: nothing, unless overridden. */
  protected void addHousing(BufferBuilder buf, TrafficSignalBodyColor color, int sky, int block) {
  }

  @Override
  protected void drawSign(T te, int combinedLight) {
    boolean fullScreen = te.isFullScreen();
    TrafficSignalBodyColor color = te.getHousingColor();

    boolean bake = !CsmRenderToggles.sharedBakesPerFrame;
    long key = bodyKey(color, fullScreen, combinedLight);
    if (!bake || !bodyLists.call(key)) {
      int list = bake ? bodyLists.begin(key) : CsmDisplayListCache.NO_LIST;
      drawBody(color, fullScreen, combinedLight);
      bodyLists.end(list);
    }

    legend.draw(te.getSpeedValue());
  }

  /**
   * Packs everything the housing and face depend on. Facing is not in it: it is the matrix the
   * list is replayed under.
   *
   * <pre>
   *  bits  0-31  combined light, as getCombinedLight returns it (sky in the high half)
   *  bit  32     full screen
   *  bits 33-40  housing colour ordinal
   * </pre>
   */
  private static long bodyKey(TrafficSignalBodyColor color, boolean fullScreen,
      int combinedLight) {
    return (combinedLight & 0xFFFFFFFFL)
        | ((fullScreen ? 1L : 0L) << 32)
        | ((long) (color.ordinal() & 0xFF) << 33);
  }

  /**
   * Draws the housing and face in one draw, in the order they were once drawn one by one: border,
   * housing, face, then the inset screen. All opaque and in one texture, so one draw changes no
   * pixel. The screen stays last, so the lightmap the legend inherits after it is the same.
   * Geometry only: the caller binds the texture and owns every GL state.
   */
  private void drawBody(TrafficSignalBodyColor color, boolean fullScreen, int combinedLight) {
    int sky = (combinedLight >> 16) & 0xFFFF;
    int block = combinedLight & 0xFFFF;

    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);

    RenderHelper.addBoxesToBufferLit(borderBox, buf,
        color.getRed() * 0.7f, color.getGreen() * 0.7f, color.getBlue() * 0.7f, 1.0f,
        0, 0, 0, sky, block);
    addHousing(buf, color, sky, block);

    // Full-screen mode lights the entire face fullbright; otherwise the housing/border
    // takes world ambient light and only the inset screen panel is fullbright.
    if (fullScreen) {
      addBoxes(buf, faceBox, COL_SCREEN_WHITE, LIGHTMAP_FULLBRIGHT_SKY,
          LIGHTMAP_FULLBRIGHT_BLOCK);
    } else {
      addBoxes(buf, faceBox, COL_SIGN_BG, sky, block);
      addBoxes(buf, screenBox, COL_SCREEN_WHITE, LIGHTMAP_FULLBRIGHT_SKY,
          LIGHTMAP_FULLBRIGHT_BLOCK);
    }

    tess.draw();
  }
}
