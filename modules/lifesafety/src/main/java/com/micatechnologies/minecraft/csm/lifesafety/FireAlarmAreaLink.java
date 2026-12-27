package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.api.CsmFireAlarmLink;
import com.micatechnologies.minecraft.csm.codeutils.CsmSectionPalette;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * Links or unlinks every fire alarm device in a box to one panel at once: what the area linker
 * does with two corner clicks and {@code /csmfirealarm link} does from a command.
 * <p>
 * A building of a few hundred appliances took one aimed click each, and a wall speaker is a plate
 * an eighth of a block deep, so the crosshair had to find every one. The box makes the panel's
 * wiring a matter of where the building is rather than of aiming at it.
 * <p>
 * Each device is treated exactly as a linker click on it would treat it: appliances go into the
 * panel's list, initiating devices are pointed at the panel and indexed on it, and followers (door
 * holders, annunciators) are pointed at it. A device linked to another panel is moved, as a click
 * moves it; an appliance listed on another panel stays listed there too, as it would after a
 * click, since appliances keep no back-reference to find it by.
 * <p>
 * The chunks the box covers are loaded first ({@link #loadChunks}), so a building bigger than a
 * player's view links in one pass. A 128-block box is at most 9 x 9 chunks; chunks never
 * generated are not generated, and their cells still count as skipped.
 * <p>
 * A NAC booster in the box is pointed at the panel. With a booster as the target instead
 * ({@link #link(World, TileEntityFireAlarmNacBooster, BlockPos, BlockPos, int)}), the appliances
 * in the box are linked to the booster and taken off its panel.
 *
 * @author Mica Technologies
 * @since 2026.10
 */
public final class FireAlarmAreaLink {

  /**
   * The most blocks one box may cover: 128 x 128 x 128. A 23-floor tower with a generous margin
   * is about a quarter of this. The cap is what bounds the server tick.
   */
  public static final long MAX_VOLUME = 128L * 128L * 128L;

  /** For a command, which may change any device. */
  private static final Predicate<BlockPos> ANYWHERE = pos -> true;

  private FireAlarmAreaLink() {
  }

  /** What one pass over a box did. */
  public static final class Result {

    public int appliancesLinked;
    public int appliancesAlready;
    public int initiatingLinked;
    public int initiatingMoved;
    public int initiatingAlready;
    public int followersLinked;
    public int followersAlready;
    /** NAC boosters pointed at the panel. */
    public int boostersLinked;
    public int boostersAlready;
    /** Appliances left alone because a NAC booster of this panel drives them. */
    public int appliancesOnBoosters;
    /** Booster linking only: appliances taken off the booster's panel, where they were listed too. */
    public int appliancesMoved;
    /** Unlinking only: devices that were linked to this panel and no longer are. */
    public int unlinked;
    /** Cells skipped because their chunk was not loaded (and had never been generated). */
    public int unloaded;
    /** Appliances left out because the panel has all it takes. */
    public int appliancesOverLimit;
    /** Devices left alone because the player may not build where they are. */
    public int refused;

    public int changed() {
      return appliancesLinked + initiatingLinked + initiatingMoved + followersLinked
          + boostersLinked + unlinked;
    }

    /** One line for chat: what was linked, what already was, and what could not be reached. */
    public String describeLink() {
      StringBuilder sb = new StringBuilder("Linked ")
          .append(appliancesLinked).append(plural(appliancesLinked, " appliance", " appliances"))
          .append(", ").append(initiatingLinked + initiatingMoved)
          .append(plural(initiatingLinked + initiatingMoved, " initiating device",
              " initiating devices"));
      if (initiatingMoved > 0) {
        sb.append(" (").append(initiatingMoved).append(" moved from another panel)");
      }
      if (followersLinked > 0) {
        sb.append(", ").append(followersLinked)
            .append(plural(followersLinked, " follower", " followers"));
      }
      if (boostersLinked > 0) {
        sb.append(", ").append(boostersLinked)
            .append(plural(boostersLinked, " NAC booster", " NAC boosters"));
      }
      int already = appliancesAlready + initiatingAlready + followersAlready + boostersAlready;
      sb.append("; ").append(already).append(" already linked");
      if (appliancesOnBoosters > 0) {
        sb.append("; ").append(appliancesOnBoosters)
            .append(plural(appliancesOnBoosters, " appliance", " appliances"))
            .append(" left on this panel's NAC boosters");
      }
      if (appliancesOverLimit > 0) {
        sb.append("; ").append(appliancesOverLimit)
            .append(plural(appliancesOverLimit, " appliance", " appliances"))
            .append(" left out: a panel takes ")
            .append(TileEntityFireAlarmControlPanel.MAX_APPLIANCES)
            .append(", link the rest to a NAC booster");
      }
      return sb.append(describeSkipped()).toString();
    }

    public String describeUnlink() {
      return "Unlinked " + unlinked + plural(unlinked, " device", " devices")
          + describeSkipped();
    }

    /** What the pass could not reach or was not allowed to change, empty if nothing. */
    private String describeSkipped() {
      return (unloaded > 0 ? "; " + unloaded + " blocks not loaded were skipped" : "")
          + (refused > 0 ? "; " + refused + plural(refused, " device", " devices")
          + " in a protected area left alone" : "");
    }

    private static String plural(int n, String one, String many) {
      return n == 1 ? one : many;
    }
  }

  /**
   * How many blocks the box between two corners covers, both corners included.
   */
  public static long volume(BlockPos a, BlockPos b) {
    return (Math.abs((long) a.getX() - b.getX()) + 1)
        * (Math.abs((long) a.getY() - b.getY()) + 1)
        * (Math.abs((long) a.getZ() - b.getZ()) + 1);
  }

  /**
   * Links every device in the box between two corners to a panel. Server side only.
   *
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   */
  public static Result link(World world, TileEntityFireAlarmControlPanel panel, BlockPos a,
      BlockPos b) {
    return link(world, panel, a, b, FireAlarmZones.GENERAL);
  }

  /**
   * Links every device in the box to a panel in one zone (#335): appliances and initiating
   * devices are stamped with it, and ones already linked move into it. Followers have no zone.
   *
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   * @since 2026.11
   */
  public static Result link(World world, TileEntityFireAlarmControlPanel panel, BlockPos a,
      BlockPos b, int zone) {
    return link(world, panel, a, b, zone, ANYWHERE);
  }

  /**
   * As {@link #link(World, TileEntityFireAlarmControlPanel, BlockPos, BlockPos, int)}, leaving
   * alone the devices the test refuses: those in a place the player linking may not build.
   *
   * @param mayChange whether the device at a position may be linked
   *
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   * @since 2026.12
   */
  public static Result link(World world, TileEntityFireAlarmControlPanel panel, BlockPos a,
      BlockPos b, int zone, Predicate<BlockPos> mayChange) {
    checkVolume(a, b);
    loadChunks(world, a, b);
    BlockPos panelPos = panel.getPos();
    Result result = new Result();
    Set<BlockPos> onBoosters = appliancesOnBoosters(world, panel);
    Map<BlockPos, Set<BlockPos>> movedFrom = new HashMap<>();
    forEachDevice(world, a, b, result, mayChange, FireAlarmAreaLink::isPanelDevice,
        (cell, block) -> {
      if (block instanceof BlockFireAlarmNacBooster) {
        TileEntity te = world.getTileEntity(cell);
        if (te instanceof TileEntityFireAlarmNacBooster) {
          if (((TileEntityFireAlarmNacBooster) te).linkToPanel(panel)
              == TileEntityFireAlarmSensor.LinkResult.ALREADY_LINKED) {
            result.boostersAlready++;
          } else {
            result.boostersLinked++;
          }
        }
      } else if (block instanceof CsmFireAlarmLink.Follower) {
        // another module's follower (a fare gate, a station gate)
        if (((CsmFireAlarmLink.Follower) block).followFireAlarmPanel(world, cell, panelPos)) {
          result.followersLinked++;
        } else {
          result.followersAlready++;
        }
      } else if (block instanceof IFireAlarmPanelFollower) {
        TileEntity te = world.getTileEntity(cell);
        if (te instanceof TileEntityFireAlarmSensor) {
          if (((TileEntityFireAlarmSensor) te).setLinkedPanelPos(panelPos)
              == TileEntityFireAlarmSensor.LinkResult.ALREADY_LINKED) {
            result.followersAlready++;
          } else {
            result.followersLinked++;
          }
        }
      } else if (block instanceof AbstractBlockFireAlarmSounder) {
        if (onBoosters.contains(cell)) {
          result.appliancesOnBoosters++;
        } else if (panel.isApplianceListFull() && !panel.isLinkedAppliance(cell)) {
          result.appliancesOverLimit++;
        } else if (panel.addLinkedAlarm(cell, zone)) {
          result.appliancesLinked++;
        } else {
          result.appliancesAlready++;
        }
      } else if (block instanceof AbstractBlockFireAlarmActivator) {
        TileEntity te = world.getTileEntity(cell);
        if (te instanceof TileEntityFireAlarmSensor) {
          TileEntityFireAlarmSensor sensor = (TileEntityFireAlarmSensor) te;
          BlockPos from = sensor.getLinkedPanelPos(world);
          TileEntityFireAlarmSensor.LinkResult linked = sensor.setLinkedPanelPos(panelPos);
          boolean rezoned = sensor.setZone(zone);
          // a residential alarm's system is the panel now, not its old group of alarms
          sensor.setInterconnectGroup(null);
          boolean indexed = panel.addLinkedInitiatingDevice(cell);
          if (linked == TileEntityFireAlarmSensor.LinkResult.RELINKED) {
            movedFrom.computeIfAbsent(from, k -> new HashSet<>()).add(cell);
            result.initiatingMoved++;
          } else if (linked == TileEntityFireAlarmSensor.LinkResult.ALREADY_LINKED && !indexed
              && !rezoned) {
            result.initiatingAlready++;
          } else {
            result.initiatingLinked++;
          }
        }
      }
    });
    // The panels they were moved from forget them, each in one go. One that is not loaded drops
    // them itself when it next sees them.
    movedFrom.forEach((from, moved) -> {
      TileEntity old = world.isBlockLoaded(from) ? world.getTileEntity(from) : null;
      if (old instanceof TileEntityFireAlarmControlPanel) {
        ((TileEntityFireAlarmControlPanel) old).removeLinkedDevices(moved::contains);
      }
    });
    if (result.changed() > 0) {
      panel.afterBulkLink();
    }
    return result;
  }

  /**
   * Unlinks every device in the box from a panel: the area form of a sneak-click. Devices linked
   * to some other panel are left alone. Server side only.
   *
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   */
  public static Result unlink(World world, TileEntityFireAlarmControlPanel panel, BlockPos a,
      BlockPos b) {
    return unlink(world, panel, a, b, ANYWHERE);
  }

  /**
   * As {@link #unlink(World, TileEntityFireAlarmControlPanel, BlockPos, BlockPos)}, leaving alone
   * the devices the test refuses.
   *
   * @param mayChange whether the device at a position may be unlinked
   *
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   * @since 2026.12
   */
  public static Result unlink(World world, TileEntityFireAlarmControlPanel panel, BlockPos a,
      BlockPos b, Predicate<BlockPos> mayChange) {
    checkVolume(a, b);
    BlockPos panelPos = panel.getPos();
    Result result = new Result();
    loadChunks(world, a, b);
    Set<BlockPos> indexedBefore = new HashSet<>(panel.getLinkedInitiatingDevices());
    indexedBefore.addAll(panel.getLinkedBoosters());
    // The panel's own lists are walked rather than the box, so a device that has since been
    // broken is unlinked too; only the devices' own back-references need the world.
    result.unlinked = panel.removeLinkedDevices(p -> inBox(p, a, b) && mayChange.test(p));
    forEachDevice(world, a, b, result, mayChange, block -> block instanceof BlockFireAlarmNacBooster
        || block instanceof IFireAlarmPanelFollower
        || block instanceof AbstractBlockFireAlarmActivator, (cell, block) -> {
      if (block instanceof BlockFireAlarmNacBooster) {
        TileEntity te = world.getTileEntity(cell);
        if (te instanceof TileEntityFireAlarmNacBooster
            && panelPos.equals(((TileEntityFireAlarmNacBooster) te).getLinkedPanelPos())) {
          ((TileEntityFireAlarmNacBooster) te).clearLinkedPanel();
          if (!indexedBefore.contains(cell)) {
            result.unlinked++;
          }
        }
        return;
      }
      TileEntity te = world.getTileEntity(cell);
      if (te instanceof TileEntityFireAlarmSensor
          && panelPos.equals(((TileEntityFireAlarmSensor) te).getLinkedPanelPos(world))) {
        ((TileEntityFireAlarmSensor) te).clearLinkedPanel();
        // Followers are not on the panel's lists, so they count here. An initiating device was
        // counted as it left the panel's index, unless it reported to the panel without being on
        // it (linked before the panel kept an index).
        if (block instanceof IFireAlarmPanelFollower || !indexedBefore.contains(cell)) {
          result.unlinked++;
        }
      }
    });
    return result;
  }

  /**
   * Interconnects every residential alarm in the box with a home system of alarms that has no
   * panel (#335): the area form of clicking one alarm and then each of the others. Alarms that
   * report to a panel are moved off it. Server side only.
   *
   * @param head the alarm the system is keyed by: its group if it has one, else its own position
   *
   * @return how many joined ({@link Result#initiatingLinked}) and how many already had
   *     ({@link Result#initiatingAlready})
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   * @since 2026.11
   */
  public static Result interconnect(World world, TileEntityFireAlarmSensor head, BlockPos a,
      BlockPos b) {
    return interconnect(world, head, a, b, ANYWHERE);
  }

  /**
   * As {@link #interconnect(World, TileEntityFireAlarmSensor, BlockPos, BlockPos)}, leaving alone
   * the alarms the test refuses.
   *
   * @param mayChange whether the alarm at a position may be changed
   *
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   * @since 2026.12
   */
  public static Result interconnect(World world, TileEntityFireAlarmSensor head, BlockPos a,
      BlockPos b, Predicate<BlockPos> mayChange) {
    checkVolume(a, b);
    loadChunks(world, a, b);
    Result result = new Result();
    BlockPos headGroup = head.getInterconnectGroup();
    BlockPos group = headGroup == null ? head.getPos() : headGroup;
    if (headGroup == null) {
      head.setInterconnectGroup(group);
    }
    forEachDevice(world, a, b, result, mayChange, block -> block instanceof BlockResidentialAlarm,
        (cell, block) -> {
      TileEntity te = world.getTileEntity(cell);
      if (!(te instanceof TileEntityFireAlarmSensor)) {
        return;
      }
      TileEntityFireAlarmSensor alarm = (TileEntityFireAlarmSensor) te;
      BlockPos oldPanel = alarm.getLinkedPanelPos(world);
      if (oldPanel != null) {
        alarm.clearLinkedPanel();
        TileEntity panelTe = world.getTileEntity(oldPanel);
        if (panelTe instanceof TileEntityFireAlarmControlPanel) {
          ((TileEntityFireAlarmControlPanel) panelTe).removeLinkedInitiatingDevice(cell);
        }
      }
      if (alarm.setInterconnectGroup(group)) {
        result.initiatingLinked++;
      } else {
        result.initiatingAlready++;
      }
    });
    return result;
  }

  /**
   * Takes every residential alarm in the box off the home system a head alarm is on.
   *
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   * @since 2026.11
   */
  public static Result disconnect(World world, TileEntityFireAlarmSensor head, BlockPos a,
      BlockPos b) {
    return disconnect(world, head, a, b, ANYWHERE);
  }

  /**
   * As {@link #disconnect(World, TileEntityFireAlarmSensor, BlockPos, BlockPos)}, leaving alone the
   * alarms the test refuses.
   *
   * @param mayChange whether the alarm at a position may be changed
   *
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   * @since 2026.12
   */
  public static Result disconnect(World world, TileEntityFireAlarmSensor head, BlockPos a,
      BlockPos b, Predicate<BlockPos> mayChange) {
    checkVolume(a, b);
    loadChunks(world, a, b);
    Result result = new Result();
    BlockPos group = head.getInterconnectGroup();
    forEachDevice(world, a, b, result, mayChange, block -> block instanceof BlockResidentialAlarm,
        (cell, block) -> {
      TileEntity te = world.getTileEntity(cell);
      if (group != null && te instanceof TileEntityFireAlarmSensor
          && group.equals(((TileEntityFireAlarmSensor) te).getInterconnectGroup())) {
        ((TileEntityFireAlarmSensor) te).setInterconnectGroup(null);
        result.unlinked++;
      }
    });
    return result;
  }

  /**
   * Links every appliance in the box to a NAC booster in one zone: the area form of clicking each
   * with the booster selected. An appliance also listed on the booster's panel is taken off the
   * panel ({@link Result#appliancesMoved}), so the booster alone sounds it. Initiating devices and
   * followers report to panels, not boosters, and are left alone. Server side only.
   *
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   * @since 2026.12
   */
  public static Result link(World world, TileEntityFireAlarmNacBooster booster, BlockPos a,
      BlockPos b, int zone) {
    return link(world, booster, a, b, zone, ANYWHERE);
  }

  /**
   * As {@link #link(World, TileEntityFireAlarmNacBooster, BlockPos, BlockPos, int)}, leaving alone
   * the appliances the test refuses.
   *
   * @param mayChange whether the appliance at a position may be linked
   *
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   * @since 2026.12
   */
  public static Result link(World world, TileEntityFireAlarmNacBooster booster, BlockPos a,
      BlockPos b, int zone, Predicate<BlockPos> mayChange) {
    checkVolume(a, b);
    loadChunks(world, a, b);
    Result result = new Result();
    forEachDevice(world, a, b, result, mayChange,
        block -> block instanceof AbstractBlockFireAlarmSounder, (cell, block) -> {
      switch (booster.linkAppliance(cell, zone)) {
        case MOVED_FROM_PANEL:
          result.appliancesMoved++;
          result.appliancesLinked++;
          break;
        case LINKED:
        case REZONED:
          result.appliancesLinked++;
          break;
        default:
          result.appliancesAlready++;
      }
    });
    if (result.changed() > 0) {
      booster.afterBulkLink();
    }
    return result;
  }

  /**
   * Unlinks every appliance in the box from a NAC booster. Server side only.
   *
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   * @since 2026.12
   */
  public static Result unlink(World world, TileEntityFireAlarmNacBooster booster, BlockPos a,
      BlockPos b) {
    return unlink(world, booster, a, b, ANYWHERE);
  }

  /**
   * As {@link #unlink(World, TileEntityFireAlarmNacBooster, BlockPos, BlockPos)}, leaving alone the
   * appliances the test refuses.
   *
   * @param mayChange whether the appliance at a position may be unlinked
   *
   * @throws IllegalArgumentException if the box is larger than {@link #MAX_VOLUME}
   * @since 2026.12
   */
  public static Result unlink(World world, TileEntityFireAlarmNacBooster booster, BlockPos a,
      BlockPos b, Predicate<BlockPos> mayChange) {
    checkVolume(a, b);
    Result result = new Result();
    // the booster's own list is walked, so nothing in the world needs loading
    result.unlinked = booster.removeLinkedDevices(p -> inBox(p, a, b) && mayChange.test(p));
    return result;
  }

  /** One line for chat after linking a box to a NAC booster. */
  public static String describeBoosterLink(Result result) {
    StringBuilder sb = new StringBuilder("Linked ").append(result.appliancesLinked)
        .append(result.appliancesLinked == 1 ? " appliance" : " appliances")
        .append(" to the NAC booster");
    if (result.appliancesMoved > 0) {
      sb.append(" (").append(result.appliancesMoved).append(" moved off its panel)");
    }
    sb.append("; ").append(result.appliancesAlready).append(" already linked");
    return sb.append(result.describeSkipped()).toString();
  }

  /**
   * Loads every chunk the box covers that has been generated, so a pass over the box sees the
   * whole building and not only the part near a player. Synchronous: a 128-block box is at most
   * 9 x 9 chunks, read from disk once, and only on a deliberate link. A chunk that was never
   * generated is not generated here. They unload again in the usual way once nobody is near.
   *
   * @param world the world (does nothing on a client)
   * @param a     one corner
   * @param b     the other
   *
   * @return how many chunks had to be loaded
   * @since 2026.12
   */
  public static int loadChunks(World world, BlockPos a, BlockPos b) {
    if (world.isRemote) {
      return 0;
    }
    int loaded = 0;
    int cx0 = Math.min(a.getX(), b.getX()) >> 4;
    int cx1 = Math.max(a.getX(), b.getX()) >> 4;
    int cz0 = Math.min(a.getZ(), b.getZ()) >> 4;
    int cz1 = Math.max(a.getZ(), b.getZ()) >> 4;
    for (int cx = cx0; cx <= cx1; cx++) {
      for (int cz = cz0; cz <= cz1; cz++) {
        if (world.getChunkProvider().getLoadedChunk(cx, cz) == null
            && world.getChunkProvider().isChunkGeneratedAt(cx, cz)) {
          world.getChunk(cx, cz);
          // Let it go again once the link is done, unless a player is watching it by then.
          FireAlarmChunkKeeper.releaseLater(world, new net.minecraft.util.math.ChunkPos(cx, cz));
          loaded++;
        }
      }
    }
    return loaded;
  }

  private static boolean isPanelDevice(Block block) {
    return block instanceof BlockFireAlarmNacBooster
        || block instanceof CsmFireAlarmLink.Follower
        || block instanceof IFireAlarmPanelFollower
        || block instanceof AbstractBlockFireAlarmSounder
        || block instanceof AbstractBlockFireAlarmActivator;
  }

  /**
   * Visits every wanted block in the box, chunk section by chunk section. A section that is empty,
   * or whose palette holds no wanted block, is passed over unread: that is most of any box, and a
   * building's worth of cells used to be read one world lookup at a time.
   *
   * @param result    counts the cells in chunks that are not loaded, and the devices refused
   * @param mayChange whether the device at a position may be changed
   * @param wanted    the blocks to visit
   * @param visitor   takes each one's position and block
   */
  private static void forEachDevice(World world, BlockPos a, BlockPos b, Result result,
      Predicate<BlockPos> mayChange, Predicate<Block> wanted, BiConsumer<BlockPos, Block> visitor) {
    int minX = Math.min(a.getX(), b.getX());
    int maxX = Math.max(a.getX(), b.getX());
    int minY = Math.min(a.getY(), b.getY());
    int maxY = Math.max(a.getY(), b.getY());
    int minZ = Math.min(a.getZ(), b.getZ());
    int maxZ = Math.max(a.getZ(), b.getZ());
    for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
      for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
        int x0 = Math.max(minX, cx << 4);
        int x1 = Math.min(maxX, (cx << 4) + 15);
        int z0 = Math.max(minZ, cz << 4);
        int z1 = Math.min(maxZ, (cz << 4) + 15);
        Chunk chunk = world.getChunkProvider().getLoadedChunk(cx, cz);
        if (chunk == null) {
          result.unloaded += (x1 - x0 + 1) * (z1 - z0 + 1) * (maxY - minY + 1);
          continue;
        }
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
          if (section == Chunk.NULL_BLOCK_STORAGE || section.isEmpty()) {
            continue;
          }
          int y0 = Math.max(minY, section.getYLocation());
          int y1 = Math.min(maxY, section.getYLocation() + 15);
          if (y0 > y1 || !CsmSectionPalette.mayContain(section.getData(),
              state -> wanted.test(state.getBlock()))) {
            continue;
          }
          for (int y = y0; y <= y1; y++) {
            for (int z = z0; z <= z1; z++) {
              for (int x = x0; x <= x1; x++) {
                Block block = section.get(x & 15, y & 15, z & 15).getBlock();
                if (!wanted.test(block)) {
                  continue;
                }
                BlockPos pos = new BlockPos(x, y, z);
                if (mayChange.test(pos)) {
                  visitor.accept(pos, block);
                } else {
                  result.refused++;
                }
              }
            }
          }
        }
      }
    }
  }

  /** The appliances on a panel's NAC boosters that are loaded: a panel link leaves them there. */
  private static Set<BlockPos> appliancesOnBoosters(World world,
      TileEntityFireAlarmControlPanel panel) {
    Set<BlockPos> out = new HashSet<>();
    for (BlockPos bp : panel.getLinkedBoosters()) {
      if (world.isBlockLoaded(bp)) {
        TileEntity te = world.getTileEntity(bp);
        if (te instanceof TileEntityFireAlarmNacBooster) {
          out.addAll(((TileEntityFireAlarmNacBooster) te).getConnectedAppliances());
        }
      }
    }
    return out;
  }

  /** One line for chat after {@link #interconnect}. */
  public static String describeInterconnect(Result result) {
    return "Interconnected " + result.initiatingLinked + " alarm"
        + (result.initiatingLinked == 1 ? "" : "s") + "; " + result.initiatingAlready
        + " already were" + result.describeSkipped();
  }

  private static void checkVolume(BlockPos a, BlockPos b) {
    long volume = volume(a, b);
    if (volume > MAX_VOLUME) {
      throw new IllegalArgumentException("That box is " + volume + " blocks; the most is "
          + MAX_VOLUME + " (128 x 128 x 128). Link a large building in parts.");
    }
  }

  private static boolean inBox(BlockPos p, BlockPos a, BlockPos b) {
    return p.getX() >= Math.min(a.getX(), b.getX()) && p.getX() <= Math.max(a.getX(), b.getX())
        && p.getY() >= Math.min(a.getY(), b.getY()) && p.getY() <= Math.max(a.getY(), b.getY())
        && p.getZ() >= Math.min(a.getZ(), b.getZ()) && p.getZ() <= Math.max(a.getZ(), b.getZ());
  }
}
