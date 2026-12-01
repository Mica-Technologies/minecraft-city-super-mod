package com.micatechnologies.minecraft.csm.biomes;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Server to client: a painted chunk's new biome ids.
 *
 * <p>A client only learns a chunk's biomes from the full chunk packet it gets when the chunk
 * comes into view. Re-sending that packet would mean unloading the chunk on the client first,
 * which drops every entity in it (players, vehicles) until they move. This packet carries just
 * the 256 ids; the client writes them into its copy of the chunk and re-renders it, so grass,
 * leaves, water and sky change in place.</p>
 *
 * @since 2026.12
 */
public class BiomeSyncPacket implements IMessage {

  private int chunkX;
  private int chunkZ;
  private int[] ids;

  public BiomeSyncPacket() {
  }

  BiomeSyncPacket(int chunkX, int chunkZ, int[] ids) {
    this.chunkX = chunkX;
    this.chunkZ = chunkZ;
    this.ids = ids;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    chunkX = buf.readInt();
    chunkZ = buf.readInt();
    ids = new int[256];
    for (int i = 0; i < 256; i++) {
      ids[i] = buf.readInt();
    }
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeInt(chunkX);
    buf.writeInt(chunkZ);
    for (int i = 0; i < 256; i++) {
      buf.writeInt(ids[i]);
    }
  }

  /** Applies the ids on the client thread. */
  public static class Handler implements IMessageHandler<BiomeSyncPacket, IMessage> {

    @Override
    public IMessage onMessage(BiomeSyncPacket message, MessageContext ctx) {
      apply(message);
      return null;
    }

    @SideOnly(Side.CLIENT)
    private static void apply(BiomeSyncPacket message) {
      Minecraft mc = Minecraft.getMinecraft();
      mc.addScheduledTask(() -> {
        World world = mc.world;
        if (world == null || message.ids == null || message.ids.length != 256) {
          return;
        }
        if (!world.getChunkProvider().isChunkGeneratedAt(message.chunkX, message.chunkZ)) {
          return; // not loaded here; the client gets the new ids when it loads the chunk
        }
        Chunk chunk = world.getChunk(message.chunkX, message.chunkZ);
        try {
          BiomeAccess.write(chunk, message.ids);
        } catch (IllegalArgumentException e) {
          return;
        }
        int x = message.chunkX << 4;
        int z = message.chunkZ << 4;
        // One block past each edge too: grass and water colours blend across chunk borders.
        world.markBlockRangeForRenderUpdate(x - 1, 0, z - 1, x + 16, 255, z + 16);
      });
    }
  }
}
