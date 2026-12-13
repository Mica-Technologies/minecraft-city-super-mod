package com.micatechnologies.minecraft.csm.codeutils;

import com.micatechnologies.minecraft.csm.Csm;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.pipeline.LightUtil;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.commons.lang3.tuple.Pair;

/**
 * Makes a texture's OptiFine emissive companion ({@code x_e.png}) glow without OptiFine.
 *
 * <p>OptiFine draws a texture's {@code _e} companion over it at full brightness, so a lit sign
 * or lamp reads as light at night. Without OptiFine the companion was never loaded and a lit
 * face was only as bright as the block light around it. A module registers the textures that
 * have a companion and the models that use them; each quad of those models drawn in the world
 * with one of the textures then gets a second quad in the same place, with the companion's
 * texture and a lightmap of 15 baked into it. Forge's block lighter keeps the brighter of a
 * quad's own lightmap and the world's ({@code VertexLighterFlat}, smooth lighting included), so
 * the companion is drawn at full brightness by the ordinary chunk mesh: no tile entity, no cost
 * per frame. The overlay has the same depth as the quad under it and is drawn after it, as
 * vanilla draws grass sides' overlay; transparent texels of the companion are cut out, so the
 * block must be drawn in a cutout layer.</p>
 *
 * <p>With OptiFine installed nothing is wrapped: OptiFine draws the companions itself. With
 * Forge's light pipeline turned off ({@code forgeLightPipelineEnabled=false}) the overlay is
 * lit as the world is, so the face looks as it did before. Items are left as they are.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class CsmEmissiveOverlay {

  /** A lightmap of block light 15, sky light 15, packed as two shorts (240 each). */
  private static final int FULL_BRIGHT = 0x00F000F0;

  private static final Set<ResourceLocation> TEXTURES = ConcurrentHashMap.newKeySet();
  private static final List<Predicate<ModelResourceLocation>> MODELS =
      new java.util.concurrent.CopyOnWriteArrayList<>();
  /** Each base sprite's companion, filled when the atlas is stitched. */
  private static final Map<TextureAtlasSprite, TextureAtlasSprite> COMPANIONS =
      new ConcurrentHashMap<>();
  /** Each base quad's overlay, made the first time the quad is drawn. */
  private static final Map<BakedQuad, BakedQuad> OVERLAYS = new ConcurrentHashMap<>();

  private static boolean installed;

  private CsmEmissiveOverlay() {
  }

  /**
   * Makes the companions of {@code textures} glow on the models {@code models} accepts. Call
   * from a module's client {@code preInit}.
   *
   * @param textures block textures ({@code csm:blocks/...}) that each have an {@code _e}
   *                 companion beside them
   * @param models   the models (blockstate variants) to give the overlay
   */
  public static synchronized void register(Collection<ResourceLocation> textures,
      Predicate<ModelResourceLocation> models) {
    TEXTURES.addAll(textures);
    MODELS.add(models);
    if (installed) {
      return;
    }
    installed = true;
    if (FMLClientHandler.instance().hasOptifine()) {
      Csm.getLogger().info("Emissive overlays: OptiFine is installed and draws them itself");
      return;
    }
    MinecraftForge.EVENT_BUS.register(new CsmEmissiveOverlay.Events());
    CsmBakedModelWrappers.register(CsmEmissiveOverlay::wrap);
  }

  @Nullable
  private static IBakedModel wrap(ModelResourceLocation location, IBakedModel model) {
    if (model instanceof Model) {
      return null;
    }
    for (Predicate<ModelResourceLocation> models : MODELS) {
      if (models.test(location)) {
        return new Model(model);
      }
    }
    return null;
  }

  /** The companion's location: {@code csm:blocks/x} to {@code csm:blocks/x_e}. */
  static ResourceLocation companion(ResourceLocation texture) {
    return new ResourceLocation(texture.getNamespace(), texture.getPath() + "_e");
  }

  /** Stitches the companions, which no model names, and maps each base sprite to its own. */
  public static final class Events {

    @SubscribeEvent
    public void onStitchPre(TextureStitchEvent.Pre event) {
      COMPANIONS.clear();
      OVERLAYS.clear();
      for (ResourceLocation texture : TEXTURES) {
        event.getMap().registerSprite(companion(texture));
      }
    }

    @SubscribeEvent
    public void onStitchPost(TextureStitchEvent.Post event) {
      for (ResourceLocation texture : TEXTURES) {
        TextureAtlasSprite base = event.getMap().getAtlasSprite(texture.toString());
        TextureAtlasSprite glow = event.getMap().getAtlasSprite(companion(texture).toString());
        if (base != event.getMap().getMissingSprite()
            && glow != event.getMap().getMissingSprite()) {
          COMPANIONS.put(base, glow);
        }
      }
    }
  }

  /**
   * The quad's overlay: its corners, the companion's texture at the same place on it, white,
   * full bright, and not shaded by its facing (light from a tube does not dim on a side face).
   */
  static BakedQuad overlay(BakedQuad quad, TextureAtlasSprite base, TextureAtlasSprite glow) {
    VertexFormat format = quad.getFormat();
    int position = -1;
    int uv = -1;
    for (int e = 0; e < format.getElementCount(); e++) {
      VertexFormatElement element = format.getElement(e);
      if (element.getUsage() == VertexFormatElement.EnumUsage.POSITION) {
        position = e;
      } else if (element.getUsage() == VertexFormatElement.EnumUsage.UV
          && element.getIndex() == 0) {
        uv = e;
      }
    }
    int[] in = quad.getVertexData();
    int[] out = new int[28];
    float[] p = new float[4];
    float[] t = new float[4];
    for (int v = 0; v < 4; v++) {
      LightUtil.unpack(in, p, format, v, position);
      LightUtil.unpack(in, t, format, v, uv);
      int o = v * 7;
      out[o] = Float.floatToRawIntBits(p[0]);
      out[o + 1] = Float.floatToRawIntBits(p[1]);
      out[o + 2] = Float.floatToRawIntBits(p[2]);
      out[o + 3] = 0xFFFFFFFF;
      out[o + 4] = Float.floatToRawIntBits(glow.getInterpolatedU(base.getUnInterpolatedU(t[0])));
      out[o + 5] = Float.floatToRawIntBits(glow.getInterpolatedV(base.getUnInterpolatedV(t[1])));
      out[o + 6] = FULL_BRIGHT;
    }
    return new BakedQuad(out, -1, quad.getFace(), glow, false, DefaultVertexFormats.BLOCK);
  }

  /** A model whose quads with a glowing texture each get their overlay after them. */
  static final class Model implements IBakedModel {

    private final IBakedModel parent;

    Model(IBakedModel parent) {
      this.parent = parent;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side,
        long rand) {
      List<BakedQuad> quads = parent.getQuads(state, side, rand);
      if (state == null || COMPANIONS.isEmpty()) {
        return quads;
      }
      List<BakedQuad> out = null;
      for (BakedQuad quad : quads) {
        TextureAtlasSprite glow = COMPANIONS.get(quad.getSprite());
        if (glow == null) {
          continue;
        }
        if (out == null) {
          out = new ArrayList<>(quads);
        }
        out.add(OVERLAYS.computeIfAbsent(quad, q -> overlay(q, q.getSprite(), glow)));
      }
      return out == null ? quads : out;
    }

    @Override
    public boolean isAmbientOcclusion() {
      return parent.isAmbientOcclusion();
    }

    @Override
    public boolean isAmbientOcclusion(IBlockState state) {
      return parent.isAmbientOcclusion(state);
    }

    @Override
    public boolean isGui3d() {
      return parent.isGui3d();
    }

    @Override
    public boolean isBuiltInRenderer() {
      return parent.isBuiltInRenderer();
    }

    @Override
    public TextureAtlasSprite getParticleTexture() {
      return parent.getParticleTexture();
    }

    @SuppressWarnings("deprecation")
    @Override
    public ItemCameraTransforms getItemCameraTransforms() {
      return parent.getItemCameraTransforms();
    }

    @Override
    public ItemOverrideList getOverrides() {
      return parent.getOverrides();
    }

    @Override
    public Pair<? extends IBakedModel, javax.vecmath.Matrix4f> handlePerspective(
        ItemCameraTransforms.TransformType type) {
      return parent.handlePerspective(type);
    }
  }
}
