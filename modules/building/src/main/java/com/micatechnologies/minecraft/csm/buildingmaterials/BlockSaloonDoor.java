package com.micatechnologies.minecraft.csm.buildingmaterials;

import javax.annotation.Nonnull;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A western saloon door ({@code door_saloon_<finish>}): a short leaf hung at chest height, open
 * above and below, on double-acting spring hinges. It hangs on the middle of its cell, swings away
 * from whoever clicks it -- in from outside, out from inside -- and falls shut by itself a moment
 * later. Pairs, keypads and redstone work as on any {@link BlockBuildingDoor}.
 *
 * <p><b>Stored:</b> a door's metadata. The upper half's {@link #REVERSED} bit is the way it last
 * swung (set as it opens, toward the side away from the click), so the Door Swing Tool refuses it,
 * and its springs are its closer: it takes none.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class BlockSaloonDoor extends BlockBuildingDoor {

  /** How long a saloon door stands open before its springs shut it, in ticks. */
  static final int SPRING_TICKS = 30;
  /** SHARED with gen_wood_doors.SALOON_*: the leaf's foot in the lower half, its top in the upper. */
  static final double LEAF_FOOT = 6.0 / 16;
  static final double LEAF_TOP = 9.0 / 16;

  /**
   * Constructs a {@link BlockSaloonDoor}.
   *
   * @param registryName {@code door_saloon_<finish>}
   *
   * @since 1.0
   */
  public BlockSaloonDoor(String registryName) {
    super(registryName);
  }

  @Override
  public boolean shutsItself() {
    return true;
  }

  @Override
  protected int closerTicks() {
    return SPRING_TICKS;
  }

  @Override
  protected boolean reversible() {
    return false;
  }

  @Override
  public boolean centrable() {
    return true;
  }

  /** Always on the middle of its cell, panes beside it or not. */
  @Override
  public boolean centred(IBlockAccess world, BlockPos lowerPos,
      net.minecraft.util.EnumFacing facing) {
    return true;
  }

  /**
   * Opening, it first turns to swing away from the player, and its pair with it; shutting, it
   * swings back the way it opened.
   */
  @Override
  protected void toggle(World world, BlockPos lowerPos, IBlockState door, BlockPos clicked,
      EntityPlayer player) {
    if (!door.getValue(OPEN)) {
      // From inside, the leaf swings out; the kind swings in, so out is the reversed way.
      boolean out = inside(player, lowerPos, door.getValue(FACING));
      boolean reversed = out != outswing();
      if (door.getValue(REVERSED) != reversed) {
        setReversed(world, lowerPos, reversed);
        BlockPos p = partner(world, lowerPos, door);
        if (p != null && doorAt(world, p) instanceof BlockSaloonDoor) {
          ((BlockSaloonDoor) doorAt(world, p)).setReversed(world, p, reversed);
        }
      }
    }
    setOpen(world, lowerPos, !door.getValue(OPEN), true);
  }

  /** Only the leaf: open above and below it. */
  @Override
  @Nonnull
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    AxisAlignedBB box = super.getBlockBoundingBox(state, source, pos);
    return state.getValue(HALF) == Half.LOWER
        ? new AxisAlignedBB(box.minX, LEAF_FOOT, box.minZ, box.maxX, 1, box.maxZ)
        : new AxisAlignedBB(box.minX, 0, box.minZ, box.maxX, LEAF_TOP, box.maxZ);
  }
}
