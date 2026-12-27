package com.micatechnologies.minecraft.csm.streetscape;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRoadSurfaceRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.CsmUnits;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import com.micatechnologies.minecraft.csm.codeutils.ICsmUnitMaster;
import com.micatechnologies.minecraft.csm.trafficaccessories.ICsmOpenModelBlock;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A utility box standing on the verge: a pad-mount transformer, a telecom pedestal, a buried
 * cable marker post.
 *
 * <p>One class serves every one of them, constructed by registry name with its
 * {@link UtilityBoxSpec}. A box up to two cells a side is one unit: this block, the root, draws
 * the whole of it, and invisible {@link BlockUtilityBoxPart} blocks fill the other cells so the
 * unit is solid and can be clicked anywhere. Placing it places the whole unit or nothing, and
 * breaking any cell of it removes the whole unit and drops one item -- the mast arm curves'
 * rules, for the same reasons.</p>
 *
 * <p>It settles onto sloped and partial-height surfaces like the work zone devices.</p>
 *
 * @version 1.0
 */
public class BlockUtilityBox extends AbstractBlockRoadSurfaceRotatableNSEW
    implements ICsmOpenModelBlock, ICsmUnitMaster, ICsmNoSnowAccumulation,
    ICsmTrafficPoleIgnored {

  private final UtilityBoxSpec spec;

  /**
   * Constructs a {@link BlockUtilityBox} instance.
   *
   * @param registryName the registry name of the box
   * @param spec         its size, shape and decal
   */
  public BlockUtilityBox(String registryName, UtilityBoxSpec spec) {
    super(registryName, Material.IRON, SoundType.METAL, "pickaxe", 1, 3F, 12F, 0F, 0);
    this.spec = spec;
  }

  public UtilityBoxSpec getSpec() {
    return spec;
  }

  /** The root cell's share of the unit, facing north; the base class turns it. */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return spec.getRootCellBoxNorth();
  }

  /** The whole unit is outlined, whichever cell the player is looking at. */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public AxisAlignedBB getSelectedBoundingBox(IBlockState state, World world, BlockPos pos) {
    return unitBoxInWorld(world, pos, state.getValue(FACING));
  }

  /** The unit's box in world coordinates, settled onto the surface below the root. */
  AxisAlignedBB unitBoxInWorld(IBlockAccess world, BlockPos root, EnumFacing facing) {
    return spec.getUnitBox(facing).offset(root)
        .offset(0.0, getRoadSurfaceOffset(world, root), 0.0);
  }

  /**
   * Places the rest of the unit, or refuses the whole of it if anything is in the way.
   */
  @Override
  public void onBlockPlacedBy(@Nonnull World world, @Nonnull BlockPos pos,
      @Nonnull IBlockState state, @Nonnull EntityLivingBase placer, @Nonnull ItemStack stack) {
    super.onBlockPlacedBy(world, pos, state, placer, stack);
    if (spec.isMultiBlock()) {
      CsmUnits.placeParts(world, pos, state, placer, cell -> new TextComponentString(String.format(
          "Not enough room for this box -- blocked at %d, %d, %d", cell.getX(), cell.getY(),
          cell.getZ())));
    }
  }

  @Override
  public List<BlockPos> unitCells(BlockPos master, IBlockState state) {
    return spec.partCells(master, state.getValue(FACING));
  }

  @Override
  public IBlockState unitPart(IBlockState state, int cell) {
    return CsmRegistry.getBlock(BlockUtilityBoxPart.REGISTRY_NAME).getDefaultState();
  }

  @Override
  @Nullable
  public AxisAlignedBB unitCellBox(IBlockAccess world, BlockPos master, IBlockState state,
      BlockPos cell) {
    if (!spec.covers(master, state.getValue(FACING), cell)) {
      return null;
    }
    return UtilityBoxSpec.clipToCell(unitOutline(world, master, state).offset(-cell.getX(),
        -cell.getY(), -cell.getZ()));
  }

  @Override
  public AxisAlignedBB unitOutline(IBlockAccess world, BlockPos master, IBlockState state) {
    return unitBoxInWorld(world, master, state.getValue(FACING));
  }

  /**
   * Takes the unit's parts with it. Only the root drops an item, so a unit costs one item
   * however it is taken apart.
   */
  @Override
  public void breakBlock(@Nonnull World world, @Nonnull BlockPos pos,
      @Nonnull IBlockState state) {
    if (spec.isMultiBlock()) {
      CsmUnits.removeParts(world, pos, state);
    }
    super.breakBlock(world, pos, state);
  }

  /**
   * Whether the unit rooted at {@code root} is safe from explosions and from the creatures that
   * break blocks, since what it holds would otherwise be anyone's.
   */
  protected boolean isUnitProtected(IBlockAccess world, BlockPos root) {
    return false;
  }

  @Override
  public boolean removedByPlayer(@Nonnull IBlockState state, World world, @Nonnull BlockPos pos,
      @Nonnull EntityPlayer player, boolean willHarvest) {
    if (!mayBreakUnit(world, pos, player)
        || (!world.isRemote && !prepareUnitBreak(world, pos, player))) {
      return false;
    }
    return super.removedByPlayer(state, world, pos, player, willHarvest);
  }

  /** A unit the player may not break does not even crack. */
  @Override
  @SuppressWarnings("deprecation")
  public float getPlayerRelativeBlockHardness(@Nonnull IBlockState state,
      @Nonnull EntityPlayer player, @Nonnull World world, @Nonnull BlockPos pos) {
    return mayBreakUnit(world, pos, player)
        ? super.getPlayerRelativeBlockHardness(state, player, world, pos) : 0.0F;
  }

  @Override
  public float getExplosionResistance(@Nonnull World world, @Nonnull BlockPos pos,
      @Nullable Entity exploder, @Nonnull Explosion explosion) {
    return isUnitProtected(world, pos) ? 6000000.0F
        : super.getExplosionResistance(world, pos, exploder, explosion);
  }

  /** The Wither and the dragon ignore blast resistance; this is what they ask. */
  @Override
  public boolean canEntityDestroy(@Nonnull IBlockState state, @Nonnull IBlockAccess world,
      @Nonnull BlockPos pos, @Nonnull Entity entity) {
    return !isUnitProtected(world, pos) && super.canEntityDestroy(state, world, pos, entity);
  }

  /**
   * The root of the unit covering {@code cell}, searching every cell a unit could be rooted at,
   * or {@code null} if none covers it.
   */
  @Nullable
  static BlockPos findRoot(IBlockAccess world, BlockPos cell) {
    int reach = UtilityBoxSpec.MAX_CELLS - 1;
    for (int dy = -reach; dy <= 0; dy++) {
      for (int dx = -reach; dx <= reach; dx++) {
        for (int dz = -reach; dz <= reach; dz++) {
          BlockPos candidate = cell.add(dx, dy, dz);
          IBlockState state = world.getBlockState(candidate);
          if (state.getBlock() instanceof BlockUtilityBox) {
            BlockUtilityBox box = (BlockUtilityBox) state.getBlock();
            if (box.spec.covers(candidate, state.getValue(FACING), cell)) {
              return candidate;
            }
          }
        }
      }
    }
    return null;
  }
}
