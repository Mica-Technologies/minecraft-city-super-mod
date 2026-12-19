package com.micatechnologies.minecraft.csm.signage.flag;

import com.micatechnologies.minecraft.csm.CommandCsm;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * {@code /csm flag}: what a build script, or anyone hanging a hall of flags, uses in place of
 * the editor.
 *
 * <ul>
 *   <li>{@code /csm flag set <x> <y> <z> <preset>}: the flag shows that preset (and drops any
 *   custom design)</li>
 *   <li>{@code /csm flag design <x> <y> <z> <design>}: the flag shows that custom design</li>
 *   <li>{@code /csm flag list [text]}: the presets, or those matching {@code text}</li>
 * </ul>
 *
 * @since 2026.12
 */
public class FlagCommand implements CommandCsm.Subcommand {

  /** The most presets one {@code list} prints. */
  private static final int LIST_LIMIT = 60;

  @Override
  public String usage() {
    return "<set <x> <y> <z> <preset> | design <x> <y> <z> <design> | list [text]>";
  }

  @Override
  public void execute(MinecraftServer server, ICommandSender sender, String[] args)
      throws CommandException {
    if (args.length < 1) {
      throw new WrongUsageException("/csm flag " + usage());
    }
    String verb = args[0].toLowerCase(java.util.Locale.ROOT);
    if ("list".equals(verb)) {
      list(sender, args.length > 1 ? args[1] : "");
      return;
    }
    if (!("set".equals(verb) || "design".equals(verb)) || args.length < 5) {
      throw new WrongUsageException("/csm flag " + usage());
    }
    BlockPos pos = CommandBase.parseBlockPos(sender, args, 1, false);
    TileEntity te = sender.getEntityWorld().isBlockLoaded(pos)
        ? sender.getEntityWorld().getTileEntity(pos) : null;
    if (!(te instanceof TileEntityHangingFlag)) {
      throw new CommandException("csm.flag.cmd.none", pos.getX(), pos.getY(), pos.getZ());
    }
    TileEntityHangingFlag flag = (TileEntityHangingFlag) te;
    if ("set".equals(verb)) {
      FlagCatalogue.Flag preset = FlagCatalogue.get().find(args[4]);
      if (preset == null) {
        throw new CommandException("csm.flag.cmd.unknown", args[4]);
      }
      flag.set(preset.id, "");
      sender.sendMessage(new TextComponentTranslation("csm.flag.cmd.set", pos.getX(),
          pos.getY(), pos.getZ(), preset.name));
    } else {
      String problem = FlagDesign.problem(args[4]);
      if (problem != null) {
        throw new CommandException("csm.flag.custom.bad", problem);
      }
      flag.set(null, args[4]);
      sender.sendMessage(new TextComponentTranslation("csm.flag.cmd.set", pos.getX(),
          pos.getY(), pos.getZ(), flag.getCustom()));
    }
  }

  private static void list(ICommandSender sender, String text) {
    List<FlagCatalogue.Flag> found = FlagCatalogue.get().search(text);
    StringBuilder line = new StringBuilder();
    for (int i = 0; i < found.size() && i < LIST_LIMIT; i++) {
      line.append(i == 0 ? "" : ", ").append(found.get(i).id).append(" (")
          .append(found.get(i).name).append(')');
    }
    if (found.size() > LIST_LIMIT) {
      line.append(", ... ").append(found.size() - LIST_LIMIT).append(" more");
    }
    sender.sendMessage(found.isEmpty() ? new TextComponentTranslation("csm.flag.none")
        : new TextComponentString(line.toString()));
  }

  @Override
  public List<String> tabComplete(MinecraftServer server, ICommandSender sender, String[] args) {
    if (args.length == 1) {
      return CommandBase.getListOfStringsMatchingLastWord(args,
          Arrays.asList("set", "design", "list"));
    }
    if (args.length == 5 && "set".equalsIgnoreCase(args[0])) {
      List<String> ids = new ArrayList<>();
      for (FlagCatalogue.Flag flag : FlagCatalogue.get().all()) {
        ids.add(flag.id);
      }
      return CommandBase.getListOfStringsMatchingLastWord(args, ids);
    }
    return Collections.emptyList();
  }
}
