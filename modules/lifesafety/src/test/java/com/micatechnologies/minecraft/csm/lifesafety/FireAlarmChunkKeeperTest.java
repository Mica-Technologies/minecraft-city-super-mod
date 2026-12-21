package com.micatechnologies.minecraft.csm.lifesafety;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * The world-free parts of the keep-alive: when a panel wants its chunk, the bookkeeping of held
 * tickets, and which saved tickets are kept when a world loads.
 */
class FireAlarmChunkKeeperTest {

  @Test
  void panelWantsItsChunkOnlyWhileSounding() {
    assertFalse(FireAlarmChunkKeeper.wantsChunk(false, false));
    assertTrue(FireAlarmChunkKeeper.wantsChunk(true, false));
    assertTrue(FireAlarmChunkKeeper.wantsChunk(false, true));
    assertTrue(FireAlarmChunkKeeper.wantsChunk(true, true));
  }

  @Test
  void bookKeepsOneTicketPerPanelPerDimension() {
    FireAlarmChunkKeeper.Book<String> book = new FireAlarmChunkKeeper.Book<>();
    BlockPos a = new BlockPos(10, 64, 10);
    BlockPos b = new BlockPos(400, 70, -300);
    book.put(0, a, "t1");
    book.put(0, b, "t2");
    book.put(-1, a, "nether");
    assertTrue(book.contains(0, a));
    assertTrue(book.contains(-1, a));
    assertFalse(book.contains(1, a));
    assertEquals(2, book.count(0));
    assertEquals(1, book.count(-1));

    // a mutable position is copied, so changing it afterwards does not move the entry
    BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(1, 2, 3);
    book.put(1, m, "end");
    m.setPos(4, 5, 6);
    assertTrue(book.contains(1, new BlockPos(1, 2, 3)));

    assertEquals("t1", book.remove(0, a));
    assertNull(book.remove(0, a), "a ticket is released once");
    assertEquals(1, book.count(0));
    assertNull(book.remove(0, null));
    assertFalse(book.contains(0, null));
  }

  @Test
  void bookPositionsAreACopySafeToReleaseFrom() {
    FireAlarmChunkKeeper.Book<String> book = new FireAlarmChunkKeeper.Book<>();
    book.put(0, new BlockPos(1, 1, 1), "a");
    book.put(0, new BlockPos(2, 2, 2), "b");
    for (BlockPos p : book.positions(0)) {
      book.remove(0, p);
    }
    assertEquals(0, book.count(0));
    assertTrue(book.positions(0).isEmpty());
    assertTrue(book.positions(7).isEmpty());
  }

  @Test
  void bookClearsADimensionOnUnload() {
    FireAlarmChunkKeeper.Book<String> book = new FireAlarmChunkKeeper.Book<>();
    book.put(0, new BlockPos(1, 1, 1), "a");
    book.put(1, new BlockPos(1, 1, 1), "b");
    book.clear(0);
    assertEquals(0, book.count(0));
    assertEquals(1, book.count(1));
  }

  @Test
  void restoreDropsDuplicatesAndTicketsWithNoPanel() {
    BlockPos a = new BlockPos(0, 64, 0);
    BlockPos b = new BlockPos(100, 64, 0);
    List<BlockPos> saved = Arrays.asList(a, null, b, a);
    List<BlockPos> kept = FireAlarmChunkKeeper.chooseRestored(saved, Function.identity(), 10);
    assertEquals(Arrays.asList(a, b), kept);
  }

  @Test
  void restoreStaysWithinTheTicketLimit() {
    List<BlockPos> saved = Arrays.asList(new BlockPos(0, 0, 0), new BlockPos(16, 0, 0),
        new BlockPos(32, 0, 0));
    assertEquals(2, FireAlarmChunkKeeper.chooseRestored(saved, Function.identity(), 2).size());
    assertTrue(FireAlarmChunkKeeper.chooseRestored(saved, Function.identity(), 0).isEmpty());
    assertTrue(FireAlarmChunkKeeper.chooseRestored(Collections.<BlockPos>emptyList(),
        Function.identity(), 5).isEmpty());
  }
}
