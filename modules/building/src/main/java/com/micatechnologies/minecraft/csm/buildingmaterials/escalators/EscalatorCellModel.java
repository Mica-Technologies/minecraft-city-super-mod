package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Balustrade;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Finish;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Speed;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Trim;
import com.micatechnologies.minecraft.csm.codeutils.CsmBakedModelWrappers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.pipeline.UnpackedBakedQuad;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * An escalator or walkway cell's model, baked here from its shape and look into the chunk mesh:
 * the steps or pallets, the skirts, the balustrade panels, the handrails and, on a landing, the
 * floor plate, comb plate and newel. Every part follows the nosing line ({@link CellGeometry}), so
 * neighbouring cells meet. The blockstate's own model is empty but for its particle texture.
 *
 * <p><b>The moving steps.</b> The treads and risers wear an animated texture that scrolls at the
 * run's own belt speed (one sprite a finish and {@link Speed}, its frame times set so the scroll
 * matches {@link Speed#blocksPerTick}); a run going the other way maps it the other way round,
 * and a stopped run wears the still frame. So nothing about a run costs anything a frame: it is
 * chunk geometry like a stair, and the scroll is the atlas's ordinary animated-texture upload,
 * twelve 16 px sprites for every run in the world together. The
 * geometry stays put and only the steps' grooves and seams travel, which reads as motion from any
 * distance a rider sees it from; moving the step solids themselves would need a special renderer
 * drawing every cell every frame.</p>
 *
 * <p>Quads are cached by look, facing and motion (a mall full of like escalators bakes each kind
 * once), and dropped when the atlas is stitched again. Glass goes in the translucent pass,
 * everything else in the solid pass; faces flush with the block's sides are handed out under
 * that side so the game culls them against a solid neighbour (a landing's floor-plate edges).</p>
 *
 * @version 1.0
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class EscalatorCellModel extends BakedModelWrapper<IBakedModel> {

  static final String BODY = "csm:blocks/stairsrailings/stainless";
  static final String GLASS = "csm:blocks/stairsrailings/glass";
  static final String STEEL = "csm:blocks/escalators/balustrade_steel";
  static final String PANEL = "csm:blocks/escalators/balustrade_panel";
  static final String LANDING = "csm:blocks/escalators/landing_plate";
  static final String TREAD = "csm:blocks/escalators/tread_";
  static final String MOVING = "_moving";
  static final String TRIM = "minecraft:blocks/concrete_";

  private static final Cache<Integer, Mesh> CACHE =
      CacheBuilder.newBuilder().maximumSize(2048).build();

  EscalatorCellModel(IBakedModel original) {
    super(original);
  }

  /** Registers the sprites and the wrapper; the Building client proxy's pre-initialisation. */
  public static void register() {
    MinecraftForge.EVENT_BUS.register(new Object() {
      @SubscribeEvent
      public void onStitch(TextureStitchEvent.Pre event) {
        for (String s : new String[]{BODY, GLASS, STEEL, PANEL, LANDING}) {
          event.getMap().registerSprite(new ResourceLocation(s));
        }
        for (Finish f : Finish.values()) {
          event.getMap().registerSprite(new ResourceLocation(TREAD + f.key()));
          for (Speed s : Speed.values()) {
            event.getMap().registerSprite(
                new ResourceLocation(TREAD + f.key() + MOVING + s.spriteSuffix()));
          }
        }
        CACHE.invalidateAll();
      }
    });
    CsmBakedModelWrappers.register(EscalatorCellModel::wrap);
  }

  /** Wraps every world variant of the cell; its item model is left alone. */
  @Nullable
  static IBakedModel wrap(ModelResourceLocation location, IBakedModel model) {
    if (model instanceof EscalatorCellModel || "inventory".equals(location.getVariant())
        || !"csm".equals(location.getNamespace())
        || !BlockEscalatorCell.REGISTRY_NAME.equals(location.getPath())) {
      return null;
    }
    return new EscalatorCellModel(model);
  }

  @Override
  public boolean isAmbientOcclusion() {
    // parts reach out of the block (the balustrade into the cell above), where vanilla's
    // occlusion samples the wrong neighbours
    return false;
  }

  /** The one Forge's block renderer asks; the wrapper would otherwise pass it to the base model. */
  @Override
  public boolean isAmbientOcclusion(@Nonnull IBlockState state) {
    return false;
  }

  @Override
  @Nonnull
  public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side,
      long rand) {
    if (!(state instanceof IExtendedBlockState)
        || !(state.getBlock() instanceof BlockEscalatorCell)) {
      return originalModel.getQuads(state, side, rand);
    }
    Integer look = ((IExtendedBlockState) state).getValue(BlockEscalatorCell.LOOK);
    if (look == null) {
      return originalModel.getQuads(state, side, rand);
    }
    EnumFacing facing = state.getValue(BlockEscalatorCell.FACING);
    RunMotion motion = state.getValue(BlockEscalatorCell.MOTION);
    int key = look | facing.getHorizontalIndex() << 14 | motion.ordinal() << 16;
    Mesh mesh;
    try {
      mesh = CACHE.get(key, () -> new Mesh(look, facing, motion));
    } catch (ExecutionException e) {
      return Collections.emptyList();
    }
    BlockRenderLayer layer = MinecraftForgeClient.getRenderLayer();
    if (layer == BlockRenderLayer.TRANSLUCENT) {
      return mesh.get(mesh.glass, side);
    }
    if (layer == null) {
      List<BakedQuad> all = new ArrayList<>(mesh.get(mesh.solid, side));
      all.addAll(mesh.get(mesh.glass, side));
      return all;
    }
    return mesh.get(mesh.solid, side);
  }

  // --- baking -------------------------------------------------------------------------------

  private static TextureAtlasSprite sprite(String name) {
    return Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(name);
  }

  /** One look's quads, by pass and by the side they are culled against (null: never culled). */
  static final class Mesh {

    final Map<EnumFacing, List<BakedQuad>> solid = new EnumMap<>(EnumFacing.class);
    final Map<EnumFacing, List<BakedQuad>> glass = new EnumMap<>(EnumFacing.class);
    final List<BakedQuad> solidFree = new ArrayList<>();
    final List<BakedQuad> glassFree = new ArrayList<>();

    private final EnumFacing facing;
    private final CellShape shape;
    private final int flow;
    private final TextureAtlasSprite body;
    private final TextureAtlasSprite tread;
    private final TextureAtlasSprite trim;
    private final TextureAtlasSprite panel;
    private final boolean glassPanel;

    Mesh(int look, EnumFacing facing, RunMotion motion) {
      this.facing = facing;
      this.shape = CellShape.byIndex(look & 15);
      int sides = look >> 4 & 3;
      Balustrade balustrade = Balustrade.values()[Math.min(look >> 6 & 3, 2)];
      Finish finish = Finish.values()[Math.min(look >> 8 & 3, 2)];
      Trim trimColour = Trim.values()[Math.min(look >> 10 & 3, 2)];
      Speed speed = Speed.values()[look >> 12 & 3];
      this.flow = motion == RunMotion.BACKWARD ? -1 : 1;
      boolean running = motion.sign() != 0;
      this.body = sprite(BODY);
      this.tread = sprite(TREAD + finish.key() + (running ? MOVING + speed.spriteSuffix() : ""));
      this.trim = sprite(TRIM + trimColour.key());
      this.glassPanel = balustrade == Balustrade.GLASS;
      this.panel = sprite(glassPanel ? GLASS : balustrade == Balustrade.STEEL ? STEEL : PANEL);
      body();
      for (int side : new int[]{RunPlan.LEFT, RunPlan.RIGHT}) {
        if ((sides & side) != 0) {
          balustrade(side == RunPlan.LEFT);
        }
      }
    }

    List<BakedQuad> get(Map<EnumFacing, List<BakedQuad>> map, @Nullable EnumFacing side) {
      if (side == null) {
        return map == solid ? solidFree : glassFree;
      }
      List<BakedQuad> l = map.get(side);
      return l == null ? Collections.emptyList() : l;
    }

    // --- the steps and the body ---

    private void body() {
      TextureAtlasSprite landing = sprite(LANDING);
      if (!shape.sloped()) {
        float plate0 = 0;
        float plate1 = 16;
        if (shape == CellShape.LANDING_LOW) {
          plate1 = 16 - CellGeometry.COMB;
          prism(plate1, 16, 0, 16, 16, 16, 16.5f, 16.5f, trim, Face.TOP, Face.START);
        } else if (shape == CellShape.LANDING_HIGH) {
          plate0 = CellGeometry.COMB;
          prism(0, plate0, 0, 16, 16, 16, 16.5f, 16.5f, trim, Face.TOP, Face.END);
        }
        boolean moving = shape.moving();
        Face[] faces = moving
            ? new Face[]{Face.BOTTOM, Face.START, Face.END}
            : new Face[]{Face.BOTTOM, Face.START, Face.END, Face.LEFT, Face.RIGHT};
        prism(0, 16, 0, 16, 0, 0, 16, 16, body, faces);
        if (moving) {
          flowTop(0, 16, 16, 16);
        } else {
          prism(plate0, plate1, 0, 16, 16, 16, 16, 16, landing, Face.TOP);
        }
        return;
      }
      if (shape.stepped()) {
        int n = shape.steps();
        float depth = 16f / n;
        float rise = (shape.nose1() - shape.nose0()) / n;
        prism(0, 16, 0, 16, shape.underside(0), shape.underside(16), 0, 0, body, Face.BOTTOM);
        float below = shape.nose0();
        for (int i = 0; i < n; i++) {
          float tread = shape.nose0() + rise * (i + 1);
          flowTop(i * depth, (i + 1) * depth, tread, tread);
          riser(i * depth, below, tread);
          below = tread;
        }
      } else {
        prism(0, 16, 0, 16, 0, 0, 0, 0, body, Face.BOTTOM);
        flowTop(0, 16, shape.nose0(), shape.nose1());
      }
      if (shape.endsBlock()) {
        prism(0, 16, 0, 16, 0, 0, 16, 16, body, Face.END);
      }
    }

    /** A moving tread or pallet surface from u0 to u1, its height y0 to y1. */
    private void flowTop(float u0, float u1, float y0, float y1) {
      float[][] p = {{u0, y0, 0}, {u0, y0, 16}, {u1, y1, 16}, {u1, y1, 0}};
      float[][] uv = new float[4][];
      for (int i = 0; i < 4; i++) {
        float t = flow > 0 ? p[i][0] : 16 - p[i][0];
        uv[i] = new float[]{p[i][2], t};
      }
      quad(p, uv, tread, new float[]{0, 1, 0}, false);
    }

    /** A riser at u from y0 to y1, its texture travelling up (or down) with the steps. */
    private void riser(float u, float y0, float y1) {
      if (y1 <= y0) {
        return;
      }
      float[][] p = {{u, y0, 0}, {u, y0, 16}, {u, y1, 16}, {u, y1, 0}};
      float lo = (float) Math.floor(y0 / 16) * 16;
      float[][] uv = new float[4][];
      for (int i = 0; i < 4; i++) {
        float t = clamp(p[i][1] - lo);
        uv[i] = new float[]{p[i][2], flow > 0 ? t : 16 - t};
      }
      quad(p, uv, tread, new float[]{-1, 0, 0}, false);
    }

    // --- the balustrade ---

    private void balustrade(boolean left) {
      float[] span = CellGeometry.balustradeSpan(shape);
      float u0 = span[0];
      float u1 = span[1];
      float n0 = shape.nose(u0);
      float n1 = shape.nose(u1);
      boolean landing = !shape.moving();
      Face newel = shape == CellShape.LANDING_LOW ? Face.START
          : shape == CellShape.LANDING_HIGH ? Face.END : null;
      // skirt: from the floor (a landing's plate) to SKIRT over the nosing line
      float sw0 = left ? 0 : 16 - CellGeometry.SKIRT_DEPTH;
      float sw1 = sw0 + CellGeometry.SKIRT_DEPTH;
      float b0 = landing ? 16 : shape.underside(u0);
      float b1 = landing ? 16 : shape.underside(u1);
      prism(u0, u1, sw0, sw1, b0, b1, n0 + CellGeometry.SKIRT, n1 + CellGeometry.SKIRT, body,
          faces(left, newel, Face.TOP));
      // panel
      float pw0 = glassPanel ? (left ? 0.25f : 15.25f) : sw0;
      float pw1 = glassPanel ? pw0 + 0.5f : sw1;
      prism(u0, u1, pw0, pw1, n0 + CellGeometry.SKIRT, n1 + CellGeometry.SKIRT,
          n0 + CellGeometry.RAIL_LOW, n1 + CellGeometry.RAIL_LOW, panel, faces(left, newel));
      // handrail, a little proud of the panel on both faces
      float hw0 = left ? -0.5f : 14.5f;
      float hw1 = hw0 + 2;
      prism(u0, u1, hw0, hw1, n0 + CellGeometry.RAIL_LOW, n1 + CellGeometry.RAIL_LOW,
          n0 + CellGeometry.RAIL_TOP, n1 + CellGeometry.RAIL_TOP, trim,
          faces(left, newel, Face.TOP, Face.BOTTOM));
      if (newel != null) {
        // the newel: the handrail turning down at the landing's end
        float a = newel == Face.START ? u0 - 1.5f : u1;
        float b = newel == Face.START ? u0 : u1 + 1.5f;
        float top = 16 + CellGeometry.RAIL_TOP;
        prism(a, b, hw0, hw1, 16 + CellGeometry.SKIRT, 16 + CellGeometry.SKIRT, top, top, trim,
            Face.TOP, Face.BOTTOM, Face.LEFT, Face.RIGHT, newel);
      }
    }

    /** The faces of a balustrade part: both its sides, any extras, and its newel end. */
    private static Face[] faces(boolean left, @Nullable Face newel, Face... extra) {
      List<Face> f = new ArrayList<>();
      f.add(Face.LEFT);
      f.add(Face.RIGHT);
      Collections.addAll(f, extra);
      if (newel != null) {
        f.add(newel);
      }
      return f.toArray(new Face[0]);
    }

    // --- geometry ---

    enum Face { TOP, BOTTOM, LEFT, RIGHT, START, END }

    /**
     * A box along u from u0 to u1 and across w0 to w1, its bottom running from b0 to b1 and its
     * top from t0 to t1 (a sheared prism, so a part follows the nosing line).
     */
    private void prism(float u0, float u1, float w0, float w1, float b0, float b1, float t0,
        float t1, TextureAtlasSprite sprite, Face... faces) {
      for (Face f : faces) {
        float[][] p;
        float[] normal;
        switch (f) {
          case TOP:
            p = new float[][]{{u0, t0, w0}, {u0, t0, w1}, {u1, t1, w1}, {u1, t1, w0}};
            normal = new float[]{0, 1, 0};
            break;
          case BOTTOM:
            p = new float[][]{{u0, b0, w0}, {u1, b1, w0}, {u1, b1, w1}, {u0, b0, w1}};
            normal = new float[]{0, -1, 0};
            break;
          case LEFT:
            p = new float[][]{{u0, b0, w0}, {u0, t0, w0}, {u1, t1, w0}, {u1, b1, w0}};
            normal = new float[]{0, 0, -1};
            break;
          case RIGHT:
            p = new float[][]{{u0, b0, w1}, {u1, b1, w1}, {u1, t1, w1}, {u0, t0, w1}};
            normal = new float[]{0, 0, 1};
            break;
          case START:
            p = new float[][]{{u0, b0, w0}, {u0, b0, w1}, {u0, t0, w1}, {u0, t0, w0}};
            normal = new float[]{-1, 0, 0};
            break;
          default:
            p = new float[][]{{u1, b1, w0}, {u1, t1, w0}, {u1, t1, w1}, {u1, b1, w1}};
            normal = new float[]{1, 0, 0};
            break;
        }
        if (degenerate(p)) {
          continue;
        }
        quad(p, uvs(p, f), sprite, normal, sprite == panel && glassPanel);
      }
    }

    private static boolean degenerate(float[][] p) {
      float minY = Float.MAX_VALUE;
      float maxY = -Float.MAX_VALUE;
      float minU = Float.MAX_VALUE;
      float maxU = -Float.MAX_VALUE;
      float minW = Float.MAX_VALUE;
      float maxW = -Float.MAX_VALUE;
      for (float[] v : p) {
        minU = Math.min(minU, v[0]);
        maxU = Math.max(maxU, v[0]);
        minY = Math.min(minY, v[1]);
        maxY = Math.max(maxY, v[1]);
        minW = Math.min(minW, v[2]);
        maxW = Math.max(maxW, v[2]);
      }
      int flat = (maxU - minU < 1e-4 ? 1 : 0) + (maxY - minY < 1e-4 ? 1 : 0)
          + (maxW - minW < 1e-4 ? 1 : 0);
      return flat >= 2;
    }

    /**
     * Texture coordinates by position, each range kept inside the sprite. A side face's v is
     * taken above the nosing line's climb, so a sheared part (a skirt, a panel, a handrail) keeps
     * its texture's height all along an incline instead of being squashed at its upper end.
     */
    private float[][] uvs(float[][] p, Face f) {
      boolean side = f == Face.LEFT || f == Face.RIGHT;
      float lo = Float.MAX_VALUE;
      for (float[] v : p) {
        lo = Math.min(lo, v[1] - (side ? climb(v[0]) : 0));
      }
      lo = (float) Math.floor(lo / 16) * 16;
      float[][] uv = new float[4][];
      for (int i = 0; i < 4; i++) {
        float u = p[i][0];
        float y = p[i][1];
        float w = p[i][2];
        switch (f) {
          case TOP:
          case BOTTOM:
            uv[i] = new float[]{clamp(w), clamp(u)};
            break;
          case LEFT:
          case RIGHT:
            uv[i] = new float[]{clamp(u), 16 - clamp(y - climb(u) - lo)};
            break;
          default:
            uv[i] = new float[]{clamp(w), 16 - clamp(y - lo)};
            break;
        }
      }
      return uv;
    }

    /** How far the nosing line has climbed by {@code u}, px (0 on a level cell). */
    private float climb(float u) {
      return shape.nose(clamp(u)) - shape.nose0();
    }

    private static float clamp(float v) {
      return Math.max(0, Math.min(16, v));
    }

    /**
     * Bakes one quad from four points of the cell's frame (px) and their texture coordinates
     * (px), wound to face {@code normal} (also in the cell's frame).
     */
    private void quad(float[][] p, float[][] uv, TextureAtlasSprite sprite, float[] normal,
        boolean isGlass) {
      double[][] v = new double[4][];
      for (int i = 0; i < 4; i++) {
        v[i] = CellGeometry.point(p[i][0], p[i][1], p[i][2], facing);
      }
      double[] o = CellGeometry.point(0, 0, 0, facing);
      double[] d = CellGeometry.point(normal[0] * 16, normal[1] * 16, normal[2] * 16, facing);
      double[] want = {d[0] - o[0], d[1] - o[1], d[2] - o[2]};
      double[] n = cross(sub(v[1], v[0]), sub(v[2], v[0]));
      if (n[0] * want[0] + n[1] * want[1] + n[2] * want[2] < 0) {
        double[] t = v[1];
        v[1] = v[3];
        v[3] = t;
        float[] tu = uv[1];
        uv[1] = uv[3];
        uv[3] = tu;
      }
      double len = Math.sqrt(want[0] * want[0] + want[1] * want[1] + want[2] * want[2]);
      float nx = (float) (want[0] / len);
      float ny = (float) (want[1] / len);
      float nz = (float) (want[2] / len);
      EnumFacing face = EnumFacing.getFacingFromVector(nx, ny, nz);

      VertexFormat format = DefaultVertexFormats.ITEM;
      UnpackedBakedQuad.Builder b = new UnpackedBakedQuad.Builder(format);
      b.setQuadOrientation(face);
      b.setTexture(sprite);
      b.setApplyDiffuseLighting(true);
      for (int i = 0; i < 4; i++) {
        for (int e = 0; e < format.getElementCount(); e++) {
          VertexFormatElement el = format.getElement(e);
          switch (el.getUsage()) {
            case POSITION:
              b.put(e, (float) v[i][0], (float) v[i][1], (float) v[i][2], 1f);
              break;
            case COLOR:
              b.put(e, 1f, 1f, 1f, 1f);
              break;
            case UV:
              if (el.getIndex() == 0) {
                b.put(e, sprite.getInterpolatedU(uv[i][0]), sprite.getInterpolatedV(uv[i][1]),
                    0f, 1f);
              } else {
                b.put(e);
              }
              break;
            case NORMAL:
              b.put(e, nx, ny, nz, 0f);
              break;
            default:
              b.put(e);
              break;
          }
        }
      }
      BakedQuad q = b.build();
      EnumFacing cull = cullSide(v, face);
      if (cull == null) {
        (isGlass ? glassFree : solidFree).add(q);
      } else {
        (isGlass ? glass : solid).computeIfAbsent(cull, k -> new ArrayList<>()).add(q);
      }
    }

    /**
     * The block side a quad lies flat against, facing out of the block and inside its bounds, or
     * {@code null}: only those may be culled by a solid neighbour.
     */
    @Nullable
    private static EnumFacing cullSide(double[][] v, EnumFacing face) {
      final double eps = 1e-4;
      for (double[] p : v) {
        for (double c : p) {
          if (c < -eps || c > 1 + eps) {
            return null;
          }
        }
      }
      int axis = face.getAxis().ordinal();   // X 0, Y 1, Z 2
      double plane = face.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE ? 1 : 0;
      for (double[] p : v) {
        if (Math.abs(p[axis] - plane) > eps) {
          return null;
        }
      }
      return face;
    }

    private static double[] sub(double[] a, double[] b) {
      return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static double[] cross(double[] a, double[] b) {
      return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2],
          a[0] * b[1] - a[1] * b[0]};
    }
  }
}
