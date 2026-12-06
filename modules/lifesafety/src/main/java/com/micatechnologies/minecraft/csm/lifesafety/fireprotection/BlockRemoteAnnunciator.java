package com.micatechnologies.minecraft.csm.lifesafety.fireprotection;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.api.firealarm.FireAlarmPanelRegistry;
import com.micatechnologies.minecraft.csm.lifesafety.ItemFireAlarmConfigTool;
import com.micatechnologies.minecraft.csm.lifesafety.ItemFireAlarmLinker;
import com.micatechnologies.minecraft.csm.lifesafety.LifeSafetyGuiProvider;
import com.micatechnologies.minecraft.csm.lifesafety.TileEntityFireAlarmControlPanel;
import com.micatechnologies.minecraft.csm.lifesafety.TileEntityFireAlarmSensor;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A remote annunciator (#403), modelled on a Silent Knight 5860: the keypad by the front door that
 * shows a firefighter what the panel shows and lets them work it without walking to it. A grey
 * keypad box with a 4 x 20 backlit LCD, five LEDs (AC power, alarm, supervisory, trouble,
 * silenced) and the ACK, SILENCE, RESET and DRILL keys beside a number pad.
 *
 * <p>Once a second ({@link #followPanel}) it reads its linked panel into an
 * {@link AnnunciatorStatus} kept on its tile entity and synced to the clients, where
 * {@link TileEntityRemoteAnnunciatorRenderer} lights the LEDs and writes the LCD. Right-click opens
 * {@link RemoteAnnunciatorGui}: the panel's events, and keys that act on the panel exactly as the
 * panel's own do ({@link AnnunciatorKeyPacket}).</p>
 *
 * <p>The registry name, the panel link and the {@code alarm} state are those of the annunciator it
 * replaced, so every one already placed becomes this one. The old {@code trouble} state, which
 * picked one of four baked faces, is gone: the renderer shows trouble now. Its metadata bit is
 * ignored on load.</p>
 *
 * @since 2026.9
 */
public class BlockRemoteAnnunciator extends AbstractBlockPanelFollower {

  public BlockRemoteAnnunciator(String registryName, int[] box) {
    super(registryName, box);
  }

  @Override
  protected IBlockState followPanel(World world, BlockPos pos, IBlockState state) {
    TileEntity te = world.getTileEntity(pos);
    if (!(te instanceof TileEntityFireAlarmSensor)) {
      return state;
    }
    TileEntityFireAlarmSensor sensor = (TileEntityFireAlarmSensor) te;
    sensor.setAnnunciatorStatus(read(world, sensor, state.getValue(ALARM)).toNbt());
    return state;
  }

  /** What the annunciator shows now: its panel read afresh, or as last seen if out of reach. */
  private static AnnunciatorStatus read(World world, TileEntityFireAlarmSensor sensor,
      boolean alarm) {
    BlockPos panelPos = sensor.getLinkedPanelPos(world);
    if (panelPos == null) {
      return AnnunciatorStatus.unlinked(alarm);
    }
    if (!world.isBlockLoaded(panelPos)) {
      // The panel's chunk is not loaded: keep what was last seen, with the alarm the registry of
      // panels in alarm still knows
      NBTTagCompound last = sensor.getAnnunciatorStatus();
      boolean inAlarm = FireAlarmPanelRegistry.isFireAlarmActive(
          world.provider.getDimension(), panelPos);
      AnnunciatorStatus seen = last != null ? AnnunciatorStatus.fromNbt(last) : null;
      if (seen == null || !panelPos.equals(seen.getPanelPos())) {
        return AnnunciatorStatus.unlinked(inAlarm);
      }
      return seen.withAlarm(inAlarm);
    }
    TileEntity panelTe = world.getTileEntity(panelPos);
    if (!(panelTe instanceof TileEntityFireAlarmControlPanel)) {
      return AnnunciatorStatus.noPanel(panelPos);
    }
    return AnnunciatorStatus.fromPanel(world, panelPos, (TileEntityFireAlarmControlPanel) panelTe);
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    Item held = player.getHeldItem(hand).getItem();
    if (held instanceof ItemFireAlarmLinker || held instanceof ItemFireAlarmConfigTool) {
      return false;   // the linker links it
    }
    if (hand != EnumHand.MAIN_HAND) {
      return true;
    }
    if (world.isRemote) {
      player.openGui(Csm.instance, LifeSafetyGuiProvider.REMOTE_ANNUNCIATOR_GUI_ID, world,
          pos.getX(), pos.getY(), pos.getZ());
    } else {
      // Read the panel now, so the screen opens on its current state
      look(world, pos, state);
    }
    return true;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityRemoteAnnunciator.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityremoteannunciator";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityRemoteAnnunciator();
  }
}
