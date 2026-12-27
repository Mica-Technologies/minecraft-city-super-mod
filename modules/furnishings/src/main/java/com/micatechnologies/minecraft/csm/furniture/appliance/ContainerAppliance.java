package com.micatechnologies.minecraft.csm.furniture.appliance;

import com.micatechnologies.minecraft.csm.codeutils.CsmContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmSlotItemHandler;
import javax.annotation.Nonnull;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.ItemStackHandler;

/**
 * An appliance's slots over the player's inventory, where a vanilla furnace has them: the input
 * over the flame and the fuel under it (or the input alone, level with the output, when it burns
 * nothing), the output to the right of the arrow. {@link GuiAppliance} draws it on the furnace's
 * own screen.
 *
 * <p>The cycle, the tank and the fuel go to the client as window properties, which the vanilla
 * container sync carries; nothing else is sent. On the client the slots are backed by a
 * stand-in of the same kind, so what a slot refuses it refuses on both sides.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public class ContainerAppliance extends CsmContainer {

  private static final int PROP_PROGRESS = 0;
  private static final int PROP_TOTAL = 1;
  private static final int PROP_WATER = 2;
  private static final int PROP_BURN = 3;
  private static final int PROP_BURN_MAX = 4;
  private static final int PROPS = 5;

  private final TileEntityAppliance appliance;
  private final ApplianceSpec spec;
  /** The last values sent (server) or received (client). */
  private final int[] values = new int[PROPS];

  /**
   * Constructs the container.
   *
   * @param playerInventory the player's inventory
   * @param appliance       the appliance's tile entity
   * @param spec            its spec
   * @param server          whether this is the server's container (the real slots)
   */
  public ContainerAppliance(InventoryPlayer playerInventory, TileEntityAppliance appliance,
      ApplianceSpec spec, boolean server) {
    super(appliance);
    this.appliance = appliance;
    this.spec = spec;
    ItemStackHandler handler = server ? appliance.getItems() : new ApplianceInventory(() -> spec);
    boolean fuel = spec.usesFuel() || spec.usesSupply();
    Runnable changed = server ? appliance::slotsChanged : null;
    addSlotToContainer(new CsmSlotItemHandler(handler, ApplianceInventory.INPUT, 56,
        fuel ? 17 : 35, changed));
    addSlotToContainer(new CsmSlotItemHandler(handler, ApplianceInventory.OUTPUT, 116, 35,
        changed));
    if (fuel) {
      addSlotToContainer(new CsmSlotItemHandler(handler, ApplianceInventory.FUEL, 56, 53,
          changed));
    }
    addPlayerSlots(playerInventory, 8, 84);
    for (int i = 0; i < PROPS; i++) {
      values[i] = -1;
    }
  }

  /**
   * The appliance's spec.
   *
   * @return the spec
   */
  public ApplianceSpec getSpec() {
    return spec;
  }

  private int current(int id) {
    switch (id) {
      case PROP_PROGRESS:
        return appliance.getProgress();
      case PROP_TOTAL:
        return appliance.getTotal();
      case PROP_WATER:
        return appliance.getWater();
      case PROP_BURN:
        return appliance.getBurn();
      default:
        return appliance.getBurnMax();
    }
  }

  @Override
  public void addListener(@Nonnull IContainerListener listener) {
    super.addListener(listener);
    for (int i = 0; i < PROPS; i++) {
      listener.sendWindowProperty(this, i, current(i));
    }
  }

  @Override
  public void detectAndSendChanges() {
    super.detectAndSendChanges();
    for (int i = 0; i < PROPS; i++) {
      int v = current(i);
      if (v != values[i]) {
        values[i] = v;
        for (IContainerListener listener : listeners) {
          listener.sendWindowProperty(this, i, v);
        }
      }
    }
  }

  @Override
  @SideOnly(Side.CLIENT)
  public void updateProgressBar(int id, int data) {
    if (id >= 0 && id < PROPS) {
      values[id] = data;
    }
  }

  private int value(int id) {
    return Math.max(0, values[id]);
  }

  /**
   * How far through the cycle, 0 to {@code width}, for drawing the arrow (client side).
   *
   * @param width the arrow's width
   *
   * @return the filled width
   */
  public int progressScaled(int width) {
    int total = value(PROP_TOTAL);
    return total <= 0 ? 0 : Math.min(width, value(PROP_PROGRESS) * width / total);
  }

  /**
   * How much fuel is left of the piece burning, 0 to {@code height} (client side).
   *
   * @param height the flame's height
   *
   * @return the filled height
   */
  public int burnScaled(int height) {
    int max = value(PROP_BURN_MAX);
    return max <= 0 ? 0 : Math.min(height, value(PROP_BURN) * height / max);
  }

  /**
   * How many cycles' water is in the tank (client side).
   *
   * @return the water
   */
  public int getWater() {
    return value(PROP_WATER);
  }

  /** Into the input slot if it takes it, else into the fuel slot if there is one. */
  @Override
  protected boolean moveIn(ItemStack stack) {
    if (inventorySlots.get(0).isItemValid(stack)) {
      return mergeItemStack(stack, 0, 1, false);
    }
    return getBlockSlots() > 2 && inventorySlots.get(2).isItemValid(stack)
        && mergeItemStack(stack, 2, 3, false);
  }
}
