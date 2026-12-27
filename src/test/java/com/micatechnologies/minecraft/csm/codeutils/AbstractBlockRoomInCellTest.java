package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.light.LightTestWorld;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A pole or a signal still counts as a full cube to what stands on it or joins it, but not to a
 * player in its cell.
 */
class AbstractBlockRoomInCellTest {

  private static Thin thin;
  private static Cube cube;

  /** A whole cube. */
  private static class Cube extends AbstractBlock {

    Cube() {
      super(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0);
    }

    @Override
    public String getBlockRegistryName() {
      return "test_whole_cube";
    }

    @Override
    public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
      return SQUARE_BOUNDING_BOX;
    }

    @Override
    public boolean getBlockIsOpaqueCube(IBlockState state) {
      return false;
    }

    @Override
    public boolean getBlockIsFullCube(IBlockState state) {
      return true;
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

  /** One that leaves room. */
  private static final class Thin extends Cube {

    @Override
    public String getBlockRegistryName() {
      return "test_thin_cube";
    }

    @Override
    protected boolean leavesRoomInCell(IBlockState state) {
      return true;
    }
  }

  @BeforeAll
  static void build() {
    Bootstrap.register();
    thin = new Thin();
    cube = new Cube();
  }

  @Test
  void onlyTheWholeCubeShutsAPlayerIn() {
    IBlockState state = thin.getDefaultState();
    assertFalse(state.causesSuffocation());
    assertFalse(state.isNormalCube());
    assertFalse(state.isBlockNormalCube());
    assertEquals(1.0F, state.getAmbientOcclusionLightValue());
    IBlockState whole = cube.getDefaultState();
    assertTrue(whole.causesSuffocation());
    assertTrue(whole.isNormalCube());
    assertTrue(whole.isBlockNormalCube());
  }

  @Test
  void bothStillCarryWhatStandsOnThem() {
    World world = new LightTestWorld(-1, -1, 1, 1, 10);
    BlockPos pos = new BlockPos(8, 11, 8);
    for (AbstractBlock block : new AbstractBlock[]{thin, cube}) {
      IBlockState state = block.getDefaultState();
      assertTrue(state.isFullCube());
      assertTrue(state.isTopSolid());
      assertEquals(BlockFaceShape.SOLID, state.getBlockFaceShape(world, pos, EnumFacing.NORTH));
      assertTrue(block.shouldCheckWeakPower(state, world, pos, EnumFacing.NORTH));
    }
    assertTrue(Blocks.STONE.getDefaultState().isNormalCube());
  }
}
