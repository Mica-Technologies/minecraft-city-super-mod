package com.micatechnologies.minecraft.csm.powergrid.telecom;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.powergrid.services.BlockUtilityFixture;
import com.micatechnologies.minecraft.csm.powergrid.water.BlockTowerColumn;
import com.micatechnologies.minecraft.csm.powergrid.water.IColumnJoint;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import com.micatechnologies.minecraft.csm.codeutils.ICsmRadioRepeater;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

/**
 * A monopole's antenna array: a length of the pole with a three-sector frame round it, three panel
 * antennas and their radios a sector, the first sector facing the player who placed it. It is
 * placed in the pole's stack like a section (the {@link BlockTowerColumn} sections below and above
 * it carry on through it), so a tower is built to any height and can carry a second carrier's
 * array lower down; where nothing of the pole is above it ({@link #TOP}, actual state) the pole is
 * capped over the frame with its lightning rod.
 *
 * <p>The frame reaches a block past the array's cell each way, drawn by the array's own model; it
 * does not collide, and the array's box is the pole's. Eight states, no tile entity.</p>
 *
 * <p>The large and extra large arrays (a macro site's, on a platform) are this class with their
 * own models, which reach two and three blocks past the cell and draw the pole's top above them
 * taller, and a higher ceiling on their range. A sneak-click with empty hands takes any of them
 * off the air, as decor only ({@link TelecomRepeaters}).</p>
 *
 * @since 2026.9
 */
public class BlockAntennaArray extends BlockUtilityFixture implements IColumnJoint, ICsmRadioRepeater {

  /** Nothing of the pole is above: the cap and the lightning rod. */
  public static final PropertyBool TOP = PropertyBool.create("top");

  /** The standard array's reach at sea level, in blocks. */
  public static final int STANDARD_RANGE_BASE = 1500;

  /** What the standard array gains for every block it stands above sea level. */
  public static final int STANDARD_RANGE_PER_BLOCK = 12;

  /** The standard array's range ceiling, in blocks. */
  public static final int STANDARD_RANGE_CAP = 4000;

  /** This array's reach at sea level, in blocks. */
  private final int rangeBase;

  /** What this array gains for every block it stands above sea level. */
  private final int rangePerBlock;

  /** The ceiling on this array's range, in blocks. */
  private final int rangeCap;

  /**
   * The standard array.
   *
   * @param registryName its registry name
   * @param box          its box facing north (the pole's), in sixteenths
   */
  public BlockAntennaArray(String registryName, double[] box) {
    this(registryName, box, STANDARD_RANGE_BASE, STANDARD_RANGE_PER_BLOCK, STANDARD_RANGE_CAP);
  }

  /**
   * An array of any size: the large and extra large arrays are this class with a bigger model
   * and a longer reach. In a world 256 blocks high a site stands at most 191 above sea level, so
   * a bigger array reaches further through its base and its climb, not only its ceiling.
   *
   * @param registryName  its registry name
   * @param box           its box facing north (the pole's), in sixteenths
   * @param rangeBase     its reach as a radio repeater at sea level, in blocks
   * @param rangePerBlock what it gains for every block it stands above sea level
   * @param rangeCap      the ceiling on its range, in blocks
   */
  public BlockAntennaArray(String registryName, double[] box, int rangeBase, int rangePerBlock,
      int rangeCap) {
    super(registryName, box);
    this.rangeBase = rangeBase;
    this.rangePerBlock = rangePerBlock;
    this.rangeCap = rangeCap;
    setDefaultState(getDefaultState().withProperty(TOP, true));
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, TOP);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    Block above = world.getBlockState(pos.up()).getBlock();
    return super.getActualState(state, world, pos).withProperty(TOP,
        !(above instanceof BlockTowerColumn) && !(above instanceof BlockAntennaArray));
  }

  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.SOLID;
  }

  /**
   * A two-way radio repeater (monopole antenna array: a macro site, reaching furthest; the
   * bigger arrays further still).
   */
  @Override
  public int getRepeaterRange(World world, BlockPos pos) {
    return TelecomRepeaters.range(pos, rangeBase, rangePerBlock, rangeCap);
  }

  @Override
  public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    super.onBlockAdded(world, pos, state);
    TelecomRepeaters.added(this, world, pos);
  }

  @Override
  public void breakBlock(World world, BlockPos pos, IBlockState state) {
    TelecomRepeaters.broken(world, pos);
    super.breakBlock(world, pos, state);
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY,
      float hitZ) {
    return TelecomRepeaters.activated(this, world, pos, player, hand)
        || super.onBlockActivated(world, pos, state, player, hand, facing, hitX, hitY, hitZ);
  }
}
