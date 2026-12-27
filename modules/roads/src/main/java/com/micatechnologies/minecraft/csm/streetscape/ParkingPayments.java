package com.micatechnologies.minecraft.csm.streetscape;

import com.micatechnologies.minecraft.csm.codeutils.economy.CsmEmeralds;
import java.util.Locale;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/**
 * Paying a parking meter, and collecting from one, on the server.
 *
 * <p>A meter charges money through SUM's economy when {@link ParkingPaymentSum} says it can, and
 * emeralds otherwise. Either way a payment buys whole blocks of time, never past the meter's
 * maximum, and a meter set to collect keeps what it took for its owner.</p>
 *
 * @version 1.0
 */
public final class ParkingPayments {

  private ParkingPayments() {
  }

  /** Whether the player may change a meter's settings and collect from it: its owner, or an op. */
  public static boolean mayConfigure(EntityPlayer player, TileEntityParkingMeter meter) {
    return isOwnerOrOperator(player, meter.getOwner());
  }

  /** Whether the player owns something, or is an operator. Nobody owns it if there is no owner. */
  static boolean isOwnerOrOperator(EntityPlayer player, @Nullable UUID owner) {
    return player.getUniqueID().equals(owner) || player.canUseCommand(2, "");
  }

  /**
   * Buys up to {@code blocks} blocks of time on {@code space} for {@code player}, telling them
   * the outcome in the action bar.
   */
  public static void pay(EntityPlayer player, World world, BlockPos pos,
      TileEntityParkingMeter meter, int space, int blocks) {
    long now = System.currentTimeMillis();
    if (space < 0 || space >= meter.getSpaces()) {
      tell(player, "There is no space " + (space + 1) + " here.");
      return;
    }
    int wanted = Math.min(blocks, meter.blocksToMax(space, now));
    if (wanted <= 0) {
      tell(player, "Space " + (space + 1) + " is already paid to the maximum.");
      return;
    }
    if (ParkingPaymentSum.isAvailable()) {
      double amount = wanted * meter.getMoneyPerBlock();
      String refused = ParkingPaymentSum.spend(player, amount,
          String.format(Locale.ROOT, "Parking at %d, %d, %d", pos.getX(), pos.getY(),
              pos.getZ()));
      if (refused != null) {
        tell(player, refused);
        return;
      }
      int bought = meter.extend(space, wanted, now);
      if (meter.isCollect()) {
        meter.addTakings(0, amount);
      }
      paid(player, world, pos, meter, space, bought, now, money(amount));
      return;
    }
    int perBlock = meter.getEmeraldsPerBlock();
    int held = CsmEmeralds.count(player);
    int affordable = player.capabilities.isCreativeMode ? wanted : Math.min(wanted,
        held / perBlock);
    if (affordable <= 0) {
      tell(player, "This meter takes " + CsmEmeralds.format(perBlock) + " per "
          + duration(meter.getMinutesPerBlock()) + ".");
      return;
    }
    int bought = meter.extend(space, affordable, now);
    int cost = bought * perBlock;
    if (!player.capabilities.isCreativeMode) {
      CsmEmeralds.take(player, cost);
      // Only what was really paid: a creative player parks for free
      if (meter.isCollect()) {
        meter.addTakings(cost, 0);
      }
    }
    paid(player, world, pos, meter, space, bought, now,
        player.capabilities.isCreativeMode ? null : CsmEmeralds.format(cost));
  }

  /** Records a payment and says so; a {@code cost} of null is a creative player, who parks free. */
  private static void paid(EntityPlayer player, World world, BlockPos pos,
      TileEntityParkingMeter meter, int space, int bought, long now, @Nullable String cost) {
    meter.markDirtySync(world, pos, true);
    BlockParkingMeter.refresh(world, pos);
    tell(player, (cost == null ? "Free in creative: " : "Paid " + cost + " for ") + duration(bought * meter.getMinutesPerBlock())
        + " -- space " + (space + 1) + ": " + remaining(meter, space, now) + " left");
  }

  /** Hands the owner what the meter has collected. */
  public static void collect(EntityPlayer player, World world, BlockPos pos,
      TileEntityParkingMeter meter) {
    if (!mayConfigure(player, meter)) {
      return;
    }
    StringBuilder said = new StringBuilder();
    long emeralds = meter.getStoredEmeralds();
    if (emeralds > 0) {
      // Very large takings are collected over several goes; the rest stays in the meter
      long kept = CsmEmeralds.give(player, emeralds);
      emeralds -= kept;
      meter.clearEmeralds();
      meter.addTakings(kept, 0);
      said.append("Collected ").append(CsmEmeralds.format(emeralds));
    }
    double money = meter.getStoredMoney();
    if (money > 0) {
      if (!ParkingPaymentSum.isAvailable()) {
        said.append(said.length() > 0 ? "; " : "")
            .append(money(money)).append(" waits until the economy is available");
      } else {
        String refused = ParkingPaymentSum.credit(player, money,
            String.format(Locale.ROOT, "Parking takings at %d, %d, %d", pos.getX(),
                pos.getY(), pos.getZ()));
        if (refused == null) {
          meter.clearMoney();
          said.append(said.length() > 0 ? "; " : "").append("Collected ").append(money(money));
        } else {
          said.append(said.length() > 0 ? "; " : "").append(refused);
        }
      }
    }
    meter.markDirtySync(world, pos, true);
    tell(player, said.length() > 0 ? said.toString() : "Nothing to collect.");
  }

  /**
   * Pays the money a meter holds to its owner, for a meter about to be broken.
   *
   * @return whether nothing is left owing: {@code false} if the owner is not online or the economy
   *     would not take the payment, and the money is still in the meter
   */
  static boolean payOwner(World world, BlockPos pos, TileEntityParkingMeter meter) {
    double money = meter.getStoredMoney();
    if (money <= 0 || meter.getOwner() == null) {
      return true;
    }
    EntityPlayer owner = world.getMinecraftServer() == null ? null
        : world.getMinecraftServer().getPlayerList().getPlayerByUUID(meter.getOwner());
    if (owner == null || !ParkingPaymentSum.isAvailable()
        || ParkingPaymentSum.credit(owner, money, String.format(Locale.ROOT,
        "Parking takings at %d, %d, %d", pos.getX(), pos.getY(), pos.getZ())) != null) {
      return false;
    }
    meter.clearMoney();
    tell(owner, "Collected " + money(money) + " from a meter that was removed");
    return true;
  }

  /** Every space's time left, for the status line a click shows. */
  public static String status(TileEntityParkingMeter meter) {
    long now = System.currentTimeMillis();
    StringBuilder out = new StringBuilder();
    int shown = Math.min(meter.getSpaces(), 4);
    for (int i = 0; i < shown; i++) {
      if (i > 0) {
        out.append("  |  ");
      }
      if (meter.getSpaces() > 1) {
        out.append("Space ").append(i + 1).append(": ");
      }
      out.append(meter.isExpired(i, now) ? "EXPIRED" : remaining(meter, i, now) + " left");
    }
    if (meter.getSpaces() > shown) {
      out.append("  |  ...");
    }
    return out.toString();
  }

  public static void tell(EntityPlayer player, String message) {
    player.sendStatusMessage(new TextComponentString(message), true);
  }

  // ----------------------------------------------------------------------------------------
  // Formatting
  // ----------------------------------------------------------------------------------------

  /** "12:34" under an hour, "1:05:00" over it. */
  public static String remaining(TileEntityParkingMeter meter, int space, long now) {
    return clock(meter.remaining(space, now));
  }

  public static String clock(long millis) {
    long seconds = Math.max(0, (millis + 999) / 1000);
    long h = seconds / 3600;
    long m = (seconds % 3600) / 60;
    long s = seconds % 60;
    return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
        : String.format(Locale.ROOT, "%d:%02d", m, s);
  }

  public static String duration(int minutes) {
    if (minutes % 60 == 0) {
      return minutes / 60 + (minutes == 60 ? " hour" : " hours");
    }
    if (minutes > 60) {
      return minutes / 60 + " h " + minutes % 60 + " min";
    }
    return minutes + " min";
  }

  public static String money(double amount) {
    return String.format(Locale.ROOT, "$%.2f", amount);
  }
}
