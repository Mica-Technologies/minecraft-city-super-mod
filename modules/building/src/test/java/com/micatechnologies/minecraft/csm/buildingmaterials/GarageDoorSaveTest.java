package com.micatechnologies.minecraft.csm.buildingmaterials;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

/** The size a moving garage door is saved with. */
class GarageDoorSaveTest {

  private static TileEntityGarageDoor read(int width, int height, int before) {
    NBTTagCompound tag = new NBTTagCompound();
    tag.setInteger("w", width);
    tag.setInteger("h", height);
    if (before != 0) {
      tag.setInteger("b", before);
    }
    TileEntityGarageDoor te = new TileEntityGarageDoor();
    te.readNBT(tag);
    TileEntityGarageDoor again = new TileEntityGarageDoor();
    again.readNBT(te.writeNBT(new NBTTagCompound()));
    return again;
  }

  @Test
  void aWideDoorKeepsItsWidth() {
    TileEntityGarageDoor te = read(40, 6, 3);
    assertEquals(40, te.getWidth());
    assertEquals(6, te.getHeight());
    assertEquals(3, te.getBefore());
  }

  @Test
  void aDoorSavedBeforeItKeptWhatIsBesideItsAnchorHasNothingThere() {
    assertEquals(0, read(5, 3, 0).getBefore());
  }

  @Test
  void aBadSizeIsClamped() {
    TileEntityGarageDoor te = read(1000000, -4, 1000000);
    assertEquals(BlockGarageDoor.MAX_BLOCKS, te.getWidth());
    assertEquals(1, te.getHeight());
    assertEquals(BlockGarageDoor.MAX_BLOCKS - 1, te.getBefore());
  }
}
