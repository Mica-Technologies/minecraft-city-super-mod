package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import javax.annotation.Nullable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * A device that runs on redstone or on a small store of Forge Energy, and belongs to a thermostat:
 * a heating or cooling unit, an exhaust fan.
 *
 * @since 2026.12
 */
public abstract class AbstractTileEntityHvacPowered extends AbstractTileEntity
    implements IEnergyStorage, IHvacLinkedDevice {

  private static final String NBT_ENERGY_KEY = "energy";
  /** The thermostat the device belongs to; absent when it is not linked. */
  private static final String NBT_OWNER = "oP";
  private static final int MAX_ENERGY = 1000;
  private static final int MAX_RECEIVE = 100;

  private int storedEnergy = 0;

  /** The thermostat this device is linked to, or null. */
  @Nullable
  private BlockPos ownerPos;

  /** Whether the device has power: redstone, or stored energy. */
  public boolean hasPower() {
    return world != null && (world.isBlockPowered(pos) || storedEnergy > 0);
  }

  /** Draws energy for a step the device runs in. Redstone power is free. */
  final void drawEnergy(int amount) {
    if (world != null && !world.isBlockPowered(pos) && storedEnergy > 0) {
      storedEnergy = Math.max(0, storedEnergy - amount);
      markDirty();
    }
  }

  @Nullable
  @Override
  public BlockPos getOwnerPos() {
    return ownerPos;
  }

  @Override
  public void setOwnerPos(@Nullable BlockPos owner) {
    ownerPos = owner != null ? owner.toImmutable() : null;
    if (world != null) {
      markDirty();
    }
  }

  // region NBT

  @Override
  public void readNBT(NBTTagCompound compound) {
    storedEnergy = compound.getInteger(NBT_ENERGY_KEY);
    ownerPos = compound.hasKey(NBT_OWNER)
        ? BlockPos.fromLong(compound.getLong(NBT_OWNER)) : null;
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setInteger(NBT_ENERGY_KEY, storedEnergy);
    if (ownerPos != null) {
      compound.setLong(NBT_OWNER, ownerPos.toLong());
    }
    return compound;
  }

  /** No baked model reads these tile entities. */
  @Override
  protected long getBakedModelKey() {
    return 0L;
  }

  // endregion

  // region IEnergyStorage

  @Override
  public int receiveEnergy(int maxReceive, boolean simulate) {
    int received = Math.min(MAX_RECEIVE, Math.min(MAX_ENERGY - storedEnergy, maxReceive));
    // An energy mod may offer power every tick to a full store: nothing changed, nothing to save.
    if (!simulate && received > 0) {
      storedEnergy += received;
      markDirty();
    }
    return received;
  }

  @Override
  public int extractEnergy(int maxExtract, boolean simulate) {
    return 0;
  }

  @Override
  public int getEnergyStored() {
    return storedEnergy;
  }

  @Override
  public int getMaxEnergyStored() {
    return MAX_ENERGY;
  }

  @Override
  public boolean canExtract() {
    return false;
  }

  @Override
  public boolean canReceive() {
    return true;
  }

  // endregion

  @Override
  public boolean hasCapability(Capability<?> capability, @Nullable EnumFacing facing) {
    return capability == CapabilityEnergy.ENERGY || super.hasCapability(capability, facing);
  }

  @Nullable
  @Override
  public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing facing) {
    return capability == CapabilityEnergy.ENERGY ? CapabilityEnergy.ENERGY.cast(this)
        : super.getCapability(capability, facing);
  }
}
