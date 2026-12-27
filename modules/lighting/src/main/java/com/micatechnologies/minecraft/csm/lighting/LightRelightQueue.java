package com.micatechnologies.minecraft.csm.lighting;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Queue;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The lit lights {@code /csmlighting relight} found, given the light-up air they are missing a few
 * a tick. Each one placed makes the game work out the light of everything around it, which for a
 * whole pasted district in one tick would hold the server up for seconds.
 *
 * <p>Server thread only.</p>
 *
 * @since 2026.12
 */
public class LightRelightQueue {

  /** The most light-up air placed in a tick. */
  private static final int PLACED_PER_TICK = 16;
  /** The most time spent in a tick. */
  private static final long BUDGET_NANOS = 3_000_000L;

  private static final Queue<Job> JOBS = new ArrayDeque<>();

  /** Queues the lights at {@code lights}; {@code sender} is told when they are done. */
  static void add(World world, LongArrayList lights, ICommandSender sender) {
    JOBS.add(new Job(world, lights, sender));
  }

  @SubscribeEvent
  public void onServerTick(TickEvent.ServerTickEvent event) {
    if (event.phase != TickEvent.Phase.END || JOBS.isEmpty()) {
      return;
    }
    long stopAt = System.nanoTime() + BUDGET_NANOS;
    int placed = 0;
    while (!JOBS.isEmpty()) {
      Job job = JOBS.peek();
      while (job.next < job.lights.size()) {
        if (placed >= PLACED_PER_TICK || System.nanoTime() >= stopAt) {
          return;
        }
        if (job.relight(BlockPos.fromLong(job.lights.getLong(job.next++)))) {
          job.added++;
          placed++;
        }
      }
      JOBS.remove();
      job.sender.sendMessage(new TextComponentString(String.format(
          "Relight done: checked %d lit lights, added %d light blocks.", job.lights.size(),
          job.added)));
    }
  }

  @SubscribeEvent
  public void onWorldUnload(WorldEvent.Unload event) {
    for (Iterator<Job> it = JOBS.iterator(); !event.getWorld().isRemote && it.hasNext(); ) {
      if (it.next().world == event.getWorld()) {
        it.remove();
      }
    }
  }

  private static final class Job {

    private final World world;
    private final LongArrayList lights;
    private final ICommandSender sender;
    private int next;
    private int added;

    private Job(World world, LongArrayList lights, ICommandSender sender) {
      this.world = world;
      this.lights = lights;
      this.sender = sender;
    }

    /** Lights one light's ground, if it is still there and lit. Returns whether it was dark. */
    private boolean relight(BlockPos pos) {
      if (!world.isBlockLoaded(pos)) {
        return false;
      }
      IBlockState state = world.getBlockState(pos);
      return state.getBlock() instanceof AbstractBrightLight && AbstractBrightLight.isLit(state)
          && ((AbstractBrightLight) state.getBlock()).ensureAirLightBlock(world, pos);
    }
  }
}
