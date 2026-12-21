package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/**
 * Destination tags: a short code (an airport, a make-up carousel, a chute: {@code LAX},
 * {@code MU3}) a bag carries so tag readers ({@link ConveyorType#TAG_READER}) can route it.
 *
 * <p>A stack carries its tag in its NBT ({@value #NBT_KEY}), written by a tag printer; a stack
 * with none may carry one in its custom name instead, after a {@code #} ({@code "Blue case
 * #LAX"}), so an anvil can tag a bag too. A code is one to {@value #MAX_LENGTH} capital letters,
 * digits or dashes; anything else is no code ({@link #normalize}), which is what the server
 * holds every code from a GUI to.</p>
 *
 * @since 2026.12
 */
public final class BagTags {

  public static final String NBT_KEY = "CsmBagTag";
  public static final int MAX_LENGTH = 8;
  /** At most this many codes on one reader. */
  public static final int MAX_CODES = 8;

  private BagTags() {
  }

  /** A code as typed, made canonical (trimmed, upper case), or null if it is not a valid code. */
  @Nullable
  public static String normalize(@Nullable String code) {
    if (code == null) {
      return null;
    }
    String c = code.trim().toUpperCase(Locale.ROOT);
    if (c.isEmpty() || c.length() > MAX_LENGTH) {
      return null;
    }
    for (int i = 0; i < c.length(); i++) {
      char ch = c.charAt(i);
      if (!((ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9') || ch == '-')) {
        return null;
      }
    }
    return c;
  }

  /**
   * A list of codes as typed (separated by commas or spaces), each made canonical; invalid ones
   * and repeats are dropped, and at most {@link #MAX_CODES} kept.
   */
  public static Set<String> parseList(@Nullable String text) {
    Set<String> out = new LinkedHashSet<>();
    if (text == null) {
      return out;
    }
    for (String part : text.split("[,\\s]+")) {
      String c = normalize(part);
      if (c != null && out.size() < MAX_CODES) {
        out.add(c);
      }
    }
    return out;
  }

  /** The codes as one line, for a text field. */
  public static String join(Collection<String> codes) {
    return String.join(", ", codes);
  }

  /** The code in a custom name ({@code "... #LAX"}), or empty. */
  public static String fromName(@Nullable String name) {
    if (name == null) {
      return "";
    }
    int hash = name.lastIndexOf('#');
    if (hash < 0) {
      return "";
    }
    String c = normalize(name.substring(hash + 1));
    return c == null ? "" : c;
  }

  /** A stack's destination: its printed tag, else a code in its custom name, else empty. */
  public static String of(ItemStack stack) {
    if (stack.isEmpty()) {
      return "";
    }
    NBTTagCompound tag = stack.getTagCompound();
    if (tag != null && tag.hasKey(NBT_KEY, 8)) {
      String c = normalize(tag.getString(NBT_KEY));
      if (c != null) {
        return c;
      }
    }
    return stack.hasDisplayName() ? fromName(stack.getDisplayName()) : "";
  }

  /** Whether the stack's printed tag is already {@code code}. */
  public static boolean printed(ItemStack stack, String code) {
    NBTTagCompound tag = stack.getTagCompound();
    return tag != null && code.equals(tag.getString(NBT_KEY));
  }

  /** A copy of the stack with its tag printed as {@code code} (canonical). */
  public static ItemStack print(ItemStack stack, String code) {
    ItemStack out = stack.copy();
    NBTTagCompound tag = out.getTagCompound();
    if (tag == null) {
      tag = new NBTTagCompound();
      out.setTagCompound(tag);
    }
    tag.setString(NBT_KEY, code);
    return out;
  }
}
