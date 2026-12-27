package com.micatechnologies.minecraft.csm;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Everything that failed to register is named in the one error that stops the game. */
class CsmRegistryFailureTest {

  @Test
  void everyFailureIsListedOnce() {
    CsmRegistry.throwOnFailures("blocks");
    Exception cause = new IllegalArgumentException("bad property");
    CsmRegistry.reportFailure("BlockOne", new RuntimeException("wrapper", cause));
    CsmRegistry.reportFailure("BlockTwo", new IllegalStateException("no shape"));
    IllegalStateException thrown =
        assertThrows(IllegalStateException.class, () -> CsmRegistry.throwOnFailures("blocks"));
    assertTrue(thrown.getMessage().contains("BlockOne"));
    assertTrue(thrown.getMessage().contains("bad property"));
    assertTrue(thrown.getMessage().contains("BlockTwo"));
    assertSame(cause, thrown.getCause().getCause());
    assertDoesNotThrow(() -> CsmRegistry.throwOnFailures("blocks"));
  }
}
