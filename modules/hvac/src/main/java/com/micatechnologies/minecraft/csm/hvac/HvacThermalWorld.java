package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.CsmConfig;
import com.micatechnologies.minecraft.csm.codeutils.CsmEnvironment;
import com.micatechnologies.minecraft.csm.codeutils.CsmServerThread;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.World;

/**
 * The thermal simulation of one world: its spaces, the anchors that keep them alive, and the
 * once-a-second step that runs the controllers and moves every temperature.
 *
 * <p>Everything that decides a temperature happens here, on the server, in one place. Tile
 * entities hold configuration (setpoints, links) and display what this class tells them; the HUD
 * is sent the value this class holds for the player's position. That is why a thermostat and the
 * HUD beside it can no longer disagree.</p>
 *
 * <p><b>Spaces come and go with their anchors.</b> A device registers as an anchor when its tile
 * entity loads and unregisters when it unloads. An anchor with no space scans for one (or finds
 * the space already covering its cell). A space with no anchors left is dropped; its temperature
 * survives in the anchors' saved data, so when the chunk loads again the space is found again at
 * the temperature it had. While a building's chunks are unloaded, its temperature is frozen.</p>
 *
 * <p><b>Spaces follow the blocks.</b> A block change on or beside a space's cells marks it dirty
 * and it is rescanned a second later; every space is also rescanned every five minutes in case
 * something the listener cannot see changed. A rescan keeps each cell's temperature: the new
 * space's regions start from the temperatures of the cells they took over, so opening a door
 * mixes two rooms and closing it leaves each as it was.</p>
 *
 * @author Mica Technologies
 * @since 2026.9
 */
public final class HvacThermalWorld implements IWorldEventListener {

  /** Game ticks per simulation step. */
  static final int STEP_TICKS = 20;

  /** Seconds per simulation step. */
  static final float DT = STEP_TICKS / 20.0f;

  /** Minimum ticks between rescans of one space, so a flapping door costs one scan a second. */
  static final long RESCAN_DEBOUNCE_TICKS = 20L;

  /**
   * The most that minimum grows to for a room changed again as soon as each rescan is done (a door
   * on a clock, a piston wall): see {@link #nextRescanDelay}.
   */
  static final long RESCAN_DELAY_MAX_TICKS = 200L;

  /**
   * Ticks after which every space is rescanned whether or not anything was seen to change: a
   * safety net for what the block listener cannot see (a wall thickened out beyond the envelope
   * probe). Five minutes, since rescanning the largest space allowed takes some 15-25 ms.
   */
  private static final long RESCAN_PERIOD_TICKS = 6000L;

  private static final long RETRY_UNLOADED_TICKS = 40L;
  private static final long RETRY_NOT_ENCLOSED_TICKS = 100L;
  private static final long RETRY_TOO_LARGE_TICKS = 600L;

  /**
   * Most too-large floods remembered at once, and most cells across them (each is some 40,000
   * cells, about half a megabyte); past either the least recently used is forgotten.
   */
  private static final int TOO_LARGE_MAX_REMEMBERED = 16;

  private static int tooLargeMaxCells() {
    return 16 * (ThermalScanner.maxCells() + 1);
  }

  /**
   * Every space's couplings and outdoor temperature are refreshed within this many ticks, a
   * slice of the spaces each step, as a backstop to the refresh a change triggers.
   */
  private static final long COUPLING_REFRESH_TICKS = 200L;

  /**
   * Most spaces rescanned in one step, the longest waiting first; the rest wait a step or two. A
   * rescan of a big floor is some 10 ms, so a burst of changes across a tower (every floor's doors
   * at once) would otherwise land on a single tick. The five-minute safety net takes only what is
   * left of this, and at most one: spaces found together (a building's floors, when its chunks
   * load) would otherwise all come due on the same tick as well.
   */
  private static final int RESCANS_PER_STEP = 4;

  /**
   * Most cells in the spaces rescanned in one step, unless a single space alone has more: three
   * office floors of 2,600, at 4-5 ms each. Four halls of 25,000 in one step were 60-100 ms.
   */
  static final int RESCAN_CELLS_PER_STEP = 8_000;

  /**
   * How long one tick may spend flooding rooms for anchors that have none yet. When a building's
   * chunks load, every room in it is found at once: four 24-floor towers, 288 rooms, were one
   * 235 ms tick. Past this, the rest wait for the next tick, so the same work is spread over a
   * second or two instead. A device whose room waits its turn shows the temperature it saved, as
   * one in a room that is still loading does.
   */
  private static final long ATTACH_BUDGET_NANOS = 4_000_000L;

  /**
   * The tick of each second on which each part of the per-second work runs. They used to run
   * together on one tick, and at district scale (1,357 spaces) that was 6 ms every twentieth tick,
   * a regular spike in the tick time where spread out it is a fraction of a millisecond a tick
   * (#256). Rescans come first so the rooms they rebuild are settled and coupled before the step.
   */
  private static final int PHASE_RESCAN = 0;
  private static final int PHASE_COUPLINGS = 5;
  private static final int PHASE_STEP = 10;
  private static final int PHASE_PLAYERS = 15;

  /** Distance to an HVAC device within which a player sees the HUD. */
  static final int HUD_RANGE = 24;

  private static final long PLAYER_SCAN_INTERVAL_TICKS = 100L;

  /**
   * With the lightweight mode on AUTO, how long the device count must stay below three quarters
   * of the threshold before the full simulation comes back: going back floods every room again,
   * so a count hovering at the threshold must not switch back and forth.
   */
  private static final long AUTO_LEAVE_TICKS = 6000L;

  final World world;

  /** Where this world's HVAC Zone Boundary markers are (#305). */
  final HvacZoneBoundaries zoneBoundaries = new HvacZoneBoundaries();

  /**
   * Whether this world runs lightweight: no rooms, no physics, every thermostat showing its
   * setpoint (see {@link HvacSystemControl#runLightweight}). Chosen once a second from the
   * {@code hvac} config category, so a {@code /csm reloadconfig} applies without a restart.
   */
  private boolean lightweight;

  /** With AUTO, the tick the device count fell below the way back, or -1. */
  private long belowAutoSince = -1;

  private final Long2ObjectOpenHashMap<ThermalSpace> cellToSpace = new Long2ObjectOpenHashMap<>();
  private final List<ThermalSpace> spaces = new ArrayList<>();
  private int nextSpaceId = 1;

  private final Map<BlockPos, ThermalAnchor> anchors = new HashMap<>();
  private final Long2ObjectOpenHashMap<List<ThermalAnchor>> anchorsByChunk =
      new Long2ObjectOpenHashMap<>();
  private final Map<UUID, ThermalAnchor> playerAnchors = new HashMap<>();
  private final Map<UUID, Long> playerNextScan = new HashMap<>();

  /** Each player's last flood that stopped at an unloaded chunk; not repeated until it loads. */
  private final Map<UUID, UnloadedFlood> playerFloods = new HashMap<>();

  private final List<TooLarge> tooLarge = new ArrayList<>();

  /**
   * Floods that stopped at an unloaded chunk, while an anchor still waits on one: an anchor whose
   * cell is in one shares its result instead of flooding the same room up to the same chunk, and
   * a block change inside one ends the wait of the anchors that made it.
   */
  private final List<UnloadedFlood> unloadedFloods = new ArrayList<>();

  /** Set when the flood budget left due anchors unattached; they are tried again next tick. */
  private boolean attachBacklog;

  /** Whether a room has been built that has not yet been coupled to its neighbours and settled. */
  private boolean newSpaces;

  /** Spaces taken apart this step for a rescan, kept until their cells are re-homed. */
  private final List<ThermalSpace> detached = new ArrayList<>();

  /**
   * For each 16-block cube ({@link ThermalSpace#sectionOf}), the change stamp of the last time a
   * space appeared in it, went from it or was put back in it: the only things that change which
   * space owns a cell. A space's couplings depend on nothing but who owns the cells beyond its
   * walls, so they need resolving again only when a cube those cells lie in has a stamp newer
   * than the space's own. Cubes rather than chunk columns, so a rescan of one floor of a tower
   * does not send every floor of it back to be resolved. Emptied whenever every space has been
   * looked at, after which no stamp in it can matter.
   */
  private final it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap sectionStamp =
      new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap();

  private long stampCounter;

  /** Where the rolling refresh of the spaces' outdoor temperatures has got to. */
  private int couplingCursor;

  /** Counts steps; tile entities use it to tell whether a system claimed them this step. */
  long stepId;

  /** What the simulation has cost since the counters were last reset; see {@code /csmhvac perf}. */
  final Perf perf = new Perf();

  /** Running cost counters, read and reset by {@code /csmhvac perf}. */
  static final class Perf {
    long sinceTick = Long.MIN_VALUE;
    long steps;
    long rescanNanos;
    long attachNanos;
    long couplingNanos;
    long stepNanos;
    long playerNanos;
    long maxTickNanos;
    /** The worst single tick of each part, to tell which one a spike in maxTickNanos was. */
    long maxRescanNanos;
    long maxAttachNanos;
    long maxCouplingNanos;
    long maxStepNanos;
    long maxPlayerNanos;
    long dirtyRescans;
    long periodicRescans;
    long couplings;
    long scans;
    long scannedCells;
    long blockUpdates;
    long relevantBlockUpdates;
    long waitSkips;

    void reset(long now) {
      sinceTick = now;
      steps = rescanNanos = attachNanos = couplingNanos = stepNanos = playerNanos = 0;
      maxTickNanos = dirtyRescans = periodicRescans = couplings = scans = scannedCells = 0;
      maxRescanNanos = maxAttachNanos = maxCouplingNanos = maxStepNanos = maxPlayerNanos = 0;
      blockUpdates = relevantBlockUpdates = waitSkips = 0;
    }
  }

  /** A flood that reached an unloaded chunk: the cells it covered, and that chunk. */
  static final class UnloadedFlood {
    final LongOpenHashSet cells;
    final long chunk;

    /** Set once the chunk has loaded or a block inside the cells changed: no longer shared. */
    boolean stale;

    UnloadedFlood(LongOpenHashSet cells, long chunk) {
      this.cells = cells;
      this.chunk = chunk;
    }
  }

  /**
   * A flood that passed {@link ThermalScanner#maxCells()}, remembered so no anchor in it floods it
   * again while nothing that could shrink it has changed. It used to be forgotten after 30 s, just
   * as its anchors came round to retry, so a hall too large to condition was flooded to 40,000
   * cells every 30 s for ever. Only a change in a column of its cells (a block placed in it, or a
   * roof over it taken away so part of it sees the sky) or beside one can make the space smaller;
   * anything else can only add to it. It is forgotten on such a change, when a chunk it lies in
   * unloads, or to keep within {@link #TOO_LARGE_MAX_REMEMBERED} and {@link #tooLargeMaxCells()}.
   */
  private static final class TooLarge {
    final LongOpenHashSet cells;

    /** The (x, z) columns of the cells, packed with y 0. */
    final LongOpenHashSet columns = new LongOpenHashSet();

    /** The chunks the cells lie in ({@link #chunkKey}). */
    final LongOpenHashSet chunks = new LongOpenHashSet();

    /** The room size limit it passed; a higher limit since may let it be a room. */
    final int limit = ThermalScanner.maxCells();

    long lastUsed;

    TooLarge(LongOpenHashSet cells, long now) {
      this.cells = cells;
      this.lastUsed = now;
      LongIterator it = cells.iterator();
      while (it.hasNext()) {
        long c = it.nextLong();
        int x = ThermalScanner.unpackX(c);
        int z = ThermalScanner.unpackZ(c);
        columns.add(ThermalScanner.pack(x, 0, z));
        chunks.add(chunkKey(x >> 4, z >> 4));
      }
    }

    /** Whether a change at this column, or the one beside it, could make the space smaller. */
    boolean touchesColumn(int x, int z) {
      return columns.contains(ThermalScanner.pack(x, 0, z))
          || columns.contains(ThermalScanner.pack(x + 1, 0, z))
          || columns.contains(ThermalScanner.pack(x - 1, 0, z))
          || columns.contains(ThermalScanner.pack(x, 0, z + 1))
          || columns.contains(ThermalScanner.pack(x, 0, z - 1));
    }
  }

  HvacThermalWorld(World world) {
    this.world = world;
  }

  // region Anchors

  /**
   * Registers a device as an anchor, or refreshes its saved temperature if it already is one.
   *
   * @param savedTemp the temperature the device saved, or NaN
   */
  void registerAnchor(BlockPos pos, int kind, float savedTemp) {
    registerAnchor(pos, kind, savedTemp, null);
  }

  /**
   * Registers a device as an anchor owned by its tile entity, or refreshes its saved temperature
   * and takes it over if it already is one: the newest instance at a position is its owner, and
   * only the owner's {@link #unregisterAnchor(BlockPos, Object)} removes it.
   *
   * @param savedTemp the temperature the device saved, or NaN
   * @param owner     the tile entity registering, or null to register by position alone
   */
  void registerAnchor(BlockPos pos, int kind, float savedTemp, @Nullable Object owner) {
    ThermalAnchor a = anchors.get(pos);
    if (a != null && a.kind == kind) {
      if (a.space == null && !Float.isNaN(savedTemp)) {
        a.savedTemp = savedTemp;
      }
      a.owner = owner;
      return;
    }
    if (a != null) {
      unregisterAnchor(pos);
    }
    a = new ThermalAnchor(pos, kind);
    a.savedTemp = savedTemp;
    a.owner = owner;
    anchors.put(a.pos, a);
    anchorsByChunk.computeIfAbsent(chunkKey(pos.getX() >> 4, pos.getZ() >> 4),
        k -> new ArrayList<>()).add(a);
  }

  /**
   * Removes a device anchor for the tile entity leaving the world, unless a newer instance at the
   * same position has registered it since (#353): an old instance's deferred unload or
   * invalidation then leaves the live one's anchor alone.
   *
   * @param owner the tile entity leaving
   */
  void unregisterAnchor(BlockPos pos, Object owner) {
    ThermalAnchor a = anchors.get(pos);
    if (a != null && a.owner != null && a.owner != owner) {
      return;
    }
    unregisterAnchor(pos);
  }

  /** Whether {@code owner} registered the anchor at a position, or it has none of its own. */
  boolean ownsAnchor(BlockPos pos, Object owner) {
    ThermalAnchor a = anchors.get(pos);
    return a != null && (a.owner == null || a.owner == owner);
  }

  /** Removes a device anchor, whoever registered it. The space goes with it if it was the last. */
  void unregisterAnchor(BlockPos pos) {
    ThermalAnchor a = anchors.remove(pos);
    if (a == null) {
      return;
    }
    List<ThermalAnchor> list = anchorsByChunk.get(chunkKey(pos.getX() >> 4, pos.getZ() >> 4));
    if (list != null) {
      list.remove(a);
      if (list.isEmpty()) {
        anchorsByChunk.remove(chunkKey(pos.getX() >> 4, pos.getZ() >> 4));
      }
    }
    detachAnchor(a);
  }

  private void detachAnchor(ThermalAnchor a) {
    ThermalSpace s = a.space;
    if (s == null) {
      return;
    }
    a.savedTemp = a.temperature();
    a.space = null;
    a.region = -1;
    s.anchors.remove(a);
    if (s.anchors.isEmpty()) {
      removeSpace(s);
    }
  }

  @Nullable
  ThermalAnchor anchor(BlockPos pos) {
    return anchors.get(pos);
  }

  Collection<ThermalAnchor> anchors() {
    return anchors.values();
  }

  /** The temperature a device should show: its region's, else what it saved, else the biome. */
  float displayTemperature(BlockPos pos) {
    ThermalAnchor a = anchors.get(pos);
    float t = a != null ? a.temperature() : Float.NaN;
    return Float.isNaN(t) ? CsmEnvironment.getBaselineTemperatureAt(world, pos) : t;
  }

  // endregion

  // region Space lifecycle

  /**
   * Tries to attach every unattached anchor that is due, flooding new rooms only until the
   * budget is spent; the rest wait for the next tick ({@link #attachBacklog}), but for those whose
   * own cell is in a room just found, which join it. An anchor waiting for a chunk is passed over
   * without a flood until that chunk loads.
   */
  private void attachPending(long now, long budgetNanos) {
    long start = System.nanoTime();
    // Keep only the unloaded floods some anchor still waits on, so the list cannot grow.
    java.util.Set<UnloadedFlood> live = java.util.Collections.newSetFromMap(
        new IdentityHashMap<>());
    attachBacklog = false;
    boolean withinBudget = true;
    for (ThermalAnchor a : new ArrayList<>(anchors.values())) {
      if (a.space != null || now < a.retryTick) {
        if (a.space == null && a.waitFlood != null && !a.waitFlood.stale) {
          live.add(a.waitFlood);
        }
        continue;
      }
      if (stillWaiting(a)) {
        perf.waitSkips++;
        if (a.waitFlood != null) {
          live.add(a.waitFlood);
        }
        continue;
      }
      if (!withinBudget) {
        // Looking at the blocks round every anchor still due costs far more than the budget when a
        // district loads: one map lookup each until the next tick.
        long own = ThermalScanner.pack(a.pos.getX(), a.pos.getY(), a.pos.getZ());
        ThermalSpace s = cellToSpace.get(own);
        if (s != null) {
          join(a, s, own);
        } else {
          attachBacklog = true;
        }
        continue;
      }
      attach(a, now);
      if (a.waitFlood != null) {
        live.add(a.waitFlood);
      }
      withinBudget = System.nanoTime() - start < budgetNanos;
    }
    live.addAll(playerFloods.values());
    unloadedFloods.retainAll(live);
  }

  /**
   * Whether an anchor's last attach stopped at chunks none of which has loaded since, with no
   * block changed in the room it flooded: another attempt would fail the same way.
   */
  private boolean stillWaiting(ThermalAnchor a) {
    if (a.waitChunks == null) {
      return false;
    }
    if ((a.waitFlood == null || !a.waitFlood.stale) && noneLoaded(a.waitChunks)) {
      return true;
    }
    a.waitChunks = null;
    a.waitFlood = null;
    return false;
  }

  private boolean noneLoaded(long[] chunkKeys) {
    for (long key : chunkKeys) {
      if (chunkLoaded(key)) {
        return false;
      }
    }
    return true;
  }

  /** Whether the last attach pass ran out of flood budget, leaving due anchors for later. */
  boolean attachBacklog() {
    return attachBacklog;
  }

  boolean chunkLoaded(long key) {
    return world.getChunkProvider().getLoadedChunk((int) key, (int) (key >>> 32)) != null;
  }

  /**
   * An unloaded flood from earlier this step (or still waiting) that already holds this cell: an
   * anchor in the same room would only flood up to the same unloaded chunk again.
   */
  @Nullable
  private UnloadedFlood unloadedFloodHolding(long key) {
    for (UnloadedFlood f : unloadedFloods) {
      if (f.stale) {
        continue;
      }
      if (chunkLoaded(f.chunk)) {
        f.stale = true;
        continue;
      }
      if (f.cells.contains(key)) {
        return f;
      }
    }
    return null;
  }

  /**
   * Finds or builds the space for an anchor. The anchor's own cell is tried first -- thermostats,
   * vents and most units are not full blocks, so they sit in the room's air -- then its six
   * neighbours, for a unit that fills its cell.
   */
  private void attach(ThermalAnchor a, long now) {
    ThermalCellSource cellSource = HvacAirflow.worldSource(world);
    ThermalScanner.Status last = ThermalScanner.Status.NOT_ENCLOSED;
    long sky = ThermalAnchor.NO_CELL;
    it.unimi.dsi.fastutil.longs.LongArrayList waitOn = null;
    UnloadedFlood flood = null;
    BlockPos p = a.pos;
    for (int i = -1; i < 6; i++) {
      int x = p.getX();
      int y = p.getY();
      int z = p.getZ();
      if (i >= 0) {
        EnumFacing f = EnumFacing.byIndex(i);
        x += f.getXOffset();
        y += f.getYOffset();
        z += f.getZOffset();
      }
      byte kind = cellSource.classify(x, y, z);
      if (kind == ThermalCellSource.UNLOADED) {
        last = ThermalScanner.Status.UNLOADED;
        waitOn = addChunk(waitOn, chunkKey(x >> 4, z >> 4));
        continue;
      }
      if (kind == ThermalCellSource.SKY && sky == ThermalAnchor.NO_CELL) {
        sky = ThermalScanner.pack(x, y, z);
      }
      if (kind != ThermalCellSource.AIR) {
        continue;
      }
      long key = ThermalScanner.pack(x, y, z);
      ThermalSpace s = cellToSpace.get(key);
      if (s == null) {
        if (inTooLarge(key, now)) {
          last = ThermalScanner.Status.TOO_LARGE;
          continue;
        }
        UnloadedFlood shared = unloadedFloodHolding(key);
        if (shared != null) {
          // Another anchor in this room flooded it and stopped at a chunk still unloaded.
          last = ThermalScanner.Status.UNLOADED;
          flood = shared;
          waitOn = addChunk(waitOn, shared.chunk);
          break;
        }
        ThermalScanner.Result r = scan(cellSource, x, y, z);
        if (r.status == ThermalScanner.Status.OK) {
          s = createSpace(r, key, now);
        } else {
          if (r.status == ThermalScanner.Status.TOO_LARGE) {
            rememberTooLarge(new TooLarge(r.cells, now));
          }
          last = r.status;
          if (r.status == ThermalScanner.Status.UNLOADED) {
            flood = new UnloadedFlood(r.cells, chunkKey(r.unloadedX >> 4, r.unloadedZ >> 4));
            unloadedFloods.add(flood);
            waitOn = addChunk(waitOn, flood.chunk);
            break; // the other faces will reach the same unloaded chunk
          }
          continue;
        }
      }
      join(a, s, key);
      return;
    }
    a.status = last;
    a.openAt = last == ThermalScanner.Status.NOT_ENCLOSED ? sky : ThermalAnchor.NO_CELL;
    if (last == ThermalScanner.Status.UNLOADED) {
      a.waitChunks = waitOn.toLongArray();
      a.waitFlood = flood;
    } else {
      a.waitChunks = null;
      a.waitFlood = null;
      // Open to the sky or part of something too big: whatever it saved no longer describes a
      // room, and must not seed one if the room is closed up later.
      a.savedTemp = Float.NaN;
    }
    a.retryTick = now + (last == ThermalScanner.Status.UNLOADED ? RETRY_UNLOADED_TICKS
        : last == ThermalScanner.Status.TOO_LARGE ? RETRY_TOO_LARGE_TICKS
            : RETRY_NOT_ENCLOSED_TICKS);
  }

  private static it.unimi.dsi.fastutil.longs.LongArrayList addChunk(
      @Nullable it.unimi.dsi.fastutil.longs.LongArrayList list, long key) {
    if (list == null) {
      list = new it.unimi.dsi.fastutil.longs.LongArrayList(2);
    }
    if (!list.contains(key)) {
      list.add(key);
    }
    return list;
  }

  private ThermalScanner.Result scan(ThermalCellSource src, int x, int y, int z) {
    ThermalScanner.Result r = ThermalScanner.scan(src, x, y, z);
    perf.scans++;
    perf.scannedCells += r.cells.size();
    return r;
  }

  private void join(ThermalAnchor a, ThermalSpace s, long cell) {
    a.space = s;
    a.cell = cell;
    a.region = s.regionOfCell(cell);
    a.status = ThermalScanner.Status.OK;
    a.openAt = ThermalAnchor.NO_CELL;
    a.waitChunks = null;
    a.waitFlood = null;
    s.anchors.add(a);
    // The saved value has been used (or the space was already live); a later detach refreshes it.
    a.savedTemp = Float.NaN;
  }

  private boolean inTooLarge(long key, long now) {
    if (tooLarge.isEmpty()) {
      return false;
    }
    int limit = ThermalScanner.maxCells();
    tooLarge.removeIf(t -> t.limit < limit); // hvac.maxRoomCells was raised: flood it again
    for (TooLarge t : tooLarge) {
      if (t.cells.contains(key)) {
        t.lastUsed = now;
        return true;
      }
    }
    return false;
  }

  private void rememberTooLarge(TooLarge t) {
    tooLarge.add(t);
    long cells = 0;
    for (TooLarge k : tooLarge) {
      cells += k.cells.size();
    }
    while (tooLarge.size() > 1
        && (tooLarge.size() > TOO_LARGE_MAX_REMEMBERED || cells > tooLargeMaxCells())) {
      TooLarge oldest = tooLarge.get(0);
      for (TooLarge k : tooLarge) {
        if (k.lastUsed < oldest.lastUsed) {
          oldest = k;
        }
      }
      tooLarge.remove(oldest);
      cells -= oldest.cells.size();
    }
  }

  /**
   * A chunk has unloaded: forget the too-large floods that lie in it. Its cells can no longer be
   * known, and the next flood will wait for the chunk instead.
   */
  void onChunkUnload(int cx, int cz) {
    long key = chunkKey(cx, cz);
    tooLarge.removeIf(t -> t.chunks.contains(key));
  }

  /**
   * Builds a space from a scan and gives each region its starting temperature: the temperature
   * of the cells it took over from spaces that existed a moment ago (live or detached for
   * rescan), else what the anchors inside it saved, else the equilibrium it would settle at.
   */
  private ThermalSpace createSpace(ThermalScanner.Result r, long sampleCell, long now) {
    ThermalSpace s = new ThermalSpace(nextSpaceId++, r, sampleCell, now);
    s.outdoor = outdoorAt(sampleCell);

    int n = s.regionCount;
    double[] sum = new double[n];
    int[] count = new int[n];
    IdentityHashMap<ThermalSpace, Boolean> merged = new IdentityHashMap<>();

    LongIterator it = s.cells.iterator();
    while (it.hasNext()) {
      long cell = it.nextLong();
      ThermalSpace owner = cellToSpace.get(cell);
      if (owner != null) {
        merged.put(owner, Boolean.TRUE);
      } else {
        for (ThermalSpace d : detached) {
          if (d.cells.contains(cell)) {
            owner = d;
            break;
          }
        }
      }
      if (owner != null) {
        s.rescanDelay = Math.max(s.rescanDelay, owner.rescanDelay);
        int r0 = s.regionOfCell(cell);
        sum[r0] += owner.temperatureAt(cell);
        count[r0]++;
      }
    }

    // Anchors that saved a temperature and sit in this space seed their own regions.
    for (ThermalAnchor a : anchorsIn(s)) {
      if (!Float.isNaN(a.savedTemp)) {
        int r0 = regionOfAnchor(s, a);
        if (r0 >= 0 && count[r0] == 0) {
          sum[r0] += a.savedTemp;
          count[r0] = -1; // marker: seeded from a saved value, not inherited cells
          s.temperature[r0] = a.savedTemp;
        } else if (r0 >= 0 && count[r0] < 0) {
          s.temperature[r0] = (s.temperature[r0] + a.savedTemp) * 0.5f;
        }
      }
    }

    double knownSum = 0;
    int known = 0;
    for (int i = 0; i < n; i++) {
      if (count[i] > 0) {
        s.temperature[i] = (float) (sum[i] / count[i]);
      }
      if (count[i] != 0) {
        knownSum += s.temperature[i];
        known++;
      }
    }
    if (known > 0) {
      float mean = (float) (knownSum / known);
      for (int i = 0; i < n; i++) {
        if (count[i] == 0) {
          s.temperature[i] = mean;
        }
      }
      s.temperatureKnown = true;
    } else {
      s.needsEquilibrium = true;
      newSpaces = true;
    }

    // Spaces this one swallowed (a wall came down, a door opened) go; their anchors rejoin.
    for (ThermalSpace m : merged.keySet()) {
      List<ThermalAnchor> moved = new ArrayList<>(m.anchors);
      removeSpaceCells(m);
      spaces.remove(m);
      for (ThermalAnchor a : moved) {
        a.space = null;
        a.region = -1;
        ThermalSpace target = s;
        long cell = a.cell;
        if (s.cells.contains(cell)) {
          join(a, target, cell);
        } else {
          a.retryTick = 0;
        }
      }
      m.anchors.clear();
    }

    LongIterator it2 = s.cells.iterator();
    while (it2.hasNext()) {
      cellToSpace.put(it2.nextLong(), s);
    }
    spaces.add(s);
    stampSections(s);
    return s;
  }

  /** Anchors whose cell (their own or a neighbour) is inside the space. */
  private List<ThermalAnchor> anchorsIn(ThermalSpace s) {
    List<ThermalAnchor> out = new ArrayList<>();
    LongOpenHashSet chunks = new LongOpenHashSet();
    LongIterator it = s.cells.iterator();
    while (it.hasNext()) {
      long c = it.nextLong();
      chunks.add(chunkKey(ThermalScanner.unpackX(c) >> 4, ThermalScanner.unpackZ(c) >> 4));
    }
    LongIterator ci = chunks.iterator();
    while (ci.hasNext()) {
      List<ThermalAnchor> list = anchorsByChunk.get(ci.nextLong());
      if (list != null) {
        for (ThermalAnchor a : list) {
          if (regionOfAnchor(s, a) >= 0) {
            out.add(a);
          }
        }
      }
    }
    return out;
  }

  private static int regionOfAnchor(ThermalSpace s, ThermalAnchor a) {
    BlockPos p = a.pos;
    long own = ThermalScanner.pack(p.getX(), p.getY(), p.getZ());
    if (s.cells.contains(own)) {
      return s.regionOfCell(own);
    }
    for (EnumFacing f : EnumFacing.values()) {
      long k = ThermalScanner.pack(p.getX() + f.getXOffset(), p.getY() + f.getYOffset(),
          p.getZ() + f.getZOffset());
      if (s.cells.contains(k)) {
        return s.regionOfCell(k);
      }
    }
    return -1;
  }

  private void removeSpaceCells(ThermalSpace s) {
    LongIterator it = s.cells.iterator();
    while (it.hasNext()) {
      long c = it.nextLong();
      if (cellToSpace.get(c) == s) {
        cellToSpace.remove(c);
      }
    }
    stampSections(s); // its neighbours couple to it
  }

  /** Records that which space owns the cells in a space's cubes has just changed. */
  private void stampSections(ThermalSpace s) {
    stampCounter++;
    for (long c : s.sections) {
      sectionStamp.put(c, stampCounter);
    }
  }

  /** Whether anything has changed the owners of the cells beyond a space's walls. */
  private boolean couplingsStale(ThermalSpace s) {
    if (s.couplingStamp < 0) {
      return true;
    }
    for (long c : s.beyondSections) {
      if (sectionStamp.get(c) > s.couplingStamp) {
        return true;
      }
    }
    return false;
  }

  private void removeSpace(ThermalSpace s) {
    removeSpaceCells(s);
    spaces.remove(s);
  }

  /**
   * Rescans every space that is due: dirty ones a second after the change (or later, for one that
   * keeps changing), the rest every five minutes, as far as one step's budget goes.
   * Each is taken apart, its anchors (remembering their region's temperature) reattach, and the
   * spaces they build inherit the old cells' temperatures. A space whose rescan cannot complete
   * because part of it is unloaded is put back exactly as it was.
   */
  private void rescanDue(long now) {
    List<ThermalSpace> due = new ArrayList<>();
    List<ThermalSpace> periodic = new ArrayList<>();
    for (ThermalSpace s : spaces) {
      if (s.idle) {
        continue; // asleep: rescanned, if dirty, once something wakes it
      }
      if (s.waitChunks != null) {
        if (noneLoaded(s.waitChunks)) {
          perf.waitSkips++;
          continue; // its last rescan stopped at a chunk that is still not loaded
        }
        s.waitChunks = null;
      }
      long age = now - s.lastScanTick;
      if (s.dirty && age >= s.rescanDelay) {
        due.add(s);
      } else if (age >= RESCAN_PERIOD_TICKS) {
        periodic.add(s);
      }
    }
    int changed = due.size();
    due.sort((a, b) -> Long.compare(a.lastScanTick, b.lastScanTick));
    if (!periodic.isEmpty()) {
      periodic.sort((a, b) -> Long.compare(a.lastScanTick, b.lastScanTick));
      due.add(periodic.get(0));
    }
    int[] volumes = new int[due.size()];
    for (int i = 0; i < volumes.length; i++) {
      volumes[i] = due.get(i).volume;
    }
    int take = rescansThisStep(volumes);
    due = new ArrayList<>(due.subList(0, take));
    perf.dirtyRescans += Math.min(take, changed);
    perf.periodicRescans += Math.max(0, take - changed);
    if (due.isEmpty()) {
      return;
    }
    List<List<ThermalAnchor>> anchorsOf = new ArrayList<>();
    for (ThermalSpace s : due) {
      // The spaces built from it take this on, in createSpace.
      s.rescanDelay = nextRescanDelay(s.rescanDelay, now - s.lastScanTick);
      List<ThermalAnchor> list = new ArrayList<>(s.anchors);
      anchorsOf.add(list);
      for (ThermalAnchor a : list) {
        a.savedTemp = a.temperature();
        a.space = null;
        a.region = -1;
        a.retryTick = 0;
      }
      s.anchors.clear();
      removeSpaceCells(s);
      spaces.remove(s);
      detached.add(s);
    }
    for (List<ThermalAnchor> list : anchorsOf) {
      for (ThermalAnchor a : list) {
        boolean live = a.kind == ThermalAnchor.PLAYER || anchors.get(a.pos) == a;
        if (live && a.space == null) {
          attach(a, now);
        }
      }
    }
    // Put back any space none of whose cells found a new home because its rescan hit an
    // unloaded chunk: the building is only partly loaded, and a partial space would be wrong.
    for (int i = 0; i < due.size(); i++) {
      ThermalSpace s = due.get(i);
      boolean anyClaimed = false;
      boolean anyUnloaded = false;
      for (ThermalAnchor a : anchorsOf.get(i)) {
        if (a.space != null && a.space != s) {
          anyClaimed = true;
        }
        if (a.status == ThermalScanner.Status.UNLOADED) {
          anyUnloaded = true;
        }
      }
      if (!anyClaimed && anyUnloaded) {
        restore(s, anchorsOf.get(i), now);
      }
    }
    detached.clear();
  }

  /**
   * How many of the spaces due, longest waiting first, are rescanned in one step: at most
   * {@link #RESCANS_PER_STEP}, and within {@link #RESCAN_CELLS_PER_STEP} cells but for the first.
   *
   * @param volumes the cells of each
   */
  static int rescansThisStep(int[] volumes) {
    int take = 0;
    long cells = 0;
    while (take < volumes.length && take < RESCANS_PER_STEP) {
      cells += volumes[take];
      if (take > 0 && cells > RESCAN_CELLS_PER_STEP) {
        break;
      }
      take++;
    }
    return take;
  }

  /**
   * How long a space being rescanned must wait before it may be again: twice as long each time it
   * was changed again as soon as it could be rescanned, back to a second once it has been quiet.
   * A room beside a door on a clock was otherwise flooded every second for as long as it ran.
   *
   * @param delay the wait that applied to this rescan
   * @param age   ticks since the space was last scanned
   */
  static long nextRescanDelay(long delay, long age) {
    return age > delay + 2 * STEP_TICKS ? RESCAN_DEBOUNCE_TICKS
        : Math.min(RESCAN_DELAY_MAX_TICKS, delay * 2);
  }

  private void restore(ThermalSpace s, List<ThermalAnchor> list, long now) {
    it.unimi.dsi.fastutil.longs.LongArrayList waitOn = null;
    for (ThermalAnchor a : list) {
      if (a.status == ThermalScanner.Status.UNLOADED && a.waitChunks != null) {
        for (long key : a.waitChunks) {
          waitOn = addChunk(waitOn, key);
        }
      }
    }
    LongIterator it = s.cells.iterator();
    while (it.hasNext()) {
      long c = it.nextLong();
      if (!cellToSpace.containsKey(c)) {
        cellToSpace.put(c, s);
      }
    }
    s.dirty = true;
    s.lastScanTick = now + RETRY_UNLOADED_TICKS; // try again shortly
    s.waitChunks = waitOn == null ? null : waitOn.toLongArray(); // once one of them loads
    spaces.add(s);
    for (ThermalAnchor a : list) {
      if (a.space == null && (anchors.get(a.pos) == a || a.kind == ThermalAnchor.PLAYER)) {
        long cell = a.cell;
        if (s.cells.contains(cell)) {
          join(a, s, cell);
        }
      }
    }
    if (s.anchors.isEmpty()) {
      removeSpace(s);
    } else {
      stampSections(s);
    }
  }

  /**
   * Resolves which region of which space lies beyond each wall face for every space whose
   * neighbourhood has changed since it was last resolved, and with {@code rolling} refreshes the
   * outdoor temperature of the next slice of spaces, so each is refreshed every
   * {@link #COUPLING_REFRESH_TICKS}. Every space used to be resolved again whenever anything
   * anywhere changed, and every ten seconds regardless: some 14 ms for a city of 288 rooms, and
   * every second once the five-minute rescans came round. The result is the same, since a
   * space's couplings are a function of who owns the cells beyond its walls.
   */
  private void resolveCouplings(boolean rolling) {
    int n = spaces.size();
    int slice = 0;
    int from = 0;
    if (rolling && n > 0) {
      slice = (int) Math.min(n, (n * STEP_TICKS + COUPLING_REFRESH_TICKS - 1)
          / COUPLING_REFRESH_TICKS);
      from = couplingCursor % n;
      couplingCursor = (from + slice) % n;
    }
    for (int i = 0; i < n; i++) {
      ThermalSpace s = spaces.get(i);
      if (couplingsStale(s)) {
        resolveCouplings(s);
      } else if (slice > 0 && (i - from + n) % n < slice) {
        s.outdoor = outdoorAt(s.sampleCell);
      }
    }
    sectionStamp.clear();
    settleNewSpaces();
  }

  /** Couples the rooms built since the last look, and settles them; see {@link #newSpaces}. */
  private void settleNewSpacesNow() {
    newSpaces = false;
    for (ThermalSpace s : spaces) {
      if (s.needsEquilibrium && couplingsStale(s)) {
        resolveCouplings(s);
      }
    }
    settleNewSpaces();
  }

  private void resolveCouplings(ThermalSpace s) {
    perf.couplings++;
    s.couplingStamp = stampCounter;
    s.outdoor = outdoorAt(s.sampleCell);
    java.util.Arrays.fill(s.unconditionedUA, 0f);
    Long2IntOpenHashMap index = new Long2IntOpenHashMap();
    index.defaultReturnValue(-1);
    IntList regions = new IntList();
    List<ThermalSpace> others = new ArrayList<>();
    IntList otherRegions = new IntList();
    FloatList uas = new FloatList();
    for (int i = 0; i < s.beyondCell.length; i++) {
      long cell = s.beyondCell[i];
      int r = s.beyondRegion[i];
      ThermalSpace other = cellToSpace.get(cell);
      if (other == null && s.beyondUA[i] >= ThermalScanner.BOUNDARY_UA) {
        // Open air beyond a zone boundary that no room owns (nothing there has found its room
        // yet): taken as this room's own temperature rather than half-way to outdoors, which at
        // an open-air coupling would pin the room to the weather.
        continue;
      }
      if (other == null || other == s) {
        s.unconditionedUA[r] += s.beyondUA[i];
        continue;
      }
      int or = other.regionOfCell(cell);
      long key = ((long) r << 40) ^ ((long) other.id << 20) ^ or;
      int at = index.get(key);
      if (at < 0) {
        index.put(key, regions.size());
        regions.add(r);
        others.add(other);
        otherRegions.add(or);
        uas.add(s.beyondUA[i]);
      } else {
        uas.set(at, uas.get(at) + s.beyondUA[i]);
      }
    }
    s.coupleRegion = regions.toArray();
    s.coupleSpace = others.toArray(new ThermalSpace[0]);
    s.coupleOtherRegion = otherRegions.toArray();
    s.coupleUA = uas.toArray();
  }

  private void settleNewSpaces() {
    // Rooms that appear together (a new building's floors) are coupled to each other, and each
    // settles against the others' temperatures: start them all at the outdoor temperature rather
    // than the 0°F a new array holds, and settle them together a few rounds.
    List<ThermalSpace> settling = new ArrayList<>();
    for (ThermalSpace s : spaces) {
      if (s.needsEquilibrium) {
        java.util.Arrays.fill(s.temperature, s.outdoor);
        settling.add(s);
      }
    }
    for (int round = 0; round < (settling.size() > 1 ? 4 : 1); round++) {
      for (ThermalSpace s : settling) {
        s.settleToEquilibrium();
      }
    }
    for (ThermalSpace s : settling) {
      s.needsEquilibrium = false;
      s.temperatureKnown = true;
    }
  }

  private float outdoorAt(long cell) {
    return CsmEnvironment.getBaselineTemperatureAt(world, BlockPos.fromLong(cell));
  }

  // endregion

  // region Stepping

  /**
   * Called every server tick for this world. Each part of the per-second work has a tick of its
   * own (see {@link #PHASE_STEP}), and rooms still to be built (a building's chunks have just
   * loaded) take a slice of {@link #ATTACH_BUDGET_NANOS} every tick until they are all built.
   */
  // region Chunk-load anchor audit (#353)

  /**
   * Chunks that have loaded and are due an audit: {chunk key, due tick}. Each loaded chunk is
   * audited twice, a tick after it loads and again {@link #AUDIT_LATE_TICKS} later, so a
   * registration that goes missing just after the load is caught too. Server thread only: the
   * chunk-load handler hands its queueing over when it fires elsewhere (#375).
   */
  private final java.util.ArrayDeque<long[]> chunkAudits = new java.util.ArrayDeque<>();
  /** The late passes, kept apart so each queue stays in due order and is read from its head. */
  private final java.util.ArrayDeque<long[]> lateChunkAudits = new java.util.ArrayDeque<>();

  private static final long AUDIT_LATE_TICKS = 40L;

  /** A chunk has loaded: audit its HVAC devices shortly, once the load has settled. */
  void queueChunkAudit(int cx, int cz) {
    long now = world.getTotalWorldTime();
    long key = chunkKey(cx, cz);
    chunkAudits.add(new long[]{key, now + 1L});
    lateChunkAudits.add(new long[]{key, now + AUDIT_LATE_TICKS});
  }

  /**
   * Makes sure every HVAC device in the chunks due an audit is its anchor's owner (#353). A
   * thermostat whose chunk loaded was on the live server sometimes left without an anchor after a
   * reload, so its system never stepped until something rewrote it, and only for particular
   * thermostats, every time. Whatever loses that registration, this puts it back from the chunk's
   * own tile entities, and says where, so the cause can be found.
   */
  private void runChunkAudits(long now) {
    int repaired = 0;
    BlockPos first = null;
    for (java.util.ArrayDeque<long[]> queue : java.util.Arrays.asList(chunkAudits,
        lateChunkAudits)) {
      while (true) {
        // One read of the head, null-checked: an audit must never be able to stop the tick (#375).
        long[] head = queue.peek();
        if (head == null || head[1] > now) {
          break;
        }
        queue.poll();
        long key = head[0];
        int cx = (int) key; // chunkKey packs x low and z high
        int cz = (int) (key >> 32);
        net.minecraft.world.chunk.Chunk chunk = world.getChunkProvider().getLoadedChunk(cx, cz);
        if (chunk == null) {
          continue;
        }
        for (TileEntity te : new ArrayList<>(chunk.getTileEntityMap().values())) {
          if (!(te instanceof IHvacAnchorDevice) || te.isInvalid()) {
            continue;
          }
          ThermalAnchor before = anchors.get(te.getPos());
          ((IHvacAnchorDevice) te).ensureAnchor();
          ThermalAnchor after = anchors.get(te.getPos());
          if (after != null && (before == null || before.owner != te)) {
            repaired++;
            if (first == null) {
              first = te.getPos();
            }
          }
        }
      }
    }
    if (repaired > 0) {
      CsmHvac.getLogger().info("HVAC re-registered {} device(s) a chunk load left without an "
          + "anchor, first at {} {} {} (#353)", repaired, first.getX(), first.getY(), first.getZ());
    }
  }

  // endregion

  void tick() {
    long now = world.getTotalWorldTime();
    runChunkAudits(now);
    if (perf.sinceTick == Long.MIN_VALUE) {
      perf.reset(now);
    }
    int phase = (int) (now % STEP_TICKS);
    long start = System.nanoTime();
    long t0 = start;
    if (phase == PHASE_STEP) {
      updateMode(now);
    }
    if (lightweight) {
      if (phase == PHASE_STEP) {
        stepId++;
        HvacSystemControl.runLightweight(this);
        perf.steps++;
        t0 = clock(t0, Part.STEP);
      } else if (phase == PHASE_PLAYERS) {
        updatePlayersLightweight();
        clock(t0, Part.PLAYERS);
      }
      perf.maxTickNanos = Math.max(perf.maxTickNanos, System.nanoTime() - start);
      return;
    }
    switch (phase) {
      case PHASE_RESCAN:
        rescanDue(now);
        t0 = clock(t0, Part.RESCAN);
        break;
      case PHASE_COUPLINGS:
        resolveCouplings(true);
        t0 = clock(t0, Part.COUPLINGS);
        break;
      case PHASE_STEP:
        resolveCouplings(false); // anything a player's scan built since; normally nothing
        t0 = clock(t0, Part.COUPLINGS);
        step();
        perf.steps++;
        t0 = clock(t0, Part.STEP);
        break;
      case PHASE_PLAYERS:
        updatePlayers(now);
        t0 = clock(t0, Part.PLAYERS);
        break;
      default:
        break;
    }
    // Anchors come due for a retry on the rescan tick; a backlog is worked through every tick.
    if (attachBacklog || phase == PHASE_RESCAN) {
      attachPending(now, ATTACH_BUDGET_NANOS);
      t0 = clock(t0, Part.ATTACH);
    }
    // Rooms built this tick, by a rescan or an attach, are coupled and settled now, while there
    // are few of them. Left for the step, a district loading built hundreds within the second and
    // settled them all on that one tick, each by some two hundred passes over its regions. Their
    // neighbours' couplings, stale now too, wait for the step, so a room arriving every tick does
    // not resolve the rooms around it again each time.
    if (newSpaces) {
      settleNewSpacesNow();
      clock(t0, Part.COUPLINGS);
    }
    perf.maxTickNanos = Math.max(perf.maxTickNanos, System.nanoTime() - start);
  }

  private enum Part { RESCAN, ATTACH, COUPLINGS, STEP, PLAYERS }

  // region Lightweight mode

  /** Whether this world is running lightweight; see {@link #lightweight}. */
  boolean isLightweight() {
    return lightweight;
  }

  /**
   * Reads the configured mode and switches if it asks for the other one. AUTO goes lightweight as
   * soon as the device count reaches the threshold, and back only after it has stayed under three
   * quarters of it for {@link #AUTO_LEAVE_TICKS}.
   */
  private void updateMode(long now) {
    String mode = CsmConfig.getHvacLightweightMode();
    boolean want;
    if ("ON".equals(mode)) {
      want = true;
    } else if ("OFF".equals(mode)) {
      want = false;
    } else {
      int limit = CsmConfig.getHvacLightweightAutoDevices();
      int devices = anchors.size();
      if (devices >= limit) {
        want = true;
        belowAutoSince = -1;
      } else if (!lightweight || devices >= limit * 3 / 4) {
        want = lightweight;
        belowAutoSince = -1;
      } else {
        if (belowAutoSince < 0) {
          belowAutoSince = now;
        }
        want = now - belowAutoSince < AUTO_LEAVE_TICKS;
      }
    }
    if (want == lightweight) {
      return;
    }
    if (want) {
      enterLightweight();
    } else {
      leaveLightweight();
    }
    CsmHvac.getLogger().info("HVAC in dimension {} is now {} ({} devices loaded, mode {})",
        world.provider.getDimension(), want ? "lightweight" : "fully simulated", anchors.size(),
        mode);
  }

  /**
   * Drops every room. The anchors stay registered (a map entry each), so the devices can be read
   * and controlled, but nothing floods, steps or listens to block changes until the full
   * simulation comes back.
   */
  private void enterLightweight() {
    lightweight = true;
    for (ThermalAnchor a : anchors.values()) {
      forgetRoom(a);
    }
    for (ThermalAnchor a : playerAnchors.values()) {
      forgetRoom(a);
    }
    playerAnchors.clear();
    playerNextScan.clear();
    playerFloods.clear();
    spaces.clear();
    cellToSpace.clear();
    cellToSpace.trim();
    tooLarge.clear();
    unloadedFloods.clear();
    detached.clear();
    sectionStamp.clear();
    idleCandidates.clear();
    attachBacklog = false;
    newSpaces = false;
  }

  /**
   * Brings the full simulation back. Every device looks for its room again under the per-tick
   * flood budget; a thermostat's room starts from what it was showing (its setpoint), the rest
   * from their equilibrium.
   */
  private void leaveLightweight() {
    lightweight = false;
    belowAutoSince = -1;
    for (ThermalAnchor a : anchors.values()) {
      a.savedTemp = Float.NaN;
      if (a.kind == ThermalAnchor.THERMOSTAT || a.kind == ThermalAnchor.ZONE) {
        TileEntity te = world.getTileEntity(a.pos);
        if (te instanceof TileEntityHvacThermostatBase) {
          a.savedTemp = ((TileEntityHvacThermostatBase) te).getCurrentTemperature();
        }
      }
    }
    attachBacklog = true;
  }

  private static void forgetRoom(ThermalAnchor a) {
    a.space = null;
    a.region = -1;
    a.status = ThermalScanner.Status.OK;
    a.openAt = ThermalAnchor.NO_CELL;
    a.waitChunks = null;
    a.waitFlood = null;
    a.retryTick = 0;
  }

  /**
   * The lightweight HUD: a player within {@link #HUD_RANGE} of a device and under a roof reads
   * the nearest thermostat's setpoint, outdoors the biome's temperature.
   */
  private void updatePlayersLightweight() {
    ThermalCellSource cellSource = null;
    for (EntityPlayer player : new ArrayList<>(world.playerEntities)) {
      BlockPos pos = new BlockPos(MathHelper.floor(player.posX),
          MathHelper.floor(player.posY + 0.1), MathHelper.floor(player.posZ));
      if (!nearDevice(pos)) {
        HvacHudPacket.send(player, false, 0f, false);
        continue;
      }
      if (cellSource == null) {
        cellSource = HvacAirflow.worldSource(world);
      }
      boolean indoors = cellSource.classify(pos.getX(), pos.getY(), pos.getZ())
          == ThermalCellSource.AIR;
      HvacHudPacket.send(player, true, indoors ? lightweightTemperatureAt(pos)
          : CsmEnvironment.getBaselineTemperatureAt(world, pos), indoors);
    }
  }

  /**
   * What lightweight mode reads indoors at a position: the display of the nearest thermostat
   * within {@link #HUD_RANGE} (a floor counting as three blocks, so the flat above does not win
   * over the one you are in), else the target of the nearest powered standalone unit, else the
   * biome's.
   */
  private float lightweightTemperatureAt(BlockPos pos) {
    int r = HUD_RANGE;
    double best = (double) r * r;
    TileEntityHvacThermostatBase tstat = null;
    TileEntityHvacHeater unit = null;
    double bestUnit = best;
    for (int cx = (pos.getX() - r) >> 4; cx <= (pos.getX() + r) >> 4; cx++) {
      for (int cz = (pos.getZ() - r) >> 4; cz <= (pos.getZ() + r) >> 4; cz++) {
        List<ThermalAnchor> list = anchorsByChunk.get(chunkKey(cx, cz));
        if (list == null) {
          continue;
        }
        for (ThermalAnchor a : list) {
          if (a.kind != ThermalAnchor.THERMOSTAT && a.kind != ThermalAnchor.ZONE
              && a.kind != ThermalAnchor.UNIT) {
            continue;
          }
          double dx = a.pos.getX() - pos.getX();
          double dy = 3.0 * (a.pos.getY() - pos.getY());
          double dz = a.pos.getZ() - pos.getZ();
          double d = dx * dx + dy * dy + dz * dz;
          if (a.kind == ThermalAnchor.UNIT) {
            if (d < bestUnit && tstat == null) {
              TileEntity te = world.getTileEntity(a.pos);
              if (te instanceof TileEntityHvacHeater
                  && ((TileEntityHvacHeater) te).claimStep != stepId) {
                unit = (TileEntityHvacHeater) te;
                bestUnit = d;
              }
            }
          } else if (d < best) {
            TileEntity te = world.getTileEntity(a.pos);
            if (te instanceof TileEntityHvacThermostatBase) {
              tstat = (TileEntityHvacThermostatBase) te;
              best = d;
            }
          }
        }
      }
    }
    if (tstat != null) {
      return tstat.getCurrentTemperature();
    }
    if (unit != null && unit.hasPower() && !unit.isDuctedOnly()) {
      return HvacSystemControl.standaloneHold(unit,
          CsmEnvironment.getBaselineTemperatureAt(world, pos));
    }
    return CsmEnvironment.getBaselineTemperatureAt(world, pos);
  }

  // endregion

  /** Charges the time since {@code since} to a part of the work, and returns now. */
  private long clock(long since, Part part) {
    long now = System.nanoTime();
    long dt = now - since;
    switch (part) {
      case RESCAN:
        perf.rescanNanos += dt;
        perf.maxRescanNanos = Math.max(perf.maxRescanNanos, dt);
        break;
      case ATTACH:
        perf.attachNanos += dt;
        perf.maxAttachNanos = Math.max(perf.maxAttachNanos, dt);
        break;
      case COUPLINGS:
        perf.couplingNanos += dt;
        perf.maxCouplingNanos = Math.max(perf.maxCouplingNanos, dt);
        break;
      case STEP:
        perf.stepNanos += dt;
        perf.maxStepNanos = Math.max(perf.maxStepNanos, dt);
        break;
      default:
        perf.playerNanos += dt;
        perf.maxPlayerNanos = Math.max(perf.maxPlayerNanos, dt);
        break;
    }
    return now;
  }

  /**
   * Rescans, attaches and couplings: everything that follows the blocks.
   *
   * @param attachBudgetNanos how long new rooms may be flooded for; the rest wait a tick
   */
  void maintain(long now, long attachBudgetNanos) {
    if (lightweight) {
      return;
    }
    long t0 = System.nanoTime();
    rescanDue(now);
    long t1 = System.nanoTime();
    attachPending(now, attachBudgetNanos);
    long t2 = System.nanoTime();
    resolveCouplings(true);
    long t3 = System.nanoTime();
    perf.rescanNanos += t1 - t0;
    perf.attachNanos += t2 - t1;
    perf.couplingNanos += t3 - t2;
  }

  /** One second of simulated time: controllers, then physics. */
  void step() {
    stepId++;
    for (ThermalSpace s : spaces) {
      s.frozen = !allLoaded(s);
      s.prepareLoss();
    }
    idleCandidates.clear();
    HvacSystemControl.run(this);
    // A space only switched-off systems touch sleeps; one anything is working in stays awake.
    for (ThermalSpace s : spaces) {
      s.idle = false;
    }
    for (ThermalSpace s : idleCandidates) {
      if (s.activeStep != stepId) {
        s.idle = true;
        s.frozen = true;
      }
    }
    for (ThermalSpace s : spaces) {
      // the vents' and exhaust grilles' air, now every system has added its share (#314)
      s.finishAirflow();
      s.integrate(DT);
    }
  }

  /** Spaces a switched-off system touched this step; see {@link ThermalSpace#idle}. */
  final java.util.Set<ThermalSpace> idleCandidates =
      java.util.Collections.newSetFromMap(new IdentityHashMap<>());

  /**
   * Runs {@code seconds} of simulated time at once, for testing: the blocks are taken as they are
   * now, then the controllers and physics are stepped as fast as they will go. Stops early after
   * {@code maxNanos}, since the server does nothing else meanwhile and its watchdog would in the
   * end take it for hung.
   *
   * @return how many seconds were run
   */
  int fastForward(int seconds, long maxNanos) {
    if (lightweight) {
      return 0;
    }
    long start = System.nanoTime();
    long now = world.getTotalWorldTime();
    maintain(now, Long.MAX_VALUE);
    int done = 0;
    while (done < seconds && System.nanoTime() - start < maxNanos) {
      step();
      done++;
    }
    updatePlayers(now);
    return done;
  }

  // endregion

  /** Whether every chunk the space lies in is loaded. */
  private boolean allLoaded(ThermalSpace s) {
    for (long key : s.chunks) {
      int cx = (int) key;
      int cz = (int) (key >>> 32);
      if (world.getChunkProvider().getLoadedChunk(cx, cz) == null) {
        return false;
      }
    }
    return true;
  }

  // region Queries

  /** The space owning a cell, or null. */
  @Nullable
  ThermalSpace spaceAt(BlockPos pos) {
    return cellToSpace.get(ThermalScanner.pack(pos.getX(), pos.getY(), pos.getZ()));
  }

  /** The temperature at a position: its region's if it is in a space, else the biome's. */
  float temperatureAt(BlockPos pos) {
    if (lightweight) {
      return HvacAirflow.worldSource(world).classify(pos.getX(), pos.getY(), pos.getZ())
          == ThermalCellSource.AIR ? lightweightTemperatureAt(pos)
          : CsmEnvironment.getBaselineTemperatureAt(world, pos);
    }
    long key = ThermalScanner.pack(pos.getX(), pos.getY(), pos.getZ());
    ThermalSpace s = cellToSpace.get(key);
    if (s != null) {
      return s.temperatureAt(key);
    }
    return CsmEnvironment.getBaselineTemperatureAt(world, pos);
  }

  List<ThermalSpace> spaces() {
    return spaces;
  }

  /** Whether any device anchor lies within {@link #HUD_RANGE} blocks of a position. */
  boolean nearDevice(BlockPos pos) {
    int r = HUD_RANGE;
    double rSq = (double) r * r;
    for (int cx = (pos.getX() - r) >> 4; cx <= (pos.getX() + r) >> 4; cx++) {
      for (int cz = (pos.getZ() - r) >> 4; cz <= (pos.getZ() + r) >> 4; cz++) {
        List<ThermalAnchor> list = anchorsByChunk.get(chunkKey(cx, cz));
        if (list == null) {
          continue;
        }
        for (ThermalAnchor a : list) {
          if (a.pos.distanceSq(pos) <= rSq) {
            return true;
          }
        }
      }
    }
    return false;
  }

  // endregion

  // region Players

  /**
   * Sends every player near HVAC the temperature where they stand. A player standing in enclosed
   * air that no device's space covers (a hallway, a storeroom) anchors a space of their own, so
   * the reading there comes from the same simulation -- warmed or chilled by the conditioned rooms
   * around it -- rather than jumping to the outdoor temperature.
   */
  private void updatePlayers(long now) {
    for (EntityPlayer player : new ArrayList<>(world.playerEntities)) {
      BlockPos pos = new BlockPos(MathHelper.floor(player.posX),
          MathHelper.floor(player.posY + 0.1), MathHelper.floor(player.posZ));
      UUID id = player.getUniqueID();
      boolean near = nearDevice(pos);
      long key = ThermalScanner.pack(pos.getX(), pos.getY(), pos.getZ());
      ThermalSpace here = cellToSpace.get(key);

      ThermalAnchor pa = playerAnchors.get(id);
      if (pa != null && (pa.space == null || !pa.space.cells.contains(key) || !near)) {
        detachAnchor(pa);
        playerAnchors.remove(id);
        pa = null;
      }
      if (near && here == null && pa == null) {
        ThermalCellSource cellSource = HvacAirflow.worldSource(world);
        Long next = playerNextScan.get(id);
        if ((next == null || now >= next)
            && cellSource.classify(pos.getX(), pos.getY(), pos.getZ()) == ThermalCellSource.AIR
            && !inTooLarge(key, now) && unloadedFloodHolding(key) == null) {
          playerNextScan.put(id, now + PLAYER_SCAN_INTERVAL_TICKS);
          ThermalScanner.Result r = scan(cellSource, pos.getX(), pos.getY(), pos.getZ());
          if (r.status == ThermalScanner.Status.OK) {
            ThermalSpace s = createSpace(r, key, now);
            pa = new ThermalAnchor(pos, ThermalAnchor.PLAYER);
            join(pa, s, key);
            playerAnchors.put(id, pa);
            resolveCouplings(false);
            here = s;
          } else if (r.status == ThermalScanner.Status.TOO_LARGE) {
            rememberTooLarge(new TooLarge(r.cells, now));
          } else if (r.status == ThermalScanner.Status.UNLOADED) {
            UnloadedFlood flood = new UnloadedFlood(r.cells,
                chunkKey(r.unloadedX >> 4, r.unloadedZ >> 4));
            unloadedFloods.add(flood);
            playerFloods.put(id, flood);
          }
        }
      }
      if (near || here != null) {
        float t = here != null ? here.temperatureAt(key)
            : CsmEnvironment.getBaselineTemperatureAt(world, pos);
        HvacHudPacket.send(player, true, t, here != null);
      } else {
        HvacHudPacket.send(player, false, 0f, false);
      }
    }
    java.util.Set<UUID> online = new java.util.HashSet<>();
    for (EntityPlayer p : world.playerEntities) {
      online.add(p.getUniqueID());
    }
    playerNextScan.keySet().retainAll(online);
    playerFloods.keySet().retainAll(online);
    playerFloods.values().removeIf(f -> f.stale);
    playerAnchors.keySet().removeIf(id -> {
      if (online.contains(id)) {
        return false;
      }
      ThermalAnchor a = playerAnchors.get(id);
      if (a != null) {
        detachAnchor(a);
      }
      return true;
    });
  }

  // endregion

  // region IWorldEventListener

  @Override
  public void notifyBlockUpdate(World worldIn, BlockPos pos, IBlockState oldState,
      IBlockState newState, int flags) {
    if (oldState == newState || lightweight) {
      return; // a tile entity sync, not a change of shape; or no rooms to change
    }
    if (!CsmServerThread.isServerThread(worldIn)) {
      // An async world editor's change: the rooms are the server thread's to touch (#375)
      BlockPos at = pos.toImmutable();
      CsmServerThread.run(worldIn, () -> notifyBlockUpdate(worldIn, at, oldState, newState, flags));
      return;
    }
    perf.blockUpdates++;
    long key = ThermalScanner.pack(pos.getX(), pos.getY(), pos.getZ());
    List<ThermalAnchor> list = anchorsByChunk.get(chunkKey(pos.getX() >> 4, pos.getZ() >> 4));
    boolean waiting = false;
    if (list != null) {
      for (ThermalAnchor a : list) {
        waiting |= a.space == null;
      }
    }
    // Cheapest first: most changes in a world are nowhere near a room.
    if (!waiting && !nearSpace(pos.getX(), pos.getY(), pos.getZ())
        && !inAnyTooLarge(pos.getX(), pos.getZ())
        && !inAnyUnloadedFlood(key)) {
      return;
    }
    // A change that leaves the cell as it was to air and heat (a lamp switching, a machine
    // running, a crop growing) changes no room. Rescanning on one was a flood of the whole room
    // every second for as long as something beside it kept changing.
    if (sameToAir(pos, oldState, newState)) {
      return;
    }
    perf.relevantBlockUpdates++;
    long now = world.getTotalWorldTime();
    markDirtyAround(pos.getX(), pos.getY(), pos.getZ());
    tooLarge.removeIf(t -> t.touchesColumn(pos.getX(), pos.getZ()));
    for (UnloadedFlood f : unloadedFloods) {
      if (f.cells.contains(key)) {
        f.stale = true; // the room changed: the anchors that flooded it try again
      }
    }
    // A roof going on may enclose an anchor that could not find a space: let it try again soon.
    if (waiting) {
      for (ThermalAnchor a : list) {
        if (a.space == null) {
          a.waitChunks = null;
          a.waitFlood = null;
          if (a.retryTick > now + RESCAN_DEBOUNCE_TICKS) {
            a.retryTick = now + RESCAN_DEBOUNCE_TICKS;
          }
        }
      }
    }
  }

  /** Whether a change leaves its cell the same to the scanner: passing air, and wall material. */
  private boolean sameToAir(BlockPos pos, IBlockState oldState, IBlockState newState) {
    if (oldState.getBlock() instanceof BlockHvacZoneBoundary
        || newState.getBlock() instanceof BlockHvacZoneBoundary) {
      return false; // passes air either way, but splits (or joins) the rooms either side of it
    }
    if (HvacAirflow.wallFactor(oldState) != HvacAirflow.wallFactor(newState)) {
      return false;
    }
    try {
      return HvacAirflow.passesAir(world, pos, oldState)
          == HvacAirflow.passesAir(world, pos, newState);
    } catch (RuntimeException e) {
      return false; // a block that cannot answer for its old state: rescan to be safe
    }
  }

  private boolean nearSpace(int x, int y, int z) {
    if (cellToSpace.containsKey(ThermalScanner.pack(x, y, z))) {
      return true;
    }
    for (EnumFacing f : EnumFacing.values()) {
      if (cellToSpace.containsKey(
          ThermalScanner.pack(x + f.getXOffset(), y + f.getYOffset(), z + f.getZOffset()))) {
        return true;
      }
    }
    return false;
  }

  private boolean inAnyUnloadedFlood(long key) {
    for (UnloadedFlood f : unloadedFloods) {
      if (!f.stale && f.cells.contains(key)) {
        return true;
      }
    }
    return false;
  }

  private boolean inAnyTooLarge(int x, int z) {
    for (TooLarge t : tooLarge) {
      if (t.touchesColumn(x, z)) {
        return true;
      }
    }
    return false;
  }

  private void markDirtyAround(int x, int y, int z) {
    markDirty(ThermalScanner.pack(x, y, z));
    for (EnumFacing f : EnumFacing.values()) {
      markDirty(ThermalScanner.pack(x + f.getXOffset(), y + f.getYOffset(), z + f.getZOffset()));
    }
  }

  private void markDirty(long cell) {
    ThermalSpace s = cellToSpace.get(cell);
    if (s != null) {
      s.dirty = true;
      s.waitChunks = null; // a change in the room: the rescan may no longer reach that chunk
    }
  }

  @Override
  public void notifyLightSet(BlockPos pos) {
  }

  @Override
  public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
  }

  @Override
  public void playSoundToAllNearExcept(@Nullable EntityPlayer player, SoundEvent soundIn,
      SoundCategory category, double x, double y, double z, float volume, float pitch) {
  }

  @Override
  public void playRecord(SoundEvent soundIn, BlockPos pos) {
  }

  @Override
  public void spawnParticle(int particleID, boolean ignoreRange, double xCoord, double yCoord,
      double zCoord, double xSpeed, double ySpeed, double zSpeed, int... parameters) {
  }

  @Override
  public void spawnParticle(int id, boolean ignoreRange, boolean minimiseParticleLevel, double x,
      double y, double z, double xSpeed, double ySpeed, double zSpeed, int... parameters) {
  }

  @Override
  public void onEntityAdded(Entity entityIn) {
  }

  @Override
  public void onEntityRemoved(Entity entityIn) {
  }

  @Override
  public void broadcastSound(int soundID, BlockPos pos, int data) {
  }

  @Override
  public void playEvent(EntityPlayer player, int type, BlockPos blockPosIn, int data) {
  }

  @Override
  public void sendBlockBreakProgress(int breakerId, BlockPos pos, int progress) {
  }

  // endregion

  static long chunkKey(int cx, int cz) {
    return (long) cx & 0xFFFFFFFFL | ((long) cz & 0xFFFFFFFFL) << 32;
  }

  /** A growable int list without boxing, for coupling resolution. */
  private static final class IntList {
    int[] data = new int[8];
    int size;

    void add(int v) {
      if (size == data.length) {
        data = java.util.Arrays.copyOf(data, size * 2);
      }
      data[size++] = v;
    }

    int size() {
      return size;
    }

    int[] toArray() {
      return java.util.Arrays.copyOf(data, size);
    }
  }

  private static final class FloatList {
    float[] data = new float[8];
    int size;

    void add(float v) {
      if (size == data.length) {
        data = java.util.Arrays.copyOf(data, size * 2);
      }
      data[size++] = v;
    }

    float get(int i) {
      return data[i];
    }

    void set(int i, float v) {
      data[i] = v;
    }

    float[] toArray() {
      return java.util.Arrays.copyOf(data, size);
    }
  }
}
