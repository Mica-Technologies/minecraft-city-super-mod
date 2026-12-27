package com.micatechnologies.minecraft.csm.venues;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.CsmChunks;
import com.micatechnologies.minecraft.csm.codeutils.CsmUnitShape;
import com.micatechnologies.minecraft.csm.codeutils.CsmUnits;
import com.micatechnologies.minecraft.csm.codeutils.ICsmUnitMaster;
import com.micatechnologies.minecraft.csm.codeutils.ItemMultiCellUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A Sports &amp; Venues piece bigger than one block, drawn whole by one block (the
 * <em>master</em>): the hockey goal, the basketball stanchion, the ice resurfacer and the ice
 * plant. The master carries the whole unit's baked model and its facing; invisible
 * {@link BlockVenueUnitPart} cells fill the rest of its footprint, so it is solid and can be
 * clicked anywhere. Core's {@link CsmUnits} places and removes them.
 *
 * <p><b>Footprint.</b> Every unit lists its cells as offsets from the master in the frame its
 * model is drawn in, facing north: +x east, +z south (away from the front), +y up. The master is
 * on the unit's bottom layer. {@code gen_venues_arena.py} writes the cells and the boxes into the
 * tab line from the geometry it draws.</p>
 *
 * <p><b>Placing.</b> Metadata is the facing (S 0, W 1, N 2, E 3), the way the unit's front
 * faces. A {@code /setblock} of the master alone is enough: when it is added to the world it
 * fills every cell of its footprint that is free (air or replaceable) with a part, and leaves the
 * rest. By hand, the item places the unit only where every cell is free.</p>
 *
 * <p>A part's metadata is the {@link EnumFacing} index of its step towards the master, so a part
 * finds its master in a few lookups. Breaking the master or any part takes the whole unit; only
 * the master drops an item.</p>
 *
 * <p><b>Hung units</b> (the speaker cluster, the banners, the centre-hung scoreboard) hang from
 * the block above their top layer. Their item places them against the underside of a ceiling or
 * truss: the cell clicked under is the unit's top layer, so the master goes as many cells below
 * it as the footprint reaches above the master. A {@code /setblock} still names the master.</p>
 *
 * @since 2026.10
 */
public class BlockVenueUnit extends BlockVenue implements ICsmUnitMaster {

  /** How high above its cell's floor a cell's share of the unit's boxes may reach, in blocks. */
  private static final double SHARE_TOP = 1.5;

  private final CsmUnitShape shape;
  private final boolean hung;

  /**
   * Constructs a unit.
   *
   * @param registryName its registry name
   * @param cells        the footprint after the master: {dx, dy, dz} triples, model frame, each
   *                     connected to the master through others
   * @param boxes        its solid boxes, model frame, in sixteenths relative to the master cell:
   *                     {x0, y0, z0, x1, y1, z1} sextuples, which may reach past the cell
   */
  public BlockVenueUnit(String registryName, int[] cells, int[] boxes) {
    this(registryName, false, cells, boxes);
  }

  /**
   * Constructs a unit that may hang.
   *
   * @param registryName its registry name
   * @param hung         whether its item hangs it from the block above its top layer
   * @param cells        the footprint after the master, as {@link #BlockVenueUnit(String, int[],
   *                     int[])} takes it
   * @param boxes        its solid boxes, as {@link #BlockVenueUnit(String, int[], int[])} takes
   *                     them
   */
  public BlockVenueUnit(String registryName, boolean hung, int[] cells, int[] boxes) {
    super(registryName, Material.IRON, SoundType.METAL, 2.0F);
    this.hung = hung;
    this.shape = new CsmUnitShape(cells, CsmUnitShape.pixelBoxes(boxes), SHARE_TOP);
  }

  /**
   * Every cell boxes reach 6 px into (or wholly hold along an axis), but the master's: the rule
   * {@code gen_venues_arena.py} writes a footprint by, for a unit whose boxes are in code.
   *
   * @param boxes {x0, y0, z0, x1, y1, z1} sextuples, pixels from the master cell's origin
   *
   * @return the cells, {dx, dy, dz} triples
   */
  public static int[] cellsOf(int[] boxes) {
    Set<BlockPos> seen = new LinkedHashSet<>();
    for (int o = 0; o + 5 < boxes.length; o += 6) {
      List<Integer> xs = claimed(boxes[o], boxes[o + 3]);
      List<Integer> ys = claimed(boxes[o + 1], boxes[o + 4]);
      List<Integer> zs = claimed(boxes[o + 2], boxes[o + 5]);
      for (int y : ys) {
        for (int z : zs) {
          for (int x : xs) {
            seen.add(new BlockPos(x, y, z));
          }
        }
      }
    }
    seen.remove(BlockPos.ORIGIN);
    int[] flat = new int[seen.size() * 3];
    int i = 0;
    for (BlockPos cell : seen) {
      flat[i++] = cell.getX();
      flat[i++] = cell.getY();
      flat[i++] = cell.getZ();
    }
    return flat;
  }

  /** The cells along one axis a box from lo to hi pixels claims. */
  private static List<Integer> claimed(int lo, int hi) {
    List<Integer> out = new ArrayList<>();
    for (int c = Math.floorDiv(lo, 16); c * 16 < hi; c++) {
      double ov = Math.min(hi, 16.0 * (c + 1)) - Math.max(lo, 16.0 * c);
      if (ov >= Math.min(6.0, hi - lo - 1e-6)) {
        out.add(c);
      }
    }
    return out;
  }

  /** Whether the unit hangs from the block above its top layer. */
  public boolean isHung() {
    return hung;
  }

  /** How many cells the footprint reaches above the master. */
  public int topLayer() {
    return shape.topLayer();
  }

  // --- geometry ------------------------------------------------------------------------------

  @Override
  public List<BlockPos> unitCells(BlockPos master, IBlockState state) {
    return shape.cells(master, state.getValue(FACING));
  }

  @Override
  @Nullable
  public IBlockState unitPart(IBlockState state, int cell) {
    Block part = CsmRegistry.getBlock(BlockVenueUnitPart.REGISTRY_NAME);
    return part == null ? null : part.getDefaultState().withProperty(BlockVenueUnitPart.TOWARD,
        shape.stepToMaster(cell, state.getValue(FACING)));
  }

  /** A cell's share of the unit's boxes, up to half a block above the cell. */
  @Override
  @Nullable
  public AxisAlignedBB unitCellBox(IBlockAccess world, BlockPos master, IBlockState state,
      BlockPos cell) {
    return shape.cellBox(master, state.getValue(FACING), cell);
  }

  @Override
  public AxisAlignedBB unitOutline(IBlockAccess world, BlockPos master, IBlockState state) {
    return worldOutline(master, state.getValue(FACING));
  }

  /**
   * Whether any cell of the unit has redstone power, asked when a neighbour of one cell changed.
   * That cell alone cannot say that the power has gone: another may still have it.
   *
   * @param world  the world
   * @param master the master's position
   * @param state  the master's state
   * @param cell   the cell whose neighbour changed
   * @param was    whether the unit was powered before
   *
   * @return whether the unit is powered; cells beside unloaded chunks count as they were
   */
  protected boolean isUnitPowered(World world, BlockPos master, IBlockState state, BlockPos cell,
      boolean was) {
    if (CsmChunks.isBlockPoweredIfLoaded(world, cell, was)) {
      return true;
    }
    if (!was) {
      return false;
    }
    if (CsmChunks.isBlockPoweredIfLoaded(world, master, true)) {
      return true;
    }
    for (BlockPos part : unitCells(master, state)) {
      if (CsmChunks.isBlockPoweredIfLoaded(world, part, true)) {
        return true;
      }
    }
    return false;
  }

  /** The whole unit's outline in the world. */
  public AxisAlignedBB worldOutline(BlockPos master, EnumFacing facing) {
    return shape.outline(master, facing);
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return shape.masterBox();
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public AxisAlignedBB getSelectedBoundingBox(IBlockState state, World world, BlockPos pos) {
    return worldOutline(pos, state.getValue(FACING));
  }

  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
  }

  // --- placing and breaking ------------------------------------------------------------------

  @Override
  public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    super.onBlockAdded(world, pos, state);
    if (!world.isRemote) {
      CsmUnits.fillParts(world, pos, state);
    }
  }

  @Override
  public void breakBlock(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
    CsmUnits.removeParts(world, pos, state);
    super.breakBlock(world, pos, state);
  }

  /** The master may stand where the player may not build, so the break is asked for there too. */
  @Override
  public boolean prepareUnitBreak(World world, BlockPos master, EntityPlayer player) {
    return CsmUnits.isBreakAllowed(world, master, player);
  }

  @Override
  protected ItemBlock createItemBlock() {
    return new ItemUnit(this);
  }

  /** The item: places the unit only where every one of its cells is free. */
  public static class ItemUnit extends ItemMultiCellUnit {

    public ItemUnit(BlockVenueUnit block) {
      super(block, true);
    }

    @Override
    protected ITextComponent blockedMessage(BlockPos cell) {
      return new TextComponentTranslation("csm.venues.unit.blocked", cell.getX(), cell.getY(),
          cell.getZ());
    }

    @Override
    public boolean placeBlockAt(@Nonnull ItemStack stack, @Nonnull EntityPlayer player,
        World world, @Nonnull BlockPos pos, EnumFacing side, float hitX, float hitY, float hitZ,
        @Nonnull IBlockState newState) {
      BlockVenueUnit unit = (BlockVenueUnit) block;
      BlockPos master = pos;
      if (unit.hung) {
        // the cell clicked is the top layer; the master is that far below it
        master = pos.down(unit.topLayer());
        if (isRefusedAt(world, player, master, side, stack)) {
          return false;
        }
      }
      return super.placeBlockAt(stack, player, world, master, side, hitX, hitY, hitZ, newState);
    }
  }
}
