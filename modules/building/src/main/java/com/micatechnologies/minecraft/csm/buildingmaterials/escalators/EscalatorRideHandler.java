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

/**
 * Carries riders: every living entity standing on a moving cell has the belt added to its motion
 * before it moves ({@link EscalatorMotion}), on the side that moves it. A player moves itself on
 * its own client (the server checks the result, as for any player movement), so a player is
 * carried there and nowhere else; every other entity is carried on the server. That is the same
 * split vanilla makes for who steers a vehicle, and it is what keeps a rider from jittering: the
 * belt goes through the same move as the rider's own walking, once.
 *
 * <p>Every rider on any cell, on both sides, has its fall distance cleared, so the pixel-high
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

  /** How far below the feet a cell still carries a rider, blocks: a pixel-high step down. */
  private static final double REACH_DOWN = 0.3;

  private EscalatorRideHandler() {
  }

  public static void register() {
    MinecraftForge.EVENT_BUS.register(new EscalatorRideHandler());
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
      int below = MathHelper.floor(e.posY - REACH_DOWN);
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
    RunMotion motion = state.getValue(BlockEscalatorCell.MOTION);
    if (motion.sign() == 0) {
      return;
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
