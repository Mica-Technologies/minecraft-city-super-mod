package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.CsmBakedModelWrappers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A door's model, moved to its cell's centre plane when the door stands between panes (#395).
 *
 * <p>The block says which way to move it in its extended state ({@link BlockBuildingDoor#CENTRE},
 * read from the neighbours as the chunk is built); with nothing there the model is the door's own,
 * untouched. Moving the quads here, rather than baking a centred copy of every model behind a new
 * blockstate property, adds no state and no baked variant: a property would have doubled the
 * variants of every door. The open models move by the same amount as the shut ones, so the open
 * leaf still lies where the swing about the (moved) hinge ends.</p>
 *
 * <p>A face culled against the neighbour it is flush with is no longer flush once moved along the
 * door's depth, so the faces culled toward the front and back are drawn with the unculled ones;
 * faces culled up, down or to the sides stay on their planes and keep their culling. The moved
 * quads are made once per block state, pass, direction and side, and kept: one baked model can
 * serve every state of the door (shut and open alike), so a key without the state handed the
 * first state's quads to all the others and an open centred door was drawn shut.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class DoorCentringModel extends BakedModelWrapper<IBakedModel> {

  /** How far a centred door moves, in blocks. */
  private static final float SHIFT = (float) (DoorCentring.SHIFT_PX / 16);

  private final Map<IBlockState, Map<Integer, List<BakedQuad>>> moved =
      new ConcurrentHashMap<>();

  public DoorCentringModel(IBakedModel original) {
    super(original);
  }

  @Override
  @Nonnull
  public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side,
      long rand) {
    EnumFacing way = way(state);
    if (way == null) {
      return super.getQuads(state, side, rand);
    }
    if (side != null && side.getAxis() == way.getAxis()) {
      return Collections.emptyList(); // drawn unculled, with the general quads
    }
    BlockRenderLayer layer = MinecraftForgeClient.getRenderLayer();
    int key = ((layer == null ? 0 : layer.ordinal() + 1) * 6 + way.getIndex()) * 7
        + (side == null ? 6 : side.getIndex());
    IBlockState clean = ((IExtendedBlockState) state).getClean();
    Map<Integer, List<BakedQuad>> forState =
        moved.computeIfAbsent(clean, s -> new ConcurrentHashMap<>());
    List<BakedQuad> cached = forState.get(key);
    if (cached != null) {
      return cached;
    }
    List<BakedQuad> source = new ArrayList<>(super.getQuads(state, side, rand));
    if (side == null) {
      source.addAll(super.getQuads(state, way, rand));
      source.addAll(super.getQuads(state, way.getOpposite(), rand));
    }
    List<BakedQuad> out = new ArrayList<>(source.size());
    for (BakedQuad quad : source) {
      out.add(move(quad, way));
    }
    out = Collections.unmodifiableList(out);
    forState.put(key, out);
    return out;
  }

  /** Which way the door is moved, or null if it is not. */
  @Nullable
  private static EnumFacing way(@Nullable IBlockState state) {
    if (!(state instanceof IExtendedBlockState)) {
      return null;
    }
    IExtendedBlockState ext = (IExtendedBlockState) state;
    return ext.getUnlistedNames().contains(BlockBuildingDoor.CENTRE)
        ? ext.getValue(BlockBuildingDoor.CENTRE) : null;
  }

  /** A copy of {@code quad} moved {@link #SHIFT} blocks toward {@code way}. */
  static BakedQuad move(BakedQuad quad, EnumFacing way) {
    VertexFormat format = quad.getFormat();
    int offset = positionOffset(format);
    if (offset < 0) {
      return quad;
    }
    int[] data = quad.getVertexData().clone();
    int stride = format.getIntegerSize();
    float dx = way.getXOffset() * SHIFT;
    float dz = way.getZOffset() * SHIFT;
    for (int v = 0; v < 4; v++) {
      int i = v * stride + offset;
      data[i] = Float.floatToRawIntBits(Float.intBitsToFloat(data[i]) + dx);
      data[i + 2] = Float.floatToRawIntBits(Float.intBitsToFloat(data[i + 2]) + dz);
    }
    return new BakedQuad(data, quad.getTintIndex(), quad.getFace(), quad.getSprite(),
        quad.shouldApplyDiffuseLighting(), format);
  }

  /** Where a vertex's position starts, in ints, or -1 if it is not three floats. */
  private static int positionOffset(VertexFormat format) {
    for (int i = 0; i < format.getElementCount(); i++) {
      VertexFormatElement element = format.getElement(i);
      if (element.getUsage() == VertexFormatElement.EnumUsage.POSITION) {
        return element.getType() == VertexFormatElement.EnumType.FLOAT
            && element.getElementCount() >= 3 ? format.getOffset(i) / 4 : -1;
      }
    }
    return -1;
  }

  /** The registry names of the doors that centre, found on first use. */
  private static volatile Set<String> centrable;

  /**
   * Puts the centring model round a swinging door's world models, outside any
   * {@link DoorLayerModel}. Registered with {@link CsmBakedModelWrappers} after that one, so it
   * is applied however the models are baked (VintageFix included).
   *
   * @param location the model's location
   * @param model    the baked model
   * @return the wrapped model, or {@code null} to leave it
   * @since 1.0
   */
  @Nullable
  public static IBakedModel wrap(ModelResourceLocation location, IBakedModel model) {
    if (model instanceof DoorCentringModel || "inventory".equals(location.getVariant())
        || !centrableDoors().contains(location.getNamespace() + ":" + location.getPath())) {
      return null;
    }
    return new DoorCentringModel(model);
  }

  private static Set<String> centrableDoors() {
    Set<String> names = centrable;
    if (names == null) {
      names = ForgeRegistries.BLOCKS.getValuesCollection().stream()
          .filter(b -> b instanceof BlockBuildingDoor && ((BlockBuildingDoor) b).centrable())
          .map(Block::getRegistryName).filter(Objects::nonNull)
          .map(Object::toString).collect(Collectors.toSet());
      centrable = names;
    }
    return names;
  }
}
