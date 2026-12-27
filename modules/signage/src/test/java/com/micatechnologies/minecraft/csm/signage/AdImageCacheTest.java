package com.micatechnologies.minecraft.csm.signage;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AdImageCacheTest {

  @TempDir
  Path folder;

  private File ad(char name, int size, long used) throws Exception {
    char[] hash = new char[64];
    Arrays.fill(hash, name);
    File file = new File(folder.toFile(), new String(hash) + ".png");
    Files.write(file.toPath(), new byte[size]);
    assertTrue(file.setLastModified(used));
    return file;
  }

  @Test
  void theOldestAdsGoFirstAndOtherFilesAreLeftAlone() throws Exception {
    File middle = ad('b', 100, 2_000_000);
    File newest = ad('c', 100, 3_000_000);
    File oldest = ad('a', 100, 1_000_000);
    File other = new File(folder.toFile(), "notes.txt");
    Files.write(other.toPath(), new byte[1000]);

    AdImageCache.trim(folder.toFile(), 300);
    assertTrue(oldest.exists());

    AdImageCache.trim(folder.toFile(), 200);
    assertFalse(oldest.exists());
    assertTrue(middle.exists());
    assertTrue(newest.exists());
    assertTrue(other.exists());
  }

  @Test
  void readingAnAdKeepsItYoung() throws Exception {
    File file = ad('a', 100, 1_000_000);
    assertNull(AdImageCache.read(file, 99));
    assertEquals(1_000_000, file.lastModified());
    assertEquals(100, AdImageCache.read(file, 100).length);
    assertTrue(file.lastModified() > 1_000_000);
  }
}
