package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.micatechnologies.minecraft.csm.codeutils.light.LightTestWorld;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Getting up from a seat never puts the rider into a wall. */
class EntityCsmSeatExitTest {

  private static final int FLOOR = 10;
  private static final BlockPos SEAT = new BlockPos(8, FLOOR + 1, 8);
  private static final double WIDTH = 0.6;
  private static final double HEIGHT = 1.8;

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  private static World world() {
    return new LightTestWorld(-1, -1, 1, 1, FLOOR);
  }

  /** The exit of a seat facing north: a block in front of it, on the floor. */
  private static Vec3d exit(World world) {
    return EntityCsmSeat.findExit(world, SEAT, 8.5, FLOOR + 1, 7.5, WIDTH, HEIGHT);
  }

  private static void wall(World world, BlockPos foot) {
    world.setBlockState(foot, Blocks.STONE.getDefaultState(), 2);
    world.setBlockState(foot.up(), Blocks.STONE.getDefaultState(), 2);
  }

  @Test
  void theSeatsOwnExitWhenItIsFree() {
    Vec3d exit = exit(world());
    assertNotNull(exit);
    assertEquals(8.5, exit.x);
    assertEquals(FLOOR + 1, exit.y);
    assertEquals(7.5, exit.z);
  }

  @Test
  void besideTheSeatWhenAWallIsInFront() {
    World world = world();
    wall(world, SEAT.north());
    Vec3d exit = exit(world);
    assertNotNull(exit);
    assertEquals(8.5, exit.z);
    assertEquals(1.0, Math.abs(exit.x - 8.5));
  }

  @Test
  void onTheSeatWhenItIsWalledInAndNowhereWithoutHeadroom() {
    World world = world();
    wall(world, SEAT.north());
    wall(world, SEAT.east());
    wall(world, SEAT.west());
    Vec3d exit = exit(world);
    assertNotNull(exit);
    assertEquals(8.5, exit.x);
    assertEquals(8.5, exit.z);
    world.setBlockState(SEAT.up(), Blocks.STONE.getDefaultState(), 2);
    assertNull(exit(world));
  }
}
