package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.CsmText;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

/**
 * Links a whole building's fire alarm to a panel with three clicks: the panel, then two opposite
 * corners of a box. Every appliance, initiating device and follower in the box is linked as a
 * {@link ItemFireAlarmLinker} click on each would link it (see {@link FireAlarmAreaLink}).
 * Sneak-clicking the second corner unlinks the box instead.
 * <p>
 * A separate item rather than a mode of the linker: the linker's clicks are scripted (a building is
 * wired by driving a client device by device), and a mode a stray click into the air could flip
 * would turn the next device click into a corner. It extends the linker so that every block which
 * steps aside for a linker in hand (the panel's GUI, pull stations, controllers) steps aside for
 * this too, and so {@link ItemFireAlarmLinker#getSelectedPanel(ItemStack)} reads its selection.
 *
 * @author Mica Technologies
 * @since 2026.10
 */
public class ItemFireAlarmAreaLinker extends ItemFireAlarmLinker {

  /** The first corner, once clicked, as {@link BlockPos#toLong()}. */
  private static final String CORNER_KEY = "AreaCorner";

  /** How long after linking a box before the linker takes another click. */
  private static final int BOX_COOLDOWN_TICKS = 20;

  @Override
  public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
      EnumFacing facing, float hitX, float hitY, float hitZ) {
    ItemStack stack = player.getHeldItem(hand);

    // On a panel: select it, or, sneaking, prune its missing devices as the linker does
    if (world.getBlockState(pos).getBlock() instanceof BlockFireAlarmControlPanel) {
      if (player.isSneaking()) {
        return super.onItemUse(player, world, pos, hand, facing, hitX, hitY, hitZ);
      }
      setSelectedPanel(stack, pos, world);
      setCorner(stack, null);
      say(world, player, "Area linking to the fire alarm control panel at " + CsmText.brackets(pos)
          + ". Click two opposite corners of the building.");
      return EnumActionResult.SUCCESS;
    }

    String problem = selectionProblem(stack, world);
    if (problem != null) {
      setCorner(stack, null); // a corner goes with its selection, and may be of another dimension
    }
    BlockPos panelPos = problem == null ? getSelectedPanel(stack) : null;
    TileEntity panelTe = panelPos == null ? null : world.getTileEntity(panelPos);

    // On a NAC booster: link it to the selected panel, if one is, and select it; the box then
    // links appliances to the booster. Sneaking, the linker's own sneak-click handles it.
    if (world.getBlockState(pos).getBlock() instanceof BlockFireAlarmNacBooster
        && getCorner(stack) == null) {
      if (player.isSneaking()) {
        return super.onItemUse(player, world, pos, hand, facing, hitX, hitY, hitZ);
      }
      if (!world.isRemote) {
        linkBooster(world, player, stack, pos, panelPos);
        say(world, player, "Click two opposite corners of the area the NAC booster serves.");
      }
      return EnumActionResult.SUCCESS;
    }
    boolean booster = panelTe instanceof TileEntityFireAlarmNacBooster;

    // With nothing selected, a residential alarm is selected as the head of a home system of
    // alarms, and the box interconnects every smoke and CO alarm in it with it (#335)
    if (panelTe == null && getCorner(stack) == null
        && world.getBlockState(pos).getBlock() instanceof BlockResidentialAlarm) {
      setSelectedPanel(stack, pos, world);
      say(world, player, "Area interconnecting smoke and CO alarms with the alarm at "
          + CsmText.brackets(pos) + ". Click two opposite corners of the home.");
      return EnumActionResult.SUCCESS;
    }
    boolean residential = panelPos != null && panelTe instanceof TileEntityFireAlarmSensor
        && world.getBlockState(panelPos).getBlock() instanceof BlockResidentialAlarm;

    if (!(panelTe instanceof TileEntityFireAlarmControlPanel) && !residential && !booster) {
      say(world, player, problem != null ? problem
          : "The area linker links to a fire alarm control panel; click one first");
      return EnumActionResult.SUCCESS;
    }

    BlockPos corner = getCorner(stack);
    if (corner == null) {
      setCorner(stack, pos);
      say(world, player, "First corner at " + CsmText.brackets(pos)
          + ". Click the opposite corner; sneak-click it to unlink instead.");
      return EnumActionResult.SUCCESS;
    }

    setCorner(stack, null);
    if (!world.isRemote) {
      // A box can cover two million blocks, so not one straight after another
      player.getCooldownTracker().setCooldown(this, BOX_COOLDOWN_TICKS);
      Predicate<BlockPos> mayChange = p -> player.capabilities.allowEdit
          && world.isBlockModifiable(player, p);
      try {
        String text;
        if (booster) {
          TileEntityFireAlarmNacBooster nac = (TileEntityFireAlarmNacBooster) panelTe;
          int zone = getZone(stack);
          text = player.isSneaking() ? FireAlarmAreaLink.unlink(world, nac, corner, pos,
              mayChange)
              .describeUnlink()
              : FireAlarmAreaLink.describeBoosterLink(
                  FireAlarmAreaLink.link(world, nac, corner, pos, zone, mayChange)) + " in "
                  + FireAlarmZones.describeZone(zone);
        } else if (residential) {
          TileEntityFireAlarmSensor head = (TileEntityFireAlarmSensor) panelTe;
          text = player.isSneaking()
              ? FireAlarmAreaLink.disconnect(world, head, corner, pos, mayChange)
                  .describeUnlink()
              : FireAlarmAreaLink.describeInterconnect(
                  FireAlarmAreaLink.interconnect(world, head, corner, pos, mayChange));
        } else {
          TileEntityFireAlarmControlPanel panel = (TileEntityFireAlarmControlPanel) panelTe;
          int zone = getZone(stack);
          text = player.isSneaking() ? FireAlarmAreaLink.unlink(world, panel, corner, pos,
              mayChange)
              .describeUnlink()
              : FireAlarmAreaLink.link(world, panel, corner, pos, zone, mayChange)
                  .describeLink() + " in "
                  + FireAlarmZones.describeZone(zone);
        }
        say(world, player, text
            + " (" + FireAlarmAreaLink.volume(corner, pos) + " blocks from "
            + CsmText.brackets(corner)
            + " to " + CsmText.brackets(pos) + ")");
      } catch (IllegalArgumentException tooBig) {
        say(world, player, tooBig.getMessage());
      }
    }
    return EnumActionResult.SUCCESS;
  }

  /** Sneak-click in the air forgets a half-made box first, and only then the panel. */
  @Override
  public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player,
      EnumHand hand) {
    ItemStack stack = player.getHeldItem(hand);
    if (player.isSneaking() && getCorner(stack) != null && !aimsAtBlock(world, player)) {
      setCorner(stack, null);
      say(world, player, "Cleared the first corner");
      return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }
    return super.onItemRightClick(world, player, hand);
  }

  @Override
  public void addInformation(ItemStack stack, World world, List<String> list,
      ITooltipFlag flag) {
    list.add("Link every fire alarm device in a box to a panel");
    list.add("Click a panel, then two opposite corners");
    list.add("Or click a NAC booster, then the corners of the area it serves");
    list.add("Sneak-click the second corner to unlink the box");
    list.add("Sneak-click the air to clear the corner, then the panel");
    list.add("Right-click the air to change the zone");
    list.add("Or click a smoke or CO alarm first to interconnect a home");
    list.add("Zone: " + FireAlarmZones.describeZone(getZone(stack)));
    BlockPos selected = getSelectedPanel(stack);
    list.add(selected == null ? "No panel selected"
        : "Panel selected at " + CsmText.brackets(selected));
    BlockPos corner = getCorner(stack);
    if (corner != null) {
      list.add("First corner at " + CsmText.brackets(corner));
    }
  }

  private static BlockPos getCorner(ItemStack stack) {
    NBTTagCompound tag = stack.getTagCompound();
    return tag == null || !tag.hasKey(CORNER_KEY, Constants.NBT.TAG_LONG) ? null
        : BlockPos.fromLong(tag.getLong(CORNER_KEY));
  }

  private static void setCorner(ItemStack stack, BlockPos corner) {
    NBTTagCompound tag = stack.hasTagCompound() ? stack.getTagCompound() : new NBTTagCompound();
    if (corner == null) {
      tag.removeTag(CORNER_KEY);
    } else {
      tag.setLong(CORNER_KEY, corner.toLong());
    }
    stack.setTagCompound(tag);
  }

  private static void say(World world, EntityPlayer player, String text) {
    if (!world.isRemote) {
      player.sendMessage(new TextComponentString(text));
    }
  }

  @Override
  public String getItemRegistryName() {
    return "firealarmarealinker";
  }
}
