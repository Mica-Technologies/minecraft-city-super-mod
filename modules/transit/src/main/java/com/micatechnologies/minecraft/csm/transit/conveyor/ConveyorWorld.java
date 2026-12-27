package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.LinkedHashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.oredict.OreDictionary;

/**
 * The transport's {@link ConveyorGrid} over a world. Every read checks the position is loaded
 * first and treats an unloaded one as a wall (an item waits at the edge of the loaded world
 * rather than falling into it), so moving items never loads a chunk.
 *
 * @since 2026.12
 */
public final class ConveyorWorld implements ConveyorGrid {

  /** How often (ticks) an item waiting at a full inventory tries it again. */
  private static final int INSERT_EVERY = 4;

  private static final ThreadLocal<ConveyorWorld> SCRATCH =
      ThreadLocal.withInitial(ConveyorWorld::new);

  private World world;
  private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

  private ConveyorWorld() {
  }

  /** This thread's grid, pointed at {@code world}. */
  public static ConveyorWorld of(World world) {
    ConveyorWorld g = SCRATCH.get();
    g.world = world;
    return g;
  }

  @Nullable
  @Override
  public ConveyorCell cellAt(int x, int y, int z) {
    at.setPos(x, y, z);
    if (!world.isBlockLoaded(at)) {
      return null;
    }
    IBlockState state = world.getBlockState(at);
    Block block = state.getBlock();
    return block instanceof IConveyorBlock
        ? ((IConveyorBlock) block).describe(world, at.toImmutable(), state) : null;
  }

  @Override
  public Beyond beyond(int x, int y, int z, int travel, double height) {
    at.setPos(x, y, z);
    if (!world.isBlockLoaded(at)) {
      return Beyond.SOLID;
    }
    IBlockState state = world.getBlockState(at);
    if (handlerAt(at, state, travel) != null) {
      return Beyond.INVENTORY;
    }
    AxisAlignedBB box = state.getCollisionBoundingBox(world, at);
    if (box != null && box != Block.NULL_AABB && box.maxY > height + 0.05 && box.minY < height + 0.4) {
      return Beyond.SOLID;
    }
    return Beyond.OPEN;
  }

  @Override
  public int insert(int x, int y, int z, int face, BeltItem item, int count) {
    if (!(item.handle instanceof EntityItem)) {
      return 0;
    }
    EntityItem entity = (EntityItem) item.handle;
    if ((world.getTotalWorldTime() + entity.getEntityId()) % INSERT_EVERY != 0) {
      return 0;
    }
    at.setPos(x, y, z);
    if (!world.isBlockLoaded(at)) {
      return 0;
    }
    IItemHandler handler = handlerAt(at, world.getBlockState(at), ConveyorDirs.opposite(face));
    if (handler == null) {
      return 0;
    }
    ItemStack offer = entity.getItem().copy();
    offer.setCount(Math.min(count, offer.getCount()));
    int offered = offer.getCount();
    ItemStack left = ItemHandlerHelper.insertItemStacked(handler, offer, false);
    return offered - left.getCount();
  }

  @Nullable
  private IItemHandler handlerAt(BlockPos pos, IBlockState state, int travel) {
    if (!state.getBlock().hasTileEntity(state) || state.getBlock() instanceof IConveyorBlock) {
      return null;
    }
    TileEntity te = world.getTileEntity(pos);
    if (te == null) {
      return null;
    }
    EnumFacing face = EnumFacing.byHorizontalIndex(ConveyorDirs.opposite(travel));
    return te.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, face)
        ? te.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, face) : null;
  }

  @Override
  public int items(int x, int y, int z) {
    return ConveyorSensors.items(world, BeltItem.pack(x, y, z));
  }

  @Override
  public boolean backedUp(int x, int y, int z) {
    return ConveyorSensors.backedUp(world, BeltItem.pack(x, y, z));
  }

  /** An item's filter key. */
  public static ConveyorItemKey keyOf(ItemStack stack) {
    ResourceLocation id = stack.getItem().getRegistryName();
    Set<String> ores = new LinkedHashSet<>();
    if (!stack.isEmpty()) {
      for (int ore : OreDictionary.getOreIDs(stack)) {
        ores.add(OreDictionary.getOreName(ore));
      }
    }
    return new ConveyorItemKey(id == null ? "" : id.toString(), stack.getMetadata(), ores,
        BagTags.of(stack));
  }
}
