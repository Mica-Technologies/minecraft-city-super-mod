package com.micatechnologies.minecraft.csm.venues.av;

import com.micatechnologies.minecraft.csm.codeutils.CsmRenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * The idle video the lit boards show: a sheet bound on its own, its frame picked from the time,
 * so no animation optimiser can stop it.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class VenueVideo {

  /** 32 frames of 128 x 64 on a 512 sheet, four across. */
  private static final ResourceLocation SHEET = new ResourceLocation("csm",
      "textures/blocks/venues/av/scoreboard_video.png");
  private static final int FRAMES = 32;
  private static final long FRAME_MS = 250;
  /** In front of the board's background, pixels. */
  public static final float Z = 0.05f;

  private VenueVideo() {
  }

  /** The frame to show now. */
  public static int frame(World world, float partialTicks) {
    return (int) ((CsmRenderUtils.gameMillis(world, partialTicks) / FRAME_MS) % FRAMES);
  }

  /** Draws a frame from the face's top left, w x h, cropped to that shape from its middle. */
  public static void draw(int frame, float w, float h) {
    Minecraft.getMinecraft().getTextureManager().bindTexture(SHEET);
    float aspect = w / h;
    float u0 = (frame % 4) * 0.25f;
    float v0 = (frame / 4) * 0.125f;
    float du = 0.25f;
    float dv = 0.125f;
    if (aspect < 2f) {
      float keep = du * aspect / 2f;
      u0 += (du - keep) / 2f;
      du = keep;
    } else {
      float keep = dv * 2f / aspect;
      v0 += (dv - keep) / 2f;
      dv = keep;
    }
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
    buf.pos(0, h, Z).tex(u0, v0 + dv).endVertex();
    buf.pos(w, h, Z).tex(u0 + du, v0 + dv).endVertex();
    buf.pos(w, 0, Z).tex(u0 + du, v0).endVertex();
    buf.pos(0, 0, Z).tex(u0, v0).endVertex();
    tess.draw();
  }
}
