package com.micatechnologies.minecraft.csm.transit.conveyor;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Draws a bag entity as its block's model at full size, lying where it is and turned the way it
 * last moved, so a belt of bags looks like a belt of bags: no spin, no bob, no shrinking. The
 * model is the baked block model, so this costs one model draw a bag and needs no model of its
 * own.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class RenderBaggage extends Render<EntityBaggage> {

  public RenderBaggage(RenderManager manager) {
    super(manager);
    shadowSize = 0.25F;
  }

  @Override
  public void doRender(@Nonnull EntityBaggage entity, double x, double y, double z,
      float entityYaw, float partialTicks) {
    ItemStack stack = entity.getItem();
    if (!(stack.getItem() instanceof ItemBlock)) {
      return;
    }
    Block block = ((ItemBlock) stack.getItem()).getBlock();
    IBlockState state = block.getDefaultState();
    if (state.getPropertyKeys().contains(BlockBagProp.FACING)) {
      state = state.withProperty(BlockBagProp.FACING, EnumFacing.NORTH);
    }
    float yaw = Float.isNaN(entity.facingYaw) ? entity.rotationYaw : entity.facingYaw;
    bindEntityTexture(entity);
    GlStateManager.pushMatrix();
    GlStateManager.translate(x, y, z);
    // the model faces north (-z); turn it so its front leads the way it moves
    GlStateManager.rotate(180.0F - yaw, 0, 1, 0);
    GlStateManager.translate(-0.5, 0, -0.5);
    GlStateManager.enableRescaleNormal();
    BlockRendererDispatcher dispatcher = Minecraft.getMinecraft().getBlockRendererDispatcher();
    dispatcher.renderBlockBrightness(state, entity.getBrightness());
    GlStateManager.disableRescaleNormal();
    GlStateManager.popMatrix();
    super.doRender(entity, x, y, z, entityYaw, partialTicks);
  }

  @Nullable
  @Override
  protected ResourceLocation getEntityTexture(@Nonnull EntityBaggage entity) {
    return TextureMap.LOCATION_BLOCKS_TEXTURE;
  }
}
