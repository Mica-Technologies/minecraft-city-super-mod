package com.micatechnologies.minecraft.csm.parks.planting;

import com.micatechnologies.minecraft.csm.codeutils.CsmSectionPalette;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * Sightlines a planted tree keeps clear: the space in front of a traffic signal, a sign or a lamp,
 * so a crown never hides it (#386 follow-up, {@code /csmtree ... avoid=}).
 *
 * <p>A rule names blocks by registry name, {@code *} matching any run of characters, with a
 * length: {@code csm:controllable*:12}. Every matching block keeps clear the cells next to it (a
 * one-block shell, so leaves do not hug it) and a cone along its {@code facing} property, the way
 * its face looks: a CSM signal's lens and a sign's face point along their facing, as placed toward
 * the player. The cone is one cell wide for its first two blocks, three wide to six, and five wide
 * beyond, out to the rule's length. {@code :both} after the length keeps the cone behind it clear
 * too, for a two-sided sign. A block with no facing keeps only its shell; one facing down (a lamp)
 * keeps the cone below it clear.</p>
 *
 * <p>{@code avoid=sightlines} is shorthand for CSM's signal heads (and the crosswalk heads and
 * buttons, which share the prefix) and road signs: {@link #SIGHTLINES}.</p>
 *
 * <p>Like a clearance, a kept-clear cell is simply blocked for the tree: limbs turn round it and
 * leaves stop, exactly as round a wall. Also like a clearance, the tree's own trunk column is never
 * kept clear, so a sightline aimed at a trunk shapes its crown rather than refusing the tree.</p>
 *
 * @since 2026.12
 */
public final class TreeSightlines {

  /** No rules: nothing kept clear. */
  public static final TreeSightlines NONE = new TreeSightlines(Collections.emptyList());

  /** What {@code avoid=sightlines} means. */
  public static final String SIGHTLINES = "csm:controllable*:12,csm:*sign*:8:both";

  /** The longest a rule may reach. */
  public static final int MAX_LENGTH = 32;

  private static final class Rule {

    final Pattern pattern;
    final int length;
    final boolean both;

    Rule(Pattern pattern, int length, boolean both) {
      this.pattern = pattern;
      this.length = length;
      this.both = both;
    }
  }

  private final List<Rule> rules;
  /** The rule by block id, or null where none matches. Ids are few; patterns are slow. */
  private final Map<String, Rule> byId = new HashMap<>();
  private final int reach;

  private TreeSightlines(List<Rule> rules) {
    this.rules = rules;
    int r = 0;
    for (Rule rule : rules) {
      r = Math.max(r, rule.length);
    }
    this.reach = r + 2;
  }

  /**
   * Parses the rules.
   *
   * @param spec comma-separated {@code pattern:length[:both]} rules, or {@code sightlines}. May be
   *             null or empty
   *
   * @return the sightlines
   *
   * @throws IllegalArgumentException on a malformed rule
   */
  public static TreeSightlines parse(String spec) {
    List<Rule> rules = new ArrayList<>();
    if (spec == null) {
      return NONE;
    }
    String expanded = spec.trim().equalsIgnoreCase("sightlines") ? SIGHTLINES
        : spec.replaceAll("(?i)(^|,)\\s*sightlines\\s*(?=,|$)", "$1" + SIGHTLINES);
    for (String raw : expanded.split(",")) {
      String part = raw.trim();
      if (part.isEmpty()) {
        continue;
      }
      boolean both = false;
      if (part.toLowerCase(Locale.ROOT).endsWith(":both")) {
        both = true;
        part = part.substring(0, part.length() - 5);
      }
      int colon = part.lastIndexOf(':');
      if (colon <= 0 || colon == part.length() - 1) {
        throw new IllegalArgumentException("Sightline rule '" + raw.trim()
            + "' needs a length: pattern:length[:both]");
      }
      int length;
      try {
        length = Integer.parseInt(part.substring(colon + 1).trim());
      } catch (NumberFormatException e) {
        throw new IllegalArgumentException("Sightline rule '" + raw.trim()
            + "' has no whole-number length");
      }
      if (length < 1 || length > MAX_LENGTH) {
        throw new IllegalArgumentException("Sightline rule '" + raw.trim()
            + "': length must be 1 to " + MAX_LENGTH);
      }
      rules.add(new Rule(TreeClearance.glob(part.substring(0, colon)), length, both));
    }
    return rules.isEmpty() ? NONE : new TreeSightlines(rules);
  }

  /** Whether there are any rules. */
  public boolean isEmpty() {
    return rules.isEmpty();
  }

  /** How far from a block its kept-clear cells may reach, in blocks. */
  public int reach() {
    return reach;
  }

  private Rule ruleFor(IBlockState state) {
    ResourceLocation name = state.getBlock().getRegistryName();
    if (name == null) {
      return null;
    }
    String id = name.toString();
    if (byId.containsKey(id)) {
      return byId.get(id);
    }
    Rule found = null;
    for (Rule r : rules) {
      if (r.pattern.matcher(id).matches()) {
        found = r;
        break;
      }
    }
    byId.put(id, found);
    return found;
  }

  /** Whether a state is one the rules keep a sightline for. */
  public boolean matches(IBlockState state) {
    return ruleFor(state) != null;
  }

  /**
   * Adds the cells kept clear for every matching block in a chunk to {@code out}.
   *
   * @param chunk the chunk
   * @param out   the kept-clear cells, in world coordinates
   *
   * @return how many matching blocks it found
   */
  public int scan(Chunk chunk, Set<BlockPos> out) {
    int found = 0;
    for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
      if (section == Chunk.NULL_BLOCK_STORAGE || section.isEmpty()
          || !CsmSectionPalette.mayContain(section.getData(), this::matches)) {
        continue;
      }
      int baseY = section.getYLocation();
      for (int y = 0; y < 16; y++) {
        for (int z = 0; z < 16; z++) {
          for (int x = 0; x < 16; x++) {
            IBlockState state = section.get(x, y, z);
            Rule rule = ruleFor(state);
            if (rule != null) {
              keepClear(new BlockPos((chunk.x << 4) + x, baseY + y, (chunk.z << 4) + z),
                  facingOf(state), rule.length, rule.both, out);
              found++;
            }
          }
        }
      }
    }
    return found;
  }

  /** The state's {@code facing}, or null if it has none. */
  static EnumFacing facingOf(IBlockState state) {
    for (IProperty<?> p : state.getPropertyKeys()) {
      if ("facing".equals(p.getName())) {
        Object v = state.getValue(p);
        if (v instanceof EnumFacing) {
          return (EnumFacing) v;
        }
      }
    }
    return null;
  }

  /**
   * The cells one block keeps clear: its shell, and the cone along {@code facing} (and behind it
   * with {@code both}).
   */
  static void keepClear(BlockPos pos, EnumFacing facing, int length, boolean both,
      Set<BlockPos> out) {
    for (int dx = -1; dx <= 1; dx++) {
      for (int dy = -1; dy <= 1; dy++) {
        for (int dz = -1; dz <= 1; dz++) {
          if (dx != 0 || dy != 0 || dz != 0) {
            out.add(pos.add(dx, dy, dz));
          }
        }
      }
    }
    if (facing == null) {
      return;
    }
    cone(pos, facing, length, out);
    if (both) {
      cone(pos, facing.getOpposite(), length, out);
    }
  }

  /** The cone along {@code f}: 1 wide to 2 blocks out, 3 wide to 6, 5 wide beyond. */
  static void cone(BlockPos pos, EnumFacing f, int length, Set<BlockPos> out) {
    EnumFacing.Axis axis = f.getAxis();
    for (int d = 1; d <= length; d++) {
      int w = d <= 2 ? 0 : d <= 6 ? 1 : 2;
      BlockPos c = pos.offset(f, d);
      for (int a = -w; a <= w; a++) {
        for (int b = -w; b <= w; b++) {
          int dx = axis == EnumFacing.Axis.X ? 0 : a;
          int dy = axis == EnumFacing.Axis.Y ? 0 : axis == EnumFacing.Axis.X ? a : b;
          int dz = axis == EnumFacing.Axis.Z ? 0 : b;
          out.add(c.add(dx, dy, dz));
        }
      }
    }
  }
}
