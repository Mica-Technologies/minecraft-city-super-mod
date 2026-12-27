package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.transit.CsmTransit;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.NetworkRegistry;

/**
 * Moves the entities on a conveyor cell: called from the cell's {@code onEntityCollision}, which
 * vanilla calls for every block an entity's box is in, every tick it moves. So the cost is per
 * item on a belt (one step of {@link ConveyorMotion}, a few block reads), and a belt with nothing
 * on it costs nothing: no tile entity ticks and no manager walks the line.
 *
 * <p><b>Items are real {@link EntityItem}s.</b> They save with their chunk, sync to clients and
 * drop where they are when the belt under them is broken, so nothing on a belt can be duplicated
 * or lost by an unload, a restart or a broken block: vanilla's own item handling covers all
 * three. The cell an item's position was in at the start of the tick moves it (an item's box
 * overlaps two cells at a seam, and only one may), setting its position along the belt; the
 * client runs the same step, so items glide between the server's position updates. A routing
 * cell's choice is made on the server, saved on the item and sent to the players near it
 * ({@link ConveyorRoutePacket}), the one packet the transport sends.</p>
 *
 * <p>An item on a belt keeps its time to despawn: its lifespan grows by a tick for every tick it
 * rides, so a bag circling a carousel never vanishes, and one that falls off the end despawns as
 * any dropped item would, five minutes later. Now and then both are set back together
 * ({@link #trimAge}), because the age is saved in too few bits for a long ride.</p>
 *
 * @since 2026.12
 */
public final class ConveyorTransport {

  /** The item's saved route: the routing cell (packed position) and the exit it chose. */
  static final String ROUTE_CELL = "csmConvCell";
  static final String ROUTE_EXIT = "csmConvExit";
  /** How long it has waited in a right-angle transfer. */
  static final String DWELL = "csmConvDwell";

  /** What a living entity's own motion is given each tick, of the belt's speed: with ground
   *  friction (0.546 a tick) it settles at about the belt's speed. */
  private static final double LIVING_PUSH = 0.83;

  /** How often a riding item's age is looked at, in ticks. */
  private static final int AGE_EVERY = 1200;
  /** The age from which it is set back to nothing. */
  static final int AGE_LIMIT = 12000;
  /** Vanilla's time to despawn. */
  private static final int LIFESPAN = 6000;

  private static final ThreadLocal<BeltItem> SCRATCH = ThreadLocal.withInitial(BeltItem::new);

  private ConveyorTransport() {
  }

  /**
   * Moves an entity on a conveyor cell.
   *
   * @param world  the world
   * @param pos    the cell (vanilla's pooled position: never kept)
   * @param state  its state
   * @param entity the entity
   */
  public static void onEntity(World world, BlockPos pos, IBlockState state, Entity entity) {
    if (entity.isDead || !(state.getBlock() instanceof IConveyorBlock)) {
      return;
    }
    if (entity instanceof EntityItem) {
      moveItem(world, pos, state, (EntityItem) entity);
    } else if (entity instanceof EntityLivingBase) {
      pushLiving(world, pos, state, (EntityLivingBase) entity);
    }
  }

  private static void moveItem(World world, BlockPos pos, IBlockState state, EntityItem item) {
    int cx = pos.getX();
    int cy = pos.getY();
    int cz = pos.getZ();
    if (MathHelper.floor(item.prevPosX) != cx || MathHelper.floor(item.prevPosY) != cy
        || MathHelper.floor(item.prevPosZ) != cz) {
      tipOff(world, pos, state, item);
      return;   // another cell's item (its box reaches over the seam)
    }
    ConveyorCell cell = ((IConveyorBlock) state.getBlock()).describe(world, pos, state);
    if (cell == null) {
      return;
    }
    ItemStack stack = item.getItem();
    if (stack.isEmpty()) {
      return;
    }
    BeltItem it = SCRATCH.get();
    it.x = item.prevPosX;
    it.y = item.prevPosY;
    it.z = item.prevPosZ;
    it.count = stack.getCount();
    it.half = item.width / 2.0;
    it.handle = item;
    it.routeChanged = false;
    it.dwellChanged = false;
    it.routeCell = BeltItem.NO_ROUTE;
    it.routeExit = ConveyorDirs.NONE;
    NBTTagCompound data = item.getEntityData();
    if (data.hasKey(ROUTE_CELL)) {
      it.routeCell = data.getLong(ROUTE_CELL);
      it.routeExit = data.getByte(ROUTE_EXIT);
    }
    it.dwell = data.getByte(DWELL);
    it.key = () -> ConveyorWorld.keyOf(stack);
    boolean server = !world.isRemote;
    ConveyorMotion.Outcome outcome =
        ConveyorMotion.step(it, ConveyorWorld.of(world), cx, cy, cz, cell, server);
    it.handle = null;
    it.key = null;
    if (outcome == ConveyorMotion.Outcome.IGNORED) {
      return;
    }
    if (outcome == ConveyorMotion.Outcome.CONSUMED) {
      item.setDead();
      return;
    }
    if (server && it.count != stack.getCount()) {
      ItemStack rest = stack.copy();
      rest.setCount(it.count);
      item.setItem(rest);
    }
    double dx = it.x - item.prevPosX;
    double dy = it.y - item.prevPosY;
    double dz = it.z - item.prevPosZ;
    item.setPosition(it.x, it.y, it.z);
    if (outcome == ConveyorMotion.Outcome.DROPPED) {
      // off the end: keep going at the belt's speed and fall
      item.motionX = dx;
      item.motionY = 0;
      item.motionZ = dz;
    } else {
      item.motionX = 0;
      item.motionY = Math.max(0, dy);
      item.motionZ = 0;
      item.onGround = true;
      // the occupancy photo-eyes and accumulation zones read
      long here = BeltItem.pack(MathHelper.floor(it.x), MathHelper.floor(it.y),
          MathHelper.floor(it.z));
      boolean arrived = here != BeltItem.pack(cx, cy, cz);
      if (arrived) {
        ConveyorSensors.entered(world, here);
      } else {
        ConveyorSensors.mark(world, here);
      }
      ConveyorSensors.count(world, here, arrived,
          outcome == ConveyorMotion.Outcome.HELD && !cell.stopped);
    }
    if (server && item.lifespan < Integer.MAX_VALUE - 1) {
      item.lifespan++;
      if ((world.getTotalWorldTime() + item.getEntityId()) % AGE_EVERY == 0) {
        trimAge(item);
      }
    }
    if (it.dwellChanged) {
      if (it.dwell == 0) {
        data.removeTag(DWELL);
      } else {
        data.setByte(DWELL, (byte) Math.min(it.dwell, Byte.MAX_VALUE));
      }
    }
    if (server && outcome != ConveyorMotion.Outcome.DROPPED) {
      ((IConveyorBlock) state.getBlock()).onCarried(world, pos, item);
    }
    if (it.routeChanged) {
      saveRoute(item, it);
      if (server && it.routeCell != BeltItem.NO_ROUTE) {
        if (cell.router != null && state.getBlock() instanceof BlockConveyor) {
          ((BlockConveyor) state.getBlock()).onRouted(world, pos, it.routeExit, cell.exit);
        }
        CsmTransit.NETWORK.sendToAllTracking(
            new ConveyorRoutePacket(item.getEntityId(), it.routeCell, it.routeExit),
            new NetworkRegistry.TargetPoint(world.provider.getDimension(), item.posX, item.posY,
                item.posZ, 64));
      }
    }
  }

  /** Sets a long-riding item's age and lifespan back together, the time it has left unchanged. */
  private static void trimAge(EntityItem item) {
    NBTTagCompound tag = new NBTTagCompound();
    item.writeEntityToNBT(tag);   // its age has no other way in or out
    int left = timeLeft(tag.getShort("Age"), item.lifespan);
    if (left > 0) {
      tag.setShort("Age", (short) 0);
      tag.setInteger("Lifespan", left);
      item.readEntityFromNBT(tag);
    }
  }

  /**
   * How long an item has left, if its age should be set back to nothing, or 0 to leave it alone.
   * The age counts up from 0 and is saved as a short: past 32767 it comes back negative, and the
   * item would then lie for the best part of an hour after leaving the belt. -32768 is vanilla's
   * mark for an item that never despawns, and it counts up from -6000 for one given longer.
   *
   * @param age      the age, as saved
   * @param lifespan the age it despawns at
   */
  static int timeLeft(short age, int lifespan) {
    if (age == Short.MIN_VALUE || age >= -LIFESPAN && age < AGE_LIMIT) {
      return 0;
    }
    if (age >= AGE_LIMIT) {
      return Math.max(1, lifespan - age);
    }
    int left = lifespan - (age + 65536);
    return left > 0 && left <= LIFESPAN ? left : LIFESPAN;
  }

  /** Keeps an item that has left this belt's end, but still rests on it, going until it falls. */
  private static void tipOff(World world, BlockPos pos, IBlockState state, EntityItem item) {
    if (world.getBlockState(new BlockPos(item.prevPosX, item.prevPosY, item.prevPosZ)).getBlock()
        instanceof IConveyorBlock) {
      return;   // the next conveyor's item
    }
    ConveyorCell cell = ((IConveyorBlock) state.getBlock()).describe(world, pos, state);
    if (cell == null) {
      return;
    }
    int dir = ConveyorMotion.overhang(cell, item.prevPosX - pos.getX(),
        item.prevPosY - pos.getY(), item.prevPosZ - pos.getZ(), item.width / 2.0);
    if (dir != ConveyorDirs.NONE) {
      item.motionX = ConveyorDirs.dx(dir) * ConveyorMotion.SPEED;
      item.motionZ = ConveyorDirs.dz(dir) * ConveyorMotion.SPEED;
    }
  }

  /** Saves (or clears) an item's route on the entity. */
  static void saveRoute(EntityItem item, BeltItem it) {
    NBTTagCompound data = item.getEntityData();
    if (it.routeCell == BeltItem.NO_ROUTE) {
      data.removeTag(ROUTE_CELL);
      data.removeTag(ROUTE_EXIT);
    } else {
      data.setLong(ROUTE_CELL, it.routeCell);
      data.setByte(ROUTE_EXIT, (byte) it.routeExit);
    }
  }

  /**
   * Whether feet at {@code feetY} stand on a cell at {@code cellY}. A slope's upper piece starts
   * level with its own floor and its steps lie below the slope
   * ({@link ConveyorCollision#STEP_CLEARANCE}), so whoever walks onto it stands a little under
   * its cell, still on the end of the piece before: it must carry them all the same, or they
   * stop halfway up the hill.
   */
  static boolean standsOn(double feetY, int cellY, boolean ramp) {
    return MathHelper.floor(feetY - 0.01) == cellY
        || ramp && feetY < cellY + 0.01
        && feetY >= cellY - 2 * ConveyorCollision.STEP_CLEARANCE - 0.01;
  }

  private static void pushLiving(World world, BlockPos pos, IBlockState state,
      EntityLivingBase living) {
    boolean on = standsOn(living.posY, pos.getY(), state.getBlock() instanceof BlockConveyor
        && ((BlockConveyor) state.getBlock()).getType().ramp);
    if (!world.isRemote && on) {
      // anyone standing on the belt is in a photo-eye's beam
      ConveyorSensors.mark(world, BeltItem.pack(pos.getX(), pos.getY(), pos.getZ()));
    }
    if (living instanceof EntityPlayer) {
      EntityPlayer player = (EntityPlayer) living;
      // a player moves itself: only the player's own client pushes it
      if (!world.isRemote || !player.isUser() || player.isSneaking()
          || player.capabilities.isFlying) {
        return;
      }
    } else if (world.isRemote) {
      return;   // mobs move on the server
    }
    if (MathHelper.floor(living.posX) != pos.getX() || MathHelper.floor(living.posZ) != pos.getZ()
        || !on) {
      return;
    }
    ConveyorCell cell = ((IConveyorBlock) state.getBlock()).describe(world, pos, state);
    if (cell == null || cell.stopped || !cell.carriesLiving || cell.isLift()
        || !ConveyorDirs.valid(cell.exit)) {
      return;
    }
    double dx = ConveyorDirs.dx(cell.exit);
    double dz = ConveyorDirs.dz(cell.exit);
    double along = living.motionX * dx + living.motionZ * dz;
    if (along < ConveyorMotion.SPEED) {
      double push = Math.min(ConveyorMotion.SPEED * LIVING_PUSH, ConveyorMotion.SPEED - along);
      living.motionX += dx * push;
      living.motionZ += dz * push;
    }
  }
}
