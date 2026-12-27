package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.codeutils.CsmEnvironment;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The controllers: once a second, each primary thermostat's system decides whether it is heating
 * or cooling, how much heat each room it serves needs, and hands that heat out through its vents;
 * unlinked heaters and coolers run their own built-in thermostat.
 *
 * <p><b>Why model-based control.</b> The simulation knows exactly how fast every region is losing
 * heat, so a region's need is computed rather than guessed: the heat that holds it at the target
 * ({@link ThermalSpace#lossAt}) plus enough to close the remaining gap over {@link #TAU} seconds.
 * At the target the request equals the loss, so the room is held there with no error and nothing
 * to cycle; away from it the request closes the gap smoothly. Because the request is computed from
 * the room's own capacity and loss, the loop behaves the same in a closet and in a warehouse, with
 * one heater or thirty-two rooftop units -- where the old fixed gains made a small room ring.</p>
 *
 * <p><b>What is regulated.</b> Each region a zone's vents blow into is held at that zone's
 * setpoint -- the low setpoint plus a degree when heating, the high minus a degree when cooling --
 * so a zone serving five offices from a hallway thermostat still keeps all five offices right.
 * Where the zone's vents share a room with its thermostat, a slow trim raises (or lowers) the vent
 * regions' target until the thermostat itself reads the setpoint, so a thermostat low on a wall
 * under ceiling vents is satisfied too, not just the air up at the vents.</p>
 *
 * <p><b>One mode at a time.</b> A system with both heaters and coolers heats or cools, not both.
 * It changes over only after a minute with no demand for its current mode, or when the other mode
 * has out-demanded it for five minutes, so zones wanting opposite things cannot make it flap.</p>
 *
 * @author Mica Technologies
 * @since 2026.9
 */
final class HvacSystemControl {

  /** Closed-loop time constant, seconds: how quickly a request closes a temperature gap. */
  static final float TAU = 90.0f;

  /** Heat per second one vent can deliver. */
  static final float VENT_CAPACITY = 250.0f;

  /** Trim integration rate: degrees of trim per second per degree of thermostat error. */
  static final float TRIM_RATE = 0.01f;

  /** Largest trim, degrees. */
  static final float TRIM_MAX = 20.0f;

  /**
   * Trim only moves while every region the zone blows into (in the thermostat's room) is within
   * this many degrees of the target it is being given. Until then the room is still warming up or
   * cooling down, the thermostat's error is not the difference between it and the vents, and
   * integrating it would wind the trim up and overshoot.
   */
  static final float TRIM_SETTLED = 1.5f;

  /**
   * Share of a vent's air that stays in the vent's own region; the rest is thrown down the
   * column of air below it, as a ceiling diffuser's jet reaches the floor.
   */
  static final float THROW_OWN_SHARE = 0.4f;

  /** How many regions below a vent its throw reaches (four blocks each). */
  static final int THROW_REGIONS = 3;

  /** Where an unlinked heater holds its room. */
  static final float STANDALONE_HEAT_TARGET = 70.0f;

  /** Where an unlinked cooler holds its room. */
  static final float STANDALONE_COOL_TARGET = 74.0f;

  /** Demand below this (heat per second) is no demand. */
  private static final float DEMAND_EPS = 1.0f;

  /** A system reverses mode only after this long with nothing to do in its current one. */
  private static final long CHANGEOVER_TICKS = 1200L;

  /** ...or after the other mode has out-demanded the current one for this long. */
  private static final long FORCE_CHANGEOVER_TICKS = 6000L;

  private HvacSystemControl() {
  }

  /** A region a system delivers into. */
  private static final class Served {
    final ThermalSpace space;
    final int region;
    /** Governing zone (index into the system's zone list). */
    int zone;
    int vents;
    float heatCapHere;
    float coolCapHere;
    float needHeat;
    float needCool;
    float request;
    float targetHeat;
    float targetCool;
    /** Regions the delivery goes to (the vent's own first) and each one's share. */
    int[] group;
    float[] share;

    Served(ThermalSpace space, int region, int zone) {
      this.space = space;
      this.region = region;
      this.zone = zone;
      this.group = new int[]{region};
      this.share = new float[]{1.0f};
    }

    /** Heat per second the group needs to reach {@code target}, less what it already has. */
    float need(float target) {
      float q = 0;
      for (int r : group) {
        q += space.requiredHeat(r, target, TAU) - space.pendingHeat[r];
      }
      return q;
    }

    void deliver(float q) {
      for (int i = 0; i < group.length; i++) {
        space.pendingHeat[group[i]] += q * share[i];
      }
    }
  }

  /**
   * The regions below a vent that its air is thrown into: down its column through the space, one
   * region per four blocks, stopping at the floor (or anything else not part of the space).
   */
  private static void setThrow(Served e, BlockPos vent) {
    ThermalSpace s = e.space;
    int[] found = new int[THROW_REGIONS];
    int n = 0;
    for (int y = vent.getY() - 1; y >= vent.getY() - THROW_REGIONS * ThermalScanner.REGION_Y
        && n < THROW_REGIONS; y--) {
      long cell = ThermalScanner.pack(vent.getX(), y, vent.getZ());
      if (!s.cells.contains(cell)) {
        break;
      }
      int r = s.regionOfCell(cell);
      boolean seen = r == e.region;
      for (int i = 0; i < n; i++) {
        seen |= found[i] == r;
      }
      if (!seen && r >= 0) {
        found[n++] = r;
      }
    }
    if (n == 0) {
      return;
    }
    e.group = new int[n + 1];
    e.share = new float[n + 1];
    e.group[0] = e.region;
    e.share[0] = THROW_OWN_SHARE;
    for (int i = 0; i < n; i++) {
      e.group[i + 1] = found[i];
      e.share[i + 1] = (1.0f - THROW_OWN_SHARE) / n;
    }
  }

  /** One thermostat of a system: the primary (index 0) or one of its zones. */
  private static final class Zone {
    final TileEntityHvacThermostatBase tstat;
    final ThermalAnchor anchor;
    /** Its loaded supply vents and exhaust grilles, sorted from its vent list this step. */
    final List<BlockPos> supplies = new ArrayList<>();
    final List<TileEntityHvacExhaustGrille> grilles = new ArrayList<>(0);
    int vents;
    boolean servesOwnSpace;
    boolean wantsHeat;
    boolean wantsCool;
    float delivered;
    float maxDelivery;

    Zone(TileEntityHvacThermostatBase tstat, ThermalAnchor anchor) {
      this.tstat = tstat;
      this.anchor = anchor;
    }

    ThermalSpace space() {
      return anchor != null ? anchor.space : null;
    }
  }

  static void run(HvacThermalWorld w) {
    World world = w.world;
    List<ThermalAnchor> list = new ArrayList<>(w.anchors());
    for (ThermalAnchor a : list) {
      if (a.kind == ThermalAnchor.THERMOSTAT) {
        TileEntity te = world.getTileEntity(a.pos);
        if (te instanceof TileEntityHvacThermostat) {
          runSystem(w, (TileEntityHvacThermostat) te, a);
        }
      }
    }
    for (ThermalAnchor a : list) {
      if (a.kind == ThermalAnchor.UNIT) {
        TileEntity te = world.getTileEntity(a.pos);
        if (te instanceof TileEntityHvacHeater
            && ((TileEntityHvacHeater) te).claimStep != w.stepId) {
          if (standsAlone(world, (TileEntityHvacHeater) te)) {
            runStandalone(w, (TileEntityHvacHeater) te, a);
          } else {
            freeze(a);
          }
        }
      } else if (a.kind == ThermalAnchor.ZONE) {
        TileEntity te = world.getTileEntity(a.pos);
        if (te instanceof TileEntityHvacZoneThermostat
            && ((TileEntityHvacZoneThermostat) te).lastRunStep != w.stepId) {
          // A zone no loaded primary ran this step. If its primary is only unloaded, hold its
          // rooms as they are until it loads; if it has none, it only reports.
          TileEntityHvacZoneThermostat z = (TileEntityHvacZoneThermostat) te;
          BlockPos pp = z.getLinkedPrimaryPos();
          boolean primaryUnloaded = pp != null && !world.isBlockLoaded(pp);
          if (primaryUnloaded) {
            freeze(a);
            for (BlockPos vp : z.getLinkedVents()) {
              freeze(w.anchor(vp));
            }
          }
          z.applyControl(display(w, a), HvacStatus.MODE_IDLE, HvacStatus.MODE_IDLE, 0,
              spaceFlags(a) | (primaryUnloaded ? HvacStatus.FLAG_WAITING_FOR_CHUNKS
                  : HvacStatus.FLAG_NO_PRIMARY), -1, 0, 0);
        }
      }
    }
  }

  // region Standalone units

  /**
   * Whether a unit no system ran this step is on its own. One whose thermostat is only unloaded is
   * not: it stays as it is until the thermostat is back. One whose thermostat is gone, or no longer
   * lists it, forgets it here.
   */
  private static boolean standsAlone(World world, TileEntityHvacHeater unit) {
    BlockPos owner = unit.getOwnerPos();
    if (owner == null) {
      return true;
    }
    if (!world.isBlockLoaded(owner) || HvacLinks.lists(world, owner, unit.getPos())) {
      return false;
    }
    unit.setOwnerPos(null);
    return true;
  }

  /** An unlinked, powered unit holds its own room like a space heater or window unit. */
  private static void runStandalone(HvacThermalWorld w, TileEntityHvacHeater unit,
      ThermalAnchor a) {
    if (a.space != null && a.space.frozen) {
      return; // part of its room is unloaded: leave it exactly as it is
    }
    if (!unit.hasPower() || a.space == null || a.region < 0 || unit.isDuctedOnly()) {
      unit.applyOutput(0.0f);
      return;
    }
    ThermalSpace s = a.space;
    int r = a.region;
    s.activeStep = w.stepId; // a space heater at work keeps its room awake
    float q = standaloneDelivery(unit, s, r);
    s.pendingHeat[r] += q;
    unit.applyOutput(Math.abs(q) / unit.getHeatCapacity());
  }

  /**
   * Heat an unlinked unit delivers into its region this step, positive heating and negative
   * cooling: a heater holds {@link #STANDALONE_HEAT_TARGET}, a cooler
   * {@link #STANDALONE_COOL_TARGET}, and a combination unit both, heating below the one and
   * cooling above the other, idle between them as a PTAC on its own thermostat is. The two
   * cannot both be wanted: the heat that holds 74°F is always more than the heat that holds 70.
   */
  static float standaloneDelivery(IHvacUnit unit, ThermalSpace s, int r) {
    float cap = unit.getHeatCapacity();
    if (unit.canHeat()) {
      float need = s.requiredHeat(r, STANDALONE_HEAT_TARGET, TAU) - s.pendingHeat[r];
      if (need > 0) {
        return clamp(need, 0, cap);
      }
    }
    if (unit.canCool()) {
      float need = s.pendingHeat[r] - s.requiredHeat(r, STANDALONE_COOL_TARGET, TAU);
      if (need > 0) {
        return -clamp(need, 0, cap);
      }
    }
    return 0.0f;
  }

  /** Whether a unit runs in a system mode: heaters heating, coolers cooling, combination either. */
  static boolean runsIn(IHvacUnit unit, int mode) {
    return mode == HvacStatus.MODE_HEATING ? unit.canHeat()
        : mode == HvacStatus.MODE_COOLING && unit.canCool();
  }

  /**
   * Whether the outdoor temperature calls for an unlinked unit in lightweight mode: below
   * {@link #STANDALONE_HEAT_TARGET} for one that heats, above {@link #STANDALONE_COOL_TARGET}
   * for one that cools.
   */
  static boolean standaloneWanted(IHvacUnit unit, float outdoor) {
    return (unit.canHeat() && outdoor < STANDALONE_HEAT_TARGET)
        || (unit.canCool() && outdoor > STANDALONE_COOL_TARGET);
  }

  /**
   * What an unlinked unit's room reads in lightweight mode: what it holds. A heater holds 70°F
   * and a cooler 74°F whatever the weather, as before; a combination unit holds whichever the
   * weather calls for, and between them leaves the room at the outdoor temperature.
   */
  static float standaloneHold(IHvacUnit unit, float outdoor) {
    if (unit.canHeat() && unit.canCool()) {
      return Math.max(STANDALONE_HEAT_TARGET, Math.min(STANDALONE_COOL_TARGET, outdoor));
    }
    return unit.canCool() ? STANDALONE_COOL_TARGET : STANDALONE_HEAT_TARGET;
  }

  /**
   * A system's equipment, tallied for the step: whether it can heat and cool at all, and the
   * powered capacity each way. A combination unit counts both ways, since a system runs one way
   * at a time.
   */
  static final class Equipment {
    boolean hasHeater;
    boolean hasCooler;
    float heatCap;
    float coolCap;
    int powered;

    void add(IHvacUnit unit, boolean hasPower) {
      if (hasPower) {
        powered++;
      }
      float cap = hasPower ? unit.getHeatCapacity() : 0;
      if (unit.canHeat()) {
        hasHeater = true;
        heatCap += cap;
      }
      if (unit.canCool()) {
        hasCooler = true;
        coolCap += cap;
      }
    }
  }

  // endregion

  // region Systems

  private static void runSystem(HvacThermalWorld w, TileEntityHvacThermostat primary,
      ThermalAnchor primaryAnchor) {
    World world = w.world;
    long now = world.getTotalWorldTime();
    primary.lastRunStep = w.stepId;

    // Thermostats of the system: the primary first, then its zones.
    List<Zone> zones = new ArrayList<>();
    zones.add(new Zone(primary, primaryAnchor));
    Links<TileEntityHvacZoneThermostat> zoneLinks = links(world, primary,
        primary.getLinkedZones(), TileEntityHvacZoneThermostat.class);
    for (TileEntityHvacZoneThermostat zone : zoneLinks.found) {
      BlockPos zp = zone.getPos();
      zone.lastRunStep = w.stepId;
      zones.add(new Zone(zone, w.anchor(zp)));
    }

    // Equipment.
    List<TileEntityHvacHeater> units = new ArrayList<>();
    Links<TileEntityHvacHeater> unitLinks = links(world, primary, primary.getLinkedUnits(),
        TileEntityHvacHeater.class);
    for (TileEntityHvacHeater unit : unitLinks.found) {
      unit.claimStep = w.stepId;
      units.add(unit);
    }
    Links<TileEntityHvacExhaustFan> fanLinks = links(world, primary,
        primary.getLinkedExhaustFans(), TileEntityHvacExhaustFan.class);
    List<TileEntityHvacExhaustFan> fans = fanLinks.found;
    // Switched off at the primary: nothing runs, and the rooms it serves sleep (neither stepped
    // nor rescanned) unless something else is working in them.
    if (primary.getSwitchMode() == HvacStatus.SWITCH_OFF) {
      for (TileEntityHvacExhaustFan f : fans) {
        f.applyExhaust(0.0f);
      }
      int poweredOff = 0;
      for (TileEntityHvacHeater u : units) {
        poweredOff += u.hasPower() ? 1 : 0;
      }
      for (int zi = 0; zi < zones.size(); zi++) {
        Zone z = zones.get(zi);
        sleep(w, z.anchor);
        for (BlockPos vp : z.tstat.getLinkedVents()) {
          sleep(w, w.anchor(vp));
        }
        z.tstat.applyControl(display(w, z.anchor, z.tstat.getPos()), HvacStatus.MODE_IDLE,
            HvacStatus.MODE_IDLE, 0,
            spaceFlags(z.anchor) | (zi > 0 ? HvacStatus.FLAG_SYSTEM_OFF : 0), -1, poweredOff,
            units.size());
      }
      for (TileEntityHvacHeater u : units) {
        u.applyOutput(0.0f);
        sleep(w, w.anchor(u.getPos()));
      }
      return;
    }

    // A system with any member unloaded (a zone, a unit, a vent) cannot know what it would do,
    // so it does nothing and holds every room it touches exactly as it is until it is whole.
    // A link to a loaded place with nothing there yet is not a missing member (see links).
    boolean complete = zoneLinks.unloaded == 0 && unitLinks.unloaded == 0
        && fanLinks.unloaded == 0;
    for (Zone z : zones) {
      for (BlockPos vp : z.tstat.getLinkedVents()) {
        complete &= world.isBlockLoaded(vp);
      }
    }
    if (!complete) {
      for (Zone z : zones) {
        freeze(z.anchor);
        for (BlockPos vp : z.tstat.getLinkedVents()) {
          freeze(w.anchor(vp));
        }
        z.tstat.applyControl(display(w, z.anchor, z.tstat.getPos()), HvacStatus.MODE_IDLE,
            HvacStatus.MODE_IDLE, 0, spaceFlags(z.anchor) | HvacStatus.FLAG_WAITING_FOR_CHUNKS,
            -1, 0, units.size());
      }
      for (TileEntityHvacHeater u : units) {
        freeze(w.anchor(u.getPos()));
      }
      return;
    }

    Equipment eq = new Equipment();
    for (TileEntityHvacHeater u : units) {
      eq.add(u, u.hasPower());
    }
    boolean hasHeater = eq.hasHeater;
    boolean hasCooler = eq.hasCooler;
    float heatCap = eq.heatCap;
    float coolCap = eq.coolCap;
    int powered = eq.powered;

    // The zones' vents, sorted into supply vents and exhaust grilles (#314). Exhaust grilles sit
    // in the vent lists, so only a supply vent makes the system ducted.
    boolean hasDucts = false;
    for (Zone z : zones) {
      for (TileEntityHvacVentRelay vte : links(world, z.tstat, z.tstat.getLinkedVents(),
          TileEntityHvacVentRelay.class).found) {
        BlockPos vp = vte.getPos();
        if (vte instanceof TileEntityHvacExhaustGrille) {
          z.grilles.add((TileEntityHvacExhaustGrille) vte);
        } else {
          z.supplies.add(vp);
          hasDucts = true;
        }
      }
    }

    // Where the system delivers: its vents' regions, or with no vents at all, the units' own.
    Map<Long, Served> served = new LinkedHashMap<>();
    boolean unitsUnconnected = false;
    if (hasDucts) {
      for (int zi = 0; zi < zones.size(); zi++) {
        Zone z = zones.get(zi);
        for (BlockPos vp : z.supplies) {
          ThermalAnchor va = w.anchor(vp);
          if (va == null || va.space == null || va.region < 0) {
            continue; // a vent blowing into the open, or into a space still loading
          }
          z.vents++;
          if (va.space == z.space()) {
            z.servesOwnSpace = true;
          }
          Served e = served.get(key(va.space, va.region));
          if (e == null) {
            e = new Served(va.space, va.region, zi);
            setThrow(e, vp);
            served.put(key(va.space, va.region), e);
          }
          e.vents++;
          // A region two zones blow into follows the zone whose thermostat is in that room.
          if (e.zone != zi && zones.get(e.zone).space() != e.space && z.space() == e.space) {
            e.zone = zi;
          }
        }
      }
    } else {
      for (TileEntityHvacHeater u : units) {
        ThermalAnchor ua = w.anchor(u.getPos());
        if (ua == null || ua.space == null || ua.region < 0 || u.isDuctedOnly()) {
          unitsUnconnected = true;
          continue;
        }
        // Several thermostats in one big space with no ducts (#305): each unit's region follows
        // the system's thermostat nearest to it in that space, so one open floor holds a zone
        // per thermostat without walls. With no thermostat in its space, the primary's.
        int zoneOfUnit = nearestZone(zones, ua.space, u.getPos());
        zones.get(zoneOfUnit).servesOwnSpace |= ua.space == zones.get(zoneOfUnit).space();
        Served e = served.computeIfAbsent(key(ua.space, ua.region),
            k -> new Served(ua.space, ua.region, zoneOfUnit));
        if (u.hasPower()) {
          if (u.canCool()) {
            e.coolCapHere += u.getHeatCapacity();
          }
          if (u.canHeat()) {
            e.heatCapHere += u.getHeatCapacity();
          }
        }
      }
    }

    // A running system keeps awake every room it reads or blows into.
    for (Zone z : zones) {
      wake(w, z.space());
    }
    for (Served e : served.values()) {
      wake(w, e.space);
    }

    // What each region needs, both ways.
    float heatWant = 0;
    float coolWant = 0;
    for (Served e : served.values()) {
      Zone g = zones.get(e.zone);
      boolean trimmed = e.space == g.space();
      float th = heatTarget(g.tstat) + (trimmed ? g.tstat.trimHeat : 0);
      float tc = coolTarget(g.tstat) - (trimmed ? g.tstat.trimCool : 0);
      e.targetHeat = th;
      e.targetCool = tc;
      // The switches: the primary's governs the whole system, the zone's its own rooms. Off at
      // either, or set the other way, and the room asks for nothing that way.
      int sp = primary.getSwitchMode();
      int sz = g.tstat.getSwitchMode();
      boolean heatOn = HvacStatus.switchHeats(sp) && HvacStatus.switchHeats(sz);
      boolean coolOn = HvacStatus.switchCools(sp) && HvacStatus.switchCools(sz);
      float rh = heatOn ? e.need(th) : 0f;
      float rc = coolOn ? -e.need(tc) : 0f;
      float limH = hasDucts ? e.vents * VENT_CAPACITY : e.heatCapHere;
      float limC = hasDucts ? e.vents * VENT_CAPACITY : e.coolCapHere;
      e.needHeat = clamp(rh, 0, limH);
      e.needCool = clamp(rc, 0, limC);
      if (rh > DEMAND_EPS) {
        g.wantsHeat = true;
      }
      if (rc > DEMAND_EPS) {
        g.wantsCool = true;
      }
      heatWant += e.needHeat;
      coolWant += e.needCool;
    }
    if (!hasHeater) {
      heatWant = 0;
    }
    if (!hasCooler) {
      coolWant = 0;
    }

    int mode = chooseMode(primary, heatWant, coolWant, now);

    // Hand the heat out.
    float cap = mode == HvacStatus.MODE_HEATING ? heatCap
        : mode == HvacStatus.MODE_COOLING ? coolCap : 0;
    float total = 0;
    for (Served e : served.values()) {
      e.request = mode == HvacStatus.MODE_HEATING ? e.needHeat
          : mode == HvacStatus.MODE_COOLING ? e.needCool : 0;
      total += e.request;
    }
    float scale = hasDucts ? (total > 0 ? Math.min(1.0f, cap / total) : 0) : 1.0f;
    boolean capacityLimited = mode != HvacStatus.MODE_IDLE && hasDucts && total > 0
        && cap < total * 0.999f;
    float sign = mode == HvacStatus.MODE_COOLING ? -1.0f : 1.0f;
    float delivered = 0;
    for (Served e : served.values()) {
      Zone g = zones.get(e.zone);
      float q = e.request * scale;
      e.deliver(sign * q);
      delivered += q;
      g.delivered += q;
      g.maxDelivery += hasDucts ? e.vents * VENT_CAPACITY
          : (mode == HvacStatus.MODE_COOLING ? e.coolCapHere : e.heatCapHere);
    }
    float fraction = cap > 0 ? Math.min(1.0f, delivered / cap) : 0;
    for (TileEntityHvacHeater u : units) {
      u.applyOutput(runsIn(u, mode) && u.hasPower() ? fraction : 0.0f);
    }

    // Air (#314): what the vents bring in and the exhaust grilles draw out.
    boolean grillesWithoutFan = accountAirflow(w, zones, fans, powered > 0);

    // Trim: nudge each zone's vent-region target until its own thermostat reads the setpoint,
    // but only once those regions have reached the target they are being given.
    float[] gap = new float[zones.size()];
    for (Served e : served.values()) {
      Zone g = zones.get(e.zone);
      if (e.space == g.space()) {
        float target = mode == HvacStatus.MODE_COOLING ? e.targetCool : e.targetHeat;
        gap[e.zone] = Math.max(gap[e.zone], Math.abs(e.space.temperature[e.region] - target));
      }
    }
    for (int zi = 0; zi < zones.size(); zi++) {
      Zone z = zones.get(zi);
      if (gap[zi] > TRIM_SETTLED) {
        continue;
      }
      ThermalAnchor a = z.anchor;
      if (a == null || a.space == null || !z.servesOwnSpace || capacityLimited) {
        continue;
      }
      float t = a.temperature();
      TileEntityHvacThermostatBase ts = z.tstat;
      if (mode == HvacStatus.MODE_HEATING && z.delivered > 0) {
        ts.trimHeat = clamp(ts.trimHeat + TRIM_RATE * (heatTarget(ts) - t) * HvacThermalWorld.DT,
            0, TRIM_MAX);
      } else if (mode == HvacStatus.MODE_COOLING && z.delivered > 0) {
        ts.trimCool = clamp(ts.trimCool + TRIM_RATE * (t - coolTarget(ts)) * HvacThermalWorld.DT,
            0, TRIM_MAX);
      }
    }

    // Capacity against the load of every room the system serves, at the primary's setpoints.
    int capacityPercent = -1;
    Map<ThermalSpace, Boolean> spacesServed = new IdentityHashMap<>();
    for (Served e : served.values()) {
      spacesServed.put(e.space, Boolean.TRUE);
    }
    boolean coolingSeason = mode == HvacStatus.MODE_COOLING
        || (mode == HvacStatus.MODE_IDLE && coolWant > heatWant);
    float load = 0;
    for (ThermalSpace s : spacesServed.keySet()) {
      load += coolingSeason ? -s.envelopeLossAt(coolTarget(primary))
          : s.envelopeLossAt(heatTarget(primary));
    }
    float installed = coolingSeason ? coolCap : heatCap;
    if (hasDucts) {
      int vents = 0;
      for (Served e : served.values()) {
        vents += e.vents;
      }
      installed = Math.min(installed, vents * VENT_CAPACITY);
    }
    if (load > 1.0f) {
      capacityPercent = Math.min(9999, Math.round(100.0f * installed / load));
    }

    // Report. A primary with no vents of its own speaks for the whole system.
    boolean anyWantsHeat = false;
    boolean anyWantsCool = false;
    for (Zone z : zones) {
      anyWantsHeat |= z.wantsHeat;
      anyWantsCool |= z.wantsCool;
    }
    for (int zi = 0; zi < zones.size(); zi++) {
      Zone z = zones.get(zi);
      int flags = spaceFlags(z.anchor);
      if (zi > 0 && primary.getSwitchMode() == HvacStatus.SWITCH_OFF) {
        flags |= HvacStatus.FLAG_SYSTEM_OFF;
      }
      if (hasDucts && z.vents == 0 && (zi > 0 || zones.size() == 1)) {
        flags |= HvacStatus.FLAG_NO_VENTS;
      }
      if (z.vents > 0 && !z.servesOwnSpace) {
        flags |= HvacStatus.FLAG_ROOM_NOT_SERVED;
      }
      if (!hasDucts && unitsUnconnected && zi == 0) {
        flags |= HvacStatus.FLAG_UNITS_UNCONNECTED;
      }
      boolean systemView = zi == 0 && z.vents == 0 && zones.size() > 1;
      boolean wantsHeat = systemView ? anyWantsHeat : z.wantsHeat;
      boolean wantsCool = systemView ? anyWantsCool : z.wantsCool;
      int blocked = HvacStatus.MODE_IDLE;
      if (wantsHeat && !hasHeater) {
        blocked = HvacStatus.MODE_HEATING;
      } else if (wantsCool && !hasCooler) {
        blocked = HvacStatus.MODE_COOLING;
      }
      if ((wantsHeat && hasHeater && heatCap <= 0) || (wantsCool && hasCooler
          && coolCap <= 0)) {
        flags |= HvacStatus.FLAG_NO_POWER;
      }
      if ((mode == HvacStatus.MODE_HEATING && z.wantsCool && !z.wantsHeat && hasCooler)
          || (mode == HvacStatus.MODE_COOLING && z.wantsHeat && !z.wantsCool && hasHeater)) {
        flags |= HvacStatus.FLAG_WAITING;
      }
      if (capacityLimited && (z.delivered > 0 || systemView)) {
        flags |= HvacStatus.FLAG_CAPACITY_LIMITED;
      }
      ThermalSpace zs = z.space();
      if (zs != null && zs.lastExhaustCfm > 0 && HvacAirBalance.pressure(zs.lastSupplyCfm,
          zs.lastExhaustCfm) == HvacAirBalance.NEGATIVE) {
        flags |= HvacStatus.FLAG_NEGATIVE_PRESSURE;
      }
      if (grillesWithoutFan && !z.grilles.isEmpty()) {
        flags |= HvacStatus.FLAG_NO_EXHAUST_FAN;
      }
      int calling = z.delivered > 0.5f ? mode : HvacStatus.MODE_IDLE;
      if (zi == 0 && z.vents == 0 && zones.size() > 1) {
        // A primary with no vents of its own runs the equipment for its zones.
        calling = delivered > 0.5f ? mode : HvacStatus.MODE_IDLE;
      }
      int outputPercent;
      if (zi == 0) {
        outputPercent = Math.round(100.0f * fraction);
      } else {
        outputPercent = z.maxDelivery > 0 ? Math.round(100.0f * z.delivered / z.maxDelivery) : 0;
      }
      z.tstat.applyControl(display(w, z.anchor, z.tstat.getPos()), calling, blocked,
          outputPercent, flags, zi == 0 ? capacityPercent : -1, powered, units.size());
    }
  }

  /** A list of links resolved for one step: the members found, and how many were unloaded. */
  static final class Links<T> {
    final List<T> found = new ArrayList<>();
    int unloaded;
    boolean dropped;
  }

  /** A thermostat's own devices of one kind: see {@link #resolveLinks} and {@link HvacLinks}. */
  private static <T extends TileEntity & IHvacLinkedDevice> Links<T> links(World world,
      TileEntityHvacThermostatBase owner, List<BlockPos> linked, Class<T> type) {
    Links<T> out = resolveLinks(linked, world::isBlockLoaded, world::getTileEntity, type);
    if (out.dropped) {
      owner.markDirty();
    }
    HvacLinks.keepOwn(world, owner, linked, out.found);
    return out;
  }

  /**
   * Resolves a thermostat's links of one kind (units, zones, vents, exhaust fans) for a step.
   *
   * <ul>
   *   <li>An unloaded position is counted in {@link Links#unloaded}: the member exists, but the
   *   system cannot know what it would do, so it waits.</li>
   *   <li>A loaded position holding the kind wanted is a member found.</li>
   *   <li>A loaded position holding <em>nothing</em> is kept and skipped. Builds by command place
   *   the thermostat with its links written first and the units, zones and vents after, often a
   *   tick or a chunk later; a link to a place still empty used to be dropped on the first step,
   *   so the system came up with no units ({@code tU 0}) or no vents, and the links were saved
   *   that way. A unit broken and placed again at the same spot rejoins the same way.</li>
   *   <li>A loaded position holding some other tile entity is a dead link: dropped.</li>
   * </ul>
   */
  static <T> Links<T> resolveLinks(List<BlockPos> linked, Predicate<BlockPos> loaded,
      Function<BlockPos, Object> tileAt, Class<T> type) {
    Links<T> out = new Links<>();
    for (Iterator<BlockPos> it = linked.iterator(); it.hasNext(); ) {
      BlockPos p = it.next();
      if (!loaded.test(p)) {
        out.unloaded++;
        continue;
      }
      Object te = tileAt.apply(p);
      if (type.isInstance(te)) {
        out.found.add(type.cast(te));
      } else if (te != null) {
        it.remove();
        out.dropped = true;
      }
    }
    return out;
  }

  /**
   * Adds a running system's air to the rooms it serves (#314): {@link HvacAirBalance#VENT_CFM}
   * from each supply vent while a unit has power and the vent's zone is not switched off, and an
   * equal share of the powered exhaust fans' capacity drawn out through each exhaust grille in a
   * room, whatever the units are doing (a lab's exhaust runs day and night). A system with no
   * grilles does nothing but count its vents.
   *
   * @param unitsPowered whether any of the system's units has power, which runs its supply fan
   *
   * @return whether the system has grilles in rooms but no powered exhaust fan
   */
  private static boolean accountAirflow(HvacThermalWorld w, List<Zone> zones,
      List<TileEntityHvacExhaustFan> fans, boolean unitsPowered) {
    int grilles = 0;
    for (Zone z : zones) {
      for (TileEntityHvacExhaustGrille g : z.grilles) {
        ThermalAnchor a = w.anchor(g.getPos());
        if (a != null && a.space != null && a.region >= 0) {
          grilles++;
        }
      }
      if (unitsPowered && z.tstat.getSwitchMode() != HvacStatus.SWITCH_OFF) {
        for (BlockPos vp : z.supplies) {
          ThermalAnchor a = w.anchor(vp);
          if (a != null && a.space != null) {
            a.space.addSupply(HvacAirBalance.VENT_CFM);
          }
        }
      }
    }
    float fanCfm = 0;
    for (TileEntityHvacExhaustFan f : fans) {
      fanCfm += f.hasPower() ? f.getCapacityCfm() : 0;
    }
    float each = HvacAirBalance.grilleCfm(fanCfm, grilles);
    float drawn = 0;
    for (Zone z : zones) {
      for (TileEntityHvacExhaustGrille g : z.grilles) {
        ThermalAnchor a = w.anchor(g.getPos());
        boolean inRoom = a != null && a.space != null && a.region >= 0;
        g.exhaustCfm = inRoom ? each : 0;
        if (inRoom && each > 0) {
          a.space.addExhaust(a.region, each);
          wake(w, a.space);
          drawn += each;
        }
      }
    }
    for (TileEntityHvacExhaustFan f : fans) {
      f.applyExhaust(fanCfm > 0 && f.hasPower() ? drawn * f.getCapacityCfm() / fanCfm : 0);
    }
    return grilles > 0 && fanCfm <= 0;
  }

  /**
   * Picks the system's mode for this step. Staying put is always preferred; reversing needs a
   * minute of nothing to do in the current mode, or the other mode wanting more for five minutes
   * together. After a load both waits start again.
   */
  static int chooseMode(TileEntityHvacThermostat primary, float heatWant, float coolWant,
      long now) {
    boolean wantH = heatWant > DEMAND_EPS;
    boolean wantC = coolWant > DEMAND_EPS;
    int mode = primary.systemMode;
    int next = mode;
    if (primary.systemModeSince < 0) {
      primary.systemModeSince = now;
    }
    long dwell = now - primary.systemModeSince;
    boolean otherWantsMore = mode == HvacStatus.MODE_HEATING ? wantC && coolWant > heatWant
        : mode == HvacStatus.MODE_COOLING && wantH && heatWant > coolWant;
    if (!otherWantsMore) {
      primary.otherModeSince = -1;
    } else if (primary.otherModeSince < 0) {
      primary.otherModeSince = now;
    }
    boolean force = otherWantsMore && now - primary.otherModeSince >= FORCE_CHANGEOVER_TICKS;
    switch (mode) {
      case HvacStatus.MODE_HEATING:
        if (!wantH) {
          next = HvacStatus.MODE_IDLE;
        } else if (force) {
          next = HvacStatus.MODE_COOLING;
        }
        break;
      case HvacStatus.MODE_COOLING:
        if (!wantC) {
          next = HvacStatus.MODE_IDLE;
        } else if (force) {
          next = HvacStatus.MODE_HEATING;
        }
        break;
      default:
        boolean reverseOk = dwell >= CHANGEOVER_TICKS;
        boolean heatOk = primary.lastActiveMode != HvacStatus.MODE_COOLING || reverseOk;
        boolean coolOk = primary.lastActiveMode != HvacStatus.MODE_HEATING || reverseOk;
        if (wantH && heatOk && (!wantC || !coolOk || heatWant >= coolWant)) {
          next = HvacStatus.MODE_HEATING;
        } else if (wantC && coolOk) {
          next = HvacStatus.MODE_COOLING;
        }
        break;
    }
    if (next != mode) {
      primary.systemMode = next;
      primary.systemModeSince = now;
      primary.otherModeSince = -1;
      if (next != HvacStatus.MODE_IDLE) {
        primary.lastActiveMode = next;
      }
    }
    return next;
  }

  // endregion

  // region Lightweight mode

  /** The part load units run at in lightweight mode, when the weather calls for them. */
  static final float LIGHTWEIGHT_OUTPUT = 0.3f;

  /**
   * Lightweight mode's step: no rooms and no physics. Every thermostat reads what it is set to
   * hold ({@link #lightweightTemperature}), and a system's units of the kind the outdoor
   * temperature calls for run at {@link #LIGHTWEIGHT_OUTPUT}, as equipment holding a room at its
   * setpoint would. Nothing calls, so no redstone output changes. A pass over the devices and a
   * tile entity lookup each, against the flood, coupling and physics work it replaces.
   */
  static void runLightweight(HvacThermalWorld w) {
    World world = w.world;
    List<ThermalAnchor> list = new ArrayList<>(w.anchors());
    for (ThermalAnchor a : list) {
      if (a.kind == ThermalAnchor.THERMOSTAT) {
        TileEntity te = world.getTileEntity(a.pos);
        if (te instanceof TileEntityHvacThermostat) {
          runLightweightSystem(w, (TileEntityHvacThermostat) te);
        }
      }
    }
    for (ThermalAnchor a : list) {
      if (a.kind == ThermalAnchor.UNIT) {
        TileEntity te = world.getTileEntity(a.pos);
        if (te instanceof TileEntityHvacHeater
            && ((TileEntityHvacHeater) te).claimStep != w.stepId) {
          TileEntityHvacHeater unit = (TileEntityHvacHeater) te;
          if (!standsAlone(world, unit)) {
            continue;
          }
          float outdoor = CsmEnvironment.getBaselineTemperatureAt(world, a.pos);
          boolean wanted = standaloneWanted(unit, outdoor);
          unit.applyOutput(wanted && unit.hasPower() && !unit.isDuctedOnly()
              ? LIGHTWEIGHT_OUTPUT : 0.0f);
        }
      } else if (a.kind == ThermalAnchor.ZONE) {
        TileEntity te = world.getTileEntity(a.pos);
        if (te instanceof TileEntityHvacZoneThermostat
            && ((TileEntityHvacZoneThermostat) te).lastRunStep != w.stepId) {
          TileEntityHvacZoneThermostat z = (TileEntityHvacZoneThermostat) te;
          BlockPos pp = z.getLinkedPrimaryPos();
          boolean primaryUnloaded = pp != null && !world.isBlockLoaded(pp);
          float outdoor = CsmEnvironment.getBaselineTemperatureAt(world, a.pos);
          z.applyControl(lightweightTemperature(z, false, outdoor), HvacStatus.MODE_IDLE,
              HvacStatus.MODE_IDLE, 0, HvacStatus.FLAG_LIGHTWEIGHT
                  | (primaryUnloaded ? HvacStatus.FLAG_WAITING_FOR_CHUNKS
                  : HvacStatus.FLAG_NO_PRIMARY), -1, 0, 0);
        }
      }
    }
  }

  private static void runLightweightSystem(HvacThermalWorld w,
      TileEntityHvacThermostat primary) {
    World world = w.world;
    primary.lastRunStep = w.stepId;
    List<TileEntityHvacThermostatBase> zones = new ArrayList<>();
    zones.add(primary);
    Links<TileEntityHvacZoneThermostat> zoneLinks = links(world, primary,
        primary.getLinkedZones(), TileEntityHvacZoneThermostat.class);
    for (TileEntityHvacZoneThermostat zone : zoneLinks.found) {
      zone.lastRunStep = w.stepId;
      zones.add(zone);
    }
    List<TileEntityHvacHeater> units = new ArrayList<>();
    Links<TileEntityHvacHeater> unitLinks = links(world, primary, primary.getLinkedUnits(),
        TileEntityHvacHeater.class);
    for (TileEntityHvacHeater unit : unitLinks.found) {
      unit.claimStep = w.stepId;
      units.add(unit);
    }

    float outdoor = CsmEnvironment.getBaselineTemperatureAt(world, primary.getPos());
    int sp = primary.getSwitchMode();
    boolean off = sp == HvacStatus.SWITCH_OFF;
    // What the weather calls for, against the primary's range.
    boolean heat = !off && HvacStatus.switchHeats(sp) && outdoor < heatTarget(primary);
    boolean cool = !off && !heat && HvacStatus.switchCools(sp) && outdoor > coolTarget(primary);
    int powered = 0;
    boolean ran = false;
    boolean wantedUnpowered = false;
    for (TileEntityHvacHeater u : units) {
      boolean p = u.hasPower();
      powered += p ? 1 : 0;
      boolean wanted = (u.canCool() && cool) || (u.canHeat() && heat);
      u.applyOutput(wanted && p ? LIGHTWEIGHT_OUTPUT : 0.0f);
      ran |= wanted && p;
      wantedUnpowered |= wanted && !p;
    }
    int output = ran ? Math.round(100.0f * LIGHTWEIGHT_OUTPUT) : 0;
    for (int zi = 0; zi < zones.size(); zi++) {
      TileEntityHvacThermostatBase z = zones.get(zi);
      int flags = HvacStatus.FLAG_LIGHTWEIGHT;
      if (zi > 0 && off) {
        flags |= HvacStatus.FLAG_SYSTEM_OFF;
      }
      if (wantedUnpowered && !ran) {
        flags |= HvacStatus.FLAG_NO_POWER;
      }
      boolean zoneOff = off || z.getSwitchMode() == HvacStatus.SWITCH_OFF;
      z.applyControl(lightweightTemperature(z, off, outdoor),
          HvacStatus.MODE_IDLE, HvacStatus.MODE_IDLE, zoneOff ? 0 : output, flags, -1, powered,
          units.size());
    }
  }

  /**
   * What a thermostat reads in lightweight mode: the middle of its range on Auto, the low setpoint
   * on Heat, the high on Cool, and the outdoor temperature when it (or its system) is off.
   *
   * @param systemOff whether the primary thermostat of its system is switched off
   */
  static float lightweightTemperature(TileEntityHvacThermostatBase t, boolean systemOff,
      float outdoor) {
    if (systemOff) {
      return outdoor;
    }
    switch (t.getSwitchMode()) {
      case HvacStatus.SWITCH_HEAT:
        return t.getTargetTempLow();
      case HvacStatus.SWITCH_COOL:
        return t.getTargetTempHigh();
      case HvacStatus.SWITCH_OFF:
        return outdoor;
      default:
        return (t.getTargetTempLow() + t.getTargetTempHigh()) * 0.5f;
    }
  }

  // endregion

  // region Helpers

  static float heatTarget(TileEntityHvacThermostatBase t) {
    return Math.min(t.getTargetTempLow() + 1.0f,
        (t.getTargetTempLow() + t.getTargetTempHigh()) * 0.5f);
  }

  static float coolTarget(TileEntityHvacThermostatBase t) {
    return Math.max(t.getTargetTempHigh() - 1.0f,
        (t.getTargetTempLow() + t.getTargetTempHigh()) * 0.5f);
  }

  /** Holds the anchor's space as it is for this step, if it has one. */
  /** Offers an anchor's space to sleep this step; see {@link ThermalSpace#idle}. */
  private static void sleep(HvacThermalWorld w, ThermalAnchor a) {
    if (a != null && a.space != null) {
      w.idleCandidates.add(a.space);
    }
  }

  /** Marks a space as worked in this step, so it stays awake. */
  private static void wake(HvacThermalWorld w, @Nullable ThermalSpace s) {
    if (s != null) {
      s.activeStep = w.stepId;
    }
  }

  private static void freeze(ThermalAnchor a) {
    if (a != null && a.space != null) {
      a.space.frozen = true;
    }
  }

  /**
   * Flags describing why a thermostat has no room reading, if it has none. An anchor no attach
   * has failed for yet is still finding its room, not open to the outdoors: every unattached
   * anchor used to read as NOT_ENCLOSED, so a building whose rooms were merely not scanned yet
   * looked as if it leaked (#280).
   */
  static int spaceFlags(ThermalAnchor a) {
    if (a == null || a.space != null) {
      return 0;
    }
    switch (a.status) {
      case TOO_LARGE:
        return HvacStatus.FLAG_TOO_LARGE;
      case UNLOADED:
        return HvacStatus.FLAG_WAITING_FOR_CHUNKS;
      case NOT_ENCLOSED:
        return HvacStatus.FLAG_NOT_ENCLOSED;
      default:
        return HvacStatus.FLAG_FINDING_ROOM;
    }
  }

  private static float display(HvacThermalWorld w, ThermalAnchor a) {
    return display(w, a, a.pos);
  }

  /**
   * What a thermostat shows: its region's temperature; while its room is still loading (or has
   * not been looked for yet), the temperature it saved; outdoors or in a space too large to be a
   * room, the biome's.
   */
  private static float display(HvacThermalWorld w, ThermalAnchor a, BlockPos pos) {
    float t = Float.NaN;
    if (a != null && (a.space != null || a.status == ThermalScanner.Status.UNLOADED
        || a.status == ThermalScanner.Status.OK)) {
      t = a.temperature();
    }
    return Float.isNaN(t) ? CsmEnvironment.getBaselineTemperatureAt(w.world, pos) : t;
  }

  /**
   * The zone (index into {@code zones}) whose thermostat is in {@code space} and nearest to
   * {@code pos}, or 0 (the primary) when none of them is in that space.
   */
  private static int nearestZone(List<Zone> zones, ThermalSpace space, BlockPos pos) {
    int best = 0;
    double bestDist = Double.MAX_VALUE;
    for (int zi = 0; zi < zones.size(); zi++) {
      Zone z = zones.get(zi);
      if (z.space() != space) {
        continue;
      }
      double d = z.tstat.getPos().distanceSq(pos);
      if (d < bestDist) {
        bestDist = d;
        best = zi;
      }
    }
    return best;
  }

  private static long key(ThermalSpace s, int region) {
    return ((long) s.id << 32) | (region & 0xFFFFFFFFL);
  }

  private static float clamp(float v, float lo, float hi) {
    return v < lo ? lo : (v > hi ? hi : v);
  }

  // endregion
}
