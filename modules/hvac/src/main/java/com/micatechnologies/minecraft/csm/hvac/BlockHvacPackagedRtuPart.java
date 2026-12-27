package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockUnitPart;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import java.util.Locale;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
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
 * A cell of a {@link BlockHvacPackagedRtu} other than its master ({@code hvac_rtu_large_part},
 * hidden).
 *
 * <p>Metadata: bits 0-1 the unit's facing (S 0, W 1, N 2, E 3), bits 2-3 its finish
 * ({@link Finish}), both written by the master when it fills its footprint. Which cell of the
 * unit this is ({@code cell}) is worked out from the world, not stored: the master is found at
 * one of the footprint's offsets from here, turned by the facing, and the cell is that offset.
 * Each cell draws its own slice of the unit; a part with no master draws nothing. Everything
 * else comes from the master: this cell's share of the unit's boxes for collision, the unit's
 * outline, its item when picked, the unit itself when broken, and a click (so the linker links
 * the unit from any cell).</p>
 *
 * @author Mica Technologies
 * @since 2026.11
 */
public class BlockHvacPackagedRtuPart extends AbstractBlockUnitPart {

  /** The one registry name every part shares. */
  public static final String REGISTRY_NAME = "hvac_rtu_large_part";

  /** The cabinet finish, as the master's registry name gives it. */
  public enum Finish implements IStringSerializable {
    SANDSTONE, SILVER, BLACK;

    @Override
    @Nonnull
    public String getName() {
      return name().toLowerCase(Locale.ROOT);
    }
  }

  public static final PropertyDirection FACING = BlockHorizontal.FACING;
  public static final PropertyEnum<Finish> FINISH = PropertyEnum.create("finish", Finish.class);

  /** The value of {@link #CELL} for a part that belongs to no unit: it draws nothing. */
  static final int NO_CELL = BlockHvacPackagedRtu.SHAPE.cellCount();

  /** Which cell of the unit this is, by its index in the shape. Actual state only. */
  static final PropertyInteger CELL = PropertyInteger.create("cell", 0, NO_CELL);

  public BlockHvacPackagedRtuPart() {
    super(Material.IRON, SoundType.METAL, "pickaxe", 1, 3F, 15F, BlockHvacPackagedRtu.class);
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
        .withProperty(FINISH, Finish.SANDSTONE).withProperty(CELL, NO_CELL));
  }

  /**
   * {@link #REGISTRY_NAME}, spelled out: the source-reading tools find a block's registry name
   * from a literal returned here.
   */
  @Override
  public String getBlockRegistryName() {
    return "hvac_rtu_large_part";
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, FINISH, CELL);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    int finish = Math.min((meta >> 2) & 3, Finish.values().length - 1);
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
        .withProperty(FINISH, Finish.values()[finish]);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() | state.getValue(FINISH).ordinal() << 2;
  }

  /** The cell this part is, from where its master is; none for an orphan. */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    int cell = findCell(world, pos, state);
    return state.withProperty(CELL, cell < 0 ? NO_CELL : cell);
  }

  // --- the master ----------------------------------------------------------------------------

  /** The cell a part is, by the unit of its facing and finish it fits; -1 for an orphan. */
  private static int findCell(IBlockAccess world, BlockPos part, IBlockState state) {
    EnumFacing facing = state.getValue(FACING);
    int finish = state.getValue(FINISH).ordinal();
    return BlockHvacPackagedRtu.SHAPE.findCell(world, part, facing,
        s -> s.getBlock() instanceof BlockHvacPackagedRtu
            && s.getValue(BlockHvacPackagedRtu.FACING) == facing
            && ((BlockHvacPackagedRtu) s.getBlock()).getFinish() == finish);
  }

  @Nullable
  @Override
  public BlockPos findMaster(IBlockAccess world, BlockPos part) {
    IBlockState s = world.getBlockState(part);
    return s.getBlock() == this ? masterOf(part, s, findCell(world, part, s)) : null;
  }

  /** Looked for at every place the footprint allows, whatever the unit's finish. */
  @Nullable
  @Override
  protected BlockPos findMasterOfRemoved(World world, BlockPos part, IBlockState state) {
    EnumFacing facing = state.getValue(FACING);
    return masterOf(part, state, BlockHvacPackagedRtu.SHAPE.findCell(world, part, facing,
        s -> isMaster(s) && s.getValue(BlockHvacPackagedRtu.FACING) == facing));
  }

  @Nullable
  private static BlockPos masterOf(BlockPos part, IBlockState state, int cell) {
    return cell < 0 ? null
        : part.subtract(BlockHvacPackagedRtu.SHAPE.offset(cell, state.getValue(FACING)));
  }

  // --- look ----------------------------------------------------------------------------------

  /**
   * Always a model, never {@code INVISIBLE}: the chunk builder asks the block's default state
   * (cell none), so an invisible default would hide every cell (see the lab fan's part).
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
