package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A block items ride: every conveyor cell, and the baggage carousels. The transport asks it how it
 * carries items ({@link #describe}); the line logic ({@link ConveyorLines}) asks which cells it
 * is joined to and sets how it moves.
 *
 * @since 2026.12
 */
public interface IConveyorBlock {

  /** How the cell carries items now, or null if it carries none. */
  @Nullable
  ConveyorCell describe(IBlockAccess world, BlockPos pos, IBlockState state);

  /** The cells it passes items to (whether or not a conveyor is there). */
  void outputs(BlockPos pos, IBlockState state, List<BlockPos> out);

  /** The cells it is joined to both ways (the next lane of a wide belt, a carousel's pieces). */
  void peers(BlockPos pos, IBlockState state, List<BlockPos> out);

  /** How it is moving, from its state. */
  ConveyorStartSequence.Motion motionOf(IBlockState state);

  /** Its state moving as {@code motion} ({@link ConveyorStartSequence.Motion#MIXED} is never asked). */
  IBlockState withMotion(IBlockState state, ConveyorStartSequence.Motion motion);

  /** Whether its redstone mode and power count toward its line's demand. */
  default boolean votes(IBlockState state) {
    return true;
  }

  /** Whether it can run backwards; one that cannot runs forward on a reversed line. */
  default boolean reversible() {
    return true;
  }

  /** Whether its line sets its motion (an unpowered piece runs regardless). */
  default boolean drivenByLine(IBlockState state) {
    return true;
  }

  /**
   * Called on the server for each item it carries, each tick, after the item has moved (a tag
   * printer prints on it). The item may have moved into the next cell.
   */
  default void onCarried(World world, BlockPos pos, EntityItem item) {
  }
}
