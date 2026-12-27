package com.micatechnologies.minecraft.csm.venues;

import com.micatechnologies.minecraft.csm.venues.bowling.BlockBowlingLane;
import com.micatechnologies.minecraft.csm.venues.courts.BlockCourtNet;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Rebuilds a bowling lane or a court net along its whole length when a block of it comes or goes,
 * on the client.
 *
 * <p>What a lane or net block shows (the foul line and arrows, the net's sag and antennas) is
 * worked out from its place in the run, and the game only rebuilds the blocks right beside one
 * that changed. In the next sixteen-block section the marks would stay as they were. So each
 * client world gets this listener. Nothing is sent: every client sees the block change and does
 * this itself. (The approach of Building Materials' job trailer listener.)</p>
 *
 * @since 2026.12
 */
public final class VenueRunRenderUpdater implements IWorldEventListener {

  private VenueRunRenderUpdater() {
  }

  /**
   * Adds the listener to every client world as it loads.
   */
  public static void register() {
    MinecraftForge.EVENT_BUS.register(VenueRunRenderUpdater.class);
  }

  @SubscribeEvent
  public static void onWorldLoad(WorldEvent.Load event) {
    World world = event.getWorld();
    if (world.isRemote) {
      world.addEventListener(new VenueRunRenderUpdater());
    }
  }

  @Override
  public void notifyBlockUpdate(@Nonnull World worldIn, @Nonnull BlockPos pos,
      @Nonnull IBlockState oldState, @Nonnull IBlockState newState, int flags) {
    if (oldState.getBlock() == newState.getBlock()
        && oldState.getProperties().get(BlockVenue.FACING)
        == newState.getProperties().get(BlockVenue.FACING)) {
      return; // a lane's bumpers, a net's height: the run is the same
    }
    rebuildRun(worldIn, pos, oldState);
    rebuildRun(worldIn, pos, newState);
  }

  /** Marks the blocks along the run a lane or net block is, or was, part of. */
  private static void rebuildRun(World world, BlockPos pos, IBlockState state) {
    if (state.getBlock() instanceof BlockBowlingLane) {
      mark(world, pos, state.getValue(BlockVenue.FACING), BlockBowlingLane.REACH);
    } else if (state.getBlock() instanceof BlockCourtNet) {
      mark(world, pos, state.getValue(BlockVenue.FACING).rotateY(), BlockCourtNet.SCAN);
    }
  }

  private static void mark(World world, BlockPos pos, EnumFacing along, int reach) {
    BlockPos a = pos.offset(along, -reach);
    BlockPos b = pos.offset(along, reach);
    world.markBlockRangeForRenderUpdate(Math.min(a.getX(), b.getX()), pos.getY(),
        Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), pos.getY(),
        Math.max(a.getZ(), b.getZ()));
  }

  @Override
  public void notifyLightSet(@Nonnull BlockPos pos) {
  }

  @Override
  public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
  }

  @Override
  public void playSoundToAllNearExcept(@Nullable EntityPlayer player, @Nonnull SoundEvent soundIn,
      @Nonnull SoundCategory category, double x, double y, double z, float volume, float pitch) {
  }

  @Override
  public void playRecord(@Nonnull SoundEvent soundIn, @Nonnull BlockPos pos) {
  }

  @Override
  public void spawnParticle(int particleID, boolean ignoreRange, double xCoord, double yCoord,
      double zCoord, double xSpeed, double ySpeed, double zSpeed, @Nonnull int... parameters) {
  }

  @Override
  public void spawnParticle(int id, boolean ignoreRange, boolean minimiseParticleLevel, double x,
      double y, double z, double xSpeed, double ySpeed, double zSpeed, @Nonnull int... parameters) {
  }

  @Override
  public void onEntityAdded(@Nonnull Entity entityIn) {
  }

  @Override
  public void onEntityRemoved(@Nonnull Entity entityIn) {
  }

  @Override
  public void broadcastSound(int soundID, @Nonnull BlockPos pos, int data) {
  }

  @Override
  public void playEvent(@Nullable EntityPlayer player, int type, @Nonnull BlockPos blockPosIn,
      int data) {
  }

  @Override
  public void sendBlockBreakProgress(int breakerId, @Nonnull BlockPos pos, int progress) {
  }
}
