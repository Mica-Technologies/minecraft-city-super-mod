package com.micatechnologies.minecraft.csm.technology.intercom;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/**
 * An intercom's tile entity: its {@link IntercomData}, saved with the block and shared with the
 * dimension's {@link IntercomNetwork}. It does not tick; {@link IntercomServer} runs them all.
 *
 * @since 2026.12
 */
public class TileEntityIntercom extends AbstractTileEntity {

  private IntercomData data = new IntercomData();

  public IntercomData getData() {
    data.setPos(pos);
    return data;
  }

  @Override
  public void onLoad() {
    if (!world.isRemote) {
      IntercomNetwork network = IntercomNetwork.of(world);
      if (getData().settle(p -> network.isElsewhere(p, pos))) {
        network.markDirty();
        world.markChunkDirty(pos, this);
      }
      data = network.join(data);
    }
  }

  @Override
  public NBTTagCompound getUpdateTag() {
    return data.writeForClient(withPosition());
  }

  /** The tag any tile entity's data starts with. */
  private NBTTagCompound withPosition() {
    NBTTagCompound tag = new NBTTagCompound();
    tag.setString("id", String.valueOf(TileEntity.getKey(getClass())));
    tag.setInteger("x", pos.getX());
    tag.setInteger("y", pos.getY());
    tag.setInteger("z", pos.getZ());
    return tag;
  }

  @Override
  public SPacketUpdateTileEntity getUpdatePacket() {
    return new SPacketUpdateTileEntity(pos, 1, getUpdateTag());
  }

  /** After a change to the data: saves both copies and tells the clients near it. */
  void changed() {
    if (world != null && !world.isRemote) {
      IntercomNetwork.of(world).put(getData());
      changed(world, data);
    }
  }

  /** The same for an intercom that need not be loaded. Server side only. */
  static void changed(World world, IntercomData data) {
    data.touch();
    IntercomNetwork.of(world).markDirty();
    if (world.isBlockLoaded(data.getPos())) {
      TileEntity te = world.getTileEntity(data.getPos());
      if (te instanceof TileEntityIntercom) {
        ((TileEntityIntercom) te).markDirtySync(world, data.getPos(), true);
      }
    }
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    data.read(compound);
    if (world != null && !world.isRemote) {
      // Written into a block already standing (/clone, a paste), after onLoad.
      IntercomNetwork network = IntercomNetwork.of(world);
      getData().settle(p -> network.isElsewhere(p, pos));
      network.put(data);
    }
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    return data.write(compound);
  }

  /** No baked model reads this tile entity; a sync never needs the chunk section rebuilt. */
  @Override
  protected long getBakedModelKey() {
    return 0L;
  }
}
