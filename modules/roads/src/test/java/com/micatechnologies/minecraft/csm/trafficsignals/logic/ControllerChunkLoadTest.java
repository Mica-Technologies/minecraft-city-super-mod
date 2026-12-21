package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.trafficsignals.BlockControllableTattleTaleBeacon;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalController;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The whole chunk load, through the tile entity: a running ADVANCED controller (the issue #445
 * program, {@link OverlapClearanceReplayTest}) is saved, a new tile entity is read from that NBT
 * into the same world, and its first tick must not flash and must leave every head as it was
 * when it adopts the saved ring stage; with a head that shows something else, or a save without
 * the stage, it clears from the display instead, still without a flash. A reset afterwards (a
 * panel edit) still flashes.
 */
class ControllerChunkLoadTest {

  private static final BlockPos CONTROLLER = new BlockPos(100, 64, 100);
  private static AbstractBlockControllableSignal head;

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
    for (Block b : CsmRegistry.getBlocks()) {
      if (b instanceof BlockControllableTattleTaleBeacon) {
        head = (AbstractBlockControllableSignal) b;
      }
    }
    if (head == null) {
      head = new BlockControllableTattleTaleBeacon();
    }
    // A pattern change syncs the controller to the clients, which writes its NBT through
    // TileEntity.writeToNBT, and that needs the tile entity's id.
    if (TileEntity.getKey(TileEntityTrafficSignalController.class) == null) {
      TileEntity.register("csm:test_traffic_signal_controller",
          TileEntityTrafficSignalController.class);
    }
  }

  /** A world of exactly the blocks put in it, every chunk loaded. */
  abstract static class StandInWorld extends World {

    Map<BlockPos, IBlockState> states;
    Map<BlockPos, TileEntity> tiles;
    long time;

    protected StandInWorld() {
      super(null, null, null, null, false);
    }

    @Override
    public IBlockState getBlockState(BlockPos pos) {
      return states.getOrDefault(pos.toImmutable(), Blocks.AIR.getDefaultState());
    }

    @Override
    public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
      states.put(pos.toImmutable(), state);
      return true;
    }

    @Override
    public boolean setBlockState(BlockPos pos, IBlockState state) {
      return setBlockState(pos, state, 3);
    }

    @Override
    @Nullable
    public TileEntity getTileEntity(BlockPos pos) {
      return tiles.get(pos.toImmutable());
    }

    @Override
    public boolean isBlockLoaded(BlockPos pos) {
      return true;
    }

    @Override
    public boolean isBlockLoaded(BlockPos pos, boolean allowEmpty) {
      return true;
    }

    @Override
    public long getTotalWorldTime() {
      return time;
    }

    @Override
    public long getWorldTime() {
      return 6000;
    }

    @Override
    public boolean isDaytime() {
      return true;
    }

    @Override
    public boolean isBlockPowered(BlockPos pos) {
      return true;
    }

    @Override
    public int getRedstonePowerFromNeighbors(BlockPos pos) {
      return 15;
    }

    @Override
    public void notifyBlockUpdate(BlockPos pos, IBlockState oldState, IBlockState newState,
        int flags) {
    }

    @Override
    public void markChunkDirty(BlockPos pos, TileEntity unusedTileEntity) {
    }

    @Override
    public void updateComparatorOutputLevel(BlockPos pos, Block blockIn) {
    }

    @Override
    public boolean checkLight(BlockPos pos) {
      return true;
    }

    @Override
    public void scheduleBlockUpdate(BlockPos pos, Block blockIn, int delay, int priority) {
    }
  }

  static class Concrete extends StandInWorld {

    @Override
    protected IChunkProvider createChunkProvider() {
      return null;
    }

    @Override
    protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
      return true;
    }
  }

  /** A stand-in world allocated without running World's constructor, which needs a server. */
  private static StandInWorld newWorld() throws Exception {
    Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
    f.setAccessible(true);
    sun.misc.Unsafe unsafe = (sun.misc.Unsafe) f.get(null);
    StandInWorld world = (StandInWorld) unsafe.allocateInstance(Concrete.class);
    world.states = new HashMap<>();
    world.tiles = new HashMap<>();
    return world;
  }

  /** Every position linked into the issue's circuits. */
  private static Set<BlockPos> linked(TrafficSignalControllerCircuits ckts) {
    Set<BlockPos> all = new LinkedHashSet<>();
    for (TrafficSignalControllerCircuit c : ckts.getCircuits()) {
      all.addAll(c.getThroughSignals());
      all.addAll(c.getLeftSignals());
      all.addAll(c.getRightSignals());
      all.addAll(c.getProtectedSignals());
      all.addAll(c.getFlashingLeftSignals());
      all.addAll(c.getPedestrianSignals());
      all.addAll(c.getPedestrianAccessorySignals());
    }
    return all;
  }

  private static Field field(String name) throws Exception {
    Field f = TileEntityTrafficSignalController.class.getDeclaredField(name);
    f.setAccessible(true);
    return f;
  }

  private static TileEntityTrafficSignalController load(StandInWorld world, NBTTagCompound nbt) {
    TileEntityTrafficSignalController te = new TileEntityTrafficSignalController();
    te.setWorld(world);
    te.setPos(CONTROLLER);
    world.tiles.put(CONTROLLER, te);
    te.readNBT(nbt);
    return te;
  }

  private static TrafficSignalPhase shown(TileEntityTrafficSignalController te) {
    NBTTagCompound nbt = te.writeNBT(new NBTTagCompound());
    return nbt.hasKey(TrafficSignalControllerNBTKeys.CURRENT_PHASE)
        ? TrafficSignalPhase.fromNBT(nbt.getCompoundTag(TrafficSignalControllerNBTKeys.CURRENT_PHASE))
        : null;
  }

  private static Map<BlockPos, Integer> colours(StandInWorld world, Set<BlockPos> heads) {
    Map<BlockPos, Integer> out = new HashMap<>();
    for (BlockPos pos : heads) {
      out.put(pos, world.getBlockState(pos).getValue(AbstractBlockControllableSignal.COLOR));
    }
    return out;
  }

  /** A world with a head at every linked position and a running controller on the issue's plan. */
  private static TileEntityTrafficSignalController runningController(StandInWorld world,
      TrafficSignalControllerCircuits ckts, long ticks) throws Exception {
    for (BlockPos pos : linked(ckts)) {
      world.states.put(pos, head.getDefaultState().withProperty(
          AbstractBlockControllableSignal.COLOR, AbstractBlockControllableSignal.SIGNAL_OFF));
    }
    NBTTagCompound nbt = new NBTTagCompound();
    nbt.setInteger(TrafficSignalControllerNBTKeys.MODE,
        TrafficSignalControllerMode.ADVANCED.toNBT());
    nbt.setInteger(TrafficSignalControllerNBTKeys.OPERATING_MODE,
        TrafficSignalControllerMode.ADVANCED.toNBT());
    nbt.setTag(TrafficSignalControllerNBTKeys.CIRCUITS, ckts.toNBT());
    nbt.setTag(TrafficSignalControllerNBTKeys.ADVANCED_PLAN,
        OverlapClearanceReplayTest.plan(false).toNBT());
    TileEntityTrafficSignalController te = load(world, nbt);
    for (world.time = 1000L; world.time < 1000L + ticks; world.time++) {
      te.update();
    }
    assertNotNull(field("advancedRuntime").get(te), "the controller runs its ADVANCED engine ("
        + field("operatingMode").get(te) + ", fault: " + field("currentFaultMessage").get(te)
        + ")");
    assertNotNull(shown(te), "and shows a phase");
    assertEquals(0L, field("startupFlashUntilTick").getLong(te), "not flashing");
    return te;
  }

  /** Ticks {@code te} until its first ADVANCED engine tick has run, returning what it shows. */
  private static void firstTick(StandInWorld world, TileEntityTrafficSignalController te)
      throws Exception {
    for (int i = 0; i < 10 && field("advancedRuntime").get(te) == null; i++) {
      world.time++;
      te.update();
    }
    assertNotNull(field("advancedRuntime").get(te), "the reloaded controller ticked");
    assertFalse((Boolean) field("verifyAdoption").get(te), "its first output was checked");
  }

  /** Runs {@code te} on, holding every change of phase to the conflict monitor. */
  private static void runOn(StandInWorld world, TileEntityTrafficSignalController te,
      TrafficSignalControllerCircuits ckts, TrafficSignalPhase from, long ticks) {
    TrafficSignalPhase prev = from;
    long end = world.time + ticks;
    while (world.time < end) {
      world.time++;
      te.update();
      TrafficSignalPhase now = shown(te);
      assertNotNull(now, "t=" + world.time);
      if (!now.equals(prev)) {
        String skipped =
            TrafficSignalControllerTickerUtilities.findSkippedClearance(prev, now, ckts);
        assertNull(skipped, "t=" + world.time + ": " + skipped);
        prev = now;
      }
      assertEquals(TrafficSignalControllerMode.ADVANCED,
          shownOperatingMode(te), "t=" + world.time + ": no flash");
    }
  }

  private static TrafficSignalControllerMode shownOperatingMode(
      TileEntityTrafficSignalController te) {
    return TrafficSignalControllerMode.fromNBT(te.writeNBT(new NBTTagCompound())
        .getInteger(TrafficSignalControllerNBTKeys.OPERATING_MODE));
  }

  @Test
  @DisplayName("chunk loads through the tile entity, again and again, adopt the saved stage: no "
      + "flash, no head changes, the conflict monitor never trips")
  void chunkLoadsAdoptTheSavedStage() throws Exception {
    StandInWorld world = newWorld();
    TrafficSignalControllerCircuits ckts = OverlapClearanceReplayTest.circuits();
    TileEntityTrafficSignalController te = runningController(world, ckts, 6000L);
    Set<BlockPos> heads = linked(ckts);
    long[] gaps = {37L, 91L, 150L, 13L, 64L, 211L, 5L, 120L, 77L, 33L};
    int reloads = 0;
    for (int round = 0; round < 40; round++) {
      NBTTagCompound saved = te.writeNBT(new NBTTagCompound());
      assertTrue(saved.hasKey(TrafficSignalControllerNBTKeys.ADVANCED_RUNTIME),
          "round " + round + ": the ring stage is saved with the phase");
      TrafficSignalPhase before = shown(te);
      Map<BlockPos, Integer> colours = colours(world, heads);

      te = load(world, saved);
      assertNull(field("advancedRuntime").get(te), "a chunk load brings no engine back");
      assertNotNull(field("savedServedState").get(te), "but the saved stage");
      // Saved again before its first tick, it writes the stage back as it was.
      assertEquals(saved.getCompoundTag(TrafficSignalControllerNBTKeys.ADVANCED_RUNTIME),
          te.writeNBT(new NBTTagCompound())
              .getCompoundTag(TrafficSignalControllerNBTKeys.ADVANCED_RUNTIME));
      firstTick(world, te);
      RingBarrierState engine = (RingBarrierState) field("advancedRuntime").get(te);
      assertTrue(engine.wasAdopted(), "round " + round + ": the saved stage is adopted");
      assertFalse(engine.isInEntryClearance(), "round " + round);
      assertEquals(0L, field("startupFlashUntilTick").getLong(te),
          "round " + round + ": a chunk load does not flash");
      assertEquals(TrafficSignalControllerMode.ADVANCED, shownOperatingMode(te));
      assertEquals(colours, colours(world, heads),
          "round " + round + ": no head changed at the chunk load");
      assertEquals(before, shown(te), "round " + round + ": the phase on display is the same");
      reloads++;
      runOn(world, te, ckts, before, gaps[round % gaps.length]);
    }
    assertEquals(40, reloads);

    // An edit afterwards still restarts through the start-up flash.
    Method reset = TileEntityTrafficSignalController.class.getDeclaredMethod("resetController",
        boolean.class, boolean.class);
    reset.setAccessible(true);
    reset.invoke(te, false, false);
    assertTrue(field("startupFlashUntilTick").getLong(te) > world.time,
        "a reset of the running controller (a panel edit) flashes first");
  }

  @Test
  @DisplayName("a head that shows another phase than the saved one (its chunk saved at another "
      + "time) makes the chunk load clear from the display through yellow and all red, "
      + "without a flash")
  void aDisagreeingHeadClearsFromTheDisplay() throws Exception {
    StandInWorld world = newWorld();
    TrafficSignalControllerCircuits ckts = OverlapClearanceReplayTest.circuits();
    TileEntityTrafficSignalController te = runningController(world, ckts, 6000L);
    NBTTagCompound saved = te.writeNBT(new NBTTagCompound());
    TrafficSignalPhase before = shown(te);
    // The eastbound left (phase 5) head saved at another time, showing another colour.
    BlockPos stale = OverlapClearanceReplayTest.EB_LEFT.get(0);
    IBlockState state = world.getBlockState(stale);
    int colour = state.getValue(AbstractBlockControllableSignal.COLOR);
    int other = colour == AbstractBlockControllableSignal.SIGNAL_RED
        ? AbstractBlockControllableSignal.SIGNAL_GREEN : AbstractBlockControllableSignal.SIGNAL_RED;
    world.states.put(stale, state.withProperty(AbstractBlockControllableSignal.COLOR, other));
    assertEquals(stale, before.findHeadNotShowing(world));

    te = load(world, saved);
    firstTick(world, te);
    RingBarrierState engine = (RingBarrierState) field("advancedRuntime").get(te);
    assertFalse(engine.wasAdopted(), "the saved stage is not what the street shows");
    assertTrue(engine.isInEntryClearance(), "it clears from the display instead");
    assertEquals(0L, field("startupFlashUntilTick").getLong(te), "without a flash");
    runOn(world, te, ckts, before, 1600L);
  }

  @Test
  @DisplayName("a save from before the ring stage was kept clears from the display through "
      + "yellow and all red, without a flash; NBT without the key reads as no stage")
  void aLegacySaveClearsFromTheDisplay() throws Exception {
    StandInWorld world = newWorld();
    TrafficSignalControllerCircuits ckts = OverlapClearanceReplayTest.circuits();
    TileEntityTrafficSignalController te = runningController(world, ckts, 6000L);
    NBTTagCompound saved = te.writeNBT(new NBTTagCompound());
    saved.removeTag(TrafficSignalControllerNBTKeys.ADVANCED_RUNTIME);
    TrafficSignalPhase before = shown(te);

    te = load(world, saved);
    assertNull(field("savedServedState").get(te));
    assertFalse(te.writeNBT(new NBTTagCompound())
        .hasKey(TrafficSignalControllerNBTKeys.ADVANCED_RUNTIME), "nothing to write back");
    firstTick(world, te);
    RingBarrierState engine = (RingBarrierState) field("advancedRuntime").get(te);
    assertFalse(engine.wasAdopted());
    assertTrue(engine.isInEntryClearance());
    assertEquals(0L, field("startupFlashUntilTick").getLong(te), "without a flash");
    runOn(world, te, ckts, before, 1600L);
    // Once running normally again, the stage is saved again.
    assertTrue(te.writeNBT(new NBTTagCompound())
        .hasKey(TrafficSignalControllerNBTKeys.ADVANCED_RUNTIME));
  }

  @Test
  @DisplayName("a controller that is not ADVANCED, or shows nothing, saves no ring stage")
  void noStageWithoutAnAdvancedDisplay() {
    TileEntityTrafficSignalController te = new TileEntityTrafficSignalController();
    te.readNBT(new NBTTagCompound());
    assertFalse(te.writeNBT(new NBTTagCompound())
        .hasKey(TrafficSignalControllerNBTKeys.ADVANCED_RUNTIME));
  }
}
