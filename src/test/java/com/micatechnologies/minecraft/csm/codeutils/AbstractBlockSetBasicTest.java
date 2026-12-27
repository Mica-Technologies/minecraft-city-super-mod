package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A set's fence, slab and stairs are as hard, blast proof and bright as its block. */
class AbstractBlockSetBasicTest {

  private static final String NAME = "test_block_set";

  private static TestSet set;

  /** A lit, tough set. */
  private static final class TestSet extends AbstractBlockSetBasic {

    TestSet() {
      super(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0.4F, 255);
    }

    @Override
    public String getBlockRegistryName() {
      return NAME;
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

  @BeforeAll
  static void build() {
    Bootstrap.register();
    set = new TestSet();
  }

  private static Block variant(String suffix) {
    return CsmRegistry.getBlock(NAME + suffix);
  }

  @Test
  @SuppressWarnings("deprecation")
  void variantsMatchTheirBlock() {
    for (String suffix : new String[]{"_fence", "_slab", "_slab_double", "_stairs"}) {
      Block block = variant(suffix);
      assertEquals(set.getExplosionResistance(null), block.getExplosionResistance(null), 1e-4F,
          suffix);
      assertEquals(set.getLightValue(set.getDefaultState()),
          block.getLightValue(block.getDefaultState()), suffix);
      assertEquals(set.getBlockHardness(set.getDefaultState(), null, BlockPos.ORIGIN),
          block.getBlockHardness(block.getDefaultState(), null, BlockPos.ORIGIN), 1e-4F, suffix);
    }
  }

  @Test
  @SuppressWarnings("deprecation")
  void lightPassesTheFence() {
    Block fence = variant("_fence");
    assertEquals(0, fence.getLightOpacity(fence.getDefaultState()));
  }

  @Test
  void aDoubleSlabIsTwoOfItsOwnSlab() {
    AbstractBlockSlab single = (AbstractBlockSlab) variant("_slab");
    AbstractBlockSlab pair = (AbstractBlockSlab) variant("_slab_double");
    assertSame(single, pair.getSingleSlab());
    assertSame(single, single.getSingleSlab());
    assertEquals(BlockSlab.EnumBlockHalf.BOTTOM, single.getDefaultState().getValue(BlockSlab.HALF));
  }
}
