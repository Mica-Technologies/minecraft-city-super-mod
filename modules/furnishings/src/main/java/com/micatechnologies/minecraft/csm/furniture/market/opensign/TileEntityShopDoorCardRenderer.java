package com.micatechnologies.minecraft.csm.furniture.market.opensign;

import com.micatechnologies.minecraft.csm.codeutils.ICsmDoorLeaf.DoorLeafPose;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.model.pipeline.LightUtil;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * Draws a card hung on a door's glass (#423) on the door's leaf: the card's against-glass model,
 * laid on the leaf's face on the card's side and carried through the door's own pose -- its
 * facing, its centring between panes and its swing about the hinge, part way through a swing
 * too. The door is asked for its pose ({@code ICsmDoorLeaf}), never named.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class TileEntityShopDoorCardRenderer
    extends TileEntitySpecialRenderer<TileEntityShopDoorCard> {

  /** The card models' quads, gathered once for each state drawn: a handful. */
  private static final Map<IBlockState, ModelQuads> QUADS = new IdentityHashMap<>();

  /** A model and all its quads. */
  private static final class ModelQuads {

    final IBakedModel model;
    final List<BakedQuad> quads;

    ModelQuads(IBakedModel model, List<BakedQuad> quads) {
      this.model = model;
      this.quads = quads;
    }
  }

  @Override
  public void render(TileEntityShopDoorCard te, double x, double y, double z, float partialTicks,
      int destroyStage, float alpha) {
    IBlockState state = te.getWorld().getBlockState(te.getPos());
    if (!(state.getBlock() instanceof BlockShopSign)) {
      return;
    }
    BlockShopSign block = (BlockShopSign) state.getBlock();
    BlockShopSign glass = block.glassModel();
    if (glass == null) {
      return;
    }
    EnumFacing toward = state.getValue(BlockShopSign.FACING);
    BlockPos doorPos = te.getPos().offset(toward);
    DoorLeafPose pose = BlockShopSign.leafAt(te.getWorld(), doorPos, partialTicks);
    if (pose == null) {
      return;
    }
    boolean inside = BlockShopSign.inside(pose, toward);
    IBlockState card = glass.getDefaultState()
        .withProperty(BlockShopSign.FACING, inside ? EnumFacing.SOUTH : EnumFacing.NORTH)
        .withProperty(BlockShopSign.PANE, false);
    if (state.getPropertyKeys().contains(BlockShopSign.CLOSED)) {
      card = card.withProperty(BlockShopSign.CLOSED, state.getValue(BlockShopSign.CLOSED));
    }
    List<BakedQuad> quads = quads(card);

    int light = te.getWorld().getCombinedLight(te.getPos(), 0);
    bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
    GlStateManager.pushMatrix();
    RenderHelper.disableStandardItemLighting();
    GlStateManager.enableAlpha();
    GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF,
        light >> 16);
    // To the door's cell, then the door's own pose, as its swing renderer draws the leaf.
    GlStateManager.translate(x + toward.getXOffset() + 0.5, y, z + toward.getZOffset() + 0.5);
    GlStateManager.rotate(pose.facingTurn, 0F, 1F, 0F);
    GlStateManager.translate(-0.5, 0, -0.5);
    GlStateManager.translate(0, 0, pose.shiftZ);
    GlStateManager.translate(pose.pivotX, 0, pose.pivotZ);
    GlStateManager.rotate(pose.angle, 0F, 1F, 0F);
    GlStateManager.translate(-pose.pivotX, 0, -pose.pivotZ);
    // The against-glass model's glass plane onto the leaf's face (BlockShopSign.onLeaf).
    if (inside) {
      GlStateManager.translate(pose.centreX - 0.5, 0, pose.insideZ - 1);
    } else {
      GlStateManager.translate(pose.centreX - 0.5, 0, pose.outsideZ);
    }
    Tessellator tessellator = Tessellator.getInstance();
    BufferBuilder buffer = tessellator.getBuffer();
    buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.ITEM);
    for (BakedQuad quad : quads) {
      LightUtil.renderQuadColor(buffer, quad, 0xFFFFFFFF);
    }
    tessellator.draw();
    RenderHelper.enableStandardItemLighting();
    GlStateManager.popMatrix();
  }

  /**
   * Every quad of a state's model, from every side. Kept until the state's model is another one,
   * as it is once resources are reloaded.
   */
  private static List<BakedQuad> quads(IBlockState state) {
    IBakedModel model = Minecraft.getMinecraft().getBlockRendererDispatcher()
        .getModelForState(state);
    ModelQuads known = QUADS.get(state);
    if (known != null && known.model == model) {
      return known.quads;
    }
    List<BakedQuad> out = new ArrayList<>(model.getQuads(state, null, 0L));
    for (EnumFacing side : EnumFacing.values()) {
      out.addAll(model.getQuads(state, side, 0L));
    }
    QUADS.put(state, new ModelQuads(model, out));
    return out;
  }

  @Override
  public boolean isGlobalRenderer(TileEntityShopDoorCard te) {
    return false;
  }
}
