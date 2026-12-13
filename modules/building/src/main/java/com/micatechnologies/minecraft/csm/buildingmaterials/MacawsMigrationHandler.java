package com.micatechnologies.minecraft.csm.buildingmaterials;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.datafix.FixTypes;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ModFixs;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Brings a world that had Macaw's Doors or Macaw's Windows over to CSM's doors and windows once
 * those mods are removed ({@link MacawsMigration} says what becomes what).
 *
 * <p><b>Why not a plain remap.</b> A block remap gives the old name's numeric id to the new block,
 * which Forge can do only once per block and only for a block that has no id in that world yet: a
 * second old name onto the same block, or one onto a block the world already has (CSM's own metal
 * door), leaves the old id pointing at nothing and every such cell turns to air. So the blocks'
 * missing names are IGNORED instead -- Forge keeps their ids reserved -- and each old name's id is
 * recorded, in the world's own data ({@code data/csm_macaws.dat}) so it outlasts the session it
 * was seen in. A chunk data fixer ({@link MacawsChunkFixer}) then rewrites every old cell, id and
 * metadata, as each chunk is first read. Items are only ever looked up by name, so they are
 * remapped.</p>
 *
 * <p><b>Where the ids come from.</b> Forge keeps every block name a world is missing as a dummy
 * block with its old id (GameData.injectSnapshot), so the old ids are in the block registry from
 * the moment the world's registry data is read, before any chunk. Each fixer resolves itself from
 * there on the first chunk it is handed (and from the names seen missing this start), so a chunk
 * read before the world's load event is converted too; the record in the world's data adds any
 * the registry no longer has.</p>
 *
 * <p><b>When.</b> Each mod's fixer is registered only while that mod is absent: a chunk saved with
 * the mod installed is not stamped, so it is converted whenever the mod goes, even if this version
 * of CSM ran beside it for a while.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public final class MacawsMigrationHandler {

  private static final Logger LOG = LogManager.getLogger("csm_building");
  private static final String DATA_NAME = "csm_macaws";

  /** One fixer per mod, registered with Forge only while its mod is absent. */
  private static final Map<String, MacawsChunkFixer> FIXERS = new HashMap<>();
  /** Old names seen missing since the server started, before the world's data could be read. */
  private static final Map<String, Integer> PENDING = new ConcurrentHashMap<>();

  private MacawsMigrationHandler() {
  }

  /**
   * Registers the missing-name handlers and, for each of the two mods that is not installed, its
   * chunk fixer. The Building module's pre-initialisation.
   *
   * @since 1.0
   */
  public static void register() {
    MinecraftForge.EVENT_BUS.register(MacawsMigrationHandler.class);
    for (String mod : new String[]{MacawsMigration.DOORS_MOD, MacawsMigration.WINDOWS_MOD}) {
      if (Loader.isModLoaded(mod)) {
        continue;
      }
      MacawsChunkFixer fixer = new MacawsChunkFixer(mod);
      fixer.setResolver(MacawsMigrationHandler::resolveFromRegistry);
      ModFixs fixs = FMLCommonHandler.instance().getDataFixer()
          .init("csm_" + mod, MacawsChunkFixer.VERSION);
      fixs.registerFix(FixTypes.CHUNK, fixer);
      FIXERS.put(mod, fixer);
    }
  }

  /**
   * A server is starting: forget the last world's old names. The Building module's
   * {@code FMLServerAboutToStartEvent} and {@code FMLServerStoppedEvent}.
   *
   * @since 1.0
   */
  public static void reset() {
    PENDING.clear();
    for (MacawsChunkFixer f : FIXERS.values()) {
      f.clear();
    }
  }

  /**
   * Sets every fixer from the old names' ids as the block registry holds them now (dummy blocks
   * for a world loaded from disk) and the names seen missing this start. Asked by a fixer on its
   * first chunk.
   */
  static synchronized void resolveFromRegistry() {
    apply(collect());
  }

  /** The old names' ids the registry holds now, and the names seen missing this start. */
  private static Map<String, Integer> collect() {
    Map<String, Integer> ids = new HashMap<>(PENDING);
    for (String name : MacawsMigration.blocks().keySet()) {
      ResourceLocation key = new ResourceLocation(name);
      if (FIXERS.containsKey(key.getNamespace()) && ForgeRegistries.BLOCKS.containsKey(key)) {
        Block dummy = ForgeRegistries.BLOCKS.getValue(key);
        if (dummy != null && key.equals(dummy.getRegistryName())) {
          ids.putIfAbsent(name, Block.getIdFromBlock(dummy));
        }
      }
    }
    return ids;
  }

  /**
   * The world's Macaw's blocks: each is ignored, so its id stays reserved, and its id is kept for
   * the chunk fixer.
   *
   * @since 1.0
   */
  @SubscribeEvent
  public static void onMissingBlocks(RegistryEvent.MissingMappings<Block> event) {
    for (RegistryEvent.MissingMappings.Mapping<Block> m : event.getAllMappings()) {
      if (!MacawsMigration.ours(m.key.getNamespace())
          || MacawsMigration.block(m.key.toString()) == null) {
        continue;
      }
      if (!FIXERS.containsKey(m.key.getNamespace())) {
        continue;   // the mod is installed after all: nothing to convert
      }
      PENDING.put(m.key.toString(), m.id);
      m.ignore();
    }
  }

  /**
   * The world's Macaw's items: renamed to CSM's (or vanilla's) items.
   *
   * @since 1.0
   */
  @SubscribeEvent
  public static void onMissingItems(RegistryEvent.MissingMappings<Item> event) {
    for (RegistryEvent.MissingMappings.Mapping<Item> m : event.getAllMappings()) {
      if (!MacawsMigration.ours(m.key.getNamespace())) {
        continue;
      }
      String to = MacawsMigration.item(m.key.toString());
      Item item = to == null ? null : ForgeRegistries.ITEMS.getValue(new ResourceLocation(to));
      if (item != null) {
        m.remap(item);
      }
    }
  }

  /**
   * The overworld is loaded, before any chunk is: the old names seen this start are added to the
   * world's record, and the fixers are set from the whole record.
   *
   * @since 1.0
   */
  @SubscribeEvent
  public static void onWorldLoad(WorldEvent.Load event) {
    World world = event.getWorld();
    if (world.isRemote || world.provider.getDimension() != 0 || FIXERS.isEmpty()) {
      return;
    }
    MapStorage storage = world.getMapStorage();
    if (storage == null) {
      return;
    }
    Data data = (Data) storage.getOrLoadData(Data.class, DATA_NAME);
    if (data == null) {
      if (PENDING.isEmpty()) {
        resolveFromRegistry();
        return;
      }
      data = new Data(DATA_NAME);
      storage.setData(DATA_NAME, data);
    }
    if (!PENDING.isEmpty()) {
      data.ids.putAll(PENDING);
      data.markDirty();
      LOG.info("Converting {} Macaw's door and window block ids to CSM's as chunks load",
          PENDING.size());
    }
    Map<String, Integer> all = new HashMap<>(data.ids);
    all.putAll(collect());
    apply(all);
  }

  /** Sets each fixer from a record of old names and their ids. */
  private static synchronized void apply(Map<String, Integer> ids) {
    Map<String, Map<Integer, MacawsChunkFixer.Resolved>> byMod = new HashMap<>();
    for (Map.Entry<String, Integer> e : ids.entrySet()) {
      MacawsMigration.Target t = MacawsMigration.block(e.getKey());
      if (t == null) {
        continue;
      }
      ResourceLocation name = new ResourceLocation("csm", t.block);
      Block block = ForgeRegistries.BLOCKS.getValue(name);
      if (block == null || !name.equals(block.getRegistryName())) {
        LOG.warn("No CSM block {} for {}: its cells stay as they are", name, e.getKey());
        continue;
      }
      String mod = new ResourceLocation(e.getKey()).getNamespace();
      byMod.computeIfAbsent(mod, k -> new HashMap<>()).put(e.getValue(),
          new MacawsChunkFixer.Resolved(t, Block.getIdFromBlock(block), name.toString()));
    }
    for (MacawsChunkFixer f : FIXERS.values()) {
      Map<Integer, MacawsChunkFixer.Resolved> m = byMod.get(f.getNamespace());
      f.set(m == null ? Collections.emptyMap() : m, windowTileId());
    }
  }

  private static String windowTileId() {
    ResourceLocation key = TileEntity.getKey(TileEntityGlazingWindow.class);
    return key == null ? "minecraft:tileentityglazingwindow" : key.toString();
  }

  /**
   * The world's record of Macaw's block names and the numeric ids they had in it.
   *
   * @since 1.0
   */
  public static class Data extends WorldSavedData {

    final Map<String, Integer> ids = new HashMap<>();

    public Data(String name) {
      super(name);
    }

    @Override
    public void readFromNBT(@Nonnull NBTTagCompound nbt) {
      ids.clear();
      NBTTagCompound c = nbt.getCompoundTag("ids");
      for (String k : c.getKeySet()) {
        ids.put(k, c.getInteger(k));
      }
    }

    @Override
    @Nonnull
    public NBTTagCompound writeToNBT(@Nonnull NBTTagCompound nbt) {
      NBTTagCompound c = new NBTTagCompound();
      for (Map.Entry<String, Integer> e : ids.entrySet()) {
        c.setInteger(e.getKey(), e.getValue());
      }
      nbt.setTag("ids", c);
      return nbt;
    }
  }
}
