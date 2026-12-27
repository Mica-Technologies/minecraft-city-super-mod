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
 * Fails the build when a block in Core or any module marks {@code onBlockActivated} client only.
 * Forge strips such a method from a dedicated server, which then answers the click with vanilla's
 * "not handled" while the client says it was: the server goes on to use the held item, so clicking
 * a sign to open its screen with a block in hand also places the block. Open the screen inside
 * {@code if (world.isRemote)} instead and return {@code true} on both sides.
 */
class CsmClickHandlerSideTest {

  @Test
  void noClickHandlerIsClientOnly() throws IOException {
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
            if (!lines.get(i).contains("public boolean onBlockActivated(")) {
              continue;
            }
            // The annotations directly above the method
            for (int a = i - 1; a >= 0 && lines.get(a).trim().startsWith("@"); a--) {
              if (lines.get(a).contains("@SideOnly")) {
                offenders.add(p + ":" + (i + 1));
              }
            }
          }
        });
      }
    }
    assertTrue(offenders.isEmpty(), "onBlockActivated must exist on the server too; check "
        + "world.isRemote inside it:\n" + String.join("\n", offenders));
  }
}
