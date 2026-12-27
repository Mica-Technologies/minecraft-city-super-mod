package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Redraws a stack of settling blocks when the surface under it changes, on the client.
 *
 * <p>A block on a road, on road paint or on a desk is drawn as far down as the surface under it
 * (see {@link RoadSurfaceHeight} and {@link CsmSurfaceRest}), and what stands on it goes down with
 * it. The game rebuilds only the blocks right beside a changed one, so the second block of such a
 * stack kept its old height when it was in the next sixteen-block section. Each client world gets
 * this listener, which rebuilds the rest of the stack; the server has no part in it, since only a
 * client draws.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class SettledStackRenderUpdater implements IWorldEventListener {

  private SettledStackRenderUpdater() {
  }

  /** Adds the listener to every client world as it loads. */
  public static void register() {
    MinecraftForge.EVENT_BUS.register(SettledStackRenderUpdater.class);
  }

  @SubscribeEvent
  public static void onWorldLoad(WorldEvent.Load event) {
    World world = event.getWorld();
    if (world.isRemote) {
      world.addEventListener(new SettledStackRenderUpdater());
    }
  }

  @Override
  public void notifyBlockUpdate(@Nonnull World worldIn, @Nonnull BlockPos pos,
      @Nonnull IBlockState oldState, @Nonnull IBlockState newState, int flags) {
    // The block on the surface is redrawn by the game; only what is on top of it can be missed,
    // and only when that is in another section.
    if (!RoadSurfaceHeight.isStackInNextSection(pos.getY())) {
      return;
    }
    Block onSurface = worldIn.getBlockState(pos.up()).getBlock();
    if (RoadSurfaceHeight.isSettling(onSurface)) {
      worldIn.markBlockRangeForRenderUpdate(pos.up(2),
          pos.up(1 + RoadSurfaceHeight.MAX_MARKING_LAYERS));
    }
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
