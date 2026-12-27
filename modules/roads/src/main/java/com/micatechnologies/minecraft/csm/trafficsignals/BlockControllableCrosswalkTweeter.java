package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.ICsmScheduledTickConsumer;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableCrosswalkAccessory;
import java.util.Random;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.NetworkRegistry;

/**
 * A crosswalk tweeter: a small speaker that chirps while its crosswalk shows walk, using the APS
 * sound packets. The sound starts when the walk does, repeats while it lasts and is stopped when it
 * ends, and the block has no scheduled tick waiting the rest of the time.
 *
 * @author Mica Technologies
 * @since 2026.12
 */
public class BlockControllableCrosswalkTweeter
    extends AbstractBlockControllableCrosswalkAccessory
    implements ICsmScheduledTickConsumer, ICsmTrafficPoleIgnored {

  /** The length of the chirp and the quiet after it, in ticks. */
  private static final int TWEET_LENGTH_TICKS = 80;

  private static final float TWEETER_HEARING_RANGE = 16.0f;

  private final String tweetSound;

  /**
   * @param registryName the block's registry name
   * @param tweetSound   the sound it plays, as its full {@code csm:} name
   */
  public BlockControllableCrosswalkTweeter(String registryName, String tweetSound) {
    super(registryName, Material.ROCK);
    this.tweetSound = tweetSound;
  }

  @Override
  public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
    return 0;
  }

  @Override
  protected void onSignalColorChanged(World world, BlockPos pos, int newColor) {
    if (world.isRemote) {
      return;
    }
    if (newColor == SIGNAL_GREEN) {
      playAndScheduleNext(world, pos);
    } else {
      send(world, pos, APSSoundPacket.stop(getChannel(pos)));
    }
  }

  @Override
  public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
    // Not re-armed when the walk is over: the next change to green starts it again.
    if (!world.isRemote && state.getValue(COLOR) == SIGNAL_GREEN) {
      playAndScheduleNext(world, pos);
    }
  }

  @Override
  public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    // One placed already showing walk, by a command or a copied build, hears no change to green.
    if (state.getValue(COLOR) == SIGNAL_GREEN) {
      world.scheduleUpdate(pos, this, this.tickRate(world));
    }
    super.onBlockAdded(world, pos, state);
  }

  @Override
  public int tickRate(World world) {
    return TWEET_LENGTH_TICKS;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return new AxisAlignedBB(0.375000, 0.812500, 0.425000, 0.625000, 1.000000, 0.568750);
  }

  private void playAndScheduleNext(World world, BlockPos pos) {
    send(world, pos, APSSoundPacket.start(
        getChannel(pos), tweetSound, TWEETER_HEARING_RANGE, false, pos));
    world.scheduleUpdate(pos, this, this.tickRate(world));
  }

  private static String getChannel(BlockPos pos) {
    return "tweeter_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ();
  }

  private static void send(World world, BlockPos pos, APSSoundPacket packet) {
    CsmRoads.NETWORK.sendToAllAround(packet, new NetworkRegistry.TargetPoint(
        world.provider.getDimension(), pos.getX(), pos.getY(), pos.getZ(),
        TWEETER_HEARING_RANGE));
  }
}
