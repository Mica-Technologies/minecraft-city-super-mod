package com.micatechnologies.minecraft.csm.signage.flag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * A custom flag: a ground colour and up to {@link #MAX_LAYERS} shapes over it, written as one
 * line a builder can type, paste into a command or save in NBT:
 *
 * <pre>blue;stripe_top:white;circle:#FFCC00</pre>
 *
 * <p>The first part is the ground; each part after it is {@code shape:colour}, painted in order.
 * A colour is one of the sixteen dye names or {@code #RRGGBB}. The shapes are in
 * {@link #SHAPES}, and each is a test of a point on the hung cloth (u across from the observer's
 * left, v down from the rod, both 0..1), so a design is drawn at any size by asking each pixel.
 * Pure Java.</p>
 *
 * @since 2026.12
 */
public final class FlagDesign {

  /** The most shapes a design holds. */
  public static final int MAX_LAYERS = 8;
  /** The longest design, in characters: what the packet and the NBT accept. */
  public static final int MAX_LENGTH = 200;

  /** The cloth's width over its height: every flag hangs 3 wide by 5 high. */
  private static final float ASPECT = 0.6f;

  /** The dye colours by name. */
  private static final Map<String, Integer> COLOURS = new LinkedHashMap<>();

  /** A shape: whether it covers a point of the cloth. */
  private interface Shape {
    boolean covers(float u, float v);
  }

  private static final Map<String, Shape> SHAPE_TABLE = new LinkedHashMap<>();

  static {
    COLOURS.put("white", 0xF4F4F0);
    COLOURS.put("orange", 0xE8791D);
    COLOURS.put("magenta", 0xBE46B4);
    COLOURS.put("light_blue", 0x4FB3E0);
    COLOURS.put("yellow", 0xF8C628);
    COLOURS.put("lime", 0x71BB1A);
    COLOURS.put("pink", 0xEE90AD);
    COLOURS.put("gray", 0x40464A);
    COLOURS.put("silver", 0x9A9D97);
    COLOURS.put("cyan", 0x158A91);
    COLOURS.put("purple", 0x7B2BAD);
    COLOURS.put("blue", 0x2B3F9E);
    COLOURS.put("brown", 0x73472A);
    COLOURS.put("green", 0x2E7B3A);
    COLOURS.put("red", 0xB8282C);
    COLOURS.put("black", 0x18181C);

    float third = 1f / 3f;
    SHAPE_TABLE.put("half_top", (u, v) -> v < 0.5f);
    SHAPE_TABLE.put("half_bottom", (u, v) -> v >= 0.5f);
    SHAPE_TABLE.put("half_left", (u, v) -> u < 0.5f);
    SHAPE_TABLE.put("half_right", (u, v) -> u >= 0.5f);
    SHAPE_TABLE.put("stripe_top", (u, v) -> v < third);
    SHAPE_TABLE.put("stripe_middle", (u, v) -> v >= third && v < 2 * third);
    SHAPE_TABLE.put("stripe_bottom", (u, v) -> v >= 2 * third);
    SHAPE_TABLE.put("stripe_left", (u, v) -> u < third);
    SHAPE_TABLE.put("stripe_center", (u, v) -> u >= third && u < 2 * third);
    SHAPE_TABLE.put("stripe_right", (u, v) -> u >= 2 * third);
    SHAPE_TABLE.put("band_top", (u, v) -> v < 0.12f);
    SHAPE_TABLE.put("band_bottom", (u, v) -> v >= 0.88f);
    SHAPE_TABLE.put("border", (u, v) -> u < 0.1f || u > 0.9f || v < 0.06f || v > 0.94f);
    // the bars are as wide across as they are deep: a fifth of the cloth's width
    SHAPE_TABLE.put("cross", (u, v) -> Math.abs(u - 0.5f) < 0.1f
        || Math.abs(v - 0.5f) < 0.1f * ASPECT);
    SHAPE_TABLE.put("nordic_cross", (u, v) -> Math.abs(u - 0.5f) < 0.1f
        || Math.abs(v - 0.36f) < 0.1f * ASPECT);
    SHAPE_TABLE.put("saltire", (u, v) -> Math.abs(u - v) < 0.09f || Math.abs(u + v - 1f) < 0.09f);
    SHAPE_TABLE.put("diagonal_left", (u, v) -> u + v < 1f);
    SHAPE_TABLE.put("diagonal_right", (u, v) -> u > v);
    SHAPE_TABLE.put("circle", (u, v) -> round(u, v, 0.5f) < 0.3f);
    SHAPE_TABLE.put("circle_small", (u, v) -> round(u, v, 0.5f) < 0.18f);
    SHAPE_TABLE.put("ring", (u, v) -> {
      float r = round(u, v, 0.5f);
      return r < 0.32f && r > 0.24f;
    });
    SHAPE_TABLE.put("diamond", (u, v) -> Math.abs(u - 0.5f) / 0.42f
        + Math.abs(v - 0.5f) / 0.38f < 1f);
    SHAPE_TABLE.put("canton", (u, v) -> u < 0.5f && v < 0.3f);
    // a pennant's point, down from the rod
    SHAPE_TABLE.put("chevron", (u, v) -> v < 0.45f * (1f - Math.abs(u - 0.5f) * 2f));
    // a swallowtail's notch, up from the foot
    SHAPE_TABLE.put("notch", (u, v) -> v > 1f - 0.2f * (1f - Math.abs(u - 0.5f) * 2f));
    SHAPE_TABLE.put("star", FlagDesign::star);
  }

  /** The shape names a design may use, in the order the editor and the docs list them. */
  public static final List<String> SHAPES =
      Collections.unmodifiableList(new ArrayList<>(SHAPE_TABLE.keySet()));

  private final int ground;
  private final Shape[] shapes;
  private final int[] colours;
  private final String text;

  private FlagDesign(int ground, List<Shape> shapes, List<Integer> colours, String text) {
    this.ground = ground;
    this.shapes = shapes.toArray(new Shape[0]);
    this.colours = new int[colours.size()];
    for (int i = 0; i < this.colours.length; i++) {
      this.colours[i] = colours.get(i);
    }
    this.text = text;
  }

  /** The distance of a cloth point from (0.5, cv), in widths, so a circle is round. */
  private static float round(float u, float v, float cv) {
    float du = u - 0.5f;
    float dv = (v - cv) / ASPECT;
    return (float) Math.sqrt(du * du + dv * dv);
  }

  /** A five-pointed star, point up, at the cloth's middle. */
  private static boolean star(float u, float v) {
    double x = u - 0.5;
    double y = -(v - 0.5) / ASPECT;
    double r = Math.sqrt(x * x + y * y);
    if (r > 0.34) {
      return false;
    }
    // the angle from the nearest point, folded into one tenth of the turn
    double a = Math.atan2(x, y);
    double step = Math.PI / 5;
    double f = Math.abs(((a % (2 * step)) + 2 * step) % (2 * step) - step);
    // the edge runs from the inner corner (at f = 0) to the outer point (at f = step)
    double outer = 0.34;
    double inner = 0.34 * 0.382;
    double edge = inner * outer * Math.sin(step)
        / (inner * Math.sin(f) + outer * Math.sin(step - f));
    return r <= edge;
  }

  /** A colour's RGB, or -1 if {@code name} is neither a dye nor {@code #RRGGBB}. */
  static int colour(String name) {
    String n = name.trim().toLowerCase(Locale.ROOT);
    Integer dye = COLOURS.get(n);
    if (dye != null) {
      return dye;
    }
    if (n.length() == 7 && n.charAt(0) == '#') {
      try {
        return Integer.parseInt(n.substring(1), 16);
      } catch (NumberFormatException e) {
        return -1;
      }
    }
    return -1;
  }

  /** The dye colour names. */
  public static List<String> colourNames() {
    return new ArrayList<>(COLOURS.keySet());
  }

  /**
   * Reads a design.
   *
   * @return the design, or null if {@code text} is blank or is not one (see {@link #problem})
   */
  @Nullable
  public static FlagDesign parse(@Nullable String text) {
    return text == null || problem(text) != null ? null : build(text);
  }

  /**
   * What is wrong with a design, for the editor and the command to say.
   *
   * @return the part that is not understood, or null if {@code text} is a design
   */
  @Nullable
  public static String problem(@Nullable String text) {
    if (text == null || text.trim().isEmpty()) {
      return "";
    }
    if (text.length() > MAX_LENGTH) {
      return text.substring(0, 16) + "...";
    }
    String[] parts = text.trim().split(";");
    if (parts.length == 0) {
      // Nothing but semicolons: split drops the empty parts at the end, here every one.
      return text.trim();
    }
    if (parts.length - 1 > MAX_LAYERS) {
      return parts[MAX_LAYERS + 1].trim();
    }
    if (colour(parts[0]) < 0) {
      return parts[0].trim();
    }
    for (int i = 1; i < parts.length; i++) {
      String[] layer = parts[i].split(":");
      if (layer.length != 2 || colour(layer[1]) < 0
          || !SHAPE_TABLE.containsKey(layer[0].trim().toLowerCase(Locale.ROOT))) {
        return parts[i].trim();
      }
    }
    return null;
  }

  private static FlagDesign build(String text) {
    String[] parts = text.trim().split(";");
    List<Shape> shapes = new ArrayList<>();
    List<Integer> colours = new ArrayList<>();
    StringBuilder clean = new StringBuilder(parts[0].trim().toLowerCase(Locale.ROOT));
    for (int i = 1; i < parts.length; i++) {
      String[] layer = parts[i].split(":");
      String shape = layer[0].trim().toLowerCase(Locale.ROOT);
      shapes.add(SHAPE_TABLE.get(shape));
      colours.add(colour(layer[1]));
      clean.append(';').append(shape).append(':')
          .append(layer[1].trim().toLowerCase(Locale.ROOT));
    }
    return new FlagDesign(colour(parts[0]), shapes, colours, clean.toString());
  }

  /** The design as it is saved: lower case, no spaces. Two designs alike have the same text. */
  public String text() {
    return text;
  }

  /** The colour at a point of the cloth, as RGB. */
  public int at(float u, float v) {
    int rgb = ground;
    for (int i = 0; i < shapes.length; i++) {
      if (shapes[i].covers(u, v)) {
        rgb = colours[i];
      }
    }
    return rgb;
  }

  /**
   * The design as pixels: {@code width * height} opaque ARGB values, rows from the rod down.
   * Each pixel is the mean of four samples, so a circle's edge is not a staircase.
   */
  public int[] raster(int width, int height) {
    int[] out = new int[width * height];
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        int r = 0;
        int g = 0;
        int b = 0;
        for (int s = 0; s < 4; s++) {
          int rgb = at((x + 0.25f + 0.5f * (s & 1)) / width,
              (y + 0.25f + 0.5f * (s >> 1)) / height);
          r += rgb >> 16 & 0xFF;
          g += rgb >> 8 & 0xFF;
          b += rgb & 0xFF;
        }
        out[y * width + x] = 0xFF000000 | (r / 4) << 16 | (g / 4) << 8 | b / 4;
      }
    }
    return out;
  }
}
