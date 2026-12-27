package com.micatechnologies.minecraft.csm.healthcare.nursecall;

import com.micatechnologies.minecraft.csm.codeutils.CsmChunks;
import com.micatechnologies.minecraft.csm.codeutils.CsmServerThread;
import com.micatechnologies.minecraft.csm.codeutils.CsmText;
import com.micatechnologies.minecraft.csm.codeutils.SerializationUtils;
import com.micatechnologies.minecraft.csm.healthcare.BlockHealthcareLight;
import com.micatechnologies.minecraft.csm.healthcare.HealthcareLinkCatchUp;
import com.micatechnologies.minecraft.csm.healthcare.LinkMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

/**
 * A dimension's nurse call wiring, in its saved data ({@code data/csm_healthcare_nursecall.dat}):
 * which device calls through which dome light, which dome light (or lone device) is which room on
 * which master panel, and which devices are calling.
 *
 * <p>Two levels. A <b>room</b> is a {@link BlockNurseCallDomeLight dome light} linked to a
 * {@link BlockNurseCallMasterPanel master panel}, and the call devices in that room are linked to
 * the dome light; a device can also be linked straight to a panel, when it is a room of its own.
 * A panel shows {@link BlockNurseCallMasterPanel#ROOMS six rooms}, in the order they were
 * linked.</p>
 *
 * <p>A nurses' station's <b>monitors</b> ({@link BlockNurseStationMonitors}) are linked to one
 * panel each, any number to a panel, and show its rooms' calls: they take no room on it and are
 * kept apart from the rooms, and whenever the panel is brought up to date they are too.</p>
 *
 * <p>It is all event-driven: a device pressed, a call cancelled or a link made updates the dome
 * light and the panel it reaches, once, and nothing polls. A block in a chunk that is not loaded is
 * left as it is: its call is still recorded here, and it catches up when its chunk loads
 * ({@link HealthcareLinkCatchUp}). A block taken away takes its links with it.</p>
 *
 * @since 2026.10
 */
public class NurseCallNetwork extends WorldSavedData {

  /** The saved data's name. */
  public static final String NAME = "csm_healthcare_nursecall";

  /** What a linked position holds. */
  public enum Kind {
    PANEL, DOME, DEVICE, MONITOR
  }

  /** panel -> its rooms, dome light -> its devices */
  private final LinkMap links = new LinkMap();
  /** devices calling */
  private final Set<Long> calling = new HashSet<>();
  /** panel -> the station monitors showing it */
  private final LinkMap monitors = new LinkMap();
  /** the linked blocks by the chunks they depend on, or null to be worked out again */
  private Map<Long, List<BlockPos>> byChunk;

  public NurseCallNetwork(String name) {
    super(name);
  }

  public NurseCallNetwork() {
    this(NAME);
  }

  /**
   * The network of {@code world}'s dimension.
   *
   * @param world a server world
   *
   * @return its network, made empty if it has none yet
   */
  public static NurseCallNetwork get(World world) {
    return SerializationUtils.getSavedData(world.getPerWorldStorage(), NurseCallNetwork.class, NAME,
        NurseCallNetwork::new);
  }

  /**
   * What the block at {@code pos} is to the network.
   *
   * @param world the world
   * @param pos   a position
   *
   * @return its kind, or null if it is none of them
   */
  @Nullable
  public static Kind kindOf(World world, BlockPos pos) {
    Block b = world.getBlockState(pos).getBlock();
    if (b instanceof BlockNurseCallMasterPanel) {
      return Kind.PANEL;
    }
    if (b instanceof BlockNurseCallDomeLight) {
      return Kind.DOME;
    }
    if (b instanceof BlockNurseCallDevice) {
      return Kind.DEVICE;
    }
    if (b instanceof BlockNurseStationMonitors) {
      return Kind.MONITOR;
    }
    return null;
  }

  // --- links ---------------------------------------------------------------------------------

  /**
   * Links {@code child} to {@code parent}: a dome light or a device to a panel, a device to a
   * dome light, or a nurses' station monitor to a panel. A child already linked elsewhere moves.
   *
   * @param world  the world
   * @param parent the panel or dome light
   * @param child  the dome light or device
   *
   * @throws IllegalArgumentException with the reason, if the link cannot be made
   */
  public void link(World world, BlockPos parent, BlockPos child) {
    Kind pk = kindOf(world, parent);
    Kind ck = kindOf(world, child);
    if (pk == null || pk == Kind.DEVICE) {
      throw new IllegalArgumentException("there is no nurse call master panel or dome light at "
          + CsmText.coordinates(parent));
    }
    if (ck == null || ck == Kind.PANEL) {
      throw new IllegalArgumentException("there is no nurse call device, dome light or nurses'"
          + " station monitor at " + CsmText.coordinates(child));
    }
    if (ck == Kind.MONITOR) {
      if (pk != Kind.PANEL) {
        throw new IllegalArgumentException("a nurses' station monitor links to a master panel");
      }
      long p = parent.toLong();
      long c = child.toLong();
      if (!monitors.isLinked(p, c)) {
        monitors.link(p, c);
        markDirty();
      }
      refresh(world, child);
      return;
    }
    if (pk == Kind.DOME && ck == Kind.DOME) {
      throw new IllegalArgumentException("a dome light links to a master panel, not to another"
          + " dome light");
    }
    long p = parent.toLong();
    long c = child.toLong();
    if (links.isLinked(p, c)) {
      return;
    }
    if (pk == Kind.PANEL && childrenOf(p).size() >= BlockNurseCallMasterPanel.ROOMS) {
      throw new IllegalArgumentException("the panel at " + CsmText.coordinates(parent)
          + " already shows " + BlockNurseCallMasterPanel.ROOMS + " rooms; use another panel");
    }
    Long old = links.parentOf(c);
    links.link(p, c);
    markDirty();
    if (old != null) {
      refresh(world, BlockPos.fromLong(old));
    }
    refresh(world, child);
    refresh(world, parent);
  }

  /**
   * Unlinks {@code child} from {@code parent}.
   *
   * @param world  the world
   * @param parent the panel or dome light
   * @param child  the dome light or device
   *
   * @return whether it was linked there
   */
  public boolean unlink(World world, BlockPos parent, BlockPos child) {
    long p = parent.toLong();
    long c = child.toLong();
    if (monitors.isLinked(p, c)) {
      monitors.unlink(c);
      markDirty();
      refresh(world, child);
      return true;
    }
    if (!links.isLinked(p, c)) {
      return false;
    }
    links.unlink(c);
    markDirty();
    refresh(world, parent);
    return true;
  }

  /**
   * Removes every link to or from a position that no longer holds what it was linked as.
   * Positions in chunks that are not loaded are kept.
   *
   * @param world the world
   *
   * @return how many positions were dropped
   */
  public int prune(World world) {
    Set<Long> all = new HashSet<>();
    links.addPositions(all);
    monitors.addPositions(all);
    int dropped = 0;
    for (long l : all) {
      BlockPos pos = BlockPos.fromLong(l);
      if (!world.isBlockLoaded(pos)) {
        continue;
      }
      Kind k = kindOf(world, pos);
      boolean asChild = links.isChild(l);
      boolean asParent = links.isParent(l);
      boolean shown = monitors.isParent(l);
      boolean asMonitor = monitors.isChild(l);
      boolean ok = k != null && (!asChild || k != Kind.PANEL && k != Kind.MONITOR)
          && (!asParent || k == Kind.PANEL || k == Kind.DOME) && (!shown || k == Kind.PANEL)
          && (!asMonitor || k == Kind.MONITOR);
      if (!ok) {
        forget(l);
        dropped++;
      }
    }
    if (dropped > 0) {
      markDirty();
    }
    return dropped;
  }

  /**
   * A nurse call block has been replaced by something else: its links and its call go, and what it
   * was linked to is brought up to date. Without this a dome light broken and placed again
   * elsewhere kept its room on the panel for good.
   *
   * @param world the world
   * @param pos   where the block was
   * @param kind  what it was; nothing happens if that kind of block is there now
   */
  static void onBlockGone(World world, BlockPos pos, Kind kind) {
    if (world.isRemote) {
      return;
    }
    BlockPos at = pos.toImmutable();
    CsmServerThread.run(world, () -> {
      if (kindOf(world, at) != kind) {
        get(world).forget(world, at);
      }
    });
  }

  private void forget(World world, BlockPos pos) {
    long l = pos.toLong();
    BlockPos parent = parentOf(pos);
    List<Long> shown = new ArrayList<>(monitorsOf(l));
    if (!drop(l)) {
      return;
    }
    if (parent != null) {
      refresh(world, parent);
    }
    for (long m : shown) {
      refresh(world, BlockPos.fromLong(m));
    }
  }

  /**
   * Removes every link and call of a position from the network, leaving the blocks alone.
   *
   * @param l the position
   *
   * @return whether there were any
   */
  public boolean drop(long l) {
    boolean known = links.isChild(l) || links.isParent(l) || monitors.isChild(l)
        || monitors.isParent(l) || calling.contains(l);
    if (known) {
      forget(l);
      markDirty();
    }
    return known;
  }

  private void forget(long l) {
    monitors.unlink(l);
    monitors.unlinkChildren(l);
    links.unlink(l);
    links.unlinkChildren(l);
    calling.remove(l);
  }

  /** The children of a parent, in link order (rooms of a panel, devices of a dome light). */
  public List<Long> childrenOf(long parent) {
    return links.childrenOf(parent);
  }

  /**
   * The master panel a nurses' station monitor shows, or null.
   *
   * @param monitor the monitor
   *
   * @return its panel
   */
  @Nullable
  public BlockPos panelOfMonitor(BlockPos monitor) {
    Long p = monitors.parentOf(monitor.toLong());
    return p == null ? null : BlockPos.fromLong(p);
  }

  /**
   * The nurses' station monitors showing a panel, in link order.
   *
   * @param panel the panel
   *
   * @return its monitors
   */
  public List<Long> monitorsOf(long panel) {
    return monitors.childrenOf(panel);
  }

  /**
   * Which of a panel's six rooms are calling, one bit a room, from the network alone (the panel
   * need not be loaded).
   *
   * @param panel the panel
   *
   * @return the mask
   */
  public int panelMask(long panel) {
    int mask = 0;
    List<Long> rooms = childrenOf(panel);
    for (int i = 0; i < rooms.size() && i < BlockNurseCallMasterPanel.ROOMS; i++) {
      if (roomCalling(rooms.get(i))) {
        mask |= 1 << i;
      }
    }
    return mask;
  }

  /** The parent of a child, or null. */
  @Nullable
  public BlockPos parentOf(BlockPos child) {
    Long p = links.parentOf(child.toLong());
    return p == null ? null : BlockPos.fromLong(p);
  }

  // --- calls ---------------------------------------------------------------------------------

  /**
   * Whether the room at {@code room} (a dome light, or a device linked straight to a panel) has a
   * call: it is calling itself, or a device linked to it is.
   *
   * @param room the room's position
   *
   * @return true if it is calling
   */
  public boolean roomCalling(long room) {
    if (calling.contains(room)) {
      return true;
    }
    for (long k : childrenOf(room)) {
      if (calling.contains(k)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether the device at {@code pos} is recorded as calling.
   *
   * @param pos the device
   *
   * @return true if it is
   */
  public boolean isCalling(BlockPos pos) {
    return calling.contains(pos.toLong());
  }

  /**
   * Records a device's call starting or ending, and updates its room's dome light and panel.
   *
   * @param world   the world
   * @param device  the device
   * @param calling whether it is calling now
   */
  public void setCalling(World world, BlockPos device, boolean calling) {
    long d = device.toLong();
    boolean changed = calling ? this.calling.add(d) : this.calling.remove(d);
    if (!changed) {
      return;
    }
    markDirty();
    Long p = links.parentOf(d);
    if (p != null) {
      refresh(world, BlockPos.fromLong(p));
    }
  }

  /**
   * Cancels every call in a room: each calling device linked to the dome light at {@code dome},
   * as a nurse does at the room.
   *
   * @param world the world
   * @param dome  the dome light
   *
   * @return how many calls were cancelled
   */
  public int cancelRoom(World world, BlockPos dome) {
    int n = 0;
    for (long k : new ArrayList<>(childrenOf(dome.toLong()))) {
      if (calling.remove(k)) {
        n++;
        BlockPos pos = BlockPos.fromLong(k);
        if (world.isBlockLoaded(pos)) {
          IBlockState s = world.getBlockState(pos);
          if (s.getBlock() instanceof BlockNurseCallDevice && s.getValue(BlockNurseCallDevice.CALLING)) {
            world.setBlockState(pos, s.withProperty(BlockNurseCallDevice.CALLING, false), 3);
          }
        }
      }
    }
    if (n > 0) {
      markDirty();
      refresh(world, dome);
    }
    return n;
  }

  /**
   * Brings the linked blocks of a chunk that has just loaded up to date: calls may have started or
   * been cancelled while it was away.
   *
   * @param world the world
   * @param chunk the chunk, as {@code ChunkPos.asLong}
   */
  public void catchUp(World world, long chunk) {
    if (byChunk == null) {
      Set<Long> all = new HashSet<>();
      links.addPositions(all);
      monitors.addPositions(all);
      byChunk = HealthcareLinkCatchUp.byChunk(all);
    }
    for (BlockPos pos : byChunk.getOrDefault(chunk, Collections.emptyList())) {
      if (!world.isBlockLoaded(pos)) {
        continue;
      }
      IBlockState s = world.getBlockState(pos);
      if (s.getBlock() instanceof BlockNurseCallDevice) {
        boolean call = isCalling(pos);
        if (s.getValue(BlockNurseCallDevice.CALLING) != call) {
          world.setBlockState(pos, s.withProperty(BlockNurseCallDevice.CALLING, call), 3);
        }
      } else {
        refresh(world, pos);
      }
    }
  }

  @Override
  public void markDirty() {
    super.markDirty();
    byChunk = null;
  }

  /**
   * Brings the block at {@code pos} up to date with the network -- a dome light's lamp, a panel's
   * room lamps and the station monitors showing them, a monitor's room lamps -- and then whatever
   * it reports to.
   *
   * @param world the world
   * @param pos   a dome light, panel or station monitor (anything else is left alone)
   */
  public void refresh(World world, BlockPos pos) {
    if (!world.isBlockLoaded(pos)) {
      // a panel out of loaded chunks still has its monitors brought up to date
      for (long m : monitorsOf(pos.toLong())) {
        refresh(world, BlockPos.fromLong(m));
      }
      return;
    }
    IBlockState s = world.getBlockState(pos);
    Block b = s.getBlock();
    if (b instanceof BlockNurseCallDomeLight) {
      int state = s.getValue(BlockHealthcareLight.STATE);
      if (state == BlockHealthcareLight.RS_OFF || state == BlockHealthcareLight.RS_ON) {
        // A lamp beside a chunk that is not loaded keeps the power it last saw.
        boolean lit = roomCalling(pos.toLong()) || CsmChunks.isBlockPoweredIfLoaded(world, pos,
            state == BlockHealthcareLight.RS_ON);
        int want = lit ? BlockHealthcareLight.RS_ON : BlockHealthcareLight.RS_OFF;
        if (want != state) {
          world.setBlockState(pos, s.withProperty(BlockHealthcareLight.STATE, want), 3);
        }
      }
      Long p = links.parentOf(pos.toLong());
      if (p != null) {
        refresh(world, BlockPos.fromLong(p));
      }
    } else if (b instanceof BlockNurseStationMonitors) {
      Long p = monitors.parentOf(pos.toLong());
      int mask = p == null ? 0 : panelMask(p);
      TileEntity te = world.getTileEntity(pos);
      if (te instanceof TileEntityNurseStationMonitor
          && ((TileEntityNurseStationMonitor) te).getRooms() != mask) {
        ((TileEntityNurseStationMonitor) te).setRooms(mask);
      }
    } else if (b instanceof BlockNurseCallMasterPanel) {
      int mask = panelMask(pos.toLong());
      for (long m : monitorsOf(pos.toLong())) {
        refresh(world, BlockPos.fromLong(m));
      }
      TileEntity te = world.getTileEntity(pos);
      if (te instanceof TileEntityNurseCallPanel) {
        int before = ((TileEntityNurseCallPanel) te).getRooms();
        if (before != mask) {
          ((TileEntityNurseCallPanel) te).setRooms(mask);
          if ((mask & ~before) != 0) {
            world.playSound(null, pos, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, 1.0F,
                1.2F);
          }
          if ((before == 0) != (mask == 0)) {
            // its redstone signal follows "any room calling"
            world.notifyNeighborsOfStateChange(pos, b, false);
          }
        }
      }
    }
  }

  // --- saving --------------------------------------------------------------------------------

  @Override
  public void readFromNBT(@Nonnull NBTTagCompound nbt) {
    links.clear();
    calling.clear();
    monitors.clear();
    byChunk = null;
    links.readAll(nbt.getTagList("links", 10), "c");
    LinkMap.readLongs(nbt.getTagList("calling", 4), calling);
    monitors.readAll(nbt.getTagList("monitors", 10), "m");
  }

  @Override
  @Nonnull
  public NBTTagCompound writeToNBT(@Nonnull NBTTagCompound nbt) {
    nbt.setTag("links", links.writeAll("c"));
    nbt.setTag("calling", LinkMap.writeLongs(calling));
    nbt.setTag("monitors", monitors.writeAll("m"));
    return nbt;
  }
}
