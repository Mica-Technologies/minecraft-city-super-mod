package com.micatechnologies.minecraft.csm.buildingmaterials.plaques;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.ByteBufUtils;

/**
 * An address plaque's whole value, sent from its editor on every change, as the plaque's own NBT
 * ({@link AddressPlaque#write}). The server reads it as it reads a {@code /blockdata}: every
 * string cleaned, every enum by id, every number clamped. The Building module's channel.
 *
 * @since 2026.11
 */
public class AddressPlaquePacket extends CsmBlockPacket {

  /** The most a plaque's NBT may weigh on the wire, bytes: both lines full and every key. */
  private static final int MAX_NBT = 1024;

  private NBTTagCompound plaque;

  public AddressPlaquePacket() {
  }

  public AddressPlaquePacket(BlockPos pos, AddressPlaque plaque) {
    super(pos);
    this.plaque = plaque.write(new NBTTagCompound());
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    if (buf.readableBytes() > MAX_NBT) {
      throw new IllegalArgumentException("address plaque packet too large");
    }
    try {
      plaque = ByteBufUtils.readTag(buf);
    } catch (RuntimeException e) {
      plaque = null;
    }
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    ByteBufUtils.writeTag(buf, plaque);
  }

  /**
   * Applies the edit, if the player can reach the plaque and may change blocks there (not in
   * adventure mode, not inside spawn protection).
   */
  public static class Handler
      extends CsmBlockPacketHandler<AddressPlaquePacket, TileEntityAddressPlaque> {

    public Handler() {
      super(TileEntityAddressPlaque.class);
    }

    @Override
    protected void apply(EntityPlayerMP player, TileEntityAddressPlaque plaque,
        AddressPlaquePacket message) {
      World world = player.world;
      BlockPos target = message.getPos();
      if (message.plaque == null
          || !(world.getBlockState(target).getBlock() instanceof BlockAddressPlaque)) {
        return;
      }
      if (plaque.setPlaque(AddressPlaque.read(message.plaque))) {
        plaque.markDirtySync(world, target, world.getBlockState(target), true);
      }
    }
  }
}
