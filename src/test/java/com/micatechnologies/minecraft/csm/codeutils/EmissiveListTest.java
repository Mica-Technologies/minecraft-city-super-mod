package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The emissive lists ({@link CsmEmissiveOverlay}): every OptiFine {@code _e} companion of a block
 * texture is listed in its own tree's {@code assets/csm/emissive/<modid>.txt}, so it glows
 * without OptiFine too, unless it is left out here on purpose; and every listed texture has its
 * companion beside it.
 */
class EmissiveListTest {

  /**
   * Companions left out on purpose: the signal backplates' borders, whose renderer draws their
   * retroreflection itself, brighter as headlights near.
   */
  private static final String[] LEFT_OUT = {
      "blocks/trafficaccessories/shared_textures/signalbackplate"};

  private static final String ASSETS = "src/main/resources/assets/csm/";

  private static List<Path> trees() throws IOException {
    List<Path> out = new ArrayList<>();
    out.add(Paths.get("."));
    try (Stream<Path> dirs = Files.list(Paths.get("modules"))) {
      out.addAll(dirs.filter(Files::isDirectory).sorted().collect(Collectors.toList()));
    }
    return out;
  }

  /** A tree's listed textures, {@code blocks/...}. */
  private static Set<String> listed(Path tree) throws IOException {
    Set<String> out = new TreeSet<>();
    Path folder = tree.resolve(ASSETS + "emissive");
    if (!Files.isDirectory(folder)) {
      return out;
    }
    try (Stream<Path> files = Files.list(folder)) {
      for (Path list : files.collect(Collectors.toList())) {
        String name = list.getFileName().toString();
        assertTrue(name.startsWith("csm") && name.endsWith(".txt"),
            list + ": a list is named for its module's mod id, <modid>.txt");
        for (String line : Files.readAllLines(list, StandardCharsets.UTF_8)) {
          line = line.trim();
          if (!line.isEmpty() && !line.startsWith("#")) {
            out.add(line);
          }
        }
      }
    }
    return out;
  }

  /** A tree's block textures that have a companion beside them, {@code blocks/...}. */
  private static Set<String> withCompanion(Path tree) throws IOException {
    Set<String> out = new TreeSet<>();
    Path textures = tree.resolve(ASSETS + "textures");
    Path blocks = textures.resolve("blocks");
    if (!Files.isDirectory(blocks)) {
      return out;
    }
    try (Stream<Path> files = Files.walk(blocks)) {
      for (Path p : files.collect(Collectors.toList())) {
        String name = p.getFileName().toString();
        if (!name.endsWith("_e.png")) {
          continue;
        }
        Path base = p.resolveSibling(name.substring(0, name.length() - 6) + ".png");
        // A legend lettered "e" (sign_direction_e) has no base and is no companion.
        if (Files.exists(base)) {
          String rel = textures.relativize(base).toString().replace('\\', '/');
          out.add(rel.substring(0, rel.length() - 4));
        }
      }
    }
    return out;
  }

  private static boolean leftOut(String texture) {
    for (String prefix : LEFT_OUT) {
      if (texture.startsWith(prefix)) {
        return true;
      }
    }
    return false;
  }

  @Test
  void everyCompanionIsListedOrLeftOut() throws IOException {
    List<String> missing = new ArrayList<>();
    for (Path tree : trees()) {
      Set<String> listed = listed(tree);
      for (String texture : withCompanion(tree)) {
        if (!listed.contains(texture) && !leftOut(texture)) {
          missing.add(tree + ": " + texture);
        }
      }
    }
    assertTrue(missing.isEmpty(), "These _e companions glow only under OptiFine; list each in "
        + "its tree's assets/csm/emissive/<modid>.txt, or leave it out in EmissiveListTest:\n"
        + String.join("\n", missing));
  }

  @Test
  void everyListedTextureHasItsCompanion() throws IOException {
    List<String> wrong = new ArrayList<>();
    for (Path tree : trees()) {
      Set<String> companions = withCompanion(tree);
      for (String texture : listed(tree)) {
        if (!companions.contains(texture)) {
          wrong.add(tree + ": " + texture);
        }
        if (leftOut(texture)) {
          wrong.add(tree + ": " + texture + " is listed but left out on purpose");
        }
      }
    }
    assertTrue(wrong.isEmpty(), "Listed without a base texture and its _e companion in the same "
        + "tree:\n" + String.join("\n", wrong));
  }
}
