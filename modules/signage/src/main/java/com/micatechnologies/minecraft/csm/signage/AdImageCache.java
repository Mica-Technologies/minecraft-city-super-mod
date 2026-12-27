package com.micatechnologies.minecraft.csm.signage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * The folder of server ads a client has downloaded, one file an ad, named by its hash. The folder
 * is kept under a size: the files used longest ago go first, so those of servers the player has
 * left do not stay for good.
 *
 * @since 2026.12
 */
final class AdImageCache {

  /** The most the folder may hold, in bytes: four full catalogues. */
  static final long MAX_BYTES = 256L * 1024 * 1024;

  private AdImageCache() {
  }

  /**
   * An ad's file, or {@code null} if it is not there or not {@code length} long. Marks it as used.
   */
  @Nullable
  static byte[] read(File file, int length) {
    if (!file.isFile() || file.length() != length) {
      return null;
    }
    try {
      byte[] bytes = Files.readAllBytes(file.toPath());
      // Best effort: a file whose time cannot be set only goes sooner.
      file.setLastModified(System.currentTimeMillis());
      return bytes;
    } catch (IOException e) {
      return null;
    }
  }

  /** Writes an ad's file, then removes the oldest ones if the folder is over its size. */
  static void write(File file, byte[] bytes) throws IOException {
    File folder = file.getParentFile();
    Files.createDirectories(folder.toPath());
    Files.write(file.toPath(), bytes);
    trim(folder, MAX_BYTES);
  }

  /** Deletes the ads used longest ago until the folder holds at most {@code maxBytes} of them. */
  static void trim(File folder, long maxBytes) {
    File[] files = folder.listFiles((dir, name) -> name.matches("[0-9a-f]{64}\\.png"));
    if (files == null) {
      return;
    }
    // The times are read once: another game may be using the folder while it is sorted.
    Map<File, Long> used = new HashMap<>();
    long total = 0;
    for (File f : files) {
      used.put(f, f.lastModified());
      total += f.length();
    }
    if (total <= maxBytes) {
      return;
    }
    Arrays.sort(files, Comparator.comparing(used::get));
    for (File f : files) {
      if (total <= maxBytes) {
        return;
      }
      long length = f.length();
      if (f.delete()) {
        total -= length;
      }
    }
  }
}
