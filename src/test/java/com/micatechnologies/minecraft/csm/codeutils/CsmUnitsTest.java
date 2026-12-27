package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.light.LightTestWorld;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Units of several blocks: their shape turned to each facing, and placing and breaking as one. */
class CsmUnitsTest {

  private static final BlockPos AT = new BlockPos(8, 12, 8);

  /** An L: the master, one cell east, one behind that, and one on top of that. */
  private static final int[] CELLS = {1, 0, 0, 1, 0, 1, 1, 1, 1};
  /** Along the bottom, and up the last cell to half a block past its top. */
  private static final CsmUnitShape SHAPE = new CsmUnitShape(CELLS,
      CsmUnitShape.pixelBoxes(2, 0, 4, 32, 8, 32, 20, 8, 20, 28, 40, 28), 1.5);

  private static Master master;
  private static Part part;

  private static final class Master extends AbstractBlockRotatableNSEW implements ICsmUnitMaster {

    Master() {
      super(Material.IRON, SoundType.METAL, "pickaxe", 1, 2F, 10F, 0F, 0);
    }

    @Override
    public String getBlockRegistryName() {
      return "test_unit_master";
    }

    @Override
    public List<BlockPos> unitCells(BlockPos at, IBlockState state) {
      return SHAPE.cells(at, state.getValue(FACING));
    }

    @Override
    public IBlockState unitPart(IBlockState state, int cell) {
      return part.getDefaultState().withProperty(AbstractBlockUnitTowardPart.TOWARD,
          SHAPE.stepToMaster(cell, state.getValue(FACING)));
    }

    @Nullable
    @Override
    public AxisAlignedBB unitCellBox(IBlockAccess world, BlockPos at, IBlockState state,
        BlockPos cell) {
      return SHAPE.cellBox(at, state.getValue(FACING), cell);
    }

    @Override
    public AxisAlignedBB unitOutline(IBlockAccess world, BlockPos at, IBlockState state) {
      return SHAPE.outline(at, state.getValue(FACING));
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
      CsmUnits.removeParts(world, pos, state);
      super.breakBlock(world, pos, state);
    }

    @Override
    public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source,
        BlockPos pos) {
      return SHAPE.masterBox();
    }

    @Override
    public boolean getBlockIsOpaqueCube(IBlockState state) {
      return false;
    }

    @Override
    public boolean getBlockIsFullCube(IBlockState state) {
      return false;
    }

    @Override
    public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
        @Nullable EnumFacing facing) {
      return false;
    }

    @Override
    @Nonnull
    public BlockRenderLayer getBlockRenderLayer() {
      return BlockRenderLayer.SOLID;
    }
  }

  private static final class Part extends AbstractBlockUnitTowardPart {

    Part() {
      super(Material.IRON, SoundType.METAL, "pickaxe", 0, 2F, 4F, Master.class);
    }

    @Override
    public String getBlockRegistryName() {
      return "test_unit_part";
    }
  }

  @BeforeAll
  static void build() {
    Bootstrap.register();
    master = new Master();
    part = new Part();
  }

  private static World world() {
    return new LightTestWorld(-1, -1, 1, 1, 10);
  }

  private static IBlockState facing(EnumFacing facing) {
    return master.getDefaultState().withProperty(AbstractBlockRotatableNSEW.FACING, facing);
  }

  private static World built(EnumFacing facing) {
    World world = world();
    world.setBlockState(AT, facing(facing), 3);
    assertEquals(3, CsmUnits.fillParts(world, AT, facing(facing)));
    return world;
  }

  private static Block at(World world, BlockPos pos) {
    return world.getBlockState(pos).getBlock();
  }

  // --- the shape -----------------------------------------------------------------------------

  @Test
  void theFootprintTurnsWithTheFacing() {
    assertEquals(new BlockPos(1, 0, 1), SHAPE.offset(1, EnumFacing.NORTH));
    assertEquals(new BlockPos(-1, 0, 1), SHAPE.offset(1, EnumFacing.EAST));
    assertEquals(new BlockPos(-1, 0, -1), SHAPE.offset(1, EnumFacing.SOUTH));
    assertEquals(new BlockPos(1, 0, -1), SHAPE.offset(1, EnumFacing.WEST));
    assertEquals(3, SHAPE.cellCount());
    assertEquals(1, SHAPE.topLayer());
  }

  @Test
  void theStepsLeadToTheMaster() {
    for (EnumFacing facing : EnumFacing.HORIZONTALS) {
      List<BlockPos> cells = SHAPE.cells(AT, facing);
      for (int i = 0; i < cells.size(); i++) {
        BlockPos p = cells.get(i);
        assertEquals(i, SHAPE.indexOf(AT, facing, p));
        for (int steps = 0; !p.equals(AT); steps++) {
          assertTrue(steps < cells.size(), "cell " + i + " facing " + facing);
          p = p.offset(SHAPE.stepToMaster(SHAPE.indexOf(AT, facing, p), facing));
        }
      }
    }
  }

  @Test
  void aCellHasItsShareOfTheBoxes() {
    assertEquals(new AxisAlignedBB(0.125, 0, 0.25, 1, 0.5, 1), SHAPE.masterBox());
    assertEquals(new AxisAlignedBB(0, 0, 0.25, 1, 0.5, 1),
        SHAPE.cellBox(AT, EnumFacing.NORTH, AT.east()));
    // the upright reaches past the cell's top, but no more than half a block
    assertEquals(new AxisAlignedBB(0, 0, 0, 1, 1.5, 1),
        SHAPE.cellBox(AT, EnumFacing.NORTH, AT.add(1, 0, 1)));
    assertEquals(new AxisAlignedBB(0.25, 0, 0.25, 0.75, 1.5, 0.75),
        SHAPE.cellBox(AT, EnumFacing.NORTH, AT.add(1, 1, 1)));
    assertEquals(new AxisAlignedBB(8.125, 12, 8.25, 10, 14.5, 10),
        SHAPE.outline(AT, EnumFacing.NORTH));
  }

  @Test
  void theMasterAndFarCellsAreNotParts() {
    assertNull(SHAPE.cellBox(AT, EnumFacing.NORTH, AT));
    assertNull(SHAPE.cellBox(AT, EnumFacing.NORTH, AT.west()));
    // one key range further along z, where a key without a range check would come round again
    assertNull(SHAPE.cellBox(AT, EnumFacing.NORTH, AT.add(1, -1, 1024)));
  }

  @Test
  void aCellNoBoxReachesGetsASlab() {
    CsmUnitShape shape = new CsmUnitShape(new int[]{0, 1, 0},
        CsmUnitShape.pixelBoxes(0, 0, 0, 16, 16, 16), 1);
    assertEquals(CsmUnitShape.SLAB, shape.cellBox(AT, EnumFacing.EAST, AT.up()));
  }

  @Test
  void aCellOnItsOwnIsRefused() {
    assertThrows(IllegalArgumentException.class, () -> new CsmUnitShape(new int[]{2, 0, 0},
        CsmUnitShape.pixelBoxes(0, 0, 0, 16, 16, 16), 1));
  }

  // --- in a world ----------------------------------------------------------------------------

  @Test
  void everyPartFindsItsMaster() {
    for (EnumFacing facing : EnumFacing.HORIZONTALS) {
      World world = built(facing);
      List<BlockPos> cells = SHAPE.cells(AT, facing);
      for (int i = 0; i < cells.size(); i++) {
        BlockPos p = cells.get(i);
        assertEquals(AT, part.findMaster(world, p));
        assertEquals(SHAPE.cellBox(AT, facing, p),
            part.getBoundingBox(world.getBlockState(p), world, p));
        assertEquals(i, SHAPE.findCell(world, p, facing, s -> s.getBlock() == master));
      }
      assertNull(part.findMaster(world, AT));
      assertNull(part.findMaster(world, AT.down(2)));
    }
  }

  @Test
  void breakingAnyCellTakesTheWholeUnit() {
    for (int broken = -1; broken < SHAPE.cellCount(); broken++) {
      World world = built(EnumFacing.EAST);
      List<BlockPos> cells = SHAPE.cells(AT, EnumFacing.EAST);
      world.setBlockToAir(broken < 0 ? AT : cells.get(broken));
      assertEquals(Blocks.AIR, at(world, AT), "broken from " + broken);
      for (BlockPos p : cells) {
        assertEquals(Blocks.AIR, at(world, p), "broken from " + broken);
      }
      assertFalse(CsmUnits.GUARD.isActive());
    }
  }

  @Test
  void fillingLeavesWhatIsInTheWay() {
    World world = world();
    BlockPos taken = SHAPE.cells(AT, EnumFacing.NORTH).get(2);
    world.setBlockState(taken, Blocks.STONE.getDefaultState(), 3);
    world.setBlockState(AT, facing(EnumFacing.NORTH), 3);
    assertEquals(2, CsmUnits.fillParts(world, AT, facing(EnumFacing.NORTH)));
    world.setBlockToAir(AT);
    assertEquals(Blocks.STONE, at(world, taken));
  }

  @Test
  void anOrphanIsASlabThatBreaksAlone() {
    World world = world();
    world.setBlockState(AT, part.getDefaultState(), 3);
    assertNull(part.findMaster(world, AT));
    assertEquals(CsmUnitShape.SLAB, part.getBoundingBox(world.getBlockState(AT), world, AT));
    world.setBlockToAir(AT);
    assertEquals(Blocks.AIR, at(world, AT));
  }

  @Test
  void placingIsAllOrNothing() {
    IBlockState state = facing(EnumFacing.SOUTH);
    World world = world();
    world.setBlockState(AT, state, 3);
    assertTrue(CsmUnits.placeParts(world, AT, state, null, p -> null));
    for (BlockPos p : SHAPE.cells(AT, EnumFacing.SOUTH)) {
      assertEquals(part, at(world, p));
    }

    World full = world();
    BlockPos taken = SHAPE.cells(AT, EnumFacing.SOUTH).get(2);
    full.setBlockState(taken, Blocks.STONE.getDefaultState(), 3);
    full.setBlockState(AT, state, 3);
    BlockPos[] told = new BlockPos[1];
    assertFalse(CsmUnits.placeParts(full, AT, state, null, p -> {
      told[0] = p;
      return new TextComponentString("");
    }));
    assertEquals(taken, told[0]);
    assertEquals(Blocks.AIR, at(full, AT));
    assertEquals(Blocks.AIR, at(full, SHAPE.cells(AT, EnumFacing.SOUTH).get(0)));
    assertEquals(Blocks.STONE, at(full, taken));
  }

  @Test
  void theGuardIsPutBackAfterAFailure() {
    CsmUnitGuard guard = new CsmUnitGuard();
    assertThrows(IllegalStateException.class, () -> guard.run(() -> {
      assertTrue(guard.isActive());
      guard.run(() -> assertTrue(guard.isActive()));
      assertTrue(guard.isActive());
      throw new IllegalStateException();
    }));
    assertFalse(guard.isActive());
  }
}
