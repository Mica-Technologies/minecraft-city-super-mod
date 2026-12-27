package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.codeutils.AbstractItem;
import com.micatechnologies.minecraft.csm.codeutils.CsmLinkerSelection;
import java.util.List;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/**
 * HVAC linking tool. All linking flows through the thermostat as the central controller:
 * <ul>
 *   <li><b>Click thermostat</b> — Select it as the linking source</li>
 *   <li><b>Then click heater/cooler</b> — Links the unit to the thermostat for auto control</li>
 *   <li><b>Then click vent relay</b> — Links the vent to the thermostat for distribution; an
 *   exhaust grille is a vent and links the same way</li>
 *   <li><b>Then click exhaust fan</b> — Links the fan to a primary thermostat; it draws air out
 *   through the system's exhaust grilles (#314). Any cell of a lab exhaust fan will do</li>
 *   <li><b>Click zone thermostat</b> — If primary selected and zone not yet linked, links zone to primary. If already linked (or no primary selected), selects zone as vent-linking source.</li>
 *   <li><b>Sneak+click</b> thermostat, zone, or vent — Clear all links</li>
 * </ul>
 *
 * <p>Each player has a selection of their own. A device belongs to one thermostat: linking it to
 * another moves it.</p>
 *
 * @author Mica Technologies
 * @since 2026.4
 */
public class ItemHvacLinker extends AbstractItem {

  /** Farthest a new unit, fan or zone link reaches, in blocks. Vents have a shorter limit. */
  private static final int MAX_LINK_DISTANCE = 512;

  /** The thermostat each player is linking to. */
  private final CsmLinkerSelection selection = new CsmLinkerSelection();

  public ItemHvacLinker() {
    super(0, 1);
  }

  @Override
  public EnumActionResult onItemUse(EntityPlayer player,
      World worldIn,
      BlockPos pos,
      EnumHand hand,
      EnumFacing facing,
      float hitX,
      float hitY,
      float hitZ) {
    if (!player.canPlayerEdit(pos, facing, player.getHeldItem(hand))) {
      return EnumActionResult.FAIL;
    }
    TileEntity te = worldIn.getTileEntity(pos);
    if (te == null && worldIn.getBlockState(pos).getBlock() instanceof BlockHvacExhaustFanPart) {
      // a lab exhaust fan's other cells: the fan is its master's
      BlockPos master = BlockHvacLabExhaustFan.findMaster(worldIn, pos);
      if (master != null) {
        pos = master;
        te = worldIn.getTileEntity(master);
      }
    } else if (te == null
        && worldIn.getBlockState(pos).getBlock() instanceof BlockHvacPackagedRtuPart) {
      // a large rooftop unit's other cells: the unit is its master's
      BlockPos master = BlockHvacPackagedRtu.findMaster(worldIn, pos);
      if (master != null) {
        pos = master;
        te = worldIn.getTileEntity(master);
      }
    }

    if (worldIn.isRemote) {
      // The server does the linking and says what it did.
      return isLinkable(te) ? EnumActionResult.SUCCESS : EnumActionResult.FAIL;
    }

    // === Sneak+click: clear links ===
    if (player.isSneaking()) {
      if (te instanceof TileEntityHvacVentRelay) {
        TileEntityHvacVentRelay vent = (TileEntityHvacVentRelay) te;
        TileEntityHvacThermostatBase owner = HvacLinks.thermostatAt(worldIn, vent.getOwnerPos());
        if (owner == null || !owner.unlinkVent(pos)) {
          vent.clearLink();
        }
        say(player, "\u00A7aVent relay link cleared");
        return EnumActionResult.SUCCESS;
      }
      if (te instanceof TileEntityHvacZoneThermostat) {
        TileEntityHvacZoneThermostat zone = (TileEntityHvacZoneThermostat) te;
        int ventCount = zone.getLinkedVentCount();
        for (BlockPos ventPos : new java.util.ArrayList<>(zone.getLinkedVents())) {
          zone.unlinkVent(ventPos);
        }
        // Unlink from primary
        BlockPos primaryPos = zone.getLinkedPrimaryPos();
        if (primaryPos != null) {
          TileEntityHvacThermostatBase primary = HvacLinks.thermostatAt(worldIn, primaryPos);
          if (primary instanceof TileEntityHvacThermostat) {
            ((TileEntityHvacThermostat) primary).unlinkZone(pos);
          }
          zone.setLinkedPrimaryPos(null);
        }
        say(player, "\u00A7aCleared " + ventCount + " vent(s) and unlinked from primary");
        return EnumActionResult.SUCCESS;
      }
      if (te instanceof TileEntityHvacThermostat) {
        TileEntityHvacThermostat thermostat = (TileEntityHvacThermostat) te;
        int unitCount = thermostat.getLinkedUnitCount();
        int ventCount = thermostat.getLinkedVentCount();
        int zoneCount = thermostat.getLinkedZoneCount();
        int fanCount = thermostat.getLinkedExhaustFanCount();
        for (BlockPos fanPos : new java.util.ArrayList<>(thermostat.getLinkedExhaustFans())) {
          thermostat.unlinkExhaustFan(fanPos);
        }
        for (BlockPos unitPos : new java.util.ArrayList<>(thermostat.getLinkedUnits())) {
          thermostat.unlinkUnit(unitPos);
        }
        for (BlockPos ventPos : new java.util.ArrayList<>(thermostat.getLinkedVents())) {
          thermostat.unlinkVent(ventPos);
        }
        for (BlockPos zonePos : new java.util.ArrayList<>(thermostat.getLinkedZones())) {
          thermostat.unlinkZone(zonePos);
        }
        say(player, "\u00A7aCleared " + unitCount + " unit(s), " + ventCount + " vent(s), "
            + fanCount + " exhaust fan(s) and " + zoneCount + " zone(s)");
        return EnumActionResult.SUCCESS;
      }
    }

    // === Click primary thermostat: select as linking source ===
    if (te instanceof TileEntityHvacThermostat) {
      selection.select(player, pos);
      TileEntityHvacThermostat t = (TileEntityHvacThermostat) te;
      say(player, "\u00A7bSelected thermostat (" + t.getLinkedUnitCount() + " units, "
          + t.getLinkedVentCount() + " vents, " + t.getLinkedZoneCount()
          + " zones). Click a heater/cooler, vent relay, or zone thermostat.");
      return EnumActionResult.SUCCESS;
    }

    BlockPos selected = selection.get(player);
    TileEntityHvacThermostatBase thermostat = HvacLinks.thermostatAt(worldIn, selected);

    // === Click zone thermostat ===
    if (te instanceof TileEntityHvacZoneThermostat) {
      TileEntityHvacZoneThermostat zone = (TileEntityHvacZoneThermostat) te;

      // If we have a primary thermostat selected, try to link the zone to it
      if (thermostat instanceof TileEntityHvacThermostat) {
        TileEntityHvacThermostat primary = (TileEntityHvacThermostat) thermostat;
        if (!primary.getLinkedZones().contains(pos) && tooFar(player, selected, pos)) {
          return EnumActionResult.FAIL;
        }
        if (primary.linkZone(pos)) {
          say(player, "\u00A7aLinked zone to primary thermostat ("
              + primary.getLinkedZoneCount() + " total zones). "
              + "Click zone again to link vents to it.");
          return EnumActionResult.SUCCESS;
        }
        // Already linked to this primary: select the zone as the vent-linking source.
      }

      // Select the zone thermostat as the linking source (for vent linking)
      selection.select(player, pos);
      say(player, "\u00A7bSelected zone thermostat (" + zone.getLinkedVentCount()
          + " vents). Click vent relays to link them to this zone.");
      return EnumActionResult.SUCCESS;
    }

    // === Clicked something else ===
    if (!isLinkable(te)) {
      say(player, selected != null
          ? "\u00A7eClick a heater/cooler, vent relay, or zone thermostat to link."
          : "\u00A7eClick a thermostat to start linking.");
      return EnumActionResult.FAIL;
    }

    // === A unit, fan or vent: link to the selected thermostat ===
    if (selected == null) {
      say(player, "\u00A7eClick a thermostat first to start linking.");
      return EnumActionResult.FAIL;
    }
    if (!worldIn.isBlockLoaded(selected)) {
      say(player, "\u00A7cThe selected thermostat is too far away to link to. Click a nearer one.");
      return EnumActionResult.FAIL;
    }
    if (thermostat == null) {
      selection.clear(player);
      say(player, "\u00A7cThermostat no longer exists. Click a thermostat first.");
      return EnumActionResult.FAIL;
    }

    // === Click vent relay: link to thermostat (primary or zone) ===
    if (te instanceof TileEntityHvacVentRelay) {
      int maxDist = thermostat.getMaxVentLinkDistance();
      if (thermostat.linkVent(pos, maxDist)) {
        say(player, "\u00A7aLinked vent to "
            + (thermostat instanceof TileEntityHvacZoneThermostat ? "zone thermostat ("
            : "thermostat (") + thermostat.getLinkedVentCount() + " total vents)");
      } else {
        say(player, "\u00A7cVent too far or already linked (max " + maxDist + " blocks)");
      }
      return EnumActionResult.SUCCESS;
    }

    if (!(thermostat instanceof TileEntityHvacThermostat)) {
      say(player, te instanceof TileEntityHvacExhaustFan
          ? "\u00A7cExhaust fans link to a primary thermostat, not a zone."
          : "\u00A7cZone thermostats cannot link directly to units. Select a primary thermostat.");
      return EnumActionResult.FAIL;
    }
    TileEntityHvacThermostat primary = (TileEntityHvacThermostat) thermostat;
    if (!primary.lists(pos) && tooFar(player, selected, pos)) {
      return EnumActionResult.FAIL;
    }

    // === Click exhaust fan: link to primary thermostat (#314) ===
    if (te instanceof TileEntityHvacExhaustFan) {
      say(player, primary.linkExhaustFan(pos)
          ? "\u00A7aLinked exhaust fan to thermostat (" + primary.getLinkedExhaustFanCount()
              + " total). It draws air out through the system's exhaust grilles."
          : "\u00A7cExhaust fan already linked to this thermostat");
      return EnumActionResult.SUCCESS;
    }

    // === Click heater/cooler: link to primary thermostat ===
    say(player, primary.linkUnit(pos)
        ? "\u00A7aLinked unit to thermostat (" + primary.getLinkedUnitCount() + " total units)"
        : "\u00A7cUnit already linked to this thermostat");
    return EnumActionResult.SUCCESS;
  }

  /** Whether the tool does anything with this block. */
  private static boolean isLinkable(TileEntity te) {
    return te instanceof TileEntityHvacThermostatBase || te instanceof IHvacLinkedDevice;
  }

  /** Whether a new link would be too long, telling the player if so. */
  private static boolean tooFar(EntityPlayer player, BlockPos thermostat, BlockPos device) {
    if (thermostat.distanceSq(device) <= (double) MAX_LINK_DISTANCE * MAX_LINK_DISTANCE) {
      return false;
    }
    say(player, "\u00A7cToo far from the selected thermostat (max " + MAX_LINK_DISTANCE
        + " blocks)");
    return true;
  }

  private static void say(EntityPlayer player, String text) {
    player.sendMessage(new TextComponentString(text));
  }

  @Override
  public void addInformation(ItemStack itemstack, World world, List<String> list,
      ITooltipFlag flag) {
    super.addInformation(itemstack, world, list, flag);
    list.add("Link HVAC components to a thermostat");
    list.add("\u00A77Click thermostat \u2192 heater/cooler (auto control)");
    list.add("\u00A77Click thermostat \u2192 vent relay (primary zone vents)");
    list.add("\u00A77Click thermostat \u2192 exhaust grille / exhaust fan");
    list.add("\u00A77Click thermostat \u2192 zone thermostat \u2192 zone thermostat \u2192 vent relay");
    list.add("\u00A77  (links zone, then selects it for vent linking)");
    list.add("\u00A77Sneak+click to clear links");
  }

  @Override
  public String getItemRegistryName() {
    return "hvaclinker";
  }
}
