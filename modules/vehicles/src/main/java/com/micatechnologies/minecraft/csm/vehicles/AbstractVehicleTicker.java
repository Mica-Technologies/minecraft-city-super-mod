package com.micatechnologies.minecraft.csm.vehicles;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import mcinterface1122.WrapperWorld;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Something done to Immersive Vehicles' vehicles every tick on the server, with a state of its own
 * for each vehicle. Register an instance on the Forge event bus.
 *
 * <p>The states are kept per world: every loaded world ticks on its own and prunes only its own
 * vehicles, so a second dimension cannot wipe the states of this one.</p>
 *
 * @param <T> the state kept for a vehicle
 *
 * @since 2026.12
 */
public abstract class AbstractVehicleTicker<T> {

  private final Map<World, Map<UUID, T>> worlds = new WeakHashMap<>();

  /** Whether the vehicles are looked at on this tick. */
  protected boolean ticksNow(World world) {
    return true;
  }

  /**
   * Ticks one vehicle.
   *
   * @param world   its world
   * @param vehicle the vehicle
   * @param state   the state kept for it, or null if there is none yet
   *
   * @return the state to keep, or null for none: the vehicle is then forgotten
   */
  @Nullable
  protected abstract T tick(World world, EntityVehicleF_Physics vehicle, @Nullable T state);

  @SubscribeEvent
  public void onWorldTick(TickEvent.WorldTickEvent event) {
    World world = event.world;
    if (event.phase != TickEvent.Phase.END || world.isRemote || !ticksNow(world)) {
      return;
    }
    WrapperWorld wrapper = WrapperWorld.getWrapperFor(world);
    if (wrapper == null) {
      return;
    }
    Map<UUID, T> states = worlds.computeIfAbsent(world, w -> new HashMap<>());
    Set<UUID> seen = new HashSet<>();
    for (EntityVehicleF_Physics vehicle : wrapper.getEntitiesOfType(EntityVehicleF_Physics.class)) {
      T before = states.get(vehicle.uniqueUUID);
      T state = tick(world, vehicle, before);
      if (state == null) {
        continue;
      }
      seen.add(vehicle.uniqueUUID);
      if (state != before) {
        states.put(vehicle.uniqueUUID, state);
      }
    }
    states.keySet().retainAll(seen);
  }
}
