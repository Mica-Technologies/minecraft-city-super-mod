package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Fails the build when Core or a module changes a text's case without naming a locale. Under a
 * Turkish system language a plain {@code toLowerCase()} turns the I of {@code WHITE} into a
 * dotless one, which is not a legal block property value, so the game stops while it starts.
 */
class CaseConversionLocaleTest {

  private static final String[] PLAIN = {".toLowerCase()", ".toUpperCase()", "::toLowerCase",
      "::toUpperCase"};

  @Test
  void everyCaseConversionNamesALocale() throws IOException {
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
      List<Path> sources = new ArrayList<>();
      try (Stream<Path> files = Files.walk(root)) {
        files.filter(p -> p.toString().endsWith(".java")).forEach(sources::add);
      }
      for (Path source : sources) {
        List<String> lines = Files.readAllLines(source, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
          String line = lines.get(i).trim();
          if (line.startsWith("*") || line.startsWith("//")) {
            continue;
          }
          for (String plain : PLAIN) {
            if (line.contains(plain)) {
              offenders.add(source + ":" + (i + 1) + "  " + line);
            }
          }
        }
      }
    }
    assertTrue(offenders.isEmpty(), "Use toLowerCase(Locale.ROOT) or toUpperCase(Locale.ROOT):\n"
        + String.join("\n", offenders));
  }

  @Test
  void poleColoursAreLegalPropertyValuesInTurkish() {
    Locale before = Locale.getDefault();
    try {
      Locale.setDefault(new Locale("tr", "TR"));
      for (AbstractBlockTrafficPole.TRAFFIC_POLE_COLOR colour
          : AbstractBlockTrafficPole.TRAFFIC_POLE_COLOR.values()) {
        assertTrue(colour.getName().matches("[a-z0-9_]+"), colour.getName());
      }
      assertEquals("white", AbstractBlockTrafficPole.TRAFFIC_POLE_COLOR.WHITE.getName());
    } finally {
      Locale.setDefault(before);
    }
  }
}
