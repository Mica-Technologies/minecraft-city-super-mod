package com.micatechnologies.minecraft.csm.venues;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmPending;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A one-block fixture with one box and up to four variants. Metadata bits 0-1 are the facing,
 * bits 2-3 the variant ({@code variant}, only on a fixture that has more than one). A sneak-click
 * with an empty hand steps the variant.
 *
 * @since 2026.12
 */
public abstract class BlockVenueFixture extends BlockVenue {

  /** How many variants, for the base constructor, which builds the block state. */
  private static final CsmPending<Integer> PENDING = new CsmPending<>();

  private PropertyInteger variant;
  private final int variants;
  private final AxisAlignedBB box;
  private final boolean solid;

  /**
   * Constructs a fixture.
   *
   * @param registryName its registry name
   * @param material     its material
   * @param sound        its sound
   * @param hardness     its hardness
   * @param variants     how many variants it has, 1 to 4
   * @param box          its box, facing north
   * @param solid        whether it can be walked into
   */
  protected BlockVenueFixture(String registryName, Material material, SoundType sound,
      float hardness, int variants, AxisAlignedBB box, boolean solid) {
    super(PENDING.stash(variants, registryName), material, sound, hardness);
    PENDING.clear();
    this.variants = variants;
    this.box = box;
    this.solid = solid;
    IBlockState s = blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH);
    if (variant != null) {
      s = s.withProperty(variant, 0);
    }
    setDefaultState(s);
  }

  /** What a click says when it has stepped to a variant. */
  protected abstract ITextComponent variantMessage(int v);

  /** The variant in a state, 0 for a fixture with only one. */
  protected final int variantOf(IBlockState state) {
    return variant == null ? 0 : state.getValue(variant);
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    Integer n = PENDING.resolve(null);
    if (n != null && n > 1) {
      variant = PropertyInteger.create("variant", 0, n - 1);
      return new CsmBlockStateContainer(this, FACING, variant);
    }
    return new CsmBlockStateContainer(this, FACING);
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    IBlockState s = getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3));
    if (variant != null) {
      s = s.withProperty(variant, Math.min(variants - 1, (meta >> 2) & 3));
    }
    return s;
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() | variantOf(state) << 2;
  }

  @Override
  public int damageDropped(IBlockState state) {
    return 0;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return box;
  }

  @Nullable
  @Override
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    return solid ? super.getCollisionBoundingBox(state, source, pos) : NULL_AABB;
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (variant == null || !player.isSneaking() || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (!world.isRemote) {
      int v = (state.getValue(variant) + 1) % variants;
      world.setBlockState(pos, state.withProperty(variant, v), 3);
      player.sendStatusMessage(variantMessage(v), true);
    }
    return true;
  }
}
