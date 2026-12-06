package com.micatechnologies.minecraft.csm.trafficsigns;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Checks, against the shipped road sign models, that every element carries a {@code rotation},
 * even a zero-angle one, so the sign draws true when it faces a diagonal (issue #392).
 *
 * <p>A sign facing a diagonal is the same model turned 45 degrees by its blockstate's
 * {@code transform}. Minecraft's {@code FaceBakery} then does one more thing to an element that
 * has NO rotation of its own: after turning its quads it snaps each one to that quad's own
 * axis-aligned bounding box ({@code applyFacing}), which is harmless at 0, 90, 180 and 270
 * degrees and wrong at 45. The STOP sign's back, one plane added without a rotation, was drawn
 * square to the world -- 45 degrees off the octagon, across the post -- on every diagonal STOP
 * sign, and looked perfect on the four square-on facings a model is checked in. An element with
 * any rotation, angle 0 included, is left exactly where the transform puts it.</p>
 */
class SignDiagonalModelTest {

  @Test
  void everySignElementSurvivesADiagonalFacing() throws IOException, URISyntaxException {
    List<String> problems = new ArrayList<>();
    int models = 0;
    for (File file : signModels()) {
      JsonObject json = parse(file);
      if (!json.has("elements")) {
        continue;
      }
      models++;
      JsonArray elements = json.getAsJsonArray("elements");
      for (int i = 0; i < elements.size(); i++) {
        JsonObject element = elements.get(i).getAsJsonObject();
        if (!element.has("rotation")) {
          String name = element.has("name") ? " (" + element.get("name").getAsString() + ")" : "";
          problems.add(file.getName() + ": element " + i + name);
        }
      }
    }
    assertTrue(models > 50, "found only " + models + " sign models: the resources moved");
    if (!problems.isEmpty()) {
      fail(problems.size() + " sign model element(s) with no rotation, which a diagonal facing "
          + "redraws square to the world; give each "
          + "\"rotation\": {\"angle\": 0, \"axis\": \"y\", \"origin\": [8, 8, 8]}:\n  "
          + String.join("\n  ", problems));
    }
  }

  /** Every road sign model file, in any module, as {@link SignFaceDepthTest} finds them. */
  private static List<File> signModels() throws IOException, URISyntaxException {
    List<File> out = new ArrayList<>();
    Set<File> seen = new LinkedHashSet<>();
    for (String prefix : SignShiftModelTest.SIGN_MODEL_PREFIXES) {
      String path = prefix.substring("csm:".length());
      int slash = path.lastIndexOf('/');
      String folder = path.substring(0, slash);
      String namePrefix = path.substring(slash + 1);
      Enumeration<URL> roots = SignDiagonalModelTest.class.getClassLoader()
          .getResources("assets/csm/models/block/" + folder);
      while (roots.hasMoreElements()) {
        URL root = roots.nextElement();
        if (!"file".equals(root.getProtocol())) {
          continue;
        }
        File[] files = new File(root.toURI()).listFiles();
        if (files == null) {
          continue;
        }
        for (File file : files) {
          if (file.getName().startsWith(namePrefix) && file.getName().endsWith(".json")
              && seen.add(file)) {
            out.add(file);
          }
        }
      }
    }
    return out;
  }

  private static JsonObject parse(File file) throws IOException {
    try (InputStream stream = file.toURI().toURL().openStream();
         Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
      // Minecraft 1.12.2 ships Gson 2.2.4: no JsonParser.parseReader here.
      JsonElement root = new JsonParser().parse(reader);
      return root.getAsJsonObject();
    }
  }
}
