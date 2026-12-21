package com.micatechnologies.minecraft.csm.technology.radio;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;
import net.minecraft.util.math.BlockPos;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.block.Block;

/**
 * The radios a player carries, and which of them talks when they key up. Used on both sides with
 * the same rules, so the radio a client shows as transmitting is the one the server sends from.
 *
 * <p>Every radio that is on in a player's inventory listens, so a player with two radios on two
 * channels hears both. The one that talks is the radio in the main hand, else the off hand, else
 * the first in the hotbar that is on and may transmit where it is tuned.</p>
 *
 * @since 2026.12
 */
public final class RadioCarried {

  /** A radio a player carries: the slot it is in (40 is the off hand) and how it is tuned. */
  public static final class Radio {

    public final int slot;
    public final ItemStack stack;
    public final RadioTuning tuning;

    Radio(int slot, ItemStack stack, RadioTuning tuning) {
      this.slot = slot;
      this.stack = stack;
      this.tuning = tuning;
    }
  }

  /** The inventory index vanilla gives the off hand. */
  public static final int OFF_HAND_SLOT = 40;

  private RadioCarried() {
  }

  @Nullable
  private static RadioTuning tuningOf(ItemStack stack) {
    if (stack.isEmpty() || !(stack.getItem() instanceof ItemBlockRadio)) {
      return null;
    }
    RadioModel model = ((ItemBlockRadio) stack.getItem()).getRadioModel();
    return new RadioTuning(model, ItemBlockRadio.getSettings(stack));
  }

  /** Every radio the player carries that is switched on. */
  public static List<Radio> onRadios(EntityPlayer player) {
    List<Radio> out = new ArrayList<>(2);
    List<ItemStack> main = player.inventory.mainInventory;
    for (int i = 0; i < main.size(); i++) {
      add(out, i, main.get(i));
    }
    add(out, OFF_HAND_SLOT, player.getHeldItemOffhand());
    return out;
  }

  private static void add(List<Radio> out, int slot, ItemStack stack) {
    RadioTuning tuning = tuningOf(stack);
    if (tuning != null && tuning.isOn()) {
      out.add(new Radio(slot, stack, tuning));
    }
  }

  /**
   * The radio that talks when the player keys up, or null when none they carry is on and may
   * transmit.
   */
  @Nullable
  public static Radio transmitter(EntityPlayer player) {
    Radio radio = pick(player.inventory.currentItem, player.getHeldItem(EnumHand.MAIN_HAND));
    if (radio == null) {
      radio = pick(OFF_HAND_SLOT, player.getHeldItemOffhand());
    }
    for (int i = 0; radio == null && i < 9; i++) {
      radio = pick(i, player.inventory.mainInventory.get(i));
    }
    return radio;
  }

  @Nullable
  private static Radio pick(int slot, ItemStack stack) {
    RadioTuning tuning = tuningOf(stack);
    return tuning != null && tuning.canTransmit() ? new Radio(slot, stack, tuning) : null;
  }

  /** The radios another player is seen holding, as a client knows them (its hands only). */
  public static List<Radio> heldRadios(EntityPlayer player) {
    List<Radio> out = new ArrayList<>(2);
    add(out, 0, player.getHeldItemMainhand());
    add(out, OFF_HAND_SLOT, player.getHeldItemOffhand());
    return out;
  }

  /** The tuning of a standing radio, or null when the position holds none. */
  @Nullable
  public static RadioTuning standing(World world, BlockPos pos) {
    TileEntity tileEntity = world.getTileEntity(pos);
    Block block = world.getBlockState(pos).getBlock();
    if (!(tileEntity instanceof TileEntityRadio) || !(block instanceof BlockRadio)) {
      return null;
    }
    return new RadioTuning(((BlockRadio) block).getRadioModel(),
        ((TileEntityRadio) tileEntity).getSettings());
  }
}
