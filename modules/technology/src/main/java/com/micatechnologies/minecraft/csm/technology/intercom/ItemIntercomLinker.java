package com.micatechnologies.minecraft.csm.technology.intercom;

import com.micatechnologies.minecraft.csm.codeutils.AbstractItem;
import com.micatechnologies.minecraft.csm.technology.TileEntitySpeaker;
import com.micatechnologies.minecraft.csm.technology.school.BlockSchoolClockSpeakerPanel;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * Links speakers to an intercom, zone by zone.
 *
 * <ul>
 *   <li><b>Right-click an intercom</b>: select it, on zone 1; again for the next zone.</li>
 *   <li><b>Right-click a speaker</b>: link it into the chosen zone (one in another zone of the
 *   same intercom moves), or unlink it if it is there already.</li>
 *   <li><b>Sneak + right-click an intercom</b>: clear all its links.</li>
 * </ul>
 *
 * <p>Handled before the block's own right-click, so neither the intercom's screen nor a
 * speaker's ambient sound takes the click. A speaker may still be linked to a TTS module or a
 * bell controller as well.</p>
 *
 * @since 2026.12
 */
public class ItemIntercomLinker extends AbstractItem {

  private static final String TAG_POS = "icP";
  private static final String TAG_DIM = "icD";
  private static final String TAG_ZONE = "icZ";

  public ItemIntercomLinker() {
    super(0, 1);
  }

  @Override
  public String getItemRegistryName() {
    return "intercom_linker";
  }

  @Override
  public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos clicked,
      EnumFacing side, float hitX, float hitY, float hitZ, EnumHand hand) {
    if (!player.canPlayerEdit(clicked, side, player.getHeldItem(hand))) {
      return EnumActionResult.PASS;
    }
    BlockPos pos = clicked;
    IBlockState state = world.getBlockState(pos);
    if (state.getBlock() instanceof BlockSchoolClockSpeakerPanel) {
      pos = ((BlockSchoolClockSpeakerPanel) state.getBlock()).speakerHalf(pos, state);
    }
    TileEntity te = world.getTileEntity(pos);
    if (!(te instanceof TileEntityIntercom) && !(te instanceof TileEntitySpeaker)) {
      return EnumActionResult.PASS;
    }
    if (world.isRemote) {
      return EnumActionResult.SUCCESS;
    }
    ItemStack stack = player.getHeldItem(hand);
    if (te instanceof TileEntityIntercom) {
      clickIntercom(player, world, stack, (TileEntityIntercom) te);
    } else {
      clickSpeaker(player, world, stack, pos);
    }
    return EnumActionResult.SUCCESS;
  }

  private static void clickIntercom(EntityPlayer player, World world, ItemStack stack,
      TileEntityIntercom intercom) {
    IntercomData data = intercom.getData();
    if (!data.mayUse(player.getUniqueID(), player.canUseCommand(2, ""))) {
      tell(player, "csm.intercom.locked", data.getOwnerName());
      return;
    }
    if (player.isSneaking()) {
      int n = data.clearLinks();
      intercom.changed();
      tell(player, "csm.intercom.link.cleared", n);
      return;
    }
    NBTTagCompound tag = stack.hasTagCompound() ? stack.getTagCompound() : new NBTTagCompound();
    boolean again = data.getPos().equals(selected(stack, world));
    int zone = again ? (tag.getInteger(TAG_ZONE) + 1) % IntercomSettings.ZONES : 0;
    tag.setLong(TAG_POS, data.getPos().toLong());
    tag.setInteger(TAG_DIM, world.provider.getDimension());
    tag.setInteger(TAG_ZONE, zone);
    stack.setTagCompound(tag);
    tell(player, "csm.intercom.link.zone", label(data, zone), data.countIn(zone));
  }

  private static void clickSpeaker(EntityPlayer player, World world, ItemStack stack,
      BlockPos pos) {
    BlockPos at = selected(stack, world);
    if (at == null) {
      tell(player, "csm.intercom.link.none");
      return;
    }
    IntercomData data = IntercomNetwork.of(world).get(at);
    if (data == null) {
      stack.getTagCompound().removeTag(TAG_DIM);
      tell(player, "csm.intercom.link.gone");
      return;
    }
    if (!data.mayUse(player.getUniqueID(), player.canUseCommand(2, ""))) {
      tell(player, "csm.intercom.locked", data.getOwnerName());
      return;
    }
    int zone = Math.floorMod(stack.getTagCompound().getInteger(TAG_ZONE),
        IntercomSettings.ZONES);
    if (data.zoneOf(pos) == zone) {
      data.unlink(pos);
      TileEntityIntercom.changed(world, data);
      tell(player, "csm.intercom.link.unlinked", label(data, zone), data.countIn(zone));
      return;
    }
    IntercomData other = IntercomNetwork.of(world).ownerOf(pos);
    if (other != null && other != data) {
      BlockPos o = other.getPos();
      tell(player, "csm.intercom.link.other", o.getX(), o.getY(), o.getZ());
    } else if (!data.reaches(pos)) {
      tell(player, "csm.intercom.link.far", (int) IntercomData.MAX_LINK_DISTANCE);
    } else if (data.link(pos, zone)) {
      TileEntityIntercom.changed(world, data);
      tell(player, "csm.intercom.link.linked", label(data, zone), data.countIn(zone));
    } else {
      tell(player, "csm.intercom.link.full", IntercomData.MAX_LINKS);
    }
  }

  /** "2 (Lobby)", or just the number for a zone with no name. */
  static String label(IntercomData data, int zone) {
    String name = data.getSettings().zone(zone).getName();
    return name.isEmpty() ? String.valueOf(zone + 1) : (zone + 1) + " (" + name + ")";
  }

  @Nullable
  private static BlockPos selected(ItemStack stack, World world) {
    NBTTagCompound tag = stack.getTagCompound();
    return tag == null || !tag.hasKey(TAG_DIM)
        || tag.getInteger(TAG_DIM) != world.provider.getDimension() ? null
        : BlockPos.fromLong(tag.getLong(TAG_POS));
  }

  private static void tell(EntityPlayer player, String key, Object... args) {
    player.sendMessage(new TextComponentTranslation(key, args));
  }

  @Override
  public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip,
      ITooltipFlag flag) {
    super.addInformation(stack, world, tooltip, flag);
    for (int i = 1; i <= 4; i++) {
      tooltip.add(net.minecraft.client.resources.I18n.format("csm.intercom.link.tip" + i));
    }
  }
}
