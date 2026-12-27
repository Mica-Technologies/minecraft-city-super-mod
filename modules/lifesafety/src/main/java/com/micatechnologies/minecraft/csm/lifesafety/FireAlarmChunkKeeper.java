package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.CsmConfig;
import com.micatechnologies.minecraft.csm.api.firealarm.FireAlarmPanelRegistry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.ForgeChunkManager.Ticket;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Keeps the chunk of every fire alarm control panel that is sounding loaded, with one Forge chunk
 * loading ticket per panel, owned by the Life Safety mod ({@code csm_lifesafety}).
 *
 * <h2>Why</h2>
 * Everything a fire alarm does runs from its panel's tile entity: the panel picks the listeners and
 * sends the sound and strobe packets, and a NAC booster reads the panel's state. A panel whose chunk
 * unloads takes all of it with it, so on a server a large building went silent at its far end, as
 * soon as no player stood within view distance of the panel, and stayed silent although the alarm
 * was latched.
 *
 * <h2>Lifecycle</h2>
 * <ul>
 *   <li><b>Hold:</b> a panel asks for its ticket ({@link #hold}) when it goes into fire alarm or
 *   starts the storm warning, when it loads already in one, and once a second while in one (a
 *   no-op when held), so a ticket refused once is asked for again later.</li>
 *   <li><b>Release:</b> on reset with no storm warning running, on the storm ending with no alarm,
 *   when the panel block is broken or replaced ({@code invalidate}), and by the sweep below.</li>
 *   <li><b>Restore:</b> Forge saves tickets with the world. On load the callback takes every saved
 *   ticket back without touching the world (Forge runs it inside the world's load event), and the
 *   sweep validates them once the chunk has loaded: a ticket whose position is no longer a panel,
 *   or whose panel is no longer sounding, is released.</li>
 *   <li><b>Sweep:</b> every {@link #SWEEP_TICKS} each world's held positions are checked, so a
 *   ticket can never outlive its reason (a panel removed by an editor that skips
 *   {@code invalidate}, a setting turned off, a reset missed).</li>
 * </ul>
 *
 * <p>Forge limits the tickets a mod may hold per world ({@code config/forgeChunkLoading.cfg},
 * 200 by default). A refused request is logged once per world, and requests stop for
 * {@link #REFUSED_BACKOFF_TICKS} so a building full of panels does not ask every second.</p>
 *
 * <p>Server thread only.</p>
 *
 * @since 2026.12
 */
public final class FireAlarmChunkKeeper {

  private static final Logger LOGGER = LogManager.getLogger("csm_lifesafety");

  /** The ticket's own data: the panel's position, as {@link BlockPos#toLong()}. */
  static final String PANEL_KEY = "panel";

  /** How often each world's held tickets are checked, in ticks. */
  static final int SWEEP_TICKS = 100;

  /** After Forge refuses a ticket, how long before asking again, in ticks. */
  static final int REFUSED_BACKOFF_TICKS = 1200;

  /** The held tickets, by dimension and panel. */
  private static final Book<Ticket> BOOK = new Book<>();

  /** Per dimension: the world time before which no ticket is asked for, after a refusal. */
  private static final Map<Integer, Long> REFUSED_UNTIL = new HashMap<>();

  /** Dimensions whose refusal has been logged, so it is logged once. */
  private static final Set<Integer> REFUSAL_LOGGED = new HashSet<>();

  private FireAlarmChunkKeeper() {
  }

  /**
   * Whether a panel in this state keeps its chunk loaded: while its appliances sound or flash,
   * which is a fire alarm (silenced or not: the strobes still flash) or the storm warning.
   *
   * @param alarm whether it is in fire alarm
   * @param storm whether it is running the storm warning
   *
   * @return whether it should hold a ticket
   */
  public static boolean wantsChunk(boolean alarm, boolean storm) {
    return alarm || storm;
  }

  /**
   * Makes sure a panel holds a ticket for its chunk. Does nothing if it already does, if the
   * setting is off, on a client, or while Forge's refusal backs off.
   *
   * @param world the panel's world
   * @param pos   the panel
   */
  public static void hold(World world, BlockPos pos) {
    if (world == null || world.isRemote || !CsmConfig.isFireAlarmKeepPanelsLoaded()
        || CsmLifeSafety.instance == null) {
      return;
    }
    int dim = world.provider.getDimension();
    if (BOOK.contains(dim, pos)) {
      return;
    }
    long now = world.getTotalWorldTime();
    Long until = REFUSED_UNTIL.get(dim);
    if (until != null && now < until) {
      return;
    }
    Ticket ticket;
    try {
      ticket = ForgeChunkManager.requestTicket(CsmLifeSafety.instance, world,
          ForgeChunkManager.Type.NORMAL);
    } catch (RuntimeException e) {
      // No callback registered (cannot happen once preInit has run); never break the panel
      LOGGER.warn("Could not ask Forge to keep the fire alarm panel at {} loaded", pos, e);
      ticket = null;
    }
    if (ticket == null) {
      REFUSED_UNTIL.put(dim, now + REFUSED_BACKOFF_TICKS);
      if (REFUSAL_LOGGED.add(dim)) {
        LOGGER.warn("Forge refused a chunk loading ticket for the fire alarm panel at {} in "
                + "dimension {}: csm_lifesafety holds {} already, the most "
                + "config/forgeChunkLoading.cfg allows it. Panels past the limit go quiet when "
                + "their chunk unloads. Raise the limit for csm_lifesafety there, or set "
                + "fireAlarms.keepAlarmingPanelsLoaded=false in csm.cfg to stop asking. Logged "
                + "once per dimension.", pos, dim, BOOK.count(dim));
      }
      return;
    }
    ticket.getModData().setLong(PANEL_KEY, pos.toLong());
    BOOK.put(dim, pos.toImmutable(), ticket);
    ForgeChunkManager.forceChunk(ticket, new ChunkPos(pos));
  }

  /**
   * Releases a panel's ticket, if it holds one.
   *
   * @param world the panel's world
   * @param pos   the panel
   */
  public static void release(World world, BlockPos pos) {
    if (world == null || world.isRemote) {
      return;
    }
    Ticket ticket = BOOK.remove(world.provider.getDimension(), pos);
    if (ticket != null) {
      ForgeChunkManager.releaseTicket(ticket);
      releaseLater(world, new ChunkPos(pos));
    }
  }

  /** Chunks to let go of at the end of the tick, by dimension; see {@link #releaseLater}. */
  private static final Map<Integer, Set<ChunkPos>> TO_RELEASE = new HashMap<>();

  /**
   * Lets a chunk this system loaded go again at the end of the tick, if no player is watching it
   * and nothing holds it. In 1.12 a chunk loaded on demand (a woken panel, an area link's box) or
   * let go by a ticket is unloaded only once a player has watched it and walked away: without
   * this it would stay loaded until the server stopped.
   *
   * @param world the chunk's world
   * @param chunk the chunk
   */
  public static void releaseLater(World world, ChunkPos chunk) {
    if (world == null || world.isRemote || chunk == null) {
      return;
    }
    TO_RELEASE.computeIfAbsent(world.provider.getDimension(), d -> new HashSet<>()).add(chunk);
  }

  private static void releasePending(World world) {
    Set<ChunkPos> pending = TO_RELEASE.remove(world.provider.getDimension());
    if (pending == null || !(world instanceof WorldServer)) {
      return;
    }
    WorldServer ws = (WorldServer) world;
    for (ChunkPos cp : pending) {
      if (ws.getPlayerChunkMap().contains(cp.x, cp.z)
          || ForgeChunkManager.getPersistentChunksFor(ws).containsKey(cp)) {
        continue;
      }
      Chunk loaded = ws.getChunkProvider().getLoadedChunk(cp.x, cp.z);
      if (loaded != null) {
        ws.getChunkProvider().queueUnload(loaded);
      }
    }
  }

  /**
   * Whether a panel holds a ticket.
   *
   * @param world the panel's world
   * @param pos   the panel
   *
   * @return whether its chunk is kept loaded by this class
   */
  public static boolean isHeld(World world, BlockPos pos) {
    return world != null && BOOK.contains(world.provider.getDimension(), pos);
  }

  /**
   * How many panels hold a ticket in a world.
   *
   * @param world the world
   *
   * @return the count
   */
  public static int heldCount(World world) {
    return world == null ? 0 : BOOK.count(world.provider.getDimension());
  }

  /**
   * Checks every held ticket of a world against the world: released unless its position still
   * holds a panel that wants its chunk. A ticket whose chunk is not loaded yet (one just restored)
   * has its chunk loaded first, which is what the ticket is for.
   */
  static void sweep(World world) {
    int dim = world.provider.getDimension();
    for (BlockPos pos : BOOK.positions(dim)) {
      if (!world.isBlockLoaded(pos)) {
        world.getChunk(pos);
      }
      TileEntity te = world.getTileEntity(pos);
      boolean keep = CsmConfig.isFireAlarmKeepPanelsLoaded()
          && te instanceof TileEntityFireAlarmControlPanel
          && !te.isInvalid()
          && ((TileEntityFireAlarmControlPanel) te).wantsChunkLoaded();
      if (!keep) {
        release(world, pos);
      }
    }
  }

  /**
   * The tickets to keep of those Forge read back for a world: those that name a panel, one per
   * panel, at most as many as the mod may hold.
   *
   * @param tickets    the tickets read back
   * @param panelOf    a ticket's panel, {@code null} for none
   * @param maxTickets the most the mod may hold
   * @param <T>        the ticket type
   *
   * @return the tickets to keep, in order
   */
  static <T> List<T> chooseRestored(List<T> tickets, Function<T, BlockPos> panelOf,
      int maxTickets) {
    Map<BlockPos, T> kept = new LinkedHashMap<>();
    for (T ticket : tickets) {
      BlockPos pos = panelOf.apply(ticket);
      if (pos != null && !kept.containsKey(pos) && kept.size() < maxTickets) {
        kept.put(pos, ticket);
      }
    }
    return new ArrayList<>(kept.values());
  }

  private static BlockPos panelOf(Ticket ticket) {
    return ticket.getModData().hasKey(PANEL_KEY)
        ? BlockPos.fromLong(ticket.getModData().getLong(PANEL_KEY)) : null;
  }

  /**
   * Forge's callbacks for the tickets saved with a world. The ordered one picks which to keep (a
   * ticket it does not return is released by Forge); the plain one re-forces them and books them.
   * Neither reads the world, which is still loading: the sweep checks each one later.
   */
  public static final class Callback implements ForgeChunkManager.OrderedLoadingCallback {

    @Override
    public List<Ticket> ticketsLoaded(List<Ticket> tickets, World world, int maxTicketCount) {
      return chooseRestored(tickets, FireAlarmChunkKeeper::panelOf, maxTicketCount);
    }

    @Override
    public void ticketsLoaded(List<Ticket> tickets, World world) {
      int dim = world.provider.getDimension();
      for (Ticket ticket : tickets) {
        BlockPos pos = panelOf(ticket);
        if (pos == null || BOOK.contains(dim, pos)) {
          ForgeChunkManager.releaseTicket(ticket);
          continue;
        }
        BOOK.put(dim, pos, ticket);
        ForgeChunkManager.forceChunk(ticket, new ChunkPos(pos));
      }
      if (!tickets.isEmpty()) {
        LOGGER.info("Restored {} fire alarm panel chunk ticket(s) in dimension {}; each is "
            + "checked once its chunk loads", BOOK.count(dim), dim);
      }
    }
  }

  /** The sweep, and forgetting a world's tickets when Forge drops them with the world. */
  public static final class Events {

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
      if (event.phase != TickEvent.Phase.END || event.world.isRemote) {
        return;
      }
      World world = event.world;
      if (TO_RELEASE.containsKey(world.provider.getDimension())) {
        releasePending(world);
      }
      if (world.getTotalWorldTime() % SWEEP_TICKS != 0
          || BOOK.count(world.provider.getDimension()) == 0) {
        return;
      }
      try {
        sweep(world);
      } catch (RuntimeException e) {
        LOGGER.error("Error checking the fire alarm panels' chunk tickets", e);
      }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
      if (event.getWorld().isRemote) {
        return;
      }
      // Forge forgets the world's tickets itself (they were saved with it)
      int dim = event.getWorld().provider.getDimension();
      BOOK.clear(dim);
      TO_RELEASE.remove(dim);
      REFUSED_UNTIL.remove(dim);
      REFUSAL_LOGGED.remove(dim);
      FireAlarmPanelRegistry.clearDimension(dim);
    }
  }

  /**
   * Which panel holds which ticket, by dimension. Generic in the ticket so it can be tested
   * without a world.
   *
   * @param <T> the ticket type
   */
  static final class Book<T> {

    private final Map<Integer, Map<BlockPos, T>> byDim = new HashMap<>();

    boolean contains(int dim, BlockPos pos) {
      Map<BlockPos, T> m = byDim.get(dim);
      return m != null && pos != null && m.containsKey(pos);
    }

    void put(int dim, BlockPos pos, T ticket) {
      byDim.computeIfAbsent(dim, k -> new HashMap<>()).put(pos.toImmutable(), ticket);
    }

    T remove(int dim, BlockPos pos) {
      Map<BlockPos, T> m = byDim.get(dim);
      if (m == null || pos == null) {
        return null;
      }
      T t = m.remove(pos);
      if (m.isEmpty()) {
        byDim.remove(dim);
      }
      return t;
    }

    int count(int dim) {
      Map<BlockPos, T> m = byDim.get(dim);
      return m == null ? 0 : m.size();
    }

    /** A copy, safe to release from while walking. */
    List<BlockPos> positions(int dim) {
      Map<BlockPos, T> m = byDim.get(dim);
      return m == null ? Collections.emptyList() : new ArrayList<>(m.keySet());
    }

    void clear(int dim) {
      byDim.remove(dim);
    }
  }
}
