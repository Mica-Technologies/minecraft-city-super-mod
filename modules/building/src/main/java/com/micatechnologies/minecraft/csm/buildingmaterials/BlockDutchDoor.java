package com.micatechnologies.minecraft.csm.buildingmaterials;

import javax.annotation.Nonnull;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A Dutch door ({@code door_dutch_<finish>}) or a horse-stall door ({@code door_stall_<finish>},
 * bars in its top half): a leaf cut across at the middle, so the top half opens on its own.
 *
 * <p><b>Clicks:</b> the upper half of a shut door opens or shuts the top alone; the lower half
 * opens or shuts the whole door, the top with it. A whole door opened while its top already
 * stood open swings only its lower half. Clicking the top of a door standing wide open shuts the
 * whole door. A pair does it together. Redstone and a keypad open the whole door.</p>
 *
 * <p><b>Stored:</b> as every {@link BlockBuildingDoor}, except that the upper half's
 * {@link #REVERSED} bit says the TOP IS OPEN. A Dutch door always swings in, so the bit is free:
 * it cannot be reversed (the Door Swing Tool refuses it), a new door never copies it from its
 * partner, and it takes no closer. Upper meta {@code 8 | hingeRight 1 | topOpen 4}; the lower
 * half is a door's ({@code facing S0 W1 N2 E3 | open 4}).</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class BlockDutchDoor extends BlockBuildingDoor {

  /**
   * Constructs a {@link BlockDutchDoor}.
   *
   * @param registryName {@code door_dutch_<finish>} or {@code door_stall_<finish>}
   *
   * @since 1.0
   */
  public BlockDutchDoor(String registryName) {
    super(registryName);
  }

  /** The top's bit in the whole door's state. */
  static boolean topOpen(IBlockState door) {
    return door.getValue(REVERSED);
  }

  @Override
  public boolean outward(IBlockState door) {
    return outswing();
  }

  @Override
  protected boolean reversible() {
    return false;
  }

  @Override
  public boolean takesCloser() {
    return false;
  }

  @Override
  public boolean centrable() {
    return true;
  }

  @Override
  boolean drawnReversed(IBlockState door) {
    return false;
  }

  @Override
  protected void toggle(World world, BlockPos lowerPos, IBlockState door, BlockPos clicked,
      EntityPlayer player) {
    if (!clicked.equals(lowerPos) && !door.getValue(OPEN)) {
      boolean open = !topOpen(door);
      setTop(world, lowerPos, open);
      BlockPos p = partner(world, lowerPos, door);
      BlockBuildingDoor other = p == null ? null : doorAt(world, p);
      if (other instanceof BlockDutchDoor) {
        ((BlockDutchDoor) other).setTop(world, p, open);
      }
      return;
    }
    setOpen(world, lowerPos, !door.getValue(OPEN), true);
  }

  /** Opens or shuts the top alone, of a door that is shut. */
  void setTop(World world, BlockPos lowerPos, boolean open) {
    IBlockState lower = world.getBlockState(lowerPos);
    IBlockState upper = world.getBlockState(lowerPos.up());
    if (lower.getBlock() != this || upper.getBlock() != this || lower.getValue(OPEN)
        || upper.getValue(REVERSED) == open) {
      return;
    }
    world.setBlockState(lowerPos.up(), upper.withProperty(REVERSED, open), 10);
    startMove(world, lowerPos, open, MOVE_UPPER);
  }

  /**
   * The whole door opens or shuts. Opened with its top already open, only the lower half moves,
   * and the top's bit is cleared: the door is open whole now.
   */
  @Override
  protected void swing(World world, BlockPos lowerPos, boolean open, boolean byHand) {
    IBlockState lower = world.getBlockState(lowerPos);
    IBlockState upper = world.getBlockState(lowerPos.up());
    if (lower.getBlock() != this || upper.getBlock() != this) {
      return;
    }
    if (lower.getValue(OPEN) != open) {
      boolean top = upper.getValue(REVERSED);
      world.setBlockState(lowerPos, lower.withProperty(OPEN, open), 10);
      if (top) {
        world.setBlockState(lowerPos.up(), upper.withProperty(REVERSED, false), 10);
      }
      startMove(world, lowerPos, open, open && top ? MOVE_LOWER : MOVE_BOTH);
    }
    armOrDisarm(world, lowerPos, open, byHand, world.getBlockState(lowerPos.up()));
  }

  /** The upper half stands open while the door or its top is open. */
  @Override
  @Nonnull
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    IBlockState door = getActualState(state, source, pos);
    if (door.getValue(HALF) == Half.UPPER && topOpen(door)) {
      door = door.withProperty(OPEN, true);
    }
    double shift = centredAt(source, pos) ? DoorCentring.shiftZ(outward(door)) / 16 : 0;
    return leafBox(door, outward(door), shift);
  }
}
