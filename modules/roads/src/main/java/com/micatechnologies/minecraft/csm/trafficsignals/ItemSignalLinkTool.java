package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.AbstractItem;
import com.micatechnologies.minecraft.csm.codeutils.CsmLinkerSelection;
import com.micatechnologies.minecraft.csm.trafficaccessories.BlockLaneControlController;
import com.micatechnologies.minecraft.csm.trafficaccessories.BlockLaneControlSignal;
import com.micatechnologies.minecraft.csm.trafficaccessories.BlockPreemptBeacon;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityLaneControlController;
import com.micatechnologies.minecraft.csm.trafficaccessories.AbstractBlockSignalBackplate;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableCrosswalkAccessory;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.ITrafficSignalSensor;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerCircuit;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/**
 * Signal link tool item. Allows players to link traffic signal components (signal heads,
 * crosswalk signals, sensors, APS buttons) to a specific circuit on a traffic signal controller.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class ItemSignalLinkTool extends AbstractItem implements ICsmSignalTool {

  /** Each player's signal controller, with the circuit number being linked to as its mode. */
  private final CsmLinkerSelection signalSelection = new CsmLinkerSelection();
  /**
   * Each player's lane control controller, with the group index as its mode. Lane control is a
   * separate subject, so the two selections coexist.
   */
  private final CsmLinkerSelection laneSelection = new CsmLinkerSelection();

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
    if (!worldIn.isRemote) {
      IBlockState state = worldIn.getBlockState(pos);
      Block clickedBlock = state.getBlock();

      // Resolve backplate clicks to the signal behind them
      if (clickedBlock instanceof AbstractBlockSignalBackplate) {
        BlockPos signalPos = AbstractBlockSignalBackplate.findSignalBehind(worldIn, pos);
        if (signalPos != null) {
          pos = signalPos;
          state = worldIn.getBlockState(pos);
        } else {
          player.sendMessage(
              new TextComponentString("Backplate not connected to a configurable signal."));
          return EnumActionResult.FAIL;
        }
      }

      // Lane control is its own subject and its own targets, so it is resolved before the
      // signal controller flow rather than threaded through it.
      if (state.getBlock() instanceof BlockLaneControlController) {
        int group = player.isSneaking()
            ? laneSelection.getMode(player, 0) + 1
            : 0;
        TileEntity laneTe = worldIn.getTileEntity(pos);
        int groupCount = laneTe instanceof TileEntityLaneControlController
            ? ((TileEntityLaneControlController) laneTe).getGroups().size()
            : 0;
        if (groupCount == 0) {
          player.sendMessage(new TextComponentString(
              "That lane control controller has no groups yet. Open it and add one first."));
          return EnumActionResult.SUCCESS;
        }
        if (group >= groupCount) {
          group = 0;
        }
        laneSelection.select(player, pos, group);
        player.sendMessage(new TextComponentString(
            "Linking to lane control group " + (group + 1) + " of " + groupCount
                + " at (" + pos.getX() + "," + pos.getY() + "," + pos.getZ() + ")."
                + " Sneak-click the controller to change group."));
        return EnumActionResult.SUCCESS;
      }
      if (state.getBlock() instanceof BlockLaneControlSignal) {
        BlockPos lanePos = laneSelection.get(player);
        if (lanePos == null) {
          player.sendMessage(
              new TextComponentString("No lane control controller has been selected."));
          return EnumActionResult.SUCCESS;
        }
        TileEntity laneTe = getLoadedTile(worldIn, lanePos);
        if (!(laneTe instanceof TileEntityLaneControlController)) {
          player.sendMessage(new TextComponentString(
              "Unable to link! Lost connection to the selected lane control controller."));
          return EnumActionResult.SUCCESS;
        }
        TileEntityLaneControlController controller = (TileEntityLaneControlController) laneTe;
        int group = laneSelection.getMode(player, 0);
        if (player.isSneaking()) {
          boolean removed = controller.unlinkSignal(pos);
          player.sendMessage(new TextComponentString(removed
              ? "Lane control signal unlinked."
              : "That lane control signal was not linked to this controller."));
        } else {
          boolean linked = controller.linkSignal(group, pos);
          player.sendMessage(new TextComponentString(linked
              ? "Lane control signal linked to group " + (group + 1) + "."
              : "That lane control signal is already in group " + (group + 1) + "."));
        }
        return EnumActionResult.SUCCESS;
      }

      // Everything below links to, or unlinks from, a signal controller.
      if (BlockTrafficSignalController.refusesConfiguring(player)) {
        return EnumActionResult.FAIL;
      }

      final BlockPos signalControllerPos = signalSelection.get(player);
      final int circuitLinkIndex = resolveCircuit(worldIn, signalControllerPos,
          signalSelection.getMode(player, 1));
      // Sneak-click a signal controller with a lane control controller selected: the lane
      // controller follows that junction's running pattern (again to stop). A plain click still
      // selects the signal controller, as it always has.
      if (state.getBlock() instanceof BlockTrafficSignalController && player.isSneaking()
          && laneSelection.get(player) != null) {
        TileEntity laneTe = getLoadedTile(worldIn, laneSelection.get(player));
        if (laneTe instanceof TileEntityLaneControlController) {
          TileEntityLaneControlController lane = (TileEntityLaneControlController) laneTe;
          boolean stop = pos.equals(lane.getFollowedController());
          lane.setFollowedController(stop ? null : pos);
          // Name the lane controller: it stays selected from whenever it was last clicked.
          BlockPos lanePos = lane.getPos();
          String which = "The lane control controller at (" + lanePos.getX() + ","
              + lanePos.getY() + "," + lanePos.getZ() + ")";
          player.sendMessage(new TextComponentString(stop
              ? which + " follows its own clock again."
              : which + " now follows this signal controller's running pattern (pattern 1 ="
                  + " AM Peak column, and so on). Sneak-click again to stop."));
          return EnumActionResult.SUCCESS;
        }
      }
      if (state.getBlock() instanceof BlockTrafficSignalController) {
        signalSelection.select(player, pos, 1);
        player.sendMessage(new TextComponentString("Linking to signal controller at " +
            "(" +
            pos.getX() +
            "," +
            pos.getY() +
            "," +
            pos.getZ() +
            ")"));

        return EnumActionResult.SUCCESS;
      } else if (state.getBlock() instanceof BlockTrafficSignalPatternSwitch) {
        if (signalControllerPos == null) {
          player.sendMessage(new TextComponentString("No signal controller has been selected."));
          return EnumActionResult.SUCCESS;
        }
        TileEntity tileEntity = getLoadedTile(worldIn, signalControllerPos);
        if (!(tileEntity instanceof TileEntityTrafficSignalController)) {
          player.sendMessage(new TextComponentString(
              "Unable to link switch! The selected controller is gone or too far away."));
          return EnumActionResult.SUCCESS;
        }
        TileEntityTrafficSignalController controller =
            (TileEntityTrafficSignalController) tileEntity;
        String at = " signal controller at (" + signalControllerPos.getX() + ","
            + signalControllerPos.getY() + "," + signalControllerPos.getZ() + ")";
        if (player.isSneaking()) {
          player.sendMessage(new TextComponentString(controller.unlinkPatternSwitch(pos)
              ? "Pattern select switch unlinked from" + at
              : "That pattern select switch is not linked to" + at));
        } else {
          player.sendMessage(new TextComponentString(controller.linkPatternSwitch(pos)
              ? "Pattern select switch connected to" + at
              + ". Set the pattern it selects on the controller's COORD screen."
              : "Pattern select switch is already connected to" + at
                  + " (or the controller has its fill of switches)"));
        }
        return EnumActionResult.SUCCESS;
      } else if (signalControllerPos == null &&
          (state.getBlock() instanceof AbstractBlockControllableSignal ||
              state.getBlock() instanceof ITrafficSignalSensor ||
              state.getBlock() instanceof BlockOverheightDetectionSensor ||
              state.getBlock() instanceof BlockPreemptDetector ||
              state.getBlock() instanceof BlockPreemptBeacon)) {

        player.sendMessage(new TextComponentString("No signal controller has been selected."));

        return EnumActionResult.SUCCESS;
      } else if (signalControllerPos != null &&
          (state.getBlock() instanceof ITrafficSignalSensor ||
              state.getBlock() instanceof BlockOverheightDetectionSensor ||
              state.getBlock() instanceof BlockPreemptDetector ||
              state.getBlock() instanceof BlockPreemptBeacon) &&
          !player.isSneaking()) {

        TileEntity tileEntity = getLoadedTile(worldIn, signalControllerPos);
        if (tileEntity instanceof TileEntityTrafficSignalController) {
          TileEntityTrafficSignalController tileEntityTrafficSignalController
              = (TileEntityTrafficSignalController) tileEntity;
          // A preemption beacon is a light the controller drives; everything else here is a
          // sensor it reads.
          boolean beacon = state.getBlock() instanceof BlockPreemptBeacon;
          boolean linked = tileEntityTrafficSignalController.linkDevice(pos,
              beacon ? AbstractBlockControllableSignal.SIGNAL_SIDE.PREEMPT_INDICATOR
                  : AbstractBlockControllableSignal.SIGNAL_SIDE.NA_SENSOR,
              circuitLinkIndex);

          if (linked) {
            player.sendMessage(new TextComponentString(
                (state.getBlock() instanceof BlockPreemptDetector ? "Preempt detector"
                    : beacon ? "Preemption beacon" : "Sensor") + " connected to circuit " +
                circuitLinkIndex +
                " of signal controller at " +
                "(" +
                signalControllerPos.getX() +
                "," +
                signalControllerPos.getY() +
                "," +
                signalControllerPos.getZ() +
                ")"));
          } else {
            sayNotLinked(player, tileEntityTrafficSignalController, pos);
          }
        } else {
          player.sendMessage(new TextComponentString(
              "Unable to link sensor! The selected controller is gone or too far away."));

        }

        return EnumActionResult.SUCCESS;
      } else if (signalControllerPos != null &&
          (state.getBlock() instanceof ITrafficSignalSensor ||
              state.getBlock() instanceof BlockOverheightDetectionSensor ||
              state.getBlock() instanceof BlockPreemptDetector ||
              state.getBlock() instanceof BlockPreemptBeacon) &&
          player.isSneaking()) {

        TileEntity tileEntity = getLoadedTile(worldIn, signalControllerPos);
        if (tileEntity instanceof TileEntityTrafficSignalController) {
          TileEntityTrafficSignalController tileEntityTrafficSignalController
              = (TileEntityTrafficSignalController) tileEntity;
          boolean removed = tileEntityTrafficSignalController.unlinkDevice(pos);

          player.sendMessage(new TextComponentString((removed
              ? "Sensor unlinked from signal controller at "
              : "That sensor is not linked to the selected signal controller at ") +
              "(" +
              signalControllerPos.getX() +
              "," +
              signalControllerPos.getY() +
              "," +
              signalControllerPos.getZ() +
              ")"));

        } else {
          player.sendMessage(new TextComponentString(
              "Unable to unlink sensor! The selected controller is gone or too far away."));

        }

        return EnumActionResult.SUCCESS;
      } else if (signalControllerPos != null &&
          state.getBlock() instanceof AbstractBlockControllableSignal &&
          !player.isSneaking()) {
        AbstractBlockControllableSignal signalBlock =
            (AbstractBlockControllableSignal) state.getBlock();

        TileEntity tileEntity = getLoadedTile(worldIn, signalControllerPos);
        if (tileEntity instanceof TileEntityTrafficSignalController) {
          TileEntityTrafficSignalController tileEntityTrafficSignalController
              = (TileEntityTrafficSignalController) tileEntity;
          boolean linked = tileEntityTrafficSignalController.linkDevice(pos,
              signalBlock.getSignalSide(worldIn,
                  pos),
              circuitLinkIndex);

          if (linked &&
              (signalBlock instanceof BlockControllableCrosswalkLeftMount ||
                  signalBlock instanceof BlockControllableCrosswalkRightMount ||
                  signalBlock instanceof BlockControllableCrosswalkMount ||
                  signalBlock instanceof BlockControllableCrosswalkMount90Deg)) {
            player.sendMessage(new TextComponentString("Crosswalk light connected to circuit " +
                circuitLinkIndex +
                " of signal controller at " +
                "(" +
                signalControllerPos.getX() +
                "," +
                signalControllerPos.getY() +
                "," +
                signalControllerPos.getZ() +
                ")"));
          } else if (linked
              && signalBlock instanceof BlockControllableTrafficSignalTrainController) {
            player.sendMessage(new TextComponentString(
                "Train locking rail controller connected to circuit " +
                    circuitLinkIndex +
                    " of signal controller at " +
                    "(" +
                    signalControllerPos.getX() +
                    "," +
                    signalControllerPos.getY() +
                    "," +
                    signalControllerPos.getZ() +
                    ")"));
          } else if (linked
              && signalBlock instanceof AbstractBlockControllableCrosswalkAccessory) {
            player.sendMessage(new TextComponentString("Crosswalk accessory connected to circuit " +
                circuitLinkIndex +
                " of signal controller at " +
                "(" +
                signalControllerPos.getX() +
                "," +
                signalControllerPos.getY() +
                "," +
                signalControllerPos.getZ() +
                ")"));
          } else if (linked) {
            player.sendMessage(new TextComponentString("Signal connected to circuit " +
                circuitLinkIndex +
                " of signal controller at " +
                "(" +
                signalControllerPos.getX() +
                "," +
                signalControllerPos.getY() +
                "," +
                signalControllerPos.getZ() +
                ")"));
          } else {
            sayNotLinked(player, tileEntityTrafficSignalController, pos);
          }
        } else {
          player.sendMessage(new TextComponentString(
              "Unable to link device! The selected controller is gone or too far away."));

        }

        return EnumActionResult.SUCCESS;
      } else if (signalControllerPos != null &&
          state.getBlock() instanceof AbstractBlockControllableSignal &&
          player.isSneaking()) {
        AbstractBlockControllableSignal signalBlock =
            (AbstractBlockControllableSignal) state.getBlock();

        TileEntity tileEntity = getLoadedTile(worldIn, signalControllerPos);
        if (tileEntity instanceof TileEntityTrafficSignalController) {
          TileEntityTrafficSignalController tileEntityTrafficSignalController
              = (TileEntityTrafficSignalController) tileEntity;
          boolean removed = tileEntityTrafficSignalController.unlinkDevice(pos);

          // If unlinked, change device state to off. A signal another controller runs is left alone.
          if (removed) {
            AbstractBlockControllableSignal.changeSignalColor(worldIn, pos,
                AbstractBlockControllableSignal.SIGNAL_OFF);
          }

          if (removed &&
              (signalBlock instanceof BlockControllableCrosswalkLeftMount ||
                  signalBlock instanceof BlockControllableCrosswalkRightMount ||
                  signalBlock instanceof BlockControllableCrosswalkMount ||
                  signalBlock instanceof BlockControllableCrosswalkMount90Deg)) {
            player.sendMessage(
                new TextComponentString("Crosswalk light unlinked from signal controller" +
                    " " +
                    "at " +
                    "(" +
                    signalControllerPos.getX() +
                    "," +
                    signalControllerPos.getY() +
                    "," +
                    signalControllerPos.getZ() +
                    ")"));
          } else if (removed
              && signalBlock instanceof BlockControllableTrafficSignalTrainController) {
            player.sendMessage(new TextComponentString(
                "Train locking rail controller unlinked from signal controller at " +
                    "(" +
                    signalControllerPos.getX() +
                    "," +
                    signalControllerPos.getY() +
                    "," +
                    signalControllerPos.getZ() +
                    ")"));
          } else if (removed
              && signalBlock instanceof AbstractBlockControllableCrosswalkAccessory) {
            player.sendMessage(new TextComponentString(
                "Crosswalk accessory unlinked from signal controller at " +
                    "(" +
                    signalControllerPos.getX() +
                    "," +
                    signalControllerPos.getY() +
                    "," +
                    signalControllerPos.getZ() +
                    ")"));
          } else if (removed) {
            player.sendMessage(
                new TextComponentString("Signal unlinked from signal controller at " +
                    "(" +
                    signalControllerPos.getX() +
                    "," +
                    signalControllerPos.getY() +
                    "," +
                    signalControllerPos.getZ() +
                    ")"));
          } else {
            player.sendMessage(new TextComponentString(
                "That device is not linked to the selected signal controller at (" +
                    signalControllerPos.getX() +
                    "," +
                    signalControllerPos.getY() +
                    "," +
                    signalControllerPos.getZ() +
                    ")"));
          }
        } else {
          player.sendMessage(new TextComponentString(
              "Unable to unlink device! The selected controller is gone or too far away."));

        }

        return EnumActionResult.SUCCESS;
      } else {
        if (signalControllerPos != null) {
          TileEntity tileEntity = getLoadedTile(worldIn, signalControllerPos);
          if (tileEntity instanceof TileEntityTrafficSignalController) {
            TileEntityTrafficSignalController tileEntityTrafficSignalController
                = (TileEntityTrafficSignalController) tileEntity;

            int circuitCount = tileEntityTrafficSignalController.getSignalCircuitCount();
            int newIndex = circuitLinkIndex > circuitCount ? 1 : circuitLinkIndex + 1;
            signalSelection.select(player, signalControllerPos, newIndex);
            player.sendMessage(new TextComponentString("Linking to circuit #" + newIndex
                + (newIndex > circuitCount ? " (new)" : "")));

          } else {
            player.sendMessage(new TextComponentString(
                "Cannot change circuit until a signal controller has been selected!"));

          }
        } else {
          player.sendMessage(new TextComponentString(
              "Cannot change circuit until a signal controller has been selected!"));

        }
        return EnumActionResult.SUCCESS;
      }
    }
    return EnumActionResult.SUCCESS;
  }

  /**
   * The circuit a link will really go to: the controller adds circuits one at a time, so a
   * selected number past its next new circuit means that one.
   */
  private static int resolveCircuit(World world, BlockPos controllerPos, int circuitNumber) {
    TileEntity tileEntity = controllerPos == null ? null : getLoadedTile(world, controllerPos);
    return tileEntity instanceof TileEntityTrafficSignalController
        ? ((TileEntityTrafficSignalController) tileEntity).resolveCircuitNumber(circuitNumber)
        : circuitNumber;
  }

  /** The tile entity of a selected controller, or null if it is gone or its chunk is not loaded. */
  private static TileEntity getLoadedTile(World world, BlockPos pos) {
    return world.isBlockLoaded(pos) ? world.getTileEntity(pos) : null;
  }

  /** Tells the player why a device was not linked. */
  private static void sayNotLinked(EntityPlayer player,
      TileEntityTrafficSignalController controller, BlockPos pos) {
    String message = "That device cannot be linked to a signal controller.";
    int circuitNumber = 0;
    for (TrafficSignalControllerCircuit circuit : controller.getCircuits().getCircuits()) {
      circuitNumber++;
      if (circuit.isDeviceLinked(pos)) {
        message = "That device is already linked to circuit " + circuitNumber
            + " of this signal controller. Sneak-click it to unlink it first.";
        break;
      }
    }
    player.sendMessage(new TextComponentString(message));
  }

  @Override
  public void addInformation(ItemStack itemstack, World world, List<String> list,
      ITooltipFlag flag) {
    super.addInformation(itemstack, world, list, flag);
    list.add("Link signals, sensors, and crosswalks to controller circuits.");
    list.add("Click controller to select, click device to link.");
    list.add("Sneak + click to unlink. Click empty to change circuit.");
    list.add("Also links lane control signals to a lane control controller.");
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
    return "nssignallinker";

  }
}
