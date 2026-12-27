package com.micatechnologies.minecraft.csm.novelties;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleBystander;
import com.micatechnologies.minecraft.csm.furnishings.CsmFurnishings;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.NetworkRegistry;

/**
 * Interactive old record player block that plays a record when right-clicked. Sneaking while
 * activating plays an alternate track. A click while one plays stops it, and so does breaking
 * the block.
 *
 * @author Mica Technologies
 * @since 2026.4
 */
public class BlockOldRecordPlayer extends AbstractBlockRotatableNSEWUD
    implements ICsmTrafficPoleBystander {

  /** How long each track is, in ticks. */
  private static final long TRACK_ONE_TICKS = 3739;
  private static final long TRACK_TWO_TICKS = 802;
  /** How far away a track is heard, in blocks. */
  private static final double HEARD = 16.0;

  /** Server side: when the record playing at each position ends, in world time. Never saved. */
  private static final Map<World, Map<BlockPos, Long>> PLAYING = new WeakHashMap<>();

  public BlockOldRecordPlayer() {
    super(Material.ROCK, SoundType.STONE, "pickaxe", 1, 1F, 10F, 0F, 0);
  }

  /**
   * Retrieves the registry name of the block.
   *
   * @return The registry name of the block.
   *
   * @since 1.0
   */
  @Override
  public String getBlockRegistryName() {
    return "oldrecordplayer";
  }

    /**
     * Retrieves the bounding box of the block.
     *
     * @param state  the block state
     * @param source the block access
     * @param pos    the block position
     *
     * @return The bounding box of the block.
     *
     * @since 1.0
     */
    @Override
    public AxisAlignedBB getBlockBoundingBox( IBlockState state, IBlockAccess source, BlockPos pos ) {
        return new AxisAlignedBB(0.000000, 0.000000, -0.356694, 1.066864, 0.625000, 1.169194);
    }

  /**
   * Retrieves whether the block is an opaque cube.
   *
   * @param state The block state.
   *
   * @return {@code true} if the block is an opaque cube, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  /**
   * Retrieves whether the block is a full cube.
   *
   * @param state The block state.
   *
   * @return {@code true} if the block is a full cube, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  /**
   * Retrieves whether the block connects to redstone.
   *
   * @param state  the block state
   * @param access the block access
   * @param pos    the block position
   * @param facing the block facing direction
   *
   * @return {@code true} if the block connects to redstone, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockConnectsRedstone(IBlockState state,
      IBlockAccess access,
      BlockPos pos,
      @Nullable
      EnumFacing facing) {
    return false;
  }

  /**
   * Retrieves the block's render layer.
   *
   * @return The block's render layer.
   *
   * @since 1.0
   */
  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    if (!world.isRemote && !stop(world, pos)) {
      boolean second = player.isSneaking();
      long end = world.getTotalWorldTime() + (second ? TRACK_TWO_TICKS : TRACK_ONE_TICKS);
      synchronized (PLAYING) {
        PLAYING.computeIfAbsent(world, w -> new HashMap<>()).put(pos.toImmutable(), end);
      }
      CsmFurnishings.NETWORK.sendToAllAround(new RecordPlayerPacket(pos,
              second ? RecordPlayerPacket.TRACK_TWO : RecordPlayerPacket.TRACK_ONE),
          new NetworkRegistry.TargetPoint(world.provider.getDimension(), pos.getX() + 0.5,
              pos.getY() + 0.5, pos.getZ() + 0.5, HEARD));
    }
    return true;
  }

  /** The record stops with the player it is on. */
  @Override
  public void breakBlock(@Nonnull World world, @Nonnull BlockPos pos,
      @Nonnull IBlockState state) {
    if (!world.isRemote) {
      stop(world, pos);
    }
    super.breakBlock(world, pos, state);
  }

  /**
   * Stops the record playing at {@code pos}, server side. The whole dimension is told: someone
   * who heard it start may have walked away, and would hear it on coming back.
   *
   * @return whether one was playing
   */
  private static boolean stop(World world, BlockPos pos) {
    Long end;
    synchronized (PLAYING) {
      Map<BlockPos, Long> here = PLAYING.get(world);
      end = here == null ? null : here.remove(pos);
    }
    if (end == null || world.getTotalWorldTime() >= end) {
      return false;
    }
    CsmFurnishings.NETWORK.sendToDimension(
        new RecordPlayerPacket(pos, RecordPlayerPacket.STOPPED),
        world.provider.getDimension());
    return true;
  }
}
