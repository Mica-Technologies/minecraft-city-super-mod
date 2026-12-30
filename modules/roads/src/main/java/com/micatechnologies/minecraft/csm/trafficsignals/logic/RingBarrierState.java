package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Runtime state machine for {@code ADVANCED} (NEMA dual-ring, dual-barrier) operation. One instance
 * lives on the controller tile entity (transient — rebuilt on chunk load, where it adopts the
 * stage saved with the phase on display: {@link #servedState()}, {@link #beginAdopting}) and is
 * advanced once per controller tick via {@link #tick}.
 *
 * <p>Model: two rings each serve their phases in {@link TrafficSignalProgrammedPhasePlan#getRingSequence(int)
 * sequence} order. A phase from each ring may run concurrently as long as both are on the same
 * barrier; the rings advance through the sequence in lockstep across barriers and cross a barrier
 * only together. Each phase is actuated — held to its minimum green, extended by vehicle calls up
 * to its passage (gap) time, and forced off at its maximum green (which, per NEMA, times from the
 * first <em>conflicting</em> call, so an unopposed green rests rather than cycling); pedestrian
 * Walk/FDW run concurrently with the served through. A green yields only to demand that actually
 * conflicts with it — a call on the same barrier in the other ring (e.g. a left turn beside its
 * adjacent through) terminates only the phases it crosses, leaving the compatible green running.
 * With no demand the controller rests in green on the coordinated phases, or on its
 * soft-recall phases — a {@code SOFT} recall places a call whenever nothing conflicting is
 * waiting, which is what brings the rings back to the mains once a side street has cleared.
 *
 * <p>This milestone implements free/actuated operation. Coordination (cycle/offset/splits) and
 * preemption are layered on in later milestones.
 *
 * @author Mica Technologies
 * @since 2026.6
 */
public class RingBarrierState {

  private static final Logger LOGGER = LogManager.getLogger(RingBarrierState.class);

  /** Vehicle indication a ring's active phase is currently displaying. */
  public enum VehInterval { GREEN, YELLOW, RED }

  /** Pedestrian indication accompanying a served phase. */
  public enum PedInterval { NONE, WALK, FDW, DONT_WALK }

  /** Stage of an in-progress preemption sequence. */
  private enum PreemptStage { NONE, ENTER, TRACK_CLEAR, TRACK_EXIT, DWELL, EXIT }

  // Preempt interval timing (ticks). Every stage change that takes a movement from green to red
  // runs a yellow-then-red clearance: entry (whatever was green), track clear to dwell (the
  // track-clear movements that do not continue into the dwell) and exit (the dwell movements). A
  // movement that continues green into the next stage is never cleared. Each clearance is timed
  // from the cleared phases' own yellow and red clearance (preemptClearance); these are only the
  // fallback for phases with none programmed (issue #371).
  private static final long PREEMPT_YELLOW_TICKS = 70L;       // 3.5 s
  private static final long PREEMPT_REDCLEAR_TICKS = 40L;     // 2 s
  private static final long PREEMPT_TRACK_CLEAR_TICKS = 100L; // 5 s

  /** Immutable description of what one ring is serving this tick (consumed by the phase builder). */
  public static final class ServedMovement {
    public final int phaseNumber;
    public final VehInterval vehicle;
    public final PedInterval pedestrian;

    /** Whether the phase's queue jump heads are lit: its green held back for a bus. */
    public final boolean queueJump;

    /**
     * Whether the movement's heads show red+amber: {@link #vehicle} is RED, and the green follows
     * as soon as the red+amber time is up. Everything that judges clearance or follows a green
     * sees red.
     */
    public final boolean redAmber;

    /**
     * Whether the movement's heads flash their green: {@link #vehicle} is GREEN, in the last
     * moments before its yellow. Everything that judges clearance or follows a green sees green.
     */
    public final boolean flashingGreen;

    public ServedMovement(int phaseNumber, VehInterval vehicle, PedInterval pedestrian) {
      this(phaseNumber, vehicle, pedestrian, false);
    }

    public ServedMovement(int phaseNumber, VehInterval vehicle, PedInterval pedestrian,
        boolean queueJump) {
      this(phaseNumber, vehicle, pedestrian, queueJump, false);
    }

    public ServedMovement(int phaseNumber, VehInterval vehicle, PedInterval pedestrian,
        boolean queueJump, boolean redAmber) {
      this(phaseNumber, vehicle, pedestrian, queueJump, redAmber, false);
    }

    public ServedMovement(int phaseNumber, VehInterval vehicle, PedInterval pedestrian,
        boolean queueJump, boolean redAmber, boolean flashingGreen) {
      this.phaseNumber = phaseNumber;
      this.vehicle = vehicle;
      this.pedestrian = pedestrian;
      this.queueJump = queueJump;
      this.redAmber = redAmber;
      this.flashingGreen = flashingGreen;
    }
  }

  /**
   * A small summary of what the rings were serving at the engine's last tick: for each ring the
   * phase, the stage of its vehicle interval, its pedestrian interval and a few flags, plus the
   * barrier being served and the phase-next and locked calls. The controller saves it with the
   * phase on display, so that after a chunk load a new engine can take up the same stage
   * ({@link #beginAdopting}) instead of starting over a live display. Everything else in the
   * engine (coordination windows, pattern, transit grants, overlap lag) is rebuilt from the plan
   * and the world clock, or simply lost, which is why the controller checks that the adopted
   * engine's first output reproduces the display before keeping it.
   *
   * @since 2026.12
   */
  public static final class ServedState {
    /** Stage codes: what a ring's vehicle heads were doing. */
    static final int IDLE = 0;
    static final int GREEN = 1;
    static final int GREEN_FLASH = 2;
    static final int YELLOW = 3;
    static final int RED_CLEAR = 4;
    /** Delayed green (a leading pedestrian interval): the walk runs, the vehicles are held red. */
    static final int DELAY = 5;
    static final int RED_AMBER = 6;

    static final int F_RESTING = 1;
    static final int F_DUAL_ENTRY = 2;
    /** The ring is idle and has already served and cleared beside the other ring's green. */
    static final int F_CLEARED_ALONGSIDE = 4;

    private static final String KEY_BARRIER = "b";
    private static final String KEY_RING_1 = "r1";
    private static final String KEY_RING_2 = "r2";
    private static final String KEY_COMMITTED = "cc";
    private static final String KEY_LOCKED = "lk";
    private static final int RING_FIELDS = 6;

    final int barrier;
    /** Per ring, indexed 1 and 2: phase, stage, ped ordinal, flags, sequence position, green. */
    final int[][] rings;
    final int committedMask;
    final int lockedMask;

    ServedState(int barrier, int[] ring1, int[] ring2, int committedMask, int lockedMask) {
      this.barrier = barrier;
      this.rings = new int[][] {null, ring1, ring2};
      this.committedMask = committedMask;
      this.lockedMask = lockedMask;
    }

    /** The phase ring {@code ring} (1 or 2) was serving, or 0 for an idle ring. */
    public int getPhase(int ring) {
      return rings[ring][0];
    }

    /** The stage code of ring {@code ring} (see the constants). */
    int getStage(int ring) {
      return rings[ring][1];
    }

    /** The vehicle interval ring {@code ring}'s heads were showing ({@code RED} for idle). */
    public VehInterval getVehicle(int ring) {
      switch (getStage(ring)) {
        case GREEN:
        case GREEN_FLASH:
          return VehInterval.GREEN;
        case YELLOW:
          return VehInterval.YELLOW;
        default:
          return VehInterval.RED;
      }
    }

    /** The pedestrian interval ring {@code ring} was showing. */
    public PedInterval getPedestrian(int ring) {
      int ordinal = rings[ring][2];
      PedInterval[] values = PedInterval.values();
      return ordinal >= 0 && ordinal < values.length ? values[ordinal] : PedInterval.NONE;
    }

    int getFlags(int ring) {
      return rings[ring][3];
    }

    int getSequencePos(int ring) {
      return rings[ring][4];
    }

    long getGreenElapsed(int ring) {
      return rings[ring][5];
    }

    /** The barrier the rings were serving. */
    public int getBarrier() {
      return barrier;
    }

    /** This summary as a compound, for the controller's NBT. */
    public NBTTagCompound toNBT() {
      NBTTagCompound nbt = new NBTTagCompound();
      nbt.setInteger(KEY_BARRIER, barrier);
      nbt.setIntArray(KEY_RING_1, rings[1].clone());
      nbt.setIntArray(KEY_RING_2, rings[2].clone());
      if (committedMask != 0) {
        nbt.setInteger(KEY_COMMITTED, committedMask);
      }
      if (lockedMask != 0) {
        nbt.setInteger(KEY_LOCKED, lockedMask);
      }
      return nbt;
    }

    /**
     * Reads a summary written by {@link #toNBT()}.
     *
     * @param nbt the compound, may be null
     *
     * @return the summary, or {@code null} if there is none or it is malformed
     */
    public static ServedState fromNBT(NBTTagCompound nbt) {
      if (nbt == null || !nbt.hasKey(KEY_BARRIER) || !nbt.hasKey(KEY_RING_1)
          || !nbt.hasKey(KEY_RING_2)) {
        return null;
      }
      int[] r1 = nbt.getIntArray(KEY_RING_1);
      int[] r2 = nbt.getIntArray(KEY_RING_2);
      if (r1.length != RING_FIELDS || r2.length != RING_FIELDS) {
        return null;
      }
      return new ServedState(nbt.getInteger(KEY_BARRIER), r1.clone(), r2.clone(),
          nbt.getInteger(KEY_COMMITTED), nbt.getInteger(KEY_LOCKED));
    }
  }

  /** Mutable per-ring runtime. */
  private static final class RingRuntime {
    int activePhase = 0;        // NEMA phase number currently served, or 0 = idle
    int sequencePos = -1;       // index into the ring's phase sequence
    VehInterval interval = VehInterval.RED;
    long intervalStart = 0L;    // world tick the current vehicle interval began
    long greenStart = 0L;       // world tick green began (for max-out)
    long lastActuation = 0L;    // world tick a vehicle call last held the phase (for gap-out)
    boolean resting = false;    // serving a rest phase (no force-off; max-out still applies)
    boolean pedServing = false;
    long pedStart = 0L;
    // ASC/3 DLY GRN (delayed green / leading ped interval): while delayActive, the WALK runs but
    // the vehicle is held red and the green clocks are deferred. walkHold is the effective walk
    // length = max(walk, delayedGreen), so the walk extends to the end of the delay when the
    // delay is longer than the configured walk.
    boolean delayActive = false;
    long delayStart = 0L;
    long walkHold = 0L;
    // How long this green's delay runs: the delayed green, or a transit queue jump if longer.
    long delayLength = 0L;
    // Whether this green's delay is a queue jump, which lights the circuit's queue jump heads.
    boolean queueJump = false;
    // Red+amber (the European indication before green): after any delay, the vehicle shows red
    // and amber for redAmberTicks with the green clocks deferred, as the delay defers them.
    // raDefersWalk: no leading walk is running, so the walk starts with the green, not before.
    boolean raActive = false;
    long raStart = 0L;
    boolean raDefersWalk = false;
    // Green flash: the green has been told to end and flashes for greenFlashTicks before its
    // yellow. The decision is not revisited; the interval stays GREEN until the yellow.
    boolean gfActive = false;
    long gfStart = 0L;
    // Volume-density snapshots captured at green start: the queue length (for added initial) and
    // whether a bike call was present (for bike minimum green).
    long queueAtStart = 0L;
    boolean bikeCall = false;
    // NEMA MAX: world tick the max-green timer began — set when a conflicting call registers
    // during green, cleared when the conflict drops. -1 = not timing; max green never expires
    // without conflicting demand (the phase rests in green instead of pointlessly cycling).
    long maxStart = -1L;
    // Dual entry: this ring is riding as an uncalled companion to the other ring's same-barrier
    // service. Cross-barrier demand (e.g. a coordinated plan's always-called main-street phases)
    // must not end it early — it clears WITH its companion when the barrier's work is done.
    boolean dualEntry = false;
    // Conditional service: a conditional-service phase has already been re-served once on the
    // current barrier (guard against re-serving more than once / looping).
    boolean condServiceUsed = false;
    // Counts this ring's green services (bumped in startGreen); identifies one green uniquely.
    int serviceSeq = 0;
    // The other ring's serviceSeq at the moment this ring last cleared to idle while the other
    // ring was still serving, or -1. Dual entry never re-enters alongside that same green: a
    // companion that has already cleared beside it would otherwise go green -> yellow -> red ->
    // green the instant the call that ended it dropped (NEMA dual entry is an entry rule, not a
    // re-entry rule — the ring waits at the barrier for the next crossing).
    int clearedAlongside = -1;
    // A coordinated phase outside its own window that has decided to yield for a conflicting
    // phase whose window is about to open: that phase's number, or 0. Latched so the yield still
    // happens when min green or a pedestrian clearance holds the green past the opening point.
    int coordYieldFor = 0;
    // This ring's coordinated phase wants to yield for a call across the barrier this tick: the
    // other ring's coordinated phase follows it (see the coordinated yield in advanceRing).
    boolean crossYieldWanted = false;
    // The phase a coordinated green of this ring last ended for (coordYieldFor at termination),
    // or 0. The ring may wrap back to that one phase even while another barrier is calling; see
    // fillIdleRing. Cleared by the next green this ring starts.
    int yieldedFor = 0;
    // Barrier hold: this ring's green is finished with — everything still calling against it is on
    // another barrier — but it is being held because the other ring is not done with this barrier
    // yet, so terminating would only turn the ring dark. The flag is what the other ring reads to
    // see that this one is ready, so two rings that have both gapped out cannot hold each other.
    boolean barrierWaiting = false;
    // Idle only because the next called phase in this ring's sequence is excluded from timing
    // alongside the phase the other ring is serving (a phase exclusion). The ring waits at that
    // slot rather than skipping past it, and dual entry leaves it alone, so the excluded phase is
    // served as soon as the other ring's phase has cleared.
    boolean exclusionWait = false;
    // The phase this ring is waiting for while exclusionWait is set. The other ring reads it so
    // that, going idle, it does not start a phase excluded beside the one being waited for and
    // starve it again (issue #359).
    int exclusionFor = 0;
  }

  private int currentBarrier = 0;
  private final RingRuntime ring1 = new RingRuntime();
  private final RingRuntime ring2 = new RingRuntime();
  private boolean initialized = false;
  /** Whether the first tick serves the rest phases; see {@link #beginOnRestPhases()}. */
  private boolean startOnRestPhases = false;
  /** Whether {@link #beginAfter} handed this engine a phase on display to take over from. */
  private boolean tookOver = false;
  /** The saved stage {@link #beginAdopting} handed this engine, until its first tick takes it up. */
  private ServedState adopting = null;
  /** Whether this engine's first tick took up the stage {@link #beginAdopting} handed it. */
  private boolean adopted = false;
  /** The world tick of the last {@link #tick}, for {@link #servedState()}. */
  private long lastTickNow = 0L;
  /**
   * Whether the engine is still joining a coordinated cycle it started in (cold start, out of
   * flash or a program write): from its first tick until the rings first cross a barrier after a
   * coordinated phase has come up. See {@link #coordinatedEntryWalkFits}.
   */
  private boolean coordinatedEntry = false;
  /** Whether a coordinated phase has gone green since the engine started (for the above). */
  private boolean coordinatedEntryServed = false;
  /** This tick: the rings hold red rather than start a coordinated phase too late to yield. */
  private boolean entryHoldRed = false;
  private TrafficSignalPhase lastApplied = null;

  /**
   * How long a granted transit call would queue jump each phase this tick, in ticks (0: none),
   * indexed by phase number. More than one priority plan can hold a grant at once.
   */
  private final long[] queueJumpTicksByPhase =
      new long[TrafficSignalProgrammedPhasePlan.PHASE_COUNT + 1];

  /**
   * Output-stage clearance holds: heads the enforcer is currently holding in solid yellow, keyed
   * to the tick the hold began. See {@link #enforceOutputClearance}.
   */
  private final Map<BlockPos, Long> outputClearanceHolds = new HashMap<>();

  /** Yellow interval used by the output-stage clearance when the plan has no phases (ticks). */
  static final long DEFAULT_OUTPUT_CLEARANCE_YELLOW = 80L;

  // Preemption runtime.
  private PreemptStage preemptStage = PreemptStage.NONE;
  private int activePreemptIndex = -1;
  private long preemptStageStart = 0L;
  /** The yellow and red of the clearance the current preempt stage runs (preemptClearance). */
  private long preemptYellow = PREEMPT_YELLOW_TICKS;
  private long preemptRed = PREEMPT_REDCLEAR_TICKS;
  /** The last tick an output-stage clearance hold was running (see stageCleared). */
  private long lastOutputHoldTick = Long.MIN_VALUE;
  /** Phases green (or in yellow) at preempt entry that the entry clearance takes to red. */
  private final java.util.Set<Integer> preemptClearPhases = new java.util.HashSet<>();
  /** Phases green at preempt entry that the first preempt stage keeps green (never cleared). */
  private final java.util.Set<Integer> preemptContinuePhases = new java.util.HashSet<>();
  /** Phases whose WALK/FDW was showing at preempt entry: their ped heads flash don't-walk through the entry. */
  private final java.util.Set<Integer> preemptPedClearPhases = new java.util.HashSet<>();
  /**
   * FYA left phases flashing as the preempt began whose opposing through has not left green
   * since: a preempt that holds permissive lefts red lets these keep flashing rather than clear
   * beside a through that stays green (a yellow trap, #374). Each drops out for good once its
   * through has cleared.
   */
  private final java.util.Set<Integer> preemptFlashingLefts = new java.util.HashSet<>();
  /** The same for FYA left overlaps, by plan overlap index. */
  private final java.util.Set<Integer> preemptFlashingOverlaps = new java.util.HashSet<>();

  // Per-tick context / scratch (set at the top of each tick()).
  private World tickWorld;
  private TrafficSignalControllerCircuits tickCircuits;
  private TrafficSignalProgrammedPhasePlan tickPlan;
  /** Source of detector/ped demand for this tick. World-backed in production, canned in tests. */
  private DemandSource demand;
  /** Last movements described this tick (exposed package-private for unit tests). */
  private ServedMovement lastServed1;
  private ServedMovement lastServed2;
  /** Per-overlap (by plan index) last tick the overlap's included phases were green — for lag green. */
  private final Map<Integer, Long> overlapLastGreen = new HashMap<>();
  /**
   * The overlaps, by plan index, that have shown their yellow or red since a parent was last
   * green. They finish clearing: a call that arrives part-way must not take them from yellow
   * straight back to green (issue #467).
   */
  private final java.util.Set<Integer> overlapClearing = new java.util.HashSet<>();
  /**
   * Locking detector memory (per-phase LOCK): latched vehicle calls, by phase number. A latch is
   * set when a LOCK phase's zone sees a vehicle while the phase is not being served green, and is
   * discharged by the phase's next green — so the call survives the vehicle leaving the zone.
   * Transient like the rest of this state machine (a chunk reload drops pending latched calls).
   */
  private final boolean[] lockedCalls =
      new boolean[TrafficSignalProgrammedPhasePlan.PHASE_COUNT + 1];
  /**
   * Coordination permissive-window acceptance, by phase number: set when a phase's demand
   * registers while its permissive window is open, and held until the phase is served, its demand
   * drops, or it is forced off. Serving an accepted call takes real time (the coordinated phases'
   * rest-in-walk pedestrian clearance alone can outlast a tight window), so acceptance must
   * survive the window closing — re-gating on the open window each tick would erase the call
   * mid-sequence and the side street would never be served (the mains would recycle WALK &rarr;
   * FDW &rarr; WALK every cycle instead).
   *
   * <p>It must not survive a <em>force-off</em>, though: that means the phase's window closed while
   * it was being served, so it has had its turn. Under continuous demand the latch would otherwise
   * never clear (the "demand drops" condition never fires), leaving a standing side-street call
   * through the whole of the mains' green and pulling the controller off its offset for good.</p>
   */
  private final boolean[] windowAccepted =
      new boolean[TrafficSignalProgrammedPhasePlan.PHASE_COUNT + 1];

  // Per-tick coordination state (computed from the plan each tick; all no-ops in FREE mode).
  private static final int PHASE_SLOTS = TrafficSignalProgrammedPhasePlan.PHASE_COUNT + 1;
  private boolean coordinated = false;
  private long localCycle = 0L;
  /** Coordination cycle length in ticks for this tick's plan; 1 when not coordinated. */
  private long cycleTicks = 1L;
  /** This tick's world time less the offset: the unwrapped background cycle position. */
  private long cycleTime = 0L;
  /**
   * The window instance ({@link #windowInstance}) each phase was last served green in, or
   * {@link Long#MIN_VALUE}. A non-coordinated phase is served at most once per window: a recall
   * phase that gapped out early otherwise re-registered its call for the rest of its window,
   * leaving a standing call that kept the rings from returning to the phases ahead of it.
   */
  private final long[] servedWindow = new long[PHASE_SLOTS];
  /** The cycle time ({@link #cycleTime}) each phase last went green, or Long.MIN_VALUE. */
  private final long[] lastGreenStart = initLastGreenStart();

  private static long[] initLastGreenStart() {
    long[] a = new long[PHASE_SLOTS];
    java.util.Arrays.fill(a, Long.MIN_VALUE);
    return a;
  }

  {
    java.util.Arrays.fill(servedWindow, Long.MIN_VALUE);
  }
  private final long[] windowStart = new long[PHASE_SLOTS];
  private final long[] windowEnd = new long[PHASE_SLOTS];
  private final boolean[] coordPhase = new boolean[PHASE_SLOTS];
  /** Per-tick demand ignoring the permissive-window gate; see the coordinated yield point. */
  private final boolean[] tickRawCalled = new boolean[PHASE_SLOTS];
  /**
   * Soft-recall calls placed this tick, by phase number. A {@code SOFT} phase places a call
   * whenever no <em>unserved</em> phase with demand of its own conflicts with it, so the
   * controller returns to it and rests there once everything else has been served; see
   * {@link #placeSoftRecallCalls}.
   */
  private final boolean[] softCalled = new boolean[PHASE_SLOTS];
  /**
   * NEMA "phase next" commitment, by phase number: the calls that were conflicting with a phase
   * when it began terminating (green &rarr; yellow) are latched here until served, whatever their
   * detection does afterwards. A real controller fixes its next phase at the start of yellow;
   * without the latch a presence call that drops during the clearance (a villager wandering off
   * the side street) changed where the ring went — the mains cleared and simply went green again
   * for nobody, and a dual-entry companion could re-enter beside the same green. See
   * {@link #commitConflictingCalls}.
   */
  private final boolean[] committedCalls = new boolean[PHASE_SLOTS];
  /** Whether the coordination advisories have been emitted by this engine instance. */
  private boolean coordinationAdvisoriesReported = false;

  /**
   * Which time-of-day coordination pattern is actually running, or {@code -1} before the first
   * tick has resolved one.
   *
   * <p>This is the <em>only</em> thing in the engine that knows patterns exist. Everything below
   * it — force-off points, permissive windows, yield — sees a single
   * {@link TrafficSignalCoordinationPlan} and cannot tell whether a table chose it.</p>
   *
   * <p>Transient like the rest of this class: after a reload it is {@code -1} and resolves from
   * the world clock on the next tick, rather than being remembered. A remembered pattern would
   * be the wrong one whenever a world was saved in one slot and loaded in another.</p>
   */
  private int activeCoordinationSlot = -1;
  /** Whether a pattern select switch linked to the controller is on; set before each tick. */
  private boolean patternSwitchOn = false;

  // Pattern omits (issue #440): the phases the running pattern does not serve and the overlaps
  // it turns off. These are what is in force, which trails the pattern's own masks while a
  // change is clearing (see updatePatternOmits). Transient: a reload takes the pattern's masks.
  /** The phases omitted now, as a bit mask (bit {@code n} = phase {@code n}). */
  private int omittedPhases = 0;
  /**
   * The pattern running this tick, for its recall overrides and MAX 2 select (issue #442).
   * Unlike the omits these have nothing to clear: a recall taken away stops calling at once, a
   * recall given stands as a call from the next tick, and a maximum that changes under a
   * running green is compared with the green already timed, never with its minimum.
   */
  private TrafficSignalCoordinationPlan runningPattern = null;
  /** The programmed overlaps off now, by plan index. */
  private boolean[] overlapOff = new boolean[0];
  // Overlaps a pattern has just turned back on, until they can come on without showing a yellow
  // they never had a green for (see computeOverlapIntervals).
  private boolean[] overlapReturning = new boolean[0];
  /** Whether the two above have been taken from a pattern yet. */
  private boolean omitsResolved = false;
  /** The pattern whose omits were last checked for advisories, or {@code -1}. */
  private int omitAdvisedSlot = -1;
  /** Until when an overlap a pattern just turned off may still be showing its clearance. */
  private long omitSettleUntil = 0L;

  /**
   * Last tick's position in the background cycle, used only to notice the cycle rolling over.
   * {@code -1} means there is no previous position to compare against.
   */
  private long previousLocalCycle = -1L;

  // Transit signal priority. Transient like the rest: a grant is a live thing, and a controller
  // that came back from a reload still holding one would be favouring a bus that has long gone.
  // One entry per priority plan (TrafficSignalProgrammedPhasePlan.getPriorities()), so each bus
  // movement has its own call, grant, budget and rate limit.
  /** Whether each plan's transit call is being honoured this tick. */
  private final boolean[] priorityGranted =
      new boolean[TrafficSignalProgrammedPhasePlan.MAX_PRIORITY_PLANS];
  /** How much of each plan's extension budget is left in its current grant, in game ticks. */
  private final long[] priorityExtensionLeft =
      new long[TrafficSignalProgrammedPhasePlan.MAX_PRIORITY_PLANS];
  /**
   * How far past its normal maximum the transit phase's present green has run under each plan's
   * grant, in game ticks. Taken off the budget when that green ends.
   */
  private final long[] priorityExtensionUsed =
      new long[TrafficSignalProgrammedPhasePlan.MAX_PRIORITY_PLANS];
  /** The cycle each plan last granted in, so the rate limit has something to count from. */
  private final long[] priorityLastGrantCycle =
      filled(TrafficSignalProgrammedPhasePlan.MAX_PRIORITY_PLANS, -1L);
  /** Whether each plan's transit call was standing last tick, so one call is one grant. */
  private final boolean[] priorityCallWasActive =
      new boolean[TrafficSignalProgrammedPhasePlan.MAX_PRIORITY_PLANS];

  private static long[] filled(int length, long value) {
    long[] a = new long[length];
    java.util.Arrays.fill(a, value);
    return a;
  }

  /**
   * Source of per-tick detector and pedestrian demand. Production wraps the world; unit tests
   * supply canned data so the ring-and-barrier engine can be exercised without a Minecraft world.
   */
  public interface DemandSource {
    /** Sensor summary for the given circuit index, or {@code null} if unavailable. */
    TrafficSignalSensorSummary summaryForCircuit(int circuitIndex);

    /** Whether a pedestrian (button) request is present on the given circuit. */
    boolean pedestrianRequest(int circuitIndex);
  }

  /** World-backed {@link DemandSource} used in production (caches summaries per tick). */
  private static final class WorldDemandSource implements DemandSource {
    private final World world;
    private final TrafficSignalControllerCircuits circuits;
    private final Map<Integer, TrafficSignalSensorSummary> cache = new HashMap<>();
    private final Map<Integer, Boolean> pedestrianCache = new HashMap<>();

    WorldDemandSource(World world, TrafficSignalControllerCircuits circuits) {
      this.world = world;
      this.circuits = circuits;
    }

    @Override
    public TrafficSignalSensorSummary summaryForCircuit(int ci) {
      if (world == null || circuits == null || ci < 0 || ci >= circuits.getCircuitCount()) {
        return null;
      }
      return cache.computeIfAbsent(ci,
          idx -> circuits.getCircuit(idx).getSensorsWaitingSummary(world));
    }

    @Override
    public boolean pedestrianRequest(int ci) {
      if (world == null || circuits == null || ci < 0 || ci >= circuits.getCircuitCount()) {
        return false;
      }
      return pedestrianCache.computeIfAbsent(ci,
          idx -> circuits.getCircuit(idx).getPedestrianAccessoriesRequestCount(world) > 0);
    }
  }

  /** The movement ring {@code n} (1 or 2) was last described as serving this tick, or null. */
  ServedMovement getLastServed(int ringNumber) {
    return ringNumber == 2 ? lastServed2 : lastServed1;
  }

  /** The phase last applied to the world (package-private for unit tests inspecting head states). */
  TrafficSignalPhase getLastAppliedPhase() {
    return lastApplied;
  }

  /**
   * Red+amber before green, in ticks (0 = off): the controller's setting, handed in before each
   * tick. Each green then shows red+amber for this long after any delayed green, with its green
   * clocks starting only when the green does. Preemption greens never get it.
   */
  private long redAmberTicks = 0L;

  /**
   * Sets the red+amber time. A change applies from the next green a ring starts.
   *
   * @param ticks red+amber time in ticks; 0 or less is off
   */
  public void setRedAmberTicks(long ticks) {
    this.redAmberTicks = Math.max(0L, ticks);
  }

  /**
   * The green flash at the end of each green, in ticks (0 = off): the controller's setting,
   * handed in before each tick. The flash is the last part of the green rather than time added to
   * it: a green is told to end that much sooner (min green, max green, the coordinated yield and
   * force-off), then flashes, then turns yellow. Preemption clearances never get it.
   */
  private long greenFlashTicks = 0L;

  /**
   * Sets the green flash time. A change applies from the next green a ring ends.
   *
   * @param ticks green flash time in ticks; 0 or less is off
   */
  public void setGreenFlashTicks(long ticks) {
    this.greenFlashTicks = Math.max(0L, ticks);
  }

  /**
   * Advances the controller one tick and returns the phase to apply, or {@code null} if the
   * displayed indication is unchanged since the last applied phase.
   */
  public TrafficSignalPhase tick(World world, TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits, TrafficSignalControllerOverlaps overlaps, long now) {
    return tick(plan, circuits, overlaps, now, new WorldDemandSource(world, circuits), world);
  }

  /**
   * World-free tick entry point for unit tests: drives the engine with a canned {@link DemandSource}
   * and no Minecraft world. Inspect the result via {@link #getLastServed(int)}.
   */
  TrafficSignalPhase tick(TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits, TrafficSignalControllerOverlaps overlaps, long now,
      DemandSource demandSource) {
    return tick(plan, circuits, overlaps, now, demandSource, null);
  }

  private TrafficSignalPhase tick(TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits, TrafficSignalControllerOverlaps overlaps, long now,
      DemandSource demandSource, World world) {
    this.tickWorld = world;
    this.tickCircuits = circuits;
    this.tickPlan = plan;
    this.demand = demandSource;
    this.lastTickNow = now;

    // A saved stage this plan cannot run (beginAdopting): take over from the display instead,
    // as beginAfter and beginOnRestPhases do.
    if (adopting != null && (initialized || findAdoptionProblem(plan, circuits, adopting) != null)) {
      adopting = null;
      tookOver = true;
      entryClearance = true;
      entryClearanceStart = -1L;
      startOnRestPhases = true;
    }

    // Taking over from a phase another program was showing (beginAfter): clear it to all red
    // before the rings start, the old greens through their yellow (the output clearance).
    if (entryClearance) {
      if (entryClearanceStart < 0L) {
        entryClearanceStart = now;
      }
      if (now - entryClearanceStart
          < outputClearanceYellow(plan) + entryClearanceRed(plan)) {
        lastServed1 = null;
        lastServed2 = null;
        return changedOrNull(enforceOutputClearance(AdvancedPhaseBuilder.buildForPhases(
            world, plan, circuits, overlaps, java.util.Collections.<Integer>emptyList(),
            VehInterval.RED), plan, now));
      }
      entryClearance = false;
    }

    // Compute coordination windows for this tick (no-op in FREE mode).
    computeCoordination(plan, now, world);

    // A chunk load taking up the stage that was on display (beginAdopting): set the rings to it
    // before anything reads them, so this tick runs on from that stage as if never unloaded.
    if (adopting != null) {
      adopt(plan, adopting, now);
      adopting = null;
    }

    // Transit priority: decide whether a call is being honoured before any phase is timed.
    computePriority(plan, now);

    // Locking detector memory: latch/discharge LOCK phases' vehicle calls before demand is read.
    updateLockedCalls(plan);

    // Soft recall: place the soft calls against this tick's real demand before demand is read.
    placeSoftRecallCalls(plan);

    // Compute which phases are currently calling for service.
    boolean[] called = new boolean[TrafficSignalProgrammedPhasePlan.PHASE_COUNT + 1];
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      called[n] = isCalled(plan, plan.getPhase(n));
    }
    // The same demand WITHOUT coordination's permissive-window gate. The coordinated phase's yield
    // point needs it: it has to start clearing before the waiting phase's window opens, so it
    // cannot wait for that phase's call to be accepted (see the coordinated yield in advanceRing).
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      TrafficSignalProgrammedPhase p = plan.getPhase(n);
      tickRawCalled[n] = p != null && servable(p)
          && p.getCircuitIndex() < tickCircuits.getCircuitCount()
          && ((coordinated && coordPhase[n]) || hasDemand(plan, p));
    }

    if (!initialized) {
      currentBarrier = firstBarrier(plan);
      initialized = true;
      coordinatedEntry = coordinated;
      // A program written onto a coordinated plan joins the cycle the way a cold start does,
      // from the calls its windows accept now, not on the rest phases wherever the background
      // cycle happens to stand. The rest phases came up out of step there, and the coordinated
      // phase then dwelled most of a cycle to get back: MAX-recalled phases went unserved for
      // two or three cycles after every write (issue #408). The changeover has already cleared
      // to all red, so there is no main-street green to keep. Out of flash still comes up on the
      // main street (MUTCD 4D.31).
      if (startOnRestPhases && !(tookOver && coordinated)) {
        // Before any ring is filled from the calls: the rest phases come up green, and whoever
        // is calling is served from there, in turn, once their minimum green is up.
        restInGreen(plan, now);
      }
    }
    holdLateCoordinatedEntry(plan, called);
    reportCoordinationAdvisoriesOnce(plan);

    // Preemption overrides normal/coordinated operation while active.
    updatePreempt(plan, now);
    if (!coordinated || preemptStage != PreemptStage.NONE) {
      // Joining the cycle is a startup matter only: a preempt exit resyncs its own way (#372).
      coordinatedEntry = false;
    }
    if (preemptStage != PreemptStage.NONE) {
      resetRings(); // park normal operation so it resumes cleanly after the preempt clears
      return changedOrNull(enforceOutputClearance(
          buildPreemptPhase(world, plan, circuits, overlaps, now), plan, now));
    }

    // 1. Advance each ring's active phase through its intervals (green -> yellow -> red clearance).
    advanceRing(ring1, plan, 1, now, called);
    advanceRing(ring2, plan, 2, now, called);
    // Ring 1 is advanced first, so it cannot see a ring 2 that finishes with the barrier on this
    // same tick. A ring 1 green that is only being held for the barrier therefore re-decides once
    // ring 2 has moved: a concurrent pair that both gap out still goes to yellow together, instead
    // of ring 1 trailing ring 2 by a tick. (Ring 2 needs no such pass — it already sees ring 1.)
    // Likewise a ring 1 coordinated green re-decides when ring 2's coordinated phase has just
    // decided to yield across the barrier, so the two yield on the same tick (issue #372).
    if ((ring1.barrierWaiting || ring2.crossYieldWanted)
        && ring1.interval == VehInterval.GREEN) {
      advanceRing(ring1, plan, 1, now, called);
    }

    // 2. Fill any idle ring with the next called phase on the current barrier.
    fillIdleRing(ring1, plan, 1, now, called);
    fillIdleRing(ring2, plan, 2, now, called);

    // 2b. Dual entry: a ring with no call companions the other ring's served barrier.
    fillDualEntry(ring1, ring2, plan, 1, now, called);
    fillDualEntry(ring2, ring1, plan, 2, now, called);

    // 3. Barrier handling: if both rings are parked at the barrier, advance or rest.
    handleBarrier(plan, now, called);

    // 4. Build and (only if changed) return the displayed phase.
    ServedMovement m1 = describe(ring1, plan, now);
    ServedMovement m2 = describe(ring2, plan, now);
    this.lastServed1 = m1;
    this.lastServed2 = m2;
    checkExclusions(plan);
    List<VehInterval> overlapIntervals = computeOverlapIntervals(plan, m1, m2, now, called);
    // A call committed this tick (phase next, set as a ring terminated above) is not in `called`,
    // which was read before the rings moved: the flash hold would miss it for one tick, and the
    // FYA head showed a steady yellow for that tick before flashing again.
    boolean[] holdCalled = called.clone();
    for (int n = 1; n < holdCalled.length && n < committedCalls.length; n++) {
      holdCalled[n] |= committedCalls[n];
    }
    java.util.Set<Integer> fyaHoldFlash = computeFyaHoldFlash(plan, holdCalled);
    return changedOrNull(enforceOutputClearance(AdvancedPhaseBuilder.build(
        world, plan, circuits, overlaps, m1, m2, overlapIntervals, fyaHoldFlash, overlapOff),
        plan, now));
  }

  /**
   * Output-stage clearance enforcer. The ring phases themselves always time green &rarr; yellow
   * &rarr; red, but several layered outputs are computed statelessly from the rings and can drop
   * from GREEN (or FYA) straight to RED: an overlap whose trailing green outlasts its parents'
   * clearance, a {@code -GRN/YEL} modifier phase coming up while the overlap (or its permissive
   * flash) is on, a preempt entry catching an overlap. A real controller times an overlap
   * yellow (and red) clearance in those cases, and an MMU faults the intersection if it sees the
   * skip. This pass gives every such head its yellow: any head that was GREEN or FYA in the last
   * applied phase and would now be RED is held at solid YELLOW for the plan's yellow interval,
   * then released to RED.
   *
   * <p>Holds are keyed by head position and survive across ticks in {@link #outputClearanceHolds};
   * a head that becomes green or FYA again while held is released immediately (nothing to
   * clear). States are compared after {@link TrafficSignalPhase#resolveVehicleSignalStates()} so
   * dual-member bimodal heads are judged on what they display.</p>
   */
  TrafficSignalPhase enforceOutputClearance(TrafficSignalPhase phase,
      TrafficSignalProgrammedPhasePlan plan, long now) {
    return enforceOutputClearance(lastApplied, phase, outputClearanceHolds,
        outputClearanceYellow(plan), now);
  }

  /** Pure form of {@link #enforceOutputClearance(TrafficSignalPhase, TrafficSignalProgrammedPhasePlan, long)}. */
  static TrafficSignalPhase enforceOutputClearance(TrafficSignalPhase previous,
      TrafficSignalPhase phase, Map<BlockPos, Long> holds, long yellowTicks, long now) {
    if (phase == null) {
      return null;
    }
    Map<BlockPos, Integer> before = previous == null
        ? java.util.Collections.<BlockPos, Integer>emptyMap()
        : previous.resolveVehicleSignalStates();
    Map<BlockPos, Integer> after = phase.resolveVehicleSignalStates();

    // Start a hold for every head about to skip its yellow
    for (Map.Entry<BlockPos, Integer> entry : after.entrySet()) {
      if (!TrafficSignalPhase.isRedIndication(entry.getValue())) {
        continue;
      }
      Integer was = before.get(entry.getKey());
      boolean permissive = was != null
          && (TrafficSignalPhase.isGreenIndication(was)
              || was == TrafficSignalPhase.INDICATION_FYA);
      if (permissive && !holds.containsKey(entry.getKey())) {
        holds.put(entry.getKey(), now);
      }
    }

    // Apply / expire holds
    Iterator<Map.Entry<BlockPos, Long>> it = holds.entrySet().iterator();
    while (it.hasNext()) {
      Map.Entry<BlockPos, Long> hold = it.next();
      BlockPos pos = hold.getKey();
      Integer state = after.get(pos);
      boolean stillRed = state != null && TrafficSignalPhase.isRedIndication(state);
      if (!stillRed || now - hold.getValue() >= yellowTicks) {
        it.remove();
        continue;
      }
      phase.moveOverlapSignalToYellow(pos);
    }
    return phase;
  }

  /** The longest yellow interval programmed on any phase of the plan (ticks), or the default. */
  static long outputClearanceYellow(TrafficSignalProgrammedPhasePlan plan) {
    long yellow = 0L;
    if (plan != null) {
      for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
        TrafficSignalProgrammedPhase phase = plan.getPhase(n);
        if (phase != null) {
          yellow = Math.max(yellow, phase.getYellow());
        }
      }
    }
    return yellow > 0L ? yellow : DEFAULT_OUTPUT_CLEARANCE_YELLOW;
  }

  /**
   * The FYA left phases whose permissive flash should be held (not cleared) this tick because their
   * own protected green is coming next: the phase is called, on the current barrier, not yet being
   * served, and is what its ring will serve next on this barrier ({@link #servesNextOnBarrier}).
   * The flash then holds through the opposing through's clearance and goes flash &rarr; protected
   * green directly, with no solid-yellow/red on the FYA head (a flashing yellow is always a safe
   * yield, so holding it is safe). Left phases not in this set clear their flash normally (solid
   * yellow with the opposing through, then red).
   *
   * <p>"Called and on this barrier" alone is not enough: a left whose sequence slot the ring has
   * already passed is <em>not</em> served before the barrier crosses when the other barrier has
   * demand (NEMA: it waits for the next cycle). Holding its flash anyway carried a flashing arrow
   * through the all-red and then, when the cross dropped it out of the hold set, the output
   * clearance painted a solid yellow arrow over the cross street's green.</p>
   */
  private java.util.Set<Integer> computeFyaHoldFlash(TrafficSignalProgrammedPhasePlan plan,
      boolean[] called) {
    java.util.Set<Integer> hold = new java.util.HashSet<>();
    for (TrafficSignalProgrammedPhase p : plan.getPhases()) {
      if (!servable(p) || p.getPermissivePhase() <= 0
          || (p.getMovement() != TrafficSignalPhaseMovement.LEFT
          && p.getMovement() != TrafficSignalPhaseMovement.PROTECTED_LEFT)) {
        continue;
      }
      int ci = p.getCircuitIndex();
      int pn = p.getPhaseNumber();
      if (tickCircuits == null || ci < 0 || ci >= tickCircuits.getCircuitCount()
          || tickCircuits.getCircuit(ci).getFlashingLeftSignals().isEmpty()
          || pn >= called.length || !called[pn] || p.getBarrier() != currentBarrier
          || ring1.activePhase == pn || ring2.activePhase == pn) {
        continue;
      }
      int ringNum = ringOf(plan, pn);
      if (ringNum == 0) {
        continue;
      }
      // There is only a flash to hold once the permissive phase has shown green: the hold carries
      // it through that phase's clearance. Before then -- the permissive phase still in its
      // delayed green (a leading pedestrian interval), or not yet up -- the arrow stays red.
      // Holding it there flashed the arrow while the opposing through was still red and the
      // crosswalk it turns across was walking, and when the hold then dropped, the output
      // clearance painted a steady yellow arrow over the walk.
      int pp = p.getPermissivePhase();
      RingRuntime permRing = ring1.activePhase == pp ? ring1
          : ring2.activePhase == pp ? ring2 : null;
      if (permRing == null || permRing.delayActive) {
        continue;
      }
      RingRuntime ring = ringNum == 1 ? ring1 : ring2;
      if (servesNextOnBarrier(ring, ringNum, p, plan, called)) {
        hold.add(pn);
      }
    }
    return hold;
  }

  /**
   * Whether {@code phase} (called, active, on the current barrier, not being served) is what
   * {@code ring} will serve next on this barrier — mirroring {@link #fillIdleRing}'s selection:
   * the forward sequence first, then conditional service, then the within-barrier wrap (which
   * applies only when every calling phase is on this barrier).
   */
  private boolean servesNextOnBarrier(RingRuntime ring, int ringNum,
      TrafficSignalProgrammedPhase phase, TrafficSignalProgrammedPhasePlan plan,
      boolean[] called) {
    int pn = phase.getPhaseNumber();
    int next = peekNextWithinBarrier(ring, ringNum, plan, called);
    if (next != 0) {
      return next == pn;
    }
    if (!ring.condServiceUsed && phase.isConditionalService()) {
      return true;
    }
    if (nextBarrierWithDemand(plan, called) != currentBarrier) {
      return false;
    }
    // The wrap is decided when the ring goes idle, a whole clearance from now, and under
    // coordination a call on another barrier only counts once its window opens -- which the
    // coordinated yield times to happen just as that clearance ends. Predicting the wrap from
    // this tick's gated calls held the flash through the opposing through's yellow and red, then
    // the barrier crossed after all and the output stage showed the arrow's yellow over the
    // cross street's green (issue #318). So predict it only when no other barrier has demand
    // even ungated: a hold is never needed for safety, a wrong one always shows.
    boolean[] ungated = new boolean[called.length];
    for (int n = 1; n < called.length; n++) {
      ungated[n] = called[n] || (n < tickRawCalled.length && tickRawCalled[n]);
    }
    if (nextBarrierWithDemand(plan, ungated) != currentBarrier) {
      return false;
    }
    for (int n : plan.getRingSequence(ringNum)) {
      TrafficSignalProgrammedPhase p = plan.getPhase(n);
      if (p != null && servable(p) && p.getBarrier() == currentBarrier
          && n >= 1 && n < called.length && called[n]
          && n != ring1.activePhase && n != ring2.activePhase) {
        return n == pn;
      }
    }
    return false;
  }

  /**
   * Computes each vehicle overlap's effective interval this tick, applying lag (trailing) and lead
   * (advance) green: an overlap is green while its included phases are green, for {@code trailGreen}
   * ticks after they leave green, and for {@code leadGreen} ticks before an included phase greens
   * (during the preceding within-barrier red clearance); otherwise it follows the stateless base
   * decision (yellow during the included phases' clearance, else red).
   *
   * <p>On top of those configured extensions the overlap is held green through a parent phase's
   * clearance whenever the ring is going straight on to another of the overlap's included phases
   * ({@link #holdsBetweenIncluded}) — the whole point of an overlap is that it does not care which
   * of its parents is up.</p>
   */
  private List<VehInterval> computeOverlapIntervals(TrafficSignalProgrammedPhasePlan plan,
      ServedMovement m1, ServedMovement m2, long now, boolean[] called) {
    List<TrafficSignalProgrammedOverlap> ovs = plan.getVehicleOverlaps();
    List<VehInterval> result = new ArrayList<>(ovs.size());
    for (int i = 0; i < ovs.size(); i++) {
      TrafficSignalProgrammedOverlap ov = ovs.get(i);
      if (overlapOffNow(i)) {
        // Off in the running pattern: the builder leaves its heads alone. Forget its last green
        // so that it does not come back on mid lag when a later pattern turns it on again.
        overlapLastGreen.remove(i);
        overlapClearing.remove(i);
        result.add(VehInterval.RED);
        continue;
      }
      VehInterval base = AdvancedPhaseBuilder.overlapState(ov.getIncludedPhases(), m1, m2);
      if (i < overlapReturning.length && overlapReturning[i]) {
        // Turned back on by the pattern while a parent is already clearing: its heads were red
        // all through that green, so they stay red for its yellow and come on with the next
        // green. Following the parent at once took them from red to yellow and back.
        if (base == VehInterval.YELLOW) {
          result.add(VehInterval.RED);
          continue;
        }
        overlapReturning[i] = false;
      }
      VehInterval eff;
      if (base == VehInterval.GREEN) {
        overlapLastGreen.put(i, now);
        overlapClearing.remove(i);
        eff = VehInterval.GREEN;
      } else {
        Long last = overlapLastGreen.get(i);
        boolean trailing = ov.getTrailGreen() > 0L && last != null
            && (now - last) < ov.getTrailGreen();
        eff = trailing ? VehInterval.GREEN : base;
        // Lead (advance) green: green early before an included phase's vehicle green, in its
        // own delayed green or the within-barrier red clearance ahead of it.
        if (eff != VehInterval.GREEN && ov.getLeadGreen() > 0L
            && leadingIntoIncluded(ov, plan, now, called)) {
          eff = VehInterval.GREEN;
        }
        // Parent to parent: a ring clearing one included phase straight into another needs no
        // clearance on the overlap itself, so hold it green rather than cycling it to red. Not
        // once it has begun to clear: it then finishes, and comes on with its next parent.
        if (eff != VehInterval.GREEN && !overlapClearing.contains(i)
            && holdsBetweenIncluded(ov, plan, now, called)) {
          eff = VehInterval.GREEN;
        }
      }
      // -GRN/YEL: force red while a modifier phase is green or yellow.
      if (ov.getType() == TrafficSignalOverlapType.MINUS_GREEN_YELLOW
          && AdvancedPhaseBuilder.anyServedActive(ov.getModifierPhases(), m1, m2)) {
        eff = VehInterval.RED;
      }
      if (base != VehInterval.GREEN && eff != VehInterval.GREEN) {
        overlapClearing.add(i);
      }
      result.add(eff);
    }
    return result;
  }

  /**
   * Whether the overlap is running from one of its parents straight into another, so that nothing
   * on the overlap's own movement is being taken away and it should stay green through the
   * clearance between them.
   *
   * <p>An overlap is green while any of its {@link TrafficSignalProgrammedOverlap#getIncludedPhases()
   * included} phases is green, so a ring stepping from one included phase to the next — a right
   * turn overlapping both of the side street's phases, say — has the overlap green on either side
   * of the change. Without this hold the stateless base decision yellows and reds it in between
   * purely because the <em>parent</em> is clearing, and the driver on the overlap gets a red
   * between two greens for no reason. A real controller carries the overlap straight through: the
   * clearance belongs to the movement that is ending, and the overlap's movement is not.</p>
   *
   * <p>Deliberately limited to a change <em>within</em> the current barrier ({@link
   * #peekNextWithinBarrier} answers 0 across one). Crossing a barrier starts the conflicting
   * movements in the other ring, and the overlap's included phases say nothing about those, so the
   * overlap clears normally there.</p>
   *
   * <p>A parent that starts with a leading pedestrian interval ({@code DLY GRN}) is not held into
   * either: that delay exists to give the pedestrians crossing the overlap's own path a head
   * start, and the overlap has to be red for it.</p>
   *
   * <p>The next phase is judged from the calls as they will stand when the clearance ends ({@link
   * #calledAfter}). Under coordination a lagging left's call is accepted only once its window
   * opens, part-way through the through's clearance, and judged on this tick's calls the overlap
   * of the two blinked yellow until it was (issue #467).</p>
   */
  private boolean holdsBetweenIncluded(TrafficSignalProgrammedOverlap ov,
      TrafficSignalProgrammedPhasePlan plan, long now, boolean[] called) {
    return ringHoldsBetweenIncluded(ring1, 1, ov, plan, now, called)
        || ringHoldsBetweenIncluded(ring2, 2, ov, plan, now, called);
  }

  /** {@link #holdsBetweenIncluded} for one ring. */
  private boolean ringHoldsBetweenIncluded(RingRuntime ring, int ringNum,
      TrafficSignalProgrammedOverlap ov, TrafficSignalProgrammedPhasePlan plan, long now,
      boolean[] called) {
    if (ring.activePhase == 0 || ring.interval == VehInterval.GREEN
        || !contains(ov.getIncludedPhases(), ring.activePhase)) {
      return false; // not clearing one of this overlap's parents
    }
    int next = peekNextWithinBarrier(ring, ringNum, plan,
        calledAfter(plan, called, barrierClearTime(ring, plan, now)));
    if (next == 0 || !contains(ov.getIncludedPhases(), next)) {
      return false; // across the barrier, or on to something the overlap does not run with
    }
    TrafficSignalProgrammedPhase upcoming = plan.getPhase(next);
    return upcoming != null && upcoming.getDelayedGreen() <= 0L;
  }

  /**
   * The calls as {@link #isCalled} will give them {@code ahead} ticks from now, if the demand
   * stays as it is: the calls accepted already, and those whose permissive window will be open by
   * then for a service the phase has not had yet. A call that will still be shut out then is left
   * out, so a ring that will cross the barrier instead is never predicted to stay (issue #318).
   */
  private boolean[] calledAfter(TrafficSignalProgrammedPhasePlan plan, boolean[] called,
      long ahead) {
    if (!coordinated) {
      return called;
    }
    boolean[] out = called.clone();
    for (int n = 1; n < out.length && n < tickRawCalled.length; n++) {
      if (!out[n] && tickRawCalled[n] && startableIn(plan, n, ahead)) {
        long instance = Math.floorDiv(cycleTime + ahead - windowStart[n], Math.max(1L, cycleTicks))
            + (inDonatedTime(plan, n, ahead) ? 1L : 0L);
        out[n] = servedWindow[n] != instance;
      }
    }
    return out;
  }

  /** Whether any ring is within the overlap's lead window heading into one of its included phases. */
  private boolean leadingIntoIncluded(TrafficSignalProgrammedOverlap ov,
      TrafficSignalProgrammedPhasePlan plan, long now, boolean[] called) {
    for (int p : ov.getIncludedPhases()) {
      if (ringLeadsInto(ring1, 1, p, ov.getLeadGreen(), plan, now, called)
          || ringLeadsInto(ring2, 2, p, ov.getLeadGreen(), plan, now, called)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether the overlap should be leading green into {@code includedPhase} on {@code ring} now:
   * we are within {@code leadGreen} of that phase's <em>vehicle</em> green, counted back from
   * the end of its delayed green ({@code DLY GRN}) when it has one. Never into a transit queue
   * jump: that hold is the bus's alone.
   *
   * <p>Two windows. While the included phase is itself in its delay, the vehicle green is known
   * exactly, whichever way the phase was entered (across a barrier included), so a bike overlap
   * can lead the vehicles the way the walk does: a leading bike interval (#267). Before that,
   * during the red clearance of the phase ahead of it on the same barrier, the next phase is
   * predicted ({@link #peekNextWithinBarrier}) and so is its delay ({@link #startDelay}); the
   * cross-barrier next phase is not determined until the barrier is crossed, so there the lead
   * starts with the phase.</p>
   */
  private boolean ringLeadsInto(RingRuntime ring, int ringNum, int includedPhase, long leadGreen,
      TrafficSignalProgrammedPhasePlan plan, long now, boolean[] called) {
    if (ring.activePhase == 0) {
      return false;
    }
    if (ring.interval == VehInterval.GREEN) {
      // the included phase's own delay: its vehicles are still red until delayStart + delayLength,
      // and then for the red+amber after it. Not a transit queue jump: that hold is the bus's
      // alone, and an overlap greening into it would turn across the bus as it pulls away
      if (ring.activePhase != includedPhase || ring.queueJump) {
        return false;
      }
      if (ring.delayActive) {
        long redAmber = ring.raActive ? redAmberTicks : 0L;
        return (ring.delayStart + ring.delayLength + redAmber - now) <= leadGreen;
      }
      if (ring.raActive) {
        return (ring.raStart + redAmberTicks - now) <= leadGreen;
      }
      return false;
    }
    if (ring.interval != VehInterval.RED) {
      return false; // lead green is shown only in the red before the phase's vehicle green
    }
    TrafficSignalProgrammedPhase active = plan.getPhase(ring.activePhase);
    if (active == null) {
      return false;
    }
    long clearEnd = ring.intervalStart + active.getRedClear();
    if (now >= clearEnd) {
      return false; // clearance already done
    }
    if (peekNextWithinBarrier(ring, ringNum, plan, called) != includedPhase) {
      return false;
    }
    TrafficSignalProgrammedPhase next = plan.getPhase(includedPhase);
    if (next != null && queueJumpFor(includedPhase) > 0L) {
      return false; // it will open with a queue jump, which the overlap does not lead into
    }
    long vehicleGreen = clearEnd + (next == null ? 0L : startDelay(next, pedServiceAtStart(next)))
        + redAmberTicks;
    return (vehicleGreen - now) <= leadGreen; // inside the lead window
  }

  /**
   * The next phase {@code ring} will serve on the current barrier (mirrors {@link #fillIdleRing}'s
   * selection), or 0 if the next slot is across the barrier (the cross-barrier next phase is not
   * determined here, so lead green doesn't apply across a barrier).
   */
  private int peekNextWithinBarrier(RingRuntime ring, int ringNum,
      TrafficSignalProgrammedPhasePlan plan, boolean[] called) {
    int[] seq = plan.getRingSequence(ringNum);
    for (int idx = ring.sequencePos + 1; idx < seq.length; idx++) {
      int phaseNumber = seq[idx];
      TrafficSignalProgrammedPhase phase = plan.getPhase(phaseNumber);
      if (phase == null) {
        continue;
      }
      if (phase.getBarrier() != currentBarrier) {
        return 0;
      }
      if (!servable(phase)) {
        continue;
      }
      if (phaseNumber >= 1 && phaseNumber < called.length && called[phaseNumber]) {
        return phaseNumber;
      }
    }
    return 0;
  }

  /** Returns {@code phase} (and records it) only if it differs from the last applied phase. */
  private TrafficSignalPhase changedOrNull(TrafficSignalPhase phase) {
    if (lastApplied == null || !phase.equals(lastApplied)) {
      lastApplied = phase;
      return phase;
    }
    return null;
  }

  private void resetRings() {
    resetRing(ring1);
    resetRing(ring2);
  }

  private void resetRing(RingRuntime ring) {
    ring.activePhase = 0;
    ring.sequencePos = -1;
    ring.interval = VehInterval.RED;
    ring.resting = false;
    ring.pedServing = false;
    ring.delayActive = false;
    ring.queueJump = false;
    ring.raActive = false;
    ring.gfActive = false;
    ring.maxStart = -1L;
    ring.dualEntry = false;
    ring.condServiceUsed = false;
    ring.clearedAlongside = -1;
    ring.coordYieldFor = 0;
    ring.yieldedFor = 0;
    ring.barrierWaiting = false;
    ring.exclusionWait = false;
    ring.exclusionFor = 0;
  }

  // region: Ring stepping

  /** Advances one ring's currently-active phase through green -> yellow -> red clearance. */
  private void advanceRing(RingRuntime ring, TrafficSignalProgrammedPhasePlan plan, int ringNum,
      long now, boolean[] called) {
    ring.crossYieldWanted = false; // re-decided below, only while a coordinated phase is green
    if (ring.activePhase == 0) {
      return;
    }
    TrafficSignalProgrammedPhase phase = plan.getPhase(ring.activePhase);
    if (phase == null) {
      ring.activePhase = 0;
      return;
    }

    switch (ring.interval) {
      case GREEN: {
        // Green flash: the green has already been told to end; flash out its time, then yellow.
        if (ring.gfActive) {
          if (now - ring.gfStart >= greenFlashTicks) {
            ring.gfActive = false;
            ring.interval = VehInterval.YELLOW;
            ring.intervalStart = now;
          }
          break;
        }
        // A vehicle call holds (extends) the green.
        // Delayed green (DLY GRN): hold the vehicle red while the leading ped walk runs. The
        // green/max/passage clocks do not start until the delay ends, so the phase still gets its
        // full minimum green afterward.
        if (ring.delayActive) {
          if (now - ring.delayStart < ring.delayLength) {
            ring.lastActuation = now; // keep the (not-yet-started) green from instantly gapping out
            break;
          }
          ring.delayActive = false;
          ring.queueJump = false;
          ring.greenStart = now;
          ring.intervalStart = now;
          ring.lastActuation = now;
          ring.raStart = now; // red+amber, if on, follows the delay
        }
        // Red+amber: hold the green clocks the same way until it is over.
        if (ring.raActive) {
          if (now - ring.raStart < redAmberTicks) {
            ring.lastActuation = now;
            break;
          }
          ring.raActive = false;
          ring.greenStart = now;
          ring.intervalStart = now;
          ring.lastActuation = now;
          if (ring.raDefersWalk) {
            ring.pedStart = now; // the walk starts with the green
          }
        }
        // MAX recall is a constant call that also extends: it holds the green as a vehicle in the
        // zone would, so the phase runs to its max green whenever a conflicting call is waiting
        // (and rests otherwise). Treated only as a call, it gapped out at its min green exactly
        // like MIN recall.
        if (vehicleCount(phase) > 0 || transitCall(plan, phase)
            || recallOf(phase) == TrafficSignalRecallMode.MAXIMUM) {
          ring.lastActuation = now;
        }
        // A dual-entry companion that picks up demand of its own (a vehicle in its zone, a button
        // press) is from here an ordinary served phase: it extends on its own passage timer and is
        // subject to force-off, the coordinated yield and cross-barrier conflict like any other.
        // Left flagged, it had no split at all — only max-out could end it, so under coordination
        // it held the mains out for a full max green after its companion had already cleared.
        if (ring.dualEntry && (vehicleCount(phase) > 0 || pedRequestPresent(phase))) {
          ring.dualEntry = false;
        }
        // Only demand that actually conflicts with THIS phase can end it. A call on the same
        // barrier in the other ring (e.g. a left turn beside its adjacent through) is compatible
        // and must not clear this green — the other ring handles it while this one keeps running.
        boolean conflict = demandConflictsWith(phase, ringNum, plan, called);
        RingRuntime companion = (ring == ring1) ? ring2 : ring1;
        int companionRingNum = (ring == ring1) ? 2 : 1;
        if (ring.dualEntry) {
          // A dual-entry companion rides with the other ring's same-barrier service. Cross-barrier
          // demand alone must NOT end it early — under coordination the main-street phases are
          // always called, which would otherwise strip the companion right back off the side
          // street. It yields only to within-barrier demand it conflicts with, or when the
          // companion ring finishes its barrier work (so the pair clears together).
          conflict = withinBarrierConflict(phase, ringNum, plan, called)
              || !ringWorkingBarrier(companion, companionRingNum, plan, called);
        }
        int phaseNum = ring.activePhase;
        boolean isCoord = coordinated && coordPhase[phaseNum];
        // The running pattern omits this phase (it was green when the pattern was taken up):
        // end it as a conflicting call would, with nothing needing to be waiting. It keeps its
        // minimum green and its pedestrian clearance, then clears through yellow and red.
        boolean omitOff = omitted(phaseNum);

        // Coordinated yield point. A coordinated phase has no force-off, so it can only be taken
        // off green once a conflicting call is ACCEPTED — which cannot happen until that phase's
        // own permissive window opens. With a tight side-street split that is far too late: the
        // mains' pedestrian clearance, yellow and red all land inside the side street's window, the
        // side street is then served entirely outside its window on bare min green, and the whole
        // cycle sits permanently late with nothing to ever take the lateness back.
        //
        // So give the coordinated phase a yield point of its own, set back from its window end by
        // everything its termination actually costs — pedestrian clearance when it is serving one,
        // plus yellow and red — so the next phase's green begins at that phase's window start. It
        // yields only when a conflicting movement is genuinely waiting, judged on raw demand
        // because the waiting phase's window has not opened yet; with nothing calling anywhere the
        // coordinated phase keeps resting in green, which is the whole point of coordination.
        //
        // The same test is what stops the coordinated phase yielding EARLY: until its yield point
        // it holds green (past max green, which coordinated phases are already exempt from) rather
        // than giving the time away and shifting the rest of the cycle. A coordinated phase that
        // finds itself outside its own window dwells on green until the cycle comes back round to
        // that point — add-only offset correction; see coordYieldReached.
        // Budget the pedestrian clearance this phase still OWES, not the whole interval: with a
        // ped recall the walk and its clearance run once from green start and are usually long
        // finished by the yield point, so charging the full interval yields that much too early —
        // the next phase then starts before its own window opens and is force-off'd on bare min
        // green, starving it. A phase resting on WALK is the exception: it recycles the walk, so
        // its clearance has not started counting down and it still owes all of it.
        long pedRemaining = 0L;
        if (ring.pedServing) {
          pedRemaining = ring.resting ? phase.getPedClear()
              : Math.max(0L, ring.pedStart + ring.walkHold + phase.getPedClear() - now);
        }
        long coordClearance = phase.getYellow() + phase.getRedClear() + pedRemaining
            + greenFlashTicks;
        // A coordinated green OUTSIDE its own window is not always running late: after an early
        // return (a side street that gapped out) it came up early, and the time it is filling may
        // be another conflicting phase's window — typically a lead left at the top of the cycle.
        // Dwelling to its own yield point there held the left's accepted call until the far end of
        // the window, so the left then ran straight after the side street every cycle. So it also
        // yields, early enough for that phase to start on time, when a waiting conflicting phase's
        // window is about to open. Nothing is shortened: the time given up was never its own.
        if (isCoord && !ring.dualEntry && ring.coordYieldFor == 0) {
          ring.coordYieldFor = conflictingWindowOpening(phase, ringNum, plan, coordClearance);
        }
        if (ring.coordYieldFor != 0 && !tickRawCalled[ring.coordYieldFor]) {
          ring.coordYieldFor = 0; // the waiting phase's demand went away before the clearance
        }
        int windowOpeningFor = isCoord && !ring.dualEntry ? ring.coordYieldFor : 0;
        // The yield point yields only to a call that can still be served once the clearance is
        // over: one whose permissive period will still be open then (startableIn). Yielding to a
        // call that has missed its period this cycle served nobody -- the call waits for its next
        // window -- and the coordinated green went green, yellow, red and green again.
        //
        // A call across the barrier is one decision for both rings: the barrier crosses only
        // once both have cleared.
        // - It must still be startable once the slower ring has cleared (partnerClear), not just
        //   this one.
        // - While the other ring still has more to time than this phase's own clearance (a walk
        //   running past its yield point), this ring holds green and yields when its clearance
        //   ends with the other's. Yielding at once only put it red beside a green it does not
        //   conflict with for as long as the overrun lasted (a UWS junction's NB through).
        // - When either ring's coordinated phase yields for one (crossYieldWanted), the other's
        //   follows, even before its own yield point or while it dwells outside its window.
        //   Otherwise, after a preempt, one through yielded early for barrier B's window while
        //   the other, still finishing its walk, missed it and dwelled a whole cycle with the
        //   first ring dark beside it (issue #372).
        boolean coordYieldDue = false;
        if (isCoord && !ring.dualEntry) {
          long partnerClear = barrierClearTime(companion, plan, now);
          long crossClear = Math.max(Math.max(coordClearance, barrierClearTime(ring, plan, now)),
              partnerClear);
          boolean partnerSlower = partnerClear > coordClearance;
          if (windowOpeningFor != 0) {
            TrafficSignalProgrammedPhase opening = plan.getPhase(windowOpeningFor);
            boolean cross = opening == null || opening.getBarrier() != phase.getBarrier();
            if (!cross) {
              coordYieldDue = true;
            } else if (startableIn(plan, windowOpeningFor, crossClear)) {
              ring.crossYieldWanted = true;
              coordYieldDue = !partnerSlower;
            } else {
              ring.coordYieldFor = 0; // the barrier cannot cross in time for it: dwell instead
              windowOpeningFor = 0;
            }
          }
          if (windowOpeningFor == 0) {
            boolean reached = coordYieldReached(phaseNum, coordClearance, now - ring.greenStart);
            boolean follow = companion.crossYieldWanted;
            if (reached || follow) {
              boolean[] startable = startableAfter(plan, tickRawCalled, coordClearance);
              boolean[] crossStartable = startableAfter(plan, tickRawCalled, crossClear);
              boolean[] within = new boolean[startable.length];
              boolean[] across = new boolean[startable.length];
              for (int n = 1; n < startable.length; n++) {
                TrafficSignalProgrammedPhase other = plan.getPhase(n);
                if (other != null && other.getBarrier() == phase.getBarrier()) {
                  within[n] = startable[n];
                } else {
                  across[n] = crossStartable[n];
                }
              }
              boolean acrossDemand = demandConflictsWith(phase, ringNum, plan, across);
              if (reached && acrossDemand) {
                ring.crossYieldWanted = true;
              }
              coordYieldDue = (reached && demandConflictsWith(phase, ringNum, plan, within))
                  || (acrossDemand && !partnerSlower);
            }
          }
        }
        // While a coordinated phase is holding for its yield point, ordinary gap-out/conflict
        // termination must not take it off green — that is what the hold IS.
        boolean coordHold = isCoord && !ring.dualEntry && !coordYieldDue;

        // Rest-in-walk clearance: a phase resting on WALK cannot snap the walk straight to
        // don't-walk when a conflicting call arrives — it must first run pedestrian clearance
        // (FDW). End the rest (the vehicle stays green) and re-arm the ped timer to the start of
        // FDW; the terminate logic below then holds the green until the clearance finishes. A
        // coordinated phase reaching its yield point starts the same clearance, so that the walk
        // it is resting on ends early enough for the next phase to start on time.
        if (ring.resting && ring.pedServing && phase.isRestInWalk()
            && (conflict || coordYieldDue || omitOff)) {
          ring.resting = false;
          // Start the clearance now — unless the walk being rested on is still inside its own
          // walk interval (a phase re-flagged resting during its first WALK), in which case the
          // walk times out first: a WALK is never cut short of its walk time.
          ring.pedStart = Math.max(ring.pedStart, now - ring.walkHold);
        }
        long greenElapsed = now - ring.greenStart;
        // Volume-density: minimum green is extended by added initial (queue at start) and bike
        // minimum green; the passage gaps shorter as green runs on; Max 2 replaces Max 1 in
        // coordinated operation when set.
        long addedInit = AdvancedActuationTiming.addedInitial(
            ring.queueAtStart, phase.getAddedInitial(), phase.getMaxInitial());
        long effMinGreen = AdvancedActuationTiming.effectiveMinGreen(
            phase.getMinGreen(), addedInit, phase.getBikeMinGreen(), ring.bikeCall);
        long effMaxGreen = AdvancedActuationTiming.effectiveMaxGreen(
            phase.getMaxGreen(), phase.getMax2(), coordinated || patternMax2(phaseNum));
        long normalMaxGreen = Math.max(0L, effMaxGreen - greenFlashTicks);
        effMaxGreen = applyPriorityToMaxGreen(plan, phaseNum, phase, ringNum, effMaxGreen,
            effMinGreen);
        // Green flash: the flash is the last part of the green, so the green is told to end that
        // much sooner and still turns yellow when it would have without it.
        effMinGreen = Math.max(0L, effMinGreen - greenFlashTicks);
        effMaxGreen = Math.max(0L, effMaxGreen - greenFlashTicks);
        long effPassage = AdvancedActuationTiming.effectivePassage(phase.getPassage(),
            phase.getMinGap(), phase.getTimeBeforeReduce(), phase.getTimeToReduce(), greenElapsed);
        boolean minMet = greenElapsed >= effMinGreen;
        boolean pedDone = !ring.pedServing
            || (now - ring.pedStart) >= (ring.walkHold + phase.getPedClear());
        // A pedestrian call on the phase already in green — the button pressed after its walk
        // finished, or while it holds/rests with no ped service — is served now if nothing
        // conflicting is waiting (the phase is resting; a real controller recycles the walk).
        // With a conflicting call the phase terminates instead and the latched request recalls
        // it for the next service. Without this the request was never served and, since the
        // requester only resets on WALK/FDW, it stayed lit for good.
        //
        // A coordinated phase recycles its walk only inside its pedestrian permissive period: the
        // new walk, its clearance, yellow and red must all end by the phase's window end. The
        // waiting phases' windows have not opened, so `conflict` does not see them, and a walk
        // recycled late ran past the yield point: the next phase started late and the overrun
        // carried across the barrier. That holds with nothing calling at the press too: a call
        // registered a moment after the walk came up could no longer be served in its own window
        // (a UWS junction's barrier B call waited a whole cycle behind such a walk). The latched
        // request is served with the phase's next walk instead.
        boolean recycleFits = true;
        if (isCoord && !ring.dualEntry) {
          long windowLen = windowEnd[phaseNum] - windowStart[phaseNum];
          long pos = windowPos(windowStart[phaseNum]);
          recycleFits = windowLen <= 0L || (pos < windowLen
              && pos + phase.getWalk() + phase.getPedClear() + phase.getYellow()
              + phase.getRedClear() + greenFlashTicks <= windowLen);
        }
        if (pedDone && !conflict && !coordYieldDue && !omitOff && recycleFits
            && !ring.delayActive
            && !(ring.resting && phase.isRestInWalk()) && pedRequestPresent(phase)) {
          ring.pedServing = true;
          ring.pedStart = now;
          ring.walkHold = phase.getWalk();
          pedDone = false;
        }
        // NEMA MAX: the max-green timer runs only while a conflicting call is present (it starts
        // at the call's registration, not at green start, and resets if the call drops) — an
        // unopposed green rests instead of cycling to yellow for nobody.
        if (conflict) {
          if (ring.maxStart < 0L) {
            ring.maxStart = now;
          }
        } else {
          ring.maxStart = -1L;
        }
        // The coordinated phase rests in green (no max-out); it yields only to a called phase.
        // Max-out must not truncate pedestrian clearance — the walk/FDW interval finishes first.
        //
        // Any other phase maxes out, resting or not (issue #317). A rest phase has no max-out
        // to give up while nothing conflicts (the timer above only runs against a conflicting
        // call), but once a call registers MAX times against it as NEMA does. Exempting the
        // rest flag left a FREE controller resting on its main street (the no-demand rest, or
        // the rest phases a controller leaving flash comes up on) with only gap-out to end it:
        // with vehicles standing in its zones the side street waited for good. Force-off keeps
        // its rest exemption below; it is timed against the cycle, not against a call.
        boolean maxOut = !isCoord && ring.maxStart >= 0L
            && (now - ring.maxStart) >= effMaxGreen && pedDone;
        if (ring.maxStart >= 0L) {
          recordPriorityExtension(plan, phaseNum, now - ring.maxStart - normalMaxGreen);
        }
        boolean gapOut = (now - ring.lastActuation) >= effPassage;
        // Coordinated force-off: a non-coordinated phase must end at its yield point — its window
        // end less its own clearance — so the next phase's green starts at its window start rather
        // than a clearance later (see pastYieldPoint, which also covers the cycle wrap and a phase
        // served outside its window). Like max-out, force-off never truncates pedestrian clearance
        // (the walk/FDW finishes first), and a resting phase is exempt (with no demand anywhere
        // there is nothing to return the time to). A dual-entry companion is exempt while riding —
        // its own split/force-off apply only when it is served on its own call; the pair ends via
        // the companion's termination.
        // A lead started early, before its barrier's time (beforeLeadWindow), is not outside its
        // window but ahead of it: it is not forced off until its own yield point.
        boolean forceOff = coordinated && !isCoord && !ring.resting && !ring.dualEntry
            && pastYieldPoint(plan, phaseNum,
                phase.getYellow() + phase.getRedClear() + greenFlashTicks) && pedDone
            && !beforeLeadWindow(plan, phaseNum, 0L, false);

        // Terminate on max-out or force-off, or once min green is met, ped clearance is done, the
        // phase has gapped out, and something conflicting is actually waiting (otherwise rest in
        // green). A dual-entry companion follows the same rule: with no conflicting demand it
        // simply holds green alongside whatever the other ring serves on this barrier.
        //
        // Except that it need not gap out. While flagged it has no demand of its own (a call
        // clears the flag above), so the only thing extending it is MAX recall, which re-arms the
        // passage timer every tick. A coordinated phase dual-entered on MAX recall is also exempt
        // from max-out, force-off and the coordinated yield, so once the ring it rode with had
        // finished, nothing could end it and it held green for good (issue #275).
        boolean gapDone = gapOut || ring.dualEntry;
        boolean terminate = maxOut || forceOff || (coordYieldDue && pedDone)
            || (!coordHold && minMet && pedDone && gapDone && conflict)
            || (omitOff && minMet && pedDone);

        // Hold at the barrier. Everything still calling against this green is on ANOTHER barrier,
        // so terminating releases nothing: the barrier cannot cross while the other ring is still
        // working this one, and the ring would go dark (or clear and immediately re-serve) beside
        // a green it does not conflict with. That is the reported "phase 6 goes fully red between
        // 1+6 and 2+6" — the calls on the side street gapped the unopposed 6 out while ring 1 was
        // still running the lead left and its through. Hold the green and end it the moment the
        // other ring is ready; the max-green timer keeps running underneath (NEMA MAX times
        // against any conflicting call), so nothing is given away by waiting.
        //
        // Coordination's own terminations are exempt: force-off and the coordinated yield are
        // timed against the cycle, both rings reach them together, and delaying either would
        // shift the whole plan. A dual-entry companion neither holds nor is held — it already
        // rides with, and clears with, the ring it companions.
        //
        // Two rings that have both finished must not hold each other, so a held ring flags itself
        // ready (barrierWaiting) and a ring whose companion is flagged terminates at once; the
        // flagged ring then re-decides in the same tick (see the second advanceRing pass in
        // tick()), so a concurrent pair still goes to yellow together and crosses together.
        boolean barrierHold = terminate && minMet && !forceOff && !coordYieldDue && !omitOff
            && !ring.dualEntry && !companion.dualEntry
            && !withinBarrierConflict(phase, ringNum, plan, called)
            && ringWorkingBarrier(companion, companionRingNum, plan, called)
            && !companion.barrierWaiting;
        ring.barrierWaiting = barrierHold;
        if (barrierHold) {
          terminate = false;
        }
        if (terminate && minMet) {
          // Phase next: commit to the calls this termination is for -- those that can still
          // start once this phase has cleared (a call past its permissive period by then waits
          // for its next window, so committing it would start it too late; see startableIn).
          commitConflictingCalls(phase, ringNum, plan, startableAfter(plan, called,
              phase.getYellow() + phase.getRedClear() + greenFlashTicks));
          if (coordYieldDue && windowOpeningFor == 0) {
            // The coordinated yield point is decided on RAW demand, because the waiting phase's
            // window has not opened yet and so cannot have accepted its call; the commitment
            // above, made from accepted calls, therefore misses exactly the call this yield is
            // for. Commit it too (NEMA phase next is fixed at the start of yellow): otherwise a
            // call that drops during the clearance -- a car turning away, a presence call
            // clearing -- left nothing to serve, and the coordinated phases went yellow, red and
            // green again for nobody (the Main St corridor's phantom clearances). Only calls
            // that will still be startable once the clearance is over, as for the yield itself.
            boolean[] raw = new boolean[tickRawCalled.length];
            for (int n = 1; n < raw.length; n++) {
              raw[n] = tickRawCalled[n] && !(coordinated && coordPhase[n]);
            }
            commitConflictingCalls(phase, ringNum, plan, startableAfter(plan, raw,
                phase.getYellow() + phase.getRedClear() + greenFlashTicks));
          }
          if (windowOpeningFor != 0 && coordYieldDue) {
            // Its window has not opened yet, so its call is not accepted and the commitment
            // above missed it; without this the idle ring would re-serve the coordinated phase.
            committedCalls[windowOpeningFor] = true;
            ring.yieldedFor = windowOpeningFor;
          }
          if (forceOff) {
            // Forcing off consumes the window acceptance: the phase's window has closed, so it has
            // had its chance this cycle and the remaining time belongs to the coordinated phase.
            // Without this the acceptance latch survives under continuous demand (it is only
            // cleared when the demand itself drops), leaving the side street with a standing call
            // straight through the mains' green — which terminates the coordinated phase after
            // bare min green and pulls the controller permanently off its offset.
            windowAccepted[phaseNum] = false;
          }
          if (greenFlashTicks > 0L) {
            ring.gfActive = true; // flash the last of the green, then yellow (above)
            ring.gfStart = now;
          } else {
            ring.interval = VehInterval.YELLOW;
            ring.intervalStart = now;
          }
          ring.pedServing = false;
        } else if (phase.isRestInWalk() && !conflict && !omitOff) {
          // Rest in Walk: while this phase holds green with nothing else calling, recall the WALK
          // rather than sitting in don't-walk after the first ped clearance — whether the phase was
          // entered as the no-demand rest or served by a call. But never cut off a pedestrian
          // clearance already in progress (e.g. one the clearance block above started for a
          // conflict that then dropped): let the FDW finish, then recycle to WALK. A clearance is
          // in progress once the ped has passed WALK and hasn't reached don't-walk yet.
          boolean clearanceInProgress = ring.pedServing && !pedDone
              && (now - ring.pedStart) >= ring.walkHold;
          if (!clearanceInProgress) {
            ring.resting = true;
            ring.pedServing = true;
          }
        }
        break;
      }
      case YELLOW: {
        if (now - ring.intervalStart >= phase.getYellow()) {
          ring.interval = VehInterval.RED;
          ring.intervalStart = now;
        }
        break;
      }
      case RED:
      default: {
        if (now - ring.intervalStart >= phase.getRedClear()) {
          // Phase fully cleared; ring goes idle and will pick its next phase below.
          RingRuntime other = ring == ring1 ? ring2 : ring1;
          ring.clearedAlongside = other.activePhase != 0 ? other.serviceSeq : -1;
          ring.activePhase = 0;
          ring.resting = false;
        }
        break;
      }
    }
  }

  /** If the ring is idle, start the next called phase in its sequence on the current barrier. */
  private void fillIdleRing(RingRuntime ring, TrafficSignalProgrammedPhasePlan plan, int ringNum,
      long now, boolean[] called) {
    if (ring.activePhase != 0) {
      return;
    }
    // A ring already waiting for an excluded call keeps its turn: it ignores a wait the other ring
    // has just taken up beside it, so two idle rings never wait on each other.
    boolean held = ring.exclusionWait;
    ring.exclusionWait = false;
    ring.exclusionFor = 0;
    int[] seq = plan.getRingSequence(ringNum);
    for (int idx = ring.sequencePos + 1; idx < seq.length; idx++) {
      int phaseNumber = seq[idx];
      TrafficSignalProgrammedPhase phase = plan.getPhase(phaseNumber);
      if (phase != null && servable(phase) && phase.getBarrier() == currentBarrier
          && phaseNumber >= 1 && phaseNumber < called.length && called[phaseNumber]
          && (excludedByOtherRing(ring, phaseNumber, plan)
          || excludedBesideOtherRingsWait(ring, held, phaseNumber, plan))) {
        // Called, but excluded from timing beside the other ring's phase (or beside the phase
        // the idle other ring is waiting for): wait at this slot (sequencePos stays before it)
        // until that phase has cleared, rather than skip it.
        waitForExclusion(ring, phaseNumber);
        return;
      }
      ring.sequencePos = idx;
      // Skip unusable phases and phases on another barrier. The shared currentBarrier — not a
      // sequence break — keeps both rings on the same barrier, so a ring advances past phases that
      // aren't on the barrier being served this crossing rather than stopping at the first one.
      if (phase == null || !servable(phase) || phase.getBarrier() != currentBarrier) {
        continue;
      }
      if (phaseNumber >= 1 && phaseNumber < called.length && called[phaseNumber]) {
        startGreen(ring, phase, now);
        return;
      }
      // Active phase on this barrier but not called right now — skip its slot this cycle.
    }
    // No forward phase is called on this barrier. Conditional service: re-serve (at most once per
    // barrier) an earlier conditional-service phase on this barrier that has reacquired a call —
    // e.g. a lagging left that re-fills before the barrier crosses. sequencePos is left at the
    // barrier end so the ring parks (and crosses) after the re-served phase terminates.
    if (!ring.condServiceUsed) {
      for (int idx = 0; idx < seq.length; idx++) {
        int phaseNumber = seq[idx];
        TrafficSignalProgrammedPhase phase = plan.getPhase(phaseNumber);
        if (phase != null && servable(phase) && phase.getBarrier() == currentBarrier
            && phase.isConditionalService()
            && phaseNumber >= 1 && phaseNumber < called.length && called[phaseNumber]
            && !excludedByOtherRing(ring, phaseNumber, plan)
            && !excludedBesideOtherRingsWait(ring, held, phaseNumber, plan)) {
          startGreen(ring, phase, now);
          ring.condServiceUsed = true;
          return;
        }
      }
    }
    // Within-barrier wrap: when every calling phase is on this barrier (so a crossing would land
    // right back here), re-serve an earlier called phase in this ring directly instead of parking.
    // Parking would force a full both-ring barrier re-cross — needlessly clearing the other ring's
    // compatible green (e.g. the adjacent through would run green -> yellow -> red -> green around
    // a left-turn call that never conflicted with it).
    //
    // A called phase the wrap reaches that is excluded beside the other ring's phase holds the
    // ring, as the forward path does, rather than being skipped for the next called phase: skipping
    // it restarted (say) a recalled through, the other ring's termination for it was wasted, and
    // it starved for as long as no other barrier called (issue #359). A phase excluded beside the
    // one the idle other ring is waiting for is skipped instead, so that ring's wait is not wasted
    // either.
    if (nextBarrierWithDemand(plan, called) == currentBarrier) {
      for (int idx = 0; idx < seq.length; idx++) {
        int phaseNumber = seq[idx];
        TrafficSignalProgrammedPhase phase = plan.getPhase(phaseNumber);
        if (phase != null && servable(phase) && phase.getBarrier() == currentBarrier
            && phaseNumber >= 1 && phaseNumber < called.length && called[phaseNumber]
            && phaseNumber != ring1.activePhase && phaseNumber != ring2.activePhase
            && !excludedBesideOtherRingsWait(ring, held, phaseNumber, plan)) {
          if (excludedByOtherRing(ring, phaseNumber, plan)) {
            waitForExclusion(ring, phaseNumber);
            return;
          }
          startGreen(ring, phase, now);
          ring.sequencePos = idx;
          return;
        }
      }
    }
    // The phase this ring's coordinated green just yielded for, when it sits behind that green in
    // the sequence. The wrap above is closed while another barrier calls, which under
    // coordination is always, so the yield served nothing: the coordinated green ended early and
    // the ring sat dark beside the other ring's green (issue #275). Wrap to that one phase only,
    // and only while the other ring is still working this barrier: once it is done, the barrier
    // can cross, and wrapping here would hold the next barrier's phases out for another service.
    // Re-serving every committed call this way looped the barrier's phases.
    RingRuntime otherRing = ring == ring1 ? ring2 : ring1;
    if (ring.yieldedFor != 0
        && ringWorkingBarrier(otherRing, ringNum == 1 ? 2 : 1, plan, called)) {
      int target = ring.yieldedFor;
      ring.yieldedFor = 0;
      for (int idx = 0; idx < seq.length; idx++) {
        TrafficSignalProgrammedPhase phase = plan.getPhase(seq[idx]);
        if (seq[idx] == target && phase != null && servable(phase)
            && phase.getBarrier() == currentBarrier && target < called.length && called[target]
            && target != ring1.activePhase && target != ring2.activePhase
            && !excludedBesideOtherRingsWait(ring, held, target, plan)) {
          if (excludedByOtherRing(ring, target, plan)) {
            ring.yieldedFor = target; // still owed: wait for it rather than drop it
            waitForExclusion(ring, target);
            return;
          }
          startGreen(ring, phase, now);
          ring.sequencePos = idx;
          return;
        }
      }
    }
    // Nothing more to serve on this barrier for this ring: it is parked at the barrier.
  }

  /**
   * Dual entry: if {@code idle} has no call but the {@code other} ring is serving a green phase on
   * the current barrier, serve {@code idle}'s first active dual-entry phase on that barrier so the
   * intersection isn't left with one direction dark. The entered companion is flagged
   * ({@link RingRuntime#dualEntry}) to ride with the other ring's barrier service: cross-barrier
   * demand — including a coordinated plan's always-called main-street phases — doesn't strip it
   * off early; it clears with its companion (see the dual-entry conflict override in
   * {@link #advanceRing}). A candidate that pending <em>within-barrier</em> demand conflicts with
   * is skipped (it would have to clear immediately — flicker), and a companion is never entered
   * off another companion's green (mutual riders would hold each other's green forever).
   */
  private void fillDualEntry(RingRuntime idle, RingRuntime other,
      TrafficSignalProgrammedPhasePlan plan, int idleRingNum, long now, boolean[] called) {
    if (idle.activePhase != 0 || other.activePhase == 0 || other.dualEntry
        || idle.exclusionWait || other.serviceSeq == idle.clearedAlongside) {
      return; // (last case: this ring already served and cleared beside that same green)
    }
    TrafficSignalProgrammedPhase otherPhase = plan.getPhase(other.activePhase);
    if (otherPhase == null || otherPhase.getBarrier() != currentBarrier
        || other.interval != VehInterval.GREEN) {
      return;
    }
    int[] seq = plan.getRingSequence(idleRingNum);
    for (int idx = 0; idx < seq.length; idx++) {
      TrafficSignalProgrammedPhase phase = plan.getPhase(seq[idx]);
      if (phase != null && servable(phase) && phase.getBarrier() == currentBarrier
          && phase.isDualEntry() && !withinBarrierConflict(phase, idleRingNum, plan, called)
          && !excludedByOtherRing(idle, seq[idx], plan)) {
        startGreen(idle, phase, now);
        idle.dualEntry = true;
        idle.sequencePos = idx;
        return;
      }
    }
  }

  private void startGreen(RingRuntime ring, TrafficSignalProgrammedPhase phase, long now) {
    if (phase.getPhaseNumber() >= 1 && phase.getPhaseNumber() < lockedCalls.length) {
      lockedCalls[phase.getPhaseNumber()] = false; // LOCK: service discharges the latched call
      windowAccepted[phase.getPhaseNumber()] = false; // service consumes the window acceptance
      committedCalls[phase.getPhaseNumber()] = false; // service discharges the commitment
      lastGreenStart[phase.getPhaseNumber()] = cycleTime;
      if (coordinated) {
        // A lead started early serves the window about to open, not the one before it: counted
        // against that, its window would open after it had run and accept its call again.
        servedWindow[phase.getPhaseNumber()] = windowInstance(phase.getPhaseNumber())
            + (tickPlan != null && (beforeLeadWindow(tickPlan, phase.getPhaseNumber(), 0L, false)
            || inDonatedTime(tickPlan, phase.getPhaseNumber())) ? 1L : 0L);
      }
    }
    ring.activePhase = phase.getPhaseNumber();
    ring.serviceSeq++;
    ring.interval = VehInterval.GREEN;
    ring.intervalStart = now;
    ring.greenStart = now;
    ring.lastActuation = now;
    ring.resting = false;
    // Begin a pedestrian service when called or recalled (on joining a coordinated cycle, only
    // one that still fits before the yield point; see coordinatedEntryWalkFits).
    boolean ped = pedServiceAtStart(phase) && coordinatedEntryWalkFits(phase);
    if (coordinatedEntry && coordPhase[phase.getPhaseNumber()]) {
      coordinatedEntryServed = true;
    }
    ring.pedServing = ped;
    ring.pedStart = now;
    long delay = startDelay(phase, ped);
    ring.queueJump = queueJumpFor(phase.getPhaseNumber()) > 0L;
    ring.delayActive = delay > 0L;
    ring.delayLength = delay;
    ring.delayStart = now;
    ring.walkHold = ped ? Math.max(phase.getWalk(), delay) : phase.getWalk();
    ring.raActive = redAmberTicks > 0L;
    ring.raStart = now;
    ring.gfActive = false;
    ring.raDefersWalk = delay <= 0L;
    // Volume-density / bike snapshots at green start.
    ring.queueAtStart = vehicleCount(phase);
    TrafficSignalSensorSummary startSummary = summaryForCircuit(phase.getCircuitIndex());
    ring.bikeCall = startSummary != null && startSummary.getProtectedTotal() > 0;
    ring.maxStart = -1L; // NEMA MAX: (re)starts timing at the first conflicting call, not at green
    ring.dualEntry = false; // normal service; fillDualEntry re-flags its own entries afterward
    ring.coordYieldFor = 0;
    ring.yieldedFor = 0;
    ring.barrierWaiting = false;
  }

  /**
   * Whether {@code ring} is still working the current barrier: serving a green phase on it, or —
   * mid-clearance or idle — about to serve another called phase on it, via the forward sequence
   * ({@link #peekNextWithinBarrier}) or the within-barrier wrap (which, mirroring
   * {@link #fillIdleRing}, applies only when every calling phase is on this barrier). A dual-entry
   * companion in the other ring keeps riding while this is true and clears when it turns false.
   */
  private boolean ringWorkingBarrier(RingRuntime ring, int ringNum,
      TrafficSignalProgrammedPhasePlan plan, boolean[] called) {
    if (ring.activePhase != 0) {
      TrafficSignalProgrammedPhase active = plan.getPhase(ring.activePhase);
      if (active == null || active.getBarrier() != currentBarrier) {
        return false;
      }
      if (ring.interval == VehInterval.GREEN && !ring.gfActive) {
        return true; // (a green already flashing out is ending, not working the barrier)
      }
    }
    if (peekNextWithinBarrier(ring, ringNum, plan, called) != 0) {
      return true;
    }
    if (nextBarrierWithDemand(plan, called) == currentBarrier) {
      int[] seq = plan.getRingSequence(ringNum);
      for (int idx = 0; idx < seq.length; idx++) {
        int phaseNumber = seq[idx];
        TrafficSignalProgrammedPhase phase = plan.getPhase(phaseNumber);
        if (phase != null && servable(phase) && phase.getBarrier() == currentBarrier
            && phaseNumber >= 1 && phaseNumber < called.length && called[phaseNumber]
            && phaseNumber != ring1.activePhase && phaseNumber != ring2.activePhase) {
          return true;
        }
      }
    }
    return false;
  }

  // endregion

  // region: Barrier / rest

  private boolean ringParked(RingRuntime ring, TrafficSignalProgrammedPhasePlan plan, int ringNum) {
    if (ring.activePhase != 0) {
      return false;
    }
    int[] seq = plan.getRingSequence(ringNum);
    for (int idx = ring.sequencePos + 1; idx < seq.length; idx++) {
      TrafficSignalProgrammedPhase phase = plan.getPhase(seq[idx]);
      if (phase != null && servable(phase) && phase.getBarrier() == currentBarrier) {
        return false; // still has an active slot to serve on this barrier ahead in the sequence
      }
    }
    return true;
  }

  /** Crosses the barrier when both rings are parked, or rests in green when there is no demand. */
  private void handleBarrier(TrafficSignalProgrammedPhasePlan plan, long now, boolean[] called) {
    if (!ringParked(ring1, plan, 1) || !ringParked(ring2, plan, 2)) {
      return; // a ring is still working this barrier
    }

    // Both rings parked. Rotate to the next barrier (fixed order, skipping empties) that has a
    // call; if nothing is called anywhere, rest in green on the coordinated phases.
    int target = nextBarrierWithDemand(plan, called);
    if (target < 0) {
      if (entryHoldRed) {
        // Holding red to join the cycle: look over the current barrier afresh each tick, so its
        // phases start as their windows open rather than being passed over as uncalled.
        ring1.sequencePos = -1;
        ring2.sequencePos = -1;
      } else {
        restInGreen(plan, now);
      }
      return;
    }

    // Cross to the selected barrier and restart both ring sequences on it. Leaving the barrier
    // the engine joined the coordinated cycle on ends the joining (coordinatedEntryWalkFits).
    if (coordinatedEntryServed) {
      coordinatedEntry = false;
    }
    currentBarrier = target;
    ring1.sequencePos = -1;
    ring2.sequencePos = -1;
    ring1.resting = false;
    ring2.resting = false;
    ring1.condServiceUsed = false; // new barrier visit: conditional service may re-serve again
    ring2.condServiceUsed = false;
    fillIdleRing(ring1, plan, 1, now, called);
    fillIdleRing(ring2, plan, 2, now, called);
  }

  /**
   * Serves the coordinated (or soft-recall, or first active) phase in each ring at green, resting
   * there: no force-off, and max-out only once a conflicting call registers (a coordinated phase
   * never maxes out). Both rings rest on the <em>same</em> barrier: ring 1's choice fixes the barrier and
   * ring 2 rests on its preferred phase of that barrier (or stays dark if it has none there) —
   * two rest phases on different barriers would be conflicting movements shown green together.
   */
  private void restInGreen(TrafficSignalProgrammedPhasePlan plan, long now) {
    int rest1 = restPhaseForRing(plan, 1, -1);
    int barrier = -1;
    if (rest1 != 0) {
      TrafficSignalProgrammedPhase p1 = plan.getPhase(rest1);
      barrier = p1 == null ? -1 : p1.getBarrier();
    }
    int rest2 = restPhaseForRing(plan, 2, barrier, rest1);
    restRing(ring1, plan, 1, rest1, now);
    restRing(ring2, plan, 2, rest2, now);
  }

  private void restRing(RingRuntime ring, TrafficSignalProgrammedPhasePlan plan, int ringNum,
      int restPhase, long now) {
    if (ring.activePhase != 0 || restPhase == 0) {
      return;
    }
    TrafficSignalProgrammedPhase phase = plan.getPhase(restPhase);
    if (phase == null) {
      return;
    }
    currentBarrier = phase.getBarrier();
    startGreen(ring, phase, now);
    ring.resting = true;
    // Rest in Walk: hold the WALK indication on this phase while resting. Otherwise keep the ped
    // service startGreen armed (a ped recall / button request still gets its walk on the rest
    // phase — overwriting it here silently dropped the recall) and don't-walk follows it.
    ring.pedServing = phase.isRestInWalk() || ring.pedServing;
    ring.delayActive = false; // a coordinated rest phase does not run a leading ped interval
    ring.queueJump = false;
    // Align the sequence position with the rest phase so the cycle resumes cleanly on demand.
    int[] seq = plan.getRingSequence(ringNum);
    for (int idx = 0; idx < seq.length; idx++) {
      if (seq[idx] == restPhase) {
        ring.sequencePos = idx;
        break;
      }
    }
  }

  /**
   * The phase ring {@code ringNum} should rest on: a coordinated phase, else a soft-recall phase,
   * else its first active phase — restricted to {@code barrier} unless that is {@code -1}.
   */
  private int restPhaseForRing(TrafficSignalProgrammedPhasePlan plan, int ringNum, int barrier) {
    return restPhaseForRing(plan, ringNum, barrier, 0);
  }

  /**
   * {@link #restPhaseForRing(TrafficSignalProgrammedPhasePlan, int, int)}, passing over any phase
   * excluded from timing beside {@code beside} (the other ring's rest phase, or 0).
   */
  private int restPhaseForRing(TrafficSignalProgrammedPhasePlan plan, int ringNum, int barrier,
      int beside) {
    int[] seq = plan.getRingSequence(ringNum);
    // Prefer a coordinated phase in this ring.
    for (int n : seq) {
      TrafficSignalProgrammedPhase phase = plan.getPhase(n);
      if (phase != null && servable(phase) && (barrier < 0 || phase.getBarrier() == barrier)
          && !plan.excludes(n, beside)
          && plan.getCoordination().isCoordinatedPhase(n)) {
        return n;
      }
    }
    // Then a Soft Recall phase: the configured place to rest when nothing else is calling.
    for (int n : seq) {
      TrafficSignalProgrammedPhase phase = plan.getPhase(n);
      if (phase != null && servable(phase) && (barrier < 0 || phase.getBarrier() == barrier)
          && !plan.excludes(n, beside)
          && recallOf(phase) == TrafficSignalRecallMode.SOFT) {
        return n;
      }
    }
    // Otherwise the first active phase in the ring.
    for (int n : seq) {
      TrafficSignalProgrammedPhase phase = plan.getPhase(n);
      if (phase != null && servable(phase) && (barrier < 0 || phase.getBarrier() == barrier)
          && !plan.excludes(n, beside)) {
        return n;
      }
    }
    return 0;
  }

  /**
   * Selects the next barrier to serve, rotating through the plan's barriers in fixed ascending
   * order starting just after {@link #currentBarrier} (wrapping around) and returning the first one
   * that has a phase calling for service. Barriers with no demand are skipped so an empty side
   * street never gets a green. Returns {@code -1} when no barrier has demand at all.
   */
  private int nextBarrierWithDemand(TrafficSignalProgrammedPhasePlan plan, boolean[] called) {
    int[] barriers = distinctBarriers(plan);
    if (barriers.length == 0) {
      return -1;
    }
    int cur = -1;
    for (int i = 0; i < barriers.length; i++) {
      if (barriers[i] == currentBarrier) {
        cur = i;
        break;
      }
    }
    for (int step = 1; step <= barriers.length; step++) {
      int barrier = barriers[((cur + step) % barriers.length + barriers.length) % barriers.length];
      if (barrierHasDemand(plan, barrier, called)) {
        return barrier;
      }
    }
    return -1;
  }

  /** The distinct barriers among active phases, in ascending (fixed rotation) order. */
  private int[] distinctBarriers(TrafficSignalProgrammedPhasePlan plan) {
    java.util.TreeSet<Integer> set = new java.util.TreeSet<>();
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      TrafficSignalProgrammedPhase phase = plan.getPhase(n);
      if (phase != null && servable(phase)) {
        set.add(phase.getBarrier());
      }
    }
    int[] out = new int[set.size()];
    int i = 0;
    for (int b : set) {
      out[i++] = b;
    }
    return out;
  }

  /** Whether any active phase on the given barrier is calling for service. */
  private boolean barrierHasDemand(TrafficSignalProgrammedPhasePlan plan, int barrier,
      boolean[] called) {
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      if (n < called.length && called[n]) {
        TrafficSignalProgrammedPhase phase = plan.getPhase(n);
        if (phase != null && servable(phase) && phase.getBarrier() == barrier) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * Makes this engine, which must not have ticked yet, come up on its rest phases -- the
   * coordinated phases, else the soft-recall ones, else each ring's first: the main street --
   * rather than on whichever phase of the first barrier happens to have a call. A controller
   * leaving flash starts here (MUTCD 4D.31: steady operation begins with the major street
   * green), where an ordinary cold start would hand a waiting left turn the first green.
   *
   * @see TrafficSignalStartupFlash
   * @since 2026.9
   */
  public void beginOnRestPhases() {
    startOnRestPhases = true;
  }

  /**
   * Whether this engine first clears whatever {@link #beginAfter} said was showing, and the tick
   * the clearance began on ({@code -1} until its first tick).
   */
  private boolean entryClearance = false;
  private long entryClearanceStart = -1L;

  /**
   * Makes this engine, which must not have ticked yet, take over from {@code shown}, the phase
   * the controller is displaying, instead of cold-starting over it: its first ticks show every
   * vehicle head red, the heads that were green or flashing yellow getting their yellow first
   * (the output clearance, timed by the plan's longest yellow), then hold all red for the plan's
   * longest red clearance, and only then start the rings. A plan rewritten on a running
   * controller (an NBT write such as {@code /blockdata}, or a whole-plan import) restarts the
   * engine this way, so a head is never taken from green or FYA straight to red and the new
   * program's first greens never come up beside the old program's. A chunk load takes the same
   * way when it cannot take up the saved stage ({@link #beginAdopting}): there is no saved stage
   * (a save from before it was kept), the plan cannot run it, the heads disagree with the
   * phase on display, or the adopted engine's first output would not reproduce the display.
   *
   * @param shown the phase the controller shows now; {@code null} cold-starts as before
   *
   * @since 2026.11
   */
  public void beginAfter(TrafficSignalPhase shown) {
    if (shown != null) {
      lastApplied = shown;
      tookOver = true;
      entryClearance = true;
      entryClearanceStart = -1L;
    }
  }

  /** The longest red clearance programmed on any phase of the plan (ticks), or the preempt one. */
  static long entryClearanceRed(TrafficSignalProgrammedPhasePlan plan) {
    long red = 0L;
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      TrafficSignalProgrammedPhase phase = plan.getPhase(n);
      if (phase != null) {
        red = Math.max(red, phase.getRedClear());
      }
    }
    return red > 0L ? red : PREEMPT_REDCLEAR_TICKS;
  }

  /** Whether the engine is still in the clearance {@link #beginAfter} starts it with. */
  public boolean isInEntryClearance() {
    return entryClearance;
  }

  /**
   * What the rings are serving, as of the last tick, for the controller to save with the phase
   * on display; or {@code null} when the display is not the rings' alone and could not be taken
   * up again from such a summary: before the first tick, during a changeover clearance
   * ({@link #beginAfter}), a preempt, a transit priority grant or queue jump, or while the output
   * stage is holding a head in a yellow the rings did not time. A chunk load with no summary
   * clears from the display instead of adopting it.
   *
   * @return the summary, or {@code null}
   *
   * @since 2026.12
   */
  public ServedState servedState() {
    if (adopting != null) {
      return adopting; // not ticked yet: what was handed in is still what is on display
    }
    if (!initialized || entryClearance || preemptStage != PreemptStage.NONE
        || !outputClearanceHolds.isEmpty()) {
      return null;
    }
    for (boolean granted : priorityGranted) {
      if (granted) {
        return null;
      }
    }
    int[] r1 = ringSummary(ring1, ring2, lastServed1);
    int[] r2 = ringSummary(ring2, ring1, lastServed2);
    if (r1 == null || r2 == null) {
      return null;
    }
    int committed = 0;
    int locked = 0;
    for (int n = 1; n < PHASE_SLOTS; n++) {
      committed |= committedCalls[n] ? 1 << n : 0;
      locked |= lockedCalls[n] ? 1 << n : 0;
    }
    return new ServedState(currentBarrier, r1, r2, committed, locked);
  }

  /** One ring's part of {@link #servedState()}, or {@code null} if it cannot be summarised. */
  private int[] ringSummary(RingRuntime ring, RingRuntime other, ServedMovement served) {
    int flags = (ring.resting ? ServedState.F_RESTING : 0)
        | (ring.dualEntry ? ServedState.F_DUAL_ENTRY : 0);
    if (ring.activePhase == 0) {
      if (served != null) {
        return null;
      }
      if (other.activePhase != 0 && ring.clearedAlongside == other.serviceSeq) {
        flags |= ServedState.F_CLEARED_ALONGSIDE;
      }
      return new int[] {0, ServedState.IDLE, PedInterval.NONE.ordinal(), flags,
          ring.sequencePos, 0};
    }
    if (served == null || served.phaseNumber != ring.activePhase) {
      return null; // the last description is not of this phase: nothing to go by
    }
    int stage;
    switch (ring.interval) {
      case GREEN:
        if (ring.delayActive) {
          if (ring.queueJump) {
            return null; // a queue jump is a bus's, and its grant is not kept
          }
          stage = ServedState.DELAY;
        } else if (ring.raActive) {
          stage = ServedState.RED_AMBER;
        } else if (ring.gfActive) {
          stage = ServedState.GREEN_FLASH;
        } else {
          stage = ServedState.GREEN;
        }
        break;
      case YELLOW:
        stage = ServedState.YELLOW;
        break;
      case RED:
      default:
        stage = ServedState.RED_CLEAR;
        break;
    }
    long greenElapsed = Math.max(0L, Math.min(Integer.MAX_VALUE, lastTickNow - ring.greenStart));
    return new int[] {ring.activePhase, stage, served.pedestrian.ordinal(), flags,
        ring.sequencePos, (int) greenElapsed};
  }

  /**
   * Makes this engine, which must not have ticked yet, take up {@code saved}, the stage the
   * controller's engine was serving when its chunk was saved, with {@code shown} the phase still
   * on display: the chunk load that dropped the old engine then changes nothing anyone can see.
   * Its first tick sets the rings to the saved stage and runs on from there, every interval timed
   * afresh from that tick, so nothing is ever cut short:
   *
   * <ul>
   *   <li>a green stays green with its minimum green and passage restarted (it may run long, which
   *       is legal), resting if it was resting; on a coordinated plan its green keeps the time it
   *       had already run, so its yield point and force-off stay where the cycle puts them;</li>
   *   <li>a flashing green flashes for its whole green flash time, then turns yellow;</li>
   *   <li>a yellow runs a whole yellow, then its red clearance, then on as normal;</li>
   *   <li>a red clearance runs a whole red clearance;</li>
   *   <li>a delayed green (leading walk) or a red+amber runs its whole length again;</li>
   *   <li>a walk starts its whole walk again, a flashing don't walk its whole clearance, and a
   *       don't walk stays don't walk: a walk never goes straight to don't walk;</li>
   *   <li>an idle ring stays idle, at the same place in its sequence.</li>
   * </ul>
   *
   * <p>The barrier, the sequence positions, the dual-entry and rest flags and the phase-next and
   * locked calls are taken up too. A summary this plan cannot run (a phase disabled, moved to
   * another ring or barrier, or excluded beside the other ring's) makes the first tick take over
   * from {@code shown} instead, as {@link #beginAfter} and {@link #beginOnRestPhases} do.</p>
   *
   * @param saved the saved stage
   * @param shown the phase on display, which the first tick's output is compared against
   *
   * @since 2026.12
   */
  public void beginAdopting(ServedState saved, TrafficSignalPhase shown) {
    if (saved == null || shown == null) {
      beginAfter(shown);
      beginOnRestPhases();
      return;
    }
    adopting = saved;
    lastApplied = shown;
  }

  /**
   * A new engine that takes over from {@code shown} through the changeover clearance and comes
   * up on the rest phases: {@link #beginAfter} then {@link #beginOnRestPhases}.
   *
   * @param shown the phase on display
   *
   * @return the engine, not yet ticked
   *
   * @since 2026.12
   */
  public static RingBarrierState takingOver(TrafficSignalPhase shown) {
    RingBarrierState engine = new RingBarrierState();
    engine.beginAfter(shown);
    engine.beginOnRestPhases();
    return engine;
  }

  /** Whether the first tick took up the stage handed to {@link #beginAdopting}. */
  public boolean wasAdopted() {
    return adopted;
  }

  /**
   * Whether an adopting engine's first output, {@code first} ({@code null}: unchanged), shows
   * every head what {@code shown} shows: the check the controller makes before keeping an
   * adopted engine. Vehicle heads are compared on what they display (red+amber, flashing green
   * and FYA apart from red, green and yellow), pedestrian heads as walk, flashing don't walk and
   * don't walk.
   *
   * @param shown the phase on display
   * @param first what the adopting engine's first tick returned
   *
   * @return whether nothing on the street would change
   *
   * @since 2026.12
   */
  public static boolean reproduces(TrafficSignalPhase shown, TrafficSignalPhase first) {
    if (first == null) {
      return true;
    }
    if (shown == null) {
      return false;
    }
    return shown.resolveVehicleSignalStates().equals(first.resolveVehicleSignalStates())
        && new java.util.HashSet<>(shown.getWalkSignals())
        .equals(new java.util.HashSet<>(first.getWalkSignals()))
        && new java.util.HashSet<>(shown.getFlashDontWalkSignals())
        .equals(new java.util.HashSet<>(first.getFlashDontWalkSignals()))
        && new java.util.HashSet<>(shown.getDontWalkSignals())
        .equals(new java.util.HashSet<>(first.getDontWalkSignals()));
  }

  /**
   * What stops {@code plan} running the saved stage, or {@code null}: each ring's phase must be
   * enabled, wired to a circuit, in that ring, on the saved barrier, in a stage its pedestrian
   * interval can go with, and not excluded beside the other ring's.
   */
  String findAdoptionProblem(TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits, ServedState saved) {
    if (plan == null || circuits == null || saved == null) {
      return "nothing to adopt";
    }
    boolean barrierUsed = false;
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      TrafficSignalProgrammedPhase p = plan.getPhase(n);
      barrierUsed |= p != null && p.isActive() && p.getBarrier() == saved.getBarrier();
    }
    if (!barrierUsed) {
      return "barrier " + saved.getBarrier() + " has no enabled phase";
    }
    for (int r = 1; r <= 2; r++) {
      int n = saved.getPhase(r);
      int stage = saved.getStage(r);
      PedInterval ped = saved.getPedestrian(r);
      int[] seq = plan.getRingSequence(r);
      int pos = saved.getSequencePos(r);
      if (pos < -1 || pos >= seq.length) {
        return "ring " + r + "'s sequence position " + pos + " is outside its sequence";
      }
      if (n == 0) {
        if (stage != ServedState.IDLE || ped != PedInterval.NONE) {
          return "ring " + r + " is idle with an interval";
        }
        continue;
      }
      if (n < 1 || n > TrafficSignalProgrammedPhasePlan.PHASE_COUNT) {
        return "ring " + r + " served phase " + n;
      }
      TrafficSignalProgrammedPhase p = plan.getPhase(n);
      if (p == null || !p.isActive() || p.getCircuitIndex() < 0
          || p.getCircuitIndex() >= circuits.getCircuitCount()) {
        return "phase " + n + " is not enabled on a circuit";
      }
      if (ringOf(plan, n) != r) {
        return "phase " + n + " is not in ring " + r;
      }
      if (p.getBarrier() != saved.getBarrier()) {
        return "phase " + n + " is not on barrier " + saved.getBarrier();
      }
      if (stage < ServedState.GREEN || stage > ServedState.RED_AMBER) {
        return "ring " + r + " has stage " + stage;
      }
      boolean vehicleGreenInterval = stage == ServedState.GREEN || stage == ServedState.DELAY
          || stage == ServedState.RED_AMBER;
      if (ped != PedInterval.NONE && !vehicleGreenInterval) {
        return "phase " + n + " shows a pedestrian interval outside its green";
      }
      if (stage == ServedState.DELAY && ped != PedInterval.WALK) {
        // A delayed green runs only with its walk (a queue jump, the other delay, is not kept).
        return "phase " + n + " has a delayed green without its walk";
      }
    }
    int n1 = saved.getPhase(1);
    int n2 = saved.getPhase(2);
    if (n1 != 0 && n2 != 0 && plan.excludes(n1, n2)) {
      return "phases " + n1 + " and " + n2 + " are excluded from timing together";
    }
    return null;
  }

  /** Sets the rings to {@code saved}; see {@link #beginAdopting}. */
  private void adopt(TrafficSignalProgrammedPhasePlan plan, ServedState saved, long now) {
    initialized = true;
    adopted = true;
    coordinatedEntry = false; // in step: the cycle is the world clock's, as before the unload
    currentBarrier = saved.getBarrier();
    for (int n = 1; n < PHASE_SLOTS; n++) {
      committedCalls[n] = (saved.committedMask & (1 << n)) != 0;
      lockedCalls[n] = (saved.lockedMask & (1 << n)) != 0;
    }
    adoptRing(ring1, plan, 1, saved, now);
    adoptRing(ring2, plan, 2, saved, now);
    if ((saved.getFlags(1) & ServedState.F_CLEARED_ALONGSIDE) != 0 && ring2.activePhase != 0) {
      ring1.clearedAlongside = ring2.serviceSeq;
    }
    if ((saved.getFlags(2) & ServedState.F_CLEARED_ALONGSIDE) != 0 && ring1.activePhase != 0) {
      ring2.clearedAlongside = ring1.serviceSeq;
    }
  }

  /** Sets one ring to its part of {@code saved}, every interval timed afresh from {@code now}. */
  private void adoptRing(RingRuntime ring, TrafficSignalProgrammedPhasePlan plan, int ringNum,
      ServedState saved, long now) {
    resetRing(ring);
    int n = saved.getPhase(ringNum);
    ring.sequencePos = saved.getSequencePos(ringNum);
    if (n == 0) {
      return;
    }
    TrafficSignalProgrammedPhase phase = plan.getPhase(n);
    // The green's own bookkeeping (served this window, its locked and committed calls
    // discharged), then the stage on top of it.
    startGreen(ring, phase, now);
    int flags = saved.getFlags(ringNum);
    int seqPos = saved.getSequencePos(ringNum);
    ring.sequencePos = seqPos;
    ring.resting = (flags & ServedState.F_RESTING) != 0;
    ring.dualEntry = (flags & ServedState.F_DUAL_ENTRY) != 0;
    ring.delayActive = false;
    ring.delayLength = 0L;
    ring.queueJump = false;
    ring.raActive = false;
    ring.raDefersWalk = false;
    ring.gfActive = false;
    int stage = saved.getStage(ringNum);
    PedInterval ped = saved.getPedestrian(ringNum);
    switch (stage) {
      case ServedState.GREEN_FLASH:
        ring.gfActive = true;
        ring.gfStart = now;
        break;
      case ServedState.YELLOW:
        ring.interval = VehInterval.YELLOW;
        break;
      case ServedState.RED_CLEAR:
        ring.interval = VehInterval.RED;
        break;
      case ServedState.DELAY:
        ring.delayActive = true;
        ring.delayStart = now;
        ring.delayLength = Math.max(1L, startDelay(phase, true));
        ring.raActive = redAmberTicks > 0L; // red+amber, if on, follows the delay
        ring.raStart = now;
        break;
      case ServedState.RED_AMBER:
        ring.raActive = true;
        ring.raStart = now;
        // No walk yet: it waits for the green, as it did.
        ring.raDefersWalk = ped == PedInterval.DONT_WALK || ped == PedInterval.NONE;
        break;
      case ServedState.GREEN:
      default:
        break;
    }
    if (coordinated && (stage == ServedState.GREEN || stage == ServedState.GREEN_FLASH)) {
      // The cycle did not stop for the unload: a coordinated plan's green keeps the time it has
      // run, so that its yield point and force-off are where the cycle puts them.
      ring.greenStart = now - saved.getGreenElapsed(ringNum);
      lastGreenStart[n] = cycleTime - saved.getGreenElapsed(ringNum);
    }
    ring.intervalStart = now;
    ring.lastActuation = now;
    ring.walkHold = ring.delayActive ? Math.max(phase.getWalk(), ring.delayLength)
        : phase.getWalk();
    switch (ped) {
      case WALK:
        ring.pedServing = true;
        ring.pedStart = now; // the whole walk again
        break;
      case FDW:
        ring.pedServing = true;
        ring.pedStart = now - ring.walkHold; // the whole clearance again
        break;
      case DONT_WALK:
        ring.pedServing = true;
        if (!(stage == ServedState.RED_AMBER && ring.raDefersWalk)) {
          ring.pedStart = now - ring.walkHold - phase.getPedClear(); // already cleared
        } else {
          ring.pedStart = now;
        }
        break;
      case NONE:
      default:
        ring.pedServing = false;
        ring.pedStart = now;
        break;
    }
  }

  private int firstBarrier(TrafficSignalProgrammedPhasePlan plan) {
    int[] seq = plan.getRingSequence(1);
    for (int n : seq) {
      TrafficSignalProgrammedPhase phase = plan.getPhase(n);
      if (phase != null && servable(phase)) {
        return phase.getBarrier();
      }
    }
    return 0;
  }

  // endregion

  // region: Pattern omits

  /** Whether the running pattern omits phase {@code n} right now. */
  private boolean omitted(int n) {
    return n >= 1 && n < PHASE_SLOTS && (omittedPhases & (1 << n)) != 0;
  }

  /**
   * Whether a phase can be called and served now: enabled, assigned a circuit, and not omitted
   * by the running pattern. Every place the rings decide what to serve asks this rather than
   * {@link TrafficSignalProgrammedPhase#isActive()}, so an omitted phase is to them a disabled
   * one. What is <em>shown</em> still goes by {@code isActive()}: an omitted phase's heads are
   * red, not dark, and a preempt that names an omitted phase still serves it.
   */
  private boolean servable(TrafficSignalProgrammedPhase p) {
    return p != null && p.isActive() && !omitted(p.getPhaseNumber());
  }

  /**
   * What is wrong with a pattern's omits, or {@code null}: a pattern that omits every phase the
   * plan enables shows red all the time it runs, and one that omits a phase it also names as
   * coordinated has nothing to rest on. Advisories, logged once each time the pattern is taken
   * up: the plan still runs, and the first of them is a legitimate way to close a junction.
   *
   * @param plan the plan
   * @param slot the pattern's slot index
   *
   * @return the advisory text, or {@code null} when there is nothing to say
   */
  static String findOmitAdvisory(TrafficSignalProgrammedPhasePlan plan, int slot) {
    TrafficSignalCoordinationPlan co = plan.getCoordination(slot);
    if (co.getOmittedPhaseMask() == 0) {
      return null;
    }
    boolean anyServed = false;
    for (TrafficSignalProgrammedPhase p : plan.getPhases()) {
      if (!p.isActive()) {
        continue;
      }
      int n = p.getPhaseNumber();
      if (!co.isPhaseOmitted(n)) {
        anyServed = true;
      } else if (co.isCoordinated() && co.isCoordinatedPhase(n)) {
        return "pattern " + (slot + 1) + " omits phase " + n + ", which it also names as a "
            + "coordinated phase; the pattern runs without it as a coordinated phase.";
      }
    }
    return anyServed ? null : "pattern " + (slot + 1) + " omits every enabled phase; the "
        + "junction shows red while it runs.";
  }

  /** Whether the running pattern has programmed overlap {@code index} turned off right now. */
  private boolean overlapOffNow(int index) {
    return index >= 0 && index < overlapOff.length && overlapOff[index];
  }

  /**
   * Whether the running pattern omits a phase right now.
   *
   * @param phaseNumber the phase number, 1-8
   *
   * @return whether the phase is omitted
   */
  public boolean isPhaseOmitted(int phaseNumber) {
    return omitted(phaseNumber);
  }

  /**
   * Whether the running pattern has a programmed overlap turned off right now.
   *
   * @param index the overlap's index in the plan
   *
   * @return whether the overlap is off
   */
  public boolean isOverlapOff(int index) {
    return overlapOffNow(index);
  }

  /**
   * Brings the omits in force into line with the running pattern's.
   *
   * <p>Taking something away is immediate. A phase the pattern omits stops being called at once;
   * if it is green it is ended as a conflicting call would end it, after its minimum green and
   * its pedestrian clearance (see the omit terms in {@link #advanceRing}), and clears through
   * its own yellow and red. An overlap the pattern turns off stops at once too, and the output
   * clearance gives its heads their yellow if they were green.</p>
   *
   * <p>Giving something back waits until what was taken away has cleared: no ring is still
   * serving an omitted phase, and an overlap just turned off has had the plan's longest yellow
   * and red. The two patterns were each written to be safe on their own, and say nothing about
   * a phase of one running beside an overlap of the other, which is exactly what a change would
   * otherwise show for a few seconds: a bus phase still green as the right turn overlap it
   * replaces comes on across it. An overlap given back while one of its phases is already in
   * yellow stays red for that yellow, and comes on with the phase's next green.</p>
   *
   * <p>A cold start (the first tick, a reload, a rewritten plan) has nothing showing and takes
   * the pattern's omits as they are.</p>
   */
  private void updatePatternOmits(TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalCoordinationPlan co, int slot, long now) {
    int wantPhases = co.getOmittedPhaseMask();
    if (omitAdvisedSlot != slot) {
      omitAdvisedSlot = slot;
      String advisory = findOmitAdvisory(plan, slot);
      if (advisory != null) {
        LOGGER.error("Traffic signal controller pattern advisory: " + advisory);
      }
    }
    List<TrafficSignalProgrammedOverlap> ovs = plan.getVehicleOverlaps();
    boolean[] wantOff = new boolean[ovs.size()];
    for (int i = 0; i < wantOff.length; i++) {
      TrafficSignalProgrammedOverlap ov = ovs.get(i);
      wantOff[i] = ov.isActive() && !ov.runsInPattern(slot);
    }
    if (!omitsResolved || overlapOff.length != wantOff.length) {
      omittedPhases = wantPhases;
      overlapOff = wantOff;
      overlapReturning = new boolean[wantOff.length];
      omitsResolved = true;
      omitSettleUntil = 0L;
      return;
    }
    boolean release = (omittedPhases & ~wantPhases) != 0;
    omittedPhases |= wantPhases;
    for (int i = 0; i < wantOff.length; i++) {
      if (wantOff[i] && !overlapOff[i]) {
        overlapOff[i] = true;
        omitSettleUntil = now + outputClearanceYellow(plan) + entryClearanceRed(plan);
      } else if (!wantOff[i] && overlapOff[i]) {
        release = true;
      }
    }
    if (release && now >= omitSettleUntil
        && !omitted(ring1.activePhase) && !omitted(ring2.activePhase)) {
      for (int i = 0; i < wantOff.length; i++) {
        overlapReturning[i] = overlapOff[i] && !wantOff[i];
      }
      omittedPhases = wantPhases;
      overlapOff = wantOff;
    }
  }

  // endregion

  /**
   * A phase's recall now: the running pattern's for it, where the pattern says, else the
   * phase's own.
   */
  private TrafficSignalRecallMode recallOf(TrafficSignalProgrammedPhase phase) {
    TrafficSignalRecallMode pattern = runningPattern == null ? null
        : runningPattern.getRecallOverride(phase.getPhaseNumber());
    return pattern != null ? pattern : phase.getRecallMode();
  }

  /** Whether the running pattern selects MAX 2 for a phase. */
  private boolean patternMax2(int phaseNumber) {
    return runningPattern != null && runningPattern.isMax2Phase(phaseNumber);
  }

  // region: Coordination

  /**
   * Computes, for this tick, the local cycle position and each phase's permissive window from the
   * plan's {@link TrafficSignalCoordinationPlan}. In FREE mode this clears the state and returns
   * immediately, so coordination adds nothing to free/actuated operation.
   */
  private void computeCoordination(TrafficSignalProgrammedPhasePlan plan, long now,
      World world) {
    // The wanted pattern: a linked switch's, a manual hold or the clock's. Whoever chose it, it
    // is taken up the same way, at a cycle boundary.
    int scheduled = plan.getWantedCoordinationSlot(world, patternSwitchOn);
    if (activeCoordinationSlot < 0) {
      // Cold start (first tick, or the first after a reload): take whatever is wanted now.
      activeCoordinationSlot = scheduled;
    }
    TrafficSignalCoordinationPlan co = plan.getCoordination(activeCoordinationSlot);
    runningPattern = co;
    coordinated = co.isCoordinated();
    // The omits come from the same pattern as everything below, and before any of it: the
    // windows are laid out over the phases this pattern serves.
    updatePatternOmits(plan, co, activeCoordinationSlot, now);
    // Read before the coordinated phases are cleared below: it asks about last tick's.
    boolean atBoundary = plan.isPatternChangeAtBarrier() && scheduled != activeCoordinationSlot
        && atPatternBoundary(ring1) && atPatternBoundary(ring2);
    for (int i = 0; i < PHASE_SLOTS; i++) {
      windowStart[i] = 0L;
      windowEnd[i] = 0L;
      coordPhase[i] = false;
    }
    if (!coordinated) {
      cycleTicks = 1L;
      activeCoordinationSlot =
          nextCoordinationSlot(activeCoordinationSlot, scheduled, false, 0L, -1L);
      previousLocalCycle = -1L;
      return;
    }
    long cycle = Math.max(1L, co.getCycleLength());
    cycleTicks = cycle;
    localCycle = ((now - co.getOffset()) % cycle + cycle) % cycle;
    cycleTime = now - co.getOffset();

    activeCoordinationSlot = nextCoordinationSlot(activeCoordinationSlot, scheduled, true,
        localCycle, previousLocalCycle, atBoundary);
    previousLocalCycle = localCycle;

    // Windows are laid out barrier by barrier, not ring by ring. The rings cross a barrier
    // together, so a barrier is one slice of the cycle that both rings share: its length is the
    // longer of the two rings' split totals on it, and a ring with no phase on a barrier simply
    // waits at it. Tiling each ring's phases over the whole cycle on its own broke exactly that
    // case — a T intersection whose ring 2 has only phase 6 got a phase-6 window spanning the
    // entire cycle, across the side street's time, whatever split was typed for it.
    BarrierSplits bs = barrierSplits(plan, co, cycle);
    long total = 0L;
    for (int b = 0; b < bs.order.length; b++) {
      total += Math.max(bs.total[0][b], bs.total[1][b]);
    }
    long barrierStart = 0L;
    for (int b = 0; b < bs.order.length && total > 0L; b++) {
      // Barriers are normalised to tile the cycle; the last absorbs rounding.
      long len = b == bs.order.length - 1 ? cycle - barrierStart
          : Math.max(bs.total[0][b], bs.total[1][b]) * cycle / total;
      for (int ring = 1; ring <= 2; ring++) {
        List<Integer> onBarrier = activeOnBarrier(plan, ring, bs.order[b]);
        long ringTotal = bs.total[ring - 1][b];
        long cum = barrierStart;
        for (int i = 0; i < onBarrier.size(); i++) {
          int n = onBarrier.get(i);
          // A ring shorter than the barrier has its phases stretched in proportion to fill it.
          long w = ringTotal > 0L ? splitOrShare(plan, co, ring, n, cycle) * len / ringTotal
              : len / onBarrier.size();
          windowStart[n] = cum;
          cum += w;
          // Last phase on the barrier absorbs rounding so the ring meets the barrier exactly.
          windowEnd[n] = (i == onBarrier.size() - 1) ? barrierStart + len : cum;
        }
      }
      // A phase whose window the other ring's excluding phase holds gets the wait and then its
      // own time, taken from its ring's coordinated phase (issue #361; see spaceExcludedWindows).
      // Its own time is its split as the cycle is normalised, not as its ring was stretched: a
      // ring that budgets the wait in its splits is shorter on paper by exactly that wait.
      long barrierSplit = Math.max(bs.total[0][b], bs.total[1][b]);
      long[] own = new long[PHASE_SLOTS];
      for (int ring = 1; ring <= 2; ring++) {
        for (int n : activeOnBarrier(plan, ring, bs.order[b])) {
          own[n] = barrierSplit > 0L
              ? splitOrShare(plan, co, ring, n, cycle) * len / barrierSplit : 0L;
        }
      }
      spaceExcludedWindows(plan, co, activeOnBarrier(plan, 1, bs.order[b]),
          activeOnBarrier(plan, 2, bs.order[b]), windowStart, windowEnd, own, true);
      barrierStart += len;
    }
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      // An omitted phase is not coordinated either: nothing rests on it or yields for it.
      coordPhase[n] = co.isCoordinatedPhase(n) && !omitted(n);
    }
  }

  /**
   * Works out whether a transit call is being honoured this tick.
   *
   * <p>A grant lasts as long as the call does, and spends an extension budget that does not
   * refill until the call drops — so a bus sitting in a detection zone cannot hold a green
   * indefinitely. The rate limit is counted in whole cycles, which is the only unit that means
   * anything to a coordinated corridor.</p>
   */
  private void computePriority(TrafficSignalProgrammedPhasePlan plan, long now) {
    java.util.Arrays.fill(queueJumpTicksByPhase, 0L);
    List<TrafficSignalPriorityPlan> plans = plan.getPriorities();
    for (int i = 0; i < priorityGranted.length; i++) {
      computePriority(i, i < plans.size() ? plans.get(i) : null, plan, now);
    }
  }

  /** {@link #computePriority(TrafficSignalProgrammedPhasePlan, long)} for one plan. */
  private void computePriority(int i, TrafficSignalPriorityPlan priority,
      TrafficSignalProgrammedPhasePlan plan, long now) {
    // Nor for a transit phase the running pattern omits: no call on it, no early return taken
    // from the phases around it, no queue jump.
    if (priority == null || !priority.isRunnable() || omitted(priority.getTransitPhase())) {
      priorityGranted[i] = false;
      priorityCallWasActive[i] = false;
      return;
    }
    boolean call;
    if (priority.isTriggerOnDetectors()) {
      TrafficSignalSensorSummary summary = summaryForCircuit(priority.getTriggerCircuitIndex());
      call = summary != null && summary.getTransitDetectorCalls() > 0;
    } else {
      call = zoneCount(priority.getTriggerCircuitIndex(), priority.getTriggerMovement()) > 0;
    }
    long cycle = coordinated && cycleTicks > 1L ? now / cycleTicks : -1L;

    if (!call) {
      // The call dropping is what ends a grant and refills the budget: without that a route
      // with continuous demand would be granted priority forever on one call.
      priorityGranted[i] = false;
      priorityCallWasActive[i] = false;
      return;
    }
    if (!priorityCallWasActive[i]) {
      // A fresh call. Grant it only if the rate limit allows, and start a new budget.
      priorityCallWasActive[i] = true;
      if (priority.mayGrant(cycle, priorityLastGrantCycle[i])) {
        priorityGranted[i] = true;
        priorityExtensionLeft[i] = priority.getMaxExtension();
        priorityExtensionUsed[i] = 0L;
        priorityLastGrantCycle[i] = cycle;
      } else {
        priorityGranted[i] = false;
      }
    }
    int transit = priority.getTransitPhase();
    // Only green held past the normal maximum spends the budget, and only once that green is
    // over: the ceiling must not come down while the green it applies to is still running.
    if (priorityExtensionUsed[i] > 0L && !isShowingGreen(ring1, transit)
        && !isShowingGreen(ring2, transit)) {
      priorityExtensionLeft[i] = Math.max(0L, priorityExtensionLeft[i] - priorityExtensionUsed[i]);
      priorityExtensionUsed[i] = 0L;
    }
    if (priorityGranted[i] && priority.getQueueJump() > 0L
        && hasQueueJumpHeads(plan.getPhase(transit))) {
      // Only a phase that starts its green while this holds runs the jump (startGreen): a bus
      // arriving on a green already running has nothing to jump.
      queueJumpTicksByPhase[transit] =
          Math.max(queueJumpTicksByPhase[transit], priority.getQueueJump());
    }
  }

  /** Whether {@code ring} is serving {@code phaseNumber} in its green interval. */
  private static boolean isShowingGreen(RingRuntime ring, int phaseNumber) {
    return ring.activePhase == phaseNumber && ring.interval == VehInterval.GREEN;
  }

  /**
   * Notes how far past its normal maximum the running green of {@code phaseNum} is, for every
   * granted plan that extends it.
   */
  private void recordPriorityExtension(TrafficSignalProgrammedPhasePlan plan, int phaseNum,
      long pastMaximum) {
    if (pastMaximum <= 0L) {
      return;
    }
    List<TrafficSignalPriorityPlan> plans = plan.getPriorities();
    for (int i = 0; i < plans.size() && i < priorityGranted.length; i++) {
      if (priorityGranted[i] && plans.get(i).getTransitPhase() == phaseNum) {
        priorityExtensionUsed[i] = Math.max(priorityExtensionUsed[i], pastMaximum);
      }
    }
  }

  /** How long a granted transit call queue jumps {@code phaseNumber} this tick, or 0. */
  private long queueJumpFor(int phaseNumber) {
    return phaseNumber >= 1 && phaseNumber < queueJumpTicksByPhase.length
        ? queueJumpTicksByPhase[phaseNumber] : 0L;
  }

  /**
   * Whether a transit priority call is on {@code phase}: a bus is calling it, granted or not.
   *
   * <p>The call is a vehicle call on the transit phase as well as a request for priority, as a
   * real detector's is: the bus is a vehicle waiting there whether or not a sensor counts it, and
   * while it is in view it holds the green as an actuation would. A rate-limited call still gets
   * this; only the extension, early return and queue jump wait for a grant.</p>
   */
  private boolean transitCall(TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalProgrammedPhase phase) {
    List<TrafficSignalPriorityPlan> plans = plan.getPriorities();
    for (int i = 0; i < plans.size() && i < priorityCallWasActive.length; i++) {
      if (priorityCallWasActive[i] && phase.getPhaseNumber() == plans.get(i).getTransitPhase()) {
        return true;
      }
    }
    return false;
  }

  /** Whether the circuit {@code phase} drives has queue jump heads to light. Without them a
   * jump would only hold the general heads red with nothing shown to the bus. */
  private boolean hasQueueJumpHeads(TrafficSignalProgrammedPhase phase) {
    if (phase == null || tickCircuits == null) {
      return false;
    }
    int ci = phase.getCircuitIndex();
    return ci >= 0 && ci < tickCircuits.getCircuitCount()
        && !tickCircuits.getCircuit(ci).getQueueJumpSignals().isEmpty();
  }

  /**
   * Applies a granted priority to one phase's maximum green.
   *
   * <p>Only the maximum moves. The engine will not terminate a phase before its minimum green
   * and its pedestrian clearance are done whatever this returns, so priority can lengthen a
   * green or bring one forward but can never cut one short of what is safe.</p>
   */
  private long applyPriorityToMaxGreen(TrafficSignalProgrammedPhasePlan plan, int phaseNum,
      TrafficSignalProgrammedPhase phase, int ringNum, long effMaxGreen, long effMinGreen) {
    // With several grants at once a phase that one of them is extending stays extended; only a
    // phase no grant is extending is shortened, by the most any grant it conflicts with allows.
    List<TrafficSignalPriorityPlan> plans = plan.getPriorities();
    long extended = -1L;
    long returned = -1L;
    for (int i = 0; i < plans.size() && i < priorityGranted.length; i++) {
      if (!priorityGranted[i]) {
        continue;
      }
      TrafficSignalPriorityPlan priority = plans.get(i);
      int transit = priority.getTransitPhase();
      if (phaseNum == transit) {
        extended = Math.max(extended, priority.adjustMaxGreen(effMaxGreen, effMinGreen, true,
            false, priorityExtensionLeft[i]));
      } else if (conflicts(phase, ringNum, plan, transit)) {
        long r = priority.adjustMaxGreen(effMaxGreen, effMinGreen, false, true,
            priorityExtensionLeft[i]);
        returned = returned < 0L ? r : Math.min(returned, r);
      }
    }
    if (extended >= 0L) {
      return extended;
    }
    return returned >= 0L ? returned : effMaxGreen;
  }


  /**
   * Tells the engine whether a pattern select switch linked to the controller is on. The engine
   * has no world of its own to look for one in, so the controller says, before each tick.
   *
   * @param patternSwitchOn whether a linked switch is on
   */
  public void setPatternSwitchOn(boolean patternSwitchOn) {
    this.patternSwitchOn = patternSwitchOn;
  }

  /**
   * The coordination pattern running now, which trails the wanted one until the cycle rolls over.
   *
   * @return the slot index, or negative before the first tick
   */
  public int getActiveCoordinationSlot() {
    return activeCoordinationSlot;
  }

  /**
   * Decides which coordination pattern runs next.
   *
   * <p>The rule this encodes is the whole of time-of-day patterning as far as the engine is
   * concerned, which is why it is a function rather than a few lines inline: a pattern may only
   * be adopted at a cycle boundary. A pattern with a different cycle length or offset taken up
   * mid-cycle would move every force-off point out from under the phases already timing against
   * them, and the phases would clear late or early for the rest of that cycle.</p>
   *
   * <p>Two cases skip the wait, both because there is nothing to wait for. A cold start has no
   * pattern yet, and a free pattern has no cycle.</p>
   *
   * @param activeSlot         the pattern running now, or negative if none has been chosen yet
   * @param scheduledSlot      the pattern wanted (the clock's, a manual hold or a switch's)
   * @param coordinated        whether the running pattern is coordinated at all
   * @param localCycle         this tick's position in the background cycle
   * @param previousLocalCycle last tick's position, or negative if there was none
   * @param atBoundary         the plan asks for the change at the next barrier
   *                           ({@code isPatternChangeAtBarrier}), a change is wanted and both
   *                           rings are at one. That trades the rule above for promptness: the
   *                           phases after the change time against the new pattern from wherever
   *                           its cycle is, so the first cycle is uneven. Clearances are not
   *                           affected, and a long cycle no longer delays a change by hours.
   *
   * @return the pattern to run from now on
   */
  static int nextCoordinationSlot(int activeSlot, int scheduledSlot, boolean coordinated,
      long localCycle, long previousLocalCycle, boolean atBoundary) {
    return atBoundary ? scheduledSlot
        : nextCoordinationSlot(activeSlot, scheduledSlot, coordinated, localCycle,
            previousLocalCycle);
  }

  /**
   * Whether a ring is somewhere a new pattern may be taken up without cutting across a green
   * that is timing against the old one: idle, clearing (yellow or red, which is where a ring
   * crosses a barrier), resting, or green on a coordinated phase. The last matters most on a
   * quiet junction, which sits on its coordinated phases all cycle and would otherwise never
   * reach a boundary: a coordinated green has only its yield point to move, and if the new
   * pattern omits it the omit ends it in the ordinary way.
   */
  private boolean atPatternBoundary(RingRuntime ring) {
    return ring.activePhase == 0 || ring.interval != VehInterval.GREEN || ring.resting
        || coordPhase[ring.activePhase];
  }

  /**
   * {@link #nextCoordinationSlot(int, int, boolean, long, long, boolean)} for a controller that
   * changes pattern at the cycle boundary only, which is the default.
   */
  static int nextCoordinationSlot(int activeSlot, int scheduledSlot, boolean coordinated,
      long localCycle, long previousLocalCycle) {
    if (activeSlot < 0 || !coordinated) {
      return scheduledSlot;
    }
    boolean rolledOver = previousLocalCycle >= 0L && localCycle < previousLocalCycle;
    return rolledOver ? scheduledSlot : activeSlot;
  }

  /**
   * Reports the coordination advisories — an over-subscribed split ({@link #findSplitShortfall})
   * and barrier split totals that differ between the rings ({@link #findBarrierMisalignment}) —
   * once per engine instance (so once per load, not once per tick).
   */
  private void reportCoordinationAdvisoriesOnce(TrafficSignalProgrammedPhasePlan plan) {
    if (!coordinated || coordinationAdvisoriesReported) {
      return;
    }
    coordinationAdvisoriesReported = true;
    for (String advisory : new String[] {findSplitShortfall(plan), findBarrierMisalignment(plan)}) {
      if (advisory != null) {
        LOGGER.error("Traffic signal controller coordination advisory: " + advisory);
      }
    }
  }

  /** Each ring's split total on each barrier, with the barriers in the order the rings cross them. */
  static final class BarrierSplits {
    /** Barrier numbers in crossing order, starting at the barrier ring 1's sequence opens on. */
    final int[] order;
    /** {@code total[ring - 1][i]}: that ring's split total on {@code order[i]}, in ticks. */
    final long[][] total;

    BarrierSplits(int[] order) {
      this.order = order;
      this.total = new long[2][order.length];
    }
  }

  /**
   * Adds up each ring's splits per barrier for a coordination pattern. The barrier order matches
   * {@link #handleBarrier}'s rotation (ascending, starting at {@link #firstBarrier}), so the
   * windows built from it run in the order the rings actually cross.
   */
  BarrierSplits barrierSplits(TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalCoordinationPlan co, long cycle) {
    int[] ascending = distinctBarriers(plan);
    int first = firstBarrier(plan);
    int start = 0;
    for (int i = 0; i < ascending.length; i++) {
      if (ascending[i] == first) {
        start = i;
        break;
      }
    }
    int[] order = new int[ascending.length];
    for (int i = 0; i < ascending.length; i++) {
      order[i] = ascending[(start + i) % ascending.length];
    }
    BarrierSplits bs = new BarrierSplits(order);
    for (int ring = 1; ring <= 2; ring++) {
      for (int b = 0; b < order.length; b++) {
        for (int n : activeOnBarrier(plan, ring, order[b])) {
          bs.total[ring - 1][b] += splitOrShare(plan, co, ring, n, cycle);
        }
      }
    }
    return bs;
  }

  /** The active phases of a ring's sequence that sit on {@code barrier}, in sequence order. */
  private List<Integer> activeOnBarrier(TrafficSignalProgrammedPhasePlan plan, int ring,
      int barrier) {
    List<Integer> out = new ArrayList<>();
    for (int n : plan.getRingSequence(ring)) {
      TrafficSignalProgrammedPhase p = plan.getPhase(n);
      if (p != null && servable(p) && p.getBarrier() == barrier) {
        out.add(n);
      }
    }
    return out;
  }

  /**
   * A phase's split as configured, or — for a split of 0 — an even share of the cycle among the
   * active phases of its ring. Never below one tick, so every active phase keeps a window.
   */
  private long splitOrShare(TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalCoordinationPlan co, int ring, int phaseNumber, long cycle) {
    long s = co.getSplit(phaseNumber);
    if (s > 0L) {
      return s;
    }
    int active = 0;
    for (int n : plan.getRingSequence(ring)) {
      TrafficSignalProgrammedPhase p = plan.getPhase(n);
      if (p != null && servable(p)) {
        active++;
      }
    }
    return Math.max(1L, cycle / Math.max(1, active));
  }

  /**
   * Lays out room for a phase exclusion inside one barrier (issue #361). Windows tile each ring
   * on its own, so a phase excluded beside the other ring's phase can be given a window that the
   * other phase holds: ring 1 [1, 2] and ring 2 [5, 6] with 1 excluding 5 put 5's window at the
   * barrier start, beside 1. The ring does wait for 5 there ({@link RingRuntime#exclusionWait}),
   * but by the time 1 had cleared, 5's permissive period ({@link #startableIn}) had closed, so the
   * ring went on to 6 and 5 was never served under coordination, while FREE served it right
   * after 1 every cycle.
   *
   * <p>So the waiting phase's window is extended to hold the wait and then its own time: it keeps
   * its start (the ring sits at that slot for the whole wait, which is what keeps acceptance, the
   * coordinated yield for an opening window and the hold of issue #359 working) and ends no
   * earlier than the excluding phase's window end plus its own split ({@code own}). The phase that
   * comes up first keeps its window: the earlier window, or ring 1's on a tie, as the engine fills
   * ring 1 first. The time comes out of the ring's coordinated phase after it (else its last
   * phase), whose window starts that much later, never out of the barrier: the barrier keeps its
   * typed length, so every other phase's window and every yield point stay where they were. A
   * plan whose ring budgets the wait (the excluded phase's ring totals the excluding phase's split
   * plus its own) gives the coordinated phase exactly its split. Windows of excluded phases that
   * do not overlap, such as a lead-lag order, are left alone, as is every plan with no exclusion.
   *
   * @param fixedEnd {@code true} for the cycle's windows (the barrier end is fixed, so the time
   *     comes out of the coordinated phase); {@code false} to let the ring run long instead, which
   *     is how {@link #findBarrierMisalignment} measures a ring's total with its waits
   */
  private static void spaceExcludedWindows(TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalCoordinationPlan co, List<Integer> ring1Phases, List<Integer> ring2Phases,
      long[] start, long[] end, long[] own, boolean fixedEnd) {
    for (int ring = 1; ring <= 2; ring++) {
      List<Integer> phases = ring == 1 ? ring1Phases : ring2Phases;
      List<Integer> others = ring == 1 ? ring2Phases : ring1Phases;
      for (int i = 0; i < phases.size(); i++) {
        int n = phases.get(i);
        long need = end[n];
        for (int m : others) {
          boolean overlaps = start[m] < end[n] && start[n] < end[m];
          boolean otherFirst = start[m] < start[n] || (start[m] == start[n] && ring == 2);
          if (overlaps && otherFirst && plan.excludes(n, m)) {
            need = Math.max(need, end[m] + own[n]);
          }
        }
        long delta = need - end[n];
        if (delta <= 0L || (fixedEnd && i == phases.size() - 1)) {
          continue; // room enough already, or nothing after it to take the time from
        }
        int absorber = phases.size() - 1;
        if (fixedEnd) {
          for (int j = i + 1; j < phases.size(); j++) {
            if (co.isCoordinatedPhase(phases.get(j))) {
              absorber = j;
              break;
            }
          }
          int a = phases.get(absorber);
          delta = Math.min(delta, end[a] - start[a] - 1L); // the absorber keeps a window
          if (delta <= 0L) {
            continue;
          }
        }
        end[n] += delta;
        for (int j = i + 1; j < phases.size(); j++) {
          int p = phases.get(j);
          if (!fixedEnd || j < absorber) {
            start[p] += delta;
            end[p] += delta;
          } else if (j == absorber) {
            start[p] += delta; // its window ends where it did: it gives the time
          }
        }
      }
    }
  }

  /**
   * Non-fatal check that the two rings' splits meet at every barrier. The rings cross a barrier
   * together, so the engine gives each barrier the <em>longer</em> ring's total and stretches the
   * shorter ring's phases to fill it: the cycle still holds, but the shorter ring's phases run
   * longer than typed, and the whole cycle is rescaled if the barriers then overrun it. A real
   * controller refuses such a plan; this is an advisory for the same reason
   * {@link #findSplitShortfall} is. Barriers that only one ring has phases on are not compared —
   * that ring alone sets the barrier's length and the other waits at it (a T intersection).
   *
   * @return a description of the first mismatched barrier, or {@code null} if every barrier's
   *     totals agree
   */
  String findBarrierMisalignment(TrafficSignalProgrammedPhasePlan plan) {
    TrafficSignalCoordinationPlan co = plan.getCoordination(Math.max(0, activeCoordinationSlot));
    long cycle = Math.max(1L, co.getCycleLength());
    BarrierSplits bs = barrierSplits(plan, co, cycle);
    for (int b = 0; b < bs.order.length; b++) {
      List<Integer> r1 = activeOnBarrier(plan, 1, bs.order[b]);
      List<Integer> r2 = activeOnBarrier(plan, 2, bs.order[b]);
      if (r1.isEmpty() || r2.isEmpty()) {
        continue;
      }
      // Each ring's total counts the time it waits for an excluded phase (issue #361): ring 2
      // [5, 6] beside ring 1 [1, 2] with 1 excluding 5 meets the barrier when 5 + 6 = 2, not
      // 1 + 2. Laid out from the typed splits, letting a ring run long instead of squeezing it.
      long[] start = new long[PHASE_SLOTS];
      long[] end = new long[PHASE_SLOTS];
      long[] own = new long[PHASE_SLOTS];
      for (int ring = 1; ring <= 2; ring++) {
        long cum = 0L;
        for (int n : ring == 1 ? r1 : r2) {
          own[n] = splitOrShare(plan, co, ring, n, cycle);
          start[n] = cum;
          cum += own[n];
          end[n] = cum;
        }
      }
      spaceExcludedWindows(plan, co, r1, r2, start, end, own, false);
      long t1 = end[r1.get(r1.size() - 1)];
      long t2 = end[r2.get(r2.size() - 1)];
      if (t1 == t2) {
        continue;
      }
      long waits = t1 + t2 - bs.total[0][b] - bs.total[1][b];
      char barrier = (char) ('A' + bs.order[b]);
      if (waits > 0L) {
        return "the rings' splits do not meet at barrier " + barrier + ": ring 1's phases there "
            + "take " + t1 + " ticks and ring 2's " + t2 + ", counting the " + waits + " ticks "
            + "a ring waits for a phase excluded beside the other ring's. The barrier keeps "
            + "its typed length, " + Math.max(bs.total[0][b], bs.total[1][b]) + ", so a ring "
            + "that waits gives the wait up from its coordinated phase, and a ring shorter than "
            + "the barrier is stretched. Give both rings the same total on each barrier, "
            + "counting the wait.";
      }
      return "the rings' splits do not meet at barrier " + barrier + ": ring 1's phases there "
          + "total " + t1 + " ticks and ring 2's " + t2 + ". The rings cross a barrier "
          + "together, so the barrier runs the longer " + Math.max(t1, t2) + " and the shorter "
          + "ring's phases are stretched " + Math.abs(t1 - t2) + " ticks past what was typed. "
          + "Give both rings the same split total on each barrier.";
    }
    return null;
  }

  /**
   * Non-fatal check for a coordinated split that is too short to contain what the phase actually
   * needs: its minimum green (or its full walk + pedestrian clearance when it services a walk every
   * cycle) plus the yellow and red clearance that must finish inside the same split.
   *
   * <p>When a split is over-subscribed the engine still does the best it can — it clears as early
   * as the yield point allows — but the next phase necessarily starts late by the shortfall on
   * <em>every</em> cycle, and no amount of offset correction can recover time the plan never
   * allocated. Only phases that service a pedestrian every cycle (ped recall, pedestrian recall
   * mode, or rest-in-walk) are charged for the walk; an on-demand ped is intermittent and would
   * produce false positives.</p>
   *
   * <p>Deliberately an advisory and not part of {@link TrafficSignalProgrammedPhasePlan#validate}:
   * over-subscribed splits are a tuning problem, and faulting the intersection into flash over one
   * would be far more disruptive than the few ticks of lateness it causes.</p>
   *
   * @return a description of the first shortfall found, or {@code null} if every split fits
   */
  String findSplitShortfall(TrafficSignalProgrammedPhasePlan plan) {
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      TrafficSignalProgrammedPhase p = plan.getPhase(n);
      if (p == null || !servable(p)) {
        continue;
      }
      long windowLen = windowEnd[n] - windowStart[n];
      if (windowLen <= 0L) {
        continue;
      }
      boolean servesPedEveryCycle = p.isPedRecall() || p.isRestInWalk()
          || recallOf(p) == TrafficSignalRecallMode.PEDESTRIAN;
      long green = servesPedEveryCycle
          ? Math.max(p.getMinGreen(), p.getWalk() + p.getPedClear())
          : p.getMinGreen();
      long needed = redAmberTicks + green + p.getYellow() + p.getRedClear();
      if (needed > windowLen) {
        return "phase " + n + "'s split is " + windowLen + " ticks but the phase wants up to "
            + needed + " (" + (redAmberTicks > 0L ? "red+amber " + redAmberTicks + " + " : "")
            + "green " + green + " + yellow " + p.getYellow() + " + red clear "
            + p.getRedClear() + "). The split cannot contain the phase, so the next phase starts "
            + "late every cycle and offset correction cannot recover the difference. Lengthen the "
            + "split or the cycle.";
      }
    }
    return null;
  }

  /**
   * Whether the local cycle has reached a phase's <em>yield point</em>: the end of its permissive
   * window, less its own clearance ({@code yellow + redClear}). A split is the time the movement
   * owns end to end — green <em>and</em> its clearance, as on a real controller — so a phase must
   * begin terminating early enough that the next phase's green starts at its own window start.
   * Force-offing at the window end instead let every phase overrun by its clearance, which put the
   * coordinated phase {@code yellow + redClear} ticks late every single cycle with nothing to ever
   * take the lateness back.
   *
   * <p>Measured as a position within the window rather than against {@link #windowEnd} directly:
   * the last window in each ring ends exactly at the cycle wrap, where a plain {@code localCycle >=
   * windowEnd} comparison can never be true. Positions wrap, so a phase being served <em>outside</em>
   * its window (served late on a sticky accepted call) lands past the yield point and is forced off
   * at once — the previous behavior of the {@code !windowOpen} test. The window is taken from
   * {@link #effectiveWindowStart}, so the one way a phase legitimately runs <em>before</em> its own
   * window — the phases ahead of it in its ring were skipped, so the ring reached it early — counts
   * as inside the window rather than wrapping round to "past". The yield point itself is unchanged
   * either way: it is always {@code windowEnd - clearance}.</p>
   *
   * <p>Never returns a yield point below zero, and callers must keep it behind the
   * {@code terminate && minMet} guard so a split shorter than its own clearance still gets its
   * minimum green.</p>
   */
  private boolean pastYieldPoint(TrafficSignalProgrammedPhasePlan plan, int phaseNumber,
      long clearance) {
    long start = effectiveWindowStart(plan, phaseNumber);
    long windowLen = windowEnd[phaseNumber] - start;
    if (windowLen <= 0L) {
      return true;
    }
    return windowPos(start) >= Math.max(0L, windowLen - Math.max(0L, clearance));
  }

  /**
   * The cycle position a phase is actually served from: its own {@link #windowStart}, walked back
   * over each phase immediately ahead of it in its own ring on the same barrier that has NOT been
   * served in that phase's current window instance.
   *
   * <p>Windows are laid out from the splits of every <em>active</em> phase, but a ring does not
   * wait out the split of a phase nothing called — it skips the slot and starts the next phase at
   * the barrier. Without this the phase that took that time was "outside its window" for the whole
   * of it: {@link #pastYieldPoint} wrapped its position round to past the yield point and forced it
   * off the instant it met minimum green, and {@link #acceptanceOpen} would not even register its
   * call, leaving the ring dark until the window caught up. A skipped phase's time belongs to the
   * phase that took it.</p>
   *
   * <p>A phase ahead that WAS served and has finished gives up what is left of its split the same
   * way: the ring goes on to the next phase at once, as a real controller does, and does not wait
   * for that phase's own window. Waiting sent the ring back across the barrier to the coordinated
   * phase, which came up for a minimum green and was cut again when the window opened, or with a
   * tight split left the phase unserved every cycle.</p>
   *
   * <p>Walking back stops at a phase that is being served right now, whose time is still its own,
   * and at a coordinated phase, whose window is never given away. So this can only ever reach back
   * to the barrier.</p>
   */
  private long effectiveWindowStart(TrafficSignalProgrammedPhasePlan plan, int phaseNumber) {
    TrafficSignalProgrammedPhase phase = plan == null ? null : plan.getPhase(phaseNumber);
    if (!coordinated || phase == null) {
      return windowStart[phaseNumber];
    }
    int ring = ringOf(plan, phaseNumber);
    if (ring == 0) {
      return windowStart[phaseNumber];
    }
    List<Integer> onBarrier = activeOnBarrier(plan, ring, phase.getBarrier());
    long start = windowStart[phaseNumber];
    for (int i = onBarrier.indexOf(phaseNumber) - 1; i >= 0; i--) {
      int earlier = onBarrier.get(i);
      if (coordPhase[earlier] || earlier == ring1.activePhase || earlier == ring2.activePhase) {
        break; // coordinated, or running now: its time is not given away
      }
      start = windowStart[earlier];
    }
    return start;
  }

  /**
   * Whether the cycle is in time the phases ahead of {@code phaseNumber} gave up to it
   * ({@link #effectiveWindowStart}), before its own window has opened. A phase served there is
   * serving the window about to open, as a lead started early is.
   */
  private boolean inDonatedTime(TrafficSignalProgrammedPhasePlan plan, int phaseNumber) {
    return inDonatedTime(plan, phaseNumber, 0L);
  }

  /** {@link #inDonatedTime(TrafficSignalProgrammedPhasePlan, int)}, {@code ahead} ticks from now. */
  private boolean inDonatedTime(TrafficSignalProgrammedPhasePlan plan, int phaseNumber,
      long ahead) {
    if (!coordinated || phaseNumber < 1 || phaseNumber >= PHASE_SLOTS || coordPhase[phaseNumber]) {
      return false;
    }
    long lead = windowStart[phaseNumber] - effectiveWindowStart(plan, phaseNumber);
    return lead > 0L && windowPos(windowStart[phaseNumber] - lead - ahead) < lead;
  }

  /**
   * Whether a phase's permissive window is open for <em>accepting</em> a new call. A call is only
   * worth accepting while the phase could still be served this cycle, so acceptance closes at the
   * end of its permissive period ({@link #startableIn}): the yield point force-off uses, less the
   * minimum green the phase would need — not at the window end.
   *
   * <p>Gating acceptance on the window end instead re-granted acceptance to a phase during its own
   * clearance (its yellow and red-clear still fall inside its window), handing it a standing call
   * into the next cycle: the coordinated phase was then terminated after bare min green and the
   * side street ran a runt green outside its window.</p>
   *
   * <p>Always leaves at least a one-tick acceptance opportunity, so a split configured shorter than
   * its own clearance still gets served rather than starving. Minimum green is guaranteed
   * separately by the {@code terminate && minMet} guard.</p>
   */
  private boolean acceptanceOpen(TrafficSignalProgrammedPhasePlan plan, int phaseNumber) {
    return startableIn(plan, phaseNumber, 0L);
  }

  /**
   * Whether a non-coordinated phase could start its green {@code ahead} ticks from now and still
   * run its minimum green (and the pedestrian service it would start with) before its yield
   * point: the close of its <em>permissive period</em>. NEMA/ASC-3 practice ends a phase's
   * permissive period at its force-off point less its minimum green (and, for a phase starting
   * with a walk, less its walk and pedestrian clearance), so a phase that starts is never cut
   * short at force-off: it simply is not started that late, and its call waits for the next
   * cycle (issue #340). Before this a call accepted near the end of the window was started past
   * its yield point and forced off the moment its minimum green was up, overrunning its split by
   * its whole clearance.
   *
   * <p>A split too short to hold the phase at all (an over-subscribed split, reported by
   * {@link #findSplitShortfall}) keeps the old rule, open up to the yield point itself: closing
   * it at its start would starve the phase on any cycle the rings arrived a tick late.</p>
   *
   * <p>Coordinated phases, and everything in free operation, are always startable.</p>
   */
  private boolean startableIn(TrafficSignalProgrammedPhasePlan plan, int phaseNumber,
      long ahead) {
    if (!coordinated || phaseNumber < 1 || phaseNumber >= PHASE_SLOTS || coordPhase[phaseNumber]) {
      return true;
    }
    TrafficSignalProgrammedPhase phase = plan.getPhase(phaseNumber);
    if (phase == null) {
      return false;
    }
    long start = effectiveWindowStart(plan, phaseNumber);
    long windowLen = windowEnd[phaseNumber] - start;
    if (windowLen <= 0L) {
      return false;
    }
    long room = windowLen
        - Math.max(0L, phase.getYellow() + phase.getRedClear() + greenFlashTicks);
    long need = startNeed(phase);
    long latestStart = room - need >= 1L ? room - need : Math.max(1L, room);
    long pos = ((localCycle + Math.max(0L, ahead) - start) % cycleTicks + cycleTicks) % cycleTicks;
    return pos < latestStart || beforeLeadWindow(plan, phaseNumber, ahead);
  }

  /**
   * Whether {@code phaseNumber} leads its barrier in its ring (the first active phase there, not
   * coordinated) and the cycle, {@code ahead} ticks from now, is still in an earlier barrier's
   * time. Such a phase may start early, when the rings reach its barrier before its window opens
   * because the barrier before ended early (a gap-out or max-out short of its force-off).
   *
   * <p>Its window's position wraps round to the end of the cycle there, so it read as long past:
   * the call was refused, the ring started the coordinated phase behind it early instead, and the
   * lead was either cut in after it (the coordinated phase going green, yellow and green again) or
   * skipped every cycle (issue #369). Starting early takes no one's time: the barrier before has
   * finished, and the coordinated phase behind the lead dwells to its own yield point anyway.</p>
   */
  private boolean beforeLeadWindow(TrafficSignalProgrammedPhasePlan plan, int phaseNumber,
      long ahead) {
    return beforeLeadWindow(plan, phaseNumber, ahead, true);
  }

  /**
   * {@link #beforeLeadWindow(TrafficSignalProgrammedPhasePlan, int, long)}; {@code toStart}:
   * whether this is for starting the lead or accepting its call, which waits until no coordinated
   * phase is up, rather than for one already running (force-off, the window it served).
   */
  private boolean beforeLeadWindow(TrafficSignalProgrammedPhasePlan plan, int phaseNumber,
      long ahead, boolean toStart) {
    if (!coordinated || phaseNumber < 1 || phaseNumber >= PHASE_SLOTS || coordPhase[phaseNumber]) {
      return false;
    }
    // Only once the rings have actually come early: while a coordinated phase is up (in any
    // interval) the time is the coordinated phase's, and a lead counted as startable then would
    // have the coordinated phase yield to it ahead of the cycle and pull the plan off its offset.
    if (toStart && ((ring1.activePhase > 0 && coordPhase[ring1.activePhase])
        || (ring2.activePhase > 0 && coordPhase[ring2.activePhase]))) {
      return false;
    }
    if (toStart) {
      for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
        long len = windowEnd[n] - windowStart[n];
        if (len <= 0L || windowPos(windowStart[n]) >= len) {
          continue; // its window is not open now
        }
        // Inside a coordinated phase's window the time is the coordinated phase's even with the
        // rings idle (as after a preempt): a lead on the other barrier is not early there.
        if (coordPhase[n]) {
          return false;
        }
        // A call whose own window is open now and not yet served goes first: the lead is early
        // only once the barrier before it has nothing left to serve. Served is judged from the
        // phase's effective window start, since it may have started in a skipped phase's time.
        TrafficSignalProgrammedPhase other = plan.getPhase(n);
        if (n != phaseNumber && other != null && servable(other) && n < tickRawCalled.length
            && tickRawCalled[n]) {
          long sinceOpen = windowPos(effectiveWindowStart(plan, n));
          boolean served = lastGreenStart[n] != Long.MIN_VALUE
              && cycleTime - lastGreenStart[n] <= sinceOpen;
          if (!served) {
            return false;
          }
        }
      }
    }
    TrafficSignalProgrammedPhase phase = plan.getPhase(phaseNumber);
    int ring = ringOf(plan, phaseNumber);
    if (phase == null || ring == 0) {
      return false;
    }
    List<Integer> own = activeOnBarrier(plan, ring, phase.getBarrier());
    if (own.isEmpty() || own.get(0) != phaseNumber) {
      return false;
    }
    // The barrier's span, from its start (the lead's window start) to the last window end on it
    // in either ring.
    long barrierStart = windowStart[phaseNumber];
    long span = 0L;
    for (int r = 1; r <= 2; r++) {
      for (int n : activeOnBarrier(plan, r, phase.getBarrier())) {
        span = Math.max(span, windowEnd[n] - barrierStart);
      }
    }
    if (span <= 0L || span >= cycleTicks) {
      return false;
    }
    long pos = ((localCycle + Math.max(0L, ahead) - barrierStart) % cycleTicks + cycleTicks)
        % cycleTicks;
    return pos >= span;
  }

  /**
   * {@code calls} with every non-coordinated phase that could not start {@code ahead} ticks from
   * now ({@link #startableIn}) taken out; a new array, or {@code calls} itself in free operation.
   */
  private boolean[] startableAfter(TrafficSignalProgrammedPhasePlan plan, boolean[] calls,
      long ahead) {
    if (!coordinated) {
      return calls;
    }
    boolean[] out = new boolean[calls.length];
    for (int n = 1; n < calls.length; n++) {
      out[n] = calls[n] && startableIn(plan, n, ahead);
    }
    return out;
  }

  /**
   * Whether a coordinated phase going green now may start its pedestrian service. Always, except
   * while the engine is joining a coordinated cycle ({@link #coordinatedEntry}: after a cold
   * start, out of flash or a program write) and the phase comes up inside its own window too late
   * for its delayed green, walk and pedestrian clearance, then its yellow and red, to end by the
   * window end. Started anyway, the walk still owed pushed the yield point behind the green's
   * start, so the phase dwelled round a whole cycle and the other barrier's MAX-recalled phases,
   * whose permissive periods it ran through, went unserved for that cycle (issue #408). Without
   * the walk it yields at its yield point and the cycle runs in step from the next barrier; the
   * pedestrians get their walk with the phase's next green, which starts at its window start.
   *
   * <p>In service a coordinated phase starts at its window start (or early), so this never
   * applies there, and nothing that has started is cut short: an out-of-step controller in
   * service still dwells.</p>
   */
  private boolean coordinatedEntryWalkFits(TrafficSignalProgrammedPhase phase) {
    int n = phase.getPhaseNumber();
    if (!coordinatedEntry || !coordinated || n < 1 || n >= PHASE_SLOTS || !coordPhase[n]) {
      return true;
    }
    long windowLen = windowEnd[n] - windowStart[n];
    long pos = windowPos(windowStart[n]);
    if (windowLen <= 0L || pos >= windowLen) {
      return true; // outside its window it dwells to its yield point, walk and all
    }
    long delay = startDelay(phase, true);
    long pedService = Math.max(phase.getWalk(), delay) + phase.getPedClear()
        + (delay > 0L ? 0L : redAmberTicks);
    long clearance = phase.getYellow() + phase.getRedClear() + greenFlashTicks;
    return pos + pedService + clearance <= windowLen;
  }

  /**
   * While the engine is joining a coordinated cycle ({@link #coordinatedEntry}), takes the call
   * off every coordinated phase whose window is open but has too little left to hold even its
   * minimum green, yellow and red, as long as some other phase is calling: the rings hold red
   * until a window they can serve in step opens, instead of starting the coordinated phase now.
   * Started that late, its minimum green ran past its yield point, so it dwelled round a whole
   * cycle and every phase on the other barrier went unserved for that cycle (issue #408). With
   * nothing else calling it comes up as before and simply rests, since no one is kept waiting.
   * Sets {@link #entryHoldRed}, which also stops the rings resting on it meanwhile.
   */
  private void holdLateCoordinatedEntry(TrafficSignalProgrammedPhasePlan plan, boolean[] called) {
    entryHoldRed = false;
    if (!coordinatedEntry || !coordinated) {
      return;
    }
    boolean othersCalling = false;
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      othersCalling |= !coordPhase[n] && tickRawCalled[n];
    }
    if (!othersCalling) {
      return;
    }
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      TrafficSignalProgrammedPhase phase = plan.getPhase(n);
      if (!coordPhase[n] || phase == null || !servable(phase)
          || n == ring1.activePhase || n == ring2.activePhase) {
        continue;
      }
      long windowLen = windowEnd[n] - windowStart[n];
      long pos = windowPos(windowStart[n]);
      if (windowLen <= 0L || pos >= windowLen) {
        continue; // outside its window it dwells to its yield point, as in service
      }
      long need = redAmberTicks + Math.max(0L, phase.getMinGreen() - greenFlashTicks)
          + phase.getYellow() + phase.getRedClear() + greenFlashTicks;
      if (pos + need > windowLen) {
        called[n] = false;
        entryHoldRed = true;
      }
    }
  }

  /**
   * How long a phase started now must run before force-off may end it: its delay (DLY GRN or a
   * queue jump) and red+amber, then its minimum green less the green flash (which the clearance
   * budgets), or, when it would start with a pedestrian service, the walk and its clearance if
   * those run longer. Added initial and bike minimum green are judged at green start from the
   * queue, so they are not predicted here.
   */
  private long startNeed(TrafficSignalProgrammedPhase phase) {
    boolean ped = pedServiceAtStart(phase);
    long delay = startDelay(phase, ped);
    long need = delay + redAmberTicks + Math.max(0L, phase.getMinGreen() - greenFlashTicks);
    if (ped) {
      long walkHold = Math.max(phase.getWalk(), delay);
      need = Math.max(need, walkHold + phase.getPedClear() + (delay > 0L ? 0L : redAmberTicks));
    }
    return need;
  }

  /**
   * Whether the coordinated phase has reached the yield point at which it must start terminating.
   *
   * <p>Deliberately <em>not</em> {@link #pastYieldPoint}: that treats any position outside the
   * window as "past", which is right for a non-coordinated force-off (a phase outside its window
   * must get off) but exactly wrong for the coordinated phase, which is the one that should be
   * <em>filling</em> time whenever the cycle is out of alignment. A coordinated phase found outside
   * its own window is the signal running off its offset, and the recovery is to dwell — hold green
   * (past max green, which coordinated phases are already exempt from) until the cycle comes back
   * around to its yield point, then resume normal service from there.</p>
   *
   * <p>This is add-only correction: the coordinated phase absorbs the whole error by running long,
   * and no side-street split or pedestrian interval is ever shortened to catch up.</p>
   *
   * <p>The test is whether <em>this green</em> has run through the yield point, not where the local
   * cycle happens to sit right now. An instantaneous "am I past the yield point" comparison cannot
   * tell apart the two cases that matter: a green that started on time and has just crossed its
   * yield point (terminate now — it may have crossed it between two sparse ticks) and a green that
   * only just started well beyond it because the cycle is out of alignment (dwell until the yield
   * point comes round again). Measuring from the start of the green separates them exactly.</p>
   *
   * @param greenElapsed ticks this phase has been green
   */
  private boolean coordYieldReached(int phaseNumber, long clearance, long greenElapsed) {
    long windowLen = windowEnd[phaseNumber] - windowStart[phaseNumber];
    if (windowLen <= 0L) {
      return false;
    }
    long yieldPos = (windowStart[phaseNumber]
        + Math.max(0L, windowLen - Math.max(0L, clearance))) % cycleTicks;
    long startPos = ((localCycle - greenElapsed) % cycleTicks + cycleTicks) % cycleTicks;
    long arcToYield = ((yieldPos - startPos) % cycleTicks + cycleTicks) % cycleTicks;
    return greenElapsed >= arcToYield;
  }

  /**
   * Ticks until {@code ring} could be clear of its phase if it began terminating now: the longer
   * of what is left of its minimum green and of its pedestrian walk and clearance (neither is
   * ever cut short), then its green flash, yellow and red; or what is left of a clearance already
   * under way. {@code 0} for an idle ring.
   *
   * <p>Minimum green counts: a phase with a leading pedestrian interval goes green after its walk
   * starts, so its minimum can outlast the walk. Left out, the other ring's coordinated phase
   * judged a call across the barrier startable, yielded for it, and this ring then could not
   * follow until the call's period had closed (issue #372).</p>
   */
  private long barrierClearTime(RingRuntime ring, TrafficSignalProgrammedPhasePlan plan,
      long now) {
    if (ring.activePhase == 0) {
      return 0L;
    }
    TrafficSignalProgrammedPhase p = plan.getPhase(ring.activePhase);
    if (p == null) {
      return 0L;
    }
    long elapsed = now - ring.intervalStart;
    switch (ring.interval) {
      case GREEN: {
        long ped = 0L;
        if (ring.pedServing) {
          ped = ring.resting && p.isRestInWalk() ? p.getPedClear()
              : Math.max(0L, ring.pedStart + ring.walkHold + p.getPedClear() - now);
        }
        ped = Math.max(ped, ring.greenStart + p.getMinGreen() - greenFlashTicks - now);
        long flash = ring.gfActive ? Math.max(0L, greenFlashTicks - (now - ring.gfStart))
            : greenFlashTicks;
        return ped + flash + p.getYellow() + p.getRedClear();
      }
      case YELLOW:
        return Math.max(0L, p.getYellow() - elapsed) + p.getRedClear();
      case RED:
      default:
        return Math.max(0L, p.getRedClear() - elapsed);
    }
  }

  /**
   * For a coordinated phase currently outside its own window: the waiting conflicting phase whose
   * permissive window opens within {@code clearance} ticks — the point the coordinated phase has
   * to start clearing for that phase to go green at its window start — or {@code 0} if none.
   *
   * <p>Only a window still <em>ahead</em> is looked for; a window already open is left to the
   * offset-recovery dwell. Serving into an open window on a gapped-out recall phase would re-serve
   * it on every gap-out, thrashing the coordinated phase. A yield that could not complete in time
   * (min green or a pedestrian clearance still running) is carried by
   * {@link RingRuntime#coordYieldFor} instead. Inside its own window the coordinated phase never
   * yields early. Demand is judged raw, like the coordinated yield point, because a window that
   * has not opened cannot accept it.</p>
   */
  private int conflictingWindowOpening(TrafficSignalProgrammedPhase coord, int ringNum,
      TrafficSignalProgrammedPhasePlan plan, long clearance) {
    int n = coord.getPhaseNumber();
    long ownLen = windowEnd[n] - windowStart[n];
    if (!coordinated || ownLen <= 0L || windowPos(windowStart[n]) < ownLen) {
      return 0;
    }
    int best = 0;
    long bestArc = Long.MAX_VALUE;
    for (int m = 1; m <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; m++) {
      TrafficSignalProgrammedPhase p = plan.getPhase(m);
      if (m == n || p == null || !servable(p) || coordPhase[m] || !tickRawCalled[m]
          || m == ring1.activePhase || m == ring2.activePhase
          || windowEnd[m] - windowStart[m] <= 0L || !conflicts(coord, ringNum, plan, m)
          || servedWindow[m] > windowInstance(m)) { // served early for that window already
        continue;
      }
      long arc = ((windowStart[m] - localCycle) % cycleTicks + cycleTicks) % cycleTicks;
      // Too late to yield in time when the clearance would end past the phase's permissive
      // period: then the call waits for the next cycle (startableIn).
      if (arc > 0L && arc <= Math.max(0L, clearance) && arc < bestArc
          && startableIn(plan, m, clearance)) {
        best = m;
        bestArc = arc;
      }
    }
    return best;
  }

  /**
   * Which occurrence of a phase's permissive window the cycle is in: the number of whole cycles
   * since that window last opened, counted on the unwrapped cycle time. Changes exactly when the
   * window opens, so a window that spans the cycle wrap is still one instance.
   */
  private long windowInstance(int phaseNumber) {
    return Math.floorDiv(cycleTime - windowStart[phaseNumber], Math.max(1L, cycleTicks));
  }

  /**
   * The local cycle's position within a window beginning at {@code start}. Positions wrap, so a
   * local cycle outside the window yields a position at or beyond the window's length.
   */
  private long windowPos(long start) {
    return ((localCycle - start) % cycleTicks + cycleTicks) % cycleTicks;
  }

  // endregion

  // region: Demand

  /**
   * Advances the locking-detector-memory latches (ASC/3 vehicle call memory). For each active
   * LOCK phase: while it is being served green the latch is discharged; otherwise a vehicle in
   * its zone sets the latch, which then persists after the vehicle leaves (pulse-detector
   * behavior — the call is remembered until served). Non-LOCK phases have their latch kept clear
   * so toggling the option off also drops any pending latched call.
   */
  private void updateLockedCalls(TrafficSignalProgrammedPhasePlan plan) {
    for (TrafficSignalProgrammedPhase p : plan.getPhases()) {
      int n = p.getPhaseNumber();
      if (n < 1 || n >= lockedCalls.length) {
        continue;
      }
      if (!servable(p) || !p.isLockCall()) {
        lockedCalls[n] = false;
        continue;
      }
      boolean servedGreen = (ring1.activePhase == n && ring1.interval == VehInterval.GREEN)
          || (ring2.activePhase == n && ring2.interval == VehInterval.GREEN);
      if (servedGreen) {
        lockedCalls[n] = false;
      } else if (vehicleCount(p) > 0) {
        lockedCalls[n] = true;
      }
    }
  }

  /** Whether a phase is calling for service (vehicle, pedestrian, or recall). */
  private boolean isCalled(TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalProgrammedPhase phase) {
    if (phase == null || !servable(phase)
        || phase.getCircuitIndex() >= tickCircuits.getCircuitCount()) {
      if (phase != null && phase.getPhaseNumber() >= 1
          && phase.getPhaseNumber() < committedCalls.length) {
        committedCalls[phase.getPhaseNumber()] = false; // cannot be served: drop the commitment
        windowAccepted[phase.getPhaseNumber()] = false;
      }
      return false;
    }
    int n = phase.getPhaseNumber();
    // Coordinated phases are served every cycle regardless of their own detection, so the
    // background cycle holds even under continuous side-street demand.
    if (coordinated && coordPhase[n]) {
      return true;
    }
    // A committed call (phase next) is served regardless of what its detection does now, and
    // was accepted when it was committed, so it is not re-gated on the window either.
    if (committedCalls[n]) {
      return true;
    }
    boolean demand = hasDemand(plan, phase);
    if (!coordinated) {
      return demand;
    }
    // In coordinated operation, a non-coordinated phase's call registers only within its
    // permissive window; outside it the time belongs to the coordinated phase, which rests in
    // green. But once accepted inside the window, the call sticks (see windowAccepted) until the
    // phase is served or the demand itself drops — the mains' clearance may legitimately outlast
    // the window, and the accepted phase must still get its (min) green on the far side of it.
    if (!demand) {
      windowAccepted[n] = false;
      return false;
    }
    // Before a lead's window (beforeLeadWindow) the call is for the window about to open.
    long instance = windowInstance(n)
        + (beforeLeadWindow(plan, n, 0L, false) || inDonatedTime(plan, n) ? 1L : 0L);
    if (acceptanceOpen(plan, n) && servedWindow[n] != instance) {
      windowAccepted[n] = true;
    }
    // An accepted call still waits if the phase could no longer be started in time to run its
    // minimum green before its yield point (the permissive period has closed; see startableIn).
    // The acceptance stands, so the call is served at the start of the phase's next window.
    return windowAccepted[n] && startableIn(plan, n, 0L);
  }

  /**
   * Places this tick's soft-recall calls (ASC/3 {@code SF RCALL}, NTCIP "soft recall"). A
   * {@code SOFT} phase is called whenever there is no serviceable conflicting call: no phase that
   * is <em>not</em> currently being served has demand of its own (a hard recall, a vehicle, a
   * pedestrian, a latched call or overlap detection) that conflicts with it. That is what makes it
   * the place the controller returns to and rests: once the side street's traffic clears, the
   * soft call is the conflicting demand that lets the side street gap out, and the rings cross
   * back to the soft phases and stay there (a soft call cannot conflict with the phase resting on
   * it). Vehicles extending a green that is already being served are extensions, not a waiting
   * call, so a side street under continuous traffic still maxes out against the soft call rather
   * than holding green for good.
   *
   * <p>Unlike {@code MIN}, a soft recall never forces a cycle: while an unserved phase that
   * conflicts with it has real demand, the soft call is withheld, so continuous conflicting demand
   * can starve a soft phase indefinitely. That is the intended difference — use {@code MIN} for a
   * phase that must be served every cycle. Two <em>conflicting</em> soft phases each supply the
   * other's conflicting call, so they alternate like a pair of {@code MIN} recalls; put soft
   * recall on a compatible pair (the mains, 2 and 6).</p>
   *
   * <p>Soft calls are judged against real demand only, never against other soft calls (which
   * would be circular), and are recomputed from scratch every tick. A soft call that terminates
   * a phase is committed like any other call ({@link #commitConflictingCalls}), so a vehicle
   * arriving on the clearing phase during its own clearance cannot withdraw it and send that
   * phase straight back to green.</p>
   */
  private void placeSoftRecallCalls(TrafficSignalProgrammedPhasePlan plan) {
    boolean[] real = new boolean[PHASE_SLOTS];
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      softCalled[n] = false; // cleared first so hasDemand below sees no soft call
      TrafficSignalProgrammedPhase p = plan.getPhase(n);
      real[n] = p != null && servable(p)
          && p.getCircuitIndex() < tickCircuits.getCircuitCount() && hasDemand(plan, p);
    }
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      TrafficSignalProgrammedPhase p = plan.getPhase(n);
      if (p == null || !servable(p) || recallOf(p) != TrafficSignalRecallMode.SOFT) {
        continue;
      }
      int ring = ringOf(plan, n);
      if (ring == 0) {
        continue; // not in either sequence: could never be served, so never call it
      }
      boolean blocked = false;
      for (int m = 1; m <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; m++) {
        if (m == n || !real[m] || m == ring1.activePhase || m == ring2.activePhase) {
          continue;
        }
        if (conflicts(p, ring, plan, m)) {
          blocked = true;
          break;
        }
      }
      softCalled[n] = !blocked;
    }
  }

  /**
   * NEMA "phase next": latches every called, unserved phase that conflicts with {@code phase} —
   * the demand this termination is for — so it stays called until served even if its detection
   * drops during the clearance. A real controller fixes the next phase at the start of yellow
   * and serves it (for at least its minimum green) regardless. Discharged by {@link #startGreen}.
   */
  private void commitConflictingCalls(TrafficSignalProgrammedPhase phase, int ringNum,
      TrafficSignalProgrammedPhasePlan plan, boolean[] called) {
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      if (!called[n] || n == ring1.activePhase || n == ring2.activePhase
          || n == phase.getPhaseNumber()) {
        continue;
      }
      if (conflicts(phase, ringNum, plan, n)) {
        committedCalls[n] = true;
      }
    }
  }

  /**
   * Whether the phase has demand of its own this tick, ignoring coordination gating: a recall, a
   * latched (LOCK) call, a vehicle in its zone, a pedestrian request, or overlap detection
   * assigned to it ({@link #overlapDemand}).
   */
  private boolean hasDemand(TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalProgrammedPhase phase) {
    TrafficSignalRecallMode recall = recallOf(phase);
    if (recall == TrafficSignalRecallMode.MINIMUM || recall == TrafficSignalRecallMode.MAXIMUM
        || recall == TrafficSignalRecallMode.PEDESTRIAN) {
      return true;
    }
    // A soft recall is a conditional call (placed only when nothing conflicting is waiting), so
    // it is decided once per tick in placeSoftRecallCalls rather than unconditionally here.
    if (recall == TrafficSignalRecallMode.SOFT && softCalled[phase.getPhaseNumber()]) {
      return true;
    }
    // Locking detector memory: a latched call counts as demand until the phase is served, even
    // after the vehicle has left the zone. (The coordination gating in isCalled still applies, so
    // a latched call placed outside the phase's permissive window waits for it to open — it
    // persists, it doesn't jump.)
    if (phase.isLockCall() && lockedCalls[phase.getPhaseNumber()]) {
      return true;
    }
    if (vehicleCount(phase) > 0 || transitCall(plan, phase)) {
      return true;
    }
    if (pedRequestPresent(phase)) {
      return true;
    }
    return overlapDemand(plan, phase.getPhaseNumber());
  }

  /**
   * Demand from overlap detection (detector-to-phase assignment): an active overlap with this
   * call phase counts as phase demand while vehicles are present in its output circuit's
   * output-movement sensor zone. Overlaps are otherwise pure outputs, so without this a movement
   * served only by an overlap (e.g. a right-turn pocket) could wait forever with nothing calling
   * the phases that light it.
   */
  private boolean overlapDemand(TrafficSignalProgrammedPhasePlan plan, int phaseNumber) {
    List<TrafficSignalProgrammedOverlap> ovs = plan.getVehicleOverlaps();
    for (int i = 0; i < ovs.size(); i++) {
      TrafficSignalProgrammedOverlap ov = ovs.get(i);
      if (!ov.isActive() || overlapOffNow(i) || ov.getCallPhase() != phaseNumber) {
        continue;
      }
      // A pedestrian-output overlap is called by its output circuit's button requests — there is
      // no vehicle sensor zone for PED, so zoneCount would silently report 0 forever.
      boolean present = ov.getOutputMovement() == TrafficSignalPhaseMovement.PED
          ? demand != null && demand.pedestrianRequest(ov.getOutputCircuitIndex())
          : zoneCount(ov.getOutputCircuitIndex(), ov.getOutputMovement()) > 0;
      if (present) {
        return true;
      }
    }
    return false;
  }

  /**
   * True if any called-but-unserved phase conflicts with {@code phase} (which ring
   * {@code ringNum} is serving or considering). Calls on the currently-served phases and on
   * {@code phase} itself never conflict.
   */
  private boolean demandConflictsWith(TrafficSignalProgrammedPhase phase, int ringNum,
      TrafficSignalProgrammedPhasePlan plan, boolean[] called) {
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      if (!called[n] || n == ring1.activePhase || n == ring2.activePhase
          || (phase != null && n == phase.getPhaseNumber())) {
        continue;
      }
      if (conflicts(phase, ringNum, plan, n)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether a call on phase {@code n} conflicts with {@code active} (served by ring
   * {@code activeRingNum}). Per the ring-and-barrier model the only compatible combination is a
   * phase on the same barrier in the other ring — with one physical exception: an FYA permissive
   * pair (a left and its opposing through) is a crossing movement pair regardless of how a
   * nonstandard sequence assigns rings, so it always conflicts. Unknown/unsequenced phases are
   * treated as conflicting (safe: matches the pre-compatibility behavior of yielding to them).
   */
  private boolean conflicts(TrafficSignalProgrammedPhase active, int activeRingNum,
      TrafficSignalProgrammedPhasePlan plan, int n) {
    if (active == null) {
      return true;
    }
    if (plan.excludes(active.getPhaseNumber(), n)) {
      return true; // barred from timing together, whatever the rings say
    }
    TrafficSignalProgrammedPhase other = plan.getPhase(n);
    if (other == null || other.getBarrier() != active.getBarrier()) {
      return true;
    }
    int otherRing = ringOf(plan, n);
    if (otherRing == 0 || otherRing == activeRingNum) {
      return true;
    }
    // The FYA pair is a left and its opposing through. A PROTECTED (bus/train/bike lane) phase is
    // never the left of one, whatever its permissive field holds.
    return (other.getMovement() != TrafficSignalPhaseMovement.PROTECTED
        && other.getPermissivePhase() == active.getPhaseNumber())
        || (active.getMovement() != TrafficSignalPhaseMovement.PROTECTED
        && active.getPermissivePhase() == n);
  }

  /**
   * Whether any called-but-unserved phase on the SAME barrier as {@code phase} conflicts with it
   * (same ring, or an FYA permissive pair). This is the demand that same-barrier operation must
   * yield to; cross-barrier demand is deliberately excluded — a dual-entry companion rides
   * through it and clears with its companion rather than being stripped off early (under
   * coordination the main-street phases are always called, so including cross-barrier demand
   * would disable dual entry on the side street entirely).
   */
  private boolean withinBarrierConflict(TrafficSignalProgrammedPhase phase, int ringNum,
      TrafficSignalProgrammedPhasePlan plan, boolean[] called) {
    if (phase == null) {
      return true;
    }
    for (int n = 1; n <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; n++) {
      if (!called[n] || n == ring1.activePhase || n == ring2.activePhase
          || n == phase.getPhaseNumber()) {
        continue;
      }
      TrafficSignalProgrammedPhase other = plan.getPhase(n);
      if (other == null || other.getBarrier() != phase.getBarrier()) {
        continue;
      }
      if (conflicts(phase, ringNum, plan, n)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether {@code phaseNumber} may not start in {@code ring} because the other ring is serving
   * (in any interval, its clearance included) a phase it is excluded from timing beside.
   */
  private boolean excludedByOtherRing(RingRuntime ring, int phaseNumber,
      TrafficSignalProgrammedPhasePlan plan) {
    RingRuntime other = ring == ring1 ? ring2 : ring1;
    return other.activePhase != 0 && plan.excludes(phaseNumber, other.activePhase);
  }

  /**
   * Whether {@code phaseNumber} is excluded beside the phase the other ring, idle, is waiting for
   * ({@link RingRuntime#exclusionFor}). Starting it would put the waiting phase back behind it.
   */
  private boolean excludedBesideOtherRingsWait(RingRuntime ring, boolean held, int phaseNumber,
      TrafficSignalProgrammedPhasePlan plan) {
    RingRuntime other = ring == ring1 ? ring2 : ring1;
    return !held && other.activePhase == 0 && other.exclusionWait && other.exclusionFor != 0
        && plan.excludes(phaseNumber, other.exclusionFor);
  }

  /** Holds {@code ring} idle for {@code phaseNumber}, an excluded call (see the flag's note). */
  private static void waitForExclusion(RingRuntime ring, int phaseNumber) {
    ring.exclusionWait = true;
    ring.exclusionFor = phaseNumber;
  }

  /**
   * The conflict monitor's check on phase exclusions: two excluded phases must never show green
   * or yellow at the same time. The selection above never starts one beside the other, so a hit
   * is an engine bug; it throws, and the controller faults into flash with the message, as a
   * real MMU does on a conflict.
   */
  private void checkExclusions(TrafficSignalProgrammedPhasePlan plan) {
    if (ring1.activePhase == 0 || ring2.activePhase == 0
        || ring1.interval == VehInterval.RED || ring2.interval == VehInterval.RED
        || !plan.excludes(ring1.activePhase, ring2.activePhase)) {
      return;
    }
    throw new IllegalStateException("Conflict monitor: phases " + ring1.activePhase + " and "
        + ring2.activePhase + " are excluded from timing together but were both up.");
  }

  /** The ring (1 or 2) whose sequence contains {@code phaseNumber}, or 0 if in neither. */
  private int ringOf(TrafficSignalProgrammedPhasePlan plan, int phaseNumber) {
    for (int ring = 1; ring <= 2; ring++) {
      for (int n : plan.getRingSequence(ring)) {
        if (n == phaseNumber) {
          return ring;
        }
      }
    }
    return 0;
  }

  private int vehicleCount(TrafficSignalProgrammedPhase phase) {
    return zoneCount(phase.getCircuitIndex(), phase.getMovement());
  }

  /**
   * Vehicle count in a circuit's sensor zone for the given movement. The protected (bus/train/
   * bike lane) zone calls the circuit's PROTECTED phase when the plan has one, and otherwise
   * counts toward its left phase, as it did before the movement existed.
   */
  private int zoneCount(int circuitIndex, TrafficSignalPhaseMovement movement) {
    TrafficSignalSensorSummary summary = summaryForCircuit(circuitIndex);
    if (summary == null) {
      return 0;
    }
    switch (movement) {
      case THROUGH:
        return summary.getStandardTotal();
      case LEFT:
      case PROTECTED_LEFT:
        if (tickPlan != null && tickPlan.hasProtectedPhaseFor(circuitIndex)) {
          return summary.getLeftTotal();
        }
        return summary.getLeftTotal() + summary.getProtectedTotal();
      case PROTECTED:
        return summary.getProtectedTotal();
      case RIGHT:
        return summary.getRightTotal();
      case PED:
      default:
        return 0;
    }
  }

  /** Whether {@code phase} would begin a pedestrian service if it greened now. */
  private boolean pedServiceAtStart(TrafficSignalProgrammedPhase phase) {
    return phase.isPedRecall()
        || recallOf(phase) == TrafficSignalRecallMode.PEDESTRIAN
        || pedRequestPresent(phase);
  }

  /**
   * How long {@code phase}'s vehicles are held red after it greens. ASC/3 DLY GRN: the delay
   * applies only when the phase starts with a ped service (the walk is extended to its end when
   * it exceeds the configured walk). A transit queue jump is the same hold with the bus bar lit,
   * so it runs as a delay too: the longer of the two, and the walk (if any) runs through it.
   */
  private long startDelay(TrafficSignalProgrammedPhase phase, boolean ped) {
    long delay = ped ? phase.getDelayedGreen() : 0L;
    if (queueJumpFor(phase.getPhaseNumber()) > 0L) {
      delay = Math.max(delay, queueJumpFor(phase.getPhaseNumber()));
    }
    return delay;
  }

  private boolean pedRequestPresent(TrafficSignalProgrammedPhase phase) {
    return demand != null && phase != null && demand.pedestrianRequest(phase.getCircuitIndex());
  }

  private TrafficSignalSensorSummary summaryForCircuit(int ci) {
    return demand == null ? null : demand.summaryForCircuit(ci);
  }

  // endregion

  // region: Preemption

  /**
   * Advances the preemption state machine: detects calls, picks the highest-priority active
   * preempt, and steps enter &rarr; track-clear &rarr; dwell &rarr; exit.
   */
  private void updatePreempt(TrafficSignalProgrammedPhasePlan plan, long now) {
    List<TrafficSignalPreempt> preempts = plan.getPreempts();

    // Highest-priority preempt currently calling for service.
    int calledIdx = -1;
    int calledPriority = Integer.MIN_VALUE;
    for (int i = 0; i < preempts.size(); i++) {
      TrafficSignalPreempt pe = preempts.get(i);
      if (pe.isActive() && isPreemptCalled(pe) && pe.getType().getPriority() > calledPriority) {
        calledIdx = i;
        calledPriority = pe.getType().getPriority();
      }
    }

    if (preemptStage == PreemptStage.NONE) {
      if (calledIdx >= 0) {
        beginPreempt(calledIdx, plan, now);
      }
      return;
    }

    // Guard against the preempt table changing underneath us.
    if (activePreemptIndex < 0 || activePreemptIndex >= preempts.size()) {
      preemptStage = PreemptStage.NONE;
      activePreemptIndex = -1;
      return;
    }
    TrafficSignalPreempt active = preempts.get(activePreemptIndex);

    // A higher-priority call takes over (re-enters clearance).
    if (calledIdx >= 0 && calledPriority > active.getType().getPriority()) {
      beginPreempt(calledIdx, plan, now);
      return;
    }

    long elapsed = now - preemptStageStart;
    if (!outputClearanceHolds.isEmpty()) {
      lastOutputHoldTick = now;
    }
    switch (preemptStage) {
      case ENTER:
        if (stageCleared(elapsed, now)) {
          preemptStage = active.getTrackClearPhases().length > 0
              ? PreemptStage.TRACK_CLEAR : PreemptStage.DWELL;
          preemptStageStart = now;
        }
        break;
      case TRACK_CLEAR:
        if (elapsed >= PREEMPT_TRACK_CLEAR_TICKS) {
          // Track-clear movements that do not continue into the dwell need a clearance first;
          // going green -> green across them displayed conflicting greens together.
          preemptStage = trackClearOnlyPhases(active).isEmpty()
              ? PreemptStage.DWELL : PreemptStage.TRACK_EXIT;
          preemptStageStart = now;
          preemptClearance(plan, trackClearOnlyPhases(active));
        }
        break;
      case TRACK_EXIT:
        if (stageCleared(elapsed, now)) {
          preemptStage = PreemptStage.DWELL;
          preemptStageStart = now;
        }
        break;
      case DWELL:
        // Hold the dwell phases until the call drops and the minimum dwell has elapsed.
        if (!isPreemptCalled(active) && elapsed >= active.getMinDwell()) {
          preemptStage = PreemptStage.EXIT;
          preemptStageStart = now;
          preemptClearance(plan, toPhaseList(active.getDwellPhases()));
        }
        break;
      case EXIT:
      default:
        // The dwell movements get their own yellow and red before normal service resumes. An
        // all-red shorter than a yellow left the output clearance still painting the dwell heads
        // yellow after the resumed phase had gone green.
        if (stageCleared(elapsed, now)) {
          preemptStage = PreemptStage.NONE;
          activePreemptIndex = -1;
          startExitPhases(plan, active, now);
        }
        break;
    }
  }

  /**
   * Sets the clearance the stage starting now runs from {@code cleared}, the phases it takes off
   * green: the longest yellow and the longest red clearance among them, or the plan's longest red
   * when none of them has one (as the restart clearance does, entryClearanceRed), with the fixed
   * 70 / 40 ticks only as the last fallback. Before #371 every preempt clearance was the fixed
   * 70 / 40, so the walks and greens a preempt resumed came up 40 ticks after the dwell heads went
   * red on a plan that programs 60.
   */
  private void preemptClearance(TrafficSignalProgrammedPhasePlan plan,
      java.util.Collection<Integer> cleared) {
    long yellow = 0L;
    long red = 0L;
    for (int n : cleared) {
      TrafficSignalProgrammedPhase p = plan.getPhase(n);
      if (p != null) {
        yellow = Math.max(yellow, p.getYellow());
        red = Math.max(red, p.getRedClear());
      }
    }
    preemptYellow = yellow > 0L ? yellow : PREEMPT_YELLOW_TICKS;
    preemptRed = red > 0L ? red : entryClearanceRed(plan);
  }

  /**
   * Whether the clearance of the current preempt stage is over: its yellow and red have run, and
   * any head the output stage was still holding yellow (a flashing left the preempt dropped, an
   * overlap) has been red for the red clearance too. Ending on the stage's own timing alone
   * started the next movements 30 ticks after such an arrow went red (issue #371).
   */
  private boolean stageCleared(long elapsed, long now) {
    return elapsed >= preemptYellow + preemptRed
        && (lastOutputHoldTick == Long.MIN_VALUE || now - lastOutputHoldTick > preemptRed);
  }

  /**
   * Starts normal service on the preempt's exit phases ({@code ex}), when it names any: each in its
   * own ring, all on the barrier of the first, none beside one it is excluded from. With none, the
   * rings pick up from their calls as before.
   */
  private void startExitPhases(TrafficSignalProgrammedPhasePlan plan, TrafficSignalPreempt pe,
      long now) {
    int barrier = -1;
    List<Integer> started = new ArrayList<>();
    for (int n : pe.getExitPhases()) {
      TrafficSignalProgrammedPhase phase = plan.getPhase(n);
      int ringNum = ringOf(plan, n);
      if (phase == null || !servable(phase) || ringNum == 0
          || (barrier >= 0 && phase.getBarrier() != barrier)) {
        continue;
      }
      boolean excluded = false;
      for (int s : started) {
        excluded |= plan.excludes(s, n);
      }
      RingRuntime ring = ringNum == 1 ? ring1 : ring2;
      if (excluded || ring.activePhase != 0) {
        continue;
      }
      barrier = phase.getBarrier();
      currentBarrier = barrier;
      startGreen(ring, phase, now);
      int[] seq = plan.getRingSequence(ringNum);
      for (int idx = 0; idx < seq.length; idx++) {
        if (seq[idx] == n) {
          ring.sequencePos = idx;
          break;
        }
      }
      started.add(n);
    }
  }

  private void beginPreempt(int index, TrafficSignalProgrammedPhasePlan plan, long now) {
    activePreemptIndex = index;
    preemptStage = PreemptStage.ENTER;
    preemptStageStart = now;
    // Capture what is being served so entry can clear it with a proper yellow — except a green
    // that the first preempt stage serves anyway, which simply continues (no pointless
    // green -> yellow -> red -> green on the very movement the preempt wants).
    TrafficSignalPreempt pe = plan.getPreempts().get(index);
    int[] first = pe.getTrackClearPhases().length > 0
        ? pe.getTrackClearPhases() : pe.getDwellPhases();
    preemptClearPhases.clear();
    preemptContinuePhases.clear();
    preemptPedClearPhases.clear();
    for (RingRuntime ring : new RingRuntime[] {ring1, ring2}) {
      if (ring.activePhase == 0 || ring.interval == VehInterval.RED) {
        continue; // already red (or idle): nothing to clear
      }
      ServedMovement shown = describe(ring, plan, now);
      if (shown != null && (shown.pedestrian == PedInterval.WALK
          || shown.pedestrian == PedInterval.FDW)) {
        preemptPedClearPhases.add(ring.activePhase);
      }
      boolean continues = shown != null && shown.vehicle == VehInterval.GREEN
          && contains(first, ring.activePhase);
      (continues ? preemptContinuePhases : preemptClearPhases).add(ring.activePhase);
    }
    preemptClearance(plan, preemptClearPhases);
    captureFlashingLefts(plan);
  }

  /**
   * Records which FYA lefts and FYA left overlaps the heads were actually flashing on the tick
   * before the preempt (#374). Read from the output rather than worked out from the phases, so a
   * left the rings were not flashing for any reason can never start to under the preempt.
   */
  private void captureFlashingLefts(TrafficSignalProgrammedPhasePlan plan) {
    preemptFlashingLefts.clear();
    preemptFlashingOverlaps.clear();
    if (lastApplied == null || tickCircuits == null) {
      return;
    }
    Map<BlockPos, Integer> shown = lastApplied.resolveVehicleSignalStates();
    for (TrafficSignalProgrammedPhase p : plan.getPhases()) {
      if (p.isActive() && p.getPermissivePhase() > 0
          && (p.getMovement() == TrafficSignalPhaseMovement.LEFT
              || p.getMovement() == TrafficSignalPhaseMovement.PROTECTED_LEFT)
          && p.getCircuitIndex() >= 0 && p.getCircuitIndex() < tickCircuits.getCircuitCount()
          && flashing(shown,
              tickCircuits.getCircuit(p.getCircuitIndex()).getFlashingLeftSignals())) {
        preemptFlashingLefts.add(p.getPhaseNumber());
      }
    }
    List<TrafficSignalProgrammedOverlap> ovs = plan.getVehicleOverlaps();
    for (int i = 0; i < ovs.size(); i++) {
      TrafficSignalProgrammedOverlap ov = ovs.get(i);
      if (ov.isActive() && ov.getPermissivePhases().length > 0
          && (ov.getOutputMovement() == TrafficSignalPhaseMovement.LEFT
              || ov.getOutputMovement() == TrafficSignalPhaseMovement.PROTECTED_LEFT)
          && flashing(shown,
              AdvancedPhaseBuilder.fyaLeftOverlapFlashPositions(plan, ov, tickCircuits))) {
        preemptFlashingOverlaps.add(i);
      }
    }
  }

  /** Whether any of {@code positions} was showing a flashing yellow arrow. */
  private static boolean flashing(Map<BlockPos, Integer> shown, List<BlockPos> positions) {
    for (BlockPos lens : positions) {
      Integer i = shown.get(lens);
      if (i != null && i == TrafficSignalPhase.INDICATION_FYA) {
        return true;
      }
    }
    return false;
  }

  /**
   * Drops each recorded flashing left whose opposing through this stage no longer serves green or
   * yellow (it has cleared), or whose own phase the stage serves. Once dropped it stays held red.
   */
  private void pruneFlashingLefts(TrafficSignalProgrammedPhasePlan plan,
      List<ServedMovement> served) {
    preemptFlashingLefts.removeIf(n -> {
      TrafficSignalProgrammedPhase p = plan.getPhase(n);
      return p == null || AdvancedPhaseBuilder.servedInterval(n, served) != null
          || !greenOrYellow(AdvancedPhaseBuilder.servedInterval(p.getPermissivePhase(), served));
    });
    List<TrafficSignalProgrammedOverlap> ovs = plan.getVehicleOverlaps();
    preemptFlashingOverlaps.removeIf(i -> i >= ovs.size()
        || AdvancedPhaseBuilder.overlapState(ovs.get(i).getIncludedPhases(), served)
            != VehInterval.RED
        || !greenOrYellow(
            AdvancedPhaseBuilder.overlapState(ovs.get(i).getPermissivePhases(), served)));
  }

  private static boolean greenOrYellow(VehInterval iv) {
    return iv == VehInterval.GREEN || iv == VehInterval.YELLOW;
  }

  private static boolean contains(int[] phases, int phaseNumber) {
    for (int n : phases) {
      if (n == phaseNumber) {
        return true;
      }
    }
    return false;
  }

  /** The track-clear phases that are not also dwell phases (the ones track-clear exit clears). */
  private static List<Integer> trackClearOnlyPhases(TrafficSignalPreempt preempt) {
    List<Integer> out = new ArrayList<>();
    for (int n : preempt.getTrackClearPhases()) {
      if (!contains(preempt.getDwellPhases(), n)) {
        out.add(n);
      }
    }
    return out;
  }

  /** The track-clear phases that continue into the dwell (kept green across the track-clear exit). */
  private static List<Integer> trackClearContinuingPhases(TrafficSignalPreempt preempt) {
    List<Integer> out = new ArrayList<>();
    for (int n : preempt.getTrackClearPhases()) {
      if (contains(preempt.getDwellPhases(), n)) {
        out.add(n);
      }
    }
    return out;
  }

  /**
   * The circuit whose call started the preempt running now, or -1 when none runs: what its
   * confirmation beacons show.
   *
   * @param plan the plan the preempt is in
   *
   * @return the trigger circuit's index, or -1
   */
  public int getActivePreemptTriggerCircuit(TrafficSignalProgrammedPhasePlan plan) {
    if (preemptStage == PreemptStage.NONE || activePreemptIndex < 0
        || activePreemptIndex >= plan.getPreempts().size()) {
      return -1;
    }
    return plan.getPreempts().get(activePreemptIndex).getTriggerCircuitIndex();
  }

  /** Whether the preempt running now, whichever circuit called it, is an emergency vehicle's. */
  public boolean isActivePreemptEmergency(TrafficSignalProgrammedPhasePlan plan) {
    if (preemptStage == PreemptStage.NONE || activePreemptIndex < 0
        || activePreemptIndex >= plan.getPreempts().size()) {
      return false;
    }
    return plan.getPreempts().get(activePreemptIndex).getType()
        == TrafficSignalPreemptType.EMERGENCY;
  }

  private boolean isPreemptCalled(TrafficSignalPreempt preempt) {
    if (preempt.isTriggerOnDetectors()) {
      TrafficSignalSensorSummary summary = summaryForCircuit(preempt.getTriggerCircuitIndex());
      return summary != null && summary.getPreemptDetectorCalls() > 0;
    }
    return zoneCount(preempt.getTriggerCircuitIndex(), preempt.getTriggerMovement()) > 0;
  }

  private TrafficSignalPhase buildPreemptPhase(World world, TrafficSignalProgrammedPhasePlan plan,
      TrafficSignalControllerCircuits circuits, TrafficSignalControllerOverlaps overlaps, long now) {
    TrafficSignalPreempt active = plan.getPreempts().get(activePreemptIndex);
    long elapsed = now - preemptStageStart;
    VehInterval clearing = elapsed < preemptYellow ? VehInterval.YELLOW : VehInterval.RED;
    List<ServedMovement> served;
    int[] upcoming;
    switch (preemptStage) {
      case ENTER: {
        // Whatever was green clears yellow -> red while any movement the first stage serves
        // continues green. Ped heads that were in WALK/FDW flash don't-walk through the entry
        // (a truncated clearance — MUTCD 4D.27 permits shortening it on entry to preemption —
        // rather than snapping straight to don't-walk).
        served = new ArrayList<>();
        for (int n : preemptContinuePhases) {
          served.add(new ServedMovement(n, VehInterval.GREEN,
              preemptPedClearPhases.contains(n) ? PedInterval.FDW : PedInterval.NONE));
        }
        for (int n : preemptClearPhases) {
          served.add(new ServedMovement(n, clearing,
              preemptPedClearPhases.contains(n) ? PedInterval.FDW : PedInterval.NONE));
        }
        // A -GRN/YEL overlap whose modifier the first stage brings up clears here, beside its
        // parent if that continues, so it is never green when the modifier greens.
        upcoming = active.getTrackClearPhases().length > 0
            ? active.getTrackClearPhases() : active.getDwellPhases();
        break;
      }
      case TRACK_CLEAR:
        served = movements(active.getTrackClearPhases(), VehInterval.GREEN);
        upcoming = active.getDwellPhases();
        break;
      case TRACK_EXIT: {
        served = new ArrayList<>();
        for (int n : trackClearContinuingPhases(active)) {
          served.add(new ServedMovement(n, VehInterval.GREEN, PedInterval.NONE));
        }
        for (int n : trackClearOnlyPhases(active)) {
          served.add(new ServedMovement(n, clearing, PedInterval.NONE));
        }
        upcoming = active.getDwellPhases();
        break;
      }
      case DWELL:
        served = movements(active.getDwellPhases(), VehInterval.GREEN);
        upcoming = null;
        break;
      case EXIT:
      default:
        served = movements(active.getDwellPhases(), clearing);
        upcoming = null;
        break;
    }
    pruneFlashingLefts(plan, served);
    return AdvancedPhaseBuilder.buildForMovements(world, plan, circuits, overlaps, served, active,
        upcoming, preemptFlashingLefts, preemptFlashingOverlaps, overlapOff);
  }

  /** Each of {@code phaseNumbers} served at {@code interval}, with no pedestrian interval. */
  private static List<ServedMovement> movements(int[] phaseNumbers, VehInterval interval) {
    List<ServedMovement> list = new ArrayList<>(phaseNumbers.length);
    for (int n : phaseNumbers) {
      list.add(new ServedMovement(n, interval, PedInterval.NONE));
    }
    return list;
  }

  private static List<Integer> toPhaseList(int[] phaseNumbers) {
    List<Integer> list = new ArrayList<>(phaseNumbers.length);
    for (int n : phaseNumbers) {
      list.add(n);
    }
    return list;
  }

  // endregion

  // region: Display

  private ServedMovement describe(RingRuntime ring, TrafficSignalProgrammedPhasePlan plan,
      long now) {
    if (ring.activePhase == 0) {
      return null;
    }
    PedInterval ped = PedInterval.NONE;
    boolean redAmber = ring.raActive && !ring.delayActive && ring.interval == VehInterval.GREEN;
    if (redAmber && ring.pedServing && ring.raDefersWalk) {
      // No leading walk: the walk waits for the green.
      ped = PedInterval.DONT_WALK;
    } else if (ring.pedServing && ring.interval == VehInterval.GREEN) {
      TrafficSignalProgrammedPhase phase = plan.getPhase(ring.activePhase);
      if (phase != null) {
        if (ring.resting && phase.isRestInWalk()) {
          // Rest in Walk: the WALK is held for as long as the controller rests here.
          ped = PedInterval.WALK;
        } else {
          long pedElapsed = now - ring.pedStart;
          if (pedElapsed < ring.walkHold) {
            ped = PedInterval.WALK;
          } else if (pedElapsed < ring.walkHold + phase.getPedClear()) {
            ped = PedInterval.FDW;
          } else {
            ped = PedInterval.DONT_WALK;
          }
        }
      }
    }
    // During delayed green the vehicle is held red even though the ring interval is internally
    // GREEN; the leading ped walk (computed above as WALK, since walkHold >= the delay) shows.
    // Red+amber is likewise red, flagged so the heads light their amber beside it.
    VehInterval veh = ring.delayActive || redAmber ? VehInterval.RED : ring.interval;
    boolean flashingGreen = ring.gfActive && veh == VehInterval.GREEN;
    return new ServedMovement(ring.activePhase, veh, ped, ring.delayActive && ring.queueJump,
        redAmber, flashingGreen);
  }

  // endregion
}
