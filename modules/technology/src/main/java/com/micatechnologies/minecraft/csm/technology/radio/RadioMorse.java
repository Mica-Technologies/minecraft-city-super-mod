package com.micatechnologies.minecraft.csm.technology.radio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * International Morse code, for the radios' typed messages sent as code and for the hand key.
 *
 * <p>A message sent as Morse travels as its text; each receiver keys it out itself as a 700 Hz
 * tone at {@link #WPM} words a minute, with standard timing (a dot is one unit, a dash three, one
 * unit between the elements of a letter, three between letters and seven between words), and
 * shows each letter as its last element ends.</p>
 *
 * @since 2026.12
 */
public final class RadioMorse {

  /** Keying speed, in words a minute (PARIS timing). */
  public static final int WPM = 18;
  /** Milliseconds in one unit at {@link #WPM}. */
  public static final int UNIT_MS = 1200 / WPM;
  /** The tone's pitch, in hertz. */
  public static final int TONE_HZ = 700;

  private static final Map<Character, String> CODE;

  static {
    Map<Character, String> m = new HashMap<>();
    String[] table = {
        "A.-", "B-...", "C-.-.", "D-..", "E.", "F..-.", "G--.", "H....", "I..", "J.---",
        "K-.-", "L.-..", "M--", "N-.", "O---", "P.--.", "Q--.-", "R.-.", "S...", "T-",
        "U..-", "V...-", "W.--", "X-..-", "Y-.--", "Z--..",
        "0-----", "1.----", "2..---", "3...--", "4....-", "5.....", "6-....", "7--...",
        "8---..", "9----.",
        "..-.-.-", ",--..--", "?..--..", "/-..-.", "=-...-", "+.-.-.", "--....-", "'.----.",
        "!-.-.--", "(-.--.", ")-.--.-", ":---...", "@.--.-.", "\".-..-."};
    for (String entry : table) {
      m.put(entry.charAt(0), entry.substring(1));
    }
    CODE = Collections.unmodifiableMap(m);
  }

  private RadioMorse() {
  }

  /**
   * A character's code, dots and dashes.
   *
   * @param c a character, any case
   *
   * @return its code, or null if Morse has none (it is left out of the keying)
   */
  public static String codeOf(char c) {
    return CODE.get(Character.toUpperCase(c));
  }

  /** The text as dots and dashes: letters split by a space, words by {@code " / "}. */
  public static String toCode(String text) {
    StringBuilder out = new StringBuilder();
    boolean wordGap = false;
    for (char c : text.toCharArray()) {
      if (Character.isWhitespace(c)) {
        wordGap = out.length() > 0;
        continue;
      }
      String code = codeOf(c);
      if (code == null) {
        continue;
      }
      if (out.length() > 0) {
        out.append(wordGap ? " / " : " ");
      }
      wordGap = false;
      out.append(code);
    }
    return out.toString();
  }

  /**
   * One stretch of keying: the tone on or off for a number of units, and the character finished
   * when it ends (for the display), if any.
   */
  public static final class Element {

    public final boolean on;
    public final int units;
    /** The character this element completes, or 0. */
    public final char completes;

    Element(boolean on, int units, char completes) {
      this.on = on;
      this.units = units;
      this.completes = completes;
    }
  }

  /**
   * The text keyed out, element by element. Characters with no code are skipped; a space ends a
   * word.
   *
   * @param text the message
   *
   * @return the keying, starting with the tone
   */
  public static List<Element> key(String text) {
    List<Element> out = new ArrayList<>();
    boolean pendingWordGap = false;
    for (char raw : text.toCharArray()) {
      if (Character.isWhitespace(raw)) {
        pendingWordGap = !out.isEmpty();
        continue;
      }
      String code = codeOf(raw);
      if (code == null) {
        continue;
      }
      char c = Character.toUpperCase(raw);
      if (!out.isEmpty()) {
        out.add(new Element(false, pendingWordGap ? 7 : 3, pendingWordGap ? ' ' : (char) 0));
      }
      pendingWordGap = false;
      for (int i = 0; i < code.length(); i++) {
        if (i > 0) {
          out.add(new Element(false, 1, (char) 0));
        }
        boolean last = i == code.length() - 1;
        out.add(new Element(true, code.charAt(i) == '-' ? 3 : 1, last ? c : 0));
      }
    }
    return out;
  }

  /** How long the text takes to key, in milliseconds. */
  public static int durationMs(String text) {
    int units = 0;
    for (Element e : key(text)) {
      units += e.units;
    }
    return units * UNIT_MS;
  }

  /**
   * Reads a hand-keyed element length back as a dot or a dash: anything up to two units is a dot.
   *
   * @param ms how long the key was held
   *
   * @return '.' or '-'
   */
  public static char classify(long ms) {
    return ms <= 2L * UNIT_MS ? '.' : '-';
  }

  /**
   * The character a run of dots and dashes stands for.
   *
   * @param code dots and dashes
   *
   * @return the character, or '*' when no character has that code
   */
  public static char decode(String code) {
    for (Map.Entry<Character, String> e : CODE.entrySet()) {
      if (e.getValue().equals(code)) {
        return e.getKey();
      }
    }
    return '*';
  }
}
