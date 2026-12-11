package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.DeviceTilt;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Server-side handler for {@link SensorConfigPacket}. Validates the tile entity and applies the
 * requested {@link SensorConfigAction}: clearing a detection zone or removing its last box, or
 * stepping the sensor's tilt ({@link DeviceTilt}).
 */
public class SensorConfigPacketHandler implements IMessageHandler<SensorConfigPacket, IMessage> {

  @Override
  public IMessage onMessage(SensorConfigPacket message, MessageContext ctx) {
    EntityPlayerMP player = ctx.getServerHandler().player;
    player.server.addScheduledTask(() -> {
      if (!CsmPacketUtils.canPlayerReach(player, message.getPos())) {
        return;
      }
      World world = player.world;
      TileEntity te = world.getTileEntity(message.getPos());
      if (!(te instanceof TileEntityTrafficSignalSensor)) {
        return;
      }

      int ordinal = message.getActionOrdinal();
      if (ordinal < 0 || ordinal >= SensorConfigAction.values().length) {
        return;
      }

      TileEntityTrafficSignalSensor sensor = (TileEntityTrafficSignalSensor) te;
      switch (SensorConfigAction.values()[ordinal]) {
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
          applyTilt(world, message.getPos(), TrafficSignalBodyTilt.NONE);
          break;
        case ANGLE_LEFT:
          applyTilt(world, message.getPos(), TrafficSignalBodyTilt.RIGHT_ANGLE);
          break;
        case ANGLE_RIGHT:
          applyTilt(world, message.getPos(), TrafficSignalBodyTilt.LEFT_ANGLE);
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
          stepTilt(world, message.getPos(), false);
          break;
        case TILT_NEXT:
          stepTilt(world, message.getPos(), true);
          break;
      }
    });
    return null;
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
