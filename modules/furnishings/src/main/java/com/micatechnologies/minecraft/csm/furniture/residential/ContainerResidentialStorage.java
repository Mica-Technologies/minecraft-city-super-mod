package com.micatechnologies.minecraft.csm.furniture.residential;

import com.micatechnologies.minecraft.csm.codeutils.CsmContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmSlotItemHandler;
import javax.annotation.Nonnull;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

/**
 * A TV stand's or sideboard's slots over the player's inventory, laid out as a vanilla chest's
 * are (rows of nine at the chest's positions), so {@link GuiResidentialStorage} can draw it on
 * the chest texture.
 *
 * <p>On the client the storage's slots are backed by an empty stand-in of the right size: the
 * client's tile entity is never sent the contents, and the container sync fills the slots.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public class ContainerResidentialStorage extends CsmContainer {

  private final TileEntityResidentialStorage storage;
  private final int rows;
  private final boolean server;

  /**
   * Constructs the container.
   *
   * @param playerInventory the player's inventory
   * @param storage         the storage's tile entity
   * @param slots           how many slots it has, a multiple of nine
   * @param server          whether this is the server's container (the real slots)
   */
  public ContainerResidentialStorage(InventoryPlayer playerInventory,
      TileEntityResidentialStorage storage, int slots, boolean server) {
    super(storage);
    this.storage = storage;
    this.server = server;
    this.rows = Math.max(1, slots / 9);
    IItemHandler handler = server ? storage.getItems() : new ItemStackHandler(rows * 9);
    Runnable changed = server ? storage::markDirty : null;
    for (int r = 0; r < rows; r++) {
      for (int c = 0; c < 9; c++) {
        addSlotToContainer(new CsmSlotItemHandler(handler, c + r * 9, 8 + c * 18, 18 + r * 18,
            changed));
      }
    }
    // Where a vanilla chest of this many rows puts the player's inventory.
    addPlayerSlots(playerInventory, 8, 103 + (rows - 4) * 18);
    if (server) {
      storage.opened();
    }
  }

  @Override
  public void onContainerClosed(@Nonnull EntityPlayer player) {
    super.onContainerClosed(player);
    if (server) {
      storage.closed();
    }
  }

  /**
   * How many rows of nine the storage shows.
   *
   * @return the rows
   */
  public int getRows() {
    return rows;
  }
}
