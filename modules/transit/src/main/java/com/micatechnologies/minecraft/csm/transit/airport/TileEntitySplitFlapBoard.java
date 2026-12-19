package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.transit.panel.PanelLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A split-flap board's cell. Every cell has one and every cell holds a copy of the board's
 * settings, so any can become the board's controller as cells are added and removed; the
 * controller's are the ones read.
 *
 * <p>Saved, and settable with {@code /blockdata} on any cell of the board (what one cell is
 * given is copied to the rest, {@link #spread}; a cell placed against a board takes the
 * board's):</p>
 * <ul>
 *   <li>{@code rows}: a list of strings, the board's own rows (a gate board has one), a
 *       character a flap. Empty (the default) shows the flight schedule. At most {@link #MAX_ROWS} rows of
 *       {@link #MAX_ROW_LENGTH} characters; capitals are what the flaps carry.</li>
 *   <li>{@code yellow}: yellow letters in place of white.</li>
 *   <li>{@code frame}: 0 black (the baked frame), 1 bronze, 2 grey.</li>
 *   <li>{@code gate}: a gate board's gate, 1 to 80 (A1 to D20), as the gate sign counts.</li>
 * </ul>
 *
 * @since 2026.12
 */
public class TileEntitySplitFlapBoard extends AbstractTileEntity {

  /** The most rows a board keeps: the tallest board's. */
  public static final int MAX_ROWS = SplitFlapText.rows(BlockSplitFlapBoard.MAX_HEIGHT);
  /** The longest row kept: the widest board's. */
  public static final int MAX_ROW_LENGTH = SplitFlapText.cols(BlockSplitFlapBoard.MAX_WIDTH);

  private static final String K_ROWS = "rows";
  private static final String K_YELLOW = "yellow";
  private static final String K_FRAME = "frame";
  private static final String K_GATE = "gate";

  private List<String> rows = Collections.emptyList();
  private boolean yellow;
  private int frame;
  private int gate = 1;

  /** Client only, never saved: the board this cell is in; made when first asked for. */
  private PanelLayout layout;

  // Client only, never saved, the controller's (TileEntitySplitFlapBoardRenderer): what the
  // board is turning to, what it was showing when that began and when, and what its list of
  // letters was compiled for.
  transient char[][] clientTarget;
  transient char[][] clientFrom;
  transient long clientChangeTick = Long.MIN_VALUE;
  transient int clientChangeTicks;
  transient long clientInputKey = Long.MIN_VALUE;
  transient int clientVersion;
  transient long clientCompiledKey = Long.MIN_VALUE;
  transient long clientShapeKey = Long.MIN_VALUE;
  /** Moves whenever the saved settings change, so the renderer lays the board out again. */
  transient int settingsVersion;

  @Override
  public void readNBT(NBTTagCompound compound) {
    List<String> read = new ArrayList<>();
    NBTTagList list = compound.getTagList(K_ROWS, Constants.NBT.TAG_STRING);
    for (int i = 0; i < list.tagCount() && i < MAX_ROWS; i++) {
      read.add(clean(list.getStringTagAt(i)));
    }
    rows = read.isEmpty() ? Collections.emptyList() : read;
    yellow = compound.getBoolean(K_YELLOW);
    frame = Math.max(0, Math.min(2, compound.getInteger(K_FRAME)));
    gate = compound.hasKey(K_GATE) ? clampGate(compound.getInteger(K_GATE)) : 1;
    settingsVersion++;
    // A tile entity being loaded has no world yet; one that has was written by a command.
    if (world != null && !world.isRemote && world.getMinecraftServer() != null) {
      world.getMinecraftServer().addScheduledTask(this::spread);
    }
  }

  /**
   * Gives every other cell of the board this cell's settings, so whichever cell is the
   * controller, now or after cells are removed, shows them. Server side.
   */
  public void spread() {
    if (world == null || world.isRemote || isInvalid()) {
      return;
    }
    BlockSplitFlapBoard.forEachCell(world, pos, (at, te) -> {
      if (te != this && te instanceof TileEntitySplitFlapBoard) {
        ((TileEntitySplitFlapBoard) te).copyFrom(this);
      }
    });
  }

  /**
   * Takes another cell's settings, and sends them to the clients if they differ.
   *
   * @param other a cell of the same board
   */
  public void copyFrom(TileEntitySplitFlapBoard other) {
    if (rows.equals(other.rows) && yellow == other.yellow && frame == other.frame
        && gate == other.gate) {
      return;
    }
    rows = other.rows.isEmpty() ? Collections.emptyList() : new ArrayList<>(other.rows);
    yellow = other.yellow;
    frame = other.frame;
    gate = other.gate;
    settingsVersion++;
    if (world != null) {
      markDirtySync(world, pos, true);
    }
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    if (!rows.isEmpty()) {
      NBTTagList list = new NBTTagList();
      for (String row : rows) {
        list.appendTag(new NBTTagString(row));
      }
      compound.setTag(K_ROWS, list);
    }
    if (yellow) {
      compound.setBoolean(K_YELLOW, true);
    }
    if (frame != 0) {
      compound.setInteger(K_FRAME, frame);
    }
    if (gate != 1) {
      compound.setInteger(K_GATE, gate);
    }
    return compound;
  }

  private static int clampGate(int gate) {
    return Math.max(1, Math.min(
        FlightSchedule.GATE_LETTERS.length() * FlightSchedule.GATE_NUMBERS, gate));
  }

  /** A row as it is kept: printable characters only, cut to the widest board. */
  private static String clean(String row) {
    StringBuilder out = new StringBuilder();
    for (int i = 0; row != null && i < row.length() && out.length() < MAX_ROW_LENGTH; i++) {
      char ch = row.charAt(i);
      out.append(ch < 32 || ch > 126 ? ' ' : ch);
    }
    return out.toString();
  }

  /** The board's own rows; empty when it shows the schedule. */
  public List<String> getRows() {
    return rows;
  }

  public boolean isYellow() {
    return yellow;
  }

  /** The frame: 0 black, 1 bronze, 2 grey. */
  public int getFrame() {
    return frame;
  }

  /** A gate board's gate, 1 to 80. */
  public int getGate() {
    return gate;
  }

  /**
   * Sets everything an editor sets, capped as a save is, and sends it to the clients.
   *
   * @param newRows the board's own rows; trailing blank rows are dropped, and none shows the
   *                schedule
   * @param yellow  yellow letters
   * @param frame   0 black, 1 bronze, 2 grey
   * @param gate    a gate board's gate
   */
  public void set(List<String> newRows, boolean yellow, int frame, int gate) {
    List<String> kept = new ArrayList<>();
    for (int i = 0; newRows != null && i < newRows.size() && i < MAX_ROWS; i++) {
      kept.add(clean(newRows.get(i)));
    }
    while (!kept.isEmpty() && kept.get(kept.size() - 1).trim().isEmpty()) {
      kept.remove(kept.size() - 1);
    }
    this.rows = kept.isEmpty() ? Collections.emptyList() : kept;
    this.yellow = yellow;
    this.frame = Math.max(0, Math.min(2, frame));
    this.gate = clampGate(gate);
    settingsVersion++;
    if (world != null) {
      markDirtySync(world, pos, true);
      spread();
    }
  }

  /** Which board this is; departures if this is no longer a board. */
  public int getKind() {
    Block block = world == null ? null : world.getBlockState(pos).getBlock();
    return block instanceof BlockSplitFlapBoard ? ((BlockSplitFlapBoard) block).getKind()
        : SplitFlapText.DEPARTURES;
  }

  /**
   * Works the layout out again if it may have changed. The renderer calls this every frame before
   * reading it.
   */
  @SideOnly(Side.CLIENT)
  public void refreshLayout() {
    getLayout().refresh(world, pos);
  }

  /** The board this cell is in, as last worked out. A gate board's cells join only sideways. */
  public PanelLayout getLayout() {
    if (layout == null) {
      layout = new PanelLayout(BlockSplitFlapBoard.class, BlockSplitFlapBoard.MAX_WIDTH,
          BlockSplitFlapBoard.MAX_HEIGHT, true, getKind() == SplitFlapText.GATE);
    }
    return layout;
  }

  @Override
  @SideOnly(Side.CLIENT)
  public AxisAlignedBB getRenderBoundingBox() {
    return world == null ? new AxisAlignedBB(pos, pos.add(1, 1, 1))
        : getLayout().getRenderBox(pos);
  }

  /** A board meant to be read across a hall. */
  @Override
  public double getMaxRenderDistanceSquared() {
    return CsmPerformance.capRenderDistanceSq(96.0 * 96.0);
  }

  /** Releases the board's list when a cell is removed (only the controller holds one). */
  @Override
  public void invalidate() {
    super.invalidate();
    if (world != null && world.isRemote) {
      TileEntitySplitFlapBoardRenderer.release(pos);
    }
  }

  /** And when its chunk unloads. */
  @Override
  public void onChunkUnload() {
    super.onChunkUnload();
    if (world != null && world.isRemote) {
      TileEntitySplitFlapBoardRenderer.release(pos);
    }
  }

  /** Nothing a baked model draws comes from here. */
  @Override
  protected long getBakedModelKey() {
    return 0L;
  }
}
