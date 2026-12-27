package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.codeutils.CsmServerThread;
import net.minecraft.nbt.NBTTagCompound;

/**
 * The cabinet heater, and the base of every heating and cooling unit.
 *
 * <p>A unit runs on redstone or Forge Energy. Linked to a thermostat, it runs as hard as its
 * system asks; unlinked and powered, it holds the room it stands in at a comfortable temperature
 * by itself, like a space heater. Energy is drawn in proportion to how hard it runs, so an idle
 * unit on a battery keeps its charge.</p>
 *
 * <p>It is an anchor of the thermal simulation: an unlinked unit needs to know its room, and a
 * linked one with no vents in its system delivers into it.</p>
 *
 * @author Mica Technologies
 * @since 2026.4
 */
public class TileEntityHvacHeater extends AbstractTileEntityHvacPowered
    implements IHvacUnit, IHvacAnchorDevice {

  private static final String NBT_OUTPUT_KEY = "out";

  /** Energy per game tick at full output. */
  private static final int ENERGY_PER_TICK = 10;

  /** Heat per second at full output: enough for a 14 x 14 room against a -50°F winter. */
  public static final float CABINET_CAPACITY = 300.0f;

  /** Output as a fraction of capacity, 0..1, as last run. Synced for display. */
  private float output;

  /** Simulation step in which a system last claimed this unit; otherwise it runs standalone. */
  transient long claimStep = -1;

  // region IHvacUnit

  @Override
  public float getHeatCapacity() {
    return CABINET_CAPACITY;
  }

  @Override
  public boolean isCoolingUnit() {
    return false;
  }

  /** Output as a fraction of capacity, 0..1. */
  public float getOutput() {
    return output;
  }

  /** Whether the unit is running at all. */
  public boolean isRunning() {
    return output > 0.0f;
  }

  /**
   * Sets the output for the coming second and draws the energy for it. Redstone power is free;
   * otherwise energy is drawn in proportion to output.
   */
  void applyOutput(float fraction) {
    float f = Math.max(0.0f, Math.min(1.0f, fraction));
    if (f > 0.0f) {
      drawEnergy((int) Math.ceil(ENERGY_PER_TICK * HvacThermalWorld.STEP_TICKS * f));
    }
    boolean changed = Math.round(f * 20) != Math.round(output * 20);
    output = f;
    if (changed && world != null && !world.isRemote) {
      markDirtySync(world, pos, true);
    }
  }

  // endregion

  // region Simulation anchor

  @Override
  public void onLoad() {
    super.onLoad();
    CsmServerThread.runOnLoad(this, this::register);
  }

  @Override
  public void ensureAnchor() {
    register();
  }

  private void register() {
    HvacThermalWorld w = HvacThermal.get(world);
    if (w != null) {
      w.registerAnchor(pos, ThermalAnchor.UNIT, Float.NaN, this);
    }
  }

  @Override
  public void onChunkUnload() {
    CsmServerThread.runOnUnload(this, this::unregister);
    super.onChunkUnload();
  }

  @Override
  public void invalidate() {
    CsmServerThread.runOnUnload(this, this::unregister);
    super.invalidate();
  }

  private void unregister() {
    HvacThermalWorld w = HvacThermal.peek(world);
    if (w != null) {
      w.unregisterAnchor(pos, this);
    }
  }

  // endregion

  // region NBT

  @Override
  public void readNBT(NBTTagCompound compound) {
    super.readNBT(compound);
    this.output = compound.getFloat(NBT_OUTPUT_KEY);
    // A write to a unit in place takes up its anchor again if it had lost it (#353).
    if (HvacThermal.isLive(this)) {
      register();
    }
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    super.writeNBT(compound);
    compound.setFloat(NBT_OUTPUT_KEY, output);
    return compound;
  }

  // endregion
}
