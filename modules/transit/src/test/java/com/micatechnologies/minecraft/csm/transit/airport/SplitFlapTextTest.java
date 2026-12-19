package com.micatechnologies.minecraft.csm.transit.airport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

/**
 * The split-flap board's text: how many flaps a board has, which columns fit, what a board says
 * and how a flap turns.
 */
class SplitFlapTextTest {

  private static String row(char[][] grid, int r) {
    return new String(grid[r]);
  }

  @Test
  void aBiggerBoardHasMoreFlapsOfTheSameSize() {
    assertEquals(6, SplitFlapText.cols(1));
    assertEquals(13, SplitFlapText.cols(2));
    assertEquals(57, SplitFlapText.cols(8));
    assertEquals(4, SplitFlapText.rows(1));
    assertEquals(8, SplitFlapText.rows(2));
    assertEquals(22, SplitFlapText.rows(5));
  }

  @Test
  void columnsNeverOverlapOrRunOffTheBoard() {
    int[] widths = {5, 6, 12, 4, 11};
    for (int w = 1; w <= 8; w++) {
      int cols = SplitFlapText.cols(w);
      int[] c = SplitFlapText.columns(cols);
      int[] starts = {c[0], c[1], c[2], c[4], c[5]};
      int[] lengths = {widths[0], widths[1], c[3], widths[3], widths[4]};
      boolean[] used = new boolean[cols];
      for (int i = 0; i < starts.length; i++) {
        if (starts[i] < 0) {
          continue;
        }
        for (int x = starts[i]; x < starts[i] + lengths[i]; x++) {
          assertTrue(x < cols, "column " + i + " runs off a board " + w + " wide");
          assertTrue(!used[x], "column " + i + " overlaps on a board " + w + " wide");
          used[x] = true;
        }
      }
      assertTrue(c[2] >= 0 && c[3] >= 1, "the city is always there");
    }
  }

  @Test
  void aWideBoardHasEveryColumnAndANarrowOneOnlyTheCity() {
    int[] wide = SplitFlapText.columns(SplitFlapText.cols(8));
    for (int i : new int[]{0, 1, 2, 4, 5}) {
      assertTrue(wide[i] >= 0);
    }
    int[] narrow = SplitFlapText.columns(SplitFlapText.cols(1));
    assertEquals(-1, narrow[0]);
    assertEquals(0, narrow[2]);
    assertEquals(6, narrow[3]);
  }

  @Test
  void aFlightBoardHeadsItsColumnsAndListsFlights() {
    int cols = SplitFlapText.cols(6);
    char[][] grid = SplitFlapText.grid(SplitFlapText.DEPARTURES, Collections.emptyList(), 1,
        12 * 60, cols, 8);
    assertEquals(8, grid.length);
    assertEquals(cols, grid[0].length);
    assertTrue(row(grid, 0).startsWith("TIME"));
    assertTrue(row(grid, 0).contains("FLIGHT"));
    assertTrue(row(grid, 0).contains("REMARKS"));
    // a time, HH:MM, on every row under the heads
    for (int r = 1; r < 8; r++) {
      assertEquals(':', grid[r][2], row(grid, r));
    }
    char[][] arrivals = SplitFlapText.grid(SplitFlapText.ARRIVALS, null, 1, 12 * 60, cols, 8);
    assertTrue(row(arrivals, 0).contains("FROM"));
  }

  @Test
  void ownRowsReplaceTheScheduleInCapitalsAndAreCutToTheBoard() {
    char[][] grid = SplitFlapText.grid(SplitFlapText.DEPARTURES,
        Arrays.asList("Welcome to Alto", "", "a row far too long for the board"), 1, 0, 13, 4);
    assertEquals("WELCOME TO AL", row(grid, 0));
    assertEquals("             ", row(grid, 1));
    assertEquals("A ROW FAR TOO", row(grid, 2));
    assertEquals("             ", row(grid, 3));
  }

  @Test
  void aGateBoardIsOneRowAndNeverBlank() {
    assertEquals(1, SplitFlapText.rows(SplitFlapText.GATE, 1));
    assertEquals(4, SplitFlapText.rows(SplitFlapText.DEPARTURES, 1));
    // every gate, with or without a flight of its own today, at every hour
    for (int gate = 1; gate <= 80; gate++) {
      for (int hour = 0; hour < 24; hour += 5) {
        char[][] grid = SplitFlapText.grid(SplitFlapText.GATE, null, gate, hour * 60L, 20, 1);
        assertEquals(1, grid.length);
        // a flight number: two letters, a space, three digits
        assertEquals(' ', grid[0][2], row(grid, 0));
        assertTrue(Character.isDigit(grid[0][3]), row(grid, 0));
      }
    }
    // the time has its own column from four blocks, the remark from six
    char[][] wide = SplitFlapText.grid(SplitFlapText.GATE, null, 32, 12 * 60, 42, 1);
    assertEquals(':', wide[0][22], row(wide, 0));
    assertTrue(wide[0][26] != ' ', row(wide, 0));
    char[][] narrow = SplitFlapText.grid(SplitFlapText.GATE, null, 32, 12 * 60, 20, 1);
    assertTrue(row(narrow, 0).indexOf(':') < 0, row(narrow, 0));
  }

  @Test
  void aFlapTurnsThroughItsDrumAndArrives() {
    assertEquals(0, SplitFlapText.steps('A', 'A'));
    assertEquals(1, SplitFlapText.steps('A', 'B'));
    assertEquals(3, SplitFlapText.steps(' ', 'C'));
    // the long way round is capped
    assertEquals(SplitFlapText.MAX_STEPS, SplitFlapText.steps('B', 'A'));
    // a character the drum does not carry changes in one step
    assertEquals(1, SplitFlapText.steps('A', '#'));
    assertEquals('A', SplitFlapText.flapAt('A', 'D', -1));
    assertEquals('B', SplitFlapText.flapAt('A', 'D', 1));
    assertEquals('C', SplitFlapText.flapAt('A', 'D', 2));
    assertEquals('D', SplitFlapText.flapAt('A', 'D', 3));
    assertEquals('D', SplitFlapText.flapAt('A', 'D', 99));
    // capped: the last steps are the drum's letters just before the one wanted
    assertEquals('5', SplitFlapText.flapAt('B', 'A', 0));
    assertEquals(' ', SplitFlapText.flapAt('B', 'A', SplitFlapText.MAX_STEPS - 1));
  }

  @Test
  void rowsStartOneAfterAnotherAndTheDurationCoversTheLast() {
    assertEquals(-1, SplitFlapText.stepAt(2, 3));
    assertEquals(0, SplitFlapText.stepAt(2, 2 * SplitFlapText.ROW_STAGGER));
    char[][] from = {{'A', 'A'}, {'A', 'A'}};
    char[][] same = {{'A', 'A'}, {'A', 'A'}};
    assertEquals(0, SplitFlapText.duration(from, same));
    char[][] to = {{'A', 'A'}, {'A', 'C'}};
    int ticks = SplitFlapText.duration(from, to);
    assertEquals(SplitFlapText.ROW_STAGGER + 2 * SplitFlapText.STEP_TICKS, ticks);
    assertEquals('C', SplitFlapText.flapAt('A', 'C', SplitFlapText.stepAt(1, ticks)));
  }
}
