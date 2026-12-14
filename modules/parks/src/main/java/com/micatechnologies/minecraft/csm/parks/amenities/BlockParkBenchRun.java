package com.micatechnologies.minecraft.csm.parks.amenities;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmJoinFamilies;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A park bench that joins into a run and turns L and T corners by itself, as stairs do (#428):
 * the timber, perforated steel and backless park benches ({@code gen_park_amenities.py}). Its one
 * {@link #SHAPE} property (actual state, never stored; Core's {@link CsmRunCorners}) replaces
 * {@link BlockParkBench}'s left and right: whether it is a straight piece, where its run stops,
 * and which corner it turns. A bench with another behind it facing across is an outside corner,
 * the seats round the outside of the L and the backs meeting inside; one with another in front
 * facing across is an inside corner, the seats meeting inside the L. Two benches back to back, or
 * side by side facing opposite ways, stay two benches.
 *
 * <p>The timber and the perforated steel bench, which have one profile, join each other
 * ({@link CsmJoinFamilies#same}: both are {@code park_bench}); the backless bench, whose seat is
 * deeper and has no back, joins only backless benches. Only the facing is stored, as it was when
 * these were {@link BlockParkBench}es with left and right joins, so a world saved then loads
 * unchanged. A corner is still a seat, and its box covers the whole block across at the bench's
 * height.</p>
 *
 * @since 2026.12
 */
public class BlockParkBenchRun extends BlockParkBench {

  /** The bench's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /**
   * Constructs a bench.
   *
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths: {x0, y0, z0, x1, y1, z1}
   */
  public BlockParkBenchRun(String registryName, int[] box) {
    super(registryName, box);
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  @Override
  protected IBlockState joinRun(IBlockState s, IBlockAccess world, BlockPos pos) {
    return s.withProperty(SHAPE, CsmRunCorners.shape(world, pos, this, FACING,
        BlockParkBenchRun::sameKind));
  }

  /**
   * Whether two blocks are one bench: park benches of one family in any finish, the backless
   * bench only with backless benches.
   *
   * @param self  the bench asking
   * @param other its neighbour
   *
   * @return whether they join
   *
   * @since 2026.12
   */
  public static boolean sameKind(Block self, @Nullable Block other) {
    return CsmJoinFamilies.same(self, other) && backless(self) == backless(other);
  }

  private static boolean backless(@Nullable Block block) {
    return block != null && block.getRegistryName() != null
        && block.getRegistryName().getPath().contains("backless");
  }

  /**
   * A corner covers the whole block across at the bench's height; a straight piece keeps the
   * bench's box. The state is the actual one, turned to the block's facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    AxisAlignedBB box = super.getBlockBoundingBox(state, source, pos);
    if (state.getPropertyKeys().contains(SHAPE) && !state.getValue(SHAPE).isStraight()) {
      return new AxisAlignedBB(0, box.minY, 0, 1, box.maxY, 1);
    }
    return box;
  }
}
