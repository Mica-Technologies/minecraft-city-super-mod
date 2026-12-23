package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.CsmServerThread;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Conveyor lines: the cells joined by passing items to each other, which start, stop and reverse
 * together and warn before they start. Server only.
 *
 * <p>A line is never stored. When something could change one (a cell's power changes, a cell is
 * placed or broken, a cell that was saved stopped loads), that position is queued, and at the
 * end of the world's tick each queued line is found by a flood from its cell (at most
 * {@link #MAX_CELLS} cells, never into an unloaded chunk), its demand read from its cells' modes
 * and power ({@link ConveyorRedstoneMode#demand}), and {@link ConveyorStartSequence#decide} says
 * what to do. Every cell's motion lives in its own block state (stopped, reversed), which is what
 * the client reads to predict items, and what the line sets. Floods happen only on those events,
 * so a running line costs nothing here; a line queued twice in a tick is flooded once.</p>
 *
 * <p>The warning devices ({@link TileEntityConveyorWarning}) and status panels
 * ({@link TileEntityConveyorStatusPanel}) register here while loaded. One within a block of any
 * cell of a line (its 3 x 3 x 3 neighbourhood) is that line's device.</p>
 *
 * @since 2026.12
 */
public final class ConveyorLines {

  /** The most cells a line floods to. */
  public static final int MAX_CELLS = 4096;

  private static final class PendingStart {

    final BlockPos seed;
    final ConveyorStartSequence.Pending pending;

    PendingStart(BlockPos seed, ConveyorStartSequence.Pending pending) {
      this.seed = seed;
      this.pending = pending;
    }
  }

  private static final class WorldLines {

    final Set<BlockPos> queued = new LinkedHashSet<>();
    final List<PendingStart> pending = new ArrayList<>();
    final Set<BlockPos> devices = new HashSet<>();
    final Set<BlockPos> estops = new HashSet<>();
  }

  private static final Map<World, WorldLines> WORLDS = new WeakHashMap<>();

  private ConveyorLines() {
  }

  private static WorldLines of(World world) {
    return WORLDS.computeIfAbsent(world, w -> new WorldLines());
  }

  /** Queues the line through {@code pos} to be looked at this tick. */
  public static void request(World world, BlockPos pos) {
    if (world.isRemote) {
      return;
    }
    CsmServerThread.run(world, () -> of(world).queued.add(pos.toImmutable()));
  }

  /** Queues the lines a cell could join or split: its own and every neighbour's. */
  public static void requestAround(World world, BlockPos pos) {
    request(world, pos);
    for (EnumFacing f : EnumFacing.values()) {
      request(world, pos.offset(f));
    }
    for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
      request(world, pos.offset(f).up());
      request(world, pos.offset(f).down());
    }
  }

  /** Queues every line with a cell within a block of {@code pos} (a device's neighbourhood). */
  public static void requestNear(World world, BlockPos pos) {
    if (world.isRemote) {
      return;
    }
    for (BlockPos p : BlockPos.getAllInBoxMutable(pos.add(-1, -1, -1), pos.add(1, 1, 1))) {
      if (world.isBlockLoaded(p) && world.getBlockState(p).getBlock() instanceof IConveyorBlock) {
        request(world, p);
      }
    }
  }

  static void addEStop(World world, BlockPos pos) {
    if (!world.isRemote) {
      of(world).estops.add(pos.toImmutable());
    }
  }

  static void removeEStop(World world, BlockPos pos, TileEntity leaving) {
    if (!world.isRemote && !isReplaced(world, pos, leaving)) {
      WorldLines lines = WORLDS.get(world);
      if (lines != null) {
        lines.estops.remove(pos);
      }
    }
  }

  static void addDevice(World world, BlockPos pos) {
    if (!world.isRemote) {
      of(world).devices.add(pos.toImmutable());
    }
  }

  static void removeDevice(World world, BlockPos pos, TileEntity leaving) {
    if (!world.isRemote && !isReplaced(world, pos, leaving)) {
      WorldLines lines = WORLDS.get(world);
      if (lines != null) {
        lines.devices.remove(pos);
      }
    }
  }

  /**
   * Whether another device has already loaded where one is leaving: its chunk went and came back
   * before the old one was let go, and taking the position away would lose the new one.
   */
  private static boolean isReplaced(World world, BlockPos pos, TileEntity leaving) {
    if (!world.isBlockLoaded(pos)) {
      return false;
    }
    TileEntity now = world.getChunk(pos).getTileEntity(pos, Chunk.EnumCreateEntityType.CHECK);
    return now != null && now != leaving && !now.isInvalid()
        && now.getClass() == leaving.getClass();
  }

  /**
   * Looks for the emergency stops and devices beside a line in the world itself, and lists any
   * that are not. Loading and unloading keep the lists right, but a stop that was missed must
   * never let its line start, so this is done before one does (and only then: it reads every
   * block round every cell).
   */
  private static void findDevices(World world, WorldLines lines, List<BlockPos> cells) {
    Set<BlockPos> seen = new HashSet<>();
    for (BlockPos cell : cells) {
      for (BlockPos.MutableBlockPos p : BlockPos.getAllInBoxMutable(cell.add(-1, -1, -1),
          cell.add(1, 1, 1))) {
        if (seen.contains(p)) {
          continue;
        }
        BlockPos at = p.toImmutable();
        seen.add(at);
        if (!world.isBlockLoaded(at)) {
          continue;
        }
        Block block = world.getBlockState(at).getBlock();
        if (block instanceof BlockConveyorEStop) {
          lines.estops.add(at);
        } else if (block instanceof BlockConveyorWarning
            || block instanceof BlockConveyorStatusPanel) {
          lines.devices.add(at);
        }
      }
    }
  }

  /** The tick and world lifecycle events. */
  public static final class Events {

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
      if (event.phase == TickEvent.Phase.END && !event.world.isRemote) {
        tick(event.world);
      }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
      ConveyorSensors.clear(event.getWorld());
      if (!event.getWorld().isRemote) {
        CsmServerThread.run(event.getWorld(), () -> WORLDS.remove(event.getWorld()));
      }
    }
  }

  private static void tick(World world) {
    WorldLines lines = WORLDS.get(world);
    if (lines == null) {
      return;
    }
    long now = world.getTotalWorldTime();
    for (PendingStart p : lines.pending) {
      if (now >= p.pending.due) {
        lines.queued.add(p.seed);
      }
    }
    if (lines.queued.isEmpty()) {
      return;
    }
    List<BlockPos> todo = new ArrayList<>(lines.queued);
    lines.queued.clear();
    Set<BlockPos> done = new HashSet<>();
    for (BlockPos seed : todo) {
      if (done.contains(seed) || !world.isBlockLoaded(seed)) {
        continue;
      }
      IBlockState state = world.getBlockState(seed);
      if (!(state.getBlock() instanceof IConveyorBlock)) {
        continue;
      }
      List<BlockPos> cells = flood(world, seed);
      done.addAll(cells);
      evaluate(world, lines, cells, now);
    }
  }

  /** The cells of the line through {@code seed}: every cell reached by passing items on. */
  static List<BlockPos> flood(World world, BlockPos seed) {
    List<BlockPos> cells = new ArrayList<>();
    Set<BlockPos> seen = new HashSet<>();
    ArrayDeque<BlockPos> queue = new ArrayDeque<>();
    queue.add(seed);
    seen.add(seed);
    List<BlockPos> scratch = new ArrayList<>();
    List<BlockPos> theirs = new ArrayList<>();
    while (!queue.isEmpty() && cells.size() < MAX_CELLS) {
      BlockPos pos = queue.poll();
      IBlockState state = world.getBlockState(pos);
      IConveyorBlock block = (IConveyorBlock) state.getBlock();
      cells.add(pos);
      scratch.clear();
      block.outputs(pos, state, scratch);
      block.peers(pos, state, scratch);
      // and every neighbour that passes items to this cell
      for (EnumFacing f : EnumFacing.values()) {
        addIfFeeds(world, pos, pos.offset(f), scratch, theirs);
      }
      for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
        addIfFeeds(world, pos, pos.offset(f).up(), scratch, theirs);
        addIfFeeds(world, pos, pos.offset(f).down(), scratch, theirs);
      }
      for (BlockPos next : scratch) {
        if (!seen.contains(next) && world.isBlockLoaded(next)
            && world.getBlockState(next).getBlock() instanceof IConveyorBlock) {
          seen.add(next);
          queue.add(next);
        }
      }
    }
    return cells;
  }

  private static void addIfFeeds(World world, BlockPos to, BlockPos from, List<BlockPos> out,
      List<BlockPos> theirs) {
    if (!world.isBlockLoaded(from)) {
      return;
    }
    IBlockState state = world.getBlockState(from);
    Block block = state.getBlock();
    if (!(block instanceof IConveyorBlock)) {
      return;
    }
    theirs.clear();
    ((IConveyorBlock) block).outputs(from, state, theirs);
    ((IConveyorBlock) block).peers(from, state, theirs);
    if (theirs.contains(to)) {
      out.add(from);
    }
  }

  private static void evaluate(World world, WorldLines lines, List<BlockPos> cells, long now) {
    ConveyorRedstoneMode[] modes = new ConveyorRedstoneMode[cells.size()];
    boolean[] powered = new boolean[cells.size()];
    ConveyorStartSequence.Motion current = null;
    for (int i = 0; i < cells.size(); i++) {
      BlockPos pos = cells.get(i);
      IBlockState state = world.getBlockState(pos);
      IConveyorBlock block = (IConveyorBlock) state.getBlock();
      modes[i] = ConveyorRedstoneMode.STOP;
      if (!block.votes(state)) {
        continue;   // no motor (rollers, chutes), or its redstone is its own (an accumulation zone)
      }
      TileEntity te = world.getTileEntity(pos);
      if (te instanceof TileEntityConveyor) {
        modes[i] = ((TileEntityConveyor) te).getMode();
      }
      powered[i] = world.isBlockPowered(pos);
      if (block.drivenByLine(state)) {
        ConveyorStartSequence.Motion m = block.motionOf(state);
        current = current == null || current == m ? m : ConveyorStartSequence.Motion.MIXED;
      }
    }
    if (current == null) {
      current = ConveyorStartSequence.Motion.FORWARD;
    }
    Set<BlockPos> cellSet = new HashSet<>(cells);
    boolean estop = latchedNear(world, lines, cellSet);
    ConveyorStartSequence.Motion demanded = ConveyorRedstoneMode.demand(modes, powered, estop);
    if (demanded != ConveyorStartSequence.Motion.STOPPED && demanded != current) {
      // about to start: make sure no latched stop has been missed
      findDevices(world, lines, cells);
      estop = latchedNear(world, lines, cellSet);
      demanded = ConveyorRedstoneMode.demand(modes, powered, estop);
    }
    PendingStart pending = null;
    for (Iterator<PendingStart> it = lines.pending.iterator(); it.hasNext(); ) {
      PendingStart p = it.next();
      if (cellSet.contains(p.seed)) {
        it.remove();
        if (pending == null) {
          pending = p;
        }
      }
    }
    List<TileEntityConveyorWarning> devices = devicesOf(world, lines, cellSet,
        TileEntityConveyorWarning.class);
    int warnTicks = 0;
    for (TileEntityConveyorWarning d : devices) {
      warnTicks = Math.max(warnTicks, d.startupWarnTicks());
    }
    ConveyorStartSequence.Action action = ConveyorStartSequence.decide(current, demanded,
        pending == null ? null : pending.pending, warnTicks, now);
    if (action.apply != null) {
      for (BlockPos pos : cells) {
        IBlockState state = world.getBlockState(pos);
        IBlockState next = ((IConveyorBlock) state.getBlock()).withMotion(state, action.apply);
        if (next != state) {
          world.setBlockState(pos, next, 2);
        }
      }
    }
    if (action.pending != null) {
      lines.pending.add(new PendingStart(cells.get(0), action.pending));
    }
    for (TileEntityConveyorWarning d : devices) {
      d.setEStop(estop);
    }
    for (TileEntityConveyorStatusPanel p : devicesOf(world, lines, cellSet,
        TileEntityConveyorStatusPanel.class)) {
      p.lineEvaluated(estop, action.pending != null, cells.size());
    }
    if (action.warn) {
      for (TileEntityConveyorWarning d : devices) {
        d.startWarning(warnTicks);
      }
    } else if (pending != null && action.pending == null && demanded
        == ConveyorStartSequence.Motion.STOPPED) {
      for (TileEntityConveyorWarning d : devices) {
        d.cancelWarning();
      }
    }
  }

  private static <T> List<T> devicesOf(World world, WorldLines lines, Set<BlockPos> cells,
      Class<T> kind) {
    List<T> out = new ArrayList<>();
    for (BlockPos d : lines.devices) {
      if (!world.isBlockLoaded(d)) {
        continue;
      }
      if (nearAny(d, cells)) {
        TileEntity te = world.getTileEntity(d);
        if (kind.isInstance(te)) {
          out.add(kind.cast(te));
        }
      }
    }
    return out;
  }

  private static boolean latchedNear(World world, WorldLines lines, Set<BlockPos> cells) {
    for (BlockPos e : lines.estops) {
      if (world.isBlockLoaded(e) && nearAny(e, cells)) {
        TileEntity te = world.getTileEntity(e);
        if (te instanceof TileEntityConveyorEStop && ((TileEntityConveyorEStop) te).isLatched()) {
          return true;
        }
      }
    }
    return false;
  }

  private static boolean nearAny(BlockPos d, Set<BlockPos> cells) {
    for (int dx = -1; dx <= 1; dx++) {
      for (int dy = -1; dy <= 1; dy++) {
        for (int dz = -1; dz <= 1; dz++) {
          if (cells.contains(d.add(dx, dy, dz))) {
            return true;
          }
        }
      }
    }
    return false;
  }
}
