package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.Test;

/** The main plate stops where an add-on plate starts, for both add-ons and every facing. */
class BackplateAddOnTrimTest {

  private static final EnumFacing[] FACINGS =
      {EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST};

  /** A front-face quad given north-facing in model units, turned to a facing. */
  private static BakedQuad quad(EnumFacing facing, float x0, float y0, float x1, float y1) {
    final float[][] corners = {{x0, y0}, {x0, y1}, {x1, y1}, {x1, y0}};
    final int[] data = new int[28];
    for (int v = 0; v < 4; v++) {
      float x = corners[v][0] / 16.0f - 0.5f;
      float z = 27.2f / 16.0f - 0.5f;
      for (EnumFacing f = EnumFacing.NORTH; f != facing; f = f.rotateY()) {
        final float turned = -z;
        z = x;
        x = turned;
      }
      data[v * 7] = Float.floatToRawIntBits(x + 0.5f);
      data[v * 7 + 1] = Float.floatToRawIntBits(corners[v][1] / 16.0f);
      data[v * 7 + 2] = Float.floatToRawIntBits(z + 0.5f);
    }
    return new BakedQuad(data, -1, facing, null, true, DefaultVertexFormats.ITEM);
  }

  /** The quad's low and high along the model's own x or y, in model units. */
  private static float[] extent(BakedQuad quad, EnumFacing facing, boolean alongX) {
    float min = Float.MAX_VALUE;
    float max = -Float.MAX_VALUE;
    for (int v = 0; v < 4; v++) {
      final float x = Float.intBitsToFloat(quad.getVertexData()[v * 7]) - 0.5f;
      final float y = Float.intBitsToFloat(quad.getVertexData()[v * 7 + 1]);
      final float z = Float.intBitsToFloat(quad.getVertexData()[v * 7 + 2]) - 0.5f;
      final EnumFacing east = facing.rotateY();
      final float value =
          alongX ? x * east.getXOffset() + z * east.getZOffset() + 0.5f : y;
      min = Math.min(min, value * 16.0f);
      max = Math.max(max, value * 16.0f);
    }
    return new float[] {min, max};
  }

  @Test
  void theCoveredRimGoesAndTheRailsStopAtTheAddOn() {
    for (EnumFacing facing : FACINGS) {
      for (int steps = 1; steps <= 2; steps++) {
        final float cut =
            BackplateAddOnTrim.cutFor(steps == 1 ? "tlborderaddonx" : "tlborder5addonx", steps,
                false);
        assertNull(BackplateAddOnTrim.trim(quad(facing, -2, -16, 18, -14.5f), facing, false, cut));
        final BakedQuad rail = BackplateAddOnTrim.trim(
            quad(facing, 16.5f, -14.5f, 18, 26.5f), facing, false, cut);
        assertNotNull(rail);
        final float[] rows = extent(rail, facing, false);
        assertEquals(-10.8f, rows[0], 0.001f);
        assertEquals(26.5f, rows[1], 0.001f);
      }
    }
  }

  @Test
  void theHorizontalPlateIsCutAtTheEndTheAddOnIsOn() {
    for (EnumFacing facing : FACINGS) {
      for (int steps = 1; steps <= 2; steps++) {
        final float cut =
            BackplateAddOnTrim.cutFor(steps == 1 ? "tlborderaddonx" : "tlborder5addonx", steps,
                true);
        assertNull(BackplateAddOnTrim.trim(quad(facing, -14, -4, -12.5f, 16), facing, true, cut));
        final BakedQuad farRim = quad(facing, 28.5f, -4, 30, 16);
        assertSame(farRim, BackplateAddOnTrim.trim(farRim, facing, true, cut));
        final BakedQuad rail = BackplateAddOnTrim.trim(
            quad(facing, -12.5f, 14.5f, 28.5f, 16), facing, true, cut);
        assertNotNull(rail);
        assertEquals(-8.5f, extent(rail, facing, true)[0], 0.001f);
      }
    }
  }

  @Test
  void theBarBetweenTheHousingsStays() {
    final float cut = BackplateAddOnTrim.cutFor("tlborderaddonx", 1, false);
    final BakedQuad bar = quad(EnumFacing.EAST, 2, -14.5f, 14, -12);
    assertSame(bar, BackplateAddOnTrim.trim(bar, EnumFacing.EAST, false, cut));
  }

  @Test
  void theBackStaysSoTheJointHasNoGap() {
    final float cut = BackplateAddOnTrim.cutFor("tlborderaddonx", 1, false);
    final BakedQuad back = quad(EnumFacing.SOUTH, -2, -16, 18, -14.5f);
    assertSame(back, BackplateAddOnTrim.trim(back, EnumFacing.NORTH, false, cut));
  }

  @Test
  void onlyAnAddOnAtItsOwnDistanceCuts() {
    assertTrue(Float.isNaN(BackplateAddOnTrim.cutFor("tlborderyellowblack", 1, false)));
    assertTrue(Float.isNaN(BackplateAddOnTrim.cutFor("tlborderaddonyellowblack", 2, false)));
    assertTrue(Float.isNaN(BackplateAddOnTrim.cutFor("tlborder5addonyellowblack", 1, false)));
  }

  @Test
  void theCutsMatchTheModelsOpenEnds() throws Exception {
    assertEquals(openEnd("vertical_addon_1", 1),
        16.0f * (1.5f - BackplateAddOnTrim.cutFor("tlborderaddonx", 1, false)), 0.001f);
    assertEquals(openEnd("vertical_addon_2", 1),
        16.0f * (2.5f - BackplateAddOnTrim.cutFor("tlborder5addonx", 2, false)), 0.001f);
    assertEquals(openEnd("horizontal_addon_1", 0),
        16.0f * (1.5f - BackplateAddOnTrim.cutFor("tlborderaddonx", 1, true)), 0.001f);
    assertEquals(openEnd("horizontal_addon_2", 0),
        16.0f * (2.5f - BackplateAddOnTrim.cutFor("tlborder5addonx", 2, true)), 0.001f);
  }

  private static float openEnd(String model, int axis) throws Exception {
    final String path = "/assets/csm/models/block/trafficsignals/shared_models/signal_backplate_"
        + model + ".json";
    try (InputStream in = BackplateAddOnTrimTest.class.getResourceAsStream(path)) {
      assertNotNull(in, path);
      final JsonObject json = new JsonParser()
          .parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
      float end = -Float.MAX_VALUE;
      for (JsonElement element : json.getAsJsonArray("elements")) {
        final JsonArray to = element.getAsJsonObject().getAsJsonArray("to");
        end = Math.max(end, to.get(axis).getAsFloat());
      }
      return end;
    }
  }
}
