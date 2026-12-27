package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.BlockUtils;
import com.micatechnologies.minecraft.csm.codeutils.CsmDeferredSync;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignalHead;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * What a mount kit or a signal cover remembers about the signal heads around it: the box it
 * worked out from them, and which heads its clients were last told about.
 */
final class SignalHeadNeighbours {

  /**
   * How long the box is trusted, in ticks. A head's sections, and a head placed two or three
   * cells along the column, change it without a neighbour update.
   */
  static final long BOX_RECHECK_TICKS = 20L;

  @Nullable
  private AxisAlignedBB box;
  private long boxAt;

  private boolean told;
  private int toldSignature;

  /**
   * The box last stored, or {@code null} if there is none or it is too old.
   *
   * @param now the world's total time
   *
   * @return the box, or {@code null} to work it out again
   */
  @Nullable
  AxisAlignedBB getBox(long now) {
    return box == null || now < boxAt || now - boxAt >= BOX_RECHECK_TICKS ? null : box;
  }

  /**
   * Stores a box.
   *
   * @param newBox the box
   * @param now    the world's total time
   */
  void setBox(AxisAlignedBB newBox, long now) {
    box = newBox;
    boxAt = now;
  }

  /** Forgets the box. */
  void dropBox() {
    box = null;
  }

  /**
   * Records which heads are beside the block, and says whether clients have to be told.
   *
   * @param signature the heads now beside it, from {@link #signatureOf}
   *
   * @return {@code true} the first time, and whenever the heads differ from the last call
   */
  boolean headsChanged(int signature) {
    boolean changed = !told || signature != toldSignature;
    told = true;
    toldSignature = signature;
    return changed;
  }

  /**
   * Syncs the tile entity after a neighbour change, if that changed the heads beside it. The
   * client never gets {@code neighborChanged}, and its renderer caches what it read of the heads,
   * so a head placed or broken shows on the next frame rather than at the renderer's once-a-second
   * recheck. A head notifies its neighbours every time it changes colour too, which changes
   * nothing drawn here. Sent at the end of the tick, so it arrives after the neighbour's block
   * change rather than before it.
   *
   * @param tileEntity the mount kit or cover, on the server
   */
  void syncIfHeadsChanged(AbstractTileEntity tileEntity) {
    if (headsChanged(signatureOf(tileEntity.getWorld(), tileEntity.getPos()))) {
      CsmDeferredSync.syncAfterBlockChanges(tileEntity);
    }
  }

  /** The heads on a block's six sides: which blocks they are, how they face, their sections. */
  private static int signatureOf(World world, BlockPos pos) {
    int signature = 1;
    for (EnumFacing side : EnumFacing.VALUES) {
      BlockPos beside = pos.offset(side);
      int head = 0;
      if (world.isBlockLoaded(beside) && SignalMountKitOrientation.isSignalHead(world, beside)) {
        IBlockState state = world.getBlockState(beside);
        head = Block.getIdFromBlock(state.getBlock());
        if (state.getBlock() instanceof AbstractBlockControllableSignalHead) {
          head = head * 31
              + state.getValue(AbstractBlockControllableSignalHead.FACING).getIndex();
        }
        TileEntity te = BlockUtils.getTileEntitySafe(world, beside);
        if (te instanceof TileEntityTrafficSignalHead) {
          head = head * 31 + ((TileEntityTrafficSignalHead) te).getSectionCount();
        }
      }
      signature = signature * 31 + head;
    }
    return signature;
  }
}
