package com.micatechnologies.minecraft.csm.healthcare;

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
 * A piece bigger than one block, drawn whole by one block: the CT scanner and the MRI scanner.
 * This block, the <em>master</em>, carries the whole unit's baked model (reaching up to a block
 * past its cell each way, the JSON model limit) and its facing; invisible
 * {@link BlockHealthcareUnitPart} cells fill the rest of the unit's footprint, so it is solid and
 * can be clicked anywhere. Core's {@link CsmUnits} places and removes them.
 *
 * <p><b>Footprint.</b> Every unit lists its cells as offsets from the master in the model's
 * frame, the frame its model is drawn in facing north: +x east (the left of someone facing the
 * front), +z south (away from the front, towards the back), +y up. The master is always on the unit's bottom layer.</p>
 *
 * <p><b>Placing.</b> Metadata is a floor piece's (bits 0-1 the facing, S 0, W 1, N 2, E 3). A
 * {@code /setblock} of the master alone is enough: when it is added to the world it fills every
 * cell of its footprint that is free (air or replaceable) with a part. Cells that are not free
 * are left as they are, and {@code /csmhealthcare unit fill <x y z>} fills them later. By hand,
 * the item places the unit only when every cell is free.</p>
 *
 * <p>A part's metadata is the {@link EnumFacing} index of the step towards the master (a path
 * through the footprint), so a part can find its master in a few lookups and a part whose master
 * is gone is known to be an orphan. Breaking the master or any part takes the whole unit; only
 * the master drops an item.</p>
 *
 * @since 2026.10
 */
public class BlockHealthcareUnit extends BlockHealthcare implements ICsmUnitMaster {

  private final CsmUnitShape shape;

  /**
   * Constructs a unit.
   *
   * @param registryName its registry name
   * @param cells        the footprint after the master: {dx, dy, dz} triples, model frame
   *                     (+x the viewer's left, +z back, +y up), each connected to the master through
   *                     others
   * @param boxes        its solid boxes, model frame, in sixteenths relative to the master
   *                     cell: {x0, y0, z0, x1, y1, z1} sextuples, which may reach past the cell
   */
  public BlockHealthcareUnit(String registryName, int[] cells, int[] boxes) {
    super(registryName, masterBox(boxes), HealthcareMaterial.METAL, Mount.FLOOR, true);
    this.shape = new CsmUnitShape(cells, CsmUnitShape.pixelBoxes(boxes), 1);
  }

  /** The master cell's share of the boxes (model frame, sixteenths), for the base class. */
  private static int[] masterBox(int[] boxes) {
    double[] b = {16, 16, 16, 0, 0, 0};
    boolean any = false;
    for (int o = 0; o + 5 < boxes.length; o += 6) {
      double x0 = Math.max(0, boxes[o]);
      double y0 = Math.max(0, boxes[o + 1]);
      double z0 = Math.max(0, boxes[o + 2]);
      double x1 = Math.min(16, boxes[o + 3]);
      double y1 = Math.min(16, boxes[o + 4]);
      double z1 = Math.min(16, boxes[o + 5]);
      if (x0 < x1 && y0 < y1 && z0 < z1) {
        any = true;
        b = new double[]{Math.min(b[0], x0), Math.min(b[1], y0), Math.min(b[2], z0),
            Math.max(b[3], x1), Math.max(b[4], y1), Math.max(b[5], z1)};
      }
    }
    return any ? new int[]{(int) b[0], (int) b[1], (int) b[2], (int) b[3], (int) b[4],
        (int) b[5]} : new int[]{0, 0, 0, 16, 1, 16};
  }

  // --- geometry ------------------------------------------------------------------------------

  @Override
  public List<BlockPos> unitCells(BlockPos master, IBlockState state) {
    return shape.cells(master, state.getValue(FACING));
  }

  @Override
  @Nullable
  public IBlockState unitPart(IBlockState state, int cell) {
    Block part = CsmRegistry.getBlock(BlockHealthcareUnitPart.REGISTRY_NAME);
    return part == null ? null : part.getDefaultState().withProperty(
        BlockHealthcareUnitPart.TOWARD, shape.stepToMaster(cell, state.getValue(FACING)));
  }

  @Override
  @Nullable
  public AxisAlignedBB unitCellBox(IBlockAccess world, BlockPos master, IBlockState state,
      BlockPos cell) {
    return shape.cellBox(master, state.getValue(FACING), cell);
  }

  @Override
  public AxisAlignedBB unitOutline(IBlockAccess world, BlockPos master, IBlockState state) {
    return shape.outline(master, state.getValue(FACING));
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public AxisAlignedBB getSelectedBoundingBox(IBlockState state, World world, BlockPos pos) {
    return unitOutline(world, pos, state);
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

  @Override
  protected ItemBlock createItemBlock() {
    return new ItemMultiCellUnit(this, false);
  }
}
