package com.micatechnologies.minecraft.csm.codeutils.wayfinding;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.ByteBufUtils;

/**
 * A wayfinding panel's whole sign, sent from its editor as it changes, as the sign's own NBT
 * ({@link WayfindingSign#write}). The server reads it as it reads a {@code /blockdata}: every
 * string cleaned, every enum by id, every number clamped. Core's channel.
 *
 * @since 2026.10
 */
public class WayfindingPanelPacket extends CsmBlockPacket {

  /** The most a sign's NBT may weigh on the wire, bytes: four full lines and every key. */
  private static final long MAX_NBT = 8192;

  private NBTTagCompound sign;

  public WayfindingPanelPacket() {
  }

  /**
   * A sign.
   *
   * @param pos  the cell the editor was opened on
   * @param sign the sign
   */
  public WayfindingPanelPacket(BlockPos pos, WayfindingSign sign) {
    super(pos);
    this.sign = sign.write(new NBTTagCompound());
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    try {
      sign = ByteBufUtils.readTag(buf);
    } catch (RuntimeException e) {
      sign = null;
    }
    if (sign != null && buf.readerIndex() > MAX_NBT + 8) {
      sign = null;
    }
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    ByteBufUtils.writeTag(buf, sign);
  }

  /**
   * Applies the edit, if the player can reach the cell named and may change blocks there
   * ({@link CsmPacketUtils#mayEdit}). The sign is written to every cell of the panel
   * ({@link WayfindingPanels#applyToPanel}).
   */
  public static class Handler
      extends CsmBlockPacketHandler<WayfindingPanelPacket, AbstractTileEntityWayfindingPanel> {

    public Handler() {
      super(AbstractTileEntityWayfindingPanel.class);
    }

    @Override
    protected void apply(EntityPlayerMP player, AbstractTileEntityWayfindingPanel cell,
        WayfindingPanelPacket packet) {
      World world = player.world;
      BlockPos target = packet.getPos();
      if (packet.sign == null
          || !(world.getBlockState(target).getBlock() instanceof AbstractBlockWayfindingPanel)) {
        return;
      }
      WayfindingPanels.applyToPanel(world, target,
          WayfindingSign.read(packet.sign, cell.defaultSign().getScheme()));
    }
  }
}
