package com.micatechnologies.minecraft.csm.codeutils;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.util.ResourceLocation;

/**
 * Utility class for rendering cubes and other shapes in TESR-based rendering. Supports solid color
 * rendering, per-face textured rendering, and additional geometric rendering methods.
 */
public class RenderHelper {

  // ============================================================================================
  // Shader compatible: these emit DefaultVertexFormats.BLOCK vertices
  // (POSITION + COLOR + TEX + LMAP) so OptiFine shader gbuffers programs receive a known
  // vertex layout. Caller must:
  //   1. begin() the buffer with DefaultVertexFormats.BLOCK
  //   2. bind a real texture (e.g. csm:textures/blocks/white1px.png) before drawing — do NOT
  //      call disableTexture2D, since shaders ignore it and sample whatever was last bound.
  //   3. pass packedSky/packedBlock lightmap values (range 0..240, e.g. 240 for fullbright,
  //      or split from World.getCombinedLight(pos, 0)).
  // The UV is a fixed (0.5, 0.5) probe so a 1x1 white texture fills cleanly regardless of
  // the per-vertex value; alpha is folded into the COLOR_4UB attribute.
  // ============================================================================================

  private static final float WHITE_UV = 0.5f;

  /**
   * Adds a rectangle whose corners are stepped in along a quarter circle, as a stack of boxes
   * that touch but never overlap.
   *
   * <p>The non-overlapping part is the whole trick. Two boxes that share a face plane z-fight,
   * so a rounded corner cannot be built by laying a narrower box over a wider one — the bands
   * have to tile the rectangle exactly. Each band's inset is measured at its <em>outer</em>
   * edge, so the silhouette sits just inside the arc rather than bulging past it.</p>
   *
   * <p>Sign faces are the use case: a stamped blank has a corner radius, and a hard
   * 90-degree corner is the clearest tell that a sign was drawn rather than cut.</p>
   *
   * @param out         the list to add the boxes to
   * @param x1          left edge
   * @param y1          bottom edge
   * @param x2          right edge
   * @param y2          top edge
   * @param z1          front face
   * @param z2          back face
   * @param radius      corner radius; zero or less emits one plain box
   * @param steps       how many bands approximate each corner; 3 reads as round at sign scale
   * @param roundBottom whether the bottom two corners are rounded
   * @param roundTop    whether the top two corners are rounded
   *
   * @since 2026.9
   */
  public static void addRoundedRect(List<Box> out,
      float x1, float y1, float x2, float y2, float z1, float z2,
      float radius, int steps, boolean roundBottom, boolean roundTop) {
    if (radius <= 0.0f || steps < 1 || (!roundBottom && !roundTop)) {
      out.add(new Box(new float[]{x1, y1, z1}, new float[]{x2, y2, z2}));
      return;
    }

    out.add(new Box(
        new float[]{x1, roundBottom ? y1 + radius : y1, z1},
        new float[]{x2, roundTop ? y2 - radius : y2, z2}));

    for (int i = 0; i < steps; i++) {
      float bandLow = radius * i / steps;
      float bandHigh = radius * (i + 1) / steps;
      float outerDistance = radius - bandLow;
      float inset = radius
          - (float) Math.sqrt(Math.max(0.0f, radius * radius - outerDistance * outerDistance));
      if (roundBottom) {
        out.add(new Box(
            new float[]{x1 + inset, y1 + bandLow, z1},
            new float[]{x2 - inset, y1 + bandHigh, z2}));
      }
      if (roundTop) {
        out.add(new Box(
            new float[]{x1 + inset, y2 - bandHigh, z1},
            new float[]{x2 - inset, y2 - bandLow, z2}));
      }
    }
  }

  public static void addBoxesToBufferLit(List<Box> boxes, BufferBuilder buffer,
      float red, float green, float blue, float alpha,
      float xOffset, float yOffset, float zOffset,
      int skyLight, int blockLight) {
    for (Box box : boxes) {
      float x1 = box.from[0] + xOffset, y1 = box.from[1] + yOffset, z1 = box.from[2] + zOffset;
      float x2 = box.to[0] + xOffset, y2 = box.to[1] + yOffset, z2 = box.to[2] + zOffset;
      addBoxLit(buffer, x1, y1, z1, x2, y2, z2, red, green, blue, alpha, skyLight, blockLight);
    }
  }

  /**
   * Adds one box's six faces, all in one colour, for a caller that has no {@link Box} list: the
   * faces {@link #addBoxesToBufferLit} adds, unshaded.
   */
  public static void addBoxLit(BufferBuilder buffer, float x1, float y1, float z1, float x2,
      float y2, float z2, float r, float g, float b, float a, int sky, int block) {
    zFace(buffer, x1, x2, y1, y2, z2, 0f, r, g, b, a, sky, block);
    zFace(buffer, x2, x1, y1, y2, z1, 0f, r, g, b, a, sky, block);
    xFace(buffer, x1, y1, y2, z1, 0f, z2, 0f, r, g, b, a, sky, block);
    xFace(buffer, x2, y1, y2, z2, 0f, z1, 0f, r, g, b, a, sky, block);
    yFace(buffer, x1, x2, y2, z2, 0f, z1, 0f, r, g, b, a, sky, block);
    yFace(buffer, x1, x2, y1, z1, 0f, z2, 0f, r, g, b, a, sky, block);
  }

  /** A front or back face, from {@code xa} to {@code xb} as seen by whoever it faces. */
  private static void zFace(BufferBuilder buffer, float xa, float xb, float y1, float y2, float z,
      float shift, float r, float g, float b, float a, int sky, int block) {
    litVertex(buffer, xa, y1 + shift, z, r, g, b, a, sky, block);
    litVertex(buffer, xb, y1 + shift, z, r, g, b, a, sky, block);
    litVertex(buffer, xb, y2 + shift, z, r, g, b, a, sky, block);
    litVertex(buffer, xa, y2 + shift, z, r, g, b, a, sky, block);
  }

  /** A left or right face, from {@code za} to {@code zb}, each end with its own vertical shift. */
  private static void xFace(BufferBuilder buffer, float x, float y1, float y2, float za,
      float shiftA, float zb, float shiftB, float r, float g, float b, float a, int sky,
      int block) {
    xFace(buffer, x, y1, y2, za, shiftA, 1f, zb, shiftB, 1f, r, g, b, a, sky, block);
  }

  /** As above, the colour scaled by {@code ka} at the {@code za} end and {@code kb} at the other. */
  private static void xFace(BufferBuilder buffer, float x, float y1, float y2, float za,
      float shiftA, float ka, float zb, float shiftB, float kb, float r, float g, float b, float a,
      int sky, int block) {
    litVertex(buffer, x, y1 + shiftA, za, r * ka, g * ka, b * ka, a, sky, block);
    litVertex(buffer, x, y1 + shiftB, zb, r * kb, g * kb, b * kb, a, sky, block);
    litVertex(buffer, x, y2 + shiftB, zb, r * kb, g * kb, b * kb, a, sky, block);
    litVertex(buffer, x, y2 + shiftA, za, r * ka, g * ka, b * ka, a, sky, block);
  }

  /** A top or bottom face, from {@code za} to {@code zb}, each end with its own vertical shift. */
  private static void yFace(BufferBuilder buffer, float x1, float x2, float y, float za,
      float shiftA, float zb, float shiftB, float r, float g, float b, float a, int sky,
      int block) {
    yFace(buffer, x1, x2, y, za, shiftA, 1f, zb, shiftB, 1f, r, g, b, a, sky, block);
  }

  /** As above, the colour scaled by {@code ka} at the {@code za} end and {@code kb} at the other. */
  private static void yFace(BufferBuilder buffer, float x1, float x2, float y, float za,
      float shiftA, float ka, float zb, float shiftB, float kb, float r, float g, float b, float a,
      int sky, int block) {
    litVertex(buffer, x1, y + shiftA, za, r * ka, g * ka, b * ka, a, sky, block);
    litVertex(buffer, x2, y + shiftA, za, r * ka, g * ka, b * ka, a, sky, block);
    litVertex(buffer, x2, y + shiftB, zb, r * kb, g * kb, b * kb, a, sky, block);
    litVertex(buffer, x1, y + shiftB, zb, r * kb, g * kb, b * kb, a, sky, block);
  }

  private static void litVertex(BufferBuilder buffer, double x, double y, double z,
      float r, float g, float b, float a, int sky, int block) {
    buffer.pos(x, y, z).color(r, g, b, a).tex(WHITE_UV, WHITE_UV).lightmap(sky, block).endVertex();
  }

  /**
   * Adds boxes with dual colouring: outside faces use the outer colour, inside faces (those facing
   * toward the visor centre) use the inner colour. Front/back faces (Z axis) use the outer colour,
   * since they are the visible rim and attachment edges. An {@code innerOnly} box (a louver slat)
   * is the inner colour all over.
   *
   * @param centerX X coordinate of the visor center (used to determine inside vs outside)
   * @param centerY Y coordinate of the visor center (used to determine inside vs outside)
   */
  public static void addBoxesToBufferDualColorLit(List<Box> boxes, BufferBuilder buffer,
      float outerR, float outerG, float outerB,
      float innerR, float innerG, float innerB,
      float alpha, float xOffset, float yOffset, float zOffset,
      float centerX, float centerY,
      int skyLight, int blockLight) {
    addBoxesToBufferDualColorLit(boxes, buffer, outerR, outerG, outerB, innerR, innerG, innerB,
        alpha, xOffset, yOffset, zOffset, centerX, centerY, skyLight, blockLight, null);
  }

  /** As above, its inner colour fading along the visor by {@code fade} (null: not at all). */
  public static void addBoxesToBufferDualColorLit(List<Box> boxes, BufferBuilder buffer,
      float outerR, float outerG, float outerB,
      float innerR, float innerG, float innerB,
      float alpha, float xOffset, float yOffset, float zOffset,
      float centerX, float centerY,
      int skyLight, int blockLight,
      @Nullable InnerFade fade) {
    addVisorBoxes(boxes, buffer, false, outerR, outerG, outerB, innerR, innerG, innerB, alpha,
        xOffset, yOffset, zOffset, false, 0f, 0f, centerX, centerY, 0f, skyLight, blockLight, fade);
  }

  /**
   * As {@link #addBoxesToBufferDualColorLit}, with a downward tilt: vertices are shifted downward
   * in proportion to their distance from the pivot Z (where the visor meets the body).
   *
   * @param pivotZ          the Z coordinate where the visor attaches to the body (no shift here)
   * @param tiltAngleDeg    downward tilt in degrees (positive = front edge tilts down)
   * @param extraTiltAdjust additional degrees added to each box's extraTiltDegrees, used
   *                        for per-section compensation (lower sections need more tilt)
   */
  public static void addTiltedBoxesToBufferDualColorLit(List<Box> boxes, BufferBuilder buffer,
      float outerR, float outerG, float outerB,
      float innerR, float innerG, float innerB,
      float alpha, float xOffset, float yOffset, float zOffset,
      float pivotZ, float tiltAngleDeg,
      float centerX, float centerY, float extraTiltAdjust,
      int skyLight, int blockLight) {
    addTiltedBoxesToBufferDualColorLit(boxes, buffer, outerR, outerG, outerB, innerR, innerG,
        innerB, alpha, xOffset, yOffset, zOffset, pivotZ, tiltAngleDeg, centerX, centerY,
        extraTiltAdjust, skyLight, blockLight, null);
  }

  /** As above, its inner colour fading along the visor by {@code fade} (null: not at all). */
  public static void addTiltedBoxesToBufferDualColorLit(List<Box> boxes, BufferBuilder buffer,
      float outerR, float outerG, float outerB,
      float innerR, float innerG, float innerB,
      float alpha, float xOffset, float yOffset, float zOffset,
      float pivotZ, float tiltAngleDeg,
      float centerX, float centerY, float extraTiltAdjust,
      int skyLight, int blockLight,
      @Nullable InnerFade fade) {
    addVisorBoxes(boxes, buffer, false, outerR, outerG, outerB, innerR, innerG, innerB, alpha,
        xOffset, yOffset, zOffset, true, pivotZ, tiltAngleDeg, centerX, centerY, extraTiltAdjust,
        skyLight, blockLight, fade);
  }

  /**
   * Emits ONLY the inner-colored faces of each box (the side faces that face the visor center,
   * plus all faces of {@code innerOnly} boxes). Used to overlay lit visor interiors at fullbright
   * over the world-lightmap pass that drew them dim. The faces are the very ones
   * {@link #addBoxesToBufferDualColorLit} adds, so the second pass overdraws the first cleanly
   * with depth function GL_LEQUAL.
   */
  public static void addBoxesInnerFacesToBufferLit(List<Box> boxes, BufferBuilder buffer,
      float innerR, float innerG, float innerB,
      float alpha, float xOffset, float yOffset, float zOffset,
      float centerX, float centerY,
      int skyLight, int blockLight) {
    addBoxesInnerFacesToBufferLit(boxes, buffer, innerR, innerG, innerB, alpha, xOffset, yOffset,
        zOffset, centerX, centerY, skyLight, blockLight, null);
  }

  /** As above, its inner colour fading along the visor by {@code fade} (null: not at all). */
  public static void addBoxesInnerFacesToBufferLit(List<Box> boxes, BufferBuilder buffer,
      float innerR, float innerG, float innerB,
      float alpha, float xOffset, float yOffset, float zOffset,
      float centerX, float centerY,
      int skyLight, int blockLight,
      @Nullable InnerFade fade) {
    addVisorBoxes(boxes, buffer, true, innerR, innerG, innerB, innerR, innerG, innerB, alpha,
        xOffset, yOffset, zOffset, false, 0f, 0f, centerX, centerY, 0f, skyLight, blockLight, fade);
  }

  /**
   * Tilted variant of {@link #addBoxesInnerFacesToBufferLit}: the inner faces
   * {@link #addTiltedBoxesToBufferDualColorLit} adds.
   */
  public static void addTiltedBoxesInnerFacesToBufferLit(List<Box> boxes, BufferBuilder buffer,
      float innerR, float innerG, float innerB,
      float alpha, float xOffset, float yOffset, float zOffset,
      float pivotZ, float tiltAngleDeg,
      float centerX, float centerY, float extraTiltAdjust,
      int skyLight, int blockLight) {
    addTiltedBoxesInnerFacesToBufferLit(boxes, buffer, innerR, innerG, innerB, alpha, xOffset,
        yOffset, zOffset, pivotZ, tiltAngleDeg, centerX, centerY, extraTiltAdjust, skyLight,
        blockLight, null);
  }

  /** As above, its inner colour fading along the visor by {@code fade} (null: not at all). */
  public static void addTiltedBoxesInnerFacesToBufferLit(List<Box> boxes, BufferBuilder buffer,
      float innerR, float innerG, float innerB,
      float alpha, float xOffset, float yOffset, float zOffset,
      float pivotZ, float tiltAngleDeg,
      float centerX, float centerY, float extraTiltAdjust,
      int skyLight, int blockLight,
      @Nullable InnerFade fade) {
    addVisorBoxes(boxes, buffer, true, innerR, innerG, innerB, innerR, innerG, innerB, alpha,
        xOffset, yOffset, zOffset, true, pivotZ, tiltAngleDeg, centerX, centerY, extraTiltAdjust,
        skyLight, blockLight, fade);
  }

  /**
   * A fade of the inner colour along a visor's depth: strongest at {@code backZ}, beside the lens
   * ({@link #BESIDE_LENS}, so that even there it stays clearly under the lens itself), and nothing at {@code frontZ}, the open end (both before the {@code zOffset}).
   */
  public static final class InnerFade {

    /** How much of the inner colour is left right beside the lens. */
    static final float BESIDE_LENS = 0.6f;

    private final float backZ;
    private final float frontZ;

    public InnerFade(float backZ, float frontZ) {
      this.backZ = backZ;
      this.frontZ = frontZ;
    }

    /** The fade of a whole visor, from the lens at {@code backZ} to its furthest edge. */
    public static InnerFade along(List<Box> visor, float backZ) {
      float front = backZ;
      for (Box box : visor) {
        front = Math.min(front, box.from[2]);
      }
      return new InnerFade(backZ, front);
    }

    /** How much of the inner colour is left at {@code z}, 0..1. */
    float at(float z) {
      return backZ <= frontZ ? 1f
          : BESIDE_LENS * Math.max(0f, Math.min(1f, (z - frontZ) / (backZ - frontZ)));
    }
  }

  /** How far off the visor's centre line a tilted box is before its top or bottom faces inward. */
  private static final float TILTED_MARGIN = 0.5f;

  /**
   * The four visor methods' one body, so that the inner-face pass always lands exactly on the
   * full one.
   *
   * @param innerFacesOnly whether to leave out every face that is not inner coloured
   * @param tilted         whether to tilt; without it the boxes' own extra tilt is ignored too
   * @param fade           how the inner colour of the side faces fades along the visor, or null;
   *                       {@code innerOnly} boxes (louver slats) keep theirs
   */
  private static void addVisorBoxes(List<Box> boxes, BufferBuilder buffer, boolean innerFacesOnly,
      float outerR, float outerG, float outerB,
      float innerR, float innerG, float innerB,
      float alpha, float xOffset, float yOffset, float zOffset,
      boolean tilted, float pivotZ, float tiltAngleDeg,
      float centerX, float centerY, float extraTiltAdjust,
      int sky, int block, @Nullable InnerFade fade) {
    float tiltSlope = tilted ? (float) Math.tan(Math.toRadians(tiltAngleDeg)) : 0f;
    // Tilted, the top/bottom faces are only inner coloured when the box is clearly in the top or
    // bottom arc of the visor curve. Near the center, the visor's stepped-box geometry has
    // partial-depth gaps where inner-colored top/bottom faces would peek through the exterior.
    float margin = tilted ? TILTED_MARGIN : 0f;
    float cx = centerX + xOffset;
    float cy = centerY + yOffset;
    for (Box box : boxes) {
      float x1 = box.from[0] + xOffset, y1 = box.from[1] + yOffset, z1 = box.from[2] + zOffset;
      float x2 = box.to[0] + xOffset, y2 = box.to[1] + yOffset, z2 = box.to[2] + zOffset;
      float midX = (box.from[0] + box.to[0]) / 2f + xOffset;
      float midY = (box.from[1] + box.to[1]) / 2f + yOffset;

      // Y shift per z, by the distance from the pivot
      float shift1 = 0f;
      float shift2 = 0f;
      if (tilted) {
        shift1 = -(pivotZ - z1) * tiltSlope;
        shift2 = -(pivotZ - z2) * tiltSlope;
        // Per-box extra tilt (e.g. horizontal louver slats tilted more than the visor), plus the
        // caller's, so each section of a multi-section signal has its own viewing cutoff.
        float extraTilt = box.extraTiltDegrees + extraTiltAdjust;
        if (extraTilt != 0f) {
          float extraSlope = (float) Math.tan(Math.toRadians(extraTilt));
          shift1 += -(pivotZ - z1) * extraSlope;
          shift2 += -(pivotZ - z2) * extraSlope;
        }
      }

      boolean all = box.innerOnly;
      float k1 = fade == null || all ? 1f : fade.at(box.from[2]);
      float k2 = fade == null || all ? 1f : fade.at(box.to[2]);
      boolean left = all || midX > cx;
      boolean right = all || midX < cx;
      boolean top = all || midY < cy - margin;
      boolean bottom = all || midY > cy + margin;

      if (all || !innerFacesOnly) {
        float r = all ? innerR : outerR, g = all ? innerG : outerG, b = all ? innerB : outerB;
        zFace(buffer, x1, x2, y1, y2, z2, shift2, r, g, b, alpha, sky, block);
        zFace(buffer, x2, x1, y1, y2, z1, shift1, r, g, b, alpha, sky, block);
      }
      if (left || !innerFacesOnly) {
        xFace(buffer, x1, y1, y2, z1, shift1, left ? k1 : 1f, z2, shift2,
            left ? k2 : 1f, left ? innerR : outerR,
            left ? innerG : outerG, left ? innerB : outerB, alpha, sky, block);
      }
      if (right || !innerFacesOnly) {
        xFace(buffer, x2, y1, y2, z2, shift2, right ? k2 : 1f, z1, shift1,
            right ? k1 : 1f, right ? innerR : outerR,
            right ? innerG : outerG, right ? innerB : outerB, alpha, sky, block);
      }
      if (top || !innerFacesOnly) {
        yFace(buffer, x1, x2, y2, z2, shift2, top ? k2 : 1f, z1, shift1,
            top ? k1 : 1f, top ? innerR : outerR,
            top ? innerG : outerG, top ? innerB : outerB, alpha, sky, block);
      }
      if (bottom || !innerFacesOnly) {
        yFace(buffer, x1, x2, y1, z1, shift1, bottom ? k1 : 1f, z2, shift2,
            bottom ? k2 : 1f, bottom ? innerR : outerR,
            bottom ? innerG : outerG, bottom ? innerB : outerB, alpha, sky, block);
      }
    }
  }

  public static class Box {
    public final float[] from;
    public final float[] to;
    public final boolean innerOnly;
    public final float extraTiltDegrees;

    public Box(float[] from, float[] to) {
      this.from = from;
      this.to = to;
      this.innerOnly = false;
      this.extraTiltDegrees = 0f;
    }

    public Box(float[] from, float[] to, boolean innerOnly) {
      this.from = from;
      this.to = to;
      this.innerOnly = innerOnly;
      this.extraTiltDegrees = 0f;
    }

    public Box(float[] from, float[] to, boolean innerOnly, float extraTiltDegrees) {
      this.from = from;
      this.to = to;
      this.innerOnly = innerOnly;
      this.extraTiltDegrees = extraTiltDegrees;
    }
  }

  public static class TextureInfo {

    private final ResourceLocation texture;
    private final float uStart, vStart, uEnd, vEnd;

    public TextureInfo(ResourceLocation texture, float uStart, float vStart, float uEnd,
        float vEnd) {
      this.texture = texture;
      this.uStart = uStart;
      this.vStart = vStart;
      this.uEnd = uEnd;
      this.vEnd = vEnd;
    }

    public float getTextureUStart() {
      return uStart / 16.0f;
    }

    public float getTextureVStart() {
      return vStart / 16.0f;
    }

    public float getTextureUEnd() {
      return uEnd / 16.0f;
    }

    public float getTextureVEnd() {
      return vEnd / 16.0f;
    }

    public ResourceLocation getTexture() {
      return texture;
    }
  }
}
