package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** The multi-line text field's editing, with every character one unit wide and ten to a line. */
class WrappedTextEditorTest {

  private static WrappedTextEditor editor(String text) {
    WrappedTextEditor editor = new WrappedTextEditor(10, String::length);
    editor.setText(text);
    return editor;
  }

  private static void type(WrappedTextEditor editor, String text) {
    for (char c : text.toCharArray()) {
      editor.insert(String.valueOf(c));
    }
  }

  @Test
  void backspaceAtALineStartJoinsTheLines() {
    WrappedTextEditor editor = editor("hello\nworld");
    editor.moveTo(1, 0, false);
    editor.backspace();
    assertEquals("helloworld", editor.getText());
    assertEquals(5, editor.getCursor());
  }

  @Test
  void deleteAtALineEndJoinsTheLines() {
    WrappedTextEditor editor = editor("hello\nworld");
    editor.moveTo(0, 99, false);
    editor.delete();
    assertEquals("helloworld", editor.getText());
    assertEquals(5, editor.getCursor());
  }

  @Test
  void theCursorStopsAtTheEndOfTheText() {
    WrappedTextEditor editor = editor("aaa\nb");
    editor.moveRight(false);
    editor.moveRight(true);
    assertFalse(editor.hasSelection());
    assertEquals("", editor.getSelectedText());
    type(editor, "c");
    assertEquals("aaa\nbc", editor.getText());
  }

  @Test
  void typingPastTheWidthKeepsEverySpace() {
    WrappedTextEditor editor = editor("");
    type(editor, "the quick brown fox jumps");
    assertEquals("the quick brown fox jumps", editor.getText());
    assertEquals(Arrays.asList("the quick ", "brown fox ", "jumps"), editor.getLines());
  }

  @Test
  void typingInAFullLineGoesInAtTheCursor() {
    WrappedTextEditor editor = editor("abcdefghij");
    editor.moveTo(0, 3, false);
    type(editor, "X");
    assertEquals("abcXdefghij", editor.getText());
    assertEquals(Arrays.asList("abcXdefghi", "j"), editor.getLines());
    assertEquals(4, editor.getCursor());
  }

  @Test
  void aNewBreakLeavesTheLaterOnesAlone() {
    WrappedTextEditor editor = editor("one two three four\nsecond\nthird");
    editor.moveTo(0, 3, false);
    editor.insert("\n");
    assertEquals("one\n two three four\nsecond\nthird", editor.getText());
  }

  @Test
  void aSelectionOverSeveralBreaksIsReplacedWhole() {
    WrappedTextEditor editor = editor("one\ntwo\nthree\nfour");
    editor.moveTo(0, 2, false);
    editor.moveLines(1, true);
    editor.moveLines(1, true);
    assertEquals("e\ntwo\nth", editor.getSelectedText());
    type(editor, "-");
    assertEquals("on-ree\nfour", editor.getText());
    assertFalse(editor.hasSelection());
  }

  @Test
  void loadedTextWrapsBetweenWordsOnly() {
    // the last letter of the paragraph occurs earlier in it
    assertEquals(Arrays.asList("see the ", "tree here"), editor("see the tree here").getLines());
  }

  @Test
  void aWordLongerThanALineIsSplit() {
    assertEquals(Arrays.asList("a ", "0123456789", "0123"),
        editor("a 01234567890123").getLines());
  }

  @Test
  void blankLinesAndTheFinalBreakAreLinesOfTheirOwn() {
    WrappedTextEditor editor = editor("a\r\n\r\nb\n");
    assertEquals("a\n\nb\n", editor.getText());
    assertEquals(Arrays.asList("a", "", "b", ""), editor.getLines());
    assertEquals(3, editor.lineOf(editor.getCursor()));
  }

  @Test
  void theLimitHoldsForTypingAndPasting() {
    WrappedTextEditor editor = editor("abc");
    editor.setMaxLength(5);
    editor.insert("defgh");
    assertEquals("abcde", editor.getText());
    type(editor, "x");
    assertEquals("abcde", editor.getText());
    editor.toggleSelectAll();
    assertTrue(editor.hasSelection());
    editor.insert("1234567");
    assertEquals("12345", editor.getText());
  }

  @Test
  void clickingTheEndOfAWrappedLineStaysOnIt() {
    WrappedTextEditor editor = editor("the quick brown");
    editor.moveTo(0, 99, false);
    assertEquals(0, editor.lineOf(editor.getCursor()));
    assertEquals(9, editor.columnOf(editor.getCursor()));
  }

  @Test
  void aCharacterOfTwoHalvesIsDeletedWhole() {
    WrappedTextEditor editor = editor("a\uD83D\uDE00");
    editor.backspace();
    assertEquals("a", editor.getText());
  }
}
