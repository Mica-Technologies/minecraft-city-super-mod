package com.micatechnologies.minecraft.csm.codeutils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * The text, cursor and selection behind {@link GuiMultiLineTextField}.
 *
 * <p>The text is one string and the cursor and selection are positions in it. The lines a player
 * sees are worked out from it after every change and are only a view: a line break is a
 * {@code '\n'} in the text and nothing else, so wrapping can neither lose a character nor turn into
 * a break. No Minecraft class is named here, so it can be tested without a game: the caller gives
 * the function that measures text.</p>
 *
 * @since 2026.12
 */
final class WrappedTextEditor {

  /** The anchor when nothing is being selected. */
  private static final int NONE = -1;

  private final int maxWidth;
  private final ToIntFunction<String> widthOf;

  private String text = "";
  /** The cursor, from 0 to the text's length: it stands before the character at this index. */
  private int cursor;
  /** Where the selection was started, or {@link #NONE}; it runs from there to the cursor. */
  private int anchor = NONE;
  private int maxLength = Integer.MAX_VALUE;

  /** The wrapped lines without their line breaks, and the index each starts at. */
  private final List<String> lines = new ArrayList<>();
  private final List<Integer> starts = new ArrayList<>();

  /**
   * Creates an empty text.
   *
   * @param maxWidth the widest a line may be, in the units of {@code widthOf}
   * @param widthOf  measures a piece of text
   */
  WrappedTextEditor(int maxWidth, ToIntFunction<String> widthOf) {
    this.maxWidth = maxWidth;
    this.widthOf = widthOf;
    rewrap();
  }

  /** The most characters typing or pasting may bring the text to. */
  void setMaxLength(int maxLength) {
    this.maxLength = maxLength;
  }

  String getText() {
    return text;
  }

  /** Replaces the text, whatever its length, and puts the cursor at its end. */
  void setText(String value) {
    text = value == null ? "" : normalizeBreaks(value);
    cursor = text.length();
    anchor = NONE;
    rewrap();
  }

  /** The lines as drawn; never empty. */
  List<String> getLines() {
    return Collections.unmodifiableList(lines);
  }

  /** The line a position is on; the place where a line was wrapped is the start of the next. */
  int lineOf(int index) {
    int line = lines.size() - 1;
    while (line > 0 && starts.get(line) > index) {
      line--;
    }
    return line;
  }

  /** How far into its line a position is. */
  int columnOf(int index) {
    return index - starts.get(lineOf(index));
  }

  int getCursor() {
    return cursor;
  }

  boolean hasSelection() {
    return anchor != NONE && anchor != cursor;
  }

  int getSelectionStart() {
    return hasSelection() ? Math.min(anchor, cursor) : cursor;
  }

  int getSelectionEnd() {
    return hasSelection() ? Math.max(anchor, cursor) : cursor;
  }

  String getSelectedText() {
    return text.substring(getSelectionStart(), getSelectionEnd());
  }

  /** Selects the whole text, or drops the selection if there is one. */
  void toggleSelectAll() {
    if (hasSelection()) {
      anchor = NONE;
    } else {
      anchor = 0;
      cursor = text.length();
    }
  }

  /**
   * Puts text in at the cursor, in place of the selection if there is one. What would make the
   * text longer than its limit is left out.
   */
  void insert(String value) {
    String added = normalizeBreaks(value);
    int start = getSelectionStart();
    int end = getSelectionEnd();
    int room = maxLength - (text.length() - (end - start));
    if (added.length() > room) {
      added = added.substring(0, Math.max(0, room));
      if (!added.isEmpty() && Character.isHighSurrogate(added.charAt(added.length() - 1))) {
        added = added.substring(0, added.length() - 1);
      }
    }
    if (added.isEmpty() && start == end) {
      return;
    }
    replace(start, end, added);
  }

  /** Deletes the selection, or the character before the cursor (a line break counts as one). */
  void backspace() {
    if (hasSelection()) {
      insert("");
    } else if (cursor > 0) {
      replace(text.offsetByCodePoints(cursor, -1), cursor, "");
    }
  }

  /** Deletes the selection, or the character after the cursor (a line break counts as one). */
  void delete() {
    if (hasSelection()) {
      insert("");
    } else if (cursor < text.length()) {
      replace(cursor, text.offsetByCodePoints(cursor, 1), "");
    }
  }

  void moveLeft(boolean select) {
    moveTo(cursor > 0 ? text.offsetByCodePoints(cursor, -1) : cursor, select);
  }

  void moveRight(boolean select) {
    moveTo(cursor < text.length() ? text.offsetByCodePoints(cursor, 1) : cursor, select);
  }

  /** Moves the cursor up (negative) or down by whole lines, keeping its column if it can. */
  void moveLines(int by, boolean select) {
    int line = lineOf(cursor) + by;
    if (line >= 0 && line < lines.size()) {
      moveTo(line, columnOf(cursor), select);
    }
  }

  /** Moves the cursor to a column of a line, or to the line's end if it is shorter. */
  void moveTo(int line, int column, boolean select) {
    int length = lines.get(line).length();
    int end = starts.get(line) + length;
    // The end of a wrapped line is the start of the next one, so stop one character short of it.
    boolean wrapped = line + 1 < lines.size() && starts.get(line + 1) == end;
    int last = wrapped ? Math.max(0, length - 1) : length;
    moveTo(starts.get(line) + Math.max(0, Math.min(column, last)), select);
  }

  private void moveTo(int index, boolean select) {
    if (!select) {
      anchor = NONE;
    } else if (anchor == NONE) {
      anchor = cursor;
    }
    cursor = index;
  }

  private void replace(int start, int end, String value) {
    text = text.substring(0, start) + value + text.substring(end);
    cursor = start + value.length();
    anchor = NONE;
    rewrap();
  }

  private static String normalizeBreaks(String value) {
    return value.replace("\r\n", "\n").replace('\r', '\n');
  }

  private void rewrap() {
    lines.clear();
    starts.clear();
    int from = 0;
    while (true) {
      int to = text.indexOf('\n', from);
      if (to < 0) {
        to = text.length();
      }
      int start = from;
      int end;
      do {
        end = lineEnd(start, to);
        lines.add(text.substring(start, end));
        starts.add(start);
        start = end;
      } while (end < to);
      if (to == text.length()) {
        return;
      }
      from = to + 1;
    }
  }

  /**
   * Where the line starting at {@code start} ends: after the last space that fits, which stays on
   * the line, or in the middle of a word too long for a line of its own.
   */
  private int lineEnd(int start, int to) {
    int end = start;
    while (end < to && widthOf.applyAsInt(text.substring(start, end + 1)) <= maxWidth) {
      end++;
    }
    if (end >= to) {
      return to;
    }
    int space = text.lastIndexOf(' ', end - 1);
    return space >= start ? space + 1 : Math.max(end, start + 1);
  }
}
