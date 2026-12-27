package com.micatechnologies.minecraft.csm.venues.av;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmText;
import com.micatechnologies.minecraft.csm.venues.BlockVenue;
import com.micatechnologies.minecraft.csm.venues.BlockVenueUnit;
import java.util.Arrays;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * A board whose renderer keeps its words in display lists: counts the changes the lists have to
 * follow, and releases them when the board goes.
 *
 * @since 2026.12
 */
public abstract class AbstractVenueBoardTile extends AbstractTileEntity {

  private int textVersion;
  /** The text version the renderer's lists were compiled for (client). */
  private int renderedVersion = -1;

  /** Changes whenever the board's words or colours do. */
  public int getTextVersion() {
    return textVersion;
  }

  /** To call when something the renderer's lists draw has changed. */
  protected void textChanged() {
    textVersion++;
  }

  /** Whether the text changed since this was last asked: the renderer's lists are then stale. */
  public boolean takeTextChange() {
    boolean changed = renderedVersion != textVersion;
    renderedVersion = textVersion;
    return changed;
  }

  /** Notes a change made here and sends it to the clients watching. */
  protected void sync() {
    textChanged();
    if (world != null) {
      markDirtySync(world, pos, true);
    }
  }

  /** The way the board faces. */
  public EnumFacing getFacing() {
    if (world != null) {
      IBlockState s = world.getBlockState(pos);
      if (s.getBlock() instanceof BlockVenue) {
        return s.getValue(BlockVenue.FACING);
      }
    }
    return EnumFacing.NORTH;
  }

  /** Releases the renderer's lists for this board. Client only. */
  protected abstract void releaseLists();

  @Override
  public void invalidate() {
    super.invalidate();
    if (world != null && world.isRemote) {
      releaseLists();
    }
  }

  @Override
  public void onChunkUnload() {
    super.onChunkUnload();
    if (world != null && world.isRemote) {
      releaseLists();
    }
  }

  /** Nothing a baked model draws comes from here. */
  @Override
  protected long getBakedModelKey() {
    return 0L;
  }

  /** The whole unit, or this cell for a board of single blocks. */
  @Override
  public AxisAlignedBB getRenderBoundingBox() {
    if (world != null) {
      IBlockState s = world.getBlockState(pos);
      if (s.getBlock() instanceof BlockVenueUnit) {
        return ((BlockVenueUnit) s.getBlock()).worldOutline(pos, s.getValue(BlockVenue.FACING));
      }
    }
    return new AxisAlignedBB(pos);
  }

  /** The first {@code n} whole numbers in a line typed in the editor, -1 for each missing one. */
  protected static int[] numbers(String s, int n) {
    int[] out = new int[n];
    Arrays.fill(out, -1);
    int i = 0;
    for (String t : CsmText.cleanAscii(s, 64).split("[^0-9]+")) {
      if (t.isEmpty() || i >= n) {
        continue;
      }
      try {
        out[i++] = Integer.parseInt(t.length() > 3 ? t.substring(0, 3) : t);
      } catch (NumberFormatException ignored) {
        // not a number
      }
    }
    return out;
  }

  /** {@code v} up to {@code max}, or {@code old} when it is missing (below 0). */
  protected static int clamp(int v, int max, int old) {
    return v < 0 ? old : Math.min(max, v);
  }
}
