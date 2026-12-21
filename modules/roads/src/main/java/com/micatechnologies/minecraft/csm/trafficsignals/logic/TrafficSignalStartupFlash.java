package com.micatechnologies.minecraft.csm.trafficsignals.logic;

/**
 * What a controller does when its power comes back, and how it leaves flash for steady operation
 * whenever it does: the decisions, kept apart from the tile entity so they can be tested without
 * a world.
 *
 * <p><b>Start-up flash.</b> A real cabinet does not come back from an outage showing whatever it
 * was showing when the lights went out. It flashes for a few seconds -- long enough for a driver
 * who was treating the dark intersection as an all-way stop to see that it is alive again -- and
 * then begins its cycle from the start. {@link #DURATION_TICKS} is that flash; NEMA controllers
 * call the setting start-up flash time. It runs in the cabinet's configured flash, yellow-red or
 * all-red, because that is how the cabinet is wired to flash whatever the reason.</p>
 *
 * <p><b>Leaving flash.</b> MUTCD Section 4D.31 gives the two ways a signal may go from flashing
 * to steady operation, by what it was flashing:</p>
 *
 * <ul>
 *   <li>from <em>yellow-red</em> flash, at the beginning of the major street green: the main
 *       street's flashing yellow becomes green and the side street's flashing red becomes steady
 *       red, with nothing in between. An all-red interval here would turn a flashing yellow --
 *       which drivers are rolling through -- into a red with no yellow change interval before
 *       it;</li>
 *   <li>from <em>all-red</em> flash, to steady red on every approach, then the greens. Everyone
 *       is already stopped, so the steady all-red costs nothing and marks the change.</li>
 * </ul>
 *
 * <p>Either way the main street is served first. In NORMAL mode that is circuit 1, the primary
 * circuit by convention everywhere in the controller; in ADVANCED it is the phases the ring
 * engine rests on, the coordinated ones.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public final class TrafficSignalStartupFlash {

  /**
   * How long a controller flashes after its power returns: five seconds, five flashes at the
   * flash mode's one-second cycle. Short beside a real cabinet's ten or so, because a player is
   * standing there watching it.
   */
  public static final long DURATION_TICKS = 100L;

  private TrafficSignalStartupFlash() {
  }

  /**
   * Whether a controller configured for {@code mode} flashes when its power returns. The modes
   * that run an intersection or a crossing do. A ramp meter, a detection-driven warning system
   * and a controller switched off do not: flashing a wrong-way or overheight warning at nobody
   * is a false alarm, and those modes are simply repainted.
   *
   * @param mode the configured mode
   *
   * @return whether it has a start-up flash
   */
  public static boolean appliesTo(TrafficSignalControllerMode mode) {
    return mode == TrafficSignalControllerMode.NORMAL
        || mode == TrafficSignalControllerMode.ADVANCED
        || mode == TrafficSignalControllerMode.REQUESTABLE;
  }

  /**
   * The world tick a start-up flash beginning now runs until, or 0 for a mode that has none.
   *
   * @param mode the configured mode
   * @param now  the world's total time
   *
   * @return the tick it ends on, 0 for none
   */
  public static long armedUntil(TrafficSignalControllerMode mode, long now) {
    return appliesTo(mode) ? now + DURATION_TICKS : 0L;
  }

  /**
   * Whether a restart of a running NORMAL or ADVANCED controller has to go through the start-up
   * flash: the controller is, and stays, in that operation and its heads show a phase. A reset
   * forgets the phase on display. In ADVANCED a new ring engine starts on its own first phases
   * whatever is showing, so a restart over a live display (a controller reset from a panel edit,
   * a link or unlink, a retiming or a rebuilt phase cache) took heads from green straight to red
   * and brought the conflicting movement up in the same tick. NORMAL put its all-red up on the
   * next tick: nothing conflicting came up, but a green still went to red with no yellow.
   * Flashing first, as when the power returns, and then coming up on the main street never shows
   * either.
   *
   * <p>A chunk load is not a restart and does not flash ({@link #adoptsOnChunkLoad}). A mode
   * change, a fault and a power loss are not restarts of a running controller either and keep
   * their own behaviour: the operating mode is a different one, or the controller is faulted, by
   * the time they reset it. A controller with nothing on display (dark, or just out of flash)
   * starts as before.</p>
   *
   * @param configured   the configured mode
   * @param operating    the operating mode, as it will be after the restart
   * @param faulted      whether the controller is in a fault state
   * @param showingPhase whether a phase is on display
   *
   * @return whether the controller flashes before the new engine starts
   *
   * @since 2026.12
   */
  public static boolean restartsThroughFlash(TrafficSignalControllerMode configured,
      TrafficSignalControllerMode operating, boolean faulted, boolean showingPhase) {
    return (configured == TrafficSignalControllerMode.ADVANCED
        || configured == TrafficSignalControllerMode.NORMAL)
        && operating == configured && !faulted && showingPhase;
  }

  /**
   * Whether a chunk load of an ADVANCED controller takes over from the phase on display without
   * flashing. The phase on display comes back from NBT but the ring engine does not, so a new
   * engine is built for it: one that adopts the ring stage saved with the phase
   * ({@code RingBarrierState.beginAdopting}), so nothing on the street changes, or, when that
   * cannot be done (no saved stage, a plan that cannot run it, heads that disagree with the
   * display, or a first output that would not reproduce it), one that clears from the display
   * through yellow and all red and comes up on the rest phases
   * ({@code RingBarrierState.beginAfter}). A chunk load is not a restart: nobody touched the
   * program, so it does not go through the start-up flash. NORMAL saves all it runs on and
   * carries on as before.
   *
   * @param configured   the configured mode
   * @param operating    the operating mode
   * @param faulted      whether the controller is in a fault state
   * @param showingPhase whether a phase is on display
   *
   * @return whether the chunk load takes over from the display
   *
   * @since 2026.12
   */
  public static boolean adoptsOnChunkLoad(TrafficSignalControllerMode configured,
      TrafficSignalControllerMode operating, boolean faulted, boolean showingPhase) {
    return configured == TrafficSignalControllerMode.ADVANCED
        && operating == TrafficSignalControllerMode.ADVANCED && !faulted && showingPhase;
  }

  /**
   * Whether a start-up flash is still running.
   *
   * @param until what {@link #armedUntil} returned, 0 for none
   * @param now   the world's total time
   *
   * @return whether the controller should still be flashing
   */
  public static boolean isActive(long until, long now) {
    return until > 0L && now < until;
  }

  /**
   * Whether a change of operating mode is one that begins steady operation on the main street's
   * green, skipping NORMAL mode's opening all-red interval: leaving yellow-red flash, per MUTCD
   * 4D.31. ADVANCED has no opening all-red to skip, so there the question is only which phases
   * come up first, and the answer is the same for both kinds of flash.
   *
   * @param leaving     the operating mode being left
   * @param entering    the operating mode being entered
   * @param allRedFlash whether the cabinet flashes all-red rather than yellow-red
   *
   * @return whether steady operation begins on the main street's green
   */
  public static boolean resumesOnPrimaryGreen(TrafficSignalControllerMode leaving,
      TrafficSignalControllerMode entering, boolean allRedFlash) {
    if (leaving != TrafficSignalControllerMode.FLASH) {
      return false;
    }
    if (entering == TrafficSignalControllerMode.ADVANCED) {
      return true;
    }
    return entering == TrafficSignalControllerMode.NORMAL && !allRedFlash;
  }
}
