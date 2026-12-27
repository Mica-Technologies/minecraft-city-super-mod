package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The full {@code ADVANCED}-mode program: the 8 NEMA {@link TrafficSignalProgrammedPhase}s, the
 * per-ring phase sequence (so lead/lag lefts are configurable), the {@link
 * TrafficSignalCoordinationPlan} (one per time-of-day slot), and the
 * {@link TrafficSignalPreempt} table.
 *
 * <p>The standard dual-ring structure is the textbook 8-phase layout:
 *
 * <pre>
 *         BARRIER A          BARRIER B
 *  Ring 1 | p1   p2     |   p3   p4
 *  Ring 2 | p5   p6     |   p7   p8
 * </pre>
 *
 * Even phases (2,4,6,8) default to {@code THROUGH}; odd phases (1,3,5,7) default to
 * {@code PROTECTED_LEFT}. Phases are unassigned (circuit -1, disabled) until the operator maps them
 * to circuits — either by hand or via the "Load Standard 8-Phase" auto-template (added in the
 * actuated-core milestone).
 *
 * @author Mica Technologies
 * @since 2026.6
 */
public class TrafficSignalProgrammedPhasePlan {

  /** Number of NEMA phases supported (standard dual-ring). */
  public static final int PHASE_COUNT = 8;

  /** Standard ring 1 phase numbers. */
  public static final int[] DEFAULT_RING_1 = {1, 2, 3, 4};
  /** Standard ring 2 phase numbers. */
  public static final int[] DEFAULT_RING_2 = {5, 6, 7, 8};

  private static final String K_PHASES = "ph";
  private static final String K_RING_1 = "r1";
  private static final String K_RING_2 = "r2";
  private static final String K_COORDINATION = "co";
  private static final String K_PATTERNS = "cop";
  private static final String K_SCHEDULE = "cos";
  private static final String K_PATTERNS_ENABLED = "coe";
  /** The manual pattern, stored as slot + 1 so that an absent key reads as "none". */
  private static final String K_MANUAL_PATTERN = "cpm";
  /** The pattern a linked switch selects, stored as slot + 1 (0 = switches ignored). */
  private static final String K_SWITCH_PATTERN = "cps";
  /** Whether a coordinated pattern change is taken at the next barrier; absent = cycle end. */
  private static final String K_CHANGE_AT_BARRIER = "cpb";
  private static final String K_PRIORITY = "pri";
  private static final String K_PREEMPTS = "pe";
  private static final String K_OVERLAPS = "ov";

  private final List<TrafficSignalProgrammedPhase> phases;
  private int[] ring1Sequence;
  private int[] ring2Sequence;
  /**
   * The coordination patterns, indexed by {@link TrafficTimeOfDaySchedule} slot. Slot 0 is the
   * plan a controller has always had — a controller saved before patterns existed reads its one
   * plan into slot 0 and, with {@link #timeOfDayPatterns} off, behaves exactly as it did.
   */
  private final TrafficSignalCoordinationPlan[] patterns =
      new TrafficSignalCoordinationPlan[TrafficTimeOfDaySchedule.SLOT_COUNT];
  private final TrafficTimeOfDaySchedule coordinationSchedule = new TrafficTimeOfDaySchedule();
  private boolean timeOfDayPatterns = false;
  /**
   * A pattern held by hand, over whatever the clock selects, or
   * {@link TrafficSignalPatternSelect#NONE}. See {@link TrafficSignalPatternSelect}.
   */
  private int manualPatternSlot = TrafficSignalPatternSelect.NONE;
  /**
   * The pattern a pattern select switch linked to the controller selects while it is on, or
   * {@link TrafficSignalPatternSelect#NONE} to ignore switches.
   */
  private int switchPatternSlot = TrafficSignalPatternSelect.DEFAULT_SWITCH_SLOT;
  private boolean patternChangeAtBarrier = false;
  /**
   * The transit priority plans, one per bus movement served (one per direction on a corridor
   * with buses both ways). Never empty: entry 0 is the plan a controller has always had.
   */
  private final List<TrafficSignalPriorityPlan> priorities = new ArrayList<>();
  private final List<TrafficSignalPreempt> preempts;
  private final List<TrafficSignalProgrammedOverlap> vehicleOverlaps;

  private TrafficSignalProgrammedPhasePlan(List<TrafficSignalProgrammedPhase> phases,
      int[] ring1Sequence, int[] ring2Sequence, TrafficSignalCoordinationPlan coordination,
      List<TrafficSignalPreempt> preempts, List<TrafficSignalProgrammedOverlap> vehicleOverlaps) {
    this.phases = phases;
    this.ring1Sequence = ring1Sequence;
    this.ring2Sequence = ring2Sequence;
    this.patterns[0] = coordination;
    for (int slot = 1; slot < patterns.length; slot++) {
      this.patterns[slot] = new TrafficSignalCoordinationPlan();
    }
    this.preempts = preempts;
    this.vehicleOverlaps = vehicleOverlaps;
  }

  /**
   * Builds a fresh plan with the standard 8-phase dual-ring structure, every phase unassigned and
   * disabled. The operator (or the auto-template) fills in circuit assignments afterward.
   *
   * @return a new default plan.
   */
  public static TrafficSignalProgrammedPhasePlan createDefault() {
    List<TrafficSignalProgrammedPhase> phases = new ArrayList<>(PHASE_COUNT);
    for (int n = 1; n <= PHASE_COUNT; n++) {
      int ring = n <= 4 ? 1 : 2;
      // Barrier A holds {1,2,5,6}; barrier B holds {3,4,7,8}.
      int withinRing = ((n - 1) % 4); // 0..3
      int barrier = withinRing < 2 ? 0 : 1;
      TrafficSignalProgrammedPhase phase = new TrafficSignalProgrammedPhase(n, ring, barrier);
      // Even = through, odd = protected left (standard NEMA convention).
      phase.setMovement(n % 2 == 0
          ? TrafficSignalPhaseMovement.THROUGH
          : TrafficSignalPhaseMovement.PROTECTED_LEFT);
      phases.add(phase);
    }
    return new TrafficSignalProgrammedPhasePlan(phases, DEFAULT_RING_1.clone(),
        DEFAULT_RING_2.clone(), new TrafficSignalCoordinationPlan(), new ArrayList<>(),
        new ArrayList<>());
  }

  // region: Accessors

  public List<TrafficSignalProgrammedPhase> getPhases() {
    return phases;
  }

  /** The ring (1 or 2) whose sequence contains {@code phaseNumber}, or 0 if neither does. */
  private int ringContaining(int phaseNumber) {
    for (int ring = 1; ring <= 2; ring++) {
      for (int n : getRingSequence(ring)) {
        if (n == phaseNumber) {
          return ring;
        }
      }
    }
    return 0;
  }

  /**
   * @param phaseNumber the 1-based NEMA phase number
   *
   * @return the phase with that number, or {@code null} if not present.
   */
  public TrafficSignalProgrammedPhase getPhase(int phaseNumber) {
    for (TrafficSignalProgrammedPhase p : phases) {
      if (p.getPhaseNumber() == phaseNumber) {
        return p;
      }
    }
    return null;
  }

  /**
   * Whether an active phase serves the {@link TrafficSignalPhaseMovement#PROTECTED} (bus/train/
   * bike lane) movement on a circuit. When one does, that circuit's protected heads and protected
   * zone belong to it alone; when none does, the circuit's left phase carries them, as every plan
   * did before the movement existed.
   *
   * @param circuitIndex the circuit index
   *
   * @return {@code true} if an active PROTECTED phase is assigned to that circuit
   */
  public boolean hasProtectedPhaseFor(int circuitIndex) {
    return getProtectedPhaseFor(circuitIndex) != null;
  }

  /**
   * @param circuitIndex the circuit index
   *
   * @return the lowest-numbered active {@link TrafficSignalPhaseMovement#PROTECTED} phase on that
   *     circuit, or {@code null} if there is none
   */
  public TrafficSignalProgrammedPhase getProtectedPhaseFor(int circuitIndex) {
    for (TrafficSignalProgrammedPhase p : phases) {
      if (p.isActive() && p.getCircuitIndex() == circuitIndex
          && p.getMovement() == TrafficSignalPhaseMovement.PROTECTED) {
        return p;
      }
    }
    return null;
  }

  public int[] getRing1Sequence() {
    return ring1Sequence;
  }

  public void setRing1Sequence(int[] ring1Sequence) {
    this.ring1Sequence = ring1Sequence == null ? new int[0] : ring1Sequence;
  }

  public int[] getRing2Sequence() {
    return ring2Sequence;
  }

  public void setRing2Sequence(int[] ring2Sequence) {
    this.ring2Sequence = ring2Sequence == null ? new int[0] : ring2Sequence;
  }

  /**
   * @param ring the ring number (1 or 2)
   *
   * @return that ring's phase sequence (defensive: ring 2 for 2, otherwise ring 1).
   */
  public int[] getRingSequence(int ring) {
    return ring == 2 ? ring2Sequence : ring1Sequence;
  }

  /**
   * The coordination pattern for one time-of-day slot.
   *
   * @param slot the slot index; clamped rather than throwing, because it arrives from NBT and
   *             from configuration packets
   *
   * @return that slot's pattern
   */
  public TrafficSignalCoordinationPlan getCoordination(int slot) {
    if (slot < 0) {
      return patterns[0];
    }
    return patterns[slot >= patterns.length ? patterns.length - 1 : slot];
  }

  /**
   * Whether phases {@code a} and {@code b} must never time together: either lists the other in
   * its exclusions ({@link TrafficSignalProgrammedPhase#getExclusionMask()}), so one entry is
   * enough to bar the pair.
   *
   * @param a a phase number
   * @param b another phase number
   *
   * @return true if the pair is barred
   */
  public boolean excludes(int a, int b) {
    if (a == b) {
      return false;
    }
    TrafficSignalProgrammedPhase pa = getPhase(a);
    TrafficSignalProgrammedPhase pb = getPhase(b);
    return (pa != null && pa.excludes(b)) || (pb != null && pb.excludes(a));
  }

  /** The first barred pair in {@code phaseNumbers} as "a and b", or null if there is none. */
  private String excludedPairIn(int[] phaseNumbers) {
    if (phaseNumbers == null) {
      return null;
    }
    for (int i = 0; i < phaseNumbers.length; i++) {
      for (int j = i + 1; j < phaseNumbers.length; j++) {
        if (excludes(phaseNumbers[i], phaseNumbers[j])) {
          return phaseNumbers[i] + " and " + phaseNumbers[j];
        }
      }
    }
    return null;
  }

  /** The most transit priority plans a controller holds. */
  public static final int MAX_PRIORITY_PLANS = 4;

  /**
   * The most programmed overlaps a controller holds. The whole program is sent to every player
   * near the controller, so its lists must have a size limit; this is well above any real junction.
   */
  public static final int MAX_OVERLAPS = 32;

  /** The most preempts a controller holds; limited for the reason {@link #MAX_OVERLAPS} is. */
  public static final int MAX_PREEMPTS = 32;

  /**
   * Transit signal priority: green extension and early return, distinct from a preempt. The
   * first plan; see {@link #getPriority(int)} for the others.
   */
  public TrafficSignalPriorityPlan getPriority() {
    return getPriority(0);
  }

  /**
   * One transit priority plan, created (disabled) if it does not exist yet.
   *
   * @param index the plan, clamped to 0..{@link #MAX_PRIORITY_PLANS} - 1, because it arrives from
   *              configuration packets
   *
   * @return that plan
   */
  public TrafficSignalPriorityPlan getPriority(int index) {
    int i = Math.max(0, Math.min(MAX_PRIORITY_PLANS - 1, index));
    while (priorities.size() <= i) {
      priorities.add(new TrafficSignalPriorityPlan());
    }
    return priorities.get(i);
  }

  /** Every transit priority plan, in order; at least one. */
  public List<TrafficSignalPriorityPlan> getPriorities() {
    getPriority(0);
    return priorities;
  }

  /** The time-of-day table that chooses between the patterns. */
  public TrafficTimeOfDaySchedule getCoordinationSchedule() {
    return coordinationSchedule;
  }

  /** Whether this controller runs a time-of-day table at all, or just its one plan. */
  public boolean isTimeOfDayPatterns() {
    return timeOfDayPatterns;
  }

  public void setTimeOfDayPatterns(boolean timeOfDayPatterns) {
    this.timeOfDayPatterns = timeOfDayPatterns;
  }

  /**
   * Which pattern the clock says should be running.
   *
   * <p>This is only ever the <em>wanted</em> pattern. Adopting it is the ring engine's business,
   * and it does so at a cycle boundary — a pattern with a different cycle length taken up
   * mid-cycle would move every force-off point under the engine's feet.</p>
   *
   * @param world the world to read the clock from
   *
   * @return the slot index the schedule selects, or 0 when patterns are off
   */
  public int getScheduledCoordinationSlot(World world) {
    return timeOfDayPatterns ? coordinationSchedule.getActiveSlot(world) : 0;
  }

  /** The pattern held by hand, or {@link TrafficSignalPatternSelect#NONE}. */
  public int getManualPatternSlot() {
    return manualPatternSlot;
  }

  /**
   * Holds a pattern by hand, or lets go of it.
   *
   * @param slot the slot to hold; anything that is not a slot means none
   */
  public void setManualPatternSlot(int slot) {
    this.manualPatternSlot = TrafficSignalPatternSelect.normalize(slot);
  }

  /**
   * Whether a coordinated controller takes a wanted pattern up at its next barrier instead of
   * waiting for the running cycle to end. Off by default, which is how every controller behaved
   * before the setting existed. See {@code RingBarrierState.nextCoordinationSlot}.
   *
   * @return {@code true} to change at the next barrier
   */
  public boolean isPatternChangeAtBarrier() {
    return patternChangeAtBarrier;
  }

  public void setPatternChangeAtBarrier(boolean patternChangeAtBarrier) {
    this.patternChangeAtBarrier = patternChangeAtBarrier;
  }

  /** The pattern a linked switch selects, or {@link TrafficSignalPatternSelect#NONE}. */
  public int getSwitchPatternSlot() {
    return switchPatternSlot;
  }

  /**
   * Sets the pattern a linked pattern select switch selects while it is on.
   *
   * @param slot the slot; anything that is not a slot makes the controller ignore switches
   */
  public void setSwitchPatternSlot(int slot) {
    this.switchPatternSlot = TrafficSignalPatternSelect.normalize(slot);
  }

  /**
   * Which pattern should be running: a linked switch's, the manual one, or the clock's, in that
   * order ({@link TrafficSignalPatternSelect}). Like {@link #getScheduledCoordinationSlot}, this
   * is only the <em>wanted</em> pattern; the ring engine adopts it at a cycle boundary.
   *
   * @param world    the world to read the clock from
   * @param switchOn whether a pattern select switch linked to the controller is on
   *
   * @return the slot index wanted
   */
  public int getWantedCoordinationSlot(World world, boolean switchOn) {
    return TrafficSignalPatternSelect.slot(getScheduledCoordinationSlot(world), manualPatternSlot,
        switchPatternSlot, switchOn);
  }

  /**
   * Who chose {@link #getWantedCoordinationSlot}.
   *
   * @param switchOn whether a pattern select switch linked to the controller is on
   *
   * @return the switch, the manual setting or the clock
   */
  public TrafficSignalPatternSelect.Source getPatternSource(boolean switchOn) {
    return TrafficSignalPatternSelect.source(manualPatternSlot, switchPatternSlot, switchOn);
  }

  /** The base coordination plan (slot 0), which is the only one a non-patterned plan uses. */
  public TrafficSignalCoordinationPlan getCoordination() {
    return patterns[0];
  }

  public List<TrafficSignalPreempt> getPreempts() {
    return preempts;
  }

  public List<TrafficSignalProgrammedOverlap> getVehicleOverlaps() {
    return vehicleOverlaps;
  }

  /**
   * @return the highest circuit index any programmed overlap drives, or -1 with none. The
   *     controller keeps its circuit list at least this long, so an overlap never points past
   *     its end.
   *
   * @since 2026.12
   */
  public int getHighestOverlapCircuitIndex() {
    int highest = -1;
    for (TrafficSignalProgrammedOverlap overlap : vehicleOverlaps) {
      highest = Math.max(highest, overlap.getOutputCircuitIndex());
    }
    return Math.min(highest, TrafficSignalControllerCircuits.MAX_CIRCUIT_INDEX);
  }

  /**
   * @return {@code true} if at least one phase is enabled and assigned to a circuit (i.e. the plan
   *     can actually run).
   */
  public boolean isConfigured() {
    for (TrafficSignalProgrammedPhase p : phases) {
      if (p.isActive()) {
        return true;
      }
    }
    return false;
  }

  /**
   * @return {@code true} if at least one phase carries a {@link TrafficSignalFlashOverride} other
   *     than {@link TrafficSignalFlashOverride#AUTO}, i.e. the controller should build its flash
   *     phases from this plan instead of the legacy circuit-ordinal rule.
   */
  public boolean hasFlashOverrides() {
    for (TrafficSignalProgrammedPhase p : phases) {
      if (p.getFlashOverride().isOverride()) {
        return true;
      }
    }
    return false;
  }

  // endregion

  // region: Auto-template + validation

  /**
   * Auto-assigns the standard 8-phase plan onto the controller's circuits by reading each circuit's
   * through-signal facing. North/South approaches become the major street (through phases 2 &amp; 6)
   * and East/West the minor street (through phases 4 &amp; 8). Lefts follow the FHWA/NEMA pairing —
   * each approach's left shares the ring slot beside the OPPOSING through (2&amp;5, 6&amp;1,
   * 4&amp;7, 8&amp;3 per approach) — so every legal cross-ring combination (e.g. 1+6, 2+5) is a
   * same-approach or dual-left pair and never a conflicting movement. A left phase is enabled only
   * when its circuit actually has protected/left signals.
   *
   * <p>Assumes one circuit per approach (the recommended ADVANCED-mode setup). Circuits beyond the
   * first two of each axis are left unassigned.
   *
   * @param circuits the controller circuits
   * @param world    the world (for reading signal facing)
   */
  public void loadStandardEightPhase(TrafficSignalControllerCircuits circuits, World world) {
    List<Integer> major = new ArrayList<>(); // N/S approaches
    List<Integer> minor = new ArrayList<>(); // E/W approaches
    for (int i = 0; i < circuits.getCircuitCount(); i++) {
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i);
      if (circuit.getThroughSignals().isEmpty()) {
        continue;
      }
      EnumFacing facing = readFacing(world, circuit.getThroughSignals().get(0));
      if (facing == null) {
        continue;
      }
      if (facing.getAxis() == EnumFacing.Axis.Z) {
        major.add(i);
      } else if (facing.getAxis() == EnumFacing.Axis.X) {
        minor.add(i);
      }
    }

    // Clear all assignments first so re-running the template is idempotent. The assignments below
    // only make sense on the standard rings and barriers, so a plan that was given another
    // structure gets the standard one back: on the old one, crossing throughs could share a
    // barrier.
    resetToStandardStructure();
    for (TrafficSignalProgrammedPhase p : phases) {
      p.setCircuitIndex(-1);
      p.setEnabled(false);
      p.setFlashOverride(TrafficSignalFlashOverride.AUTO);
    }

    // Major street: throughs 2/6 with same-approach lefts 5/1 (FHWA pairing); longer max greens.
    // Flash program follows standard practice: major street flashes yellow, minor street red, and
    // every left-turn movement red.
    if (major.size() > 0) {
      assignApproach(circuits, major.get(0), 2, 5, 1200L, TrafficSignalFlashOverride.YELLOW);
    }
    if (major.size() > 1) {
      assignApproach(circuits, major.get(1), 6, 1, 1200L, TrafficSignalFlashOverride.YELLOW);
    }
    // Minor street: throughs 4/8 with same-approach lefts 7/3; shorter max greens.
    if (minor.size() > 0) {
      assignApproach(circuits, minor.get(0), 4, 7, 600L, TrafficSignalFlashOverride.RED);
    }
    if (minor.size() > 1) {
      assignApproach(circuits, minor.get(1), 8, 3, 600L, TrafficSignalFlashOverride.RED);
    }

    // PPLT FYA: pair each protected left with its opposing through (standard NEMA layout) so the
    // left flashes yellow permissively while the opposing through is green. Only enabled when both
    // the left and its opposing through are actually assigned; otherwise protected-only (0).
    int[][] fyaPairs = {{1, 2}, {5, 6}, {3, 4}, {7, 8}};
    for (int[] pair : fyaPairs) {
      TrafficSignalProgrammedPhase left = getPhase(pair[0]);
      TrafficSignalProgrammedPhase opposing = getPhase(pair[1]);
      if (left != null) {
        boolean both = left.isActive() && opposing != null && opposing.isActive();
        left.setPermissivePhase(both ? pair[1] : 0);
      }
    }
  }

  /**
   * Puts back the standard ring sequences and each phase's standard ring, barrier and movement,
   * and clears the phase exclusions. Overlaps, preempts, coordination and priorities are kept.
   */
  private void resetToStandardStructure() {
    ring1Sequence = DEFAULT_RING_1.clone();
    ring2Sequence = DEFAULT_RING_2.clone();
    TrafficSignalProgrammedPhasePlan standard = createDefault();
    for (TrafficSignalProgrammedPhase p : phases) {
      TrafficSignalProgrammedPhase like = standard.getPhase(p.getPhaseNumber());
      if (like != null) {
        p.setRing(like.getRing());
        p.setBarrier(like.getBarrier());
        p.setMovement(like.getMovement());
      }
      p.setExclusionMask(0);
    }
  }

  private void assignApproach(TrafficSignalControllerCircuits circuits, int circuitIndex,
      int throughPhaseNumber, int leftPhaseNumber, long throughMaxGreen,
      TrafficSignalFlashOverride throughFlash) {
    TrafficSignalControllerCircuit circuit = circuits.getCircuit(circuitIndex);
    TrafficSignalProgrammedPhase through = getPhase(throughPhaseNumber);
    if (through != null) {
      through.setCircuitIndex(circuitIndex);
      through.setMovement(TrafficSignalPhaseMovement.THROUGH);
      through.setMaxGreen(throughMaxGreen);
      through.setFlashOverride(throughFlash);
      through.setEnabled(true);
    }
    boolean hasLeft = !circuit.getProtectedSignals().isEmpty()
        || !circuit.getLeftSignals().isEmpty();
    TrafficSignalProgrammedPhase left = getPhase(leftPhaseNumber);
    if (left != null && hasLeft) {
      left.setCircuitIndex(circuitIndex);
      left.setMovement(TrafficSignalPhaseMovement.PROTECTED_LEFT);
      left.setMaxGreen(300L);
      left.setFlashOverride(TrafficSignalFlashOverride.RED);
      left.setEnabled(true);
    }
  }

  private static EnumFacing readFacing(World world, BlockPos pos) {
    if (world == null || !world.isBlockLoaded(pos)) {
      return null;
    }
    IBlockState state = world.getBlockState(pos);
    if (state.getPropertyKeys().contains(AbstractBlockRotatableNSEW.FACING)) {
      return state.getValue(AbstractBlockRotatableNSEW.FACING);
    }
    return null;
  }

  /**
   * Validates the plan against the controller's circuits. Returns a human-readable error message
   * describing the first problem found, or {@code null} if the plan is usable.
   *
   * @param circuits the controller circuits
   *
   * @return the first validation error, or {@code null}
   */
  public String validate(TrafficSignalControllerCircuits circuits) {
    if (!isConfigured()) {
      return "Advanced mode: no phases are enabled/assigned. Map phases to circuits.";
    }
    for (TrafficSignalProgrammedPhase p : phases) {
      if (!p.isEnabled()) {
        continue;
      }
      int ci = p.getCircuitIndex();
      if (ci < 0 || ci >= circuits.getCircuitCount()) {
        return "Phase " + p.getPhaseNumber() + " is enabled but not assigned to a valid circuit.";
      }
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(ci);
      boolean hasSignals;
      switch (p.getMovement()) {
        case THROUGH:
          hasSignals = !circuit.getThroughSignals().isEmpty();
          break;
        case LEFT:
        case PROTECTED_LEFT:
          // The protected heads count only while no PROTECTED phase on the circuit owns them.
          hasSignals = (!circuit.getProtectedSignals().isEmpty() && !hasProtectedPhaseFor(ci))
              || !circuit.getLeftSignals().isEmpty();
          break;
        case RIGHT:
          hasSignals = !circuit.getRightSignals().isEmpty();
          break;
        case PED:
          hasSignals = !circuit.getPedestrianSignals().isEmpty();
          break;
        case PROTECTED:
          hasSignals = !circuit.getProtectedSignals().isEmpty();
          break;
        default:
          hasSignals = false;
          break;
      }
      if (!hasSignals) {
        return "Phase " + p.getPhaseNumber() + " (" + p.getMovement().getName()
            + ") has no matching signals on circuit " + (ci + 1) + ".";
      }
    }
    // PPLT FYA: a left's permissive phase is the through it crosses, which the ring/barrier
    // structure keeps sequential with it. The service path never consults the pair itself, so a
    // permissive phase on the SAME barrier in the OTHER ring — which the rings can serve
    // concurrently — would let the green arrow and the "opposing" through show together.
    for (TrafficSignalProgrammedPhase p : phases) {
      // A PROTECTED (bus/train/bike lane) phase has no FYA, so its permissive field is unused.
      if (!p.isEnabled() || p.getPermissivePhase() <= 0
          || p.getMovement() == TrafficSignalPhaseMovement.PROTECTED) {
        continue;
      }
      TrafficSignalProgrammedPhase perm = getPhase(p.getPermissivePhase());
      if (perm == null || perm.getPhaseNumber() == p.getPhaseNumber()) {
        return "Phase " + p.getPhaseNumber() + "'s FYA permissive phase " + p.getPermissivePhase()
            + " is not another phase.";
      }
      if (perm.isEnabled() && perm.getBarrier() == p.getBarrier()
          && ringContaining(perm.getPhaseNumber()) != ringContaining(p.getPhaseNumber())) {
        return "Phase " + p.getPhaseNumber() + "'s FYA permissive phase " + perm.getPhaseNumber()
            + " runs concurrently with it (same barrier, other ring). The permissive phase must be"
            + " the opposing through the left crosses.";
      }
    }
    // Preempt and overlap circuit references must stay valid too — unlike phases, their demand
    // reads are null-guarded downstream, so a stale index (e.g. after an empty trailing circuit
    // was pruned) would otherwise leave them silently dead instead of faulting loudly.
    for (int i = 0; i < preempts.size(); i++) {
      TrafficSignalPreempt pe = preempts.get(i);
      if (!pe.isActive()) {
        continue;
      }
      int tc = pe.getTriggerCircuitIndex();
      if (tc < 0 || tc >= circuits.getCircuitCount()) {
        return "Preempt " + (i + 1) + " trigger circuit " + (tc + 1) + " is not a valid circuit.";
      }
      if (pe.getTriggerMovement() == TrafficSignalPhaseMovement.PED) {
        return "Preempt " + (i + 1) + " cannot trigger on the pedestrian movement."
            + " Use a vehicle movement.";
      }
      // A preempt serves its phase sets together, outside the rings, so it would show an
      // excluded pair green side by side if one of its sets held both.
      String pair = excludedPairIn(pe.getTrackClearPhases());
      if (pair == null) {
        pair = excludedPairIn(pe.getDwellPhases());
      }
      if (pair == null) {
        pair = excludedPairIn(pe.getExitPhases());
      }
      if (pair != null) {
        return "Preempt " + (i + 1) + " serves phases " + pair
            + " together, but they are excluded from timing together.";
      }
    }
    for (int i = 0; i < vehicleOverlaps.size(); i++) {
      TrafficSignalProgrammedOverlap ov = vehicleOverlaps.get(i);
      if (!ov.isActive()) {
        continue;
      }
      int oc = ov.getOutputCircuitIndex();
      if (oc < 0 || oc >= circuits.getCircuitCount()) {
        return "Overlap " + (i + 1) + " output circuit " + (oc + 1) + " is not a valid circuit.";
      }
    }
    return null;
  }

  /**
   * Finds a mistake in the plan that does not stop it from running, unlike the ones
   * {@link #validate} reports: an enabled phase that is in neither ring's sequence never gets a
   * turn. It is only a warning because {@code validate} faults a running controller, and a plan
   * with this mistake otherwise runs its other phases correctly.
   *
   * @return the first warning, or {@code null}
   *
   * @since 2026.12
   */
  public String findWarning() {
    for (TrafficSignalProgrammedPhase p : phases) {
      if (p.isEnabled() && ringContaining(p.getPhaseNumber()) == 0) {
        return "Phase " + p.getPhaseNumber() + " is enabled but is in neither ring, so it is never"
            + " served.";
      }
    }
    return null;
  }

  // endregion

  // region: NBT

  public NBTTagCompound toNBT() {
    NBTTagCompound c = new NBTTagCompound();
    NBTTagList phaseList = new NBTTagList();
    for (TrafficSignalProgrammedPhase p : phases) {
      phaseList.appendTag(p.toNBT());
    }
    c.setTag(K_PHASES, phaseList);
    c.setIntArray(K_RING_1, ring1Sequence);
    c.setIntArray(K_RING_2, ring2Sequence);
    c.setTag(K_COORDINATION, patterns[0].toNBT());
    NBTTagList preemptList = new NBTTagList();
    for (TrafficSignalPreempt p : preempts) {
      preemptList.appendTag(p.toNBT());
    }
    c.setTag(K_PREEMPTS, preemptList);
    NBTTagList overlapList = new NBTTagList();
    for (TrafficSignalProgrammedOverlap o : vehicleOverlaps) {
      overlapList.appendTag(o.toNBT());
    }
    c.setTag(K_OVERLAPS, overlapList);
    // Slot 0 is already written as K_COORDINATION above, so only 1..3 need storing; a
    // controller that never turns patterns on therefore adds three empty compounds and no more.
    NBTTagList patternList = new NBTTagList();
    for (int slot = 1; slot < patterns.length; slot++) {
      patternList.appendTag(patterns[slot].toNBT());
    }
    c.setTag(K_PATTERNS, patternList);
    c.setTag(K_SCHEDULE, coordinationSchedule.writeNBT(new NBTTagCompound()));
    c.setBoolean(K_PATTERNS_ENABLED, timeOfDayPatterns);
    if (manualPatternSlot != TrafficSignalPatternSelect.NONE) {
      c.setInteger(K_MANUAL_PATTERN, manualPatternSlot + 1);
    }
    if (switchPatternSlot != TrafficSignalPatternSelect.DEFAULT_SWITCH_SLOT) {
      c.setInteger(K_SWITCH_PATTERN, switchPatternSlot + 1);
    }
    if (patternChangeAtBarrier) {
      c.setBoolean(K_CHANGE_AT_BARRIER, true);
    }
    // One plan is written as the single compound it always was, so a world saved here still
    // reads in an older version; several are a list under the same key.
    List<TrafficSignalPriorityPlan> plans = getPriorities();
    int last = plans.size() - 1;
    while (last > 0 && plans.get(last).isDefault()) {
      last--;   // trailing plans the panel created but nobody set up
    }
    if (last == 0) {
      c.setTag(K_PRIORITY, plans.get(0).toNBT());
    } else {
      NBTTagList priorityList = new NBTTagList();
      for (int i = 0; i <= last; i++) {
        priorityList.appendTag(plans.get(i).toNBT());
      }
      c.setTag(K_PRIORITY, priorityList);
    }
    return c;
  }

  public static TrafficSignalProgrammedPhasePlan fromNBT(NBTTagCompound c) {
    List<TrafficSignalProgrammedPhase> phases = new ArrayList<>();
    if (c.hasKey(K_PHASES)) {
      NBTTagList phaseList = c.getTagList(K_PHASES, 10); // 10 = TAG_COMPOUND
      for (int i = 0; i < phaseList.tagCount(); i++) {
        phases.add(TrafficSignalProgrammedPhase.fromNBT(phaseList.getCompoundTagAt(i)));
      }
    }
    // Safety: if a saved plan is missing phases, fall back to the default structure.
    if (phases.isEmpty()) {
      return createDefault();
    }
    int[] ring1 = c.hasKey(K_RING_1) ? c.getIntArray(K_RING_1) : DEFAULT_RING_1.clone();
    int[] ring2 = c.hasKey(K_RING_2) ? c.getIntArray(K_RING_2) : DEFAULT_RING_2.clone();
    TrafficSignalCoordinationPlan coordination = c.hasKey(K_COORDINATION)
        ? TrafficSignalCoordinationPlan.fromNBT(c.getCompoundTag(K_COORDINATION))
        : new TrafficSignalCoordinationPlan();
    List<TrafficSignalPreempt> preempts = new ArrayList<>();
    if (c.hasKey(K_PREEMPTS)) {
      NBTTagList preemptList = c.getTagList(K_PREEMPTS, 10);
      for (int i = 0; i < preemptList.tagCount() && i < MAX_PREEMPTS; i++) {
        preempts.add(TrafficSignalPreempt.fromNBT(preemptList.getCompoundTagAt(i)));
      }
    }
    List<TrafficSignalProgrammedOverlap> overlaps = new ArrayList<>();
    if (c.hasKey(K_OVERLAPS)) {
      NBTTagList overlapList = c.getTagList(K_OVERLAPS, 10);
      for (int i = 0; i < overlapList.tagCount() && i < MAX_OVERLAPS; i++) {
        overlaps.add(TrafficSignalProgrammedOverlap.fromNBT(overlapList.getCompoundTagAt(i)));
      }
    }
    TrafficSignalProgrammedPhasePlan plan = new TrafficSignalProgrammedPhasePlan(phases, ring1,
        ring2, coordination, preempts, overlaps);
    if (c.hasKey(K_PATTERNS)) {
      NBTTagList patternList = c.getTagList(K_PATTERNS, 10);
      for (int i = 0; i < patternList.tagCount() && i + 1 < plan.patterns.length; i++) {
        plan.patterns[i + 1] =
            TrafficSignalCoordinationPlan.fromNBT(patternList.getCompoundTagAt(i));
      }
    }
    if (c.hasKey(K_SCHEDULE)) {
      plan.coordinationSchedule.readNBT(c.getCompoundTag(K_SCHEDULE));
    }
    plan.timeOfDayPatterns = c.getBoolean(K_PATTERNS_ENABLED);
    plan.manualPatternSlot =
        TrafficSignalPatternSelect.normalize(c.getInteger(K_MANUAL_PATTERN) - 1);
    plan.switchPatternSlot = c.hasKey(K_SWITCH_PATTERN)
        ? TrafficSignalPatternSelect.normalize(c.getInteger(K_SWITCH_PATTERN) - 1)
        : TrafficSignalPatternSelect.DEFAULT_SWITCH_SLOT;
    plan.patternChangeAtBarrier = c.getBoolean(K_CHANGE_AT_BARRIER);
    if (c.hasKey(K_PRIORITY, 10)) {
      plan.priorities.add(TrafficSignalPriorityPlan.fromNBT(c.getCompoundTag(K_PRIORITY)));
    } else if (c.hasKey(K_PRIORITY, 9)) {
      NBTTagList priorityList = c.getTagList(K_PRIORITY, 10);
      for (int i = 0; i < priorityList.tagCount() && i < MAX_PRIORITY_PLANS; i++) {
        plan.priorities.add(TrafficSignalPriorityPlan.fromNBT(priorityList.getCompoundTagAt(i)));
      }
    }
    return plan;
  }

  // endregion
}
