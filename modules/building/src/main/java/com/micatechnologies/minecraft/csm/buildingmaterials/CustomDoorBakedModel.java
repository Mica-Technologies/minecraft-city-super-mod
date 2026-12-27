package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockBuildingDoor.Half;
import com.micatechnologies.minecraft.csm.buildingmaterials.BlockBuildingDoor.Hinge;
import com.micatechnologies.minecraft.csm.buildingmaterials.CustomDoorGeometry.Box;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.BlockPartFace;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.block.model.ModelRotation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.util.vector.Vector3f;

/**
 * The custom door's baked model: the shape from {@link CustomDoorGeometry}, each box faced with the
 * sprite of the material it wears, baked into the chunk like any block's.
 *
 * <p>The settings arrive through the block's extended state. The quads for one combination -- the
 * settings, half, facing, hinge, open or shut, paired, render pass -- are baked once and cached, so
 * a street of identical doors bakes them once. A material is drawn in the pass its own block draws
 * in: glass in the translucent pass, everything else in the cutout pass. A door that is moving
 * ({@link BlockCustomDoor#HIDDEN}) draws nothing here; the moving-door renderer draws it.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
@SideOnly(Side.CLIENT)
public class CustomDoorBakedModel implements IBakedModel {

  private static final FaceBakery BAKERY = new FaceBakery();

  private final Cache<Key, List<BakedQuad>> cache =
      CacheBuilder.newBuilder().maximumSize(4096).build();

  /** One combination the quads depend on. */
  private static final class Key {

    final CustomDoorSettings settings;
    final Half half;
    final EnumFacing facing;
    final Hinge hinge;
    final boolean open;
    final boolean paired;
    final BlockRenderLayer layer;

    Key(CustomDoorSettings settings, Half half, EnumFacing facing, Hinge hinge, boolean open,
        boolean paired, BlockRenderLayer layer) {
      this.settings = settings;
      this.half = half;
      this.facing = facing;
      this.hinge = hinge;
      this.open = open;
      this.paired = paired;
      this.layer = layer;
    }

    @Override
    public boolean equals(Object o) {
      if (!(o instanceof Key)) {
        return false;
      }
      Key k = (Key) o;
      return open == k.open && paired == k.paired && half == k.half && facing == k.facing
          && hinge == k.hinge && layer == k.layer && settings.equals(k.settings);
    }

    @Override
    public int hashCode() {
      return Objects.hash(settings, half, facing, hinge, open, paired, layer);
    }
  }

  @Override
  @Nonnull
  public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side,
      long rand) {
    if (side != null || !(state instanceof IExtendedBlockState)) {
      return Collections.emptyList();
    }
    IExtendedBlockState ext = (IExtendedBlockState) state;
    if (Boolean.TRUE.equals(ext.getValue(BlockCustomDoor.HIDDEN))) {
      return Collections.emptyList();
    }
    CustomDoorSettings settings = ext.getValue(BlockCustomDoor.SETTINGS);
    return quads(settings == null ? CustomDoorSettings.DEFAULT : settings,
        state.getValue(BlockBuildingDoor.HALF), state.getValue(BlockBuildingDoor.FACING),
        state.getValue(BlockBuildingDoor.HINGE), state.getValue(BlockBuildingDoor.OPEN),
        Boolean.TRUE.equals(ext.getValue(BlockCustomDoor.PAIRED)),
        MinecraftForgeClient.getRenderLayer());
  }

  /**
   * The quads for one combination; {@code layer} null for every pass at once (the moving-door
   * renderer).
   *
   * @since 1.0
   */
  public List<BakedQuad> quads(CustomDoorSettings settings, Half half, EnumFacing facing,
      Hinge hinge, boolean open, boolean paired, @Nullable BlockRenderLayer layer) {
    Key key = new Key(settings, half, facing, hinge, open, paired, layer);
    try {
      return cache.get(key, () -> bake(key));
    } catch (ExecutionException e) {
      return Collections.emptyList();
    }
  }

  private static BlockRenderLayer layerOf(IBlockState material) {
    return material.getBlock().getRenderLayer() == BlockRenderLayer.TRANSLUCENT
        ? BlockRenderLayer.TRANSLUCENT : BlockRenderLayer.CUTOUT_MIPPED;
  }

  private static List<BakedQuad> bake(Key k) {
    List<Box> boxes = k.open
        ? CustomDoorGeometry.open(k.settings.movement(), k.half, k.hinge, k.paired)
        : CustomDoorGeometry.closed(k.settings.movement(), k.half, k.hinge);
    ModelRotation rotation = ModelRotation.getModelRotation(0,
        (int) ((k.facing.getHorizontalAngle() + 180) % 360));
    List<BakedQuad> out = new ArrayList<>();
    for (Box b : boxes) {
      if (b.part == CustomDoorGeometry.Part.STICKER) {
        if (k.settings.proximity()
            && (k.layer == null || k.layer == BlockRenderLayer.CUTOUT_MIPPED)) {
          bakeSticker(b, rotation, out);
        }
        continue;
      }
      IBlockState material = b.part == CustomDoorGeometry.Part.FRAME ? k.settings.frame()
          : b.part == CustomDoorGeometry.Part.UPPER ? k.settings.upper() : k.settings.lower();
      if (k.layer != null && layerOf(material) != k.layer) {
        continue;
      }
      TextureAtlasSprite sprite = CustomDoorMaterials.sprite(material);
      int tint = CustomDoorMaterials.tint(material);
      Vector3f from = new Vector3f(b.x0, b.y0, b.z0);
      Vector3f to = new Vector3f(b.x1, b.y1, b.z1);
      for (EnumFacing face : EnumFacing.values()) {
        BlockPartFace part = new BlockPartFace(null, -1, "", new BlockFaceUV(uv(face, b), 0));
        BakedQuad quad = BAKERY.makeBakedQuad(from, to, part, sprite, face, rotation, null, false,
            true);
        colour(quad, tint);
        out.add(quad);
      }
    }
    return out;
  }

  /**
   * Bakes a material's colour (0xRRGGBB) into a new quad's vertices. Not a tint index: a door's
   * parts can each have a colour of their own, and the moving-door renderer has no block to ask.
   */
  private static void colour(BakedQuad quad, int rgb) {
    if (rgb == 0xFFFFFF) {
      return;
    }
    int[] data = quad.getVertexData();
    int size = quad.getFormat().getIntegerSize();
    for (int i = quad.getFormat().getColorOffset() / 4; i < data.length; i += size) {
      // A vertex colour is stored red first, in the low byte.
      int r = (data[i] & 0xFF) * (rgb >> 16 & 0xFF) / 255;
      int g = (data[i] >> 8 & 0xFF) * (rgb >> 8 & 0xFF) / 255;
      int b = (data[i] >> 16 & 0xFF) * (rgb & 0xFF) / 255;
      data[i] = data[i] & 0xFF000000 | b << 16 | g << 8 | r;
    }
  }

  /** The automatic door decal's texture, stitched by {@link CustomDoorRenderer.Events}. */
  static final String STICKER_SPRITE = "csm:blocks/doors/auto_door_sticker";

  /**
   * The decal: its two broad faces, the whole sprite on each. A face's own UV convention reads the
   * texture the right way round from either side, as a block's faces do. Which faces are broad
   * depends on how the door is turned (a swung leaf lies along X), so they are picked from the box.
   */
  private static void bakeSticker(Box b, ModelRotation rotation, List<BakedQuad> out) {
    TextureAtlasSprite sprite = Minecraft.getMinecraft().getTextureMapBlocks()
        .getAtlasSprite(STICKER_SPRITE);
    boolean thinInX = b.x1 - b.x0 < b.z1 - b.z0;
    EnumFacing[] faces = thinInX ? new EnumFacing[]{EnumFacing.EAST, EnumFacing.WEST}
        : new EnumFacing[]{EnumFacing.NORTH, EnumFacing.SOUTH};
    Vector3f from = new Vector3f(b.x0, b.y0, b.z0);
    Vector3f to = new Vector3f(b.x1, b.y1, b.z1);
    for (EnumFacing face : faces) {
      BlockPartFace part = new BlockPartFace(null, -1, "",
          new BlockFaceUV(new float[]{0, 0, 16, 16}, 0));
      out.add(BAKERY.makeBakedQuad(from, to, part, sprite, face, rotation, null, false, true));
    }
  }

  /** The UV Minecraft would take from a face's position, fitted into the sprite. */
  private static float[] uv(EnumFacing face, Box b) {
    float[] r = positionUv(face, b.x0, b.y0, b.z0, b.x1, b.y1, b.z1);
    float[] u = fit(r[0], r[2]);
    float[] v = fit(r[1], r[3]);
    return new float[]{u[0], v[0], u[1], v[1]};
  }

  /**
   * The UV Minecraft gives a box's face that names none, from where the box is, in sixteenths:
   * u0, v0, u1, v1. Past 0..16 for a box past the cell, so the caller fits it to the sprite.
   */
  static float[] positionUv(EnumFacing face, float x0, float y0, float z0, float x1, float y1,
      float z1) {
    switch (face) {
      case DOWN:
        return new float[]{x0, 16 - z1, x1, 16 - z0};
      case UP:
        return new float[]{x0, z0, x1, z1};
      case NORTH:
        return new float[]{16 - x1, 16 - y1, 16 - x0, 16 - y0};
      case SOUTH:
        return new float[]{x0, 16 - y1, x1, 16 - y0};
      case WEST:
        return new float[]{z0, 16 - y1, z1, 16 - y0};
      default:
        return new float[]{16 - z1, 16 - y1, 16 - z0, 16 - y0};
    }
  }

  /**
   * A span shifted by whole blocks into 0..16 if it fits there, else clamped: a span past the cell
   * (a door slid a block over) must not sample the neighbouring sprites on the atlas.
   */
  private static float[] fit(float a, float b) {
    float lo = Math.min(a, b);
    float hi = Math.max(a, b);
    float k = (float) Math.floor(lo / 16) * 16;
    if (hi - k <= 16) {
      lo -= k;
      hi -= k;
    } else {
      lo = Math.max(0, Math.min(16, lo));
      hi = Math.max(0, Math.min(16, hi));
    }
    return new float[]{lo, hi};
  }

  @Override
  public boolean isAmbientOcclusion() {
    return true;
  }

  @Override
  public boolean isGui3d() {
    return true;
  }

  @Override
  public boolean isBuiltInRenderer() {
    return false;
  }

  @Override
  @Nonnull
  public TextureAtlasSprite getParticleTexture() {
    return CustomDoorMaterials.sprite(CustomDoorSettings.DEFAULT.frame());
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public ItemCameraTransforms getItemCameraTransforms() {
    return ItemCameraTransforms.DEFAULT;
  }

  @Override
  @Nonnull
  public ItemOverrideList getOverrides() {
    return ItemOverrideList.NONE;
  }
}
