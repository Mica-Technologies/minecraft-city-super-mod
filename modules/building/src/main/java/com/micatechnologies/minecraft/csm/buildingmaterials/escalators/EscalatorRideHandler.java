package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Speed;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Carries riders: every living entity standing on a moving cell has the belt added to its motion
 * before it moves ({@link EscalatorMotion}), on the side that moves it. A player moves itself on
 * its own client (the server checks the result, as for any player movement), so a player is
 * carried there and nowhere else; every other entity is carried on the server. That is the same
 * split vanilla makes for who steers a vehicle, and it is what keeps a rider from jittering: the
 * belt goes through the same move as the rider's own walking, once.
 *
 * <p>Every rider on any cell, on both sides, has its fall distance cleared, so the small
 * drops down a descending escalator never add up to fall damage at the bottom.</p>
 *
 * <p>Cost: one block-state read a living entity a tick (two for one a few pixels above a block's
 * floor, as on a ramp), and for a rider on a moving cell one tile-entity lookup for the run's
 * speed; nothing more for an entity not on a run. Registered on both sides from
 * the Building module's pre-initialisation.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public final class EscalatorRideHandler {

  /** How far below the feet a cell still carries a rider, blocks, over what a slope lifts it. */
  private static final double REACH_DOWN = 0.1;
  /** The downward motion that keeps a rider on the slope, walking down the steepest. */
  private static final double HOLD_DOWN = -0.4;

  /** Client: whether the player at this screen is on a moving cell this tick. */
  private boolean carried;

  private EscalatorRideHandler() {
  }

  public static void register() {
    MinecraftForge.EVENT_BUS.register(new EscalatorRideHandler());
  }

  /**
   * How far under the feet of something {@code width} wide to look for the cell carrying it. It
   * stands on what is under its leading edge, half its width along the run from its middle, and
   * on the steep incline that is as much higher than the cell its middle is over.
   */
  static double reachDown(double width) {
    return Math.min(0.9, REACH_DOWN + width / 2);
  }

  /**
   * A rider who stands still is not walking, but the game sways the view by how fast the player
   * moves over the ground. Fades the sway out, as when a walker stops.
   */
  @SubscribeEvent
  public void onPlayerTick(TickEvent.PlayerTickEvent event) {
    EntityPlayer p = event.player;
    if (event.phase == TickEvent.Phase.END && carried && p.world.isRemote && p.isUser()
        && p.moveForward == 0 && p.moveStrafing == 0) {
      p.cameraYaw = Math.min(p.cameraYaw, p.prevCameraYaw * 0.6F);
    }
  }

  @SubscribeEvent
  public void onLivingUpdate(LivingEvent.LivingUpdateEvent event) {
    EntityLivingBase e = event.getEntityLiving();
    World world = e.world;
    boolean player = e instanceof EntityPlayer;
    boolean moves = player ? world.isRemote && ((EntityPlayer) e).isUser() : !world.isRemote;
    if (!moves && !(player && !world.isRemote)) {
      return;   // another client's view of someone else: the server or that client moves it
    }
    if (player && moves) {
      carried = false;
    }
    if (e.isRiding() || e.noClip || e.isElytraFlying()
        || player && ((EntityPlayer) e).capabilities.isFlying) {
      return;
    }
    int x = MathHelper.floor(e.posX);
    int z = MathHelper.floor(e.posZ);
    int y = MathHelper.floor(e.posY - 0.01);
    BlockPos pos = new BlockPos(x, y, z);
    IBlockState state = world.getBlockState(pos);
    if (!(state.getBlock() instanceof BlockEscalatorCell)) {
      int below = MathHelper.floor(e.posY - reachDown(e.width));
      if (below == y) {
        return;
      }
      pos = new BlockPos(x, below, z);
      state = world.getBlockState(pos);
      if (!(state.getBlock() instanceof BlockEscalatorCell)) {
        return;
      }
    }
    e.fallDistance = 0;
    if (!moves) {
      return;
    }
    if (e.onGround && e.motionY <= 0) {
      // the slope falls away faster than gravity takes hold: without this, walking down is a
      // string of little drops
      e.motionY = Math.min(e.motionY, HOLD_DOWN);
    }
    RunMotion motion = state.getValue(BlockEscalatorCell.MOTION);
    if (motion.sign() == 0) {
      return;
    }
    if (player) {
      carried = true;
    }
    double friction = EscalatorMotion.friction(
        state.getBlock().getSlipperiness(state, world, pos, e));
    // the run's speed is on its tile entity: one map lookup, for a rider on a moving cell only
    TileEntity te = world.getTileEntity(pos);
    Speed speed = te instanceof TileEntityEscalatorCell
        ? ((TileEntityEscalatorCell) te).options().speed() : Speed.NORMAL;
    double[] push = EscalatorMotion.push(state.getValue(BlockEscalatorCell.FACING), motion,
        friction, speed);
    e.motionX += push[0];
    e.motionZ += push[1];
  }
}
