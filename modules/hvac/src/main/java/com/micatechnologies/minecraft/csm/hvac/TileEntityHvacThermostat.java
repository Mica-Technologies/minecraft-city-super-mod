package com.micatechnologies.minecraft.csm.hvac;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;

/**
 * The primary thermostat: the controller of an HVAC system. It owns the system's heaters and
 * coolers and its zone thermostats, and may have vents of its own.
 *
 * <p>The control itself runs in {@link HvacSystemControl}, once a second, for the whole system at
 * once; this tile entity holds the links, the setpoints and the system's heating/cooling mode, and
 * shows what the control reports. See {@link TileEntityHvacThermostatBase}.</p>
 *
 * @author Mica Technologies
 * @since 2026.4
 */
public class TileEntityHvacThermostat extends TileEntityHvacThermostatBase {

  static final String NBT_LINKED_UNITS = "lU";
  static final String LEGACY_NBT_LINKED_UNITS = "linkedUnits";
  static final String NBT_LINKED_ZONES = "lZ";
  static final String LEGACY_NBT_LINKED_ZONES = "linkedZones";
  static final String NBT_SYSTEM_MODE = "sM";
  static final String NBT_LINKED_EXHAUST_FANS = "lX";
  static final String NBT_LAST_ACTIVE_MODE = "sA";
  /** How many zones are linked; in update tags only. */
  static final String NBT_ZONE_COUNT = "nZ";

  /** Positions of linked heaters/coolers. */
  private final List<BlockPos> linkedUnits = new ArrayList<>();

  /** Positions of linked zone thermostats. */
  private final List<BlockPos> linkedZones = new ArrayList<>();

  /** Positions of linked exhaust fans (#314). */
  private final List<BlockPos> linkedExhaustFans = new ArrayList<>();

  /** What the system is doing: {@link HvacStatus} mode. Saved, so a reload does not flap it. */
  int systemMode = HvacStatus.MODE_IDLE;

  /**
   * World tick the system entered {@link #systemMode}, or -1 before its first step since loading,
   * which counts from then.
   */
  transient long systemModeSince = -1;

  /** World tick since when the other mode has wanted more than the current one, or -1. */
  transient long otherModeSince = -1;

  /** The last non-idle mode, so the system does not reverse without a pause. Saved. */
  int lastActiveMode = HvacStatus.MODE_IDLE;

  /** On the client: the number of linked zones the server last sent. */
  private int syncedZones;

  @Override
  protected int anchorKind() {
    return ThermalAnchor.THERMOSTAT;
  }

  // region Units

  public boolean linkUnit(BlockPos unitPos) {
    if (linkedUnits.contains(unitPos)) {
      return false;
    }
    if (world != null) {
      TileEntity te = world.getTileEntity(unitPos);
      if (!(te instanceof TileEntityHvacHeater)) {
        return false;
      }
      HvacLinks.take(world, pos, unitPos, (TileEntityHvacHeater) te);
    }
    linkedUnits.add(unitPos.toImmutable());
    if (world != null && !world.isRemote) {
      markDirtySync(world, pos, true);
    }
    return true;
  }

  public boolean unlinkUnit(BlockPos unitPos) {
    boolean removed = linkedUnits.remove(unitPos);
    if (removed && world != null && !world.isRemote) {
      releaseUnit(unitPos);
      markDirtySync(world, pos, true);
    }
    return removed;
  }

  private void releaseUnit(BlockPos unitPos) {
    IHvacLinkedDevice unit = HvacLinks.release(world, pos, unitPos);
    if (unit instanceof TileEntityHvacHeater) {
      ((TileEntityHvacHeater) unit).applyOutput(0.0f);
    }
  }

  public List<BlockPos> getLinkedUnits() {
    return linkedUnits;
  }

  public int getLinkedUnitCount() {
    return linkedUnits.size();
  }

  /**
   * Farthest a vent may be linked: 30 blocks, or 100 with a rooftop unit in the system.
   */
  @Override
  public int getMaxVentLinkDistance() {
    int max = 30;
    for (BlockPos unitPos : linkedUnits) {
      if (world != null && world.isBlockLoaded(unitPos)) {
        TileEntity te = world.getTileEntity(unitPos);
        if (te instanceof IHvacUnit) {
          max = Math.max(max, ((IHvacUnit) te).getMaxVentLinkDistance());
        }
      }
    }
    return max;
  }

  // endregion

  // region Exhaust fans

  /**
   * Links an exhaust fan (#314): it then draws air out through the exhaust grilles of this
   * system, its own and its zones'.
   *
   * @return whether the link was made
   */
  public boolean linkExhaustFan(BlockPos fanPos) {
    if (linkedExhaustFans.contains(fanPos)) {
      return false;
    }
    if (world != null) {
      TileEntity te = world.getTileEntity(fanPos);
      if (!(te instanceof TileEntityHvacExhaustFan)) {
        return false;
      }
      HvacLinks.take(world, pos, fanPos, (TileEntityHvacExhaustFan) te);
    }
    linkedExhaustFans.add(fanPos.toImmutable());
    if (world != null && !world.isRemote) {
      markDirtySync(world, pos, true);
    }
    return true;
  }

  public boolean unlinkExhaustFan(BlockPos fanPos) {
    boolean removed = linkedExhaustFans.remove(fanPos);
    if (removed && world != null && !world.isRemote) {
      releaseExhaustFan(fanPos);
      markDirtySync(world, pos, true);
    }
    return removed;
  }

  private void releaseExhaustFan(BlockPos fanPos) {
    IHvacLinkedDevice fan = HvacLinks.release(world, pos, fanPos);
    if (fan instanceof TileEntityHvacExhaustFan) {
      ((TileEntityHvacExhaustFan) fan).applyExhaust(0.0f);
    }
  }

  public List<BlockPos> getLinkedExhaustFans() {
    return linkedExhaustFans;
  }

  public int getLinkedExhaustFanCount() {
    return linkedExhaustFans.size();
  }

  // endregion

  // region Zones

  /**
   * Links a zone thermostat, which then has this primary and no other.
   *
   * @return whether the link was made or repaired; {@code false} if it was already whole
   */
  public boolean linkZone(BlockPos zonePos) {
    boolean listed = linkedZones.contains(zonePos);
    if (world != null) {
      TileEntity te = world.getTileEntity(zonePos);
      if (!(te instanceof TileEntityHvacZoneThermostat)
          || listed && pos.equals(((TileEntityHvacZoneThermostat) te).getOwnerPos())) {
        return false;
      }
      HvacLinks.take(world, pos, zonePos, (TileEntityHvacZoneThermostat) te);
    }
    if (listed) {
      return world != null;
    }
    linkedZones.add(zonePos.toImmutable());
    if (world != null && !world.isRemote) {
      markDirtySync(world, pos, true);
    }
    return true;
  }

  public boolean unlinkZone(BlockPos zonePos) {
    boolean removed = linkedZones.remove(zonePos);
    if (removed && world != null && !world.isRemote) {
      HvacLinks.release(world, pos, zonePos);
      markDirtySync(world, pos, true);
    }
    return removed;
  }

  public List<BlockPos> getLinkedZones() {
    return linkedZones;
  }

  public int getLinkedZoneCount() {
    return world != null && world.isRemote ? syncedZones : linkedZones.size();
  }

  /** Units in the system, as last reported (synced, so it is right on the client too). */
  public int getTotalUnitCount() {
    return world != null && world.isRemote ? totalUnits : linkedUnits.size();
  }

  // endregion

  @Override
  boolean lists(BlockPos devicePos) {
    return super.lists(devicePos) || linkedUnits.contains(devicePos)
        || linkedZones.contains(devicePos) || linkedExhaustFans.contains(devicePos);
  }

  @Override
  boolean removeFromLists(BlockPos devicePos) {
    return super.removeFromLists(devicePos) | linkedUnits.remove(devicePos)
        | linkedZones.remove(devicePos) | linkedExhaustFans.remove(devicePos);
  }

  @Override
  void releaseDevices() {
    super.releaseDevices();
    linkedUnits.forEach(this::releaseUnit);
    linkedExhaustFans.forEach(this::releaseExhaustFan);
    for (BlockPos zonePos : linkedZones) {
      HvacLinks.release(world, pos, zonePos);
    }
  }

  // region NBT

  /** The base's, with the number of zones; clients are told the number of units already. */
  @Override
  public NBTTagCompound getUpdateTag() {
    NBTTagCompound tag = super.getUpdateTag();
    tag.removeTag(NBT_LINKED_UNITS);
    tag.removeTag(NBT_LINKED_ZONES);
    tag.removeTag(NBT_LINKED_EXHAUST_FANS);
    tag.setInteger(NBT_ZONE_COUNT, linkedZones.size());
    return tag;
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    super.readNBT(compound);
    systemMode = compound.getInteger(NBT_SYSTEM_MODE);
    lastActiveMode = compound.hasKey(NBT_LAST_ACTIVE_MODE)
        ? compound.getInteger(NBT_LAST_ACTIVE_MODE) : systemMode;
    syncedZones = compound.getInteger(NBT_ZONE_COUNT);
    readPosList(compound, NBT_LINKED_UNITS, LEGACY_NBT_LINKED_UNITS, linkedUnits);
    readPosList(compound, NBT_LINKED_ZONES, LEGACY_NBT_LINKED_ZONES, linkedZones);
    readPosList(compound, NBT_LINKED_EXHAUST_FANS, NBT_LINKED_EXHAUST_FANS, linkedExhaustFans);
    compound.removeTag(LEGACY_NBT_LINKED_UNITS);
    compound.removeTag(LEGACY_NBT_LINKED_ZONES);
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    super.writeNBT(compound);
    compound.setInteger(NBT_SYSTEM_MODE, systemMode);
    if (lastActiveMode != HvacStatus.MODE_IDLE) {
      compound.setInteger(NBT_LAST_ACTIVE_MODE, lastActiveMode);
    }
    compound.setTag(NBT_LINKED_UNITS, writePosList(linkedUnits));
    compound.setTag(NBT_LINKED_ZONES, writePosList(linkedZones));
    if (!linkedExhaustFans.isEmpty()) {
      compound.setTag(NBT_LINKED_EXHAUST_FANS, writePosList(linkedExhaustFans));
    }
    return compound;
  }

  // endregion
}
