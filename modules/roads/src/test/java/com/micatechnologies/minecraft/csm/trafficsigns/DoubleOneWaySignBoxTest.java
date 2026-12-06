package com.micatechnologies.minecraft.csm.trafficsigns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.micatechnologies.minecraft.csm.codeutils.DirectionEight;
import com.micatechnologies.minecraft.csm.codeutils.RotationUtils;
import com.micatechnologies.minecraft.csm.codeutils.SignShift;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import net.minecraft.util.math.AxisAlignedBB;
import org.junit.jupiter.api.Test;

/**
 * The double-sided ONE WAY sign's box is its blades', not the thin slab across the facing every
 * other sign has (#393): the blades run along the facing axis, so the slab stood a quarter turn
 * off them.
 */
class DoubleOneWaySignBoxTest {

  private static final double EPS = 1.0e-6;

  @Test
  void boxIsTheModelsBladesAndPost() throws IOException {
    assertBoxMatchesModel(SignShift.NONE, "trafficsigns/double_one_way_sign_a");
    assertBoxMatchesModel(SignShift.SETBACK, "trafficsigns/metal_signpostback_double1way_sign_setback");
    // back-to-back has no model of its own for this sign, so it keeps the authored box
    assertEquals(BlockDoubleOneWaySign.box(SignShift.NONE, 0.0),
        BlockDoubleOneWaySign.box(SignShift.BACKTOBACK, 0.0));
  }

  @Test
  void boxRunsAlongTheFacingAxisInEveryFacing() {
    AxisAlignedBB north = BlockDoubleOneWaySign.box(SignShift.NONE, 0.0);
    assertTrue(north.maxZ - north.minZ > 3 * (north.maxX - north.minX),
        "facing north the blades run north-south");
    for (DirectionEight facing : new DirectionEight[] {DirectionEight.E, DirectionEight.W}) {
      AxisAlignedBB box = RotationUtils.rotateBoundingBoxByFacing(north, facing);
      assertTrue(box.maxX - box.minX > 3 * (box.maxZ - box.minZ),
          "facing " + facing + " the blades run east-west: " + box);
    }
    AxisAlignedBB south = RotationUtils.rotateBoundingBoxByFacing(north, DirectionEight.S);
    assertTrue(south.maxZ - south.minZ > 3 * (south.maxX - south.minX));
  }

  /** The box for {@code shift} is exactly the bounds of every element of {@code model}. */
  private static void assertBoxMatchesModel(SignShift shift, String model) throws IOException {
    URL url = DoubleOneWaySignBoxTest.class.getClassLoader()
        .getResource("assets/csm/models/block/" + model + ".json");
    assertNotNull(url, model + " is not on the classpath");
    JsonArray elements;
    try (InputStream stream = url.openStream();
         Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
      elements = new JsonParser().parse(reader).getAsJsonObject().getAsJsonArray("elements");
    }
    double[] min = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
    double[] max = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
    for (JsonElement raw : elements) {
      JsonObject element = raw.getAsJsonObject();
      JsonArray from = element.getAsJsonArray("from");
      JsonArray to = element.getAsJsonArray("to");
      for (int axis = 0; axis < 3; axis++) {
        min[axis] = Math.min(min[axis], from.get(axis).getAsDouble() / 16.0);
        max[axis] = Math.max(max[axis], to.get(axis).getAsDouble() / 16.0);
      }
    }
    AxisAlignedBB box = BlockDoubleOneWaySign.box(shift, 0.0);
    assertEquals(min[0], box.minX, EPS, model + " minX");
    assertEquals(max[0], box.maxX, EPS, model + " maxX");
    assertEquals(min[1], box.minY, EPS, model + " minY");
    assertEquals(max[1], box.maxY, EPS, model + " maxY");
    assertEquals(min[2], box.minZ, EPS, model + " minZ");
    assertEquals(max[2], box.maxZ, EPS, model + " maxZ");
  }
}
