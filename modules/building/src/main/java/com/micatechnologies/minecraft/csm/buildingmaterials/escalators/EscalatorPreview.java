package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTool;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

/**
 * The planner's in-world preview: an outline round every cell of the planned run (green), round
 * the blocks its riders need clear above it (faint), and round the block in the way (red), for
 * thirty seconds or until the planner is put away. Outlines only, a few hundred lines at most,
 * drawn after the world and only while there is a preview.
 *
 * @version 1.0
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class EscalatorPreview {

  private static final long SHOW_MS = 30_000;

  private static final List<AxisAlignedBB> CELLS = new ArrayList<>();
  private static final List<AxisAlignedBB> HEADROOM = new ArrayList<>();
  @Nullable
  private static AxisAlignedBB blocked;
  private static long until;

  private EscalatorPreview() {
  }

  public static void register() {
    MinecraftForge.EVENT_BUS.register(new EscalatorPreview());
  }

  /** Shows a plan (its cells, if it has any) and the problem block, if there is one. */
  public static void show(RunPlan plan, @Nullable RunPlan.Problem problem) {
    hide();
    for (RunPlan.Cell c : plan.cells()) {
      CELLS.add(new AxisAlignedBB(c.pos).grow(0.002));
    }
    for (BlockPos p : plan.headroom()) {
      HEADROOM.add(new AxisAlignedBB(p).grow(-0.1));
    }
    blocked = problem != null && problem.pos != null
        ? new AxisAlignedBB(problem.pos).grow(0.01) : null;
    until = Minecraft.getSystemTime() + SHOW_MS;
  }

  public static void hide() {
    CELLS.clear();
    HEADROOM.clear();
    blocked = null;
    until = 0;
  }

  private static boolean holdingPlanner(Minecraft mc) {
    for (EnumHand hand : EnumHand.values()) {
      ItemStack s = mc.player.getHeldItem(hand);
      if (s.getItem() instanceof ItemEscalatorPlanner) {
        return true;
      }
    }
    return false;
  }

  private static void outline(BufferBuilder buffer, AxisAlignedBB b, double cx, double cy,
      double cz, float red, float green, float blue, float alpha) {
    RenderGlobal.drawBoundingBox(buffer, b.minX - cx, b.minY - cy, b.minZ - cz, b.maxX - cx,
        b.maxY - cy, b.maxZ - cz, red, green, blue, alpha);
  }

  /**
   * Leaves the selection outline off a run while the player is only riding or passing: the
   * crosshair rests on a step nearly the whole way, and the box round it would come and go. With
   * the planner or a tool in hand they mean to work on it, so it shows. Only the drawing
   * changes; clicking, picking and breaking do not.
   */
  @SubscribeEvent
  public void onHighlight(DrawBlockHighlightEvent event) {
    RayTraceResult target = event.getTarget();
    if (target == null || target.typeOfHit != RayTraceResult.Type.BLOCK) {
      return;
    }
    Block block = event.getPlayer().world.getBlockState(target.getBlockPos()).getBlock();
    if (block instanceof BlockEscalatorCell && !worksOnRuns(event.getPlayer())) {
      event.setCanceled(true);
    }
  }

  private static boolean worksOnRuns(EntityPlayer player) {
    for (EnumHand hand : EnumHand.values()) {
      Item item = player.getHeldItem(hand).getItem();
      if (item instanceof ItemEscalatorPlanner || item instanceof ItemTool) {
        return true;
      }
    }
    return false;
  }

  @SubscribeEvent
  public void onRenderLast(RenderWorldLastEvent event) {
    if (until == 0) {
      return;
    }
    Minecraft mc = Minecraft.getMinecraft();
    if (mc.player == null || Minecraft.getSystemTime() > until || !holdingPlanner(mc)) {
      hide();
      return;
    }
    Entity view = mc.getRenderViewEntity();
    if (view == null) {
      return;
    }
    float pt = event.getPartialTicks();
    double cx = view.lastTickPosX + (view.posX - view.lastTickPosX) * pt;
    double cy = view.lastTickPosY + (view.posY - view.lastTickPosY) * pt;
    double cz = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * pt;
    GlStateManager.pushMatrix();
    GlStateManager.enableBlend();
    GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
        GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
        GlStateManager.DestFactor.ZERO);
    GlStateManager.disableTexture2D();
    GlStateManager.depthMask(false);
    GlStateManager.glLineWidth(2.0F);
    // one draw for all of them: a long run outlines well over a thousand boxes
    Tessellator tessellator = Tessellator.getInstance();
    BufferBuilder buffer = tessellator.getBuffer();
    buffer.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
    for (AxisAlignedBB b : HEADROOM) {
      outline(buffer, b, cx, cy, cz, 0.6F, 0.8F, 1.0F, 0.25F);
    }
    for (AxisAlignedBB b : CELLS) {
      outline(buffer, b, cx, cy, cz, 0.2F, 1.0F, 0.3F, 0.9F);
    }
    tessellator.draw();
    if (blocked != null) {
      GlStateManager.disableDepth();
      RenderGlobal.drawSelectionBoundingBox(blocked.offset(-cx, -cy, -cz), 1.0F, 0.2F, 0.2F,
          1.0F);
      GlStateManager.enableDepth();
    }
    GlStateManager.glLineWidth(1.0F);
    GlStateManager.depthMask(true);
    GlStateManager.enableTexture2D();
    GlStateManager.disableBlend();
    GlStateManager.popMatrix();
  }
}
