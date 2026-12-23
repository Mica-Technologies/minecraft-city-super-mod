package com.micatechnologies.minecraft.csm.technology.radio;

import com.micatechnologies.minecraft.csm.CommandCsm;
import com.micatechnologies.minecraft.csm.codeutils.CsmRadioRepeaters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * {@code /csm radio}: the handheld radios' tools.
 *
 * <ul>
 *   <li>{@code /csm radio echo [on|off]}: the echo test. What you transmit is played back to
 *   your own radio a second after you let go, and your messages come back to you, so you can
 *   hear your microphone on the air without a second player</li>
 *   <li>{@code /csm radio signal [x y z]}: the repeater heard best there (or where you stand),
 *   how far it is and its signal; from the console too, with a position</li>
 *   <li>{@code /csm radio repeaters}: how many repeaters this dimension has, and the nearest</li>
 * </ul>
 *
 * @since 2026.12
 */
public class RadioCommand implements CommandCsm.Subcommand {

  private static final int NEAREST = 5;

  @Override
  public String usage() {
    return "<echo [on|off] | repeaters | signal [x y z]>";
  }

  @Override
  public void execute(MinecraftServer server, ICommandSender sender, String[] args)
      throws CommandException {
    if (args.length < 1) {
      throw new WrongUsageException("/csm radio " + usage());
    }
    String verb = args[0].toLowerCase(Locale.ROOT);
    if ("echo".equals(verb)) {
      EntityPlayerMP player = CommandBase.getCommandSenderAsPlayer(sender);
      Boolean want = null;
      if (args.length > 1) {
        if (!"on".equalsIgnoreCase(args[1]) && !"off".equalsIgnoreCase(args[1])) {
          throw new WrongUsageException("/csm radio echo [on|off]");
        }
        want = "on".equalsIgnoreCase(args[1]);
      }
      boolean on = RadioServer.setEcho(player, want);
      sender.sendMessage(new TextComponentTranslation(on ? "csm.radio.cmd.echo_on"
          : "csm.radio.cmd.echo_off"));
      return;
    }
    if ("repeaters".equals(verb)) {
      List<CsmRadioRepeaters.Repeater> all =
          new ArrayList<>(CsmRadioRepeaters.list(sender.getEntityWorld()));
      BlockPos here = sender.getPosition();
      all.sort((a, b) -> Double.compare(a.pos.distanceSq(here), b.pos.distanceSq(here)));
      sender.sendMessage(new TextComponentTranslation("csm.radio.cmd.repeaters", all.size()));
      for (int i = 0; i < all.size() && i < NEAREST; i++) {
        CsmRadioRepeaters.Repeater r = all.get(i);
        sender.sendMessage(new TextComponentTranslation("csm.radio.cmd.repeater", r.pos.getX(),
            r.pos.getY(), r.pos.getZ(), r.range,
            (int) Math.sqrt(r.pos.distanceSq(here))));
      }
      return;
    }
    if ("signal".equals(verb)) {
      if (args.length != 1 && args.length != 4) {
        throw new WrongUsageException("/csm radio signal [x y z]");
      }
      double[] at;
      if (args.length == 4) {
        BlockPos pos = CommandBase.parseBlockPos(sender, args, 1, true);
        at = new double[]{pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5};
      } else {
        EntityPlayerMP player = CommandBase.getCommandSenderAsPlayer(sender);
        at = new double[]{player.posX, player.posY + player.getEyeHeight(), player.posZ};
      }
      List<CsmRadioRepeaters.Repeater> all = CsmRadioRepeaters.list(sender.getEntityWorld());
      List<RadioCoverage.Site> sites = RadioServer.sites(sender.getEntityWorld());
      int best = RadioCoverage.best(at, sites);
      if (best < 0) {
        sender.sendMessage(new TextComponentTranslation("csm.radio.cmd.signal_none", all.size()));
        return;
      }
      CsmRadioRepeaters.Repeater r = all.get(best);
      sender.sendMessage(new TextComponentTranslation("csm.radio.cmd.signal",
          (int) Math.ceil(RadioCoverage.siteSignal(at, sites.get(best)) * 100), r.pos.getX(),
          r.pos.getY(), r.pos.getZ(), (int) Math.sqrt(r.pos.distanceSq(at[0], at[1], at[2])),
          r.range));
      return;
    }
    throw new WrongUsageException("/csm radio " + usage());
  }

  @Override
  public List<String> tabComplete(MinecraftServer server, ICommandSender sender, String[] args) {
    if (args.length == 1) {
      return CommandBase.getListOfStringsMatchingLastWord(args,
          Arrays.asList("echo", "repeaters", "signal"));
    }
    if (args.length == 2 && "echo".equalsIgnoreCase(args[0])) {
      return CommandBase.getListOfStringsMatchingLastWord(args, Arrays.asList("on", "off"));
    }
    if (args.length > 1 && args.length <= 4 && "signal".equalsIgnoreCase(args[0])) {
      return CommandBase.getTabCompletionCoordinate(args, 1, sender.getPosition());
    }
    return Collections.emptyList();
  }
}
