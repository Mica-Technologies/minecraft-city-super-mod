package com.micatechnologies.minecraft.csm.technology.intercom;

import com.micatechnologies.minecraft.csm.CommandCsm;
import com.micatechnologies.minecraft.csm.technology.TileEntitySpeaker;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.ForgeChunkManager;

/**
 * {@code /csm intercom}: linking a large building's speakers without clicking each one.
 *
 * <ul>
 *   <li>{@code link <intercom> <zone> <corner> <corner>}: every speaker in a box, into a zone</li>
 *   <li>{@code unlink <intercom> <corner> <corner>}: every link in a box</li>
 *   <li>{@code status <intercom>}: its links, and how many are loaded or gone</li>
 * </ul>
 *
 * <p>The intercom need not be loaded. A box's chunks are read one at a time, and those nobody is
 * using are let go again at once.</p>
 *
 * @since 2026.12
 */
public class IntercomCommand implements CommandCsm.Subcommand {

  /** The most chunks one box may cover: 320 by 320 blocks. */
  static final int MAX_CHUNKS = 400;

  @Override
  public String usage() {
    return "<link <x y z> <zone 1-4> <x1 y1 z1> <x2 y2 z2> | unlink <x y z> <x1 y1 z1> "
        + "<x2 y2 z2> | status <x y z>>";
  }

  @Override
  public void execute(MinecraftServer server, ICommandSender sender, String[] args)
      throws CommandException {
    String verb = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
    int want = "link".equals(verb) ? 11 : "unlink".equals(verb) ? 10 : "status".equals(verb) ? 4
        : -1;
    if (args.length != want) {
      throw new WrongUsageException("/csm intercom " + usage());
    }
    World world = sender.getEntityWorld();
    BlockPos at = CommandBase.parseBlockPos(sender, args, 1, false);
    IntercomData data = IntercomNetwork.of(world).get(at);
    if (data == null) {
      throw new CommandException("csm.intercom.cmd.none", at.getX(), at.getY(), at.getZ());
    }
    if (sender instanceof EntityPlayer && !data.mayUse(((EntityPlayer) sender).getUniqueID(),
        sender.canUseCommand(2, ""))) {
      throw new CommandException("csm.intercom.locked", data.getOwnerName());
    }
    if ("status".equals(verb)) {
      status(sender, world, data);
      return;
    }
    int corners = "link".equals(verb) ? 5 : 4;
    BlockPos a = CommandBase.parseBlockPos(sender, args, corners, false);
    BlockPos b = CommandBase.parseBlockPos(sender, args, corners + 3, false);
    BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()),
        Math.min(a.getZ(), b.getZ()));
    BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()),
        Math.max(a.getZ(), b.getZ()));
    if ("unlink".equals(verb)) {
      int n = 0;
      for (BlockPos p : new ArrayList<>(data.getLinks().keySet())) {
        if (inBox(p, min, max) && data.unlink(p)) {
          n++;
        }
      }
      TileEntityIntercom.changed(world, data);
      sender.sendMessage(new TextComponentTranslation("csm.intercom.link.cleared", n));
      return;
    }
    int zone = CommandBase.parseInt(args[4], 1, IntercomSettings.ZONES) - 1;
    link(sender, world, data, zone, min, max);
  }

  private static void link(ICommandSender sender, World world, IntercomData data, int zone,
      BlockPos min, BlockPos max) throws CommandException {
    long chunks = ((max.getX() >> 4) - (min.getX() >> 4) + 1L)
        * ((max.getZ() >> 4) - (min.getZ() >> 4) + 1L);
    if (chunks > MAX_CHUNKS) {
      throw new CommandException("csm.intercom.cmd.too_big", chunks, MAX_CHUNKS);
    }
    int linked = 0;
    int already = 0;
    int elsewhere = 0;
    int far = 0;
    boolean full = false;
    for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
      for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
        for (BlockPos p : speakersIn(world, cx, cz, min, max)) {
          IntercomData other = IntercomNetwork.of(world).ownerOf(p);
          if (other != null && other != data) {
            elsewhere++;
          } else if (data.zoneOf(p) == zone) {
            already++;
          } else if (!data.reaches(p)) {
            far++;
          } else if (data.link(p, zone)) {
            linked++;
          } else {
            full = true;
          }
        }
      }
    }
    if (linked > 0) {
      TileEntityIntercom.changed(world, data);
    }
    sender.sendMessage(new TextComponentTranslation("csm.intercom.cmd.linked", linked, zone + 1,
        already, elsewhere, far));
    if (full) {
      sender.sendMessage(new TextComponentTranslation("csm.intercom.link.full",
          IntercomData.MAX_LINKS));
    }
  }

  /** The speakers of one chunk that are in a box; a chunk never generated has none. */
  private static List<BlockPos> speakersIn(World world, int cx, int cz, BlockPos min,
      BlockPos max) {
    Chunk chunk = world.getChunkProvider().getLoadedChunk(cx, cz);
    boolean mine = false;
    if (chunk == null) {
      if (!world.getChunkProvider().isChunkGeneratedAt(cx, cz)) {
        return Collections.emptyList();
      }
      chunk = world.getChunk(cx, cz);
      mine = true;
    }
    List<BlockPos> out = new ArrayList<>();
    for (Map.Entry<BlockPos, TileEntity> e : chunk.getTileEntityMap().entrySet()) {
      if (e.getValue() instanceof TileEntitySpeaker && inBox(e.getKey(), min, max)) {
        out.add(e.getKey().toImmutable());
      }
    }
    if (mine && world instanceof WorldServer) {
      WorldServer ws = (WorldServer) world;
      if (!ws.getPlayerChunkMap().contains(cx, cz)
          && !ForgeChunkManager.getPersistentChunksFor(ws).containsKey(new ChunkPos(cx, cz))) {
        ws.getChunkProvider().queueUnload(chunk);
      }
    }
    return out;
  }

  private static void status(ICommandSender sender, World world, IntercomData data) {
    int loaded = 0;
    int gone = 0;
    for (BlockPos p : data.getLinks().keySet()) {
      if (world.isBlockLoaded(p)) {
        if (world.getTileEntity(p) instanceof TileEntitySpeaker) {
          loaded++;
        } else {
          gone++;
        }
      }
    }
    int all = data.getLinks().size();
    sender.sendMessage(new TextComponentTranslation("csm.intercom.cmd.status", all,
        IntercomData.MAX_LINKS, loaded, all - loaded - gone, gone));
    for (int i = 0; i < IntercomSettings.ZONES; i++) {
      sender.sendMessage(new TextComponentTranslation("csm.intercom.cmd.zone",
          ItemIntercomLinker.label(data, i), data.countIn(i)));
    }
  }

  private static boolean inBox(BlockPos p, BlockPos min, BlockPos max) {
    return p.getX() >= min.getX() && p.getX() <= max.getX() && p.getY() >= min.getY()
        && p.getY() <= max.getY() && p.getZ() >= min.getZ() && p.getZ() <= max.getZ();
  }

  @Override
  public List<String> tabComplete(MinecraftServer server, ICommandSender sender, String[] args) {
    return args.length == 1 ? CommandBase.getListOfStringsMatchingLastWord(args,
        Arrays.asList("link", "unlink", "status")) : Collections.emptyList();
  }
}
