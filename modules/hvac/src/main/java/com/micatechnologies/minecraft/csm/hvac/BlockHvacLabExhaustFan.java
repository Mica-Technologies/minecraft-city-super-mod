package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.CsmUnitShape;
import com.micatechnologies.minecraft.csm.codeutils.CsmUnits;
import com.micatechnologies.minecraft.csm.codeutils.ICsmUnitMaster;
import com.micatechnologies.minecraft.csm.codeutils.ItemMultiCellUnit;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * The high-plume lab exhaust fan (#314): the fan a lab building's exhaust risers end in, on its
 * roof curb, 2 x 2 blocks and five tall -- a bypass air plenum, the fan housing with its motor,
 * and a white discharge nozzle three blocks tall in a windband, throwing the exhaust well clear of
 * the roof's air intakes.
 *
 * <p>This block is the <em>master</em>: it draws the curb, plenum and housing (the bottom two
 * blocks, reaching one block past its cell, the JSON limit) and carries the fan's tile entity.
 * Invisible {@link BlockHvacExhaustFanPart} cells fill the rest of the footprint, so the unit is
 * solid and can be clicked anywhere, as the Healthcare module's CT scanner is; the parts over the
 * master draw the nozzle a block at a time, so nothing is drawn more than a block from the cell
 * that draws it.</p>
 *
 * <p><b>Footprint</b>, in the frame the model is drawn in facing north (+x east, +z towards the
 * back, +y up): x 0..1, z 0..1, y 0..4, the master at (0, 0, 0). <b>Placing:</b> metadata is the
 * facing (S 0, W 1, N 2, E 3); a {@code /setblock} of the master alone is enough, since it fills
 * every free cell of its footprint with a part when it is added. By hand, the item places the
 * unit only where all twenty cells are free. Breaking any cell takes the whole unit; only the
 * master drops an item.</p>
 *
 * @author Mica Technologies
 * @since 2026.10
 */
public class BlockHvacLabExhaustFan extends BlockHvacExhaustFan implements ICsmUnitMaster {

  /** Levels of the unit: curb and plenum, fan, two of nozzle, the windband. */
  static final int LEVELS = 5;

  /** The unit: its cells after the master, y then x then z, and its solid boxes. */
  static final CsmUnitShape SHAPE = new CsmUnitShape(footprint(), CsmUnitShape.pixelBoxes(
      1, 0, 1, 31, 16, 31,     // curb and plenum
      5, 16, 5, 27, 32, 27,    // fan housing
      24, 17, 11, 32, 30, 19,  // motor and belt guard
      9, 32, 9, 23, 70, 23,    // nozzle
      6, 68, 6, 26, 78, 26     // windband
  ), 1);

  private static int[] footprint() {
    int[] cells = new int[(2 * 2 * LEVELS - 1) * 3];
    int n = 0;
    for (int y = 0; y < LEVELS; y++) {
      for (int x = 0; x < 2; x++) {
        for (int z = 0; z < 2; z++) {
          if (x != 0 || y != 0 || z != 0) {
            cells[n++] = x;
            cells[n++] = y;
            cells[n++] = z;
          }
        }
      }
    }
    return cells;
  }

  public BlockHvacLabExhaustFan(String registryName) {
    super(registryName);
  }

  /** What the part in a cell draws: only those over the master draw anything. */
  static BlockHvacExhaustFanPart.Piece pieceAt(int cell) {
    BlockPos at = SHAPE.offset(cell, EnumFacing.NORTH);
    if (at.getX() != 0 || at.getZ() != 0 || at.getY() < 2) {
      return BlockHvacExhaustFanPart.Piece.NONE;
    }
    return at.getY() == LEVELS - 1 ? BlockHvacExhaustFanPart.Piece.TOP
        : BlockHvacExhaustFanPart.Piece.STACK;
  }

  // --- shape ---------------------------------------------------------------------------------

  /** The master cell's share of the boxes, model frame (the base class turns it). */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return SHAPE.masterBox();
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public AxisAlignedBB getSelectedBoundingBox(IBlockState state, World world, BlockPos pos) {
    return SHAPE.outline(pos, state.getValue(FACING));
  }

  // --- the unit's cells -----------------------------------------------------------------------

  @Override
  public List<BlockPos> unitCells(BlockPos master, IBlockState state) {
    return SHAPE.cells(master, state.getValue(FACING));
  }

  @Nullable
  @Override
  public IBlockState unitPart(IBlockState state, int cell) {
    Block part = CsmRegistry.getBlock(BlockHvacExhaustFanPart.REGISTRY_NAME);
    return part == null ? null : part.getDefaultState()
        .withProperty(BlockHvacExhaustFanPart.FACING, state.getValue(FACING))
        .withProperty(BlockHvacExhaustFanPart.PIECE, pieceAt(cell));
  }

  @Override
  public AxisAlignedBB unitCellBox(IBlockAccess world, BlockPos master, IBlockState state,
      BlockPos cell) {
    return SHAPE.cellBox(master, state.getValue(FACING), cell);
  }

  @Override
  public AxisAlignedBB unitOutline(IBlockAccess world, BlockPos master, IBlockState state) {
    return SHAPE.outline(master, state.getValue(FACING));
  }

  /** A part facing another way belongs to another unit. */
  @Override
  public boolean isUnitPart(IBlockState state, IBlockState there) {
    return ICsmUnitMaster.super.isUnitPart(state, there)
        && there.getValue(BlockHvacExhaustFanPart.FACING) == state.getValue(FACING);
  }

  // --- placing and breaking ------------------------------------------------------------------

  @Override
  public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    super.onBlockAdded(world, pos, state);
    if (!world.isRemote) {
      CsmUnits.fillParts(world, pos, state);
    }
  }

  @Override
  public void breakBlock(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
    CsmUnits.removeParts(world, pos, state);
    super.breakBlock(world, pos, state);
  }

  /** The item places the unit only where every one of its cells is free. */
  @Override
  protected ItemBlock createItemBlock() {
    return new ItemMultiCellUnit(this, false);
  }
}
