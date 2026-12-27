package com.micatechnologies.minecraft.csm.lifesafety.exitsign;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;

/**
 * Client to server: set the exit sign at {@code pos} to a new setup, sent whole each time the
 * player changes an option in {@link GuiExitSign}. The setup travels as
 * {@link ExitSignConfig#pack}, eighteen bits in one int, so there is nothing to bound on decode.
 *
 * @since 2026.9
 */
public class ExitSignConfigPacket extends CsmBlockPacket {

  private int packedConfig;

  public ExitSignConfigPacket() {
  }

  public ExitSignConfigPacket(BlockPos pos, ExitSignConfig config) {
    super(pos);
    this.packedConfig = config.pack();
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    this.packedConfig = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeInt(packedConfig);
  }

  public int getPackedConfig() {
    return packedConfig;
  }
}
