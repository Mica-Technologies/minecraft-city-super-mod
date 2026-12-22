package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.codeutils.AbstractItem;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The Escalator Planner: click the first (bottom) landing, then the second (top) one, and its
 * screen picks the kind of run, its width, direction and finishes, previews it and builds it.
 * Sneak-click (on a block or in the air) to start over; click the air to open the screen again
 * for the same two landings.
 *
 * <p>The first landing is kept on the stack, not the item, so two players planning at once do
 * not cross their runs; the server sets it and the client reads it back from the synced stack.
 * The second click is the client's: it opens the screen, which sends the whole request to the
 * server ({@link EscalatorBuildPacket}), where every part of it is checked again.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class ItemEscalatorPlanner extends AbstractItem {

  public static final String REGISTRY_NAME = "escalator_planner";
  static final String NBT_FIRST = "escFirst";

  public ItemEscalatorPlanner() {
    super(0, 1);
  }

  @Override
  public String getItemRegistryName() {
    return REGISTRY_NAME;
  }

  @Override
  @Nonnull
  public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos,
      EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    ItemStack stack = player.getHeldItem(hand);
    if (player.isSneaking()) {
      startOver(world, player, stack);
      return EnumActionResult.SUCCESS;
    }
    TileEntity te = world.getTileEntity(pos);
    if (te instanceof TileEntityEscalatorCell && ((TileEntityEscalatorCell) te).hasRun()) {
      // a built run is never a landing for another: open its settings
      if (world.isRemote) {
        EscalatorClientHooks.openSettings(pos);
      }
      return EnumActionResult.SUCCESS;
    }
    BlockPos first = first(stack);
    if (first == null) {
      if (!world.isRemote) {
        NBTTagCompound tag = stack.hasTagCompound() ? stack.getTagCompound() : new NBTTagCompound();
        tag.setLong(NBT_FIRST, pos.toLong());
        stack.setTagCompound(tag);
        player.sendStatusMessage(new TextComponentTranslation("csm.escalator.planner.first",
            EscalatorPlanner.fmt(pos)), true);
      }
      return EnumActionResult.SUCCESS;
    }
    if (world.isRemote && !first.equals(pos)) {
      EscalatorClientHooks.openPlanner(first, pos);
    }
    return EnumActionResult.SUCCESS;
  }

  @Override
  @Nonnull
  public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player,
      @Nonnull EnumHand hand) {
    ItemStack stack = player.getHeldItem(hand);
    if (player.isSneaking()) {
      startOver(world, player, stack);
      return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }
    if (world.isRemote && first(stack) != null) {
      EscalatorClientHooks.reopenPlanner();
    }
    return new ActionResult<>(EnumActionResult.SUCCESS, stack);
  }

  private static void startOver(World world, EntityPlayer player, ItemStack stack) {
    if (world.isRemote) {
      EscalatorClientHooks.clear();
      return;
    }
    clear(stack);
    player.sendStatusMessage(new TextComponentTranslation("csm.escalator.planner.cleared"), true);
  }

  /** The planner the player holds, in either hand, or an empty stack. */
  static ItemStack held(EntityPlayer player) {
    for (EnumHand hand : EnumHand.values()) {
      ItemStack s = player.getHeldItem(hand);
      if (s.getItem() instanceof ItemEscalatorPlanner) {
        return s;
      }
    }
    return ItemStack.EMPTY;
  }

  /** The first landing picked with this stack, or {@code null}. */
  @Nullable
  public static BlockPos first(ItemStack stack) {
    NBTTagCompound tag = stack.getTagCompound();
    return tag != null && tag.hasKey(NBT_FIRST) ? BlockPos.fromLong(tag.getLong(NBT_FIRST))
        : null;
  }

  static void clear(ItemStack stack) {
    NBTTagCompound tag = stack.getTagCompound();
    if (tag != null) {
      tag.removeTag(NBT_FIRST);
      if (tag.isEmpty()) {
        stack.setTagCompound(null);
      }
    }
  }

  @Override
  @SideOnly(Side.CLIENT)
  public void addInformation(@Nonnull ItemStack stack, @Nullable World world,
      @Nonnull List<String> tooltip, @Nonnull ITooltipFlag flag) {
    tooltip.add(I18n.format("csm.escalator.planner.tooltip"));
    tooltip.add(I18n.format("csm.escalator.planner.tooltip_change"));
    BlockPos first = first(stack);
    if (first != null) {
      tooltip.add(I18n.format("csm.escalator.planner.first", EscalatorPlanner.fmt(first)));
    }
  }
}
