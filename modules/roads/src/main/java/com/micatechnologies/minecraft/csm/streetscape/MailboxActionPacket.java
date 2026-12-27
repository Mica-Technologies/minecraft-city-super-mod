package com.micatechnologies.minecraft.csm.streetscape;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import net.minecraft.util.math.BlockPos;

/**
 * Something a player did on a mailbox compartment's screen: claim a free compartment, or (the
 * placer or an operator) hand it to a named player or free it. The server decides whether the
 * player may; see {@link MailboxActionPacketHandler}.
 *
 * @version 1.0
 */
public class MailboxActionPacket extends CsmBlockPacket {

  public static final int CLAIM = 0;
  public static final int ASSIGN = 1;
  public static final int FREE = 2;

  /** A Minecraft player name is at most 16 characters. */
  private static final int MAX_NAME = 16;

  private int compartment;
  private int action;
  private String name;

  public MailboxActionPacket() {
  }

  public MailboxActionPacket(BlockPos pos, int compartment, int action, String name) {
    super(pos);
    this.compartment = compartment;
    this.action = action;
    this.name = name == null ? "" : name;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    compartment = buf.readUnsignedByte();
    action = buf.readByte();
    name = CsmPacketUtils.readBoundedString(buf, MAX_NAME * 4);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    buf.writeByte(compartment);
    buf.writeByte(action);
    CsmPacketUtils.writeBytes(buf, name.getBytes(StandardCharsets.UTF_8));
  }

  public int getCompartment() {
    return compartment;
  }

  public int getAction() {
    return action;
  }

  public String getName() {
    return name;
  }
}
