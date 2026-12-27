package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nullable;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;

/**
 * An item handler's slot in a container that also tells the slots' owner when what is in it
 * changes.
 *
 * <p>Forge's own slot does not: a container adds to or takes from a stack already in a slot by
 * changing that stack's count, which the item handler never sees, so its
 * {@code onContentsChanged} is not called and the tile entity is not marked to be saved. A stack
 * topped up that way was lost if the chunk unloaded before anything else marked it.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class CsmSlotItemHandler extends SlotItemHandler {

  @Nullable
  private final Runnable changed;

  /**
   * Constructs the slot.
   *
   * @param handler the item handler
   * @param index   the slot in it
   * @param x       where the slot is on the screen
   * @param y       where the slot is on the screen
   * @param changed told when the slot's contents change, usually the tile entity's
   *                {@code markDirty}; null on the client, where nothing is saved
   */
  public CsmSlotItemHandler(IItemHandler handler, int index, int x, int y,
      @Nullable Runnable changed) {
    super(handler, index, x, y);
    this.changed = changed;
  }

  @Override
  public void onSlotChanged() {
    super.onSlotChanged();
    if (changed != null) {
      changed.run();
    }
  }
}
