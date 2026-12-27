package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** One clean-up that fails does not keep the others from running. */
class CsmLifecycleHooksTest {

  @Test
  void aFailingDisconnectHookDoesNotStopTheRest() {
    List<String> ran = new ArrayList<>();
    CsmLifecycleHooks.onClientDisconnect(() -> ran.add("first"));
    CsmLifecycleHooks.onClientDisconnect(() -> {
      throw new IllegalStateException("no world");
    });
    CsmLifecycleHooks.onClientDisconnect(() -> ran.add("last"));
    CsmLifecycleHooks.runClientDisconnect();
    assertEquals(Arrays.asList("first", "last"), ran);
  }

  @Test
  void aFailingLogoutHookDoesNotStopTheRest() {
    List<UUID> ran = new ArrayList<>();
    CsmLifecycleHooks.onPlayerLoggedOut(id -> {
      throw new IllegalStateException("gone");
    });
    CsmLifecycleHooks.onPlayerLoggedOut(ran::add);
    UUID player = new UUID(1, 2);
    CsmLifecycleHooks.runPlayerLoggedOut(player);
    assertEquals(Collections.singletonList(player), ran);
  }
}
