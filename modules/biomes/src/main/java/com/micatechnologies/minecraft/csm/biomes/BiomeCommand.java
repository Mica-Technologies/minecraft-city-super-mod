package com.micatechnologies.minecraft.csm.biomes;

import com.micatechnologies.minecraft.csm.CommandCsm;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * {@code /csm biome}: paint biomes onto the world, undo the last paint, and look biomes up.
 *
 * <pre>
 * /csm biome set &lt;biome&gt; here                       the chunk you stand in
 * /csm biome set &lt;biome&gt; radius &lt;blocks&gt;             a square around you
 * /csm biome set &lt;biome&gt; &lt;x1&gt; &lt;z1&gt; &lt;x2&gt; &lt;z2&gt;          a box of columns (inclusive)
 *     ... [replace &lt;biome|#type&gt;] [clearsnow]
 * /csm biome undo                                   your last paint (stops it if still running)
 * /csm biome info                                   the biome you stand in
 * /csm biome list [climate]                         the CSM city biomes
 * </pre>
 *
 * <p>A biome is named by its registry name ({@code csm:tropical_city_downtown}); the
 * {@code csm:} may be left off, and any mod's biome works ({@code minecraft:plains}).
 * {@code clearsnow} also clears natural snow from every painted column, for a district that was
 * snowy and is now warm: the snow layers on top, and solid snow blocks the weather piled up. Snow
 * someone built with (touching a road, wall, roof or any non-terrain block, or in a long straight
 * line) stays; see {@link SnowClearer}.</p>
 *
 * @since 2026.12
 */
final class BiomeCommand implements CommandCsm.Subcommand {

  @Override
  public String usage() {
    return "<set <biome> <here|radius <blocks>|<x1> <z1> <x2> <z2>> [replace <biome|#type>]"
        + " [clearsnow]"
        + "|undo|info|list [climate]>";
  }

  @Override
  public void execute(MinecraftServer server, ICommandSender sender, String[] args)
      throws CommandException {
    if (args.length == 0) {
      throw new WrongUsageException("/csm biome " + usage());
    }
    switch (args[0].toLowerCase(Locale.ROOT)) {
      case "set":
        set(server, sender, Arrays.copyOfRange(args, 1, args.length));
        break;
      case "undo":
        undo(server, sender);
        break;
      case "info":
        info(sender);
        break;
      case "list":
        list(sender, args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : null);
        break;
      default:
        throw new WrongUsageException("/csm biome " + usage());
    }
  }

  private static void set(MinecraftServer server, ICommandSender sender, String[] args)
      throws CommandException {
    if (args.length < 2) {
      throw new WrongUsageException("/csm biome set <biome> <here|radius <blocks>|x1 z1 x2 z2>"
          + " [replace <biome|#type>] [clearsnow]");
    }
    Biome biome = biome(args[0]);
    World senderWorld = sender.getEntityWorld();
    if (!(senderWorld instanceof WorldServer)) {
      throw new CommandException("No world to paint in.");
    }
    WorldServer world = (WorldServer) senderWorld;
    BlockPos at = sender.getPosition();
    int minX;
    int minZ;
    int maxX;
    int maxZ;
    int next;
    String area = args[1].toLowerCase(Locale.ROOT);
    if (area.equals("here")) {
      minX = at.getX() & ~15;
      minZ = at.getZ() & ~15;
      maxX = minX + 15;
      maxZ = minZ + 15;
      next = 2;
    } else if (area.equals("radius")) {
      if (args.length < 3) {
        throw new WrongUsageException("/csm biome set <biome> radius <blocks>");
      }
      int r = CommandBase.parseInt(args[2], 0, BiomePainter.MAX_RADIUS);
      minX = at.getX() - r;
      maxX = at.getX() + r;
      minZ = at.getZ() - r;
      maxZ = at.getZ() + r;
      next = 3;
    } else {
      if (args.length < 5) {
        throw new WrongUsageException("/csm biome set <biome> <x1> <z1> <x2> <z2>");
      }
      int x1 = (int) Math.floor(CommandBase.parseCoordinate(at.getX(), args[1], false).getResult());
      int z1 = (int) Math.floor(CommandBase.parseCoordinate(at.getZ(), args[2], false).getResult());
      int x2 = (int) Math.floor(CommandBase.parseCoordinate(at.getX(), args[3], false).getResult());
      int z2 = (int) Math.floor(CommandBase.parseCoordinate(at.getZ(), args[4], false).getResult());
      minX = Math.min(x1, x2);
      maxX = Math.max(x1, x2);
      minZ = Math.min(z1, z2);
      maxZ = Math.max(z1, z2);
      next = 5;
    }
    Predicate<Biome> replace = null;
    String replaceName = null;
    boolean clearSnow = false;
    for (int i = next; i < args.length; i++) {
      String a = args[i].toLowerCase(Locale.ROOT);
      if (a.equals("replace") && i + 1 < args.length) {
        String what = args[++i];
        if (what.startsWith("#")) {
          BiomeDictionary.Type type = dictionaryType(what.substring(1));
          replace = b -> BiomeDictionary.hasType(b, type);
          replaceName = "a " + type.getName() + " biome";
        } else {
          Biome only = biome(what);
          replace = b -> b == only;
          replaceName = BiomePainter.nameOf(only);
        }
      } else if (a.equals("clearsnow")) {
        clearSnow = true;
      } else {
        throw new WrongUsageException("Unknown option \"" + args[i] + "\"; expected replace"
            + " <biome|#type> or clearsnow.");
      }
    }
    long columns = (long) (maxX - minX + 1) * (maxZ - minZ + 1);
    if (columns > BiomePainter.MAX_COLUMNS) {
      throw new CommandException(String.format("That is %,d columns; paint at most %,d at a time.",
          columns, BiomePainter.MAX_COLUMNS));
    }
    if (Biome.getIdForBiome(biome) > 254 && !BiomeAccess.extendedIds()) {
      throw new CommandException("That biome's id is above 254 and RoughlyEnoughIDs is not"
          + " installed, so chunks cannot store it.");
    }
    BiomePainter.submit(new BiomePainter.Job(world, sender, owner(sender), minX, minZ, maxX, maxZ,
        biome, replace, clearSnow, null));
    BiomePainter.message(sender, TextFormatting.GRAY, String.format(
        "Painting %s over x %d..%d, z %d..%d (%,d columns)%s...", BiomePainter.nameOf(biome), minX,
        maxX, minZ, maxZ, columns,
        replace == null ? "" : ", only where it is " + replaceName));
  }

  private static void undo(MinecraftServer server, ICommandSender sender)
      throws CommandException {
    // A paint still running is the last one: stop it and take back what it did, rather than undo
    // the paint before it.
    BiomePainter.Job running = BiomePainter.cancelPaint(owner(sender));
    if (running != null) {
      String name = BiomePainter.nameOf(running.biome);
      if (running.undo.isEmpty()) {
        BiomePainter.message(sender, TextFormatting.GREEN,
            String.format("Stopped the %s paint before it changed any biome.", name));
        return;
      }
      BiomePainter.submit(new BiomePainter.Job(running.world, sender, owner(sender), 0, 0, 0, 0,
          null, null, false, BiomePainter.UndoRecord.of(running)));
      BiomePainter.message(sender, TextFormatting.GRAY, String.format(
          "Stopped the %s paint; undoing the %d chunks it had changed%s...", name,
          running.undo.size(), running.undoOverflow ? " (the rest are too many to undo)" : ""));
      return;
    }
    BiomePainter.UndoRecord record = BiomePainter.takeUndo(owner(sender));
    if (record == null) {
      throw new CommandException("Nothing to undo: no finished paint of yours is remembered"
          + " (paints are forgotten when the server stops).");
    }
    WorldServer world = server.getWorld(record.dimension);
    BiomePainter.submit(new BiomePainter.Job(world, sender, owner(sender), 0, 0, 0, 0, null,
        null, false, record));
    BiomePainter.message(sender, TextFormatting.GRAY, String.format(
        "Undoing the %s paint (%d chunks)...", record.description, record.ids.size()));
  }

  private static void info(ICommandSender sender) {
    BlockPos at = sender.getPosition();
    Biome b = sender.getEntityWorld().getBiome(at);
    ResourceLocation name = b.getRegistryName();
    String text = String.format("Biome here: %s (%s, id %d), temperature %.2f, rainfall %.2f",
        BiomePainter.nameOf(b), name, Biome.getIdForBiome(b), b.getDefaultTemperature(),
        b.getRainfall());
    if (b instanceof CityBiome) {
      CityBiomeSpec spec = ((CityBiome) b).getSpec();
      text += String.format("; climate %s, location %s", spec.climate, spec.location);
    }
    BiomePainter.message(sender, TextFormatting.AQUA, text);
  }

  private static void list(ICommandSender sender, String climate) throws CommandException {
    List<String> names = new ArrayList<>();
    for (Biome b : CsmBiomes.getCityBiomes()) {
      CityBiomeSpec spec = ((CityBiome) b).getSpec();
      if (climate == null || spec.climate.equals(climate)) {
        names.add(spec.path);
      }
    }
    if (names.isEmpty()) {
      throw new CommandException("No city biomes" + (climate == null ? "" : " for climate \""
          + climate + "\"; climates: " + String.join(", ", CsmBiomes.getEnabledClimates())) + ".");
    }
    BiomePainter.message(sender, TextFormatting.AQUA, names.size() + " city biomes: "
        + String.join(", ", names));
  }

  private static Biome biome(String arg) throws CommandException {
    String id = arg.contains(":") ? arg : "csm:" + arg;
    Biome b = ForgeRegistries.BIOMES.getValue(new ResourceLocation(id.toLowerCase(Locale.ROOT)));
    if (b == null) {
      throw new CommandException("No biome called \"" + arg + "\". Try /csm biome list.");
    }
    return b;
  }

  /**
   * A Forge biome dictionary type by name, case ignored: Forge's own (SNOWY, PLAINS, ...) or CSM's
   * (CSMCITY, CSMCITY_DOWNTOWN, CSMCLIMATE_WINTER, ...). Only types some biome already carries
   * count, so a typo is an error rather than a new, empty type.
   */
  private static BiomeDictionary.Type dictionaryType(String name) throws CommandException {
    for (Biome b : ForgeRegistries.BIOMES.getValuesCollection()) {
      for (BiomeDictionary.Type t : BiomeDictionary.getTypes(b)) {
        if (t.getName().equalsIgnoreCase(name)) {
          return t;
        }
      }
    }
    throw new CommandException("No biome has the type \"" + name + "\". CSM's are CSMCITY,"
        + " CSMCITY_<location> and CSMCLIMATE_<climate>; Forge's include SNOWY, PLAINS, OCEAN.");
  }

  private static UUID owner(ICommandSender sender) {
    Entity e = sender.getCommandSenderEntity();
    return e == null ? BiomePainter.CONSOLE : e.getUniqueID();
  }

  @Override
  public List<String> tabComplete(MinecraftServer server, ICommandSender sender, String[] args) {
    if (args.length == 1) {
      return CommandBase.getListOfStringsMatchingLastWord(args, "set", "undo", "info", "list");
    }
    String sub = args[0].toLowerCase(Locale.ROOT);
    if (sub.equals("list") && args.length == 2) {
      return CommandBase.getListOfStringsMatchingLastWord(args, CsmBiomes.getEnabledClimates());
    }
    if (!sub.equals("set")) {
      return Collections.emptyList();
    }
    if (args.length == 2 || (args.length >= 4 && args[args.length - 2].equalsIgnoreCase("replace"))) {
      List<String> paths = new ArrayList<>();
      for (Biome b : CsmBiomes.getCityBiomes()) {
        paths.add(((CityBiome) b).getSpec().path);
      }
      return CommandBase.getListOfStringsMatchingLastWord(args, paths);
    }
    if (args.length == 3) {
      return CommandBase.getListOfStringsMatchingLastWord(args, "here", "radius", "~");
    }
    return CommandBase.getListOfStringsMatchingLastWord(args, "replace", "clearsnow");
  }
}
