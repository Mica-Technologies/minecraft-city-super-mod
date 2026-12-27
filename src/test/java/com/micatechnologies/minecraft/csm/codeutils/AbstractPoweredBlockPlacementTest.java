package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.light.LightTestWorld;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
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

/** A redstone-reactive block knows its power as soon as it is put down, however it got there. */
class AbstractPoweredBlockPlacementTest {

  private static final BlockPos POS = new BlockPos(8, 11, 8);

  private static Lamp lamp;

  /** Nothing but the base class. */
  private static final class Lamp extends AbstractPoweredBlockRotatableNSEWUD {

    Lamp() {
      super(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0);
    }

    @Override
    public String getBlockRegistryName() {
      return "test_powered_lamp";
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
    lamp = new Lamp();
  }

  private static boolean powered(World world) {
    return world.getBlockState(POS).getValue(AbstractPoweredBlockRotatableNSEWUD.POWERED);
  }

  @Test
  void setBesideLivePower() {
    World world = new LightTestWorld(-1, -1, 1, 1, 10);
    world.setBlockState(POS.east(), Blocks.REDSTONE_BLOCK.getDefaultState(), 3);
    world.setBlockState(POS, lamp.getDefaultState(), 2);
    assertTrue(powered(world));
  }

  @Test
  void followsItsNeighboursAndKeepsItsFacing() {
    World world = new LightTestWorld(-1, -1, 1, 1, 10);
    IBlockState west = lamp.getDefaultState()
        .withProperty(AbstractPoweredBlockRotatableNSEWUD.FACING, EnumFacing.WEST);
    world.setBlockState(POS, west, 3);
    assertFalse(powered(world));
    world.setBlockState(POS.east(), Blocks.REDSTONE_BLOCK.getDefaultState(), 3);
    assertTrue(powered(world));
    assertEquals(EnumFacing.WEST,
        world.getBlockState(POS).getValue(AbstractPoweredBlockRotatableNSEWUD.FACING));
    world.setBlockToAir(POS.east());
    assertFalse(powered(world));
  }
}
