package com.micatechnologies.minecraft.csm.signage;

import static org.junit.jupiter.api.Assertions.*;

import com.micatechnologies.minecraft.csm.signage.AdDownloadQueue.Result;
import org.junit.jupiter.api.Test;

class AdDownloadQueueTest {

  private static final byte[] TEN = new byte[10];

  @Test
  void aFastDownloadDoesNotMakeTheNextRequestTooSoon() {
    AdDownloadQueue queue = new AdDownloadQueue();
    queue.want(1);
    queue.want(2);
    assertEquals(1, queue.next(1000));
    assertEquals(-1, queue.next(1010), "one at a time");
    assertEquals(Result.DONE, queue.chunk(1, 0, 10, TEN, 10, 1020));
    assertEquals(10, queue.take().length);
    assertEquals(-1, queue.next(1020));
    assertEquals(-1, queue.next(1000 + ServerAdSync.MIN_GAP_MILLIS));
    assertEquals(2, queue.next(1000 + AdDownloadQueue.GAP_MILLIS));
  }

  @Test
  void aRefusalIsAskedAgainAndGivenUpAfterAFew() {
    AdDownloadQueue queue = new AdDownloadQueue();
    queue.want(1);
    long now = 1000;
    for (int i = 1; i < AdDownloadQueue.MAX_REFUSALS; i++) {
      assertEquals(1, queue.next(now));
      assertEquals(Result.REFUSED, queue.chunk(1, 0, 0, new byte[0], 10, now));
      assertEquals(-1, queue.next(now + 10));
      now += AdDownloadQueue.REFUSED_MILLIS;
    }
    assertEquals(1, queue.next(now));
    assertEquals(Result.GIVEN_UP, queue.chunk(1, 0, 0, new byte[0], 10, now));
    assertEquals(-1, queue.next(now + 60_000));
  }

  @Test
  void aSlowDownloadIsNotStartedAgainWhilePiecesArrive() {
    AdDownloadQueue queue = new AdDownloadQueue();
    queue.want(3);
    assertEquals(3, queue.next(0));
    long now = 0;
    for (int offset = 0; offset < 90; offset += 10) {
      now += AdDownloadQueue.STALL_MILLIS - 1;
      queue.want(3);
      assertEquals(-1, queue.next(now));
      assertEquals(Result.MORE, queue.chunk(3, offset, 100, TEN, 100, now));
    }
    assertEquals(Result.DONE, queue.chunk(3, 90, 100, TEN, 100, now));
    assertEquals(-1, queue.next(now + 60_000), "it was not queued again while it arrived");
  }

  @Test
  void aStalledDownloadIsAskedForAgainAfterTheOthers() {
    AdDownloadQueue queue = new AdDownloadQueue();
    queue.want(1);
    queue.want(2);
    assertEquals(1, queue.next(0));
    assertEquals(2, queue.next(AdDownloadQueue.STALL_MILLIS));
    assertEquals(Result.IGNORED,
        queue.chunk(1, 0, 10, TEN, 10, AdDownloadQueue.STALL_MILLIS));
    assertEquals(1, queue.next(2 * AdDownloadQueue.STALL_MILLIS));
  }

  @Test
  void piecesThatDoNotFitEndTheDownload() {
    AdDownloadQueue queue = new AdDownloadQueue();
    queue.want(1);
    queue.next(0);
    assertEquals(Result.BROKEN, queue.chunk(1, 10, 20, TEN, 20, 1));
    queue.want(1);
    queue.next(1000);
    assertEquals(Result.BROKEN, queue.chunk(1, 0, 30, TEN, 20, 1001));
  }
}
