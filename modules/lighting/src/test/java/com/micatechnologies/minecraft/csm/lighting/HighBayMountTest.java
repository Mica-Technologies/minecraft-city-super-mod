package com.micatechnologies.minecraft.csm.lighting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.BlockRotatableNSEWFactory;
import com.micatechnologies.minecraft.csm.codeutils.BlockRotatableNSEWUDFactory;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;
import java.lang.reflect.Proxy;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The slim high bay mounts do not suffocate a player who stands in their cell. */
class HighBayMountTest {

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  @Test
  void mountsLeaveRoomInTheirCell() {
    CsmBlockSettings mount =
        CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 1F, 10F).fullCube();
    for (Block block : new Block[]{
        new BlockRotatableNSEWFactory("hbm", mount.box(7, 0, 0, 9, 16, 16)),
        new BlockBallastMount("hbm2", mount.box(7, -6, 0, 9, 16, 16)),
        new BlockRotatableNSEWUDFactory("highbaymount", mount.box(6, -4, 6, 10, 16, 10))}) {
      String name = String.valueOf(block.getRegistryName());
      assertFalse(block.getDefaultState().causesSuffocation(), name);
      assertFalse(block.getDefaultState().isBlockNormalCube(), name);
      assertTrue(block.isFullCube(block.getDefaultState()), name);
    }
  }

  /** A ballast hanging below its block shows in the outline but does not collide there. */
  @Test
  void ballastCollidesOnlyFromTheBottomOfItsBlock() {
    BlockBallastMount block = new BlockBallastMount("fbm2",
        CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 1F, 10F)
            .box(7, -6, -16, 9, 16, 16));
    IBlockAccess world = (IBlockAccess) Proxy.newProxyInstance(getClass().getClassLoader(),
        new Class<?>[]{IBlockAccess.class}, (proxy, method, args) ->
            method.getReturnType() == IBlockState.class ? block.getDefaultState() : null);
    AxisAlignedBB outline = block.getBoundingBox(block.getDefaultState(), world, BlockPos.ORIGIN);
    AxisAlignedBB collision =
        block.getCollisionBoundingBox(block.getDefaultState(), world, BlockPos.ORIGIN);
    assertEquals(-0.375, outline.minY);
    assertEquals(0.0, collision.minY);
    assertEquals(outline.maxY, collision.maxY);
    assertEquals(outline.minZ, collision.minZ);
  }
}
