package com.micatechnologies.minecraft.csm.buildingmaterials;

import javax.annotation.Nonnull;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A garage door that is not at rest: exists only on the door's anchor block, only while the door
 * is moving or stopped part-way.
 *
 * <p>Where it is comes from {@link AbstractTileEntityMovingDoor}, and the renderer draws the door
 * there. A command (open, close, stop, or a toggle, which stops a moving door and
 * reverses a stopped one, as a one-button opener does) sets a new starting point. On the server,
 * when the position reaches the end it is heading for, every block of the door is set to rest open
 * or closed; that state asks for no tile entity, and {@link #shouldRefresh} lets this one go with
 * it. See {@link BlockGarageDoor}.</p>
 *
 * @version 1.2
 * @since 2026.9
 */
public class TileEntityGarageDoor extends AbstractTileEntityMovingDoor {

  /** Blocks a second: a real door is about a fifth of that, too slow to stand and wait for. */
  static final double SPEED = 1.0;
  /**
   * The sectional door's track, in blocks: the radius of the bend from the vertical to the
   * horizontal, which starts at the top of the opening.
   */
  static final double BEND = 0.375;
  /**
   * The door's mid-plane, z in the north-facing model frame: just behind the wall, a pixel and a
   * half past the opening's inside face (z 0). SHARED with gen_garage_doors.PLANE_Z.
   */
  static final double PLANE = -1.5 / 16.0;

  private int width = 1;
  private int height = 1;
  /** How many blocks of the door reach further anticlockwise than the anchor, on higher courses. */
  private int before;

  /**
   * Starts the door moving from rest. Called on the server as the door leaves its resting state.
   *
   * @param width  the door's width in blocks
   * @param height its height
   * @param before how much further anticlockwise than the anchor it reaches
   * @param from   where it starts: 0 closed, 1 open
   * @param dir    +1 to open, -1 to close
   * @param now    the world tick
   *
   * @since 1.1
   */
  void begin(int width, int height, int before, double from, int dir, long now) {
    this.width = width;
    this.height = height;
    this.before = before;
    begin(from, dir, now);
  }

  /**
   * Obeys a command given while the door is not at rest.
   *
   * @param command what was asked
   * @param now     the world tick
   *
   * @since 1.1
   */
  void command(BlockGarageDoor.Command command, long now) {
    command(command, now, SoundEvents.BLOCK_PISTON_EXTEND, 0.6F);
  }

  public int getWidth() {
    return width;
  }

  public int getHeight() {
    return height;
  }

  /**
   * How many blocks of the door reach further anticlockwise than this one, the anchor: none but
   * for a door whose bottom course stops short of that side.
   *
   * @return the blocks
   */
  public int getBefore() {
    return before;
  }

  /**
   * How far the door has to travel, in blocks, from closed to open: a roll-up's curtain up out of
   * the opening, a sectional door's bottom edge up past the opening and round the bend.
   *
   * @return the travel
   *
   * @since 1.0
   */
  public double travel() {
    if (getBlockType() instanceof BlockGarageDoor
        && ((BlockGarageDoor) getBlockType()).kind() == BlockGarageDoor.Kind.SECTIONAL) {
      return height + Math.PI * BEND / 2;
    }
    return height;
  }

  @Override
  public long duration() {
    return Math.max(10L, Math.round(travel() / SPEED * 20.0));
  }

  @Override
  void arrived(boolean open) {
    IBlockState state = world.getBlockState(pos);
    if (state.getBlock() instanceof BlockGarageDoor) {
      ((BlockGarageDoor) state.getBlock()).finish(world, pos,
          state.getValue(BlockGarageDoor.FACING), open);
    }
  }

  /**
   * Goes when the door comes to rest (or the block is no longer a door).
   *
   * @since 1.0
   */
  @Override
  public boolean shouldRefresh(World world, BlockPos pos, @Nonnull IBlockState oldState,
      @Nonnull IBlockState newState) {
    return oldState.getBlock() != newState.getBlock()
        || newState.getValue(BlockGarageDoor.MOTION) != BlockGarageDoor.Motion.ANCHOR;
  }

  // NBT keys, short as every CSM tile entity's are.
  private static final String KEY_W = "w";
  private static final String KEY_H = "h";
  private static final String KEY_BEFORE = "b";

  @Override
  public void readNBT(NBTTagCompound compound) {
    super.readNBT(compound);
    width = Math.max(1, Math.min(BlockGarageDoor.MAX_BLOCKS, compound.getInteger(KEY_W)));
    height = Math.max(1, Math.min(BlockGarageDoor.MAX_BLOCKS, compound.getInteger(KEY_H)));
    before = Math.max(0, Math.min(width - 1, compound.getInteger(KEY_BEFORE)));
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setInteger(KEY_W, width);
    compound.setInteger(KEY_H, height);
    if (before > 0) {
      compound.setInteger(KEY_BEFORE, before);
    }
    return super.writeNBT(compound);
  }

  /**
   * The whole door and the ceiling a sectional door runs back under.
   *
   * @since 1.0
   */
  @Override
  @SideOnly(Side.CLIENT)
  @Nonnull
  public AxisAlignedBB getRenderBoundingBox() {
    IBlockState state = world.getBlockState(pos);
    EnumFacing f = state.getBlock() instanceof BlockGarageDoor
        ? state.getValue(BlockGarageDoor.FACING) : EnumFacing.NORTH;
    BlockPos near = pos.offset(f.rotateYCCW(), before);
    BlockPos far = near.offset(f.rotateY(), width).up(height + 1);
    return new AxisAlignedBB(near, far).union(new AxisAlignedBB(near.offset(f, height + 1)))
        .grow(1.0);
  }
}
