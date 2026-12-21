package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.OverlapClearanceReplayTest.Monitor;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.OverlapClearanceReplayTest.Traffic;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierState.PedInterval;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierState.ServedMovement;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierState.ServedState;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierState.VehInterval;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.RingBarrierStateTest.Demand;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A chunk load of a running ADVANCED controller brings back the phase on display but not the ring
 * engine. Before issue #445 a fresh engine cold-started over that display; the released fix sent
 * the controller through the start-up flash instead. Now the controller saves a summary of the
 * ring stage with the phase ({@link RingBarrierState#servedState()}) and a chunk load adopts it
 * ({@link RingBarrierState#beginAdopting}): nothing on the street changes. When it cannot (no
 * summary in an older save, heads that disagree with the display, a stage the plan cannot run,
 * or a first output that would not reproduce the display) it clears from the display through
 * yellow and all red ({@link RingBarrierState#takingOver}). Neither flashes.
 *
 * <p>The issue's own program ({@link OverlapClearanceReplayTest}) is reloaded at every point of
 * its cycle, under recalls and under changing demand with both preempts and transit calls, and
 * every phase after the reload is held to that test's rules: no head from green to red without
 * a yellow, an overlap with its phase, nothing conflicting green together.</p>
 */
class ChunkLoadAdoptionTest {

  private static final long STEP = OverlapClearanceReplayTest.STEP;

  /** What the controller's chunk load built, and what its first tick showed. */
  static final class Reload {
    final RingBarrierState engine;
    final boolean adopted;
    /** The first tick's output; {@code null}: nothing changed. */
    final TrafficSignalPhase first;

    Reload(RingBarrierState engine, boolean adopted, TrafficSignalPhase first) {
      this.engine = engine;
      this.adopted = adopted;
      this.first = first;
    }
  }

  /**
   * Does what {@code TileEntityTrafficSignalController} does on a chunk load
   * ({@code takeOverAfterChunkLoad} and the check after the first tick in {@code onTick}): the
   * summary goes through NBT, is adopted when the heads agree, and the adopted engine is kept
   * only if its first output reproduces the display; otherwise the engine takes over from the
   * display.
   */
  static Reload reload(ServedState saved, TrafficSignalPhase shown, boolean headsAgree,
      TrafficSignalProgrammedPhasePlan plan, TrafficSignalControllerCircuits ckts, long now,
      RingBarrierState.DemandSource demand) {
    return reload(saved, shown, headsAgree, plan, ckts, now, demand, 0L, 0L);
  }

  /** {@link #reload} on a controller with red+amber and green flash times. */
  static Reload reload(ServedState saved, TrafficSignalPhase shown, boolean headsAgree,
      TrafficSignalProgrammedPhasePlan plan, TrafficSignalControllerCircuits ckts, long now,
      RingBarrierState.DemandSource demand, long redAmber, long greenFlash) {
    ServedState fromNbt = saved == null ? null : ServedState.fromNBT(saved.toNBT());
    if (fromNbt != null && headsAgree) {
      RingBarrierState engine = new RingBarrierState();
      engine.setRedAmberTicks(redAmber);
      engine.setGreenFlashTicks(greenFlash);
      engine.beginAdopting(fromNbt, shown);
      TrafficSignalPhase first =
          engine.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, now, demand);
      if (!engine.wasAdopted()) {
        return new Reload(engine, false, first); // it is already clearing from the display
      }
      if (RingBarrierState.reproduces(shown, first)) {
        return new Reload(engine, true, first);
      }
    }
    RingBarrierState engine = RingBarrierState.takingOver(shown);
    engine.setRedAmberTicks(redAmber);
    engine.setGreenFlashTicks(greenFlash);
    return new Reload(engine, false,
        engine.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, now, demand));
  }

  @Test
  @DisplayName("a chunk load at every point of the cycle adopts the saved stage: the street "
      + "shows exactly what it showed, nothing flashes, and the rules hold after it")
  void reloadAtEveryPointChangesNothing() throws Exception {
    TrafficSignalProgrammedPhasePlan plan = OverlapClearanceReplayTest.plan(false);
    TrafficSignalControllerCircuits ckts = OverlapClearanceReplayTest.circuits();
    Demand none = new Demand();
    RingBarrierState old = new RingBarrierState();
    TrafficSignalPhase shown = null;
    int points = 0;
    boolean[] stagesSeen = new boolean[ServedState.RED_AMBER + 1];
    for (long t = 0L; t < 6000L + 1400L; t += STEP) {
      TrafficSignalPhase p = old.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, t, none);
      shown = p != null ? p : shown;
      if (t < 6000L) {
        continue;
      }
      points++;
      ServedState saved = old.servedState();
      assertNotNull(saved, "t=" + t + ": the running engine has a stage to save");
      stagesSeen[saved.getStage(1)] = true;
      stagesSeen[saved.getStage(2)] = true;
      Monitor monitor = new Monitor(ckts, "reload at " + t);
      monitor.seed(shown);
      Reload r = reload(saved, shown, true, plan, ckts, t + STEP, none);
      assertTrue(r.adopted, "t=" + t + ": the saved stage is adopted");
      assertNull(r.first, "t=" + t + ": the reload changes nothing on the street");
      for (long u = t + 2 * STEP; u < t + 1600L; u += STEP) {
        monitor.observe(r.engine.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, u, none), u);
      }
      assertTrue(monitor.changes > 0, "t=" + t + ": the adopted engine runs on");
    }
    assertEquals(700, points);
    assertTrue(stagesSeen[ServedState.GREEN] && stagesSeen[ServedState.YELLOW]
        && stagesSeen[ServedState.RED_CLEAR],
        "green, yellow and red clearance were all reloaded");
  }

  @Test
  @DisplayName("with red+amber and a green flash on, a chunk load at every point of the cycle "
      + "still changes nothing: a red+amber and a flashing green are adopted as they were")
  void reloadWithRedAmberAndGreenFlashChangesNothing() throws Exception {
    TrafficSignalProgrammedPhasePlan plan = OverlapClearanceReplayTest.plan(false);
    TrafficSignalControllerCircuits ckts = OverlapClearanceReplayTest.circuits();
    Demand none = new Demand();
    RingBarrierState old = new RingBarrierState();
    old.setRedAmberTicks(40L);
    old.setGreenFlashTicks(60L);
    TrafficSignalPhase shown = null;
    boolean[] stagesSeen = new boolean[ServedState.RED_AMBER + 1];
    for (long t = 0L; t < 6000L + 1400L; t += STEP) {
      TrafficSignalPhase p = old.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, t, none);
      shown = p != null ? p : shown;
      if (t < 6000L) {
        continue;
      }
      ServedState saved = old.servedState();
      assertNotNull(saved, "t=" + t);
      stagesSeen[saved.getStage(1)] = true;
      stagesSeen[saved.getStage(2)] = true;
      Monitor monitor = new Monitor(ckts, "red+amber reload at " + t);
      monitor.seed(shown);
      Reload r = reload(saved, shown, true, plan, ckts, t + STEP, none, 40L, 60L);
      assertTrue(r.adopted, "t=" + t + ": the saved stage is adopted");
      assertNull(r.first, "t=" + t + ": the reload changes nothing on the street");
      for (long u = t + 2 * STEP; u < t + 1600L; u += STEP) {
        monitor.observe(r.engine.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, u, none), u);
      }
    }
    assertTrue(stagesSeen[ServedState.RED_AMBER] && stagesSeen[ServedState.GREEN_FLASH],
        "red+amber and flashing green were both reloaded");
  }

  @Test
  @DisplayName("a chunk load under changing demand, preempts and transit calls keeps the rules, "
      + "never flashes, and adopts the stage whenever the rings alone were showing it")
  void reloadUnderDemandKeepsTheRules() throws Exception {
    int adopted = 0;
    int cleared = 0;
    for (long seed = 1L; seed <= 3L; seed++) {
      boolean priority = seed == 3L;
      TrafficSignalProgrammedPhasePlan plan = OverlapClearanceReplayTest.plan(priority);
      TrafficSignalControllerCircuits ckts = OverlapClearanceReplayTest.circuits();
      Traffic traffic = new Traffic(400L + seed, true, seed != 1L, priority);
      RingBarrierState old = new RingBarrierState();
      TrafficSignalPhase shown = null;
      for (long t = 0L; t < 16_000L; t += STEP) {
        TrafficSignalPhase p = old.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, t,
            traffic.at(t));
        shown = p != null ? p : shown;
        if (t < 2000L || t % 40L != 0L) {
          continue;
        }
        // The same traffic from here on, for the reloaded engine.
        Traffic branch = new Traffic(400L + seed, true, seed != 1L, priority);
        for (long k = 0L; k <= t; k += STEP) {
          branch.at(k);
        }
        Monitor monitor = new Monitor(ckts, "seed " + seed + " reload at " + t);
        monitor.seed(shown);
        ServedState saved = old.servedState();
        Reload r = reload(saved, shown, true, plan, ckts, t + STEP, branch.at(t + STEP));
        if (r.adopted) {
          adopted++;
          assertNull(r.first, "t=" + t + ": an adopted reload changes nothing on the street");
        } else {
          cleared++;
          // No flash: the engine takes over at once, through yellow and all red.
          assertTrue(r.engine.isInEntryClearance(),
              "t=" + t + ": a reload that cannot adopt clears from the display");
          if (r.first != null) {
            monitor.observe(r.first, t + STEP);
          }
        }
        for (long u = t + 2 * STEP; u < t + 1200L; u += STEP) {
          monitor.observe(r.engine.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, u,
              branch.at(u)), u);
        }
      }
    }
    assertTrue(adopted > 600, "most reloads adopt the stage (" + adopted + " adopted, "
        + cleared + " cleared)");
    assertTrue(cleared > 0, "a preempt or a transit grant on display is cleared from instead ("
        + cleared + ")");
  }

  @Test
  @DisplayName("heads that disagree with the display (saved at another time than the "
      + "controller) make the chunk load clear from the display: no flash, and the rules hold")
  void disagreeingHeadsClearFromTheDisplay() throws Exception {
    TrafficSignalProgrammedPhasePlan plan = OverlapClearanceReplayTest.plan(false);
    TrafficSignalControllerCircuits ckts = OverlapClearanceReplayTest.circuits();
    Demand none = new Demand();
    RingBarrierState old = new RingBarrierState();
    TrafficSignalPhase shown = null;
    int withSixGreen = 0;
    for (long t = 0L; t < 6000L + 1400L; t += STEP) {
      TrafficSignalPhase p = old.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, t, none);
      shown = p != null ? p : shown;
      if (t < 6000L || t % 10L != 0L) {
        continue;
      }
      Monitor monitor = new Monitor(ckts, "disagreeing heads at " + t);
      monitor.seed(shown);
      boolean sixGreen = monitor.display.green(OverlapClearanceReplayTest.C_PH6);
      Reload r = reload(old.servedState(), shown, false, plan, ckts, t + STEP, none);
      assertFalse(r.adopted, "t=" + t);
      assertTrue(r.engine.isInEntryClearance(), "t=" + t + ": clearing from the display");
      boolean rested = false;
      if (r.first != null) {
        monitor.observe(r.first, t + STEP);
      }
      if (sixGreen) {
        withSixGreen++;
        assertNotNull(r.first, "t=" + t + ": a green on display starts its yellow at once");
        assertEquals('Y', monitor.display.circuit[OverlapClearanceReplayTest.C_PH6],
            "t=" + t + ": phase 6 clears through its yellow, not through a flash");
      }
      for (long u = t + 2 * STEP; u < t + 1600L; u += STEP) {
        TrafficSignalPhase q =
            r.engine.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, u, none);
        monitor.observe(q, u);
        rested |= q != null && monitor.display.toString()
            .equals("ph2=G ph6=G ph5=R ph4=R ov6=G ov2=G ov5=R");
      }
      assertTrue(rested, "t=" + t + ": after the clearance the rings come up on 2 and 6");
    }
    assertTrue(withSixGreen > 0, "some reloads were over a phase 6 green");
  }

  @Test
  @DisplayName("a save from before the stage was kept (no summary) or a malformed one clears "
      + "from the display, without a flash, and keeps the rules")
  void legacySaveClearsFromTheDisplay() throws Exception {
    assertNull(ServedState.fromNBT(null));
    assertNull(ServedState.fromNBT(new NBTTagCompound()));
    NBTTagCompound malformed = new NBTTagCompound();
    malformed.setInteger("b", 0);
    malformed.setIntArray("r1", new int[] {2, 1});
    malformed.setIntArray("r2", new int[] {6, 1});
    assertNull(ServedState.fromNBT(malformed));

    TrafficSignalProgrammedPhasePlan plan = OverlapClearanceReplayTest.plan(false);
    TrafficSignalControllerCircuits ckts = OverlapClearanceReplayTest.circuits();
    Demand none = new Demand();
    RingBarrierState old = new RingBarrierState();
    TrafficSignalPhase shown = null;
    for (long t = 0L; t < 6000L + 1400L; t += STEP) {
      TrafficSignalPhase p = old.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, t, none);
      shown = p != null ? p : shown;
      if (t < 6000L || t % 20L != 0L) {
        continue;
      }
      Monitor monitor = new Monitor(ckts, "legacy reload at " + t);
      monitor.seed(shown);
      Reload r = reload(null, shown, true, plan, ckts, t + STEP, none);
      assertFalse(r.adopted);
      assertTrue(r.engine.isInEntryClearance());
      if (r.first != null) {
        monitor.observe(r.first, t + STEP);
      }
      for (long u = t + 2 * STEP; u < t + 1600L; u += STEP) {
        monitor.observe(r.engine.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, u, none), u);
      }
    }
  }

  @Test
  @DisplayName("a saved stage the plan can no longer run (its phase disabled) clears from the "
      + "display instead of adopting it")
  void stageThePlanCannotRunClears() throws Exception {
    TrafficSignalProgrammedPhasePlan plan = OverlapClearanceReplayTest.plan(false);
    TrafficSignalControllerCircuits ckts = OverlapClearanceReplayTest.circuits();
    Demand none = new Demand();
    RingBarrierState old = new RingBarrierState();
    TrafficSignalPhase shown = null;
    for (long t = 0L; t < 6000L; t += STEP) {
      TrafficSignalPhase p = old.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, t, none);
      shown = p != null ? p : shown;
    }
    ServedState saved = old.servedState();
    assertNotNull(saved);
    int phase = saved.getPhase(2) != 0 ? saved.getPhase(2) : saved.getPhase(1);
    TrafficSignalProgrammedPhasePlan edited = OverlapClearanceReplayTest.plan(false);
    edited.getPhase(phase).setEnabled(false);
    assertNotNull(new RingBarrierState().findAdoptionProblem(edited, ckts, saved));
    assertNull(new RingBarrierState().findAdoptionProblem(plan, ckts, saved));
    Reload r = reload(saved, shown, true, edited, ckts, 6000L, none);
    assertFalse(r.adopted, "phase " + phase + " is disabled now");
    assertTrue(r.engine.isInEntryClearance());
  }

  /** The pedestrian interval ring 2 shows for phase {@code phase}, or NONE. */
  private static PedInterval ped(RingBarrierState rb, int phase) {
    ServedMovement m = rb.getLastServed(2);
    return m == null || m.phaseNumber != phase ? PedInterval.NONE : m.pedestrian;
  }

  @Test
  @DisplayName("an adopted WALK restarts its whole walk, an adopted flashing don't walk runs its "
      + "whole clearance, and a walk never goes straight to don't walk")
  void adoptedWalkAndClearanceRunInFull() throws Exception {
    TrafficSignalProgrammedPhasePlan plan = OverlapClearanceReplayTest.plan(false);
    TrafficSignalControllerCircuits ckts = OverlapClearanceReplayTest.circuits();
    Demand peds = new Demand().ped(OverlapClearanceReplayTest.C_PH6);
    TrafficSignalProgrammedPhase six = plan.getPhase(6);
    RingBarrierState old = new RingBarrierState();
    TrafficSignalPhase shown = null;
    int walks = 0;
    int clearances = 0;
    int delays = 0;
    for (long t = 0L; t < 12_000L; t += STEP) {
      TrafficSignalPhase p = old.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, t, peds);
      shown = p != null ? p : shown;
      PedInterval before = ped(old, 6);
      if (t < 2000L || (before != PedInterval.WALK && before != PedInterval.FDW)) {
        continue;
      }
      ServedState saved = old.servedState();
      assertNotNull(saved);
      assertEquals(before, saved.getPedestrian(2));
      delays += saved.getStage(2) == ServedState.DELAY ? 1 : 0;
      Monitor monitor = new Monitor(ckts, "ped reload at " + t);
      monitor.seed(shown);
      Reload r = reload(saved, shown, true, plan, ckts, t + STEP, peds);
      assertTrue(r.adopted, "t=" + t);
      assertNull(r.first, "t=" + t);
      long walkRun = 0L;
      long clearRun = 0L;
      boolean walking = before == PedInterval.WALK;
      boolean clearing = before == PedInterval.FDW;
      PedInterval prev = before;
      for (long u = t + STEP; u < t + 1200L; u += STEP) {
        if (u > t + STEP) {
          monitor.observe(r.engine.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, u, peds),
              u);
        }
        PedInterval now = ped(r.engine, 6);
        assertFalse(prev == PedInterval.WALK
                && (now == PedInterval.DONT_WALK || now == PedInterval.NONE),
            "t=" + t + ", u=" + u + ": a walk went straight to don't walk");
        if (walking) {
          if (now == PedInterval.WALK) {
            walkRun += STEP;
          } else {
            walking = false;
            clearing = now == PedInterval.FDW;
          }
        }
        if (clearing && !walking) {
          if (now == PedInterval.FDW) {
            clearRun += STEP;
          } else {
            clearing = false;
          }
        }
        prev = now;
      }
      if (before == PedInterval.WALK) {
        walks++;
        assertTrue(walkRun >= six.getWalk(), "t=" + t + ": the adopted walk ran " + walkRun
            + " of " + six.getWalk());
      } else {
        clearances++;
      }
      assertTrue(clearRun >= six.getPedClear(), "t=" + t + ": the clearance after the reload ran "
          + clearRun + " of " + six.getPedClear());
    }
    assertTrue(walks > 10 && clearances > 10, walks + " walks, " + clearances + " clearances");
    assertTrue(delays > 0, "some walks were reloaded in their delayed green (leading walk)");
  }

  @Test
  @DisplayName("an adopted yellow runs a whole yellow from the reload, then a whole red "
      + "clearance; an adopted red clearance runs a whole red clearance")
  void adoptedYellowAndRedClearanceRetimeInFull() throws Exception {
    TrafficSignalProgrammedPhasePlan plan = OverlapClearanceReplayTest.plan(false);
    TrafficSignalControllerCircuits ckts = OverlapClearanceReplayTest.circuits();
    Demand none = new Demand();
    RingBarrierState old = new RingBarrierState();
    TrafficSignalPhase shown = null;
    int yellows = 0;
    int reds = 0;
    for (long t = 0L; t < 9000L; t += STEP) {
      TrafficSignalPhase p = old.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, t, none);
      shown = p != null ? p : shown;
      ServedMovement m = old.getLastServed(2);
      if (t < 2000L || m == null || m.vehicle == VehInterval.GREEN) {
        continue;
      }
      ServedState saved = old.servedState();
      int stage = saved.getStage(2);
      if (stage != ServedState.YELLOW && stage != ServedState.RED_CLEAR) {
        continue; // a delayed green: red, but not a clearance
      }
      int phase = m.phaseNumber;
      TrafficSignalProgrammedPhase programmed = plan.getPhase(phase);
      Monitor monitor = new Monitor(ckts, "clearance reload at " + t);
      monitor.seed(shown);
      Reload r = reload(saved, shown, true, plan, ckts, t + STEP, none);
      assertTrue(r.adopted, "t=" + t);
      assertNull(r.first, "t=" + t);
      long yellow = 0L;
      long red = 0L;
      for (long u = t + STEP; u < t + 600L; u += STEP) {
        if (u > t + STEP) {
          monitor.observe(r.engine.tick(plan, ckts, RingBarrierStateTest.NO_OVERLAPS, u, none),
              u);
        }
        ServedMovement now = r.engine.getLastServed(2);
        if (now == null || now.phaseNumber != phase) {
          break; // cleared: the ring has moved on
        }
        if (now.vehicle == VehInterval.YELLOW) {
          yellow += STEP;
        } else if (now.vehicle == VehInterval.RED) {
          red += STEP;
        }
      }
      if (stage == ServedState.YELLOW) {
        yellows++;
        assertTrue(yellow >= programmed.getYellow(), "t=" + t + ": phase " + phase
            + "'s adopted yellow ran " + yellow + " of " + programmed.getYellow());
      } else {
        reds++;
        assertEquals(0L, yellow, "t=" + t);
      }
      assertTrue(red >= programmed.getRedClear(), "t=" + t + ": phase " + phase
          + "'s red clearance ran " + red + " of " + programmed.getRedClear());
    }
    assertTrue(yellows > 20 && reds > 10, yellows + " yellows, " + reds + " red clearances");
  }
}
