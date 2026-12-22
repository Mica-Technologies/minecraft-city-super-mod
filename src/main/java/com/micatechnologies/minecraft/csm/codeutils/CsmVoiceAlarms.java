package com.micatechnologies.minecraft.csm.codeutils;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Whether an emergency voice message (a fire alarm's, a storm warning's) can be heard somewhere,
 * for sound that has to give way to one. Core's, so the module with the alarms (Life Safety) and
 * the module with the intercoms (Technology) never name each other. Client side: what is asked
 * is what this player's game is playing.
 *
 * @since 2026.12
 */
public final class CsmVoiceAlarms {

  /** Something that plays emergency voice messages. */
  public interface Source {

    /** Whether one of its messages is heard at a place now. */
    boolean isHeardAt(double x, double y, double z);
  }

  private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();

  private CsmVoiceAlarms() {
  }

  /** Adds a source, from a module's client proxy. */
  public static void register(Source source) {
    SOURCES.add(source);
  }

  /** Whether any emergency voice message is heard at a place now. */
  public static boolean isHeardAt(double x, double y, double z) {
    for (Source source : SOURCES) {
      if (source.isHeardAt(x, y, z)) {
        return true;
      }
    }
    return false;
  }
}
