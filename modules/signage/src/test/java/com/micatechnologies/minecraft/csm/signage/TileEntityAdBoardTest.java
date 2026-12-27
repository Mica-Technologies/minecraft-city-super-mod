package com.micatechnologies.minecraft.csm.signage;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

class TileEntityAdBoardTest {

  @Test
  void aSavedSizeIsHeldToTheLargestBoard() {
    NBTTagCompound nbt = new NBTTagCompound();
    nbt.setInteger("w", 64);
    nbt.setInteger("h", 0);
    TileEntityAdBoard board = new TileEntityAdBoard();
    board.readNBT(nbt);
    assertEquals(AdBoards.MAX_SIDE, board.getWidth());
    assertEquals(1, board.getHeight());
  }

  @Test
  void noKindIsLargerThanASizeThatCanBeSaved() {
    for (AdBoardKind kind : AdBoardKind.values()) {
      assertTrue(kind.getMaxWidth() <= AdBoards.MAX_SIDE, kind.name());
      assertTrue(kind.getMaxHeight() <= AdBoards.MAX_SIDE, kind.name());
    }
  }

  @Test
  void theBackFollowsTheAdOnTheFront() {
    TileEntityAdBoard board = new TileEntityAdBoard();
    board.setBack(AdBack.NEXT);
    java.util.List<AdEntry> ads = AdLibrary.get().rotation();
    assertTrue(ads.size() > 2);
    for (int i = 0; i < 2; i++) {
      board.setAds(ads.get(i).getId(), AdRotation.SINGLE, "", 20, AdFit.COVER, AdLight.LIT);
      assertSame(ads.get(i), board.showing(0));
      assertSame(ads.get(i + 1), board.showingBack(0));
      assertSame(ads.get(i + 1), board.showingBack(1));
    }
  }
}
