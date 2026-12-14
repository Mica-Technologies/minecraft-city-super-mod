package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmGlassLayer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.codeutils.ICsmGlassFronted;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A nurse-station glass privacy screen: a glass panel in an aluminium shoe, standing on the far
 * edge of the counter it is placed on. One class, constructed by registry name
 * ({@code nurse_screen_clear}, {@code nurse_screen_frosted}).
 *
 * <p>Stored: the facing only (horizontal index, S0 W1 N2 E3), the way the player looked when
 * placing it from behind the counter; the screen stands along that side of its cell. Screens side
 * by side facing the same way join into one run, clear and frosted alike: the glass and shoe run
 * on, and a post is drawn only at each end. The run turns L and T corners by itself, as stairs
 * do, following the counter under it (#428): its one {@link #SHAPE} property (actual state; Core's
 * {@link CsmRunCorners}) says where it stops and which corner it turns, the glass wrapping round
 * the outside of the counter's corner or meeting inside it at a corner post. Screens facing
 * opposite ways never join. 48 states (16 before the corners, as {@code left} and {@code right});
 * only the facing is stored, so saved worlds load unchanged. The models come from
 * {@code gen_wall_finishes.py}.</p>
 *
 * @version 1.0
 * @since 2026.10
 */
public class BlockNurseScreen extends AbstractBlock implements ICsmGlassFronted {

  public static final PropertyDirection FACING = BlockHorizontal.FACING;
  /** The run's shape (actual state): straight, where it stops, which corner it turns. */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /** SHARED with gen_wall_finishes.SCREEN_Z and SCREEN_TOP. */
  private static final AxisAlignedBB NORTH = new AxisAlignedBB(0, 0, 0.25 / 16, 1, 11.75 / 16,
      1.75 / 16);
  /** An outside corner turning right: along the north edge and down the east one. */
  private static final AxisAlignedBB OUTER_RIGHT = new AxisAlignedBB(0, 0, 0.25 / 16,
      15.75 / 16, 11.75 / 16, 1);
  /** An inside corner turning right: the elbow in the north-east corner. */
  private static final AxisAlignedBB INNER_RIGHT = new AxisAlignedBB(14.25 / 16, 0, 0, 1,
      11.75 / 16, 1.75 / 16);

  private static final ThreadLocal<String> PENDING_REGISTRY_NAME = new ThreadLocal<>();

  private final String registryName;

  /**
   * Constructs a {@link BlockNurseScreen}.
   *
   * @param registryName {@code nurse_screen_<kind>}
   *
   * @since 1.0
   */
  public BlockNurseScreen(String registryName) {
    super(pending(registryName), SoundType.GLASS, null, 0, 0.5F, 2F, 0F, 0);
    this.registryName = registryName;
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
    PENDING_REGISTRY_NAME.remove();
  }

  private static Material pending(String registryName) {
    PENDING_REGISTRY_NAME.set(registryName);
    return Material.GLASS;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING_REGISTRY_NAME.get();
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3));
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex();
  }

  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    return getDefaultState().withProperty(FACING, placer.getHorizontalFacing());
  }

  @Override
  @SuppressWarnings("deprecation")
  @Nonnull
  public IBlockState getActualState(@Nonnull IBlockState state, @Nonnull IBlockAccess worldIn,
      @Nonnull BlockPos pos) {
    return state.withProperty(SHAPE, CsmRunCorners.shape(worldIn, pos, this, FACING));
  }

  // --- shape ------------------------------------------------------------------------------------

  /**
   * A straight screen's box, or a corner's: round the outside of an L its two panes reach across
   * the block, so the box is the block less the inside corner's gap; inside one, the box holds
   * the elbow only. Worked out from the actual state (the world's caller passes the stored one).
   */
  @Override
  @Nonnull
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    EnumFacing f = state.getValue(FACING);
    IBlockState here = source.getBlockState(pos);
    CsmRunShape shape = here.getBlock() == this
        ? getActualState(here, source, pos).getValue(SHAPE) : CsmRunShape.SINGLE;
    AxisAlignedBB box = NORTH;
    if (shape.isOuter()) {
      box = OUTER_RIGHT;
    } else if (shape.isInner()) {
      box = INNER_RIGHT;
    }
    if (shape == CsmRunShape.OUTER_LEFT || shape == CsmRunShape.OUTER_LEFT_END
        || shape == CsmRunShape.INNER_LEFT || shape == CsmRunShape.INNER_LEFT_END) {
      box = new AxisAlignedBB(1 - box.maxX, box.minY, box.minZ, 1 - box.minX, box.maxY,
          box.maxZ);
    }
    return BlockGarageDoor.turn(box, f);
  }

  @Override
  @Nonnull
  public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.TRANSLUCENT;
  }

  @Override
  public boolean canRenderInLayer(@Nonnull IBlockState state, @Nonnull BlockRenderLayer layer) {
    return CsmGlassLayer.drawsIn(layer);
  }
}
