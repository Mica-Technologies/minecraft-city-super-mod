package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.DeviceTilt;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Server-side handler for {@link SensorConfigPacket}. Validates the tile entity and applies the
 * requested {@link SensorConfigAction}: clearing a detection zone or removing its last box, or
 * stepping the sensor's tilt ({@link DeviceTilt}).
 */
public class SensorConfigPacketHandler
    extends CsmBlockPacketHandler<SensorConfigPacket, TileEntityTrafficSignalSensor> {

  public SensorConfigPacketHandler() {
    super(TileEntityTrafficSignalSensor.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityTrafficSignalSensor sensor,
      SensorConfigPacket packet) {
    SensorConfigAction action = packet.getAction(SensorConfigAction.values());
    if (action == null) {
      return;
    }
    switch (action) {
      case CLEAR_STANDARD:
        sensor.clearStandardZone();
        break;
      case CLEAR_LEFT:
        sensor.clearLeftZone();
        break;
      case CLEAR_RIGHT:
        sensor.clearRightZone();
        break;
      case CLEAR_PROTECTED:
        sensor.clearProtectedZone();
        break;
      case CLEAR_ALL:
        sensor.clearAllZones();
        break;
      // The older angle buttons: none, and the 45 degree models (left is +45, RIGHT_ANGLE)
      case ANGLE_NONE:
        applyTilt(player.world, packet.getPos(), TrafficSignalBodyTilt.NONE);
        break;
      case ANGLE_LEFT:
        applyTilt(player.world, packet.getPos(), TrafficSignalBodyTilt.RIGHT_ANGLE);
        break;
      case ANGLE_RIGHT:
        applyTilt(player.world, packet.getPos(), TrafficSignalBodyTilt.LEFT_ANGLE);
        break;
      case REMOVE_LAST_STANDARD:
        sensor.removeLastBox(TileEntityTrafficSignalSensor.ZoneType.STANDARD);
        break;
      case REMOVE_LAST_LEFT:
        sensor.removeLastBox(TileEntityTrafficSignalSensor.ZoneType.LEFT);
        break;
      case REMOVE_LAST_RIGHT:
        sensor.removeLastBox(TileEntityTrafficSignalSensor.ZoneType.RIGHT);
        break;
      case REMOVE_LAST_PROTECTED:
        sensor.removeLastBox(TileEntityTrafficSignalSensor.ZoneType.PROTECTED);
        break;
      case TILT_PREVIOUS:
        stepTilt(player.world, packet.getPos(), false);
        break;
      case TILT_NEXT:
        stepTilt(player.world, packet.getPos(), true);
        break;
    }
  }

  /** Sets the tilt of a sensor that has one, re-rendering and syncing it. */
  private static void applyTilt(World world, BlockPos pos, TrafficSignalBodyTilt tilt) {
    Block block = world.getBlockState(pos).getBlock();
    if (block instanceof DeviceTilt.Tiltable
        && ((DeviceTilt.Tiltable) block).getTiltPivot() != null) {
      ((DeviceTilt.Tiltable) block).setTilt(world, pos, tilt);
    }
  }

  /** Steps the tilt one place along the heads' angle order. */
  private static void stepTilt(World world, BlockPos pos, boolean next) {
    Block block = world.getBlockState(pos).getBlock();
    if (block instanceof DeviceTilt.Tiltable) {
      TrafficSignalBodyTilt now = ((DeviceTilt.Tiltable) block).getTilt(world, pos);
      applyTilt(world, pos, next ? now.getNextTilt() : now.getPreviousTilt());
    }
  }
}
