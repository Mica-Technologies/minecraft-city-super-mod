package com.micatechnologies.minecraft.csm.technology.intercom;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;

/**
 * One intercom: where it is, its settings, who placed it, and the speakers linked to it, each in
 * one of its zones. The tile entity keeps it, and the dimension's {@link IntercomNetwork} holds
 * the same object, so an intercom whose chunk nobody has loaded still plays its programmes.
 *
 * <p>Sized for an airport. The links are indexed by chunk, so finding what a listener is under
 * reads the few chunks round them however many speakers there are. Clients are sent only how
 * many each zone has.</p>
 *
 * @since 2026.12
 */
public final class IntercomData {

  /** Speakers one intercom may link. */
  public static final int MAX_LINKS = 2048;
  /** How far from its intercom a speaker may be linked, in blocks. */
  public static final double MAX_LINK_DISTANCE = 1024.0;

  private BlockPos pos = BlockPos.ORIGIN;
  private IntercomSettings settings = IntercomSettings.DEFAULT;
  @Nullable
  private UUID owner;
  private String ownerName = "";
  /** Each linked speaker and its zone, 0 to 3. */
  private final Map<BlockPos, Integer> links = new LinkedHashMap<>();
  /** The linked speakers by chunk. */
  private final Map<Long, List<BlockPos>> byChunk = new HashMap<>();
  /** Linked positions where no speaker was found, and at how many checks in a row. */
  private final Map<BlockPos, Integer> missing = new HashMap<>();
  /** How many speakers each zone has. On a client this is all there is. */
  private final int[] counts = new int[IntercomSettings.ZONES];
  /**
   * Goes up with every change. The intercom's chunk and the network's file are saved apart, and
   * links can change while the chunk is not loaded, so the later of the two is the right one.
   */
  private int revision;
  /** Where the intercom stood when what was last read was saved. */
  @Nullable
  private BlockPos savedAt;

  public BlockPos getPos() {
    return pos;
  }

  void setPos(BlockPos to) {
    pos = to.toImmutable();
  }

  public IntercomSettings getSettings() {
    return settings;
  }

  void setSettings(IntercomSettings to) {
    settings = to;
  }

  @Nullable
  public UUID getOwner() {
    return owner;
  }

  public String getOwnerName() {
    return ownerName;
  }

  void setOwner(UUID id, String name) {
    owner = id;
    ownerName = name == null ? "" : name;
  }

  /** Whether a player may page on the intercom and change it. */
  public boolean mayUse(UUID player, boolean operator) {
    return !settings.isLocked() || operator || player.equals(owner);
  }

  /**
   * Moves the links along when the intercom was copied here from somewhere else, so a copied
   * building's intercom drives the copy's own speakers, and not the original's as well. Links to
   * speakers that now belong to another intercom are left out either way: one put back by an undo
   * may find its old speakers taken.
   *
   * @param taken whether a speaker is linked to an intercom somewhere else
   *
   * @return whether that changed any link, and so has to be saved
   */
  boolean settle(Predicate<BlockPos> taken) {
    boolean changed = false;
    if (savedAt != null && !savedAt.equals(pos)) {
      BlockPos by = pos.subtract(savedAt);
      Map<BlockPos, Integer> old = new LinkedHashMap<>(links);
      clearLinks();
      old.forEach((p, zone) -> {
        link(p.add(by), zone);
      });
      changed = !old.isEmpty();
    }
    for (BlockPos p : new ArrayList<>(links.keySet())) {
      if (taken.test(p)) {
        changed |= unlink(p);
      }
    }
    savedAt = null;
    return changed;
  }

  int getRevision() {
    return revision;
  }

  void touch() {
    revision++;
  }

  // --- links ---------------------------------------------------------------------------------

  /** Each linked speaker and its zone, read only. */
  public Map<BlockPos, Integer> getLinks() {
    return Collections.unmodifiableMap(links);
  }

  /** The zone a speaker is in, or -1 when it is not linked here. */
  public int zoneOf(BlockPos speaker) {
    Integer zone = links.get(speaker);
    return zone == null ? -1 : zone;
  }

  /** Links a speaker into a zone, or moves it there; false when the intercom is full. */
  boolean link(BlockPos speaker, int zone) {
    if (zone < 0 || zone >= IntercomSettings.ZONES
        || !links.containsKey(speaker) && links.size() >= MAX_LINKS) {
      return false;
    }
    BlockPos at = speaker.toImmutable();
    Integer before = links.put(at, zone);
    if (before == null) {
      byChunk.computeIfAbsent(chunkOf(at.getX() >> 4, at.getZ() >> 4), k -> new ArrayList<>(4))
          .add(at);
    } else {
      counts[before]--;
    }
    counts[zone]++;
    return true;
  }

  boolean unlink(BlockPos speaker) {
    Integer zone = links.remove(speaker);
    if (zone == null) {
      return false;
    }
    missing.remove(speaker);
    counts[zone]--;
    long chunk = chunkOf(speaker.getX() >> 4, speaker.getZ() >> 4);
    List<BlockPos> there = byChunk.get(chunk);
    there.remove(speaker);
    if (there.isEmpty()) {
      byChunk.remove(chunk);
    }
    return true;
  }

  /** Notes whether a check found no speaker at a link; returns how many in a row have not. */
  int missing(BlockPos speaker, boolean gone) {
    if (!gone) {
      missing.remove(speaker);
      return 0;
    }
    return missing.merge(speaker, 1, Integer::sum);
  }

  /** Whether a speaker is near enough to link. */
  boolean reaches(BlockPos speaker) {
    return pos.distanceSq(speaker) <= MAX_LINK_DISTANCE * MAX_LINK_DISTANCE;
  }

  private static long chunkOf(int cx, int cz) {
    return ChunkPos.asLong(cx, cz);
  }

  int clearLinks() {
    int n = links.size();
    links.clear();
    byChunk.clear();
    missing.clear();
    Arrays.fill(counts, 0);
    return n;
  }

  public int countIn(int zone) {
    return counts[zone];
  }

  /** How many speakers the zones of a mask have between them. */
  public int countInAll(int mask) {
    int n = 0;
    for (int i = 0; i < counts.length; i++) {
      n += (mask & 1 << i) != 0 ? counts[i] : 0;
    }
    return n;
  }

  /**
   * The speakers of some zones a listener is within range of, nearest first.
   *
   * @param mask  the zones, a bit each
   * @param x     the listener's position
   * @param y     the listener's position
   * @param z     the listener's position
   * @param range how far a speaker carries, in blocks
   * @param max   the most to return
   */
  public List<BlockPos> heardFrom(int mask, double x, double y, double z, double range,
      int max) {
    List<BlockPos> out = new ArrayList<>();
    double rangeSq = range * range;
    int toX = MathHelper.floor(x + range) >> 4;
    int toZ = MathHelper.floor(z + range) >> 4;
    for (int cx = MathHelper.floor(x - range) >> 4; cx <= toX; cx++) {
      for (int cz = MathHelper.floor(z - range) >> 4; cz <= toZ; cz++) {
        for (BlockPos p : byChunk.getOrDefault(chunkOf(cx, cz), Collections.emptyList())) {
          if (distanceSq(p, x, y, z) <= rangeSq && (mask & 1 << links.get(p)) != 0) {
            out.add(p);
          }
        }
      }
    }
    out.sort((a, b) -> Double.compare(distanceSq(a, x, y, z), distanceSq(b, x, y, z)));
    return out.size() > max ? new ArrayList<>(out.subList(0, max)) : out;
  }

  /** From a block's centre to a point, squared. */
  public static double distanceSq(BlockPos p, double x, double y, double z) {
    double dx = p.getX() + 0.5 - x;
    double dy = p.getY() + 0.5 - y;
    double dz = p.getZ() + 0.5 - z;
    return dx * dx + dy * dy + dz * dz;
  }

  // --- saved ---------------------------------------------------------------------------------

  NBTTagCompound write(NBTTagCompound tag) {
    settings.write(tag);
    if (owner != null) {
      tag.setUniqueId("ow", owner);
      tag.setString("on", ownerName);
    }
    int[] flat = new int[links.size() * 4];
    int i = 0;
    for (Map.Entry<BlockPos, Integer> e : links.entrySet()) {
      flat[i++] = e.getKey().getX();
      flat[i++] = e.getKey().getY();
      flat[i++] = e.getKey().getZ();
      flat[i++] = e.getValue();
    }
    tag.setIntArray("ln", flat);
    tag.setInteger("rv", revision);
    tag.setLong("at", pos.toLong());
    return tag;
  }

  /** What a client needs: everything but where the speakers are. */
  NBTTagCompound writeForClient(NBTTagCompound tag) {
    settings.write(tag);
    if (owner != null) {
      tag.setUniqueId("ow", owner);
      tag.setString("on", ownerName);
    }
    tag.setIntArray("zc", counts.clone());
    return tag;
  }

  void read(NBTTagCompound tag) {
    settings = IntercomSettings.read(tag);
    owner = tag.hasUniqueId("ow") ? tag.getUniqueId("ow") : null;
    ownerName = tag.getString("on");
    revision = tag.getInteger("rv");
    savedAt = tag.hasKey("at") ? BlockPos.fromLong(tag.getLong("at")) : null;
    clearLinks();
    int[] flat = tag.getIntArray("ln");
    for (int i = 0; i + 3 < flat.length && links.size() < MAX_LINKS; i += 4) {
      link(new BlockPos(flat[i], flat[i + 1], flat[i + 2]), flat[i + 3]);
    }
    int[] sent = tag.getIntArray("zc");
    if (sent.length == counts.length) {
      System.arraycopy(sent, 0, counts, 0, counts.length);
    }
  }
}
