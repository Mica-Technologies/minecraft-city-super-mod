package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.ICsmRetiringBlock;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkCountdown;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkMountType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import javax.annotation.Nullable;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * The first generation of crosswalk signal blocks, one for each mount of the single and the
 * double worded signal. All of them are retiring: each converts itself into the custom-rendered
 * {@link BlockControllableCrosswalkSignalSingle} or {@link BlockControllableCrosswalkSignalDouble}
 * and hands over its mount, its look and the clearance time it had learned.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class BlockRetiringCrosswalkSignal extends AbstractBlockControllableSignal
    implements ICsmTileEntityProvider, ICsmRetiringBlock {

  private final String replacementBlockId;
  private final CrosswalkMountType mountType;
  private final AxisAlignedBB boundingBox;

  private float countdownZOffset = -1;
  private float countdownYCenter = 0.5625f;
  @Nullable
  private TrafficSignalBodyTilt bodyTilt;
  @Nullable
  private TrafficSignalBodyColor bodyColor;

  /**
   * @param registryName       the block's registry name
   * @param replacementBlockId the registry name of the block it converts into
   * @param mountType          the mount the replacement gets
   * @param boundingBox        its box, facing north
   */
  public BlockRetiringCrosswalkSignal(String registryName, String replacementBlockId,
      CrosswalkMountType mountType, AxisAlignedBB boundingBox) {
    super(registryName, Material.ROCK);
    this.replacementBlockId = replacementBlockId;
    this.mountType = mountType;
    this.boundingBox = boundingBox;
  }

  /**
   * Draws the countdown on this variant, which otherwise has none.
   *
   * @param zOffset see {@link #getCountdownZOffset()}
   * @param yCenter see {@link #getCountdownYCenter()}
   */
  public BlockRetiringCrosswalkSignal withCountdown(float zOffset, float yCenter) {
    this.countdownZOffset = zOffset;
    this.countdownYCenter = yCenter;
    return this;
  }

  /** Gives the replacement this tilt, for a variant whose model was turned. */
  public BlockRetiringCrosswalkSignal withTilt(TrafficSignalBodyTilt tilt) {
    this.bodyTilt = tilt;
    return this;
  }

  /** Gives the replacement this housing color. */
  public BlockRetiringCrosswalkSignal withBodyColor(TrafficSignalBodyColor color) {
    this.bodyColor = color;
    return this;
  }

  @Override
  public SIGNAL_SIDE getSignalSide(World world, BlockPos blockPos) {
    return SIGNAL_SIDE.PEDESTRIAN;
  }

  @Override
  public boolean doesFlash() {
    return true;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityCrosswalkSignal.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentitycrosswalksignal";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(World worldIn, int meta) {
    return new TileEntityCrosswalkSignal();
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return boundingBox;
  }

  /**
   * Returns the Z offset from block center to the display face for countdown rendering.
   * Positive values move toward the viewer (north face direction in model space).
   * Returns -1 for a variant that shows no countdown.
   */
  public float getCountdownZOffset() {
    return countdownZOffset;
  }

  /**
   * Returns the Y center of the signal body element in block space (0-1).
   * Used to vertically center the countdown overlay on the signal face.
   */
  public float getCountdownYCenter() {
    return countdownYCenter;
  }

  @Override
  public String getReplacementBlockId() {
    return replacementBlockId;
  }

  @Override
  public void configureReplacement(World world, BlockPos pos, NBTTagCompound oldTileEntityNBT) {
    TileEntity te = world.getTileEntity(pos);
    if (te instanceof TileEntityCrosswalkSignalNew) {
      TileEntityCrosswalkSignalNew newTe = (TileEntityCrosswalkSignalNew) te;
      newTe.setMountType(mountType);
      if (bodyColor != null) {
        newTe.setBodyColor(bodyColor);
      }
      if (bodyTilt != null) {
        newTe.setBodyTilt(bodyTilt);
      }
      int ticks = CrosswalkCountdown.readLearnedTicks(oldTileEntityNBT);
      if (ticks >= 0) {
        newTe.setLearnedClearanceTicks(ticks);
      }
    }
  }

  @Override
  public void neighborChanged(IBlockState state, World worldIn, BlockPos pos,
      net.minecraft.block.Block blockIn, BlockPos fromPos) {
    // Auto-create TE for pre-existing crosswalk signals (migration)
    if (!worldIn.isRemote && worldIn.getTileEntity(pos) == null) {
      worldIn.setTileEntity(pos, createNewTileEntity(worldIn, 0));
    }
    super.neighborChanged(state, worldIn, pos, blockIn, fromPos);
  }

  /** A mounted variant, which traffic poles grow no connector for. */
  public static class PoleIgnored extends BlockRetiringCrosswalkSignal
      implements ICsmTrafficPoleIgnored {

    public PoleIgnored(String registryName, String replacementBlockId,
        CrosswalkMountType mountType, AxisAlignedBB boundingBox) {
      super(registryName, replacementBlockId, mountType, boundingBox);
    }
  }
}
