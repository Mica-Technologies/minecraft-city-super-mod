package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/**
 * A US push button's street name, sent from its editor ({@link PushButtonStreetNameGui}) to the
 * server. The server cleans it again ({@link TileEntityTrafficSignalAPS#cleanStreetName}); what
 * arrives here is only trusted to be short.
 *
 * @since 2026.12
 */
public class PushButtonStreetNamePacket implements IMessage {

  /**
   * The most bytes the name may take on the wire: the cleaned name's characters at three UTF-8
   * bytes each, with room to spare for what cleaning would remove.
   */
  static final int MAX_WIRE_BYTES = 256;

  private BlockPos pos;
  private String name;

  public PushButtonStreetNamePacket() {
  }

  public PushButtonStreetNamePacket(BlockPos pos, String name) {
    this.pos = pos;
    this.name = name == null ? "" : name;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    this.pos = BlockPos.fromLong(buf.readLong());
    this.name = CsmPacketUtils.readBoundedString(buf, MAX_WIRE_BYTES);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(this.pos.toLong());
    byte[] bytes = TileEntityTrafficSignalAPS.cleanStreetName(this.name)
        .getBytes(StandardCharsets.UTF_8);
    buf.writeInt(bytes.length);
    buf.writeBytes(bytes);
  }

  public BlockPos getPos() {
    return pos;
  }

  public String getName() {
    return name;
  }
}
