package com.micatechnologies.minecraft.csm.transit.board;

import com.micatechnologies.minecraft.csm.transit.stop.BusAgency;
import com.micatechnologies.minecraft.csm.transit.stop.BusDepartures;
import com.micatechnologies.minecraft.csm.transit.stop.IBusStopSource;
import com.micatechnologies.minecraft.csm.transit.stop.TileEntityBusStopFlag;
import com.micatechnologies.minecraft.csm.transit.stop.TransitRoute;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/**
 * The bus stops a departure board or a bay display can see: every bus stop flag within
 * {@link #CHUNK_REACH} chunks of the board's chunk (or the departure board's own reach, up to
 * {@link #MAX_CHUNK_REACH}) and {@link #HEIGHT_REACH} blocks of its sixteen-block band of height,
 * each one a bay. Past the default reach only the flags given a bay number count: a station's bays
 * are numbered when it is built, and the street stops round it are not, so a board set to look
 * a long way picks up its own station without the stops along the streets outside it. Client side, and looked up rather than linked:
 * a board has nothing to configure but the agency it shows, and a stop is added to a station by
 * building it.
 *
 * <p><b>Bays.</b> A flag the builder gave a bay number ({@link IBusStopSource#getStopBayNumber})
 * is that bay. The others are numbered in world order -- west to east, then north to south, then
 * bottom to top -- each taking the lowest number no flag has claimed, so every board and bay
 * display looking at the same stops numbers them alike, whichever way it faces. At most
 * {@link #MAX_BAYS} are kept, the first in world order.</p>
 *
 * <p><b>Cost.</b> One station is kept per chunk and height band and shared by every board in it,
 * so a bank of boards looks once. The lookup walks the loaded chunks' tile entity maps, never
 * block by block, and is repeated only every {@link #RESCAN_TICKS} ticks; the departures are
 * worked out once a minute of the countdown for each agency filter. Cleared on disconnect
 * ({@link #clear}).</p>
 *
 * @since 2026.9
 */
public final class BusStation {

  /** Chunks looked at each way from the board's own, unless a departure board sets its own. */
  public static final int CHUNK_REACH = 2;
  /**
   * The furthest a departure board can be set to look, in chunks each way: a 17 x 17 chunk
   * square, 272 blocks across, which covers the largest bus station that has been built.
   */
  public static final int MAX_CHUNK_REACH = 8;
  /** Blocks looked at above and below the board's band of height. */
  public static final int HEIGHT_REACH = 12;
  /** The most bays a station has. */
  public static final int MAX_BAYS = 64;
  /** The most departures listed: two buses of every route of every bay. */
  public static final int MAX_DEPARTURES =
      MAX_BAYS * TransitRoute.MAX_PER_LINE * BusDepartures.PER_ROUTE;
  /** How often the stops are looked for again. */
  private static final long RESCAN_TICKS = 100;
  /** Filters: 0 every agency, then one per agency. */
  public static final int FILTERS = BusAgency.values().length + 1;

  private static final Map<Long, BusStation> STATIONS = new HashMap<>();

  private final World world;
  private final long scannedAt;
  private final int bays;
  private final BlockPos[] bayPos = new BlockPos[MAX_BAYS];
  private final BusAgency[] bayAgency = new BusAgency[MAX_BAYS];
  private final int[] bayColour = new int[MAX_BAYS];
  private final int[][] bayRoutes = new int[MAX_BAYS][TransitRoute.MAX_PER_LINE];
  private final int[] bayRouteCount = new int[MAX_BAYS];
  private final int[] bayNumber = new int[MAX_BAYS];
  /** Whether a bay's number was set on its flag, rather than counted out. */
  private final boolean[] bayNumberSet = new boolean[MAX_BAYS];
  private final Departures[] departures = new Departures[FILTERS];

  /** A board's list of departures, soonest first. */
  public static final class Departures {

    private long minute = Long.MIN_VALUE;
    private int count;
    private final int[] route = new int[MAX_DEPARTURES];
    private final int[] bay = new int[MAX_DEPARTURES];
    private final int[] index = new int[MAX_DEPARTURES];
    private final int[] minutes = new int[MAX_DEPARTURES];
    private final int[] agency = new int[MAX_DEPARTURES];

    /** How many departures are listed. */
    public int count() {
      return count;
    }

    /** A departure's route number. */
    public int route(int i) {
      return route[i];
    }

    /** A departure's bay number, as it is shown: 1 to 99. */
    public int bay(int i) {
      return bay[i];
    }

    /** A departure's bay as an index into the station ({@link #bayPos}), 0 up. */
    public int bayIndex(int i) {
      return index[i];
    }

    /** A departure's minutes to go; 0 is due. */
    public int minutes(int i) {
      return minutes[i];
    }

    /**
     * A departure's agency: an ordinal of {@link BusAgency}, or for a custom agency
     * {@code -1 - colour} (its route colour, 0xRRGGBB); see {@link #colourOf}.
     */
    public int agency(int i) {
      return agency[i];
    }
  }

  private BusStation(World world, long scannedAt, List<IBusStopSource> stops) {
    this.world = world;
    this.scannedAt = scannedAt;
    int n = 0;
    for (IBusStopSource stop : stops) {
      if (n >= MAX_BAYS) {
        break;
      }
      int count = Math.min(TransitRoute.MAX_PER_LINE, stop.getStopRouteCount());
      if (stop instanceof TileEntityBusStopFlag && stop.getStopAgency() == null) {
        continue;   // a flag whose block is gone
      }
      bayPos[n] = stop.getStopPos();
      bayAgency[n] = stop.getStopAgency();
      bayColour[n] = stop.getStopColour() & 0xFFFFFF;
      int routes = 0;
      for (int i = 0; i < count; i++) {
        int route = stop.getStopRoute(i);
        if (route != 0) {
          bayRoutes[n][routes++] = route;
        }
      }
      bayRouteCount[n] = routes;
      bayNumber[n] = Math.max(0, Math.min(TileEntityBusStopFlag.MAX_BAY,
          stop.getStopBayNumber()));
      bayNumberSet[n] = bayNumber[n] > 0;
      n++;
    }
    bays = n;
    // The numbered bays keep their numbers; the rest take the lowest free ones in world order.
    boolean[] taken = new boolean[TileEntityBusStopFlag.MAX_BAY + 1];
    for (int b = 0; b < n; b++) {
      taken[bayNumber[b]] = true;
    }
    int next = 1;
    for (int b = 0; b < n; b++) {
      if (bayNumber[b] == 0) {
        while (taken[next]) {
          next++;
        }
        bayNumber[b] = next;
        taken[next] = true;
      }
    }
  }

  /**
   * The colour a departure's route is printed in.
   *
   * @param agency {@link Departures#agency}
   *
   * @return 0xRRGGBB
   */
  public static int colourOf(int agency) {
    return agency >= 0 ? BusAgency.values()[agency].getTextColour() : -1 - agency;
  }

  /**
   * The station a board at {@code pos} sees, looked up again if the last look is older than
   * {@link #RESCAN_TICKS}. Client side, render or client tick thread.
   *
   * @param world the client world
   * @param pos   the board
   *
   * @return the station, never null (it may have no bays)
   */
  public static BusStation at(World world, BlockPos pos) {
    return at(world, pos, CHUNK_REACH);
  }

  /**
   * The station a board at {@code pos} sees when it looks {@code reach} chunks each way.
   *
   * @param world the client world
   * @param pos   the board
   * @param reach chunks each way, clamped to 1 .. {@link #MAX_CHUNK_REACH}
   *
   * @return the station, never null (it may have no bays)
   */
  public static BusStation at(World world, BlockPos pos, int reach) {
    int r = clampReach(reach);
    int cx = pos.getX() >> 4;
    int cz = pos.getZ() >> 4;
    int band = pos.getY() >> 4;
    // A band is 16 blocks of height, so 16 bits of it covers any world; the reach takes the top 4.
    long key = ((long) (cx & 0x3FFFFF) << 42) | ((long) (cz & 0x3FFFFF) << 20)
        | ((long) (r & 0xF) << 16) | (band & 0xFFFF);
    long now = world.getTotalWorldTime();
    BusStation station = STATIONS.get(key);
    if (station == null || station.world != world || now - station.scannedAt >= RESCAN_TICKS
        || now < station.scannedAt) {
      station = scan(world, cx, cz, band, r, now);
      STATIONS.put(key, station);
    }
    return station;
  }

  /**
   * A reach in chunks as a board may hold it.
   *
   * @param reach chunks each way; 0 or less for the default
   *
   * @return 1 to {@link #MAX_CHUNK_REACH}
   */
  public static int clampReach(int reach) {
    return reach <= 0 ? CHUNK_REACH : Math.min(MAX_CHUNK_REACH, reach);
  }

  /** Forgets every station: on disconnect, so a new world starts clean. */
  public static void clear() {
    STATIONS.clear();
  }

  /**
   * Forgets the stations of a world being unloaded. A dimension change unloads the client world
   * without a disconnect, and each station holds its world, which would keep the old one in memory
   * until the next disconnect.
   *
   * @param world the world being unloaded
   */
  public static void forget(World world) {
    STATIONS.values().removeIf(station -> station.world == world);
  }

  private static BusStation scan(World world, int cx, int cz, int band, int reach, long now) {
    int y0 = band * 16 - HEIGHT_REACH;
    int y1 = band * 16 + 15 + HEIGHT_REACH;
    List<IBusStopSource> flags = new ArrayList<>();
    for (int x = cx - reach; x <= cx + reach; x++) {
      for (int z = cz - reach; z <= cz + reach; z++) {
        Chunk chunk = world.getChunkProvider().getLoadedChunk(x, z);
        if (chunk == null) {
          continue;
        }
        boolean numberedOnly = Math.abs(x - cx) > CHUNK_REACH || Math.abs(z - cz) > CHUNK_REACH;
        for (TileEntity te : chunk.getTileEntityMap().values()) {
          if (te instanceof IBusStopSource && !te.isInvalid() && ((IBusStopSource) te).isStopBay()
              && te.getPos().getY() >= y0 && te.getPos().getY() <= y1
              && (!numberedOnly || ((IBusStopSource) te).getStopBayNumber() > 0)) {
            flags.add((IBusStopSource) te);
          }
        }
      }
    }
    flags.sort(Comparator.comparingInt((IBusStopSource f) -> f.getStopPos().getX())
        .thenComparingInt(f -> f.getStopPos().getZ())
        .thenComparingInt(f -> f.getStopPos().getY()));
    return new BusStation(world, now, flags);
  }

  /**
   * How many bays the station has.
   *
   * @return 0 to {@link #MAX_BAYS}
   */
  public int bays() {
    return bays;
  }

  /**
   * The bay nearest a position within a reach, for a bay display.
   *
   * @param pos        the display
   * @param horizontal how far away the flag may be across
   * @param vertical   how far above or below
   *
   * @return the bay, 0 up, or -1 if none is that close
   */
  public int nearestBay(BlockPos pos, int horizontal, int vertical) {
    int best = -1;
    double bestDist = Double.MAX_VALUE;
    for (int i = 0; i < bays; i++) {
      BlockPos p = bayPos[i];
      int dx = Math.abs(p.getX() - pos.getX());
      int dz = Math.abs(p.getZ() - pos.getZ());
      int dy = Math.abs(p.getY() - pos.getY());
      if (dx > horizontal || dz > horizontal || dy > vertical) {
        continue;
      }
      double dist = dx * dx + dz * dz + dy * dy * 0.25;
      if (dist < bestDist) {
        bestDist = dist;
        best = i;
      }
    }
    return best;
  }

  /** A bay's flag position. */
  public BlockPos bayPos(int bay) {
    return bayPos[bay];
  }

  /** A bay's number as it is shown, 1 to 99: the flag's own, or the one counted out. */
  public int bayNumber(int bay) {
    return bayNumber[bay];
  }

  /**
   * Whether a bay's number was set on its flag (by sneak-clicking it, or {@code {bay:N}}),
   * rather than counted out by the boards. Only a set number is shown on the stop itself.
   */
  public boolean bayNumberSet(int bay) {
    return bayNumberSet[bay];
  }

  /** A bay's routes; the first {@link #bayRouteCount} are used. Read, never change. */
  public int[] bayRoutes(int bay) {
    return bayRoutes[bay];
  }

  /** How many routes a bay's flag carries. */
  public int bayRouteCount(int bay) {
    return bayRouteCount[bay];
  }

  /**
   * The departures a board shows, soonest first (then by bay, then by route), worked out once
   * a minute for each filter.
   *
   * @param filter 0 for every agency, else 1 + the agency's ordinal
   * @param minute the countdown's minute, {@link BusDepartures#minuteOf}
   *
   * @return the list; shared, read it before the next call
   */
  public Departures departures(int filter, long minute) {
    int f = Math.max(0, Math.min(FILTERS - 1, filter));
    Departures d = departures[f];
    if (d == null) {
      d = new Departures();
      departures[f] = d;
    }
    if (d.minute == minute) {
      return d;
    }
    d.minute = minute;
    int n = 0;
    for (int b = 0; b < bays; b++) {
      if (f != 0 && (bayAgency[b] == null || bayAgency[b].ordinal() != f - 1)) {
        continue;
      }
      int agencyCode = bayAgency[b] != null ? bayAgency[b].ordinal() : -1 - bayColour[b];
      BlockPos p = bayPos[b];
      for (int r = 0; r < bayRouteCount[b]; r++) {
        int route = bayRoutes[b][r];
        int next = BusDepartures.minutesToNext(route, p.getX(), p.getZ(), minute);
        for (int k = 0; k < BusDepartures.PER_ROUTE; k++) {
          n = insert(d, n, route, bayNumber[b], b, next + k * BusDepartures.headwayOf(route),
              agencyCode);
        }
      }
    }
    d.count = n;
    return d;
  }

  private static int insert(Departures d, int n, int route, int bay, int index, int minutes,
      int agency) {
    int at = n;
    while (at > 0 && after(d, at - 1, minutes, bay, route)) {
      d.route[at] = d.route[at - 1];
      d.bay[at] = d.bay[at - 1];
      d.index[at] = d.index[at - 1];
      d.minutes[at] = d.minutes[at - 1];
      d.agency[at] = d.agency[at - 1];
      at--;
    }
    d.route[at] = route;
    d.bay[at] = bay;
    d.index[at] = index;
    d.minutes[at] = minutes;
    d.agency[at] = agency;
    return n + 1;
  }

  /** Whether listed entry {@code i} goes after a departure with these values. */
  private static boolean after(Departures d, int i, int minutes, int bay, int route) {
    if (d.minutes[i] != minutes) {
      return d.minutes[i] > minutes;
    }
    if (d.bay[i] != bay) {
      return d.bay[i] > bay;
    }
    return d.route[i] > route;
  }
}
