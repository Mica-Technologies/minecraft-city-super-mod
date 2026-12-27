package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Writes the vertices of quads built in code for a block's baked model, in the BLOCK format, for a
 * model written facing north and turned to its block's facing.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class CsmBlockQuads {

  /** Ints a vertex takes in the BLOCK format: position, colour, texture, lightmap. */
  public static final int VERTEX_INTS = 7;

  private CsmBlockQuads() {
  }

  /**
   * How many quarter turns a blockstate's {@code y} gives a model for a facing: none for north,
   * one for east; none for up and down.
   */
  public static int turns(EnumFacing facing) {
    int index = facing.getHorizontalIndex();
    return index >= 0 ? (index + 2) % 4 : 0;
  }

  /** A face's direction after some quarter turns (north to east). */
  public static EnumFacing turn(EnumFacing face, int turns) {
    if (face.getAxis() == EnumFacing.Axis.Y) {
      return face;
    }
    for (int t = 0; t < turns; t++) {
      face = face.rotateY();
    }
    return face;
  }

  /**
   * Writes one vertex, its position turned about the block's middle.
   *
   * @param data  the quad's data, four vertices of {@link #VERTEX_INTS}
   * @param i     which vertex
   * @param x     the position, in sixteenths, before turning
   * @param turns quarter turns, as {@link #turns} gives
   * @param rgb   the vertex's colour, {@code 0xRRGGBB}, opaque
   * @param u     the texture position in the sprite, 0 to 16
   */
  public static void vertex(int[] data, int i, float x, float y, float z, int turns, int rgb,
      TextureAtlasSprite sprite, float u, float v) {
    for (int t = 0; t < turns; t++) {
      float nx = 16 - z;
      z = x;
      x = nx;
    }
    int o = i * VERTEX_INTS;
    data[o] = Float.floatToRawIntBits(x / 16f);
    data[o + 1] = Float.floatToRawIntBits(y / 16f);
    data[o + 2] = Float.floatToRawIntBits(z / 16f);
    data[o + 3] = 0xFF000000 | (rgb & 0xFF) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 0xFF);
    data[o + 4] = Float.floatToRawIntBits(sprite.getInterpolatedU(u));
    data[o + 5] = Float.floatToRawIntBits(sprite.getInterpolatedV(v));
    data[o + 6] = 0;
  }

  /** A colour made darker (or lighter) by a factor. */
  public static int scale(int rgb, float k) {
    int r = Math.round((rgb >> 16 & 0xFF) * k);
    int g = Math.round((rgb >> 8 & 0xFF) * k);
    int b = Math.round((rgb & 0xFF) * k);
    return r << 16 | g << 8 | b;
  }
}
