package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.event.world.GetCollisionBoxesEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Leaves an item a conveyor carries to the conveyor. Vanilla throws an item whose box is inside
 * anything out of it, and a carried one's sometimes is: on a slope, in the full block under it or
 * the hopper over it; going into a lift from the side, in the lift's panel; on a carousel, in a
 * column beside it. Thrown, it jitters or stops there and those behind pile up. A belt already
 * stops items short of a block at its end ({@link ConveyorMotion}), so nothing else need.
 *
 * <p>Vanilla makes that check with the item's box alone and no entity
 * ({@code World.collidesWithAnyBlock}), so that is what this answers: a query for an entity's own
 * movement, by far the most of them, is let go at once, and the world is only read for a box the
 * size of an item's that is inside something.</p>
 *
 * @since 2026.12
 */
public final class ConveyorItemCollision {

  /** The most an item's box measures: a bag's is 0.45. */
  private static final double MAX_SIZE = 0.5;

  /** Says an item on a conveyor is inside nothing. */
  @SubscribeEvent
  public void onCollisionBoxes(GetCollisionBoxesEvent event) {
    List<AxisAlignedBB> boxes = event.getCollisionBoxesList();
    if (event.getEntity() != null || boxes.isEmpty()) {
      return;
    }
    AxisAlignedBB item = event.getAabb();
    if (item.maxX - item.minX > MAX_SIZE || item.maxY - item.minY > MAX_SIZE
        || item.maxZ - item.minZ > MAX_SIZE) {
      return;
    }
    double x = (item.minX + item.maxX) / 2;
    double z = (item.minZ + item.maxZ) / 2;
    BlockPos pos = new BlockPos(x, item.minY, z);
    IBlockState state = event.getWorld().getBlockState(pos);
    if (!(state.getBlock() instanceof IConveyorBlock)) {
      return;
    }
    ConveyorCell cell = ((IConveyorBlock) state.getBlock()).describe(event.getWorld(), pos, state);
    if (cell != null && ConveyorMotion.carries(cell, x - MathHelper.floor(x),
        item.minY - pos.getY(), z - MathHelper.floor(z))) {
      boxes.clear();
    }
  }
}
