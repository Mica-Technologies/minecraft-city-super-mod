package com.micatechnologies.minecraft.csm.codeutils;

import com.google.common.collect.MapMaker;
import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.CsmConstants;
import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.pipeline.LightUtil;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.commons.lang3.tuple.Pair;

/**
 * Makes a texture's OptiFine emissive companion ({@code x_e.png}) glow without OptiFine.
 *
 * <p>OptiFine draws a texture's {@code _e} companion over it at full brightness, so a lit sign
 * or lamp reads as light at night. Without OptiFine the companion was never loaded and a lit
 * face was only as bright as the block light around it. Each quad of a CSM block model drawn in
 * the world with a listed texture now gets a second quad in the same place, with the companion's
 * texture and a lightmap of 15 baked into it. Forge's block lighter keeps the brighter of a
 * quad's own lightmap and the world's ({@code VertexLighterFlat}, smooth lighting included), so
 * the companion is drawn at full brightness by the ordinary chunk mesh: no tile entity, no cost
 * per frame. The overlay has the same depth as the quad under it and is drawn after it, as
 * vanilla draws grass sides' overlay.</p>
 *
 * <p><b>Which textures:</b> each module lists its own in
 * {@code assets/csm/emissive/<modid>.txt}, one {@code blocks/...} path a line, and Core reads
 * the lists of the modules installed each time the atlas is stitched. {@code EmissiveListTest}
 * fails the build on an {@code _e} texture that is in no list and not left out on purpose (the
 * signal backplates, whose renderer draws their retroreflection itself).</p>
 *
 * <p><b>Which models:</b> a CSM block model is wrapped when its quads use a listed texture, when
 * it shows no quads without a block state (a multipart), or when it is a {@link QuadsByState}
 * model that adds quads by state. The wrapper goes on outside every other
 * ({@link CsmBakedModelWrappers#registerLast}), so it sees the quads they add.</p>
 *
 * <p><b>Layers:</b> transparent texels of the companion are cut out, which only the cutout and
 * translucent passes do; in the solid pass they would be drawn black over the face. So a block
 * drawn in the solid pass gets no overlay, and the log names it once.</p>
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

  /** Where a module lists its textures: {@code csm:emissive/<modid>.txt}. */
  private static final String LIST_FOLDER = "emissive/";

  /** The listed textures of the installed modules, read when the atlas is stitched. */
  private static final Set<ResourceLocation> TEXTURES = ConcurrentHashMap.newKeySet();
  /** Each base sprite's companion, filled when the atlas is stitched. */
  private static final Map<TextureAtlasSprite, TextureAtlasSprite> COMPANIONS =
      new ConcurrentHashMap<>();
  /**
   * Each base quad's overlay, made the first time the quad is drawn. Keyed by the quad itself,
   * weakly, so a model that is dropped and baked again takes its old overlays with it. An overlay
   * must never refer to its base quad, or the entry would keep itself alive.
   */
  private static final Map<BakedQuad, BakedQuad> OVERLAYS = new MapMaker().weakKeys().makeMap();
  /** Blocks already named in the log as drawn in the solid pass. */
  private static final Set<Block> SOLID_NAMED = ConcurrentHashMap.newKeySet();

  private static boolean installed;

  /** Whether the overlay is drawing: set once by {@link #install()}, read from any thread. */
  private static volatile boolean active;

  private CsmEmissiveOverlay() {
  }

  /**
   * A baked model that adds quads by block state which {@code getQuads(null, ...)} does not
   * show, such as a filled rack's units. Such a model is always wrapped, since what it draws
   * cannot be seen ahead of time.
   */
  public interface QuadsByState {

  }

  /**
   * Starts drawing the companions, unless OptiFine is installed. Called once from Core's client
   * {@code preInit}.
   */
  public static synchronized void install() {
    if (installed) {
      return;
    }
    installed = true;
    if (FMLClientHandler.instance().hasOptifine()) {
      Csm.getLogger().info("Emissive overlays: OptiFine is installed and draws them itself");
      return;
    }
    MinecraftForge.EVENT_BUS.register(new CsmEmissiveOverlay.Events());
    MinecraftForge.EVENT_BUS.register(CsmEmissiveAnimationSync.class);
    CsmBakedModelWrappers.registerLast(CsmEmissiveOverlay::wrap);
    active = true;
  }

  /**
   * Whether CSM is drawing the emissive companions itself: true once {@link #install()} has
   * registered the overlay, false before that and whenever OptiFine is installed and draws them.
   *
   * <p>This method, this class's name and the list format ({@code assets/csm/emissive/<modid>.txt},
   * one {@code blocks/...} base texture a line, the companion at the same path plus {@code _e} in
   * the {@code csm} domain) are a contract with other mods: a mod that draws emissive companions
   * of its own calls this by reflection and skips the listed textures while it answers true, so
   * no texture is lit twice. Keep all three stable.</p>
   *
   * @return true while the overlay is baking its quads
   */
  public static boolean isActive() {
    return active;
  }

  @Nullable
  private static IBakedModel wrap(ModelResourceLocation location, IBakedModel model) {
    if (model instanceof Model || COMPANIONS.isEmpty() || !"csm".equals(location.getNamespace())
        || "inventory".equals(location.getVariant())) {
      return null;
    }
    return mayGlow(model) ? new Model(model) : null;
  }

  /**
   * Whether the model may draw a listed texture: one of its quads does, it shows none without a
   * state, or it adds them by state.
   */
  private static boolean mayGlow(IBakedModel model) {
    if (model instanceof QuadsByState) {
      return true;
    }
    int seen = 0;
    // OBJ parts not yet built answer from their materials instead of building their quads.
    CsmObjModelLoader.Probe probe = CsmObjModelLoader.probe();
    try {
      for (EnumFacing side : SIDES) {
        for (BakedQuad quad : model.getQuads(null, side, 0L)) {
          seen++;
          if (COMPANIONS.containsKey(quad.getSprite())) {
            return true;
          }
        }
      }
    } catch (RuntimeException e) {
      // A model that needs a state to draw: wrap it, since its quads cannot be seen here.
      return true;
    } finally {
      CsmObjModelLoader.endProbe();
    }
    return probe.glowingObjParts > 0 || (seen == 0 && probe.objParts == 0);
  }

  /** Whether a sprite has a companion on the atlas; known once the atlas is stitched. */
  static boolean hasCompanion(TextureAtlasSprite sprite) {
    return COMPANIONS.containsKey(sprite);
  }

  /** Every side and the general quads ({@code null}). */
  private static final EnumFacing[] SIDES = {null, EnumFacing.DOWN, EnumFacing.UP,
      EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST};

  /** The companion's location: {@code csm:blocks/x} to {@code csm:blocks/x_e}. */
  static ResourceLocation companion(ResourceLocation texture) {
    return new ResourceLocation(texture.getNamespace(), texture.getPath() + "_e");
  }

  /** Reads the lists of the installed CSM modules. */
  private static Set<ResourceLocation> readLists() {
    Set<ResourceLocation> out = new LinkedHashSet<>();
    for (ModContainer mod : Loader.instance().getActiveModList()) {
      String id = mod.getModId();
      if (!id.startsWith(CsmConstants.MOD_NAMESPACE)) {
        continue;
      }
      ResourceLocation list =
          new ResourceLocation(CsmConstants.MOD_NAMESPACE, LIST_FOLDER + id + ".txt");
      try (IResource resource = Minecraft.getMinecraft().getResourceManager()
          .getResource(list);
          BufferedReader reader = new BufferedReader(
              new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
        String line;
        while ((line = reader.readLine()) != null) {
          line = line.trim();
          if (!line.isEmpty() && !line.startsWith("#")) {
            out.add(new ResourceLocation(CsmConstants.MOD_NAMESPACE, line));
          }
        }
      } catch (FileNotFoundException e) {
        // This module has nothing that glows.
      } catch (IOException e) {
        Csm.getLogger().warn("Emissive overlays: could not read " + list, e);
      }
    }
    return out;
  }

  /** Stitches the companions, which no model names, and maps each base sprite to its own. */
  public static final class Events {

    @SubscribeEvent
    public void onStitchPre(TextureStitchEvent.Pre event) {
      COMPANIONS.clear();
      CsmEmissiveAnimationSync.clear();
      OVERLAYS.clear();
      TEXTURES.clear();
      TEXTURES.addAll(readLists());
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
      Csm.getLogger().info("Emissive overlays: " + COMPANIONS.size() + " of " + TEXTURES.size()
          + " listed textures have a companion on the atlas");
      CsmEmissiveAnimationSync.collect(COMPANIONS);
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

    /** The model this one draws the glow over; {@link CsmQuadSharing} shares its quads. */
    IBakedModel parent() {
      return parent;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side,
        long rand) {
      List<BakedQuad> quads = parent.getQuads(state, side, rand);
      if (state == null || quads.isEmpty() || COMPANIONS.isEmpty()) {
        return quads;
      }
      List<BakedQuad> out = null;
      for (BakedQuad quad : quads) {
        TextureAtlasSprite glow = COMPANIONS.get(quad.getSprite());
        if (glow == null) {
          continue;
        }
        if (out == null) {
          if (MinecraftForgeClient.getRenderLayer() == BlockRenderLayer.SOLID) {
            nameSolid(state.getBlock());
            return quads;
          }
          out = new ArrayList<>(quads);
        }
        out.add(OVERLAYS.computeIfAbsent(quad, q -> overlay(q, q.getSprite(), glow)));
      }
      return out == null ? quads : out;
    }

    private static void nameSolid(Block block) {
      if (SOLID_NAMED.add(block)) {
        Csm.getLogger().warn("Emissive overlays: " + block.getRegistryName()
            + " is drawn in the solid pass, so its glow is left out; draw it in a cutout pass");
      }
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
