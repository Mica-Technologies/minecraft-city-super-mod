package com.micatechnologies.minecraft.csm.buildingmaterials;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Which blocks a custom door can be made of, and (client side) the texture each lends it.
 *
 * <p>A material is any block drawn by an ordinary baked model that has no tile entity of its own --
 * stone, planks, glass, wool, metal blocks, other mods' building blocks -- but not a custom door
 * itself. Its texture is the sprite of its model's north face (a log's side, not its end), or its
 * particle sprite if it has no north face, in the block's default colour ({@code tint}).</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public final class CustomDoorMaterials {

  private CustomDoorMaterials() {
  }

  /**
   * Whether a block can be a custom door's material.
   *
   * @param block the block
   *
   * @return whether it can
   *
   * @since 1.0
   */
  @SuppressWarnings("deprecation")
  public static boolean allowed(Block block) {
    if (block == null || block == Blocks.AIR || block instanceof BlockBuildingDoor) {
      return false;
    }
    IBlockState state = block.getDefaultState();
    return state.getRenderType() == EnumBlockRenderType.MODEL && !block.hasTileEntity(state);
  }

  /**
   * The texture a material lends a door.
   *
   * @param state the material
   *
   * @return its sprite
   *
   * @since 1.0
   */
  @SideOnly(Side.CLIENT)
  public static TextureAtlasSprite sprite(IBlockState state) {
    IBakedModel model = Minecraft.getMinecraft().getBlockRendererDispatcher()
        .getModelForState(state);
    BakedQuad north = north(model, state);
    return north != null ? north.getSprite() : model.getParticleTexture();
  }

  /**
   * The colour a material's texture is drawn in: white, but for a block coloured as it is drawn,
   * such as leaves, whose texture is grey. It is the block's own default colour, the same in every
   * biome.
   *
   * @param state the material
   *
   * @return its colour, 0xRRGGBB
   */
  @SideOnly(Side.CLIENT)
  static int tint(IBlockState state) {
    Minecraft mc = Minecraft.getMinecraft();
    BakedQuad north = north(mc.getBlockRendererDispatcher().getModelForState(state), state);
    if (north == null || !north.hasTintIndex()) {
      return 0xFFFFFF;
    }
    try {
      int color = mc.getBlockColors().colorMultiplier(state, null, null, north.getTintIndex());
      return color == -1 ? 0xFFFFFF : color & 0xFFFFFF;
    } catch (RuntimeException e) {
      return 0xFFFFFF;  // a colour that needs a place in the world to answer
    }
  }

  /** The first face of a model's north side, or null if it has none. */
  @Nullable
  @SideOnly(Side.CLIENT)
  private static BakedQuad north(IBakedModel model, IBlockState state) {
    try {
      List<BakedQuad> quads = model.getQuads(state, EnumFacing.NORTH, 0L);
      return quads.isEmpty() ? null : quads.get(0);
    } catch (RuntimeException e) {
      return null;  // a model that needs world context to answer
    }
  }
}
