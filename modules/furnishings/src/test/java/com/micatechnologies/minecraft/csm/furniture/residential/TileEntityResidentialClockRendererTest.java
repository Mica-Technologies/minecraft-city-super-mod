package com.micatechnologies.minecraft.csm.furniture.residential;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/**
 * The hands and digits are drawn on the fronts of the shipped clock models. A model whose front
 * moves forward without the renderer hides them.
 */
class TileEntityResidentialClockRendererTest {

  private static final String MODELS = "/assets/csm/models/block/furniture/living/base/";

  /** How far north the frontmost north face with this texture reaches, in sixteenths. */
  private static double front(String model, String texture) throws IOException {
    double front = Double.MAX_VALUE;
    try (Reader in = new InputStreamReader(TileEntityResidentialClockRendererTest.class
        .getResourceAsStream(MODELS + model + ".json"), StandardCharsets.UTF_8)) {
      for (JsonElement e : new JsonParser().parse(in).getAsJsonObject()
          .getAsJsonArray("elements")) {
        JsonObject north = e.getAsJsonObject().getAsJsonObject("faces").getAsJsonObject("north");
        if (north != null && texture.equals(north.get("texture").getAsString())) {
          front = Math.min(front, e.getAsJsonObject().getAsJsonArray("from").get(2).getAsDouble());
        }
      }
    }
    return front;
  }

  @Test
  void handsLieOnTheDial() throws IOException {
    assertEquals(front("wall_clock", "#dial"), TileEntityResidentialClockRenderer.DIAL_FACE_Z);
  }

  @Test
  void digitsLieOnTheDisplay() throws IOException {
    for (String under : new String[]{"floor", "counter", "side_table", "table", "coffee_table",
        "sideboard", "tv_stand"}) {
      assertEquals(front("digital_clock_" + under, "#lcd"),
          TileEntityResidentialClockRenderer.DIGITAL_FACE_Z, under);
    }
  }
}
