package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import javax.annotation.Nullable;
import net.minecraft.util.math.BlockPos;

/**
 * The planner's screen and preview, which only a client has, as common code can reach them: the
 * Building client proxy installs them in its pre-initialisation, and on a dedicated server they
 * stay absent (common code only calls them on the client anyway).
 *
 * @version 1.0
 * @since 2026.12
 */
public final class EscalatorClientHooks {

  /** What the client does for the planner item. */
  public interface Client {

    /** Opens the planner screen for a run between two clicked landings. */
    void openPlanner(BlockPos first, BlockPos second);

    /** Opens the screen on the built run the cell at {@code cell} belongs to. */
    void openSettings(BlockPos cell);

    /** Opens the screen again for the last pair of landings, if there is one. */
    boolean reopenPlanner();

    /** Forgets the last landings and hides the preview. */
    void clear();
  }

  @Nullable
  private static Client client;

  private EscalatorClientHooks() {
  }

  public static void install(Client c) {
    client = c;
  }

  static void openPlanner(BlockPos first, BlockPos second) {
    if (client != null) {
      client.openPlanner(first, second);
    }
  }

  static void openSettings(BlockPos cell) {
    if (client != null) {
      client.openSettings(cell);
    }
  }

  static boolean reopenPlanner() {
    return client != null && client.reopenPlanner();
  }

  static void clear() {
    if (client != null) {
      client.clear();
    }
  }
}
