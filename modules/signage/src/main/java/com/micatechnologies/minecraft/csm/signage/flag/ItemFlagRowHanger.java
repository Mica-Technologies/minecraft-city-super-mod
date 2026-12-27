package com.micatechnologies.minecraft.csm.signage.flag;

import com.micatechnologies.minecraft.csm.codeutils.AbstractItem;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Hangs a row of flags in one click: use it on the underside of a ceiling (or the side of
 * anything) and it hangs {@code count} flags, {@code spacing} blocks apart, away to the user's
 * right, each facing the user and each showing the next preset in the catalogue, so a concourse
 * gets its hall of nations in alphabetical order a row at a time.
 *
 * <ul>
 *   <li>Sneak-use in the air: the count, 2 to {@value #MAX_COUNT}.</li>
 *   <li>Sneak-use on a block: the spacing, 2 to {@value #MAX_SPACING}.</li>
 *   <li>Use on a hanging flag: the next row starts with that flag's preset.</li>
 *   <li>A small flag in the other hand hangs small flags; large ones otherwise.</li>
 * </ul>
 *
 * <p>A cell that is not free is skipped, with its preset, so the row keeps its rhythm. Outside
 * creative each flag hung takes a flag of that size from the inventory, and a row that runs out of
 * them is carried on by the next.</p>
 *
 * @since 2026.12
 */
public class ItemFlagRowHanger extends AbstractItem {

  static final int MAX_COUNT = 12;
  static final int MAX_SPACING = 10;
  private static final int DEFAULT_COUNT = 5;
  private static final int DEFAULT_SPACING = 4;

  private static final String COUNT_KEY = "count";
  private static final String SPACING_KEY = "spacing";
  private static final String NEXT_KEY = "next";

  public ItemFlagRowHanger() {
    super(0, 1);
  }

  @Override
  public String getItemRegistryName() {
    return "flag_row_hanger";
  }

  private static NBTTagCompound tag(ItemStack stack) {
    NBTTagCompound tag = stack.getTagCompound();
    if (tag == null) {
      tag = new NBTTagCompound();
      stack.setTagCompound(tag);
    }
    return tag;
  }

  static int count(ItemStack stack) {
    NBTTagCompound tag = stack.getTagCompound();
    int n = tag == null || !tag.hasKey(COUNT_KEY) ? DEFAULT_COUNT : tag.getInteger(COUNT_KEY);
    return Math.max(2, Math.min(MAX_COUNT, n));
  }

  static int spacing(ItemStack stack) {
    NBTTagCompound tag = stack.getTagCompound();
    int n = tag == null || !tag.hasKey(SPACING_KEY) ? DEFAULT_SPACING
        : tag.getInteger(SPACING_KEY);
    return Math.max(2, Math.min(MAX_SPACING, n));
  }

  private static int next(ItemStack stack) {
    NBTTagCompound tag = stack.getTagCompound();
    int size = FlagCatalogue.get().all().size();
    return tag == null ? 0 : Math.floorMod(tag.getInteger(NEXT_KEY), size);
  }

  /** The flag block the row is hung with: the one in the other hand, or the large one. */
  private static Block flagBlock(EntityPlayer player, EnumHand hand) {
    ItemStack other = player.getHeldItem(
        hand == EnumHand.MAIN_HAND ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND);
    Block held = Block.getBlockFromItem(other.getItem());
    if (held instanceof BlockHangingFlag) {
      return held;
    }
    return Block.REGISTRY.getObject(new ResourceLocation("csm", "hanging_flag_large"));
  }

  @Nonnull
  @Override
  public ActionResult<ItemStack> onItemRightClick(@Nonnull World world, EntityPlayer player,
      @Nonnull EnumHand hand) {
    ItemStack stack = player.getHeldItem(hand);
    if (!player.isSneaking()) {
      return new ActionResult<>(EnumActionResult.PASS, stack);
    }
    if (!world.isRemote) {
      int n = count(stack) >= MAX_COUNT ? 2 : count(stack) + 1;
      tag(stack).setInteger(COUNT_KEY, n);
      player.sendStatusMessage(new TextComponentTranslation("csm.flag.row.count", n), true);
    }
    return new ActionResult<>(EnumActionResult.SUCCESS, stack);
  }

  @Nonnull
  @Override
  public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos,
      EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (world.isRemote) {
      return EnumActionResult.SUCCESS;
    }
    ItemStack stack = player.getHeldItem(hand);
    if (player.isSneaking()) {
      int n = spacing(stack) >= MAX_SPACING ? 2 : spacing(stack) + 1;
      tag(stack).setInteger(SPACING_KEY, n);
      player.sendStatusMessage(new TextComponentTranslation("csm.flag.row.spacing", n), true);
      return EnumActionResult.SUCCESS;
    }
    List<FlagCatalogue.Flag> flags = FlagCatalogue.get().all();
    TileEntity clicked = world.getTileEntity(pos);
    if (clicked instanceof TileEntityHangingFlag) {
      FlagCatalogue.Flag start = FlagCatalogue.get()
          .orDefault(((TileEntityHangingFlag) clicked).getPreset());
      tag(stack).setInteger(NEXT_KEY, flags.indexOf(start));
      player.sendStatusMessage(new TextComponentTranslation("csm.flag.row.start", start.name),
          true);
      return EnumActionResult.SUCCESS;
    }
    Block block = flagBlock(player, hand);
    if (!(block instanceof BlockHangingFlag)) {
      return EnumActionResult.FAIL;
    }
    EnumFacing look = player.getHorizontalFacing();
    EnumFacing along = look.rotateY();
    IBlockState state = block.getDefaultState()
        .withProperty(BlockHangingFlag.FACING, look.getOpposite());
    BlockPos first = pos.offset(side);
    int index = next(stack);
    int hung = 0;
    String from = null;
    String to = null;
    Item cost = Item.getItemFromBlock(block);
    int count = count(stack);
    boolean ranOut = false;
    int i = 0;
    for (; i < count; i++) {
      BlockPos at = first.offset(along, i * spacing(stack));
      FlagCatalogue.Flag flag = flags.get(Math.floorMod(index + i, flags.size()));
      if (!world.isBlockLoaded(at) || !world.isValid(at)
          || !world.getBlockState(at).getBlock().isReplaceable(world, at)
          || !player.canPlayerEdit(at, side, stack) || !world.isBlockModifiable(player, at)) {
        continue;
      }
      if (!player.capabilities.isCreativeMode
          && player.inventory.clearMatchingItems(cost, -1, 1, null) < 1) {
        ranOut = true;
        break;
      }
      world.setBlockState(at, state, 3);
      TileEntity te = world.getTileEntity(at);
      if (te instanceof TileEntityHangingFlag) {
        ((TileEntityHangingFlag) te).setAsPlaced(flag.id);
      }
      hung++;
      from = from == null ? flag.name : from;
      to = flag.name;
    }
    if (hung == 0) {
      player.sendStatusMessage(ranOut
          ? new TextComponentTranslation("csm.flag.row.none", new ItemStack(block).getDisplayName())
          : new TextComponentTranslation("csm.flag.row.blocked"), true);
      return EnumActionResult.FAIL;
    }
    // Only as far as the row got: with the flags run out, the next row goes on from here.
    tag(stack).setInteger(NEXT_KEY, Math.floorMod(index + i, flags.size()));
    player.sendStatusMessage(new TextComponentTranslation("csm.flag.row.placed", hung, from, to),
        true);
    return EnumActionResult.SUCCESS;
  }

  @Override
  @SideOnly(Side.CLIENT)
  public void addInformation(@Nonnull ItemStack stack, @Nullable World world,
      @Nonnull List<String> tooltip, @Nonnull ITooltipFlag flag) {
    super.addInformation(stack, world, tooltip, flag);
    tooltip.add(I18n.format("csm.flag.row.count", count(stack)));
    tooltip.add(I18n.format("csm.flag.row.spacing", spacing(stack)));
    tooltip.add(I18n.format("csm.flag.row.tip1"));
    tooltip.add(I18n.format("csm.flag.row.tip2"));
    tooltip.add(I18n.format("csm.flag.row.tip3"));
  }
}
