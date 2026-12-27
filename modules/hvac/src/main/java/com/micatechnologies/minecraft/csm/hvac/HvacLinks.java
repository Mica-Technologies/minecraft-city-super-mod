package com.micatechnologies.minecraft.csm.hvac;

import java.util.Iterator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Keeps each linked device on one thermostat's list. Two thermostats running the same unit or
 * zone would undo each other's work every second.
 *
 * <p>A thermostat's list and the device's own {@link IHvacLinkedDevice#getOwnerPos() owner} can
 * disagree: the thermostat it was taken from may have been unloaded at the time, and worlds from
 * before devices kept an owner may list one twice. The device's word wins.</p>
 *
 * @since 2026.12
 */
final class HvacLinks {

  /** What a thermostat does with a device on its list. */
  enum Claim {
    /** It is this thermostat's. */
    OWN,
    /** It is nobody's, or its owner is gone or no longer lists it: take it. */
    TAKE,
    /** Its owner is not loaded, so whose it is cannot be told: leave it alone for now. */
    SKIP,
    /** It is another thermostat's: take it off this list. */
    DROP
  }

  private HvacLinks() {
  }

  /**
   * Decides what {@code self} does with a device it lists.
   *
   * @param self        the thermostat asking
   * @param owner       the device's owner, or null
   * @param ownerLoaded whether the owner's position is loaded
   * @param ownerLists  whether a thermostat is there that lists the device
   */
  static Claim claim(BlockPos self, @Nullable BlockPos owner, boolean ownerLoaded,
      boolean ownerLists) {
    if (self.equals(owner)) {
      return Claim.OWN;
    }
    if (owner == null) {
      return Claim.TAKE;
    }
    return !ownerLoaded ? Claim.SKIP : ownerLists ? Claim.DROP : Claim.TAKE;
  }

  /** The loaded thermostat at {@code pos}, or null. */
  @Nullable
  static TileEntityHvacThermostatBase thermostatAt(World world, @Nullable BlockPos pos) {
    TileEntity te = pos != null && world.isBlockLoaded(pos) ? world.getTileEntity(pos) : null;
    return te instanceof TileEntityHvacThermostatBase ? (TileEntityHvacThermostatBase) te : null;
  }

  /** Whether a loaded thermostat at {@code owner} lists the device at {@code device}. */
  static boolean lists(World world, @Nullable BlockPos owner, BlockPos device) {
    TileEntityHvacThermostatBase t = thermostatAt(world, owner);
    return t != null && t.lists(device);
  }

  /**
   * Goes through the devices a thermostat found on one of its lists this step, leaving only its
   * own in {@code found} and taking another thermostat's off {@code linked}.
   */
  static <T extends TileEntity & IHvacLinkedDevice> void keepOwn(World world,
      TileEntityHvacThermostatBase self, List<BlockPos> linked, List<T> found) {
    for (Iterator<T> it = found.iterator(); it.hasNext(); ) {
      T device = it.next();
      BlockPos owner = device.getOwnerPos();
      if (self.getPos().equals(owner)) {
        continue;
      }
      boolean loaded = owner != null && world.isBlockLoaded(owner);
      switch (claim(self.getPos(), owner, loaded,
          loaded && lists(world, owner, device.getPos()))) {
        case TAKE:
          // A vent with no link was unlinked by hand, or built new where a linked one stood;
          // either way it waits for a click.
          if (owner != null || !(device instanceof TileEntityHvacVentRelay)) {
            device.setOwnerPos(self.getPos());
          }
          break;
        case DROP:
          linked.remove(device.getPos());
          self.markDirty();
          it.remove();
          break;
        case SKIP:
          it.remove();
          break;
        default:
          break;
      }
    }
  }

  /** Makes {@code self} the device's owner, taking it off its previous owner's list. */
  static void take(World world, BlockPos self, BlockPos devicePos, IHvacLinkedDevice device) {
    BlockPos owner = device.getOwnerPos();
    if (owner != null && !owner.equals(self)) {
      TileEntityHvacThermostatBase previous = thermostatAt(world, owner);
      if (previous != null) {
        previous.forget(devicePos);
      }
    }
    device.setOwnerPos(self);
  }

  /**
   * Clears the owner of the device at {@code devicePos} if it is loaded and belongs to
   * {@code self}.
   *
   * @return the device, if it was cleared
   */
  @Nullable
  static IHvacLinkedDevice release(World world, BlockPos self, BlockPos devicePos) {
    TileEntity te = world.isBlockLoaded(devicePos) ? world.getTileEntity(devicePos) : null;
    if (!(te instanceof IHvacLinkedDevice)
        || !self.equals(((IHvacLinkedDevice) te).getOwnerPos())) {
      return null;
    }
    ((IHvacLinkedDevice) te).setOwnerPos(null);
    return (IHvacLinkedDevice) te;
  }
}
