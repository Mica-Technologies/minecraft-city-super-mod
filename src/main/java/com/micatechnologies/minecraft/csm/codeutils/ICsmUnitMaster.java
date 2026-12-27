package com.micatechnologies.minecraft.csm.codeutils;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * The master of a unit of several blocks: the one block that holds the unit's state and drops its
 * item. {@link AbstractBlockUnitPart} cells fill the rest of the unit and ask the master for
 * everything they are. {@link CsmUnits} places and removes the parts, and
 * {@link ItemMultiCellUnit} places the unit only where it fits.
 *
 * <p>Implemented by a block. A block whose footprint and boxes are fixed answers these from a
 * {@link CsmUnitShape}. In every method {@code master} is the master's position and {@code state}
 * its state.</p>
 *
 * @since 2026.12
 */
public interface ICsmUnitMaster {

  /**
   * The world positions of the unit's cells, without the master's own.
   *
   * @return the cells, always in the same order for the same state
   */
  List<BlockPos> unitCells(BlockPos master, IBlockState state);

  /**
   * The state of the part that fills a cell.
   *
   * @param state the master's state
   * @param cell  the cell's index in {@link #unitCells}
   *
   * @return the part's state, or {@code null} if the part block is not registered
   */
  @Nullable
  IBlockState unitPart(IBlockState state, int cell);

  /**
   * A cell's share of the unit's box. Asked for every collision and ray trace near a part, and off
   * the main thread while a chunk is built.
   *
   * @param cell a world position
   *
   * @return the box in the cell's own frame, or {@code null} if the unit has no such cell
   */
  @Nullable
  AxisAlignedBB unitCellBox(IBlockAccess world, BlockPos master, IBlockState state, BlockPos cell);

  /** The whole unit's outline, in world coordinates. */
  AxisAlignedBB unitOutline(IBlockAccess world, BlockPos master, IBlockState state);

  /** Whether {@code cell} is one of the unit's {@link #unitCells}. */
  default boolean coversCell(IBlockAccess world, BlockPos master, IBlockState state,
      BlockPos cell) {
    return unitCellBox(world, master, state, cell) != null;
  }

  /**
   * Whether the block found in one of the unit's cells goes when the unit is broken. Any part of
   * the unit's kind does, unless this is overridden to look closer (at its facing, say).
   *
   * @param state the master's state
   * @param there the state in the cell
   */
  default boolean isUnitPart(IBlockState state, IBlockState there) {
    return there.getBlock() instanceof AbstractBlockUnitPart
        && ((AbstractBlockUnitPart) there.getBlock()).isMaster(state);
  }

  /**
   * Whether {@code player} may break the unit from one of its parts. Asked on both sides, so both
   * must be able to answer.
   */
  default boolean mayBreakUnit(World world, BlockPos master, EntityPlayer player) {
    return true;
  }

  /**
   * Asked on the server only, just before {@code player} breaks the unit from one of its parts.
   * After a refusal the client is sent the part it has already cleared.
   *
   * <p>{@link CsmUnits#isBreakAllowed} is the answer that respects land claims at the master's
   * position.</p>
   */
  default boolean prepareUnitBreak(World world, BlockPos master, EntityPlayer player) {
    return true;
  }
}
