package com.micatechnologies.minecraft.csm.furniture.residential;

import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * How the Residential lamps follow redstone: a lamp remembers whether it was powered
 * ({@link #POWERED}, stored), and only a change of power switches it -- on when power comes, off
 * when it goes -- so a light switch on the wall works it and a click still does in between.
 *
 * @since 2026.9
 */
public final class LampSwitching {

  /** Whether the lamp is on. */
  public static final PropertyBool LIT = PropertyBool.create("lit");
  /** Whether redstone powered the lamp when it last looked. */
  public static final PropertyBool POWERED = PropertyBool.create("powered");

  private LampSwitching() {
  }

  /**
   * Switches the lamp at {@code pos} if its power has changed (server side).
   *
   * @param world the world
   * @param pos   the lamp
   * @param state its state
   */
  public static void follow(World world, BlockPos pos, IBlockState state) {
    if (world.isRemote) {
      return;
    }
    boolean powered = world.isBlockPowered(pos);
    if (powered != state.getValue(POWERED)) {
      world.setBlockState(pos, state.withProperty(POWERED, powered).withProperty(LIT, powered),
          3);
    }
  }

  /**
   * The same for a lamp that is more than one block, or a fire: only its record of the power is
   * written here, and {@code light} turns it on or off if it is not already.
   *
   * @param world the world
   * @param pos   the lamp
   * @param state its state
   * @param light lights the lamp, or puts it out
   */
  public static void follow(World world, BlockPos pos, IBlockState state, Lighter light) {
    if (world.isRemote) {
      return;
    }
    boolean powered = world.isBlockPowered(pos);
    if (powered != state.getValue(POWERED)) {
      IBlockState next = state.withProperty(POWERED, powered);
      world.setBlockState(pos, next, 3);
      if (powered != state.getValue(LIT)) {
        light.setLit(world, pos, next, powered);
      }
    }
  }

  /** The click of a lamp's switch (server side). */
  public static void click(World world, BlockPos pos, float pitch) {
    world.playSound(null, pos, SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, SoundCategory.BLOCKS,
        0.3F, pitch);
  }

  /** The state of a lamp from its metadata: its facing below, then lit (4) and powered (8). */
  public static IBlockState fromMeta(IBlockState facing, int meta) {
    return facing.withProperty(LIT, (meta & 4) != 0).withProperty(POWERED, (meta & 8) != 0);
  }

  /** The bits of a lamp's metadata above its facing. */
  public static int toMeta(IBlockState state) {
    return (state.getValue(LIT) ? 4 : 0) | (state.getValue(POWERED) ? 8 : 0);
  }

  /** Turns a lamp at a position on or off. */
  @FunctionalInterface
  public interface Lighter {

    void setLit(World world, BlockPos pos, IBlockState state, boolean lit);
  }
}
