package com.micatechnologies.minecraft.csm.technology.radio;

import java.util.List;

/**
 * How well one radio hears another: a signal from 0 (nothing gets through) to 1 (right beside
 * it). Pure arithmetic on positions, so it is tested without a world.
 *
 * <p>Radio to radio, the signal falls off straight with distance to nothing at the pair's range
 * (the mean of the two radios' ranges: a better set hears further and is heard further). Through
 * the repeaters, when both radios use them, the signal is the weaker of the two legs: the
 * talking radio to the repeater that hears it best, and the repeater that reaches the listening
 * radio best back to it. All the repeaters in a dimension are linked, so the two legs may be on
 * different towers across the city. The better of the two paths is what is heard.</p>
 *
 * @since 2026.12
 */
public final class RadioCoverage {

  /** A repeater, as coverage needs it: where it is and how far it reaches. */
  public static final class Site {

    final double x;
    final double y;
    final double z;
    final double range;

    public Site(double x, double y, double z, double range) {
      this.x = x;
      this.y = y;
      this.z = z;
      this.range = range;
    }
  }

  private RadioCoverage() {
  }

  /** The signal over a distance at a range: 1 at the radio, 0 at the range and beyond. */
  public static double falloff(double distance, double range) {
    if (range <= 0) {
      return 0;
    }
    return Math.max(0, 1 - distance / range);
  }

  private static double distance(double ax, double ay, double az, double bx, double by,
      double bz) {
    double dx = ax - bx;
    double dy = ay - by;
    double dz = az - bz;
    return Math.sqrt(dx * dx + dy * dy + dz * dz);
  }

  /**
   * The repeater heard best at a place.
   *
   * @return its place in the list, or -1 when none reaches it
   */
  public static int best(double[] at, List<Site> repeaters) {
    int best = -1;
    double most = 0;
    for (int i = 0; i < repeaters.size(); i++) {
      double signal = siteSignal(at, repeaters.get(i));
      if (signal > most) {
        most = signal;
        best = i;
      }
    }
    return best;
  }

  /** The signal between a place and a repeater. */
  public static double siteSignal(double[] at, Site site) {
    return falloff(distance(at[0], at[1], at[2], site.x, site.y, site.z), site.range);
  }

  /** The signal of the repeater heard best at a place: 0 when none reaches it. */
  public static double repeaterSignal(double[] at, List<Site> repeaters) {
    int best = best(at, repeaters);
    return best < 0 ? 0 : siteSignal(at, repeaters.get(best));
  }

  /**
   * The signal from a talking radio at a listening one.
   *
   * @param tx        the talking radio's position
   * @param txRange   its range, in blocks
   * @param rx        the listening radio's position
   * @param rxRange   its range, in blocks
   * @param repeaters the dimension's repeaters, or an empty list
   * @param viaSites  whether both radios use repeaters
   *
   * @return the signal, 0 to 1
   */
  public static double signal(double[] tx, double txRange, double[] rx, double rxRange,
      List<Site> repeaters, boolean viaSites) {
    double direct = falloff(distance(tx[0], tx[1], tx[2], rx[0], rx[1], rx[2]),
        (txRange + rxRange) / 2);
    if (!viaSites || repeaters.isEmpty()) {
      return direct;
    }
    return Math.max(direct,
        Math.min(repeaterSignal(tx, repeaters), repeaterSignal(rx, repeaters)));
  }
}
