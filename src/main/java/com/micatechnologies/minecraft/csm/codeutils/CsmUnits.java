package com.micatechnologies.minecraft.csm.codeutils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;

/**
 * Places and removes the parts of units of several blocks ({@link ICsmUnitMaster}).
 *
 * <p>A unit's parts are filled in one of two ways. A unit whose item checks every cell first
 * ({@link ItemMultiCellUnit}) calls {@link #fillParts} from {@code onBlockAdded}, so a
 * {@code /setblock} of the master alone builds it too. A unit placed by a plain item calls
 * {@link #placeParts} from {@code onBlockPlacedBy}, which takes the master back if the rest does
 * not fit. Either calls {@link #removeParts} from {@code breakBlock}.</p>
 *
 * @since 2026.12
 */
public final class CsmUnits {

  /** Up while a unit's own blocks are removed; the parts of every unit look at it. */
  static final CsmUnitGuard GUARD = new CsmUnitGuard();

  private CsmUnits() {
  }

  /**
   * Fills every free cell (air or replaceable) of a unit with its part and leaves the others as
   * they are. Server side only.
   *
   * @param world  the world
   * @param master the master's position
   * @param state  its state, of an {@link ICsmUnitMaster} block
   *
   * @return how many cells were free
   */
  public static int fillParts(World world, BlockPos master, IBlockState state) {
    ICsmUnitMaster unit = (ICsmUnitMaster) state.getBlock();
    List<BlockPos> cells = unit.unitCells(master, state);
    int free = 0;
    for (int i = 0; i < cells.size(); i++) {
      BlockPos at = cells.get(i);
      IBlockState part = unit.unitPart(state, i);
      Block here = world.getBlockState(at).getBlock();
      if (part == null || here == part.getBlock() || !here.isReplaceable(world, at)) {
        continue;
      }
      world.setBlockState(at, part, 3);
      free++;
    }
    return free;
  }

  /**
   * Places all the parts of a unit whose master {@code placer} has just placed, or none: if a cell
   * is not free, or a claim mod refuses the parts, the master goes and its item comes back. Does
   * nothing on the client.
   *
   * @param world   the world
   * @param master  the master's position
   * @param state   its state, of an {@link ICsmUnitMaster} block
   * @param placer  who placed it
   * @param blocked what to tell the player, given the cell in the way
   *
   * @return whether the unit stands
   */
  public static boolean placeParts(World world, BlockPos master, IBlockState state,
      @Nullable EntityLivingBase placer, Function<BlockPos, ITextComponent> blocked) {
    if (world.isRemote) {
      return true;
    }
    ICsmUnitMaster unit = (ICsmUnitMaster) state.getBlock();
    List<BlockPos> cells = unit.unitCells(master, state);
    Map<BlockPos, IBlockState> parts = new LinkedHashMap<>();
    for (int i = 0; i < cells.size(); i++) {
      BlockPos at = cells.get(i);
      if (!world.getBlockState(at).getBlock().isReplaceable(world, at)) {
        takeBack(world, master, GUARD, placer, state.getBlock(), blocked.apply(at));
        return false;
      }
      IBlockState part = unit.unitPart(state, i);
      if (part != null) {
        parts.put(at, part);
      }
    }
    EntityPlayer player = placer instanceof EntityPlayer ? (EntityPlayer) placer : null;
    if (!CsmBlockPlacing.place(world, player, parts)) {
      takeBack(world, master, GUARD, placer, state.getBlock(), null);
      return false;
    }
    return true;
  }

  /**
   * Takes the parts of a unit with its master, without drops: only the master drops an item. Does
   * nothing on the client, or while a unit's blocks are already being removed.
   *
   * @param world  the world
   * @param master the master's position, which need not hold it any more
   * @param state  its state, of an {@link ICsmUnitMaster} block
   */
  public static void removeParts(World world, BlockPos master, IBlockState state) {
    if (world.isRemote || GUARD.isActive()) {
      return;
    }
    ICsmUnitMaster unit = (ICsmUnitMaster) state.getBlock();
    GUARD.run(() -> {
      for (BlockPos at : unit.unitCells(master, state)) {
        if (unit.isUnitPart(state, world.getBlockState(at))) {
          world.setBlockToAir(at);
        }
      }
    });
  }

  /**
   * Takes back a block just placed whose structure does not fit: from {@code onBlockPlacedBy} on
   * the server. The block goes, a survival player gets the item back (at their feet if there is no
   * room for it) and is told why above the hotbar.
   *
   * @param world   the world
   * @param placed  the block just placed
   * @param guard   the guard its {@code breakBlock} looks at
   * @param placer  who placed it
   * @param item    the block whose item was used
   * @param message what to tell the player, or {@code null} for nothing
   */
  public static void takeBack(World world, BlockPos placed, CsmUnitGuard guard,
      @Nullable EntityLivingBase placer, Block item, @Nullable ITextComponent message) {
    guard.run(() -> world.setBlockToAir(placed));
    if (!(placer instanceof EntityPlayer)) {
      return;
    }
    EntityPlayer player = (EntityPlayer) placer;
    if (!player.capabilities.isCreativeMode) {
      // The held stack is still whole here and shrinks after this, so with a full inventory the
      // refund has nowhere to go and is dropped instead.
      ItemStack refund = new ItemStack(item);
      if (!player.inventory.addItemStackToInventory(refund)) {
        player.dropItem(refund, false);
      }
    }
    if (message != null) {
      player.sendStatusMessage(message, true);
    }
  }

  /**
   * Whether {@code player} may break the block at {@code pos}, which is not the one they hit:
   * spawn protection and claim mods are asked, with a break event. Server side only.
   */
  public static boolean isBreakAllowed(World world, BlockPos pos, EntityPlayer player) {
    return world.isBlockModifiable(player, pos) && !MinecraftForge.EVENT_BUS.post(
        new BlockEvent.BreakEvent(world, pos, world.getBlockState(pos), player));
  }
}
