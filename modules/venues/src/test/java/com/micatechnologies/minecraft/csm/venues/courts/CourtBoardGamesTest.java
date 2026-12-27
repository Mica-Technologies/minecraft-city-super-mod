package com.micatechnologies.minecraft.csm.venues.courts;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class CourtBoardGamesTest {

  private static int[] games(String text) {
    int[] into = new int[TileEntityCourtBoard.SETS];
    TileEntityCourtBoard.games(text, into);
    return into;
  }

  @Test
  void eachWordIsOneSet() {
    assertArrayEquals(new int[]{6, 4, 2, -1, -1}, games("6 4 2"));
    assertArrayEquals(new int[]{6, -1, 2, -1, -1}, games("6 - 2"));
    assertArrayEquals(new int[]{-1, -1, -1, -1, -1}, games(""));
  }

  @Test
  void aWordThatIsNoNumberTakesOneSetOnly() {
    assertArrayEquals(new int[]{6, -1, 2, -1, -1}, games("6 x 2"));
    assertArrayEquals(new int[]{1, 2, 3, 4, -1}, games("1 2 3 4 x 5"));
  }
}
