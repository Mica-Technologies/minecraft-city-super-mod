package com.micatechnologies.minecraft.csm.venues.concourse;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.venues.BlockVenue;
import com.micatechnologies.minecraft.csm.venues.VenueRunCorners;
import javax.annotation.Nonnull;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A concourse piece that joins side by side into a run: the concession stand's back counter
 * (stainless cabinets and worktop with a backsplash), the suite bar counter (a walnut front, a
 * stone bar top, a brass foot rail, the work surface behind) and the suite drink rail (a ledge on
 * a slim panel along the suite front). Each block draws its own length; where the run stops it
 * draws an end panel. Runs turn L and T corners by themselves, as stairs do (#428): its one
 * {@link #SHAPE} property (actual state, worked out by {@link CsmRunCorners} among blocks of the
 * same piece) says whether a block is a straight piece, where its run stops, and which corner it
 * turns. One with another of its piece behind it facing across it is an outside corner, its
 * front and top wrapping round the outside of the L; one with another in front facing across it
 * is an inside corner, the fronts meeting inside the L. Two back to back, or side by side facing
 * opposite ways, stay two runs. A corner's box covers the whole block across. Nothing about the
 * run is stored, so worlds saved before the corners load unchanged.
 *
 * <p><b>Metadata</b>: the facing (S 0, W 1, N 2, E 3). The back counter faces the server
 * working at it (its doors), the bar counter its guests, the drink rail the event floor (its
 * guests sit behind it, on bar stools). The tops are a block high, so anything set on them
 * stands in the cell above at its floor.</p>
 *
 * @since 2026.10
 */
public class BlockConcourseRun extends BlockVenue {

  /** Which piece. */
  public enum Kind {
    /** The concession stand's back counter. */
    BACK_COUNTER(box(0, 0, 0, 16, 16, 16), Material.IRON, SoundType.METAL),
    /** The suite bar counter. */
    SUITE_BAR(box(0, 0, 0, 16, 16, 16), Material.WOOD, SoundType.WOOD),
    /** The suite drink rail. */
    DRINK_RAIL(box(0, 0, 0, 16, 16, 8.5), Material.WOOD, SoundType.WOOD);

    final AxisAlignedBB box;
    final Material material;
    final SoundType sound;

    Kind(AxisAlignedBB box, Material material, SoundType sound) {
      this.box = box;
      this.material = material;
      this.sound = sound;
    }
  }

  /** The run's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  private final Kind kind;

  /**
   * Constructs a run piece.
   *
   * @param registryName its registry name
   * @param kind         which piece
   */
  public BlockConcourseRun(String registryName, Kind kind) {
    super(registryName, kind.material, kind.sound, 1.5F);
    this.kind = kind;
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
  }

  static AxisAlignedBB box(double x0, double y0, double z0, double x1, double y1, double z1) {
    return new AxisAlignedBB(x0 / 16.0, y0 / 16.0, z0 / 16.0, x1 / 16.0, y1 / 16.0, z1 / 16.0);
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3));
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex();
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    return state.withProperty(SHAPE, VenueRunCorners.shape(world, pos, this, FACING));
  }

  /**
   * The piece's box; a corner covers the whole block across. The state is the actual one,
   * turned to the block's facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    if (state.getPropertyKeys().contains(SHAPE)) {
      return VenueRunCorners.box(kind.box, state.getValue(SHAPE));
    }
    return kind.box;
  }
}
