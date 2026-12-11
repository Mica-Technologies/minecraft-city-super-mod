package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.CsmBakedModelWrappers;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.DeviceTilt;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Turns a tilted device's baked model -- a detection sensor or a preempt detector -- by its
 * {@link DeviceTilt}, so it points down the same approach as the signal heads beside it.
 *
 * <p>Every world variant of every {@link DeviceTilt.Tiltable} block with a pivot is wrapped,
 * through {@link CsmBakedModelWrappers} so it works under VintageFix's dynamic baking too. For
 * {@code NONE} (the usual case) the variant's own quads go out untouched. For a tilt, all the
 * variant's quads, culled faces included (a turned face no longer lies on the block's side), are
 * turned about the vertical axis through the device's mount by the tilt's exact angle, positions
 * and normals both, and returned as unculled; each wrapped variant keeps its turned lists per
 * state and tilt, a dozen lists at most. The result is chunk geometry: nothing runs per frame.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class DeviceTiltModels {

  private DeviceTiltModels() {
  }

  /** Registers the wrapper; called from the Roads client proxy's pre-initialization. */
  public static void register() {
    CsmBakedModelWrappers.register(DeviceTiltModels::wrap);
  }

  @Nullable
  private static IBakedModel wrap(ModelResourceLocation location, IBakedModel model) {
    if (model instanceof Tilted || "inventory".equals(location.getVariant())) {
      return null;
    }
    Block block = ForgeRegistries.BLOCKS.getValue(
        new ResourceLocation(location.getNamespace(), location.getPath()));
    if (!(block instanceof DeviceTilt.Tiltable)) {
      return null;
    }
    float[] pivot = ((DeviceTilt.Tiltable) block).getTiltPivot();
    return pivot == null ? null : new Tilted(model, pivot);
  }

  /** A variant turned by its device's tilt. */
  static final class Tilted extends BakedModelWrapper<IBakedModel> {

    private final float[] pivot;
    private final Map<Key, List<BakedQuad>> cache = new ConcurrentHashMap<>();

    Tilted(IBakedModel original, float[] pivot) {
      super(original);
      this.pivot = pivot;
    }

    @Override
    @Nonnull
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side,
        long rand) {
      if (!(state instanceof IExtendedBlockState)
          || !state.getPropertyKeys().contains(AbstractBlockRotatableNSEW.FACING)) {
        return originalModel.getQuads(state, side, rand);
      }
      TrafficSignalBodyTilt tilt = ((IExtendedBlockState) state).getValue(DeviceTilt.PROPERTY);
      if (tilt == null || tilt == TrafficSignalBodyTilt.NONE) {
        return originalModel.getQuads(state, side, rand);
      }
      if (side != null) {
        return Collections.emptyList();
      }
      IBlockState clean = ((IExtendedBlockState) state).getClean();
      return cache.computeIfAbsent(new Key(clean, tilt), k -> turn(state, rand,
          state.getValue(AbstractBlockRotatableNSEW.FACING), tilt));
    }

    private List<BakedQuad> turn(IBlockState state, long rand, EnumFacing facing,
        TrafficSignalBodyTilt tilt) {
      // The pivot is given in the model's own frame, drawn facing north; the variant has already
      // been turned to its facing, so turn the pivot the same way (a blockstate's y, which is the
      // heads' base rotation about +Y).
      double f = Math.toRadians(
          AbstractBlockControllableSignalHead.getTiltedRotation(TrafficSignalBodyTilt.NONE,
              facing));
      double px0 = pivot[0] - 0.5;
      double pz0 = pivot[1] - 0.5;
      float px = (float) (px0 * Math.cos(f) + pz0 * Math.sin(f) + 0.5);
      float pz = (float) (-px0 * Math.sin(f) + pz0 * Math.cos(f) + 0.5);

      double a = Math.toRadians(tilt.getDegrees());
      float c = (float) Math.cos(a);
      float s = (float) Math.sin(a);

      List<BakedQuad> out = new ArrayList<>();
      add(out, originalModel.getQuads(state, null, rand), px, pz, c, s);
      for (EnumFacing face : EnumFacing.values()) {
        add(out, originalModel.getQuads(state, face, rand), px, pz, c, s);
      }
      return Collections.unmodifiableList(out);
    }

    private static void add(List<BakedQuad> out, List<BakedQuad> quads, float px, float pz,
        float c, float s) {
      for (BakedQuad quad : quads) {
        out.add(turnQuad(quad, px, pz, c, s));
      }
    }
  }

  /**
   * One quad turned about the vertical axis through ({@code px}, {@code pz}) by the angle whose
   * cosine and sine are {@code c} and {@code s}, as {@code glRotatef} turns about +Y:
   * {@code x' = x c + z s}, {@code z' = -x s + z c}.
   */
  static BakedQuad turnQuad(BakedQuad quad, float px, float pz, float c, float s) {
    VertexFormat format = quad.getFormat();
    int[] data = quad.getVertexData().clone();
    int stride = format.getIntegerSize();
    int position = -1;
    int normal = -1;
    for (int i = 0; i < format.getElementCount(); i++) {
      VertexFormatElement element = format.getElement(i);
      if (element.getUsage() == VertexFormatElement.EnumUsage.POSITION
          && element.getType() == VertexFormatElement.EnumType.FLOAT) {
        position = format.getOffset(i) / 4;
      } else if (element.getUsage() == VertexFormatElement.EnumUsage.NORMAL
          && element.getType() == VertexFormatElement.EnumType.BYTE) {
        normal = format.getOffset(i) / 4;
      }
    }
    int vertices = data.length / stride;
    for (int v = 0; v < vertices; v++) {
      int o = v * stride;
      if (position >= 0) {
        float x = Float.intBitsToFloat(data[o + position]) - px;
        float z = Float.intBitsToFloat(data[o + position + 2]) - pz;
        data[o + position] = Float.floatToRawIntBits(x * c + z * s + px);
        data[o + position + 2] = Float.floatToRawIntBits(-x * s + z * c + pz);
      }
      if (normal >= 0) {
        int packed = data[o + normal];
        float nx = (byte) (packed & 0xFF);
        float nz = (byte) ((packed >> 16) & 0xFF);
        int rx = Math.round(nx * c + nz * s);
        int rz = Math.round(-nx * s + nz * c);
        data[o + normal] = (packed & 0xFF00FF00) | (rx & 0xFF) | ((rz & 0xFF) << 16);
      }
    }
    EnumFacing face = quad.getFace();
    if (face != null && face.getAxis() != EnumFacing.Axis.Y) {
      float fx = face.getXOffset();
      float fz = face.getZOffset();
      face = EnumFacing.getFacingFromVector(fx * c + fz * s, 0f, -fx * s + fz * c);
    }
    return new BakedQuad(data, quad.getTintIndex(), face, quad.getSprite(),
        quad.shouldApplyDiffuseLighting(), format);
  }

  /** The cache key: the variant's state and the tilt. */
  private static final class Key {

    private final IBlockState state;
    private final TrafficSignalBodyTilt tilt;

    Key(IBlockState state, TrafficSignalBodyTilt tilt) {
      this.state = state;
      this.tilt = tilt;
    }

    @Override
    public boolean equals(Object o) {
      if (!(o instanceof Key)) {
        return false;
      }
      Key k = (Key) o;
      return k.state == state && k.tilt == tilt;
    }

    @Override
    public int hashCode() {
      return Objects.hash(System.identityHashCode(state), tilt);
    }
  }
}
