package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.List;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.event.world.GetCollisionBoxesEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Lets an item on a slope lie on the full block under it. Halfway up, an item rides a hair under
 * the next cell's floor (it must stay in the cell that moves it), so it is that hair inside a
 * full block there, and vanilla throws an item that is inside anything out of it. This leaves
 * such a block out of the boxes an item on a conveyor is said to be inside.
 *
 * <p>Vanilla makes that check with the item's box alone and no entity
 * ({@code World.collidesWithAnyBlock}), so that is what this answers: a query for an entity's own
 * movement, by far the most of them, is let go at once, and the world is only read for a box a
 * hair inside something.</p>
 *
 * @since 2026.12
 */
public final class ConveyorItemCollision {

  /** Drops the boxes an item on a conveyor only lies on. */
  @SubscribeEvent
  public void onCollisionBoxes(GetCollisionBoxesEvent event) {
    if (event.getEntity() != null) {
      return;
    }
    List<AxisAlignedBB> boxes = event.getCollisionBoxesList();
    AxisAlignedBB item = event.getAabb();
    boolean checked = false;
    for (int i = boxes.size() - 1; i >= 0; i--) {
      AxisAlignedBB box = boxes.get(i);
      if (!box.intersects(item) || ConveyorCollision.isInside(box, item)) {
        continue;
      }
      if (!checked) {
        if (!(event.getWorld().getBlockState(new BlockPos((item.minX + item.maxX) / 2, item.minY,
            (item.minZ + item.maxZ) / 2)).getBlock() instanceof IConveyorBlock)) {
          return;
        }
        checked = true;
      }
      boxes.remove(i);
    }
  }
}
