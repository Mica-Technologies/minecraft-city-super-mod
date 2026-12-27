package com.micatechnologies.minecraft.csm.transit;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

/**
 * A one-block information board that shows a page of a list, by where it stands in its bank. The
 * bank is looked up once a second ({@link #refreshView}) rather than every frame.
 *
 * <p>Boards of the same block facing the same way, side by side and stacked, are a bank, read like
 * a page of text: left to right along a row, then the row below. A board's page is the number of
 * boards to its reader's left in its row, plus the whole rows above it times the row's width. A
 * bank is followed no further than {@link #REACH} boards each way.</p>
 *
 * @since 2026.12
 */
public abstract class AbstractTileEntityBankBoard extends AbstractTileEntity {

  /** How far along a row or up a column a bank is followed. */
  private static final int REACH = 8;
  private static final long VIEW_TICKS = 20;

  private long checkedAt = Long.MIN_VALUE;
  private int page;
  private EnumFacing facing = EnumFacing.NORTH;

  /** Whether {@code block} is the kind of board this tile entity belongs to. */
  protected abstract boolean isBoard(Block block);

  /**
   * Called when the bank was looked up again.
   *
   * @param block this board's block
   * @param width how many boards its row has
   * @param above how many boards are above it
   */
  protected abstract void onBankLookedUp(Block block, int width, int above);

  /** Called for each other board met while the bank is looked up. */
  protected void onBoardMet(BlockPos at) {
  }

  /** Releases what the board's renderer holds for it. Called on the client only. */
  protected abstract void releaseLists();

  /**
   * Looks the facing and the page up again if the last answer is older than a second. The
   * renderer calls this every frame, before reading them.
   */
  public final void refreshView() {
    if (world == null) {
      return;
    }
    long now = world.getTotalWorldTime();
    if (checkedAt != Long.MIN_VALUE && now - checkedAt < VIEW_TICKS && now >= checkedAt) {
      return;
    }
    checkedAt = now;
    IBlockState state = world.getBlockState(pos);
    Block block = state.getBlock();
    if (!isBoard(block)) {
      return;
    }
    facing = state.getValue(AbstractBlockRotatableNSEW.FACING);
    // the reader faces the screen, so their left is the facing turned clockwise
    EnumFacing left = facing.rotateY();
    int before = count(left, block);
    int width = before + 1 + count(left.getOpposite(), block);
    int above = count(EnumFacing.UP, block);
    page = above * width + before;
    onBankLookedUp(block, width, above);
  }

  /** Has the next {@link #refreshView} look, however new the last answer is. */
  protected final void lookAgain() {
    checkedAt = Long.MIN_VALUE;
  }

  /** How many boards of this block, facing this way, follow on from this one. */
  protected final int count(EnumFacing step, Block block) {
    int n = 0;
    BlockPos at = pos;
    while (n < REACH) {
      at = at.offset(step);
      IBlockState other = world.getBlockState(at);
      if (other.getBlock() != block
          || other.getValue(AbstractBlockRotatableNSEW.FACING) != facing) {
        break;
      }
      onBoardMet(at);
      n++;
    }
    return n;
  }

  /** The board's page within its bank, as last looked up: 0 for the first board. */
  public int getPage() {
    return page;
  }

  /** The board's facing, as last looked up. */
  public EnumFacing getFacing() {
    return facing;
  }

  @Override
  public AxisAlignedBB getRenderBoundingBox() {
    return new AxisAlignedBB(getPos());
  }

  /** Text about half a sixteenth of a block high is not read from further away than this. */
  @Override
  public double getMaxRenderDistanceSquared() {
    return CsmPerformance.capRenderDistanceSq(48.0 * 48.0);
  }

  /** Releases the board's text list when it is removed. */
  @Override
  public void invalidate() {
    super.invalidate();
    if (world != null && world.isRemote) {
      releaseLists();
    }
  }

  /** And when its chunk unloads. */
  @Override
  public void onChunkUnload() {
    super.onChunkUnload();
    if (world != null && world.isRemote) {
      releaseLists();
    }
  }

  /** Nothing a baked model draws comes from here: what the board lists is its renderer's. */
  @Override
  protected long getBakedModelKey() {
    return 0L;
  }
}
