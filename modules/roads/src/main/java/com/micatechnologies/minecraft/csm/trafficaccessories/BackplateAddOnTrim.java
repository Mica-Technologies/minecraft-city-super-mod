package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.trafficsignals.SignalHeadPitch;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.model.BakedModelWrapper;

/**
 * Cuts a backplate off where an add-on plate takes over from it.
 *
 * <p>An add-on plate is open at the end that meets the plate above it, and laps over that plate's
 * rim to make the two read as one. It sits only a tenth of a model unit in front, which is less
 * than the depth buffer can tell apart from a distance, so the covered rim used to show through as
 * a stripe across the joined plate, and its glow did from nearer still. Nothing can show through
 * where nothing is drawn, so the covered part of the face is left out.
 */
final class BackplateAddOnTrim {

  /** The furthest an add-on plate's block is from the plate it extends (the two-section one). */
  private static final int MAX_STEPS = 2;

  /** Where the head sits in a plate, across the way the plate runs, in blocks. */
  private static final float VERTICAL_OPENING_MIN = 2.0f / 16.0f;
  private static final float VERTICAL_OPENING_MAX = 14.0f / 16.0f;
  private static final float HORIZONTAL_OPENING_MIN = 0.0f;
  private static final float HORIZONTAL_OPENING_MAX = 12.0f / 16.0f;

  /** How far the open end of an add-on is from its own block's low corner, in model units. */
  private static final float ONE_SECTION_VERTICAL_END = 5.2f;
  private static final float TWO_SECTION_VERTICAL_END = 21.2f;
  private static final float ONE_SECTION_HORIZONTAL_END = 7.5f;
  private static final float TWO_SECTION_HORIZONTAL_END = 23.5f;

  private static final float EPSILON = 1.0e-4f;

  private BackplateAddOnTrim() {
  }

  /**
   * How far from the plate's own block the add-on's open end is, in blocks along the direction
   * the add-on lies in, or {@link Float#NaN} where no add-on continues this plate.
   *
   * <p>An add-on that is turned, tipped or hung differently from this plate does not cover it, so
   * it does not cut it either.
   */
  static float findCut(IBlockAccess world, BlockPos pos, EnumFacing facing, boolean horizontal,
      TrafficSignalBodyTilt tilt, Vec3d spanOffset, @Nullable SignalHeadPitch.Pose pitch) {
    if (facing.getAxis() == EnumFacing.Axis.Y) {
      return Float.NaN;
    }
    final EnumFacing toAddOn = directionToAddOn(facing, horizontal);
    for (int steps = 1; steps <= MAX_STEPS; steps++) {
      final BlockPos addOnPos = pos.offset(toAddOn, steps);
      final IBlockState addOn = world.getBlockState(addOnPos);
      if (!(addOn.getBlock() instanceof AbstractBlockSignalBackplate)
          || addOn.getBlock().getRegistryName() == null
          || addOn.getValue(AbstractBlockSignalBackplate.FACING) != facing) {
        continue;
      }
      final float cut =
          cutFor(addOn.getBlock().getRegistryName().getPath(), steps, horizontal);
      if (Float.isNaN(cut)) {
        continue;
      }
      final BlockPos headPos =
          AbstractBlockSignalBackplate.findSignalFor(world, addOnPos, facing);
      final boolean headless = headPos == null;
      final TrafficSignalBodyTilt addOnTilt = headless ? TrafficSignalBodyTilt.NONE
          : AbstractBlockSignalBackplate.tiltOf(world, headPos);
      final Vec3d addOnOffset = headless ? Vec3d.ZERO
          : AbstractBlockSignalBackplate.spanOffsetOf(world, headPos);
      final SignalHeadPitch.Pose addOnPitch =
          headless ? null : SignalHeadPitch.at(world, headPos);
      final boolean addOnHorizontal = addOn.getActualState(world, addOnPos)
          .getValue(AbstractBlockSignalBackplate.MODEL_VARIANT).isHorizontal();
      if (addOnHorizontal == horizontal && addOnTilt == tilt && addOnOffset.equals(spanOffset)
          && degreesOf(addOnPitch) == degreesOf(pitch)) {
        return cut;
      }
    }
    return Float.NaN;
  }

  /** The direction an add-on lies in: below, or at the end a horizontal plate's top turns to. */
  static EnumFacing directionToAddOn(EnumFacing facing, boolean horizontal) {
    return horizontal ? facing.rotateYCCW() : EnumFacing.DOWN;
  }

  /**
   * The cut for an add-on of this registry name this many blocks away, as a distance from the
   * plate's own block centre toward the add-on, or {@link Float#NaN} where the two do not join.
   */
  static float cutFor(String registryName, int steps, boolean horizontal) {
    final float end;
    if (registryName.startsWith("tlborderaddon") && steps == 1) {
      end = horizontal ? ONE_SECTION_HORIZONTAL_END : ONE_SECTION_VERTICAL_END;
    } else if (registryName.startsWith("tlborder5addon") && steps == 2) {
      end = horizontal ? TWO_SECTION_HORIZONTAL_END : TWO_SECTION_VERTICAL_END;
    } else {
      return Float.NaN;
    }
    return steps + 0.5f - end / 16.0f;
  }

  private static float degreesOf(@Nullable SignalHeadPitch.Pose pitch) {
    return pitch == null ? 0.0f : pitch.degrees;
  }

  /** The model with its face past the cut left out, or the model itself where there is none. */
  static IBakedModel trim(IBakedModel model, IBlockState state, EnumFacing facing,
      boolean horizontal, float cut) {
    return Float.isNaN(cut) ? model : new Trimmed(model, state, facing, horizontal, cut);
  }

  /**
   * One quad cut off at {@code cut}, the same quad where the cut does not touch it, or
   * {@code null} where all of it is past the cut.
   *
   * <p>The bar across the head's opening is kept whole: it closes the gap between the two
   * housings, and the add-on, which is open there, draws nothing over it. The back and edges are
   * kept too: they are one colour all over, so nothing shows through them, and the two plates have
   * to lap there or a hairline of sky opens at the joint. Texture coordinates are left as they are
   * because each quad samples a flat swatch.
   */
  @Nullable
  static BakedQuad trim(BakedQuad quad, EnumFacing facing, boolean horizontal, float cut) {
    if (quad.getFace() != facing) {
      return quad;
    }
    final EnumFacing toAddOn = directionToAddOn(facing, horizontal);
    final int along = toAddOn.getAxis().ordinal();
    final int sign = toAddOn.getAxisDirection().getOffset();
    final int across = (horizontal ? EnumFacing.Axis.Y : facing.rotateY().getAxis()).ordinal();
    final float openingMin = horizontal ? HORIZONTAL_OPENING_MIN : VERTICAL_OPENING_MIN;
    final float openingMax = horizontal ? HORIZONTAL_OPENING_MAX : VERTICAL_OPENING_MAX;
    final float limit = 0.5f + sign * cut;

    final int[] data = quad.getVertexData();
    final int stride = data.length / 4;
    int past = 0;
    boolean inOpening = true;
    for (int vertex = 0; vertex < 4; vertex++) {
      final float a = Float.intBitsToFloat(data[vertex * stride + along]);
      final float c = Float.intBitsToFloat(data[vertex * stride + across]);
      if ((a - limit) * sign > -EPSILON) {
        past++;
      }
      inOpening &= c > openingMin - EPSILON && c < openingMax + EPSILON;
    }
    if (past == 0 || inOpening) {
      return quad;
    }
    if (past == 4) {
      return null;
    }
    final int[] cutData = data.clone();
    for (int vertex = 0; vertex < 4; vertex++) {
      final int index = vertex * stride + along;
      if ((Float.intBitsToFloat(data[index]) - limit) * sign > 0.0f) {
        cutData[index] = Float.floatToRawIntBits(limit);
      }
    }
    return new BakedQuad(cutData, quad.getTintIndex(), quad.getFace(), quad.getSprite(),
        quad.shouldApplyDiffuseLighting(), quad.getFormat());
  }

  private static final class Trimmed extends BakedModelWrapper<IBakedModel> {

    private final Map<EnumFacing, List<BakedQuad>> bySide = new EnumMap<>(EnumFacing.class);
    private final List<BakedQuad> general;

    Trimmed(IBakedModel model, IBlockState state, EnumFacing facing, boolean horizontal,
        float cut) {
      super(model);
      for (EnumFacing side : EnumFacing.values()) {
        bySide.put(side, trimAll(model.getQuads(state, side, 0L), facing, horizontal, cut));
      }
      general = trimAll(model.getQuads(state, null, 0L), facing, horizontal, cut);
    }

    private static List<BakedQuad> trimAll(List<BakedQuad> quads, EnumFacing facing,
        boolean horizontal, float cut) {
      final List<BakedQuad> kept = new ArrayList<>(quads.size());
      for (BakedQuad quad : quads) {
        final BakedQuad trimmed = trim(quad, facing, horizontal, cut);
        if (trimmed != null) {
          kept.add(trimmed);
        }
      }
      return kept;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side,
        long rand) {
      return side == null ? general : bySide.get(side);
    }
  }
}
