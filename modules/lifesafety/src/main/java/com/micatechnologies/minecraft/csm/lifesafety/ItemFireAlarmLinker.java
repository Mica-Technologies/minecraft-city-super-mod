package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.api.CsmFireAlarmLink;
import com.micatechnologies.minecraft.csm.codeutils.AbstractItem;
import com.micatechnologies.minecraft.csm.lifesafety.stations.ILinkedDeviceController;
import java.util.List;
import net.minecraft.block.state.IBlockState;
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
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

/**
 * Hand-held item used to link fire alarm devices (pull stations, detectors, sounders) to a
 * fire alarm control panel. Click the panel first, then click each device to establish the link.
 *
 * @author Mica Technologies
 * @since 2026.4
 */

public class ItemFireAlarmLinker extends AbstractItem {

  /**
   * Where the selected panel is remembered on the stack. A long rather than three integers, since
   * {@link BlockPos} already packs and unpacks itself that way.
   */
  private static final String SELECTED_PANEL_KEY = "SelectedPanelPos";

  /**
   * The dimension the selected panel is in. Absent on a linker that selected its panel before this
   * was kept, which is taken to be in the dimension it is used in.
   */
  private static final String SELECTED_DIMENSION_KEY = "SelectedPanelDim";

  /** The zone every link this linker makes is stamped with (#335); absent is zone 0. */
  private static final String ZONE_KEY = "Zone";

  /**
   * The most recent selection made by anybody, kept only to answer the deprecated no-argument
   * {@link #getSelectedPanel()}. Not read by anything else in this class.
   */
  private BlockPos lastSelectedPanelPos = null;

  public ItemFireAlarmLinker() {
    super(0, 1);
  }

  /**
   * Gets the fire alarm control panel the given linker has selected, or null if it has none.
   * <p>
   * Exposed so that other mods can take part in linking. The linker itself only knows how to attach
   * CSM's own sounders and sensors to a panel, and teaching it about every block another mod might
   * want to link would mean CSM knowing about those mods. Letting the other mod read the selection
   * inverts that: it can handle its own blocks with this same tool, and CSM needs to know nothing
   * about it.
   * <p>
   * The selection lives on the stack, so two players wiring two buildings do not overwrite each
   * other, and a linker keeps its selection when it is put down, stored in a chest, or logged out
   * with. The item itself is a singleton and is the wrong place to have kept it.
   *
   * @param stack the linker being used; anything else, or an empty stack, selects nothing
   *
   * @return the selected fire alarm control panel position, or null
   *
   * @since 2026.08.10
   */
  public static BlockPos getSelectedPanel(ItemStack stack) {
    if (stack == null || !(stack.getItem() instanceof ItemFireAlarmLinker)) {
      return null;
    }
    NBTTagCompound tag = stack.getTagCompound();
    return tag == null || !tag.hasKey(SELECTED_PANEL_KEY, Constants.NBT.TAG_LONG)
        ? null
        : BlockPos.fromLong(tag.getLong(SELECTED_PANEL_KEY));
  }

  /**
   * Remembers a panel on the stack, or forgets it when given null.
   */
  static void setSelectedPanel(ItemStack stack, BlockPos panelPos, World world) {
    if (stack == null || stack.isEmpty()) {
      return;
    }
    NBTTagCompound tag = stack.hasTagCompound() ? stack.getTagCompound() : new NBTTagCompound();
    if (panelPos == null) {
      tag.removeTag(SELECTED_PANEL_KEY);
      tag.removeTag(SELECTED_DIMENSION_KEY);
    } else {
      tag.setLong(SELECTED_PANEL_KEY, panelPos.toLong());
      tag.setInteger(SELECTED_DIMENSION_KEY, world.provider.getDimension());
    }
    stack.setTagCompound(tag);
  }

  /**
   * Why the linker's selection cannot be used in this world, or {@code null} if it can. Asked before
   * the selected position is looked up, because looking it up on the server loads the chunk and
   * would generate one that was never there.
   */
  static String selectionProblem(ItemStack stack, World world) {
    BlockPos selected = getSelectedPanel(stack);
    if (selected == null) {
      return "No panel selected!";
    }
    if (!isSelectedIn(stack.getTagCompound(), world.provider.getDimension())) {
      return "The selected panel is in another dimension. Click one here first.";
    }
    if (!world.isRemote && !world.isBlockLoaded(selected)
        && !(world.isValid(selected) && world.getWorldBorder().contains(selected)
        && world.getChunkProvider().isChunkGeneratedAt(selected.getX() >> 4,
        selected.getZ() >> 4))) {
      return "There is no panel at the selected position. Click one first.";
    }
    return null;
  }

  /** Whether a linker's tag selects something in a dimension. */
  static boolean isSelectedIn(NBTTagCompound tag, int dimension) {
    return !tag.hasKey(SELECTED_DIMENSION_KEY, Constants.NBT.TAG_INT)
        || tag.getInteger(SELECTED_DIMENSION_KEY) == dimension;
  }

  /**
   * The zone a linker stamps on every link it makes (#335): 0, the general zone, until it is
   * cycled with a right-click in the air.
   *
   * @param stack the linker
   *
   * @return its zone, 0-8
   *
   * @since 2026.11
   */
  public static int getZone(ItemStack stack) {
    NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
    return tag == null ? FireAlarmZones.GENERAL : FireAlarmZones.clamp(tag.getInteger(ZONE_KEY));
  }

  static void setZone(ItemStack stack, int zone) {
    if (stack == null || stack.isEmpty()) {
      return;
    }
    NBTTagCompound tag = stack.hasTagCompound() ? stack.getTagCompound() : new NBTTagCompound();
    int z = FireAlarmZones.clamp(zone);
    if (z == FireAlarmZones.GENERAL) {
      tag.removeTag(ZONE_KEY);
    } else {
      tag.setInteger(ZONE_KEY, z);
    }
    stack.setTagCompound(tag);
  }

  /**
   * @return the panel most recently selected by any player holding a linker, or null
   *
   * @deprecated The selection belongs to the stack, not to the item: this answers with whoever
   *     clicked a panel last, which on a server is not necessarily the player asking. Kept working
   *     so that consumers built against 2026.08.07 do not break. Use
   *     {@link #getSelectedPanel(ItemStack)}, which every caller can reach -- the stack is in hand
   *     wherever this is asked.
   * @since 2026.08.07
   */
  @Deprecated
  public BlockPos getSelectedPanel() {
    return lastSelectedPanelPos;
  }

  @Override
  public EnumActionResult onItemUse(EntityPlayer player,
      World worldIn,
      BlockPos pos,
      EnumHand hand,
      EnumFacing facing,
      float hitX,
      float hitY,
      float hitZ) {
    if (!player.canPlayerEdit(pos, facing, player.getHeldItem(hand))) {
      return EnumActionResult.FAIL;
    }
    IBlockState state = worldIn.getBlockState(pos);
    ItemStack heldStack = player.getHeldItem(hand);
    String problem = selectionProblem(heldStack, worldIn);
    BlockPos alarmPanelPos = problem == null ? getSelectedPanel(heldStack) : null;
    if (!worldIn.isRemote && alarmPanelPos != null && !worldIn.isBlockLoaded(alarmPanelPos)) {
      // A far panel is loaded to record the link; let it go again at the end of the tick
      FireAlarmChunkKeeper.releaseLater(worldIn,
          new net.minecraft.util.math.ChunkPos(alarmPanelPos));
    }

    // Sneak-click unlinks: on a fire alarm panel it drops every device of that panel's that has
    // gone missing (they cannot be clicked, being gone); on a device it leaves the selected panel
    if (player.isSneaking() && unlink(worldIn, player, pos, state, alarmPanelPos)) {
      return EnumActionResult.SUCCESS;
    }

    // Emergency Services controllers (station alerting, warning sirens) are selected the way a
    // panel is, and offered each device clicked after.
    if (state.getBlock() instanceof ILinkedDeviceController.ControllerBlock
        && worldIn.getTileEntity(pos) instanceof ILinkedDeviceController) {
      setSelectedPanel(heldStack, pos, worldIn);
      if (!worldIn.isRemote) {
        player.sendMessage(new TextComponentString("Linking to the "
            + ((ILinkedDeviceController) worldIn.getTileEntity(pos)).describe() + " at ("
            + pos.getX() + "," + pos.getY() + "," + pos.getZ() + ")"));
      }
      return EnumActionResult.SUCCESS;
    }
    if (alarmPanelPos != null
        && worldIn.getTileEntity(alarmPanelPos) instanceof ILinkedDeviceController) {
      ILinkedDeviceController controller =
          (ILinkedDeviceController) worldIn.getTileEntity(alarmPanelPos);
      ILinkedDeviceController.LinkResult result = controller.link(state.getBlock(), pos);
      if (!worldIn.isRemote) {
        String where = controller.describe() + " at (" + alarmPanelPos.getX() + ","
            + alarmPanelPos.getY() + "," + alarmPanelPos.getZ() + ")";
        player.sendMessage(new TextComponentString(
            result == ILinkedDeviceController.LinkResult.LINKED ? "Linked to the " + where
                : result == ILinkedDeviceController.LinkResult.ALREADY_LINKED
                    ? "Already linked to the " + where
                    : "That is not something the " + where + " drives"));
      }
      return EnumActionResult.SUCCESS;
    }

    // A NAC booster: clicked, it becomes the selection, and is linked to the panel that was
    // selected; with a booster selected, appliances clicked are linked to it
    if (state.getBlock() instanceof BlockFireAlarmNacBooster) {
      if (!worldIn.isRemote) {
        linkBooster(worldIn, player, heldStack, pos, alarmPanelPos);
      }
      return EnumActionResult.SUCCESS;
    }
    if (alarmPanelPos != null
        && worldIn.getTileEntity(alarmPanelPos) instanceof TileEntityFireAlarmNacBooster
        && !(state.getBlock() instanceof BlockFireAlarmControlPanel)) {
      TileEntityFireAlarmNacBooster booster =
          (TileEntityFireAlarmNacBooster) worldIn.getTileEntity(alarmPanelPos);
      String where = "NAC booster at " + describe(alarmPanelPos);
      if (state.getBlock() instanceof AbstractBlockFireAlarmSounder) {
        int zone = getZone(heldStack);
        int wasZone = booster.getApplianceZone(pos);
        TileEntityFireAlarmNacBooster.LinkResult result = booster.linkAppliance(pos, zone);
        if (!worldIn.isRemote) {
          String to = where + ", " + FireAlarmZones.describeZone(zone);
          player.sendMessage(new TextComponentString(
              result == TileEntityFireAlarmNacBooster.LinkResult.LINKED
                  ? "Successfully linked to the " + to
                  : result == TileEntityFireAlarmNacBooster.LinkResult.MOVED_FROM_PANEL
                      ? "Moved from the panel's own circuit to the " + to
                      : result == TileEntityFireAlarmNacBooster.LinkResult.REZONED
                          ? "Moved from " + FireAlarmZones.describeZone(wasZone) + " to the " + to
                          : "Already linked to the " + to));
        }
        return EnumActionResult.SUCCESS;
      }
      if (state.getBlock() instanceof AbstractBlockFireAlarmActivator
          || state.getBlock() instanceof IFireAlarmPanelFollower
          || state.getBlock() instanceof CsmFireAlarmLink.Follower) {
        if (!worldIn.isRemote) {
          player.sendMessage(new TextComponentString("The " + where + " drives horns, strobes "
              + "and speakers only; select the fire alarm control panel to link this"));
        }
        return EnumActionResult.SUCCESS;
      }
    }

    // A residential alarm with no panel selected starts, or joins, a home system of its own
    if (state.getBlock() instanceof BlockResidentialAlarm
        && !(alarmPanelPos != null
        && worldIn.getTileEntity(alarmPanelPos) instanceof TileEntityFireAlarmControlPanel)) {
      if (!worldIn.isRemote) {
        linkResidential(worldIn, player, heldStack, pos, alarmPanelPos);
      }
      return EnumActionResult.SUCCESS;
    }

    // Save panel location if click on panel
    if (state.getBlock() instanceof BlockFireAlarmControlPanel) {
      setSelectedPanel(heldStack, pos, worldIn);
      lastSelectedPanelPos = pos;
      if (!worldIn.isRemote) {
        player.sendMessage(new TextComponentString("Linking to fire alarm control panel at " +
            "(" +
            pos.getX() +
            "," +
            pos.getY() +
            "," +
            pos.getZ() +
            ")"));
      }
      return EnumActionResult.SUCCESS;
    }

    // Link alarm to panel if panel selected and alarm clicked
    if (alarmPanelPos != null &&
        worldIn.getTileEntity(alarmPanelPos) instanceof TileEntityFireAlarmControlPanel) {
      TileEntityFireAlarmControlPanel fireAlarmControlPanel
          = (TileEntityFireAlarmControlPanel) worldIn.getTileEntity(alarmPanelPos);

      if (state.getBlock() instanceof CsmFireAlarmLink.Follower) {
        // Another module's block that follows a panel (a fare gate, a station gate): it keeps
        // the panel and looks at it through Core, as a door holder does.
        boolean linked = ((CsmFireAlarmLink.Follower) state.getBlock())
            .followFireAlarmPanel(worldIn, pos, alarmPanelPos);
        if (!worldIn.isRemote) {
          player.sendMessage(new TextComponentString((linked ? "Now following" : "Already following")
              + " fire alarm control panel at (" + alarmPanelPos.getX() + ","
              + alarmPanelPos.getY() + "," + alarmPanelPos.getZ() + ")"));
        }
        return EnumActionResult.SUCCESS;
      } else if (state.getBlock() instanceof IFireAlarmPanelFollower) {
        // A door holder or annunciator: it keeps the panel it follows and looks at it; the panel
        // keeps no list of them.
        TileEntity followerTe = worldIn.getTileEntity(pos);
        if (followerTe instanceof TileEntityFireAlarmSensor) {
          TileEntityFireAlarmSensor.LinkResult result =
              ((TileEntityFireAlarmSensor) followerTe).setLinkedPanelPos(alarmPanelPos);
          if (!worldIn.isRemote) {
            String panelDescription = "fire alarm control panel at (" + alarmPanelPos.getX()
                + "," + alarmPanelPos.getY() + "," + alarmPanelPos.getZ() + ")";
            player.sendMessage(new TextComponentString(
                result == TileEntityFireAlarmSensor.LinkResult.ALREADY_LINKED
                    ? "Already following " + panelDescription
                    : "Now following " + panelDescription));
          }
        }
        return EnumActionResult.SUCCESS;
      } else if (state.getBlock() instanceof AbstractBlockFireAlarmSounder) {
        // Every link is stamped with the linker's zone (#335); clicking a linked appliance with
        // another zone moves it into that zone
        int zone = getZone(heldStack);
        boolean wasLinked = fireAlarmControlPanel.isLinkedAppliance(pos);
        int wasZone = fireAlarmControlPanel.getApplianceZone(pos);
        if (!wasLinked && fireAlarmControlPanel.isApplianceListFull()) {
          if (!worldIn.isRemote) {
            player.sendMessage(new TextComponentString("The " + describePanel(alarmPanelPos)
                + " has all the " + TileEntityFireAlarmControlPanel.MAX_APPLIANCES
                + " appliances it takes; link this one to a NAC booster"));
          }
          return EnumActionResult.SUCCESS;
        }
        if (fireAlarmControlPanel.addLinkedAlarm(pos, zone)) {
          fireAlarmControlPanel.afterBulkLink();
        }
        // An appliance moves back from one of this panel's NAC boosters, so it sounds once
        for (BlockPos boosterPos : fireAlarmControlPanel.getLinkedBoosters()) {
          if (worldIn.isBlockLoaded(boosterPos)) {
            TileEntity boosterTe = worldIn.getTileEntity(boosterPos);
            if (boosterTe instanceof TileEntityFireAlarmNacBooster) {
              ((TileEntityFireAlarmNacBooster) boosterTe).removeLinkedAlarm(pos);
            }
          }
        }
        if (!worldIn.isRemote) {
          String circuit = state.getBlock() instanceof AbstractBlockFireAlarmSounderVoiceEvac
              ? "voice evac circuit" : "main circuit";
          String where = circuit + " of fire alarm control panel at (" + alarmPanelPos.getX()
              + "," + alarmPanelPos.getY() + "," + alarmPanelPos.getZ() + "), "
              + FireAlarmZones.describeZone(zone);
          player.sendMessage(new TextComponentString(!wasLinked
              ? "Successfully linked to " + where
              : wasZone != zone ? "Moved from " + FireAlarmZones.describeZone(wasZone) + " to "
                  + where
                  : "Already linked to " + where));
        }
        return EnumActionResult.SUCCESS;
      } else if (state.getBlock() instanceof AbstractBlockFireAlarmActivator) {
        TileEntity tileEntityAtClickedPos = worldIn.getTileEntity(pos);
        if (tileEntityAtClickedPos instanceof TileEntityFireAlarmSensor) {
          linkInitiatingDevice(worldIn, player, (TileEntityFireAlarmSensor) tileEntityAtClickedPos,
              pos, alarmPanelPos, getZone(heldStack));
        }

        return EnumActionResult.SUCCESS;
      }
    } else {
      if (!worldIn.isRemote) {
        player.sendMessage(new TextComponentString(problem != null ? problem
            : "No panel selected!"));
      }
    }
    return EnumActionResult.FAIL;
  }

  /**
   * Points an initiating device at a panel in a zone, indexes it there and says what happened.
   * A residential alarm leaves any home system of alarms it was on: the panel is its system now.
   */
  static void linkInitiatingDevice(World world, EntityPlayer player,
      TileEntityFireAlarmSensor sensor, BlockPos pos, BlockPos panelPos, int zone) {
    TileEntityFireAlarmSensor.LinkResult result = sensor.relinkTo(world, panelPos);
    boolean zoneChanged = sensor.setZone(zone);
    sensor.setInterconnectGroup(null);

    // Index the device on the panel too. The device stores which panel it reports to; the
    // panel needs the reverse to reach its devices when it is reset.
    TileEntity tileEntityAtPanelPos = world.getTileEntity(panelPos);
    if (tileEntityAtPanelPos instanceof TileEntityFireAlarmControlPanel) {
      TileEntityFireAlarmControlPanel panel = (TileEntityFireAlarmControlPanel) tileEntityAtPanelPos;
      panel.addLinkedInitiatingDevice(pos);
      if (zoneChanged) {
        // the panel reads the zone off the device; a strobe or a residential alarm moved to
        // another zone joins or leaves the alarm at the next tick
        panel.afterBulkLink();
      }
    }

    if (!world.isRemote) {
      String panelDescription = "alarm control panel at (" + panelPos.getX() + ","
          + panelPos.getY() + "," + panelPos.getZ() + "), " + FireAlarmZones.describeZone(zone);
      // Every outcome is reported. A device that was already linked used to be refused in
      // silence, which was indistinguishable from the click not registering.
      if (result == TileEntityFireAlarmSensor.LinkResult.RELINKED) {
        player.sendMessage(new TextComponentString("Moved activator to " + panelDescription));
      } else if (result == TileEntityFireAlarmSensor.LinkResult.ALREADY_LINKED) {
        player.sendMessage(new TextComponentString(zoneChanged
            ? "Moved activator to " + panelDescription
            : "Activator is already linked to " + panelDescription));
      } else {
        player.sendMessage(new TextComponentString(
            "Successfully linked activator to " + panelDescription));
      }
    }
  }

  /**
   * A linker click on a residential alarm with no panel selected (#335). With nothing (or not
   * another alarm) selected, the alarm becomes the selection: the home system starts from it.
   * With another alarm selected, this one joins that alarm's system: its panel if it has one,
   * otherwise its interconnect group, which is created, keyed by the selected alarm's position,
   * if it had none.
   */
  private static void linkResidential(World world, EntityPlayer player, ItemStack stack,
      BlockPos pos, BlockPos selectedPos) {
    TileEntity clickedTe = world.getTileEntity(pos);
    if (!(clickedTe instanceof TileEntityFireAlarmSensor)) {
      return;
    }
    TileEntityFireAlarmSensor clicked = (TileEntityFireAlarmSensor) clickedTe;
    TileEntity selectedTe = selectedPos == null ? null : world.getTileEntity(selectedPos);
    boolean selectedIsAlarm = selectedPos != null && !selectedPos.equals(pos)
        && world.getBlockState(selectedPos).getBlock() instanceof BlockResidentialAlarm
        && selectedTe instanceof TileEntityFireAlarmSensor;
    if (!selectedIsAlarm) {
      setSelectedPanel(stack, pos, world);
      player.sendMessage(new TextComponentString("Interconnecting smoke and CO alarms with the "
          + "alarm at " + describe(pos) + ". Click each other alarm in the home; sneak-click the "
          + "air when done."));
      return;
    }
    TileEntityFireAlarmSensor head = (TileEntityFireAlarmSensor) selectedTe;
    BlockPos headPanel = head.getLinkedPanelPos(world);
    if (headPanel != null && world.getTileEntity(headPanel) instanceof TileEntityFireAlarmControlPanel) {
      // The selected alarm reports to a panel, so this one does too
      linkInitiatingDevice(world, player, clicked, pos, headPanel, head.getZone());
      return;
    }
    BlockPos group = head.getInterconnectGroup();
    if (group == null) {
      group = selectedPos;
      head.setInterconnectGroup(group);
    }
    // An alarm leaving a panel for a group of alarms is unlinked from the panel
    BlockPos oldPanel = clicked.getLinkedPanelPos(world);
    if (oldPanel != null) {
      clicked.clearLinkedPanel();
      TileEntity oldPanelTe = world.getTileEntity(oldPanel);
      if (oldPanelTe instanceof TileEntityFireAlarmControlPanel) {
        ((TileEntityFireAlarmControlPanel) oldPanelTe).removeLinkedInitiatingDevice(pos);
      }
    }
    boolean changed = clicked.setInterconnectGroup(group);
    player.sendMessage(new TextComponentString((changed ? "Interconnected with" : "Already "
        + "interconnected with") + " the alarm at " + describe(selectedPos) + " ("
        + ResidentialInterconnect.memberCount(world, group) + " alarms in this home)"));
  }

  private static String describe(BlockPos pos) {
    return "(" + pos.getX() + "," + pos.getY() + "," + pos.getZ() + ")";
  }

  /**
   * A linker click on a NAC booster: with a fire alarm panel selected, the booster is linked to
   * it; either way the booster becomes the selection, so the appliances clicked next are linked
   * to it.
   */
  static void linkBooster(World world, EntityPlayer player, ItemStack stack, BlockPos pos,
      BlockPos selectedPos) {
    TileEntity te = world.getTileEntity(pos);
    if (!(te instanceof TileEntityFireAlarmNacBooster)) {
      return;
    }
    TileEntityFireAlarmNacBooster booster = (TileEntityFireAlarmNacBooster) te;
    TileEntity selected = selectedPos == null ? null : world.getTileEntity(selectedPos);
    String text;
    if (selected instanceof TileEntityFireAlarmControlPanel) {
      TileEntityFireAlarmSensor.LinkResult result =
          booster.linkToPanel((TileEntityFireAlarmControlPanel) selected);
      text = (result == TileEntityFireAlarmSensor.LinkResult.ALREADY_LINKED ? "Already linked"
          : result == TileEntityFireAlarmSensor.LinkResult.RELINKED ? "Moved" : "Linked")
          + " the NAC booster to the " + describePanel(selectedPos) + ". ";
    } else {
      BlockPos follows = booster.getLinkedPanelPos();
      text = follows == null ? "This NAC booster has no panel: select one, then click it. "
          : "This NAC booster follows the " + describePanel(follows) + ". ";
    }
    setSelectedPanel(stack, pos, world);
    player.sendMessage(new TextComponentString(text + "Linking appliances to the NAC booster at "
        + describe(pos) + "."));
  }

  /**
   * Handles a sneak-click. Returns {@code false} to let the click fall through to linking, which
   * is what happens with nothing selected.
   */
  private boolean unlink(World world, EntityPlayer player, BlockPos pos, IBlockState state,
      BlockPos panelPos) {
    TileEntity clicked = world.getTileEntity(pos);
    // A residential alarm on a home system of alarms leaves it
    if (state.getBlock() instanceof BlockResidentialAlarm
        && clicked instanceof TileEntityFireAlarmSensor
        && ((TileEntityFireAlarmSensor) clicked).getInterconnectGroup() != null) {
      ((TileEntityFireAlarmSensor) clicked).setInterconnectGroup(null);
      if (!world.isRemote) {
        player.sendMessage(new TextComponentString(
            "Disconnected this alarm from the other alarms in the home"));
      }
      return true;
    }
    // A NAC booster: off the selected panel if it follows it, else its missing appliances go
    if (clicked instanceof TileEntityFireAlarmNacBooster) {
      TileEntityFireAlarmNacBooster booster = (TileEntityFireAlarmNacBooster) clicked;
      String text;
      if (panelPos != null && panelPos.equals(booster.getLinkedPanelPos())) {
        booster.clearLinkedPanel();
        TileEntity panelTe = world.getTileEntity(panelPos);
        if (panelTe instanceof TileEntityFireAlarmControlPanel) {
          ((TileEntityFireAlarmControlPanel) panelTe).removeLinkedBooster(pos);
        }
        text = "Unlinked the NAC booster from the " + describePanel(panelPos);
      } else {
        int removed = booster.removeMissingAppliances();
        text = removed == 0 ? "No missing appliances on this NAC booster"
            : "Unlinked " + removed + " missing appliance" + (removed == 1 ? "" : "s")
                + " from this NAC booster";
      }
      if (!world.isRemote) {
        player.sendMessage(new TextComponentString(text));
      }
      return true;
    }
    // With a NAC booster selected, an appliance leaves it
    if (panelPos != null && !(state.getBlock() instanceof BlockFireAlarmControlPanel)
        && world.getTileEntity(panelPos) instanceof TileEntityFireAlarmNacBooster) {
      boolean removed = ((TileEntityFireAlarmNacBooster) world.getTileEntity(panelPos))
          .removeLinkedAlarm(pos);
      if (!world.isRemote) {
        player.sendMessage(new TextComponentString((removed ? "Unlinked from the "
            : "Not linked to the ") + "NAC booster at " + describe(panelPos)));
      }
      return true;
    }
    // With a station alert or siren controller selected, a device leaves it
    if (panelPos != null && !(state.getBlock() instanceof BlockFireAlarmControlPanel)
        && !(state.getBlock() instanceof ILinkedDeviceController.ControllerBlock)
        && world.getTileEntity(panelPos) instanceof ILinkedDeviceController) {
      ILinkedDeviceController controller = (ILinkedDeviceController) world.getTileEntity(panelPos);
      boolean removed = controller.unlink(pos);
      if (!world.isRemote) {
        player.sendMessage(new TextComponentString((removed ? "Unlinked from the "
            : "Not linked to the ") + controller.describe() + " at " + describe(panelPos)));
      }
      return true;
    }
    if (state.getBlock() instanceof BlockFireAlarmControlPanel
        && clicked instanceof TileEntityFireAlarmControlPanel) {
      int removed = ((TileEntityFireAlarmControlPanel) clicked).removeMissingDevices();
      if (!world.isRemote) {
        String where = describePanel(pos);
        player.sendMessage(new TextComponentString(removed == 0
            ? "No missing devices on the " + where
            : "Unlinked " + removed + " missing device" + (removed == 1 ? "" : "s")
                + " from the " + where));
      }
      return true;
    }
    if (panelPos == null
        || !(world.getTileEntity(panelPos) instanceof TileEntityFireAlarmControlPanel)) {
      return false;
    }
    TileEntityFireAlarmControlPanel panel =
        (TileEntityFireAlarmControlPanel) world.getTileEntity(panelPos);
    boolean removed = panel.removeLinkedAlarm(pos);
    if (clicked instanceof TileEntityFireAlarmSensor) {
      // A pull station, detector, door holder or annunciator keeps its own link to the panel
      TileEntityFireAlarmSensor device = (TileEntityFireAlarmSensor) clicked;
      if (panelPos.equals(device.getLinkedPanelPos(world))) {
        device.clearLinkedPanel();
        removed = true;
      }
      removed |= panel.removeLinkedInitiatingDevice(pos);
    }
    if (!world.isRemote) {
      player.sendMessage(new TextComponentString(
          (removed ? "Unlinked from the " : "Not linked to the ") + describePanel(panelPos)));
    }
    return true;
  }

  private static String describePanel(BlockPos pos) {
    return "fire alarm control panel at (" + pos.getX() + "," + pos.getY() + "," + pos.getZ()
        + ")";
  }

  /**
   * Whether the player is looking at a block within reach. The game also offers a right-click to
   * the item after a block click that did nothing on the client, and what a click in the air does
   * must not follow from that.
   */
  boolean aimsAtBlock(World world, EntityPlayer player) {
    RayTraceResult hit = rayTrace(world, player, false);
    return hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK;
  }

  /**
   * Sneaking and right-clicking the air forgets the selected panel.
   * <p>
   * Needed because the selection now persists. It used to live on the item instance, which is to say
   * in memory, so restarting the game cleared it for everybody whether they wanted that or not --
   * there was nothing to forget and no way to ask. On the stack it survives being put down and
   * logged out with, so a linker carried from one building to the next would otherwise keep pointing
   * at a panel across the map, and the next click would wire a sounder to the wrong building.
   */
  @Override
  public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer player,
      EnumHand hand) {
    ItemStack heldStack = player.getHeldItem(hand);
    // Only in the air: a device unlinked from a panel the client has not loaded looks like a click
    // that did nothing there, and must not lose the selection too
    if (player.isSneaking() && getSelectedPanel(heldStack) != null
        && !aimsAtBlock(worldIn, player)) {
      setSelectedPanel(heldStack, null, worldIn);
      if (!worldIn.isRemote) {
        player.sendMessage(new TextComponentString("Cleared the selected fire alarm control panel"));
      }
      return new ActionResult<>(EnumActionResult.SUCCESS, heldStack);
    }
    // A plain right-click in the air cycles the zone the next links get (#335)
    if (!player.isSneaking()) {
      if (!aimsAtBlock(worldIn, player)) {
        int zone = FireAlarmZones.next(getZone(heldStack));
        setZone(heldStack, zone);
        if (!worldIn.isRemote) {
          player.sendStatusMessage(new TextComponentString("Linker zone: "
              + FireAlarmZones.describeZone(zone)
              + (zone == FireAlarmZones.GENERAL ? ", sounds for every zone" : "")), true);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, heldStack);
      }
    }
    return super.onItemRightClick(worldIn, player, hand);
  }

  /**
   * Says which panel this particular linker is holding. Worth stating now that the selection is per
   * stack: with one shared selection there was nothing a player could usefully be told, since the
   * answer belonged to whoever clicked last rather than to the tool in their hand.
   */
  @Override
  public void addInformation(ItemStack itemstack, World world, List<String> list,
      ITooltipFlag flag) {
    super.addInformation(itemstack, world, list, flag);
    list.add("Link fire alarm appliances to a fire alarm control panel");
    list.add("Sneak-click a device to unlink it from the selected panel");
    list.add("Sneak-click a panel to unlink its missing devices");
    list.add("Right-click the air to change the zone");
    list.add("Click a smoke or CO alarm, then the others, to interconnect a home");
    list.add("Click a NAC booster after its panel, then the appliances it drives");
    list.add("Zone: " + FireAlarmZones.describeZone(getZone(itemstack)));
    BlockPos selected = getSelectedPanel(itemstack);
    list.add(selected == null
        ? "No panel selected"
        : "Panel selected at (" + selected.getX() + "," + selected.getY() + "," + selected.getZ()
            + ")");
  }

  /**
   * Retrieves the registry name of the item.
   *
   * @return The registry name of the item.
   *
   * @since 1.0
   */
  @Override
  public String getItemRegistryName() {
    return "firealarmlinker";
  }
}
