package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** A cell knows its run by where it stands, so a copied run is a run of its own. */
class EscalatorCopyTest {

  private static final EscalatorOptions OPTIONS = EscalatorOptions.DEFAULT;
  private static final RunPlan PLAN = EscalatorPlanner.plan(new BlockPos(-40, 64, -9),
      new BlockPos(-20, 68, -9), OPTIONS);
  private static final BlockPos MOVED = new BlockPos(300, -7, -1000);

  private static NBTTagCompound save(RunPlan.Cell cell) {
    TileEntityEscalatorCell te = new TileEntityEscalatorCell();
    te.setPos(cell.pos);
    te.setup(PLAN, cell, null, true);
    return te.writeNBT(new NBTTagCompound());
  }

  private static TileEntityEscalatorCell load(NBTTagCompound tag, BlockPos at) {
    TileEntityEscalatorCell te = new TileEntityEscalatorCell();
    te.setPos(at);
    te.readNBT(tag);
    return te;
  }

  @Test
  void aRunHasEveryCellOfItsPlanAndNoOther() {
    assertTrue(PLAN.ok());
    for (RunPlan.Cell cell : PLAN.cells()) {
      assertTrue(EscalatorPlanner.contains(PLAN.low(), PLAN.high(), OPTIONS, cell.pos));
      assertFalse(EscalatorPlanner.contains(PLAN.low(), PLAN.high(), OPTIONS,
          cell.pos.add(MOVED)));
    }
    assertFalse(EscalatorPlanner.contains(PLAN.low(), PLAN.high(), OPTIONS,
        PLAN.low().west()));
  }

  @Test
  void aCopiedCellBelongsToTheCopy() {
    for (RunPlan.Cell cell : PLAN.cells()) {
      TileEntityEscalatorCell original = load(save(cell), cell.pos);
      assertEquals(PLAN.low(), original.low());
      assertEquals(PLAN.high(), original.high());
      assertTrue(original.inOwnRun());
      TileEntityEscalatorCell copy = load(save(cell), cell.pos.add(MOVED));
      assertEquals(PLAN.low().add(MOVED), copy.low());
      assertEquals(PLAN.high().add(MOVED), copy.high());
      assertTrue(copy.inOwnRun());
      assertFalse(copy.sameRun(original));
    }
  }

  @Test
  void aCellSavedWithoutOffsetsKeepsItsRunAndACopyOfItHasNone() {
    RunPlan.Cell cell = PLAN.cells().get(5);
    NBTTagCompound old = save(cell);
    old.removeTag("dl");
    old.removeTag("dh");
    TileEntityEscalatorCell original = load(old, cell.pos);
    assertEquals(PLAN.low(), original.low());
    assertTrue(original.inOwnRun());
    assertFalse(load(old, cell.pos.add(MOVED)).inOwnRun());
  }
}
