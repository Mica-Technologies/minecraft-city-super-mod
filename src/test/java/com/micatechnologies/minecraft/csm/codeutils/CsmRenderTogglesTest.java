package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Every toggle field must be one the command can list, set and reset. */
class CsmRenderTogglesTest {

  @AfterEach
  void restore() {
    CsmRenderToggles.reset();
  }

  @Test
  void everyFieldIsSetByExactlyOneNameAndResets() throws IllegalAccessException {
    int fields = 0;
    for (Field field : CsmRenderToggles.class.getDeclaredFields()) {
      if (field.getType() != boolean.class || !Modifier.isPublic(field.getModifiers())) {
        continue;
      }
      fields++;
      int names = 0;
      for (String name : CsmRenderToggles.snapshot().keySet()) {
        CsmRenderToggles.reset();
        assertTrue(CsmRenderToggles.set(name.toUpperCase(Locale.ROOT), true));
        assertTrue(CsmRenderToggles.snapshot().get(name));
        assertTrue(CsmRenderToggles.anyActive());
        if (field.getBoolean(null)) {
          names++;
        }
      }
      assertEquals(1, names, field.getName());
      CsmRenderToggles.reset();
      assertFalse(field.getBoolean(null), field.getName());
    }
    assertEquals(fields, CsmRenderToggles.snapshot().size());
  }

  @Test
  void anUnknownNameChangesNothing() {
    assertFalse(CsmRenderToggles.set("noSuchPass", true));
    assertFalse(CsmRenderToggles.set(null, true));
    assertFalse(CsmRenderToggles.anyActive());
  }
}
