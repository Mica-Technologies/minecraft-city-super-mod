package com.micatechnologies.minecraft.csm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every face of every JSON model stays inside its own texture. Past 0 to 16 the game does not
 * repeat a texture: it reads the sprite next to it in the atlas, so a saguaro's arm showed another
 * block's pixels (issue #465). {@code dev-env-utils/scripts/model_uv.py} lists what this finds, and
 * puts it right for the generators and, with {@code --apply}, for hand-made models.
 */
class ModelUvRangeTest {

  /** Less than this past the edge is rounding, not a neighbour's pixels. */
  private static final double EPS = 0.0101;

  @Test
  void noFaceReadsPastItsTexture() throws Exception {
    List<String> bad = new ArrayList<>();
    int models = 0;
    for (URL root : Collections.list(
        getClass().getClassLoader().getResources("assets/csm/models"))) {
      if (!"file".equals(root.getProtocol())) {
        continue;
      }
      Path folder = Paths.get(new URI(root.toString()));
      List<Path> files;
      try (Stream<Path> walk = Files.walk(folder)) {
        files = walk.filter(p -> p.toString().endsWith(".json")).collect(Collectors.toList());
      }
      for (Path file : files) {
        models++;
        check(file, folder.relativize(file).toString(), bad);
      }
    }
    assertTrue(models > 5000, "only " + models + " models found on the classpath");
    assertEquals(Collections.emptyList(), bad);
  }

  private static void check(Path file, String name, List<String> bad) throws IOException {
    JsonObject model;
    try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
      model = new JsonParser().parse(in).getAsJsonObject();
    }
    if (!model.has("elements")) {
      return;
    }
    int index = 0;
    for (JsonElement e : model.getAsJsonArray("elements")) {
      JsonObject element = e.getAsJsonObject();
      double[] from = numbers(element.getAsJsonArray("from"));
      double[] to = numbers(element.getAsJsonArray("to"));
      for (Map.Entry<String, JsonElement> face : element.getAsJsonObject("faces").entrySet()) {
        JsonObject f = face.getValue().getAsJsonObject();
        double[] uv = f.has("uv") ? numbers(f.getAsJsonArray("uv"))
            : defaultUv(face.getKey(), from, to);
        for (double v : uv) {
          if (v < -EPS || v > 16 + EPS) {
            bad.add(name + " element " + index + " " + face.getKey());
            break;
          }
        }
      }
      index++;
    }
  }

  /** The UVs vanilla gives a face with none ({@code BlockPart.getFaceUvs}). */
  private static double[] defaultUv(String side, double[] f, double[] t) {
    switch (side) {
      case "down":
        return new double[]{f[0], 16 - t[2], t[0], 16 - f[2]};
      case "up":
        return new double[]{f[0], f[2], t[0], t[2]};
      case "south":
        return new double[]{f[0], 16 - t[1], t[0], 16 - f[1]};
      case "west":
        return new double[]{f[2], 16 - t[1], t[2], 16 - f[1]};
      case "east":
        return new double[]{16 - t[2], 16 - t[1], 16 - f[2], 16 - f[1]};
      default:
        return new double[]{16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]};
    }
  }

  private static double[] numbers(JsonArray array) {
    double[] out = new double[array.size()];
    for (int i = 0; i < out.length; i++) {
      out[i] = array.get(i).getAsDouble();
    }
    return out;
  }
}
