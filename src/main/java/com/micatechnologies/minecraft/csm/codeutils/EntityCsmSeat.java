package com.micatechnologies.minecraft.csm.codeutils;

import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * An invisible seat a player sits on, for blocks that can be sat in or on: the construction
 * site's portable toilet, and the park benches and picnic tables.
 *
 * <p>It uses the game's own riding: the player mounts the seat, sits in the riding pose, and
 * dismounts by sneaking. A seat carries one rider, so a block that uses it is one person at a
 * time. It lives only while it has a rider and the block it belongs to is still there; it is never
 * saved with a rider, so a world never reloads with an empty seat left behind.</p>
 *
 * <p>When the rider gets off, the game puts them in the first free space it finds around the seat,
 * which from inside a portable toilet could be out through the back wall. The seat moves them on
 * its next update to where the block says they leave (its door), after the game has placed
 * them. If that is blocked it tries beside the seat, then on top of it, and it leaves a rider alone
 * who has been moved elsewhere (a teleport gets them off the seat first).</p>
 *
 * <p>Core registers it ({@code csm:seat}), so a module never touches a Forge registry; a module's
 * block calls {@link #sit}.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public class EntityCsmSeat extends Entity {

  /** The block the seat belongs to; it goes when that block does. Not saved. */
  @Nullable
  private BlockPos anchor;
  @Nullable
  private Block anchorBlock;
  /** Where a rider is put when they get off. */
  private double exitX;
  private double exitY;
  private double exitZ;
  /** A rider who has just got off and is still to be moved to the exit. */
  @Nullable
  private Entity leaving;

  /**
   * How far from the seat a rider who got off can still be: the game puts them at most a block
   * and a half away along each axis and two up. Farther off, something has moved them.
   */
  private static final double LEAVING_RANGE = 3.0;

  /** The highest a rider steps up when let out: onto a slab or a carpet, not a full block. */
  private static final double EXIT_STEP = 0.6;
  /** How high above the seat's own position the rider sits; synced, since the client places the
   *  rider too. */
  private static final DataParameter<Float> RIDER_OFFSET =
      EntityDataManager.createKey(EntityCsmSeat.class, DataSerializers.FLOAT);

  /**
   * Constructs an {@link EntityCsmSeat}, as the game does when it loads or syncs one.
   *
   * @param worldIn the world
   *
   * @since 1.0
   */
  public EntityCsmSeat(World worldIn) {
    super(worldIn);
    setSize(0.1F, 0.1F);
    noClip = true;
    setNoGravity(true);
    setInvisible(true);
  }

  /**
   * Sits {@code player} in the block at {@code anchor}: a seat at {@code (x, y, z)}, the rider
   * facing {@code facing}, and let out at {@code (exitX, exitY, exitZ)}. Refused, with a status
   * message, if the block's seat is taken. Call on the server.
   *
   * @param world       the world
   * @param anchor      the block being sat in
   * @param x           the seat's x
   * @param y           the seat's y
   * @param z           the seat's z
   * @param riderOffset how far above {@code y} the rider sits
   * @param facing      the way the rider faces
   * @param exitX       where the rider leaves, x
   * @param exitY       where the rider leaves, y
   * @param exitZ       where the rider leaves, z
   * @param player      the player
   *
   * @return whether the player sat down
   *
   * @since 1.0
   */
  public static boolean sit(World world, BlockPos anchor, double x, double y, double z,
      double riderOffset, EnumFacing facing, double exitX, double exitY, double exitZ,
      EntityPlayer player) {
    return sit(world, anchor, new AxisAlignedBB(anchor), "gui.csm.seat.taken", x, y, z,
        riderOffset, facing, exitX, exitY, exitZ, player);
  }

  /**
   * As {@link #sit(World, BlockPos, double, double, double, double, EnumFacing, double, double,
   * double, EntityPlayer)}, but the seat counts as taken only if another seat is inside
   * {@code occupancy}, so one block can seat more than one person -- a picnic table seats one on
   * each side.
   *
   * @param world       the world
   * @param anchor      the block being sat on; the seat goes when it does
   * @param occupancy   where another seat makes this one taken
   * @param takenKey    the lang key of the status message when it is taken
   * @param x           the seat's x
   * @param y           the seat's y
   * @param z           the seat's z
   * @param riderOffset how far above {@code y} the rider sits
   * @param facing      the way the rider faces
   * @param exitX       where the rider leaves, x
   * @param exitY       where the rider leaves, y
   * @param exitZ       where the rider leaves, z
   * @param player      the player
   *
   * @return whether the player sat down
   *
   * @since 2026.9
   */
  public static boolean sit(World world, BlockPos anchor, AxisAlignedBB occupancy,
      String takenKey, double x, double y, double z, double riderOffset, EnumFacing facing,
      double exitX, double exitY, double exitZ, EntityPlayer player) {
    List<EntityCsmSeat> taken = world.getEntitiesWithinAABB(EntityCsmSeat.class, occupancy);
    if (!taken.isEmpty()) {
      player.sendStatusMessage(new TextComponentTranslation(takenKey), true);
      return false;
    }
    if (player.isRiding()) {
      return false;
    }
    EntityCsmSeat seat = new EntityCsmSeat(world);
    seat.anchor = anchor.toImmutable();
    seat.anchorBlock = world.getBlockState(anchor).getBlock();
    seat.getDataManager().set(RIDER_OFFSET, (float) riderOffset);
    seat.exitX = exitX;
    seat.exitY = exitY;
    seat.exitZ = exitZ;
    seat.setPositionAndRotation(x, y, z, facing.getHorizontalAngle(), 0F);
    world.spawnEntity(seat);
    player.rotationYaw = facing.getHorizontalAngle();
    player.startRiding(seat);
    return true;
  }

  @Override
  protected void entityInit() {
    dataManager.register(RIDER_OFFSET, 0F);
  }

  @Override
  public double getMountedYOffset() {
    return dataManager.get(RIDER_OFFSET);
  }

  @Override
  protected boolean canBeRidden(@Nonnull Entity entityIn) {
    return true;
  }

  @Override
  protected boolean canFitPassenger(@Nonnull Entity passenger) {
    return getPassengers().isEmpty();
  }

  @Override
  protected void removePassenger(@Nonnull Entity passenger) {
    super.removePassenger(passenger);
    if (!world.isRemote) {
      leaving = passenger;
    }
  }

  /**
   * Lets out a rider who has just got off, then goes; goes too if its block has.
   *
   * @since 1.0
   */
  @Override
  public void onUpdate() {
    super.onUpdate();
    if (world.isRemote) {
      return;
    }
    if (leaving != null) {
      letOut(leaving);
      leaving = null;
    }
    boolean blockGone = anchor == null || world.getBlockState(anchor).getBlock() != anchorBlock;
    if (blockGone || getPassengers().isEmpty()) {
      removePassengers();
      setDead();
    }
  }

  /** Moves a rider who has just got off to the exit, if they are still here to be moved. */
  private void letOut(Entity rider) {
    if (rider.world != world || !rider.isEntityAlive() || rider.isRiding()
        || rider.getDistanceSq(this) > LEAVING_RANGE * LEAVING_RANGE || anchor == null) {
      return;
    }
    Vec3d exit = findExit(world, anchor, exitX, exitY, exitZ, rider.width,
        Math.max(rider.height, 1.8F));
    if (exit != null) {
      rider.setPositionAndUpdate(exit.x, exit.y, exit.z);
    }
  }

  /**
   * Where a rider can be let out: the block's exit if there is room there, else either side of
   * the seat where there is a floor, else on top of the seat. Never the side away from the exit,
   * which may be through the wall the seat backs onto.
   *
   * @param world  the world
   * @param anchor the block sat on
   * @param exitX  the block's exit, x
   * @param exitY  the block's exit, y
   * @param exitZ  the block's exit, z
   * @param width  the rider's width
   * @param height the rider's height
   *
   * @return the feet position, or {@code null} if none of them has room
   */
  @Nullable
  static Vec3d findExit(World world, BlockPos anchor, double exitX, double exitY, double exitZ,
      double width, double height) {
    Vec3d found = roomAt(world, exitX, exitY, exitZ, width, height, EXIT_STEP);
    if (found != null) {
      return found;
    }
    double cx = anchor.getX() + 0.5;
    double cz = anchor.getZ() + 0.5;
    double dx = exitX - cx;
    double dz = exitZ - cz;
    EnumFacing out = Math.abs(dx) > Math.abs(dz)
        ? (dx > 0 ? EnumFacing.EAST : EnumFacing.WEST)
        : (dz > 0 ? EnumFacing.SOUTH : EnumFacing.NORTH);
    for (EnumFacing side : new EnumFacing[]{out.rotateY(), out.rotateYCCW()}) {
      double x = cx + side.getXOffset();
      double z = cz + side.getZOffset();
      found = roomAt(world, x, exitY, z, width, height, EXIT_STEP);
      if (found != null && !world.getCollisionBoxes(null,
          box(found.x, found.y - 1.1, found.z, width, 1.1)).isEmpty()) {
        return found;
      }
    }
    return roomAt(world, cx, anchor.getY(), cz, width, height, 1.5);
  }

  /** The position itself if a rider fits there, else on top of what is in it, up to a step. */
  @Nullable
  private static Vec3d roomAt(World world, double x, double y, double z, double width,
      double height, double step) {
    List<AxisAlignedBB> in = world.getCollisionBoxes(null, box(x, y, z, width, height));
    if (in.isEmpty()) {
      return new Vec3d(x, y, z);
    }
    double top = y;
    for (AxisAlignedBB b : in) {
      top = Math.max(top, b.maxY);
    }
    return top - y <= step
        && world.getCollisionBoxes(null, box(x, top, z, width, height)).isEmpty()
        ? new Vec3d(x, top, z) : null;
  }

  private static AxisAlignedBB box(double x, double y, double z, double width, double height) {
    double r = width / 2;
    return new AxisAlignedBB(x - r, y, z - r, x + r, y + height, z + r);
  }

  @Override
  public boolean canBeCollidedWith() {
    return false;
  }

  @Override
  public boolean canBePushed() {
    return false;
  }

  /**
   * Never saved: a seat exists only while someone sits in it.
   *
   * @since 1.0
   */
  @Override
  public boolean writeToNBTOptional(@Nonnull NBTTagCompound compound) {
    return false;
  }

  @Override
  protected void readEntityFromNBT(@Nonnull NBTTagCompound compound) {
  }

  @Override
  protected void writeEntityToNBT(@Nonnull NBTTagCompound compound) {
  }
}
