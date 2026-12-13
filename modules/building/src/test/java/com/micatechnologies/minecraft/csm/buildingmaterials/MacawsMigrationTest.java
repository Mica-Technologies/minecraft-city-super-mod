package com.micatechnologies.minecraft.csm.buildingmaterials;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.Test;

/**
 * The Macaw's Doors and Windows migration: every old block and item has a CSM target that exists,
 * door and window metadata read right, and a chunk is converted in both of the layouts it can be
 * saved in.
 */
class MacawsMigrationTest {

  /** Every block Macaw's Doors registers (from its jar), each with an item of the same name. */
  private static final String[] DOOR_BLOCKS = {
      "acacia_bark_glass_door", "acacia_barn_door", "acacia_barn_glass_door", "acacia_beach_door",
      "acacia_classic_door", "acacia_cottage_door", "acacia_four_panel_door", "acacia_glass_door",
      "acacia_japanese2_door", "acacia_japanese_door", "acacia_modern_door", "acacia_paper_door",
      "acacia_stable_door", "acacia_stable_head_door", "acacia_western_door",
      "birch_bark_glass_door", "birch_barn_door", "birch_barn_glass_door", "birch_beach_door",
      "birch_classic_door", "birch_cottage_door", "birch_four_panel_door", "birch_glass_door",
      "birch_japanese2_door", "birch_japanese_door", "birch_modern_door", "birch_stable_door",
      "birch_stable_head_door", "birch_tropical_door", "birch_western_door",
      "dark_oak_bark_glass_door", "dark_oak_barn_door", "dark_oak_barn_glass_door",
      "dark_oak_beach_door", "dark_oak_classic_door", "dark_oak_cottage_door",
      "dark_oak_glass_door", "dark_oak_japanese2_door", "dark_oak_japanese_door",
      "dark_oak_modern_door", "dark_oak_paper_door", "dark_oak_stable_door",
      "dark_oak_stable_head_door", "dark_oak_tropical_door", "dark_oak_western_door", "jail_door",
      "jungle_bark_glass_door", "jungle_barn_door", "jungle_barn_glass_door",
      "jungle_classic_door", "jungle_cottage_door", "jungle_four_panel_door", "jungle_glass_door",
      "jungle_japanese2_door", "jungle_japanese_door", "jungle_modern_door", "jungle_paper_door",
      "jungle_stable_door", "jungle_stable_head_door", "jungle_tropical_door",
      "jungle_western_door", "metal_door", "metal_hospital_door", "metal_reinforced_door",
      "metal_warning_door", "metal_windowed_door", "oak_bark_glass_door", "oak_barn_door",
      "oak_barn_glass_door", "oak_beach_door", "oak_cottage_door", "oak_four_panel_door",
      "oak_glass_door", "oak_japanese2_door", "oak_japanese_door", "oak_modern_door",
      "oak_paper_door", "oak_stable_door", "oak_stable_head_door", "oak_tropical_door",
      "oak_western_door", "spruce_bark_glass_door", "spruce_barn_door", "spruce_barn_glass_door",
      "spruce_beach_door", "spruce_classic_door", "spruce_four_panel_door", "spruce_glass_door",
      "spruce_japanese2_door", "spruce_japanese_door", "spruce_modern_door", "spruce_paper_door",
      "spruce_stable_door", "spruce_stable_head_door", "spruce_tropical_door",
      "spruce_western_door"};

  /** Every block Macaw's Windows registers, each with an item of the same name. */
  private static final String[] WINDOW_BLOCKS = {
      "acacia_plank_window", "acacia_plank_window2", "acacia_plank_window2_2tall",
      "acacia_planks_win_2tall", "acacia_win_2tall", "acacia_window", "acacia_window2",
      "acacia_window2_2tall", "birch_plank_window", "birch_plank_window2",
      "birch_plank_window2_2tall", "birch_planks_win_2tall", "birch_win_2tall", "birch_window",
      "birch_window2", "birch_window2_2tall", "dark_oak_plank_window", "dark_oak_plank_window2",
      "dark_oak_plank_window2_2tall", "dark_oak_planks_win_2tall", "dark_oak_win_2tall",
      "dark_oak_window", "dark_oak_window2", "dark_oak_window2_2tall", "jungle_plank_window",
      "jungle_plank_window2", "jungle_plank_window2_2tall", "jungle_planks_win_2tall",
      "jungle_win_2tall", "jungle_window", "jungle_window2", "jungle_window2_2tall",
      "oak_plank_window", "oak_plank_window2", "oak_plank_window2_2tall", "oak_planks_win_2tall",
      "oak_win_2tall", "oak_window", "oak_window2", "oak_window2_2tall", "spruce_plank_window",
      "spruce_plank_window2", "spruce_plank_window2_2tall", "spruce_planks_win_2tall",
      "spruce_win_2tall", "spruce_window", "spruce_window2", "spruce_window2_2tall"};

  /** The items that are no block's. */
  private static final String[] LOOSE_ITEMS = {
      "mcwdoors:print_oak", "mcwdoors:print_spruce", "mcwdoors:print_birch",
      "mcwdoors:print_jungle", "mcwdoors:print_acacia", "mcwdoors:print_dark_oak",
      "mcwwindows:window_base", "mcwwindows:window_centre_bar_base"};

  private static Set<String> allBlocks() {
    Set<String> out = new HashSet<>();
    for (String n : DOOR_BLOCKS) {
      out.add("mcwdoors:" + n);
    }
    for (String n : WINDOW_BLOCKS) {
      out.add("mcwwindows:" + n);
    }
    return out;
  }

  @Test
  void theTableHasExactlyTheModsBlocks() {
    assertEquals(96, DOOR_BLOCKS.length);
    assertEquals(48, WINDOW_BLOCKS.length);
    assertEquals(allBlocks(), MacawsMigration.blocks().keySet());
  }

  @Test
  void everyBlockMapsToACsmBlockThatShips() {
    for (String name : allBlocks()) {
      MacawsMigration.Target t = MacawsMigration.block(name);
      assertNotNull(t, name);
      String path = "assets/csm/blockstates/" + t.block + ".json";
      assertNotNull(getClass().getClassLoader().getResource(path), name + " -> " + path);
      assertEquals(name.startsWith("mcwdoors:") ? MacawsMigration.Kind.DOOR
          : MacawsMigration.Kind.WINDOW, t.kind, name);
    }
  }

  @Test
  void woodDoorsKeepTheirWoodAndStyle() {
    assertEquals("door_barn_oak", MacawsMigration.block("mcwdoors:oak_barn_door").block);
    assertEquals("door_dutch_spruce", MacawsMigration.block("mcwdoors:spruce_stable_door").block);
    assertEquals("door_stall_birch",
        MacawsMigration.block("mcwdoors:birch_stable_head_door").block);
    assertEquals("door_saloon_dark_oak",
        MacawsMigration.block("mcwdoors:dark_oak_western_door").block);
    assertEquals("door_log_glass_jungle",
        MacawsMigration.block("mcwdoors:jungle_bark_glass_door").block);
    assertEquals("door_shoji_acacia", MacawsMigration.block("mcwdoors:acacia_japanese_door").block);
    assertEquals("door_shoji_full_oak", MacawsMigration.block("mcwdoors:oak_japanese2_door").block);
    assertEquals("door_louvred_oak", MacawsMigration.block("mcwdoors:oak_beach_door").block);
    assertEquals("door_slatted_birch", MacawsMigration.block("mcwdoors:birch_tropical_door").block);
    assertEquals("door_metal_grey", MacawsMigration.block("mcwdoors:metal_door").block);
    assertEquals("door_metal_jail", MacawsMigration.block("mcwdoors:jail_door").block);
  }

  @Test
  void windowsBecomeDividedOrCasementAndTallOnesGrow() {
    MacawsMigration.Target cross = MacawsMigration.block("mcwwindows:dark_oak_window");
    assertEquals("glass_window_darkoak_divided", cross.block);
    assertEquals(WindowLayout.DIVIDED, cross.pattern);
    assertFalse(cross.tall);
    MacawsMigration.Target plain = MacawsMigration.block("mcwwindows:oak_plank_window2");
    assertEquals("glass_window_oak", plain.block);
    assertEquals(WindowLayout.CASEMENT, plain.pattern);
    for (String n : WINDOW_BLOCKS) {
      assertEquals(n.contains("2tall"), MacawsMigration.block("mcwwindows:" + n).tall, n);
    }
  }

  @Test
  void everyItemMapsToAnItem() {
    for (String name : allBlocks()) {
      assertEquals("csm:" + MacawsMigration.block(name).block, MacawsMigration.item(name), name);
    }
    for (String name : LOOSE_ITEMS) {
      String to = MacawsMigration.item(name);
      assertNotNull(to, name);
      assertTrue(to.startsWith("minecraft:"), name);
    }
    assertNull(MacawsMigration.item("mcwdoors:no_such_thing"));
  }

  @Test
  void doorLowerHalfKeepsItsFacingAndOpen() {
    for (EnumFacing f : EnumFacing.HORIZONTALS) {
      for (int open = 0; open < 2; open++) {
        // What vanilla BlockDoor.getMetaFromState stores for a lower half.
        int vanilla = f.rotateY().getHorizontalIndex() | open << 2;
        int csm = MacawsMigration.doorMeta(vanilla);
        assertEquals(f.getHorizontalIndex(), csm & 3, f + " open " + open);
        assertEquals(open == 1, (csm & 4) != 0);
        assertFalse(DoorSwingDirection.isUpper(csm));
      }
    }
  }

  @Test
  void doorUpperHalfKeepsItsHingeAndDropsPowered() {
    for (int hinge = 0; hinge < 2; hinge++) {
      for (int powered = 0; powered < 2; powered++) {
        int csm = MacawsMigration.doorMeta(8 | hinge | powered << 1);
        assertTrue(DoorSwingDirection.isUpper(csm));
        assertEquals(hinge == 1, DoorSwingDirection.hingeRight(csm));
        assertFalse(DoorSwingDirection.closer(csm), "powered must not read as a closer");
        assertFalse(DoorSwingDirection.reversed(csm));
      }
    }
  }

  @Test
  void windowFacesItsOutsideAndKeepsOpen() {
    // Macaw's facing, N0 S1 W2 E3, points at the room; a glazing window faces its outside.
    EnumFacing[] macaws = {EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST};
    for (int i = 0; i < 4; i++) {
      for (int open = 0; open < 2; open++) {
        int meta = i | open << 2;
        int csm = MacawsMigration.windowMeta(meta);
        assertEquals(macaws[i].getOpposite().getHorizontalIndex(), csm & 3, macaws[i].toString());
        assertEquals(0, csm >> 2, "centred in the wall");
        assertEquals(open == 1, MacawsMigration.windowOpen(meta));
      }
    }
  }

  // --- the chunk fixer --------------------------------------------------------------------

  private static final int OLD_DOOR = 300;
  private static final int OLD_WINDOW = 301;
  private static final int NEW_DOOR = 4100;   // past 4095: needs Add and Add2
  private static final int NEW_WINDOW = 700;

  private static Map<Integer, MacawsChunkFixer.Resolved> map() {
    Map<Integer, MacawsChunkFixer.Resolved> m = new HashMap<>();
    m.put(OLD_DOOR, new MacawsChunkFixer.Resolved(
        MacawsMigration.block("mcwdoors:oak_barn_door"), NEW_DOOR, "csm:door_barn_oak"));
    m.put(OLD_WINDOW, new MacawsChunkFixer.Resolved(
        MacawsMigration.block("mcwwindows:oak_win_2tall"), NEW_WINDOW,
        "csm:glass_window_oak_divided"));
    return m;
  }

  private static NBTTagCompound chunk(NBTTagCompound section) {
    NBTTagCompound level = new NBTTagCompound();
    level.setInteger("xPos", 2);
    level.setInteger("zPos", -1);
    NBTTagList sections = new NBTTagList();
    sections.appendTag(section);
    level.setTag("Sections", sections);
    NBTTagCompound root = new NBTTagCompound();
    root.setTag("Level", level);
    return root;
  }

  private static int cell(int x, int y, int z) {
    return y << 8 | z << 4 | x;
  }

  @Test
  void vanillaSectionIsRewrittenWithItsWindowsTileEntity() {
    byte[] blocks = new byte[4096];
    byte[] data = new byte[2048];
    byte[] add = new byte[2048];
    int lower = cell(1, 2, 3);
    int upper = cell(1, 3, 3);
    int window = cell(5, 4, 6);
    for (int[] c : new int[][]{{lower, OLD_DOOR, 3 | 4}, {upper, OLD_DOOR, 8 | 1 | 2},
        {window, OLD_WINDOW, 1 | 4}}) {
      blocks[c[0]] = (byte) (c[1] & 255);
      MacawsChunkFixer.setNibble(add, c[0], c[1] >> 8);
      MacawsChunkFixer.setNibble(data, c[0], c[2]);
    }
    NBTTagCompound section = new NBTTagCompound();
    section.setByte("Y", (byte) 1);
    section.setByteArray("Blocks", blocks);
    section.setByteArray("Data", data);
    section.setByteArray("Add", add);
    NBTTagCompound root = chunk(section);

    MacawsChunkFixer fixer = new MacawsChunkFixer("mcwdoors");
    fixer.set(map(), "minecraft:tileentityglazingwindow");
    fixer.fixTagCompound(root);

    NBTTagCompound s = root.getCompoundTag("Level").getTagList("Sections", 10)
        .getCompoundTagAt(0);
    byte[] b = s.getByteArray("Blocks");
    byte[] a = s.getByteArray("Add");
    byte[] a2 = s.getByteArray("Add2");
    byte[] d = s.getByteArray("Data");
    for (int c : new int[]{lower, upper}) {
      int id = (b[c] & 255) | MacawsChunkFixer.nibble(a, c) << 8
          | MacawsChunkFixer.nibble(a2, c) << 12;
      assertEquals(NEW_DOOR, id);
    }
    assertEquals(MacawsMigration.doorMeta(3 | 4), MacawsChunkFixer.nibble(d, lower));
    assertEquals(MacawsMigration.doorMeta(8 | 1 | 2), MacawsChunkFixer.nibble(d, upper));
    assertEquals(NEW_WINDOW, (b[window] & 255) | MacawsChunkFixer.nibble(a, window) << 8);
    assertEquals(MacawsMigration.windowMeta(1), MacawsChunkFixer.nibble(d, window));
    assertEquals(0, b[cell(0, 0, 0)], "air stays air");

    NBTTagCompound te = root.getCompoundTag("Level").getTagList("TileEntities", 10)
        .getCompoundTagAt(0);
    assertEquals(2 * 16 + 5, te.getInteger("x"));
    assertEquals(16 + 4, te.getInteger("y"));
    assertEquals(-16 + 6, te.getInteger("z"));
    assertEquals(WindowLayout.DIVIDED, te.getByte(TileEntityGlazingWindow.KEY_PATTERN));
    assertEquals(1, te.getByte(TileEntityGlazingWindow.KEY_OPEN));
    assertEquals(1, te.getByte(TileEntityGlazingWindow.KEY_GROW));
    NBTTagCompound tick = root.getCompoundTag("Level").getTagList("TileTicks", 10)
        .getCompoundTagAt(0);
    assertEquals("csm:glass_window_oak_divided", tick.getString("i"));
    assertEquals(te.getInteger("y"), tick.getInteger("y"));
  }

  @Test
  void paletteSectionRewritesItsPaletteAndFindsItsWindows() {
    int[] palette = {0, OLD_DOOR << 4 | 2, OLD_DOOR << 4 | 8, OLD_WINDOW << 4 | 2, 1 << 4};
    byte[] blocks = new byte[4096];
    byte[] data = new byte[2048];
    int window = cell(7, 0, 9);
    int stone = cell(8, 0, 9);
    // a palette index is Blocks << 4 | Data
    MacawsChunkFixer.setNibble(data, window, 3);
    MacawsChunkFixer.setNibble(data, stone, 4);
    NBTTagCompound section = new NBTTagCompound();
    section.setByte("Y", (byte) 0);
    section.setIntArray("Palette", palette);
    section.setByteArray("Blocks", blocks);
    section.setByteArray("Data", data);
    NBTTagCompound root = chunk(section);

    assertTrue(MacawsChunkFixer.fixLevel(root.getCompoundTag("Level"), map(),
        "minecraft:tileentityglazingwindow") > 0);

    int[] fixed = root.getCompoundTag("Level").getTagList("Sections", 10).getCompoundTagAt(0)
        .getIntArray("Palette");
    assertArrayEquals(new int[]{0, NEW_DOOR << 4 | MacawsMigration.doorMeta(2),
        NEW_DOOR << 4 | MacawsMigration.doorMeta(8), NEW_WINDOW << 4 | MacawsMigration.windowMeta(2),
        1 << 4}, fixed);
    NBTTagList tes = root.getCompoundTag("Level").getTagList("TileEntities", 10);
    assertEquals(1, tes.tagCount(), "one window cell, one tile entity");
    assertEquals(2 * 16 + 7, tes.getCompoundTagAt(0).getInteger("x"));
    assertEquals(0, tes.getCompoundTagAt(0).getByte(TileEntityGlazingWindow.KEY_OPEN));
  }

  @Test
  void aChunkReadBeforeTheWorldLoadsResolvesTheFixerFirst() {
    byte[] blocks = new byte[4096];
    byte[] add = new byte[2048];
    int lower = cell(0, 0, 0);
    blocks[lower] = (byte) (OLD_DOOR & 255);
    MacawsChunkFixer.setNibble(add, lower, OLD_DOOR >> 8);
    NBTTagCompound section = new NBTTagCompound();
    section.setByte("Y", (byte) 0);
    section.setByteArray("Blocks", blocks);
    section.setByteArray("Data", new byte[2048]);
    section.setByteArray("Add", add);
    NBTTagCompound root = chunk(section);

    MacawsChunkFixer fixer = new MacawsChunkFixer("mcwdoors");
    int[] asked = {0};
    fixer.setResolver(() -> {
      asked[0]++;
      fixer.set(map(), "minecraft:tileentityglazingwindow");
    });
    fixer.fixTagCompound(root);
    fixer.fixTagCompound(chunk(new NBTTagCompound()));
    assertEquals(1, asked[0], "resolved once, on the first chunk");
    assertEquals(NEW_DOOR & 255, root.getCompoundTag("Level").getTagList("Sections", 10)
        .getCompoundTagAt(0).getByteArray("Blocks")[lower] & 255);

    fixer.clear();   // a new world: asked again
    fixer.fixTagCompound(chunk(new NBTTagCompound()));
    assertEquals(2, asked[0]);
  }

  @Test
  void aChunkWithNoneIsLeftAlone() {
    NBTTagCompound section = new NBTTagCompound();
    section.setByte("Y", (byte) 0);
    section.setByteArray("Blocks", new byte[4096]);
    section.setByteArray("Data", new byte[2048]);
    NBTTagCompound root = chunk(section);
    MacawsChunkFixer fixer = new MacawsChunkFixer("mcwwindows");
    fixer.fixTagCompound(root);   // nothing recorded: returns at once
    fixer.set(map(), "minecraft:tileentityglazingwindow");
    fixer.fixTagCompound(root);
    assertFalse(root.getCompoundTag("Level").hasKey("TileEntities"));
    assertFalse(root.getCompoundTag("Level").getTagList("Sections", 10).getCompoundTagAt(0)
        .hasKey("Add"));
    assertTrue(Arrays.equals(new byte[4096], root.getCompoundTag("Level")
        .getTagList("Sections", 10).getCompoundTagAt(0).getByteArray("Blocks")));
  }
}
