package com.micatechnologies.minecraft.csm.novelties;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** Every Pipe Pressure board that is dealt can be solved by turning its fittings. */
class ArcadeGamePipePressureTest {

  private static final int SIZE = ArcadeGamePipePressure.GRID_SIZE;

  @Test
  void everyBoardHasARoute() {
    Random random = new Random(42);
    for (int i = 0; i < 2000; i++) {
      int inlet = random.nextInt(SIZE);
      int outlet = random.nextInt(SIZE);
      int[][] board = ArcadeGamePipePressure.deal(random, inlet, outlet, i % 2 == 0);
      assertTrue(solvable(board, inlet, outlet), "board " + i + " cannot be solved");
    }
  }

  /** Whether some route that only ever goes east, up and down can be joined from the fittings. */
  private static boolean solvable(int[][] board, int inlet, int outlet) {
    boolean[] in = new boolean[SIZE];
    in[inlet] = true;
    for (int column = 0; column < SIZE; column++) {
      boolean[] out = new boolean[SIZE];
      for (int from = 0; from < SIZE; from++) {
        for (int to = 0; in[from] && to < SIZE; to++) {
          out[to] |= joins(board, column, from, to);
        }
      }
      in = out;
    }
    return in[outlet];
  }

  private static boolean joins(int[][] board, int column, int from, int to) {
    if (from == to) {
      return canJoin(board[from][column],
          ArcadeGamePipePressure.WEST | ArcadeGamePipePressure.EAST);
    }
    boolean down = to > from;
    int ahead = down ? ArcadeGamePipePressure.SOUTH : ArcadeGamePipePressure.NORTH;
    int behind = down ? ArcadeGamePipePressure.NORTH : ArcadeGamePipePressure.SOUTH;
    if (!canJoin(board[from][column], ArcadeGamePipePressure.WEST | ahead)
        || !canJoin(board[to][column], behind | ArcadeGamePipePressure.EAST)) {
      return false;
    }
    int step = down ? 1 : -1;
    for (int row = from + step; row != to; row += step) {
      if (!canJoin(board[row][column], ahead | behind)) {
        return false;
      }
    }
    return true;
  }

  private static boolean canJoin(int mask, int sides) {
    for (int turns = 0; turns < 4; turns++) {
      if ((ArcadeGamePipePressure.rotate(mask, turns) & sides) == sides) {
        return true;
      }
    }
    return false;
  }
}
