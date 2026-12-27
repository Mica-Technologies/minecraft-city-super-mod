package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.codeutils.AbstractItem;
import com.micatechnologies.minecraft.csm.codeutils.CsmLinkerSelection;
import com.micatechnologies.minecraft.csm.trafficaccessories.BlockRadarSpeedSign;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityRadarSpeedSign;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.DetectionBoxes;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.ITrafficSignalSensor;
import java.util.List;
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
 * Sensor zone configuration tool item. Allows players to define the 3D detection zone for a
 * traffic light sensor by selecting the sensor block and two opposing corners of the zone.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class ItemSensorZoneTool extends AbstractItem implements ICsmSignalTool {

  /** Each player's sensor, with the zone being drawn (1 to 4) as its mode. */
  private final CsmLinkerSelection sensorSelection = new CsmLinkerSelection();
  private final CsmLinkerSelection corner1Selection = new CsmLinkerSelection();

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
    // Sneak + right-click a sensor opens its configuration GUI (zone status / clear, and aim angle
    // for angled sensors). Handled before the server-only body below: openGui dispatches the client
    // GUI, and returning SUCCESS on both sides keeps the normal zone-selection logic from also
    // firing on a sneak click.
    if (player.isSneaking()
        && worldIn.getBlockState(pos).getBlock() instanceof ITrafficSignalSensor) {
      if (worldIn.isRemote) {
        player.openGui(Csm.instance, 19, worldIn, pos.getX(), pos.getY(), pos.getZ());
      }
      return EnumActionResult.SUCCESS;
    }
    if (!worldIn.isRemote) {
      IBlockState state = worldIn.getBlockState(pos);
      if (state.getBlock() instanceof ITrafficSignalSensor
          || state.getBlock() instanceof BlockRadarSpeedSign) {
        sensorSelection.select(player, pos, 1);
        corner1Selection.clear(player);
        player.sendMessage(new TextComponentString("Selected sensor at position: [" +
            pos.getX() +
            ", " +
            pos.getY() +
            ", " +
            pos.getZ() +
            "]. " +
            "Please select corner #1 of sensor search " +
            "box!"));

        return EnumActionResult.SUCCESS;
      }

      BlockPos sensorPos = sensorSelection.get(player);
      BlockPos corner1Pos = corner1Selection.get(player);
      if (sensorPos == null) {
        player.sendMessage(
            new TextComponentString("Please select a sensor to begin configuration!"));
      } else if (player.isSneaking()) {
        // Increment mode
        int newMode = sensorSelection.getMode(player, 1) + 1;
        if (newMode > 4) {
          newMode = 1;
        }

        // Update mode
        sensorSelection.select(player, sensorPos, newMode);

        player.sendMessage(
            new TextComponentString("Configuring sensor detection zone: " + getModeName(player)));

        return EnumActionResult.SUCCESS;
      } else if (corner1Pos == null) {
        corner1Selection.select(player, pos);
        player.sendMessage(new TextComponentString(
            "Search box corner 1 set to: [" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                + "]."));

        return EnumActionResult.SUCCESS;
      } else {
        BlockPos corner2Pos = pos;
        if (corner1Pos.getY() > corner2Pos.getY()) {
          corner1Pos = corner1Pos.add(0, 4, 0);
        } else {
          corner2Pos = corner2Pos.add(0, 4, 0);
        }
        if (!DetectionBoxes.isAllowed(sensorPos, corner1Pos, corner2Pos)) {
          player.sendMessage(new TextComponentString("That search box is too large or too far from "
              + "the sensor. A side can be up to " + DetectionBoxes.MAX_EDGE
              + " blocks, within " + DetectionBoxes.MAX_DISTANCE + " blocks of the sensor. "
              + "Nothing was changed; please select corner #1 again."));
          corner1Selection.clear(player);
          return EnumActionResult.SUCCESS;
        }
        player.sendMessage(new TextComponentString(
            "Search box corner 2 set to: [" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                + "]."));

        try {
          TileEntity tileEntity =
              worldIn.isBlockLoaded(sensorPos) ? worldIn.getTileEntity(sensorPos) : null;
          if (!worldIn.isBlockLoaded(sensorPos)) {
            player.sendMessage(new TextComponentString("The selected sensor is too far away to be "
                + "programmed from here. Nothing was changed."));
          } else if (tileEntity instanceof TileEntityRadarSpeedSign) {
            // A radar sign has one zone, not four, so the lane mode does not apply to it.
            boolean radarOverwrote = ((TileEntityRadarSpeedSign) tileEntity)
                .setZoneCorners(corner1Pos, corner2Pos);
            player.sendMessage(new TextComponentString(
                "The selected search box corners have been applied to the radar speed sign's "
                    + "detection zone successfully."
                    + (radarOverwrote ? " (Replaced previous search box)" : "")));
          } else if (tileEntity instanceof TileEntityTrafficSignalSensor) {
            TileEntityTrafficSignalSensor tileEntityTrafficSignalSensor
                = (TileEntityTrafficSignalSensor) tileEntity;
            // A zone is made of up to MAX_BOXES_PER_ZONE boxes, so each box drawn is added to
            // the mode's zone rather than replacing it. Boxes are removed (last first) or
            // cleared from the sensor's configuration GUI.
            TileEntityTrafficSignalSensor.ZoneType zoneType = getZoneType(player);
            int boxNumber = tileEntityTrafficSignalSensor.addBox(zoneType, corner1Pos,
                corner2Pos);
            if (boxNumber == TileEntityTrafficSignalSensor.ADD_REFUSED_FULL) {
              player.sendMessage(new TextComponentString("The " + getModeName(player)
                  + " detection zone already has "
                  + TileEntityTrafficSignalSensor.MAX_BOXES_PER_ZONE
                  + " search boxes, the most it can hold. Sneak + right-click the sensor to "
                  + "remove a box or clear the zone first."));
            } else if (boxNumber == TileEntityTrafficSignalSensor.ADD_REFUSED_DUPLICATE) {
              player.sendMessage(new TextComponentString("The " + getModeName(player)
                  + " detection zone already has that search box; nothing was added."));
            } else {
              player.sendMessage(
                  new TextComponentString("The selected search box has been added to the "
                      + "following sensor detection zone successfully: " + getModeName(player)
                      + " (box " + boxNumber + " of "
                      + TileEntityTrafficSignalSensor.MAX_BOXES_PER_ZONE + ")"));
            }

          } else {
            player.sendMessage(
                new TextComponentString("The selected traffic signal sensor did not " +
                    "respond to programming. Please " +
                    "replace the sensor and try again!"));

          }
        } catch (Exception e) {
          player.sendMessage(new TextComponentString("An error occurred while programming the " +
              "selected traffic signal sensor. Please " +
              "replace the sensor and try again!"));

        }

        corner1Selection.clear(player);
      }
    }

    return EnumActionResult.SUCCESS;
  }

  public String getModeName(EntityPlayer player) {
    int currentMode = sensorSelection.getMode(player, 1);

    // Get mode name string
    String modeName = "";
    if (currentMode == 1) {
      modeName = "Standard Lane(s) (Through)";
    } else if (currentMode == 2) {
      modeName = "Left Turn Lane(s)";
    } else if (currentMode == 3) {
      modeName = "Protected Lane(s) (Bus/Train/Bike)";
    } else if (currentMode == 4) {
      modeName = "Right Turn Lane(s)";
    }

    return modeName;
  }

  /** @return the sensor zone type the player's current mode draws into. */
  private TileEntityTrafficSignalSensor.ZoneType getZoneType(EntityPlayer player) {
    int currentMode = sensorSelection.getMode(player, 1);
    if (currentMode == 2) {
      return TileEntityTrafficSignalSensor.ZoneType.LEFT;
    } else if (currentMode == 3) {
      return TileEntityTrafficSignalSensor.ZoneType.PROTECTED;
    } else if (currentMode == 4) {
      return TileEntityTrafficSignalSensor.ZoneType.RIGHT;
    }
    return TileEntityTrafficSignalSensor.ZoneType.STANDARD;
  }

  @Override
  public void addInformation(ItemStack itemstack, World world, List<String> list,
      ITooltipFlag flag) {
    super.addInformation(itemstack, world, list, flag);
    list.add("Configure detection zones on traffic signal sensors (Standard, Left, Right, Protected).");
    list.add("Each box drawn adds to the zone, up to "
        + TileEntityTrafficSignalSensor.MAX_BOXES_PER_ZONE + " boxes per zone.");
    list.add("Also programs the detection zone of a radar speed feedback sign.");
    list.add("Sneak + right-click a sensor to open its configuration GUI"
        + " (remove the last box, or clear a zone).");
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
    return "ewsignallinker";
  }
}
