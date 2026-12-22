package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Speed;
import net.minecraft.util.EnumFacing;

/**
 * The belt's arithmetic, world-free: how fast a run carries a rider and what to add to the
 * rider's motion each tick to get there.
 *
 * <p><b>Speed.</b> A run's {@link Speed}: slow 0.4 m/s, normal ({@link #SPEED}, 0.025 blocks a
 * tick) 0.5 m/s, the speed of a real escalator, fast 0.65 m/s, a real moving walk's, and express
 * 0.9 m/s for walkways only. Each speed's step texture scrolls a pixel a frame with its frame
 * times set to the same speed (normal: eight frames held 2 and 3 ticks in turn, 8 px every 20
 * ticks), so a rider standing still keeps pace with the steps.</p>
 *
 * <p><b>Why motion, not position.</b> A rider is carried by adding to its motion before it moves
 * ({@code LivingUpdateEvent} runs ahead of {@code travel}), never by moving it: a position change
 * made there lands before the game takes the previous position for drawing, so the belt's share
 * would show as a jump every tick. Motion goes through the ordinary move, which interpolates,
 * collides, climbs the incline's pixel-high steps with the rider's own step height, and keeps the
 * rider's own walking on top: walking with the belt is faster, against it slower, and sneaking
 * still rides.</p>
 *
 * <p>Ground friction keeps {@code f = slipperiness * 0.91} of the motion each tick, so adding
 * {@code v} a tick settles at a displacement of {@code v / (1 - f)} a tick. Adding
 * {@code SPEED * (1 - f)} therefore settles at exactly {@link #SPEED} ({@link #push}), and a rider
 * stepping off onto a landing coasts for a tick or two, as off a real one.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public final class EscalatorMotion {

  /** The normal belt speed along the run, blocks a tick (0.5 m/s). */
  public static final double SPEED = Speed.NORMAL.blocksPerTick();
  /** What the game keeps of an entity's motion a tick, off the ground and on top of slipperiness. */
  public static final double AIR_DRAG = 0.91;

  private EscalatorMotion() {
  }

  /** The friction kept a tick on a block of this slipperiness (vanilla's 0.6 for most). */
  public static double friction(double slipperiness) {
    return slipperiness * AIR_DRAG;
  }

  /**
   * What to add to a rider's x and z motion this tick on a cell climbing {@code facing} and moving
   * {@code motion}, given the ground friction: zero for a landing or a stopped run.
   */
  public static double[] push(EnumFacing facing, RunMotion motion, double friction) {
    return push(facing, motion, friction, Speed.NORMAL);
  }

  /** {@link #push(EnumFacing, RunMotion, double)} for a run at {@code speed}. */
  public static double[] push(EnumFacing facing, RunMotion motion, double friction,
      Speed speed) {
    int sign = motion.sign();
    if (sign == 0) {
      return new double[]{0, 0};
    }
    double v = speed.blocksPerTick() * (1 - friction) * sign;
    return new double[]{facing.getXOffset() * v, facing.getZOffset() * v};
  }

  /**
   * The displacement a tick after {@code ticks} ticks of the push, for a rider that starts at rest
   * and does nothing itself: the game's own update (add, move, keep {@code friction}).
   */
  public static double settle(double friction, int ticks) {
    return settle(friction, ticks, Speed.NORMAL);
  }

  /** {@link #settle(double, int)} for a run at {@code speed}. */
  public static double settle(double friction, int ticks, Speed speed) {
    double add = speed.blocksPerTick() * (1 - friction);
    double motion = 0;
    double moved = 0;
    for (int t = 0; t < ticks; t++) {
      motion += add;
      moved = motion;
      motion *= friction;
    }
    return moved;
  }
}
