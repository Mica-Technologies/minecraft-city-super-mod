package com.micatechnologies.minecraft.csm.buildingmaterials;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * Draws half a folding grille while it folds away or comes out: from its pocket's mouth along the
 * centre line of its track -- straight through a block, or a quarter circle round a corner, as the
 * models are drawn -- with one grille texture per block of the half, squeezed together as it folds,
 * so the pickets bunch up the way a real one's do, and the lead post at its leading edge. Alive
 * only for the second or two a move takes; at rest the grille is baked models and this is never
 * called.
 *
 * <p>At rest closed, every block's texture lies along its own block, which is the picture the
 * models give, so the last frame of a close is the models that replace it.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class TileEntityFoldingGrilleRenderer
    extends TileEntitySpecialRenderer<TileEntityFoldingGrille> {

  /** SHARED with gen_folding_grilles: in blocks. */
  private static final double PANEL_HALF = 0.25 / 16;
  private static final double TOP = 14.5 / 16;
  private static final double POST_ALONG = 1.5 / 16;
  private static final double POST_HALF = 1.0 / 16;
  private static final int ARC_STEPS = 6;

  private BufferBuilder buf;
  private World world;
  private BlockPos origin;

  @Override
  public void render(TileEntityFoldingGrille te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {
    List<BlockPos> path = te.getPath();
    int mine = te.getMine();
    if (path.size() < 2 || mine < 1) {
      return;
    }
    IBlockState first = te.getWorld().getBlockState(path.get(1));
    if (!(first.getBlock() instanceof BlockFoldingGrille)) {
      return;
    }
    String finish = ((BlockFoldingGrille) first.getBlock()).finish();
    world = te.getWorld();
    origin = te.getPos();

    // The centre line, in blocks from the pocket's corner, and where each block of it starts.
    List<double[]> line = new ArrayList<>();
    double[] starts = new double[mine + 1];
    for (int i = 1; i <= mine; i++) {
      BlockPos prev = path.get(i - 1);
      BlockPos cell = path.get(i);
      BlockPos next = i + 1 < path.size() ? path.get(i + 1) : null;
      int ex = cell.getX() - prev.getX();
      int ez = cell.getZ() - prev.getZ();
      int xx = next != null ? next.getX() - cell.getX() : ex;
      int xz = next != null ? next.getZ() - cell.getZ() : ez;
      if (Math.abs(xx) + Math.abs(xz) != 1) {
        xx = ex;
        xz = ez;
      }
      double cx = cell.getX() - origin.getX() + 0.5;
      double cz = cell.getZ() - origin.getZ() + 0.5;
      List<double[]> pts = new ArrayList<>();
      if (xx == ex && xz == ez) {
        pts.add(new double[]{cx - ex * 0.5, cz - ez * 0.5});
        pts.add(new double[]{cx + ex * 0.5, cz + ez * 0.5});
      } else {
        // Round the corner between the side it comes in by and the side it goes out by: radius
        // half a block, about that corner of the cell. SHARED with gen_folding_grilles.arc.
        double kx = cx - ex * 0.5 + xx * 0.5;
        double kz = cz - ez * 0.5 + xz * 0.5;
        for (int s = 0; s <= ARC_STEPS; s++) {
          double t = Math.PI / 2 * s / ARC_STEPS;
          pts.add(new double[]{kx + 0.5 * (-xx * Math.cos(t) + ex * Math.sin(t)),
              kz + 0.5 * (-xz * Math.cos(t) + ez * Math.sin(t))});
        }
      }
      if (!line.isEmpty()) {
        pts.remove(0); // the same point the last block ended on
      }
      double length = starts[i - 1];
      double[] last = line.isEmpty() ? pts.get(0) : line.get(line.size() - 1);
      for (double[] p : pts) {
        length += Math.hypot(p[0] - last[0], p[1] - last[1]);
        line.add(new double[]{p[0], p[1], length});
        last = p;
      }
      starts[i] = length;
    }
    if (line.size() == 1) {
      return;
    }
    // The first point has no length yet.
    line.get(0)[2] = 0;

    double p = te.position(partialTicks);
    double eased = p * p * (3 - 2 * p);
    double squeeze = 1 - eased;
    if (squeeze <= 1e-4) {
      return;
    }

    bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
    GlStateManager.pushMatrix();
    GlStateManager.disableLighting();
    GlStateManager.disableCull();
    GlStateManager.enableAlpha();
    GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
    GlStateManager.translate(x, y, z);
    Tessellator tessellator = Tessellator.getInstance();
    buf = tessellator.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
    TextureMap atlas = Minecraft.getMinecraft().getTextureMapBlocks();
    TextureAtlasSprite grille = atlas.getAtlasSprite("csm:blocks/garage/folding_grille_" + finish);
    TextureAtlasSprite post = atlas.getAtlasSprite(
        "csm:blocks/garage/folding_grille_" + finish + "_post");
    int height = te.getHeight();
    for (int k = 0; k < mine; k++) {
      panel(line, starts[k] * squeeze, starts[k + 1] * squeeze, height, grille);
    }
    leadPost(line, starts[mine] * squeeze, height, post);
    tessellator.draw();
    GlStateManager.enableCull();
    GlStateManager.enableLighting();
    GlStateManager.popMatrix();
    buf = null;
  }

  /** A point {@code s} blocks along the line, as {x, z}. */
  private static double[] at(List<double[]> line, double s) {
    for (int i = 1; i < line.size(); i++) {
      double[] a = line.get(i - 1);
      double[] b = line.get(i);
      if (s <= b[2] || i == line.size() - 1) {
        double span = b[2] - a[2];
        double t = span <= 1e-9 ? 0 : Math.max(0, Math.min(1, (s - a[2]) / span));
        return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t};
      }
    }
    double[] last = line.get(line.size() - 1);
    return new double[]{last[0], last[1]};
  }

  /**
   * One block's grille, squeezed into {@code s0}..{@code s1} along the line: the whole texture
   * across it, course by course, through every point of the line in between.
   */
  private void panel(List<double[]> line, double s0, double s1, int height,
      TextureAtlasSprite sp) {
    if (s1 - s0 < 1e-5) {
      return;
    }
    List<double[]> pts = new ArrayList<>();
    pts.add(withS(at(line, s0), s0));
    for (double[] q : line) {
      if (q[2] > s0 + 1e-6 && q[2] < s1 - 1e-6) {
        pts.add(q);
      }
    }
    pts.add(withS(at(line, s1), s1));
    for (int i = 1; i < pts.size(); i++) {
      double[] a = pts.get(i - 1);
      double[] b = pts.get(i);
      float ua = sp.getInterpolatedU(16 * (a[2] - s0) / (s1 - s0));
      float ub = sp.getInterpolatedU(16 * (b[2] - s0) / (s1 - s0));
      double dx = b[0] - a[0];
      double dz = b[1] - a[1];
      double len = Math.hypot(dx, dz);
      if (len < 1e-9) {
        continue;
      }
      // Across the line, for the grille's two faces a hair apart.
      double nx = -dz / len * PANEL_HALF;
      double nz = dx / len * PANEL_HALF;
      for (int j = 0; j < height; j++) {
        double y1 = j == height - 1 ? j + TOP : j + 1;
        float v0 = sp.getInterpolatedV(16 * (1 - (y1 - j)));
        float v1 = sp.getMaxV();
        int lm = light((a[0] + b[0]) / 2, j + 0.5, (a[1] + b[1]) / 2);
        float shade = shade(nx, nz);
        for (int side = -1; side <= 1; side += 2) {
          double ox = nx * side;
          double oz = nz * side;
          vertex(a[0] + ox, j, a[1] + oz, ua, v1, shade, lm);
          vertex(b[0] + ox, j, b[1] + oz, ub, v1, shade, lm);
          vertex(b[0] + ox, y1, b[1] + oz, ub, v0, shade, lm);
          vertex(a[0] + ox, y1, a[1] + oz, ua, v0, shade, lm);
        }
      }
    }
  }

  private static double[] withS(double[] p, double s) {
    return new double[]{p[0], p[1], s};
  }

  /** The lead post, at the grille's leading edge {@code s} blocks along the line. */
  private void leadPost(List<double[]> line, double s, int height, TextureAtlasSprite sp) {
    double[] end = at(line, s);
    double[] back = at(line, Math.max(0, s - POST_ALONG));
    double dx = end[0] - back[0];
    double dz = end[1] - back[1];
    double len = Math.hypot(dx, dz);
    if (len < 1e-6) {
      return;
    }
    double tx = dx / len;
    double tz = dz / len;
    double nx = -tz * POST_HALF;
    double nz = tx * POST_HALF;
    double[][] c = {
        {back[0] - nx, back[1] - nz}, {end[0] - nx, end[1] - nz},
        {end[0] + nx, end[1] + nz}, {back[0] + nx, back[1] + nz}};
    double y1 = height - 1 + TOP;
    int lm = light(end[0], 0.5, end[1]);
    float u0 = sp.getMinU();
    float u1 = sp.getInterpolatedU(2);
    float v0 = sp.getMinV();
    float v1 = sp.getMaxV();
    for (int i = 0; i < 4; i++) {
      double[] a = c[i];
      double[] b = c[(i + 1) % 4];
      float shade = shade(b[1] - a[1], a[0] - b[0]);
      vertex(a[0], 0, a[1], u0, v1, shade, lm);
      vertex(b[0], 0, b[1], u1, v1, shade, lm);
      vertex(b[0], y1, b[1], u1, v0, shade, lm);
      vertex(a[0], y1, a[1], u0, v0, shade, lm);
    }
    for (double y : new double[]{0, y1}) {
      for (double[] q : c) {
        vertex(q[0], y, q[1], u0, v0, y > 0 ? 1F : 0.5F, lm);
      }
    }
  }

  /** Vanilla's side shading for a face whose normal is ({@code nx}, 0, {@code nz}). */
  private static float shade(double nx, double nz) {
    double l2 = nx * nx + nz * nz;
    if (l2 < 1e-12) {
      return 0.8F;
    }
    return (float) ((nx * nx * 0.6 + nz * nz * 0.8) / l2);
  }

  private void vertex(double x, double y, double z, float u, float v, float shade, int lm) {
    int grey = Math.min(255, (int) (shade * 255));
    buf.pos(x, y, z).color(grey, grey, grey, 255).tex(u, v)
        .lightmap((lm >> 16) & 0xFFFF, lm & 0xFFFF).endVertex();
  }

  /** The light in the block a point (relative to the pocket) is in. */
  private int light(double rx, double ry, double rz) {
    BlockPos p = new BlockPos(origin.getX() + Math.floor(rx), origin.getY() + Math.floor(ry),
        origin.getZ() + Math.floor(rz));
    return world.getCombinedLight(p, 0);
  }
}
