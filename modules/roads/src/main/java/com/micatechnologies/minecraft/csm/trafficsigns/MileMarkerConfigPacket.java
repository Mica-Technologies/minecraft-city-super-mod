package com.micatechnologies.minecraft.csm.trafficsigns;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.ByteBufUtils;

/**
 * Client-to-server packet for the mile marker's editor: every setting at once. The server clamps
 * each to the plate it lands on ({@link TileEntityMileMarkerSign#configure}).
 *
 * @since 2026.9
 */
public class MileMarkerConfigPacket extends CsmBlockPacket {

  /** Cap on what is read off the wire at all, before the tile entity clamps it properly. */
  private static final int MAX_WIRE_LENGTH = 8;

  private int mile;
  private int tenth;
  private int shieldOrdinal;
  private String route = "";
  private int direction;

  public MileMarkerConfigPacket() {
    // Required by Forge
  }

  public MileMarkerConfigPacket(BlockPos pos, int mile, int tenth, int shieldOrdinal,
      String route, int direction) {
    super(pos);
    this.mile = mile;
    this.tenth = tenth;
    this.shieldOrdinal = shieldOrdinal;
    this.route = route == null ? "" : route;
    this.direction = direction;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    mile = buf.readInt();
    tenth = buf.readInt();
    shieldOrdinal = buf.readInt();
    String read = ByteBufUtils.readUTF8String(buf);
    route = read.length() > MAX_WIRE_LENGTH ? read.substring(0, MAX_WIRE_LENGTH) : read;
    direction = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeInt(mile);
    buf.writeInt(tenth);
    buf.writeInt(shieldOrdinal);
    ByteBufUtils.writeUTF8String(buf, route);
    buf.writeInt(direction);
  }

  public int getMile() {
    return mile;
  }

  public int getTenth() {
    return tenth;
  }

  public int getShieldOrdinal() {
    return shieldOrdinal;
  }

  public String getRoute() {
    return route;
  }

  public int getDirection() {
    return direction;
  }
}
