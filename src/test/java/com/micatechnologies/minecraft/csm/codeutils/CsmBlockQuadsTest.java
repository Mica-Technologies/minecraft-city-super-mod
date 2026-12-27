package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.Test;

class CsmBlockQuadsTest {

  @Test
  void aFacingsTurnsTakeNorthToIt() {
    for (EnumFacing facing : EnumFacing.HORIZONTALS) {
      assertEquals(facing, CsmBlockQuads.turn(EnumFacing.NORTH, CsmBlockQuads.turns(facing)));
    }
    assertEquals(0, CsmBlockQuads.turns(EnumFacing.UP));
    assertEquals(EnumFacing.DOWN, CsmBlockQuads.turn(EnumFacing.DOWN, 3));
  }

  @Test
  void aVertexTurnsWithTheFaceItIsOn() {
    int[] data = new int[CsmBlockQuads.VERTEX_INTS * 4];
    TextureAtlasSprite sprite = new TextureAtlasSprite("csm:test") {
    };
    // The middle of the north face, a quarter up, turned to the east face.
    CsmBlockQuads.vertex(data, 1, 8f, 4f, 0f, 1, 0x123456, sprite, 0f, 0f);
    assertEquals(1f, Float.intBitsToFloat(data[7]));
    assertEquals(0.25f, Float.intBitsToFloat(data[8]));
    assertEquals(0.5f, Float.intBitsToFloat(data[9]));
    assertEquals(0xFF563412, data[10]);
    assertEquals(0, data[0]);
  }

  @Test
  void aColourScalesChannelByChannel() {
    assertEquals(0x804020, CsmBlockQuads.scale(0xFF8040, 0.5f));
  }
}
