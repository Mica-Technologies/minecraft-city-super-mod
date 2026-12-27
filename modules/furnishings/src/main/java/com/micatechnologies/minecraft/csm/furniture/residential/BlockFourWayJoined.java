package com.micatechnologies.minecraft.csm.furniture.residential;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmJoinFamilies;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleBystander;
import com.micatechnologies.minecraft.csm.codeutils.RotationUtils;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A piece that covers its whole block and joins its own kind ({@link CsmJoinFamilies#same}) on
 * all four sides into a rectangle of any size: a dining table, a rug. {@link #NORTH},
 * {@link #EAST}, {@link #SOUTH} and {@link #WEST} say whether the piece goes on there, in world
 * directions, for the multipart blockstate to draw its edges and corners from. It faces nowhere,
 * and nothing is stored in metadata.
 *
 * @since 2026.12
 */
public abstract class BlockFourWayJoined extends AbstractBlock
    implements ICsmTrafficPoleBystander {

  /** The same piece continues to the north. */
  public static final PropertyBool NORTH = PropertyBool.create("north");
  /** The same piece continues to the east. */
  public static final PropertyBool EAST = PropertyBool.create("east");
  /** The same piece continues to the south. */
  public static final PropertyBool SOUTH = PropertyBool.create("south");
  /** The same piece continues to the west. */
  public static final PropertyBool WEST = PropertyBool.create("west");

  private final AxisAlignedBB box;

  /**
   * Constructs a piece.
   *
   * @param registryName its registry name
   * @param material     its material
   * @param sound        how it sounds
   * @param tool         the tool that breaks it
   * @param harvestLevel the level that tool needs
   * @param hardness     its hardness
   * @param resistance   its resistance to explosions
   * @param height       how high it is, in sixteenths
   */
  protected BlockFourWayJoined(String registryName, Material material, SoundType sound,
      String tool, int harvestLevel, float hardness, float resistance, int height) {
    super(registryName, material, sound, tool, harvestLevel, hardness, resistance, 0.0F, 0);
    this.box = RotationUtils.box16(0, 0, 0, 16, height, 16);
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, NORTH, EAST, SOUTH, WEST);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return 0;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState();
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world, BlockPos pos) {
    return state.withProperty(NORTH, joins(world, pos, EnumFacing.NORTH))
        .withProperty(EAST, joins(world, pos, EnumFacing.EAST))
        .withProperty(SOUTH, joins(world, pos, EnumFacing.SOUTH))
        .withProperty(WEST, joins(world, pos, EnumFacing.WEST));
  }

  private boolean joins(IBlockAccess world, BlockPos pos, EnumFacing side) {
    return CsmJoinFamilies.same(this, world.getBlockState(pos.offset(side)).getBlock());
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return box;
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
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(@Nonnull IBlockAccess world, @Nonnull IBlockState state,
      @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.SOLID;
  }
}
