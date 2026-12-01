package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Fails the build if any CSM code puts a biome into world generation. CSM's city biomes are
 * painted onto a world ({@code /csm biome}) and must never appear on their own: a server that
 * installs CSM: Biomes would otherwise find city biomes generating in newly explored terrain,
 * and existing worlds would grow them at their edges. See {@link CsmBiomeRegistry}.
 *
 * <p>A source scan of Core and every module for the Forge calls that add a biome to generation
 * or spawning.</p>
 */
class CsmBiomesNoWorldgenTest {

  private static final String[] WORLDGEN = {
      "BiomeManager.addBiome(", "BiomeManager.addSpawnBiome(", "BiomeManager.addStrongholdBiome(",
      "BiomeManager.addVillageBiome(", "BiomeProvider.allowedBiomes"};

  @Test
  void noBiomeIsAddedToGeneration() throws IOException {
    List<Path> roots = new ArrayList<>();
    roots.add(Paths.get("src", "main", "java"));
    Path modules = Paths.get("modules");
    if (Files.isDirectory(modules)) {
      try (Stream<Path> dirs = Files.list(modules)) {
        dirs.map(d -> d.resolve(Paths.get("src", "main", "java")))
            .filter(Files::isDirectory)
            .forEach(roots::add);
      }
    }
    assertTrue(Files.isDirectory(roots.get(0)), "run from the project root");

    List<String> offenders = new ArrayList<>();
    for (Path root : roots) {
      try (Stream<Path> files = Files.walk(root)) {
        files.filter(p -> p.toString().endsWith(".java")).forEach(p -> {
          List<String> lines;
          try {
            lines = Files.readAllLines(p, StandardCharsets.UTF_8);
          } catch (IOException e) {
            throw new RuntimeException(e);
          }
          for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.startsWith("*") || line.startsWith("//")) {
              continue;
            }
            for (String call : WORLDGEN) {
              if (line.contains(call)) {
                offenders.add(p + ":" + (i + 1) + "  " + line);
              }
            }
          }
        });
      }
    }
    assertTrue(offenders.isEmpty(), "CSM biomes are painted on, never generated; remove:\n"
        + String.join("\n", offenders));
  }
}
