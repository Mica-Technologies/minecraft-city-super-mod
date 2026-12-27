package com.micatechnologies.minecraft.csm.venues.av;

/**
 * A tile entity whose words and colours {@link GuiVenueText} edits and
 * {@link VenueTextPacket} carries: the ribbon board's scrolling text, the banners, the marquee, the
 * ballpark scoreboards and the outfield wall's distance markers. Lines are
 * free text, cleaned and cut by the holder; choices are small numbers (a colour index, a speed)
 * the holder clamps.
 *
 * @since 2026.10
 */
public interface IVenueTextHolder {

  /** The most lines any holder has, and the most choices: what a packet may carry. */
  int MAX_LINES = 7;
  int MAX_CHOICES = 3;

  /** A choice {@link #applyText} leaves as it is. */
  int UNCHANGED = -1;

  /** How many lines of text. */
  int lineCount();

  /** The longest line {@code i} may be. */
  int maxLength(int i);

  /** Line {@code i}. */
  String getLine(int i);

  /** The lang key naming line {@code i} in the editor. */
  String lineCaption(int i);

  /** How many choices (colours, a speed). */
  int choiceCount();

  /** How many values choice {@code i} takes, 0 to n - 1. */
  int choiceRange(int i);

  /** Choice {@code i}'s value. */
  int getChoice(int i);

  /** The lang key of choice {@code i}'s button, with a {@code %s} for its value. */
  String choiceCaption(int i);

  /** The lang key naming value {@code v} of choice {@code i}. */
  String choiceValueKey(int i, int v);

  /**
   * Sets the lines and choices given, server side, and sends the change to the clients watching.
   * The holder cleans and clamps what it is given.
   *
   * @param lines   the lines; a {@code null} or missing one is left as it is
   * @param choices the choices; an {@link #UNCHANGED} or missing one is left as it is
   */
  void applyText(String[] lines, int[] choices);

  /** Whether {@link #applyText} was given line {@code i}. */
  static boolean given(String[] lines, int i) {
    return i < lines.length && lines[i] != null;
  }

  /** Whether {@link #applyText} was given choice {@code i}. */
  static boolean given(int[] choices, int i) {
    return i < choices.length && choices[i] >= 0;
  }
}
