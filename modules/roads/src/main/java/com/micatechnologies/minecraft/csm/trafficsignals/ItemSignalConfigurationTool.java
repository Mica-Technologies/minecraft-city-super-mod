package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.codeutils.AbstractItem;
import com.micatechnologies.minecraft.csm.codeutils.CsmLinkerSelection;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import com.micatechnologies.minecraft.csm.trafficaccessories.AbstractBlockSignalBackplate;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalAPS;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.BlockTrafficSignalAPSEuro;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalSensor;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/**
 * Signal configuration tool item. Allows players to link and unlink traffic signal heads,
 * crosswalk signals, sensors, and APS buttons to a traffic signal controller.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class ItemSignalConfigurationTool extends AbstractItem implements ICsmSignalTool {

  private static final String NBT_MODE_KEY = "csm_tool_mode";

  private final CsmLinkerSelection overlapControllerSelection = new CsmLinkerSelection();
  private final CsmLinkerSelection overlapSourceSelection = new CsmLinkerSelection();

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
    ItemStack heldStack = player.getHeldItem(hand);

    // Resolve backplate clicks to the signal behind them
    if (worldIn.getBlockState(pos).getBlock() instanceof AbstractBlockSignalBackplate) {
      BlockPos signalPos = AbstractBlockSignalBackplate.findSignalBehind(worldIn, pos);
      if (signalPos != null) {
        pos = signalPos;
      } else if (!worldIn.isRemote && !player.isSneaking()) {
        player.sendMessage(
            new TextComponentString("Backplate not connected to a configurable signal."));
        return EnumActionResult.FAIL;
      }
    }

    // OPEN_GUI mode must run on client side (GuiScreen has no server Container)
    if (worldIn.isRemote && !player.isSneaking()
        && getMode(heldStack) == ItemSignalConfigurationToolMode.OPEN_GUI
        && worldIn.getBlockState(pos).getBlock() instanceof BlockTrafficSignalController
        && CsmPacketUtils.isOperatorOrCreative(player)) {
      // Open visual timeline editor (GUI ID 5)
      player.openGui(Csm.instance, 5, worldIn, pos.getX(), pos.getY(), pos.getZ());
      return EnumActionResult.SUCCESS;
    }
    if (!worldIn.isRemote) {
      IBlockState state = worldIn.getBlockState(pos);
      Block clickedBlock = state.getBlock();
      ItemSignalConfigurationToolMode mode = getMode(heldStack);

      if (!player.isSneaking() && clickedBlock instanceof BlockTrafficSignalController
          && BlockTrafficSignalController.refusesConfiguring(player)) {
        return EnumActionResult.FAIL;
      }

      // If sneaking, change mode
      EnumActionResult expectedResult = EnumActionResult.PASS;
      EnumActionResult result = EnumActionResult.FAIL;
      if (player.isSneaking()) {
        // Switch to next mode
        switchToNextMode(heldStack);

        // Notify player
        player.sendMessage(
            new TextComponentString("Mode changed to: " + getMode(heldStack).getFriendlyName()));

        // Mark result as success
        result = EnumActionResult.PASS;
      }
      // If in cycle signal colors mode, cycle signal color if clicked block is a signal
      else if (mode == ItemSignalConfigurationToolMode.CYCLE_SIGNAL_COLORS) {
        // Check if clicked block is a signal
        if (clickedBlock instanceof AbstractBlockControllableSignal) {
          // Cycle signal color
          AbstractBlockControllableSignal.cycleSignalColor(worldIn, pos, state);

          // Notify player
          player.sendMessage(new TextComponentString("Cycling traffic signal color/state!"));

          // Mark result as success
          result = EnumActionResult.PASS;
        }
      }
      // If in aps arrow direction change mode, change APS arrow direction if clicked block is an
      // aps crosswalk button
      else if (mode == ItemSignalConfigurationToolMode.CHANGE_APS_ARROW_DIRECTION) {
        // Check if clicked block is a sensor
        if (clickedBlock instanceof AbstractBlockTrafficSignalAPS) {
          // Get block object
          int arrowDirection =
              AbstractBlockTrafficSignalAPS.incrementArrowDirection(worldIn, pos, state);

          // Get direction string
          String direction = "";
          String oldDirection = "";
          switch (arrowDirection) {
            case 0:
              oldDirection = "NONE";
              direction = "LEFT";
              break;
            case 1:
              oldDirection = "LEFT";
              direction = "RIGHT";
              break;
            case 2:
              oldDirection = "RIGHT";
              direction = "BOTH";
              break;
            case 3:
              oldDirection = "BOTH";
              direction = "NONE";
              break;
          }

          // Notify player
          player.sendMessage(new TextComponentString("Changed APS arrow direction from " +
              oldDirection + " to " + direction + "!"));

          // Mark result as success
          result = EnumActionResult.PASS;
        }
      }
      // In sign plate mode, move a US push button on to its next sign plate
      else if (mode == ItemSignalConfigurationToolMode.CHANGE_APS_SIGN_PLATE) {
        if (clickedBlock instanceof AbstractBlockTrafficSignalAPS
            && !(clickedBlock instanceof BlockTrafficSignalAPSEuro)) {
          PushButtonPlate plate =
              AbstractBlockTrafficSignalAPS.cyclePlate(worldIn, pos, state);
          if (plate != null) {
            player.sendMessage(new TextComponentString(
                "Push button sign plate: " + plate.getFriendlyName()));
            // A street-name plate opens the name editor, filled with the button's name: the
            // cycle ran here, so the server tells the client when (a screen with no container
            // can only be opened there)
            if (plate.isStreetName() && player instanceof EntityPlayerMP
                && !(player instanceof net.minecraftforge.common.util.FakePlayer)) {
              CsmRoads.NETWORK.sendTo(new PushButtonStreetNameEditPacket(pos),
                  (EntityPlayerMP) player);
            }
          }
          result = EnumActionResult.PASS;
        }
      }
      // If in re-orient sensor mode, re-orient sensor if clicked block is a sensor
      else if (mode == ItemSignalConfigurationToolMode.REORIENT_SENSOR) {
        // Check if clicked block is a sensor
        if (clickedBlock instanceof AbstractBlockTrafficSignalSensor
            || (clickedBlock instanceof BlockPreemptDetector
            && !(clickedBlock instanceof BlockPreemptDetectorPole))) {
          // Re-orient sensor (the two share AbstractBlockRotatableNSEW's FACING); its tilt stays
          worldIn.setBlockState(pos, state.withProperty(AbstractBlockTrafficSignalSensor.FACING,
              player.getHorizontalFacing().getOpposite()));

          // Notify player
          player.sendMessage(new TextComponentString("Re-oriented traffic signal sensor!"));

          // Mark result as success
          result = EnumActionResult.PASS;
        } else if (clickedBlock instanceof BlockPreemptDetectorPole) {
          // Its facing is the side of the pole it clamps to; the tilt aims it instead
          player.sendMessage(new TextComponentString("A pole-mounted preempt detector faces "
              + "away from its pole; aim it with the Signal Head Config Tool's Cycle Body Tilt."));
          result = EnumActionResult.PASS;
        }
      }
      // If in a mode that changes one of the controller's settings, move the setting on if clicked
      // block is a controller
      else if (getControllerSetting(mode) != null) {
        TileEntity tileEntity = worldIn.getTileEntity(pos);
        if (tileEntity instanceof TileEntityTrafficSignalController) {
          SignalControllerConfigAction setting = getControllerSetting(mode);
          // A typed time that is not in the list goes on to the second value, as if from the first
          String newValue = setting.step((TileEntityTrafficSignalController) tileEntity, 1);
          player.sendMessage(new TextComponentString(
              "Set traffic signal controller " + setting.getToolName() + " to " + newValue));
          result = EnumActionResult.PASS;
        }
      }
      // If in clear controller faults mode, clear controller faults if clicked block is a
      // controller
      else if (mode == ItemSignalConfigurationToolMode.CLEAR_CONTROLLER_FAULTS) {
        TileEntity tileEntity = worldIn.getTileEntity(pos);
        if (tileEntity instanceof TileEntityTrafficSignalController) {
          // Clear fault state from controller
          TileEntityTrafficSignalController tileEntityTrafficSignalController
              = (TileEntityTrafficSignalController) tileEntity;
          boolean isInFaultState = tileEntityTrafficSignalController.isInFaultState();
          String faultMessage = "";
          if (isInFaultState) {
            faultMessage = tileEntityTrafficSignalController.getCurrentFaultMessage();
            tileEntityTrafficSignalController.clearFaultState();
          }

          // Notify player
          // Controller in fault state
          if (isInFaultState) {
            player.sendMessage(new TextComponentString("Controller fault state has been reset."));
            player.sendMessage(
                new TextComponentString("Cleared controller fault message: " + faultMessage));
          }
          // Controller in non-fault state
          else {
            player.sendMessage(
                new TextComponentString("Controller is not in fault state. Unable to reset!"));
          }

          // Mark result as success
          result = EnumActionResult.PASS;
        }
      } else if (mode == ItemSignalConfigurationToolMode.CREATE_SIGNAL_OVERLAPS) {
        BlockPos controllerPos = overlapControllerSelection.get(player);
        BlockPos overlapSourcePos = overlapSourceSelection.get(player);

        // Check if clicked block is a signal controller
        if (clickedBlock instanceof BlockTrafficSignalController) {
          // Store controller position
          overlapControllerSelection.select(player, pos);

          // Notify player
          player.sendMessage(new TextComponentString("Controller position set to " +
              pos +
              ". Click the overlap source signal " +
              "followed by the overlap target signal."));

          // Mark result as success
          result = EnumActionResult.PASS;
        }
        // Check if clicked block is a signal
        else if (clickedBlock instanceof AbstractBlockControllableSignal) {
          // Check if controller position is set
          if (controllerPos == null) {
            // Notify player
            player.sendMessage(new TextComponentString("Controller position not set. Click a " +
                "controller to begin configuring an " +
                "overlap."));

            // Mark result as success
            result = EnumActionResult.PASS;
          }
          // Check if overlap source position is set
          else if (overlapSourcePos == null) {
            // Store overlap source position
            overlapSourceSelection.select(player, pos);

            // Notify player
            player.sendMessage(new TextComponentString("Overlap source signal position set to " +
                pos +
                ". Click the overlap target signal."));

            // Mark result as success
            result = EnumActionResult.PASS;
          }
          // Check if overlap source position and target position are the same
          else if (overlapSourcePos.equals(pos)) {
            // Notify player
            player.sendMessage(new TextComponentString("Overlap target signal position cannot " +
                "be the same as source signal " +
                "position!"));
          }
          // Otherwise, create overlap on selected controller using source and target signal
          // positions
          else {
            // Get controller tile entity
            TileEntity tileEntity =
                worldIn.isBlockLoaded(controllerPos) ? worldIn.getTileEntity(controllerPos) : null;

            // Double-check that tile entity is controller
            if (tileEntity instanceof TileEntityTrafficSignalController) {
              TileEntityTrafficSignalController tileEntityTrafficSignalController
                  = (TileEntityTrafficSignalController) tileEntity;

              // The same pair again removes the overlap, which is the only way to undo one
              // without unlinking a signal
              if (tileEntityTrafficSignalController.removeOverlap(overlapSourcePos, pos)) {
                overlapSourceSelection.clear(player);
                player.sendMessage(new TextComponentString("Overlap removed on controller at " +
                    controllerPos +
                    " from source signal at " +
                    overlapSourcePos +
                    " to target signal at " +
                    pos));
              } else if (tileEntityTrafficSignalController.createOverlap(overlapSourcePos, pos)) {
                overlapSourceSelection.clear(player);

                // Notify player
                player.sendMessage(new TextComponentString("Overlap created on controller at " +
                    controllerPos +
                    " from source signal at " +
                    overlapSourcePos +
                    " to target signal at " +
                    pos));
              } else {
                boolean sourceLinked = tileEntityTrafficSignalController.getCircuits()
                    .isDeviceLinked(overlapSourcePos);
                if (!sourceLinked) {
                  // Every target would be refused with it, so start again from the source
                  overlapSourceSelection.clear(player);
                }

                // Notify player
                player.sendMessage(new TextComponentString("Unable to create overlap on " +
                    "controller at " +
                    controllerPos +
                    " from source signal at " +
                    overlapSourcePos +
                    " to target signal at " +
                    pos +
                    ". The " +
                    (sourceLinked ? "target" : "source") +
                    " signal is not linked to that controller."));
              }
            } else {
              player.sendMessage(new TextComponentString("Unable to create overlap. The " +
                  "controller at " +
                  controllerPos +
                  " is gone or too far away."));
            }

            // Mark result as success
            result = EnumActionResult.PASS;
          }
        }
        // If clicked block is not a signal or controller, reset the source signal
        else {
          overlapSourceSelection.clear(player);

          // Notify player
          player.sendMessage(new TextComponentString(
              "Overlap source signal position " + "has been reset. (Clicked non-signal "
                  + "block)"));

          // Mark result as success
          result = EnumActionResult.PASS;
        }
      } else if (mode == ItemSignalConfigurationToolMode.OPEN_GUI) {
        // The controller's editor is handled on the client side above. A US push button on a
        // street-name plate opens its name editor here, so a name can be changed without
        // cycling the plate round
        if (clickedBlock instanceof AbstractBlockTrafficSignalAPS
            && !(clickedBlock instanceof BlockTrafficSignalAPSEuro)
            && player instanceof EntityPlayerMP
            && !(player instanceof net.minecraftforge.common.util.FakePlayer)) {
          TileEntity te = worldIn.getTileEntity(pos);
          if (te instanceof TileEntityTrafficSignalAPS
              && ((TileEntityTrafficSignalAPS) te).getPlate().isStreetName()) {
            CsmRoads.NETWORK.sendTo(new PushButtonStreetNameEditPacket(pos),
                (EntityPlayerMP) player);
          }
        }
        result = EnumActionResult.PASS;
      } else {
        player.sendMessage(
            new TextComponentString("Not sure how we got here, but something has clearly" +
                " gone very wrong. Please report this bug!"));
        expectedResult = EnumActionResult.FAIL;
      }

      // Check if result is expected, and if not, notify player
      if (result != expectedResult) {
        player.sendMessage(new TextComponentString("Something went wrong. Please try again!"));
      }

      return result;
    } else {
      return EnumActionResult.SUCCESS;
    }
  }

  public static ItemSignalConfigurationToolMode getMode(ItemStack stack) {
    NBTTagCompound tag = stack.getTagCompound();
    if (tag != null && tag.hasKey(NBT_MODE_KEY)) {
      int ordinal = tag.getInteger(NBT_MODE_KEY);
      ItemSignalConfigurationToolMode[] values = ItemSignalConfigurationToolMode.values();
      if (ordinal >= 0 && ordinal < values.length) {
        return values[ordinal];
      }
    }
    return ItemSignalConfigurationToolMode.OPEN_GUI;
  }

  public static void switchToNextMode(ItemStack stack) {
    ItemSignalConfigurationToolMode current = getMode(stack);
    int next = (current.ordinal() + 1) % ItemSignalConfigurationToolMode.values().length;
    NBTTagCompound tag = stack.getTagCompound();
    if (tag == null) {
      tag = new NBTTagCompound();
      stack.setTagCompound(tag);
    }
    tag.setInteger(NBT_MODE_KEY, next);
  }

  /**
   * The controller setting a mode of the tool changes.
   *
   * @param mode the tool's mode
   *
   * @return the setting, or {@code null} if the mode does something else
   */
  static SignalControllerConfigAction getControllerSetting(ItemSignalConfigurationToolMode mode) {
    switch (mode) {
      case TOGGLE_CONTROLLER_NIGHTLY_FLASH_SETTING:
        return SignalControllerConfigAction.TOGGLE_NIGHTLY_FLASH;
      case TOGGLE_CONTROLLER_POWER_LOSS_FLASH_SETTING:
        return SignalControllerConfigAction.TOGGLE_POWER_LOSS_FLASH;
      case TOGGLE_CONTROLLER_OVERLAP_PEDESTRIAN_SIGNALS_SETTING:
        return SignalControllerConfigAction.TOGGLE_OVERLAP_PED_SIGNALS;
      case CYCLE_CONTROLLER_LPI_SETTING:
        return SignalControllerConfigAction.CYCLE_LPI_TIME;
      case CYCLE_CONTROLLER_YELLOW_TIME:
        return SignalControllerConfigAction.CYCLE_YELLOW_TIME;
      case CYCLE_CONTROLLER_ALL_RED_TIME:
        return SignalControllerConfigAction.CYCLE_ALL_RED_TIME;
      case CYCLE_CONTROLLER_FLASH_DONT_WALK_TIME:
        return SignalControllerConfigAction.CYCLE_FLASH_DONT_WALK_TIME;
      case CYCLE_CONTROLLER_DEDICATED_PED_SIGNAL_TIME:
        return SignalControllerConfigAction.CYCLE_DEDICATED_PED_SIGNAL_TIME;
      case CYCLE_CONTROLLER_MIN_GREEN_TIME:
        return SignalControllerConfigAction.CYCLE_MIN_GREEN_TIME;
      case CYCLE_CONTROLLER_MAX_GREEN_TIME:
        return SignalControllerConfigAction.CYCLE_MAX_GREEN_TIME;
      case CYCLE_CONTROLLER_MIN_GREEN_TIME_SECONDARY:
        return SignalControllerConfigAction.CYCLE_MIN_GREEN_TIME_SECONDARY;
      case CYCLE_CONTROLLER_MAX_GREEN_TIME_SECONDARY:
        return SignalControllerConfigAction.CYCLE_MAX_GREEN_TIME_SECONDARY;
      case TOGGLE_CONTROLLER_ALL_RED_FLASH:
        return SignalControllerConfigAction.TOGGLE_ALL_RED_FLASH;
      case CYCLE_CONTROLLER_RAMP_METER_NIGHT_MODE:
        return SignalControllerConfigAction.CYCLE_RAMP_METER_NIGHT_MODE;
      default:
        return null;
    }
  }

  @Override
  public void addInformation(ItemStack itemstack, World world, List<String> list,
      ITooltipFlag flag) {
    super.addInformation(itemstack, world, list, flag);
    list.add("Configure controller timing, toggles, signal colors,");
    list.add("sensor orientation, overlaps, and more.");
    list.add("Right-click to apply. Sneak + right-click to switch modes.");
    list.add("Current mode: " + getMode(itemstack).getFriendlyName());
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
    return "signalconfigurationtool";

  }
}
