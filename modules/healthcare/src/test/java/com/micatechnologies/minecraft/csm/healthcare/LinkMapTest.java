package com.micatechnologies.minecraft.csm.healthcare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

/** The links the nurse call and queue networks keep. */
class LinkMapTest {

  @Test
  void aChildHasOneParentAndKeepsItsPlace() {
    LinkMap links = new LinkMap();
    links.link(1L, 10L);
    links.link(1L, 11L);
    links.link(1L, 12L);
    links.link(2L, 11L);
    assertEquals(Arrays.asList(10L, 12L), links.childrenOf(1L));
    assertEquals(Collections.singletonList(11L), links.childrenOf(2L));
    assertTrue(links.isLinked(2L, 11L));
    assertFalse(links.isLinked(1L, 11L));
  }

  @Test
  void aParentWithoutChildrenIsForgotten() {
    LinkMap links = new LinkMap();
    links.link(1L, 10L);
    links.unlink(10L);
    assertFalse(links.isParent(1L));
    assertNull(links.parentOf(10L));
    links.link(1L, 10L);
    assertTrue(links.unlinkChildren(1L));
    assertFalse(links.unlinkChildren(1L));
    assertFalse(links.isChild(10L));
  }

  @Test
  void savingKeepsTheOrder() {
    LinkMap links = new LinkMap();
    links.link(1L, 12L);
    links.link(1L, 10L);
    links.link(2L, 11L);
    LinkMap back = new LinkMap();
    back.readAll(links.writeAll("c"), "c");
    assertEquals(Arrays.asList(12L, 10L), back.childrenOf(1L));
    assertEquals(Long.valueOf(2L), back.parentOf(11L));
  }
}
