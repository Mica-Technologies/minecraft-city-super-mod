package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmServerThread;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;

/**
 * A conveyor cell's tile entity. It does not tick: items on a belt are entities, moved by the
 * block they are on, so a belt costs nothing while nothing is on it. It keeps what the block
 * cannot (its redstone mode, and the power it last saw, so a neighbour change that is not a
 * power change costs nothing) and it is what hoppers, droppers and other mods' pipes see as an
 * inventory: anything put into it from above, behind or a side is set down on the belt as an
 * item, if there is room where it lands.
 *
 * <p>The belt shows no inventory from below, so a hopper under a belt still pulls the items riding
 * over it, as it would from any floor.</p>
 *
 * @since 2026.12
 */
public class TileEntityConveyor extends AbstractTileEntity {

  private static final String KEY_MODE = "md";
  private static final String KEY_POWERED = "lp";

  private ConveyorRedstoneMode mode = ConveyorRedstoneMode.STOP;
  private boolean lastPowered;
  private transient long busyUntil;
  private final IItemHandler[] handlers = new IItemHandler[6];

  public ConveyorRedstoneMode getMode() {
    return mode;
  }

  public void setMode(ConveyorRedstoneMode mode) {
    this.mode = mode;
    if (world != null && !world.isRemote) {
      // clients move items too, and an accumulation zone's mode says whether they wait
      markDirtySync(world, pos, true);
    } else {
      markDirty();
    }
  }

  /** The power the cell last saw. */
  public boolean isPowered() {
    return lastPowered;
  }

  /** Records the power the cell sees; returns whether it changed. */
  public boolean updatePowered(boolean powered) {
    if (powered == lastPowered) {
      return false;
    }
    lastPowered = powered;
    markDirty();
    return true;
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    mode = ConveyorRedstoneMode.of(compound.getByte(KEY_MODE));
    lastPowered = compound.getBoolean(KEY_POWERED);
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setByte(KEY_MODE, (byte) mode.ordinal());
    compound.setBoolean(KEY_POWERED, lastPowered);
    return compound;
  }

  @Override
  protected long getBakedModelKey() {
    return 0L;   // nothing a baked model reads lives here
  }

  @Override
  public void onLoad() {
    super.onLoad();
    if (world != null && !world.isRemote) {
      // a cell saved stopped or reversed may have been part of a start the server never
      // finished (it warns again and starts); a running cell needs nothing
      CsmServerThread.runOnLoad(this, () -> {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof IConveyorBlock && ((IConveyorBlock) state.getBlock())
            .motionOf(state) != ConveyorStartSequence.Motion.FORWARD) {
          ConveyorLines.requestOnLoad(world, pos);
        }
      });
    }
  }

  @Override
  public boolean hasCapability(@Nonnull Capability<?> capability, @Nullable EnumFacing facing) {
    if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
      return accepts(facing);
    }
    return super.hasCapability(capability, facing);
  }

  @Override
  @Nullable
  public <T> T getCapability(@Nonnull Capability<T> capability, @Nullable EnumFacing facing) {
    if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && accepts(facing)) {
      int i = facing == null ? EnumFacing.UP.getIndex() : facing.getIndex();
      if (handlers[i] == null) {
        handlers[i] = new Feed(facing == null ? EnumFacing.UP : facing);
      }
      return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(handlers[i]);
    }
    return super.getCapability(capability, facing);
  }

  /** Items come in from above, behind and the sides; not from below or the front. */
  private boolean accepts(@Nullable EnumFacing face) {
    if (face == EnumFacing.DOWN || world == null) {
      return false;
    }
    if (face == null || face == EnumFacing.UP) {
      return true;
    }
    IBlockState state = world.getBlockState(pos);
    if (!(state.getBlock() instanceof BlockConveyor)) {
      return false;
    }
    BlockConveyor block = (BlockConveyor) state.getBlock();
    return block.getType() != ConveyorType.LIFT_DOWN && block.getType() != ConveyorType.LIFT_UP
        ? face != state.getValue(BlockConveyor.FACING) : face != EnumFacing.UP;
  }

  /** Where an item put in through {@code face} is set down, in block coordinates. */
  private double[] landing(EnumFacing face) {
    IBlockState state = world.getBlockState(pos);
    EnumFacing facing = state.getValue(BlockConveyor.FACING);
    double along = face == EnumFacing.UP ? 0.5 : ConveyorCollision.LANDING;
    double side = 0;
    if (face.getAxis() != EnumFacing.Axis.Y && face.getAxis() != facing.getAxis()) {
      along = 0.5;
      side = 0.5 - ConveyorCollision.LANDING;
      if (face != facing.rotateY()) {
        side = -side;
      }
    }
    EnumFacing right = facing.rotateY();
    double x = pos.getX() + 0.5 + (along - 0.5) * facing.getXOffset() + side * right.getXOffset();
    double z = pos.getZ() + 0.5 + (along - 0.5) * facing.getZOffset() + side * right.getZOffset();
    BlockConveyor block = (BlockConveyor) state.getBlock();
    double y = pos.getY() + ConveyorCollision.landingHeight(block.getType(), along);
    return new double[]{x, y, z};
  }

  /** The inventory a hopper or pipe sees: one empty slot that sets items down on the belt. */
  private final class Feed implements IItemHandler {

    private final EnumFacing face;

    Feed(EnumFacing face) {
      this.face = face;
    }

    @Override
    public int getSlots() {
      return 1;
    }

    @Nonnull
    @Override
    public ItemStack getStackInSlot(int slot) {
      return ItemStack.EMPTY;
    }

    @Nonnull
    @Override
    public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
      if (stack.isEmpty() || world == null || world.isRemote) {
        return stack;
      }
      IBlockState state = world.getBlockState(pos);
      if (!(state.getBlock() instanceof BlockConveyor)) {
        return stack;
      }
      long now = world.getTotalWorldTime();
      if (now < busyUntil) {
        return stack;
      }
      ConveyorCell cell = ((BlockConveyor) state.getBlock()).describe(world, pos, state);
      if (cell != null && ConveyorMotion.isFull(ConveyorWorld.of(world), pos.getX(), pos.getY(),
          pos.getZ(), cell, false)) {
        // items gather at the belt's end, so there may be room to land long after it is full
        busyUntil = now + 4;
        return stack;
      }
      double[] at = landing(face);
      AxisAlignedBB room = new AxisAlignedBB(at[0] - 0.3, at[1] - 0.1, at[2] - 0.3,
          at[0] + 0.3, at[1] + 0.5, at[2] + 0.3);
      List<EntityItem> there = world.getEntitiesWithinAABB(EntityItem.class, room);
      if (!there.isEmpty()) {
        busyUntil = now + 4;   // a blocked hopper asks every tick; look again in a moment
        return stack;
      }
      if (!simulate) {
        EntityItem item = new EntityItem(world, at[0], at[1], at[2], stack.copy());
        item.motionX = 0;
        item.motionY = 0;
        item.motionZ = 0;
        item.setDefaultPickupDelay();
        world.spawnEntity(item);
        busyUntil = now + 2;
      }
      return ItemStack.EMPTY;
    }

    @Nonnull
    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
      return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
      return 64;
    }
  }
}
