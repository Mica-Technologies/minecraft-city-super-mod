package com.micatechnologies.minecraft.csm.roadpaint;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import javax.annotation.Nonnull;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A symbol painted in a lane: a shared lane marking (a bicycle under two chevrons) or a bike lane
 * marking (a bicycle and an arrow), in white, facing the direction of travel so it reads for the
 * driver in that lane.
 *
 * <p>How it lies on the road, stacks and carries devices is {@link AbstractBlockRoadMarking}'s.
 * A long symbol is laid over two blocks: placed by hand it fills the block ahead of the one
 * clicked too, and breaking either half takes the other with it.</p>
 *
 * <p>The metadata is a contract with world generators, like the lines':</p>
 * <pre>
 * bits 0-1   the direction of travel, as EnumFacing's horizontal index (0 S, 1 W, 2 N, 3 E)
 * bit  2     which half of a long symbol: 0 the rear (the bicycle), 1 the front, one block
 *            ahead in the direction of travel. Ignored by a one-block symbol.
 * </pre>
 *
 * @version 1.0
 * @since 2026.12
 */
public class BlockRoadPaintSymbol extends AbstractBlockRoadMarking {

  /** The metadata: the direction of travel and, on a long symbol, the half. */
  public static final PropertyInteger SHAPE = PropertyInteger.create("shape", 0, 7);

  private final RoadPaintSymbol symbol;

  /**
   * Constructs a {@link BlockRoadPaintSymbol}.
   *
   * @param symbol the symbol
   */
  public BlockRoadPaintSymbol(RoadPaintSymbol symbol) {
    super(registryName(symbol));
    this.symbol = symbol;
    setDefaultState(blockState.getBaseState().withProperty(SHAPE, 0));
  }

  /**
   * Constructs the {@link BlockRoadPaintSymbol} a registry name names, as the tab lists them.
   *
   * @param registryName {@code road_paint_white_<symbol>}
   *
   * @throws IllegalArgumentException if the name is not a road paint symbol's
   */
  public BlockRoadPaintSymbol(String registryName) {
    this(parse(registryName));
  }

  private static RoadPaintSymbol parse(String name) {
    for (RoadPaintSymbol s : RoadPaintSymbol.values()) {
      if (registryName(s).equals(name)) {
        return s;
      }
    }
    throw new IllegalArgumentException("Not a road paint symbol: " + name);
  }

  /**
   * Gets the registry name of a symbol's block: {@code road_paint_white_<symbol>}.
   *
   * @param symbol the symbol
   *
   * @return the registry name
   */
  public static String registryName(RoadPaintSymbol symbol) {
    return "road_paint_white_" + symbol.getToken();
  }

  /**
   * Gets the metadata of a symbol facing a direction of travel.
   *
   * @param facing the direction of travel, horizontal
   * @param front  on a long symbol, whether this is the front half
   *
   * @return the metadata
   */
  public static int toMeta(EnumFacing facing, boolean front) {
    return (facing.getHorizontalIndex() & 3) | (front ? 4 : 0);
  }

  /**
   * Gets the direction of travel a metadata value faces.
   *
   * @param meta the metadata
   *
   * @return the direction, horizontal
   */
  public static EnumFacing facingOf(int meta) {
    return EnumFacing.byHorizontalIndex(meta & 3);
  }

  /**
   * Gets whether a metadata value is the front half of a long symbol.
   *
   * @param meta the metadata
   *
   * @return true for the front half
   */
  public static boolean isFront(int meta) {
    return (meta & 4) != 0;
  }

  public RoadPaintSymbol getSymbol() {
    return symbol;
  }

  // --- state --------------------------------------------------------------------------------

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, SHAPE);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(SHAPE, meta & 7);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(SHAPE);
  }

  /** The symbol has holes in it, where the road shows through. */
  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }

  // --- placing --------------------------------------------------------------------------------

  /** Faces the way the player looks, as the driver in the lane reads it. */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
    EnumFacing travel = placer != null ? placer.getHorizontalFacing() : EnumFacing.NORTH;
    return getDefaultState().withProperty(SHAPE, toMeta(travel, false));
  }

  /** A long symbol also paints the block ahead, or is not placed at all. */
  @Override
  public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state,
      EntityLivingBase placer, ItemStack stack) {
    super.onBlockPlacedBy(world, pos, state, placer, stack);
    if (world.isRemote || symbol.getLength() < 2) {
      return;
    }
    EnumFacing travel = facingOf(state.getValue(SHAPE));
    BlockPos front = pos.offset(travel);
    if (world.getBlockState(front).getBlock().isReplaceable(world, front)
        && canPaintAt(world, front)) {
      world.setBlockState(front, getDefaultState().withProperty(SHAPE, toMeta(travel, true)), 3);
      return;
    }
    world.setBlockToAir(pos);
    if (!(placer instanceof EntityPlayer) || !((EntityPlayer) placer).capabilities.isCreativeMode) {
      spawnAsEntity(world, pos, new ItemStack(this));
    }
  }

  /** Either half of a long symbol takes the other with it. */
  @Override
  public void breakBlock(World world, BlockPos pos, IBlockState state) {
    super.breakBlock(world, pos, state);
    if (symbol.getLength() < 2) {
      return;
    }
    int meta = state.getValue(SHAPE);
    EnumFacing travel = facingOf(meta);
    BlockPos partner = pos.offset(isFront(meta) ? travel.getOpposite() : travel);
    IBlockState other = world.getBlockState(partner);
    if (other.getBlock() == this && facingOf(other.getValue(SHAPE)) == travel
        && isFront(other.getValue(SHAPE)) != isFront(meta)) {
      world.setBlockToAir(partner);
    }
  }

  /** With an empty hand, a one-block symbol turns a quarter to the right. */
  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    if (symbol.getLength() > 1 || hand != EnumHand.MAIN_HAND
        || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (!world.isRemote) {
      EnumFacing turned = facingOf(state.getValue(SHAPE)).rotateY();
      world.setBlockState(pos, getDefaultState().withProperty(SHAPE, toMeta(turned, false)), 3);
    }
    return true;
  }
}
