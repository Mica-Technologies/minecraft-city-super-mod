package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The join family of a registry name (#428): its name without the colour or finish.
 */
class CsmJoinFamiliesTest {

  @Test
  void dropsTheLastWord() {
    assertEquals("rug", CsmJoinFamilies.family("rug_red"));
    assertEquals("rug", CsmJoinFamilies.family("rug_southwest"));
    assertEquals("bath_mat", CsmJoinFamilies.family("bath_mat_white"));
    assertEquals("canopy_deck_flat", CsmJoinFamilies.family("canopy_deck_flat_cityline"));
    assertEquals("channelizing_wall", CsmJoinFamilies.family("channelizing_wall_orange"));
  }

  @Test
  void aSingleWordIsItsOwnFamily() {
    assertEquals("trampoline", CsmJoinFamilies.family("trampoline"));
  }
}
