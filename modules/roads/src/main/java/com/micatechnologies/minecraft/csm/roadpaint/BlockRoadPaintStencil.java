package com.micatechnologies.minecraft.csm.roadpaint;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;

/**
 * A stencilled road marking laid over a footprint of whole blocks: a lane-use arrow, a word, a
 * bicycle symbol, a rail crossing X, a yield line... ({@link RoadPaintStencil} lists them). Each
 * block of the footprint is one cell of the marking, drawn on the road under it, so a marking
 * across a part-height road or a slab still lies flat on every block of it.
 *
 * <p>How each cell lies on the road, stacks and carries devices is
 * {@link AbstractBlockRoadMarking}'s.</p>
 *
 * <p>A footprint is {@code W} blocks across the lane by {@code L} along it, its cells numbered
 * row by row from the rear (the end nearest the road user) and, in a row, from the left as the
 * road user sees it. A block id holds four cells, so a marking of more than four is several
 * blocks: {@code road_paint_<colour>_<token>} (the item, cells 0-3) and
 * {@code road_paint_<colour>_<token>_part<n>} (cells 4n to 4n+3, hidden). The metadata is a
 * contract with world generators, like the lines':</p>
 * <pre>
 * bits 0-1   the direction of travel, EnumFacing's horizontal index (0 S, 1 W, 2 N, 3 E)
 * bits 2-3   which of the block's four cells: cell = 4 * part + (meta &gt;&gt; 2)
 * </pre>
 *
 * <p>Placed by hand, the block clicked is the middle of the rear row and the rest of the
 * footprint is laid ahead of it, facing the way the player looks; if any of it is taken or has
 * nothing to paint on, nothing is placed. Breaking any cell takes the whole marking, and drops
 * one item. With an empty hand, a one-block marking turns a quarter to the right.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class BlockRoadPaintStencil extends AbstractBlockRoadMarking {

  /** The metadata: the direction of travel and the cell. */
  public static final PropertyInteger SHAPE = PropertyInteger.create("shape", 0, 15);

  /** Cells a block id holds. */
  public static final int CELLS_PER_PART = 4;

  /** Every part of every stencil, by registry name of its part 0, as they are constructed. */
  private static final Map<String, BlockRoadPaintStencil[]> PARTS = new HashMap<>();

  private final RoadPaintStencil stencil;
  private final int part;

  /**
   * Constructs a {@link BlockRoadPaintStencil}.
   *
   * @param stencil the marking
   * @param part    which block of it: 0 the item, 1 and up the hidden rest
   */
  public BlockRoadPaintStencil(RoadPaintStencil stencil, int part) {
    super(registryName(stencil, part));
    if (part < 0 || part >= stencil.getParts()) {
      throw new IllegalArgumentException(stencil + " has no part " + part);
    }
    this.stencil = stencil;
    this.part = part;
    PARTS.computeIfAbsent(registryName(stencil, 0),
        k -> new BlockRoadPaintStencil[stencil.getParts()])[part] = this;
    setDefaultState(blockState.getBaseState().withProperty(SHAPE, 0));
  }

  /**
   * Constructs the {@link BlockRoadPaintStencil} a registry name names, as the tabs list them.
   *
   * @param registryName {@code road_paint_<colour>_<token>} or {@code ..._part<n>}
   *
   * @throws IllegalArgumentException if the name is not a stencil's
   */
  public BlockRoadPaintStencil(String registryName) {
    this(parseStencil(registryName), parsePart(registryName));
  }

  private static RoadPaintStencil parseStencil(String name) {
    for (RoadPaintStencil s : RoadPaintStencil.values()) {
      for (int p = 0; p < s.getParts(); p++) {
        if (registryName(s, p).equals(name)) {
          return s;
        }
      }
    }
    throw new IllegalArgumentException("Not a road paint stencil: " + name);
  }

  private static int parsePart(String name) {
    RoadPaintStencil s = parseStencil(name);
    for (int p = 0; p < s.getParts(); p++) {
      if (registryName(s, p).equals(name)) {
        return p;
      }
    }
    throw new IllegalArgumentException("Not a road paint stencil: " + name);
  }

  /**
   * Gets the registry name of one block of a stencil.
   *
   * @param stencil the marking
   * @param part    the block: 0 the item
   *
   * @return {@code road_paint_<colour>_<token>}, with {@code _part<n>} from part 1
   */
  public static String registryName(RoadPaintStencil stencil, int part) {
    String base = "road_paint_" + stencil.getColour() + "_" + stencil.getToken();
    return part == 0 ? base : base + "_part" + part;
  }

  /**
   * Gets the metadata of a cell facing a direction of travel.
   *
   * @param facing the direction of travel, horizontal
   * @param cell   the cell of the footprint
   *
   * @return the metadata, in the block of part {@code cell / 4}
   */
  public static int toMeta(EnumFacing facing, int cell) {
    return (facing.getHorizontalIndex() & 3) | ((cell % CELLS_PER_PART) << 2);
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
   * Gets where a cell lies, from the block clicked (the middle of the rear row).
   *
   * @param stencil the marking
   * @param origin  the middle of the rear row
   * @param travel  the direction of travel
   * @param cell    the cell
   *
   * @return its position
   */
  public static BlockPos cellPos(RoadPaintStencil stencil, BlockPos origin, EnumFacing travel,
      int cell) {
    int row = cell / stencil.getWidth();
    int across = cell % stencil.getWidth() - stencil.getWidth() / 2;
    return origin.offset(travel, row).offset(travel.rotateY(), across);
  }

  /**
   * Gets the cell the block clicked is: the middle of the rear row.
   *
   * @param stencil the marking
   *
   * @return the cell
   */
  public static int originCell(RoadPaintStencil stencil) {
    return stencil.getWidth() / 2;
  }

  public RoadPaintStencil getStencil() {
    return stencil;
  }

  public int getPart() {
    return part;
  }

  private int cellOf(IBlockState state) {
    return part * CELLS_PER_PART + (state.getValue(SHAPE) >> 2);
  }

  @Nullable
  private static BlockRoadPaintStencil partBlock(RoadPaintStencil stencil, int part) {
    BlockRoadPaintStencil[] parts = PARTS.get(registryName(stencil, 0));
    return parts == null ? null : parts[part];
  }

  private BlockPos originOf(BlockPos pos, IBlockState state) {
    int cell = cellOf(state);
    EnumFacing travel = facingOf(state.getValue(SHAPE));
    int row = cell / stencil.getWidth();
    int across = cell % stencil.getWidth() - stencil.getWidth() / 2;
    return pos.offset(travel, -row).offset(travel.rotateY(), -across);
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
    return getDefaultState().withProperty(SHAPE, meta & 15);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(SHAPE);
  }

  /** The marking has holes in it, where the road shows through. */
  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }

  // --- what it drops ------------------------------------------------------------------------

  /** Every cell is the one marking's item. */
  @Override
  @Nonnull
  public Item getItemDropped(IBlockState state, Random rand, int fortune) {
    BlockRoadPaintStencil first = partBlock(stencil, 0);
    return Item.getItemFromBlock(first != null ? first : this);
  }

  @Override
  @Nonnull
  public ItemStack getPickBlock(@Nonnull IBlockState state, RayTraceResult target,
      @Nonnull World world, @Nonnull BlockPos pos, EntityPlayer player) {
    BlockRoadPaintStencil first = partBlock(stencil, 0);
    return new ItemStack(first != null ? first : this);
  }

  // --- placing --------------------------------------------------------------------------------

  /** Faces the way the player looks, the block clicked the middle of the rear row. */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
    EnumFacing travel = placer != null ? placer.getHorizontalFacing() : EnumFacing.NORTH;
    return getDefaultState().withProperty(SHAPE, toMeta(travel, originCell(stencil)));
  }

  /** Lays the rest of the footprint, or takes the marking back if any of it will not go. */
  @Override
  public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state,
      EntityLivingBase placer, ItemStack stack) {
    super.onBlockPlacedBy(world, pos, state, placer, stack);
    if (world.isRemote || stencil.getCells() < 2) {
      return;
    }
    EnumFacing travel = facingOf(state.getValue(SHAPE));
    int origin = originCell(stencil);
    boolean fits = true;
    for (int cell = 0; cell < stencil.getCells() && fits; cell++) {
      if (cell == origin) {
        continue;
      }
      BlockPos at = cellPos(stencil, pos, travel, cell);
      fits = partBlock(stencil, cell / CELLS_PER_PART) != null
          && world.getBlockState(at).getBlock().isReplaceable(world, at) && canPaintAt(world, at);
    }
    if (!fits) {
      world.setBlockToAir(pos);
      if (!(placer instanceof EntityPlayer)
          || !((EntityPlayer) placer).capabilities.isCreativeMode) {
        spawnAsEntity(world, pos, new ItemStack(this));
      }
      return;
    }
    for (int cell = 0; cell < stencil.getCells(); cell++) {
      if (cell != origin) {
        BlockRoadPaintStencil block = partBlock(stencil, cell / CELLS_PER_PART);
        world.setBlockState(cellPos(stencil, pos, travel, cell),
            block.getDefaultState().withProperty(SHAPE, toMeta(travel, cell)), 3);
      }
    }
  }

  /** Any cell takes the whole marking with it. */
  @Override
  public void breakBlock(World world, BlockPos pos, IBlockState state) {
    super.breakBlock(world, pos, state);
    if (stencil.getCells() < 2) {
      return;
    }
    EnumFacing travel = facingOf(state.getValue(SHAPE));
    BlockPos origin = originOf(pos, state);
    int self = cellOf(state);
    for (int cell = 0; cell < stencil.getCells(); cell++) {
      if (cell == self) {
        continue;
      }
      BlockPos at = cellPos(stencil, origin, travel, cell);
      IBlockState other = world.getBlockState(at);
      Block block = other.getBlock();
      if (block instanceof BlockRoadPaintStencil
          && ((BlockRoadPaintStencil) block).stencil == stencil
          && facingOf(other.getValue(SHAPE)) == travel
          && ((BlockRoadPaintStencil) block).cellOf(other) == cell) {
        world.setBlockToAir(at);
      }
    }
  }

  /** With an empty hand, a one-block marking turns a quarter to the right. */
  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    if (stencil.getCells() > 1 || hand != EnumHand.MAIN_HAND
        || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (!world.isRemote) {
      EnumFacing turned = facingOf(state.getValue(SHAPE)).rotateY();
      world.setBlockState(pos, getDefaultState().withProperty(SHAPE, toMeta(turned, 0)), 3);
    }
    return true;
  }
}
