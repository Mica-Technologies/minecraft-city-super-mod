package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every stairs block is turned as vanilla's stairs are, so what is drawn is what the player
 * collides with. The turn depends on facing, half and shape together, which a blockstate with one
 * variant block per property cannot say: Forge keeps the last rotation, it does not add them.
 */
class CsmStairsBlockstateTest {

  private static final String[] FACINGS = {"east", "south", "west", "north"};
  private static final String[] SHAPES =
      {"straight", "inner_left", "inner_right", "outer_left", "outer_right"};

  @Test
  void everyStateIsTurnedLikeVanillaStairs() throws IOException {
    int checked = 0;
    for (Path file : stairsBlockstates()) {
      JsonObject variants = read(file).getAsJsonObject("variants");
      if (variants == null || !hasHalf(variants)) {
        continue; // Named stairs, but not a stairs block: gym equipment, a boarding stair
      }
      checked++;
      for (int turn = 0; turn < FACINGS.length; turn++) {
        for (String shape : SHAPES) {
          checkState(file, variants, FACINGS[turn], "bottom", shape, 0,
              turn * 90 - (shape.endsWith("_left") ? 90 : 0));
          checkState(file, variants, FACINGS[turn], "top", shape, 180,
              turn * 90 + (shape.endsWith("_right") ? 90 : 0));
        }
      }
    }
    assertTrue(checked > 0, "no stairs blockstate found: run from the project root");
  }

  private static void checkState(Path file, JsonObject variants, String facing, String half,
      String shape, int x, int y) {
    String state = "facing=" + facing + ",half=" + half + ",shape=" + shape;
    String where = file.getFileName() + " " + state;
    assertTrue(variants.has(state), where + " is missing");
    JsonElement element = variants.get(state);
    JsonObject variant = element.isJsonArray()
        ? element.getAsJsonArray().get(0).getAsJsonObject() : element.getAsJsonObject();
    assertEquals(x, angle(variant, "x"), where + " x");
    assertEquals((y + 360) % 360, angle(variant, "y"), where + " y");
  }

  private static int angle(JsonObject variant, String axis) {
    return variant.has(axis) ? variant.get(axis).getAsInt() : 0;
  }

  private static boolean hasHalf(JsonObject variants) {
    return variants.entrySet().stream()
        .anyMatch(e -> e.getKey().equals("half") || e.getKey().contains("half="));
  }

  private static JsonObject read(Path file) throws IOException {
    try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
      return new JsonParser().parse(reader).getAsJsonObject();
    }
  }

  private static List<Path> stairsBlockstates() throws IOException {
    Path inTree = Paths.get("src", "main", "resources", "assets", "csm", "blockstates");
    List<Path> folders = new ArrayList<>();
    folders.add(inTree);
    try (Stream<Path> modules = Files.list(Paths.get("modules"))) {
      modules.map(m -> m.resolve(inTree)).forEach(folders::add);
    }
    List<Path> found = new ArrayList<>();
    for (Path folder : folders) {
      if (Files.isDirectory(folder)) {
        try (Stream<Path> files = Files.list(folder)) {
          found.addAll(files.filter(f -> f.toString().endsWith("_stairs.json"))
              .collect(Collectors.toList()));
        }
      }
    }
    assertFalse(found.isEmpty(), "no stairs blockstates: run from the project root");
    return found;
  }
}
