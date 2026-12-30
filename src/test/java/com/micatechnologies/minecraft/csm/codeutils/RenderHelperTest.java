package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.junit.jupiter.api.Test;
import org.lwjgl.opengl.GL11;

/** The visor boxes: the inner-face pass must land exactly on the full pass it overdraws. */
class RenderHelperTest {

  /** Four vertices of seven ints. */
  private static final int FACE_INTS = 28;

  /** Boxes on every side of a visor centred on (8, 8), clear of its middle. */
  private static final List<RenderHelper.Box> VISOR = Arrays.asList(
      new RenderHelper.Box(new float[]{2, 2, 10}, new float[]{3, 14, 16}),
      new RenderHelper.Box(new float[]{13, 2, 10}, new float[]{14, 14, 15}),
      new RenderHelper.Box(new float[]{4, 13, 9}, new float[]{12, 14, 16}));

  /** Every face drawn, as its four vertices' raw data. */
  private static List<List<Integer>> faces(Consumer<BufferBuilder> draw) {
    BufferBuilder buffer = new BufferBuilder(4096);
    buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    draw.accept(buffer);
    List<List<Integer>> out = new ArrayList<>();
    for (int face = 0; face < buffer.getVertexCount() / 4; face++) {
      List<Integer> data = new ArrayList<>();
      for (int i = 0; i < FACE_INTS; i++) {
        data.add(buffer.getByteBuffer().getInt((face * FACE_INTS + i) * 4));
      }
      out.add(data);
    }
    return out;
  }

  private static List<List<Integer>> full(float tilt) {
    return faces(b -> RenderHelper.addTiltedBoxesToBufferDualColorLit(VISOR, b, 1f, 0f, 0f, 0f, 1f,
        0f, 1f, 0.5f, 1f, 0f, 16f, tilt, 8f, 8f, 0f, 240, 80));
  }

  @Test
  void aPlainBoxHasSixFaces() {
    assertEquals(VISOR.size() * 6, faces(b -> RenderHelper.addBoxesToBufferLit(VISOR, b, 1f, 1f,
        1f, 1f, 0f, 0f, 0f, 240, 240)).size());
  }

  @Test
  void aTiltOfNothingIsNoTilt() {
    assertEquals(faces(b -> RenderHelper.addBoxesToBufferDualColorLit(VISOR, b, 1f, 0f, 0f, 0f, 1f,
        0f, 1f, 0.5f, 1f, 0f, 8f, 8f, 240, 80)), full(0f));
  }

  @Test
  void theInnerFacesAreFacesOfTheFullPass() {
    List<List<Integer>> inner = faces(b -> RenderHelper.addTiltedBoxesInnerFacesToBufferLit(VISOR,
        b, 0f, 1f, 0f, 1f, 0.5f, 1f, 0f, 16f, 10f, 8f, 8f, 0f, 240, 80));
    // Each box here has an inner side; the side boxes' tops and bottoms are level with the middle.
    assertEquals(3, inner.size());
    assertTrue(full(10f).containsAll(inner));
  }

  @Test
  void aFadedInteriorIsStrongestAtTheLensAndGoneAtTheOpenEnd() {
    RenderHelper.InnerFade fade = RenderHelper.InnerFade.along(VISOR, 16f);
    assertEquals(RenderHelper.InnerFade.BESIDE_LENS, fade.at(16f), 1e-6f);
    assertEquals(RenderHelper.InnerFade.BESIDE_LENS / 2, fade.at(12.5f), 1e-6f);
    assertEquals(0f, fade.at(9f));
    List<List<Integer>> inner = faces(b -> RenderHelper.addTiltedBoxesInnerFacesToBufferLit(VISOR,
        b, 0f, 1f, 0f, 1f, 0.5f, 1f, 0f, 16f, 10f, 8f, 8f, 0f, 240, 80, fade));
    assertTrue(faces(b -> RenderHelper.addTiltedBoxesToBufferDualColorLit(VISOR, b, 1f, 0f, 0f, 0f,
        1f, 0f, 1f, 0.5f, 1f, 0f, 16f, 10f, 8f, 8f, 0f, 240, 80, fade)).containsAll(inner));
    for (List<Integer> face : inner) {
      for (int v = 0; v < 4; v++) {
        float z = Float.intBitsToFloat(face.get(v * 7 + 2));
        int green = face.get(v * 7 + 3) >> 8 & 0xFF;
        assertEquals(fade.at(z) * 255f, green, 1f);
      }
    }
  }

  @Test
  void aSlatIsInnerColouredAllOver() {
    RenderHelper.Box slat =
        new RenderHelper.Box(new float[]{4, 7, 10}, new float[]{12, 8, 16}, true);
    List<RenderHelper.Box> slats = Collections.singletonList(slat);
    List<List<Integer>> full = faces(b -> RenderHelper.addBoxesToBufferDualColorLit(slats, b, 1f,
        0f, 0f, 0f, 1f, 0f, 1f, 0f, 0f, 0f, 8f, 8f, 240, 80));
    assertEquals(6, full.size());
    assertEquals(full, faces(b -> RenderHelper.addBoxesInnerFacesToBufferLit(slats, b, 0f, 1f, 0f,
        1f, 0f, 0f, 0f, 8f, 8f, 240, 80)));
  }

  @Test
  void aTiltLowersTheFrontByItsDistanceFromThePivot() {
    List<RenderHelper.Box> box = Collections.singletonList(
        new RenderHelper.Box(new float[]{0, 0, 8}, new float[]{16, 1, 16}));
    List<Integer> back = faces(b -> RenderHelper.addTiltedBoxesToBufferDualColorLit(box, b, 1f, 1f,
        1f, 1f, 1f, 1f, 1f, 0f, 0f, 0f, 16f, 45f, 8f, 8f, 0f, 240, 80)).get(1);
    // The second face is at the box's low z, eight in front of the pivot.
    assertEquals(-8f, Float.intBitsToFloat(back.get(1)), 1e-4f);
    assertEquals(8f, Float.intBitsToFloat(back.get(2)), 1e-4f);
  }
}
