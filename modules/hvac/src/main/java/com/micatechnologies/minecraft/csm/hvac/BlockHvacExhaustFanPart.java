package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockUnitPart;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A cell of a {@link BlockHvacLabExhaustFan} other than its master ({@code hvac_exhaust_fan_part},
 * hidden).
 *
 * <p>Metadata: bits 0-1 the unit's facing (S 0, W 1, N 2, E 3), bits 2-3 what the cell draws
 * ({@link Piece}: nothing, a block of the nozzle, or the nozzle's top in its windband). Only the
 * cells over the master draw anything, each a whole octagon centred on the corner the unit's four
 * columns share, turned by the facing; the master writes both when it fills its footprint.
 * Everything else comes from the master: this cell's share of the unit's boxes for collision,
 * the unit's outline, its item when picked, the unit itself when broken, and a click (so the
 * linker links the fan from any cell).</p>
 *
 * @author Mica Technologies
 * @since 2026.10
 */
public class BlockHvacExhaustFanPart extends AbstractBlockUnitPart {

  /** The one registry name every part shares. */
  public static final String REGISTRY_NAME = "hvac_exhaust_fan_part";

  /** What a part draws. */
  public enum Piece implements IStringSerializable {
    NONE, STACK, TOP;

    @Override
    @Nonnull
    public String getName() {
      return name().toLowerCase(java.util.Locale.ROOT);
    }
  }

  public static final PropertyDirection FACING = BlockHorizontal.FACING;
  public static final PropertyEnum<Piece> PIECE = PropertyEnum.create("piece", Piece.class);

  /**
   * The cells beside the master, in the order they are tried: to its side, behind it, and between
   * the two. Indices in the shape.
   */
  private static final int[] BESIDE_MASTER = {1, 0, 2};

  public BlockHvacExhaustFanPart() {
    super(Material.IRON, SoundType.METAL, "pickaxe", 1, 3F, 15F, BlockHvacLabExhaustFan.class);
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
        .withProperty(PIECE, Piece.NONE));
  }

  /**
   * {@link #REGISTRY_NAME}, spelled out: the source-reading tools find a block's registry name
   * from a literal returned here.
   */
  @Override
  public String getBlockRegistryName() {
    return "hvac_exhaust_fan_part";
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, PIECE);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    int piece = Math.min((meta >> 2) & 3, Piece.values().length - 1);
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
        .withProperty(PIECE, Piece.values()[piece]);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() | state.getValue(PIECE).ordinal() << 2;
  }

  // --- the master ----------------------------------------------------------------------------

  /**
   * Down the part's column to the unit's bottom, then the master is under it (the master's own
   * column) or beside it.
   */
  @Nullable
  @Override
  public BlockPos findMaster(IBlockAccess world, BlockPos part) {
    IBlockState here = world.getBlockState(part);
    if (here.getBlock() != this) {
      return null;
    }
    EnumFacing facing = here.getValue(FACING);
    BlockPos bottom = part;
    for (int i = 0; i < BlockHvacLabExhaustFan.LEVELS; i++) {
      BlockPos below = bottom.down();
      if (world.getBlockState(below).getBlock() != this) {
        break;
      }
      bottom = below;
    }
    BlockPos under = bottom.down();
    if (isMasterOf(world, under, facing, part)) {
      return under;
    }
    for (int cell : BESIDE_MASTER) {
      BlockPos m = bottom.subtract(BlockHvacLabExhaustFan.SHAPE.offset(cell, facing));
      if (isMasterOf(world, m, facing, part)) {
        return m;
      }
    }
    return null;
  }

  private boolean isMasterOf(IBlockAccess world, BlockPos m, EnumFacing facing, BlockPos part) {
    return isMaster(world.getBlockState(m), facing)
        && BlockHvacLabExhaustFan.SHAPE.indexOf(m, facing, part) >= 0;
  }

  private boolean isMaster(IBlockState state, EnumFacing facing) {
    return isMaster(state) && state.getValue(BlockHvacLabExhaustFan.FACING) == facing;
  }

  /** Its column may be gone already, so every place the facing allows is looked at. */
  @Nullable
  @Override
  protected BlockPos findMasterOfRemoved(World world, BlockPos part, IBlockState state) {
    EnumFacing facing = state.getValue(FACING);
    int cell = BlockHvacLabExhaustFan.SHAPE.findCell(world, part, facing,
        s -> isMaster(s, facing));
    return cell < 0 ? null
        : part.subtract(BlockHvacLabExhaustFan.SHAPE.offset(cell, facing));
  }

  // --- look ----------------------------------------------------------------------------------

  /**
   * Always a model: only the cells over the master draw anything (the nozzle and its windband),
   * the others' {@code none} model being empty. Never {@code INVISIBLE} for some pieces: the chunk
   * builder asks the block's DEFAULT state ({@code RenderChunk.rebuildChunk}), and the default is
   * {@code none}, so an invisible {@code none} hid every piece of every lab fan.
   */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public EnumBlockRenderType getRenderType(IBlockState state) {
    return EnumBlockRenderType.MODEL;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }
}
