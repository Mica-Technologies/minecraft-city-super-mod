package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.BlockUtils;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Dynamic signal mount kit block (Pelco Astro-brac style). Uses a TESR to detect the adjacent
 * traffic signal head and render a bracket that automatically adapts to the signal's orientation,
 * section count, and section sizes. Replaces the need for multiple static mount kit variants.
 *
 * <p>The visual bounding box is computed dynamically to match the bracket extent.
 * Raytrace/click targeting is clamped to the 0-1 block range so the selection box doesn't
 * steal clicks from adjacent blocks (same approach as signal head blocks).
 */
public class BlockTrafficLightMountKit extends AbstractBlockRotatableNSEWUD
    implements ICsmTileEntityProvider, ICsmNoSnowAccumulation {

  // Fallback bounding box when no signal is detected (covers default 3-section vertical bracket).
  // Computed from default signal envelope: Y=-12 to 24 model units, with arms/knuckles adding ~5 units.
  private static final AxisAlignedBB DEFAULT_BB =
      new AxisAlignedBB(0.25, -1.125, -0.25, 0.75, 1.875, 1.0);

  // Model-space constants matching the renderer
  private static final float CENTER_X = 8.0f;
  private static final float CENTER_Y = 6.0f;
  private static final float CHANNEL_OUTER = 2.5f;
  private static final float KNUCKLE_MAIN_WIDE = 4.0f;
  private static final float KNUCKLE_MAIN_THIN = 2.0f;
  private static final float PIVOT_SIZE = 3.5f;
  private static final float COLLAR_HEIGHT = 1.5f;
  private static final float ARM_FRONT_Z = -2.0f;

  public BlockTrafficLightMountKit() {
    super(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2.0F, 10.0F, 0F, 0);
    // Enables randomTick so the kit can auto-correct its facing toward an adjacent signal head.
    // TODO (remove after Dec 2026): transitional migration aid — see SignalMountKitOrientation.
    setTickRandomly(true);
  }

  /**
   * Lightweight self-correction: if the kit isn't facing its signal head, re-point it. Keeps the
   * dynamic bracket pointed at the signal even if its facing was shifted (e.g. by a metadata
   * migration) or set wrong. See {@link SignalMountKitOrientation}.
   */
  @Override
  public void randomTick(World worldIn, BlockPos pos, IBlockState state, java.util.Random random) {
    super.randomTick(worldIn, pos, state, random);
    if (worldIn.isRemote) {
      return;
    }
    if (SignalMountKitOrientation.correctFacing(worldIn, pos, state, FACING)) {
      TileEntity te = worldIn.getTileEntity(pos);
      if (te instanceof TileEntityTrafficLightMountKit) {
        ((TileEntityTrafficLightMountKit) te).invalidateCachedBB();
      }
    }
  }

  @Override
  public String getBlockRegistryName() {
    return "trafficlightmountkit";
  }

  /**
   * Computes a NORTH-facing bounding box that matches the actual bracket extent based on
   * the adjacent signal. Caches the result on the tile entity for performance; the cache
   * is invalidated when a neighbor block changes.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    // Check cache first
    TileEntity te = BlockUtils.getTileEntitySafe(source, pos);
    if (te instanceof TileEntityTrafficLightMountKit) {
      AxisAlignedBB cached = ((TileEntityTrafficLightMountKit) te).getCachedBoundingBox();
      if (cached != null) return cached;
    }

    EnumFacing facing = EnumFacing.NORTH;
    if (state.getPropertyKeys().contains(FACING)) {
      facing = state.getValue(FACING);
    }

    // Find the primary signal (check forward then backward)
    BlockPos signalPos = null;
    if (SignalMountKitOrientation.isSignalHead(source, pos.offset(facing))) {
      signalPos = pos.offset(facing);
    } else if (SignalMountKitOrientation.isSignalHead(source, pos.offset(facing.getOpposite()))) {
      signalPos = pos.offset(facing.getOpposite());
    }

    if (signalPos == null) {
      return DEFAULT_BB;
    }

    SignalEnvelope envelope = SignalEnvelope.read(source, signalPos);
    if (envelope == null) {
      return DEFAULT_BB;
    }
    SignalEnvelope.withAddOns(envelope, source, signalPos);
    float minX = envelope.minX;
    float maxX = envelope.maxX;
    float minY = envelope.minY;
    float maxY = envelope.maxY;

    // Compute BB from bracket geometry (NORTH-facing, in model units)
    float bbMinX, bbMaxX, bbMinY, bbMaxY;
    float bbMinZ = ARM_FRONT_Z;
    float bbMaxZ = 16.0f;

    if (envelope.horizontal) {
      float armCenterY = CENTER_Y;
      bbMinY = armCenterY - CHANNEL_OUTER / 2f;
      bbMaxY = armCenterY + CHANNEL_OUTER / 2f;
      // Arms + knuckles extend outward from signal edges
      float leftPivot = minX - CHANNEL_OUTER / 2f;
      float rightPivot = maxX + CHANNEL_OUTER / 2f;
      bbMinX = minX - CHANNEL_OUTER - KNUCKLE_MAIN_THIN;
      bbMaxX = maxX + CHANNEL_OUTER + KNUCKLE_MAIN_THIN;
      // Collar at right end
      bbMaxX = Math.max(bbMaxX, rightPivot + PIVOT_SIZE / 2f + COLLAR_HEIGHT);
    } else {
      float armCenterX = CENTER_X;
      bbMinX = armCenterX - Math.max(CHANNEL_OUTER, KNUCKLE_MAIN_WIDE) / 2f;
      bbMaxX = armCenterX + Math.max(CHANNEL_OUTER, KNUCKLE_MAIN_WIDE) / 2f;
      // Arms + knuckles extend outward from signal edges
      bbMinY = minY - CHANNEL_OUTER - KNUCKLE_MAIN_THIN;
      bbMaxY = maxY + CHANNEL_OUTER + KNUCKLE_MAIN_THIN;
      // Collar at top
      float topPivot = maxY + CHANNEL_OUTER / 2f;
      bbMaxY = Math.max(bbMaxY, topPivot + PIVOT_SIZE / 2f + COLLAR_HEIGHT);
    }

    // Convert model units to block coordinates (16 model units = 1 block)
    AxisAlignedBB result = new AxisAlignedBB(
        bbMinX / 16.0, bbMinY / 16.0, bbMinZ / 16.0,
        bbMaxX / 16.0, bbMaxY / 16.0, bbMaxZ / 16.0);

    // Cache on the tile entity
    if (te instanceof TileEntityTrafficLightMountKit) {
      ((TileEntityTrafficLightMountKit) te).setCachedBoundingBox(result);
    }

    return result;
  }

  @Override
  public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    super.neighborChanged(state, worldIn, pos, blockIn, fromPos);
    TileEntity te = worldIn.getTileEntity(pos);
    if (te instanceof TileEntityTrafficLightMountKit) {
      ((TileEntityTrafficLightMountKit) te).onNeighbourChanged();
    }
  }

  /**
   * Sneak + right-click cycles the bracket's color scheme. Plain right-click is a no-op so
   * players can still open other blocks or place items near the kit without accidentally
   * repainting it. Handled server-side only; the TE syncs the new state down to the client
   * for re-rendering.
   */
  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side,
      float hitX, float hitY, float hitZ) {
    if (!player.isSneaking()) {
      return false;
    }
    if (world.isRemote) {
      // Let the server authoritatively cycle; still return true so the client doesn't also
      // trigger an item-use action in the same tick.
      return true;
    }
    TileEntity te = world.getTileEntity(pos);
    if (!(te instanceof TileEntityTrafficLightMountKit)) {
      return false;
    }
    TileEntityTrafficLightMountKit mountKit = (TileEntityTrafficLightMountKit) te;
    MountKitColorScheme next = mountKit.cycleColorScheme();
    mountKit.markDirtySync(world, pos, true);
    player.sendMessage(new TextComponentString(
        TextFormatting.GRAY + "Mount kit color: " + TextFormatting.WHITE + next.getFriendlyName()));
    return true;
  }

  @Nullable
  @Override
  public RayTraceResult collisionRayTrace(IBlockState state, World worldIn, BlockPos pos,
      Vec3d start, Vec3d end) {
    return rayTrace(pos, start, end, BlockUtils.clipToBlock(getBoundingBox(state, worldIn, pos)));
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  // --- ICsmTileEntityProvider ---

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityTrafficLightMountKit.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentitytrafficlightmountkit";
  }

  @Override
  public TileEntity createNewTileEntity(World worldIn, int meta) {
    return new TileEntityTrafficLightMountKit();
  }
}
