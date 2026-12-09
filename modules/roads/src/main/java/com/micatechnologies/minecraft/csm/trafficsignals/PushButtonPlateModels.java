package com.micatechnologies.minecraft.csm.trafficsignals;

import com.google.common.collect.ImmutableList;
import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.CsmBakedModelWrappers;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalAPS;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalAPSEuro;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BakedQuadRetextured;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Draws a US push button's chosen sign plate ({@link PushButtonPlate}, issue #412).
 *
 * <p>The blockstates draw the original R10-3e plate, picked by the arrow. Every baked variant of
 * every US push button is wrapped, through {@link CsmBakedModelWrappers} so it works under
 * VintageFix's dynamic baking too; the wrapper reads the plate the block hands it as an unlisted
 * property and, for any plate but the original, gives back the variant's quads with the plate's
 * own quads (those on an {@code mutcd_r10-3e} sprite) moved onto the chosen plate's face, which
 * {@link BakedQuadRetextured} does by remapping each vertex's UV into the new sprite. Each
 * wrapped variant keeps its swapped quads per (side, plate, arrow), a handful of lists at most.</p>
 *
 * <p>The plate faces are named by no model, so they are put on the block atlas here.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class PushButtonPlateModels {

  /** Registry names of the US push buttons, found on first use. */
  private static volatile Set<String> buttons;

  private PushButtonPlateModels() {
  }

  /** Registers the handlers; called from the Roads client proxy's pre-initialization. */
  public static void register() {
    MinecraftForge.EVENT_BUS.register(new PushButtonPlateModels());
    CsmBakedModelWrappers.register(PushButtonPlateModels::wrap);
  }

  @SubscribeEvent
  public void onTextureStitch(TextureStitchEvent.Pre event) {
    for (String texture : PushButtonPlate.allTextures()) {
      event.getMap().registerSprite(new ResourceLocation(texture));
    }
  }

  @Nullable
  private static IBakedModel wrap(ModelResourceLocation location, IBakedModel model) {
    if (model instanceof PlateModel
        || !buttons().contains(location.getNamespace() + ":" + location.getPath())) {
      return null;
    }
    return new PlateModel(model);
  }

  private static Set<String> buttons() {
    Set<String> found = buttons;
    if (found == null) {
      found = new HashSet<>();
      for (Block block : CsmRegistry.getBlocks()) {
        if (block instanceof AbstractBlockTrafficSignalAPS
            && !(block instanceof AbstractBlockTrafficSignalAPSEuro)
            && block.getRegistryName() != null) {
          found.add(block.getRegistryName().toString());
        }
      }
      buttons = found;
    }
    return found;
  }

  /** A push button variant whose plate quads take the chosen plate's face. */
  private static final class PlateModel extends BakedModelWrapper<IBakedModel> {

    private final Map<Integer, List<BakedQuad>> swapped = new ConcurrentHashMap<>();

    PlateModel(IBakedModel original) {
      super(original);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side,
        long rand) {
      List<BakedQuad> base = originalModel.getQuads(state, side, rand);
      if (!(state instanceof IExtendedBlockState)) {
        return base;
      }
      PushButtonPlate plate = ((IExtendedBlockState) state)
          .getValue(AbstractBlockTrafficSignalAPS.PLATE);
      if (plate == null || plate == PushButtonPlate.ORIGINAL) {
        return base;
      }
      int arrow = state.getValue(AbstractBlockTrafficSignalAPS.ARROW_ORIENTATION);
      int key = ((side == null ? 6 : side.ordinal()) * 64 + plate.ordinal()) * 4 + arrow;
      return swapped.computeIfAbsent(key, k -> swap(base, plate.getTexture(arrow)));
    }

    private static List<BakedQuad> swap(List<BakedQuad> base, String texture) {
      TextureAtlasSprite sprite =
          Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(texture);
      ImmutableList.Builder<BakedQuad> out = ImmutableList.builder();
      for (BakedQuad quad : base) {
        if (quad.getSprite().getIconName().startsWith(PushButtonPlate.ORIGINAL_TEXTURE_PREFIX)) {
          out.add(new BakedQuadRetextured(quad, sprite));
        } else {
          out.add(quad);
        }
      }
      return out.build();
    }
  }
}
