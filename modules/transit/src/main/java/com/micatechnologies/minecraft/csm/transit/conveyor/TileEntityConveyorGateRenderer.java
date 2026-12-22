package com.micatechnologies.minecraft.csm.transit.conveyor;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * Draws a swing-arm diverter's arm, a pop-up diverter's wheels or a transfer's strips. The arm
 * is always drawn: at rest it lies along the side it swings from (the side away from the one the
 * diverter is set to send items to), and swings across while it fires
 * ({@link TileEntityConveyorGate#firingFor}). The wheels and strips are drawn only while they
 * fire: at rest they are under the belt, so an idle pop-up or transfer costs one call and a
 * comparison a frame. Each is one small batch of boxes. (Swapping block states instead would rebuild
 * the chunk section twice for every diverted item.)
 *
 * <p>Drawn in the model's frame: facing north, items running toward z = 0, sixteenths.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class TileEntityConveyorGateRenderer extends TileEntitySpecialRenderer<TileEntityConveyorGate> {

  private static final String YELLOW = "csm:blocks/transit/conveyor/yellow";
  private static final String RUBBER = "csm:blocks/transit/conveyor/rubber";
  private static final String WHEEL = "csm:blocks/transit/conveyor/wheel";
  private static final String STEEL = "csm:blocks/transit/conveyor/steel";

  /** The arm's swing at full stroke, degrees. */
  private static final float ARM_ANGLE = 40f;

  @Override
  public void render(TileEntityConveyorGate te, double x, double y, double z, float partialTicks,
      int destroyStage, float alpha) {
    if (te == null || te.getWorld() == null) {
      return;
    }
    IBlockState state = te.getWorld().getBlockState(te.getPos());
    if (!(state.getBlock() instanceof BlockConveyor)) {
      return;
    }
    ConveyorType type = ((BlockConveyor) state.getBlock()).getType();
    long now = te.getWorld().getTotalWorldTime();
    int length = type == ConveyorType.TRANSFER ? TileEntityConveyorGate.TRANSFER_FIRE_TICKS
        : TileEntityConveyorGate.FIRE_TICKS;
    float t = te.firingFor(now, partialTicks, length);
    // the swing arm is always there, resting along the side it swings from; the wheels and
    // strips are under the belt until they fire
    if (t < 0 && type != ConveyorType.SWING_DIVERTER) {
      return;
    }
    EnumFacing facing = state.getValue(BlockConveyor.FACING);
    TextureMap atlas = Minecraft.getMinecraft().getTextureMapBlocks();
    bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
    int light = te.getWorld().getCombinedLight(te.getPos(), 0);
    float lastX = OpenGlHelper.lastBrightnessX;
    float lastY = OpenGlHelper.lastBrightnessY;
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF,
        light >>> 16);
    GlStateManager.pushMatrix();
    GlStateManager.disableLighting();
    GlStateManager.color(1f, 1f, 1f, 1f);
    GlStateManager.translate(x + 0.5, y, z + 0.5);
    GlStateManager.rotate(-facing.getHorizontalAngle() + 180f, 0f, 1f, 0f);
    GlStateManager.translate(-0.5, 0, -0.5);
    GlStateManager.scale(1 / 16.0, 1 / 16.0, 1 / 16.0);
    // firing, the way this item went; at rest, the way the diverter is set to send items
    boolean right = t < 0 ? te.getDiverter().isDivertRight() : te.isFireRight();
    switch (type) {
      case SWING_DIVERTER:
        drawArm(atlas, t, right);
        break;
      case POPUP_DIVERTER:
        drawWheels(atlas, t, right);
        break;
      default:
        drawStrips(atlas, t);
        break;
    }
    GlStateManager.enableLighting();
    GlStateManager.popMatrix();
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
  }

  /** Out over 5 ticks, held, back over 5: 0 at rest, 1 at full stroke. */
  static float stroke(float t, float length, float ramp) {
    if (t < ramp) {
      return t / ramp;
    }
    if (t > length - ramp) {
      return Math.max(0f, (length - t) / ramp);
    }
    return 1f;
  }

  /** The arm: pivoted at the upstream end of the side away from the exit, swung across. */
  private static void drawArm(TextureMap atlas, float t, boolean right) {
    float a = t < 0 ? 0f : stroke(t, TileEntityConveyorGate.FIRE_TICKS, 5f);
    float pivotX = right ? 1.5f : 14.5f;
    GlStateManager.pushMatrix();
    GlStateManager.translate(pivotX, 0, 14f);
    // positive turns the arm's far end toward -x: the right exit (+x) needs it the other way
    GlStateManager.rotate((right ? -1f : 1f) * ARM_ANGLE * a, 0f, 1f, 0f);
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
    box(buf, atlas.getAtlasSprite(YELLOW), -0.6f, 8.3f, -12f, 0.6f, 11f, 0f);
    box(buf, atlas.getAtlasSprite(RUBBER), (right ? 0.6f : -0.9f), 8.4f, -11.5f,
        (right ? 0.9f : -0.6f), 10.6f, -0.5f);
    box(buf, atlas.getAtlasSprite(STEEL), -1f, 8f, -1f, 1f, 11.6f, 1f);
    tess.draw();
    GlStateManager.popMatrix();
  }

  /** Three rows of three wheels risen through the belt, turned 45 degrees toward the exit. */
  private static void drawWheels(TextureMap atlas, float t, boolean right) {
    float a = stroke(t, TileEntityConveyorGate.FIRE_TICKS, 3f);
    float top = 6.6f + 2.2f * a;   // 8.8 at full stroke: 0.8 above the belt
    TextureAtlasSprite wheel = atlas.getAtlasSprite(WHEEL);
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    for (int row = 0; row < 3; row++) {
      for (int col = 0; col < 3; col++) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(4f + col * 4f, 0, 4f + row * 4f);
        // the wheels roll toward the exit side and on: their axles at 45 degrees
        GlStateManager.rotate(right ? -45f : 45f, 0f, 1f, 0f);
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        box(buf, wheel, -0.5f, top - 2.2f, -1.2f, 0.5f, top, 1.2f);
        tess.draw();
        GlStateManager.popMatrix();
      }
    }
  }

  /** The transfer's strips across the cell, up while the item waits on them. */
  private static void drawStrips(TextureMap atlas, float t) {
    float a = stroke(t, TileEntityConveyorGate.TRANSFER_FIRE_TICKS, 4f);
    float top = 7.0f + 1.6f * a;   // 8.6 at full stroke
    TextureAtlasSprite rubber = atlas.getAtlasSprite(RUBBER);
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
    for (float zc : new float[]{4f, 8f, 12f}) {
      box(buf, rubber, 1.5f, top - 1.5f, zc - 0.75f, 14.5f, top, zc + 0.75f);
    }
    tess.draw();
  }

  /** A box with the sprite over each face, shaded as the world's directional light would. */
  private static void box(BufferBuilder buf, TextureAtlasSprite s, float x0, float y0, float z0,
      float x1, float y1, float z1) {
    double u0 = s.getMinU();
    double u1 = s.getMaxU();
    double v0 = s.getMinV();
    double v1 = s.getMaxV();
    quad(buf, 1.0f, u0, v0, u1, v1, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
    quad(buf, 0.5f, u0, v0, u1, v1, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
    quad(buf, 0.8f, u0, v0, u1, v1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
    quad(buf, 0.8f, u0, v0, u1, v1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
    quad(buf, 0.6f, u0, v0, u1, v1, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
    quad(buf, 0.6f, u0, v0, u1, v1, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
  }

  private static void quad(BufferBuilder buf, float shade, double u0, double v0, double u1,
      double v1, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy,
      float cz, float dx, float dy, float dz) {
    int c = (int) (255 * shade);
    buf.pos(ax, ay, az).tex(u0, v1).color(c, c, c, 255).endVertex();
    buf.pos(bx, by, bz).tex(u1, v1).color(c, c, c, 255).endVertex();
    buf.pos(cx, cy, cz).tex(u1, v0).color(c, c, c, 255).endVertex();
    buf.pos(dx, dy, dz).tex(u0, v0).color(c, c, c, 255).endVertex();
  }
}
