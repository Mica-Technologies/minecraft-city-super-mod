package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Balustrade;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Finish;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Kind;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Speed;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Trim;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.util.EnumFacing;

/**
 * A run's options as {@code option=value} words, for {@link CommandEscalator}: read ({@link
 * #parse}) and written ({@link #describe}), so that what {@code info} prints can be given back to
 * {@code build}. World-free.
 *
 * @version 1.0
 * @since 2027.1
 */
final class EscalatorOptionText {

  /** Every option and its values, in the order they are printed and offered. */
  static final Map<String, List<String>> OPTIONS;

  static {
    Map<String, List<String>> m = new LinkedHashMap<>();
    m.put("type", keys(Kind.values(), Kind::key));
    m.put("slope", Arrays.asList("normal", "steep"));
    m.put("width", Arrays.asList("1", "2"));
    m.put("lane2", Arrays.asList("left", "right", "north", "south", "east", "west"));
    m.put("runs", Arrays.asList("up", "down"));
    m.put("speed", keys(Speed.ORDER, Speed::key));
    m.put("redstone", Arrays.asList("stop", "reverse"));
    m.put("balustrade", keys(Balustrade.values(), Balustrade::key));
    m.put("steps", keys(Finish.values(), Finish::key));
    m.put("handrail", keys(Trim.values(), Trim::key));
    OPTIONS = Collections.unmodifiableMap(m);
  }

  private EscalatorOptionText() {
  }

  private static <T> List<String> keys(T[] values, Function<T, String> key) {
    String[] out = new String[values.length];
    for (int i = 0; i < out.length; i++) {
      out[i] = key.apply(values[i]);
    }
    return Collections.unmodifiableList(Arrays.asList(out));
  }

  /**
   * The options {@code words} name, over {@code base} for those left out.
   *
   * @param facing the way the run goes from its first (lower) landing, for a second lane given as a
   *               compass side; {@code null} if the landings do not line up
   * @throws IllegalArgumentException for a word that is not an option, a value it does not take, an
   *                                  option given twice or a combination no run can have; the
   *                                  message says which
   */
  static EscalatorOptions parse(EscalatorOptions base, List<String> words,
      @Nullable EnumFacing facing) {
    EscalatorOptions o = base;
    Set<String> given = new HashSet<>();
    for (String word : words) {
      int eq = word.indexOf('=');
      String name = (eq < 0 ? word : word.substring(0, eq)).toLowerCase(Locale.ROOT);
      String value = eq < 0 ? "" : word.substring(eq + 1).toLowerCase(Locale.ROOT);
      List<String> values = OPTIONS.get(name);
      if (values == null) {
        throw new IllegalArgumentException("\"" + word + "\" is not an option. Options: "
            + String.join(", ", OPTIONS.keySet()) + ", each as option=value.");
      }
      if (!values.contains(value)) {
        throw new IllegalArgumentException(name + " is one of " + String.join(", ", values)
            + (eq < 0 ? ", given as " + name + "=value." : ", not \"" + value + "\"."));
      }
      if (!given.add(name)) {
        throw new IllegalArgumentException(name + " is given twice.");
      }
      o = with(o, name, value, facing);
    }
    if (o.steep() && o.kind() != Kind.ESCALATOR) {
      throw new IllegalArgumentException("Only an escalator can be steep, not a "
          + o.kind().key() + ".");
    }
    if (!o.speed().allowedFor(o.kind())) {
      throw new IllegalArgumentException("Only a walkway or ramp can run at express speed, not an "
          + "escalator.");
    }
    return o;
  }

  private static EscalatorOptions with(EscalatorOptions o, String name, String value,
      @Nullable EnumFacing facing) {
    int i = OPTIONS.get(name).indexOf(value);
    switch (name) {
      case "type":
        return o.withKind(Kind.values()[i]);
      case "slope":
        return o.withSteep(i == 1);
      case "width":
        return o.withTwoLanes(i == 1);
      case "lane2":
        return o.withLaneLeft(left(value, facing));
      case "runs":
        return o.withRunsDown(i == 1);
      case "speed":
        return o.withSpeed(Speed.ORDER[i]);
      case "redstone":
        return o.withRedstoneReverses(i == 1);
      case "balustrade":
        return o.withBalustrade(Balustrade.values()[i]);
      case "steps":
        return o.withFinish(Finish.values()[i]);
      default:
        return o.withTrim(Trim.values()[i]);
    }
  }

  /** Whether the second lane is to the left, looking from the first landing to the second. */
  private static boolean left(String value, @Nullable EnumFacing facing) {
    EnumFacing side = EnumFacing.byName(value);
    if (side == null) {
      return "left".equals(value);
    }
    if (facing != null && side.getAxis() == facing.getAxis()) {
      throw new IllegalArgumentException("This run goes " + facing.getName() + ", so lane2 is "
          + facing.rotateYCCW().getName() + " (left) or " + facing.rotateY().getName()
          + " (right), not " + value + ".");
    }
    // Landings that do not line up are refused for that; which side is then of no matter.
    return facing != null && side == facing.rotateYCCW();
  }

  /** Every option as {@code option=value}, the second lane by compass side. */
  static String describe(EscalatorOptions o, EnumFacing facing) {
    return "type=" + o.kind().key()
        + " slope=" + (o.steep() ? "steep" : "normal")
        + " width=" + (o.twoLanes() ? 2 : 1)
        + " lane2=" + (o.laneLeft() ? facing.rotateYCCW() : facing.rotateY()).getName()
        + " runs=" + (o.runsDown() ? "down" : "up")
        + " speed=" + o.speed().key()
        + " redstone=" + (o.redstoneReverses() ? "reverse" : "stop")
        + " balustrade=" + o.balustrade().key()
        + " steps=" + o.finish().key()
        + " handrail=" + o.trim().key();
  }
}
