package com.micatechnologies.minecraft.csm.trafficsignals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.Test;

/**
 * Holds the street name's placement to the push button models and blockstates it is drawn
 * over: it cannot be looked at in a unit test, so the numbers it is built from are checked here.
 */
class PushButtonStreetNameLayoutTest {

  private static final String ASSETS = "assets/csm/";

  /** The US push buttons' blockstates, every one of which carries a plate. */
  private static final String[] BUTTONS = {"controllablecrosswalkbuttonaudible",
      "controllablecrosswalkbuttonautomated", "controllablecrosswalkbuttonfemale",
      "controllablecrosswalkbuttonmale", "controllablecrosswalkbuttonpsgray"};

  @Test
  void plateGeometryMatchesBothHousings() throws IOException {
    for (String model : new String[]{"aps_campbell", "aps_polara"}) {
      JsonObject sign = signCube(read(ASSETS + "models/block/trafficsignals/" + model + ".json"));
      JsonArray from = sign.getAsJsonArray("from");
      JsonArray to = sign.getAsJsonArray("to");
      assertEquals(PushButtonStreetNameLayout.PLATE_RIGHT_X, from.get(0).getAsFloat(), 1e-4,
          model);
      assertEquals(PushButtonStreetNameLayout.PLATE_BOTTOM_Y, from.get(1).getAsFloat(), 1e-4,
          model);
      assertEquals(PushButtonStreetNameLayout.PLATE_FACE_Z, from.get(2).getAsFloat(), 1e-4,
          model);
      assertEquals(PushButtonStreetNameLayout.PLATE_LEFT_X, to.get(0).getAsFloat(), 1e-4, model);
      assertEquals(PushButtonStreetNameLayout.PLATE_TOP_Y, to.get(1).getAsFloat(), 1e-4, model);
      JsonObject faces = sign.getAsJsonObject("faces");
      JsonObject north = faces.getAsJsonObject("north");
      assertNotNull(north, model + ": the plate face is the north face");
      assertEquals("#sign", north.get("texture").getAsString(), model);
      JsonArray uv = north.getAsJsonArray("uv");
      float[] whole = {0, 0, 16, 16};
      for (int i = 0; i < 4; i++) {
        assertEquals(whole[i], uv.get(i).getAsFloat(), 1e-4, model + ": the whole texture");
      }
      assertEquals(0, sign.getAsJsonObject("rotation").get("angle").getAsFloat(), 1e-4, model);
    }
  }

  @Test
  void everyButtonTurnsAsTheRendererDoes() throws IOException {
    for (String button : BUTTONS) {
      JsonObject blockstate = read(ASSETS + "blockstates/" + button + ".json");
      String model = blockstate.getAsJsonObject("defaults").get("model").getAsString();
      assertTrue(model.equals("csm:trafficsignals/aps_campbell")
          || model.equals("csm:trafficsignals/aps_polara"), button + " draws " + model);
      JsonObject facing = blockstate.getAsJsonObject("variants").getAsJsonObject("facing");
      Map<EnumFacing, Integer> turns = new HashMap<>();
      for (Map.Entry<String, JsonElement> entry : facing.entrySet()) {
        JsonObject variant = entry.getValue().getAsJsonObject();
        turns.put(EnumFacing.byName(entry.getKey()),
            variant.has("y") ? variant.get("y").getAsInt() : 0);
      }
      for (EnumFacing side : EnumFacing.HORIZONTALS) {
        assertNotNull(turns.get(side), button + " " + side);
        // The blockstate turns clockwise seen from above; GL's rotate about +y the other way
        float expected = (360 - turns.get(side)) % 360;
        assertEquals(expected, PushButtonStreetNameLayout.rotationFor(side), 1e-4,
            button + " " + side);
      }
    }
  }

  @Test
  void theNameSitsInsideThePlate() {
    for (PushButtonPlate plate : PushButtonPlate.values()) {
      if (!plate.isStreetName()) {
        continue;
      }
      float x = PushButtonStreetNameLayout.centreX(plate);
      float y = PushButtonStreetNameLayout.centreY(plate);
      float cap = PushButtonStreetNameLayout.capHeight(plate);
      float max = PushButtonStreetNameLayout.maxWidth(plate);
      assertTrue(x - max / 2 > PushButtonStreetNameLayout.PLATE_RIGHT_X, plate.name());
      assertTrue(x + max / 2 < PushButtonStreetNameLayout.PLATE_LEFT_X, plate.name());
      assertTrue(y - cap / 2 > PushButtonStreetNameLayout.PLATE_BOTTOM_Y, plate.name());
      // The bottom panel of the plate: the name is the last line
      assertTrue(y < PushButtonStreetNameLayout.PLATE_BOTTOM_Y
          + PushButtonStreetNameLayout.PLATE_HEIGHT * 0.2f, plate.name());
    }
  }

  @Test
  void aLongNameIsCondensedToFit() {
    PushButtonPlate plate = PushButtonPlate.R10_3F;
    float cap = PushButtonStreetNameLayout.capHeight(plate);
    float max = PushButtonStreetNameLayout.maxWidth(plate);
    // A short name keeps the face's stretch
    assertEquals(PushButtonPlate.NAME_STRETCH,
        PushButtonStreetNameLayout.scaleX(plate, max / cap / 4), 1e-6);
    // A name twice too wide at the face's stretch is drawn at half of it, exactly filling
    float unitWidth = 2 * max / (cap * PushButtonPlate.NAME_STRETCH);
    float scaleX = PushButtonStreetNameLayout.scaleX(plate, unitWidth);
    assertEquals(PushButtonPlate.NAME_STRETCH / 2, scaleX, 1e-6);
    assertEquals(max, unitWidth * cap * scaleX, 1e-5);
  }

  private static JsonObject signCube(JsonObject model) {
    for (JsonElement element : model.getAsJsonArray("elements")) {
      JsonObject object = element.getAsJsonObject();
      if (object.has("name") && "sign_cube".equals(object.get("name").getAsString())) {
        return object;
      }
    }
    throw new AssertionError("no sign_cube element");
  }

  private static JsonObject read(String path) throws IOException {
    InputStream in = PushButtonStreetNameLayoutTest.class.getClassLoader()
        .getResourceAsStream(path);
    assertNotNull(in, "no " + path);
    try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
      // Minecraft 1.12.2 ships Gson 2.2.4: no JsonParser.parseReader here.
      return new JsonParser().parse(reader).getAsJsonObject();
    }
  }
}
