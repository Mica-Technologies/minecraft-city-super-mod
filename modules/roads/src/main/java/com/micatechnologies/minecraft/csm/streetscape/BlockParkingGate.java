package com.micatechnologies.minecraft.csm.streetscape;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A parking garage's barrier gate (#302): the cabinet, whose striped arm closes the lane to the
 * cabinet's right as a driver facing it sees it. The arm is {@link TileEntityParkingGateRenderer}'s;
 * the rules are {@link TileEntityParkingGate}'s.
 *
 * <ul>
 *   <li>Sneak and right-click with an empty hand: the next mode (automatic, ticket, redstone
 *   only).</li>
 *   <li>Right-click with an empty hand: the next arm length, 3 to 6 blocks.</li>
 * </ul>
 *
 * <p>Both are for whoever placed the gate, or an operator.</p>
 *
 * <p>Stored: the facing (metadata bits 0-1). Whether the arm should be up is the tile entity's
 * ({@link TileEntityParkingGate#isOpen}). It was an {@code open} block property in metadata bit
 * 2 until 2026-10, which no model read: it doubled the baked variants, and every open and close
 * was a block change that rebuilt the client's chunk section, twice for each car. A world saved
 * then still has the bit in its metadata; {@link #getStateFromMeta} ignores it (the facing is
 * the low two bits either way) and the server decides again within five ticks, as it did after
 * any load. Redstone always lifts the arm. The gate gives out no redstone or comparator
 * signal.</p>
 *
 * @since 2026.10
 */
public class BlockParkingGate extends AbstractBlockRotatableNSEW implements ICsmTileEntityProvider {

  private static final AxisAlignedBB BOX = new AxisAlignedBB(3 / 16.0, 0, 4 / 16.0, 13 / 16.0,
      1, 12 / 16.0);

  public BlockParkingGate() {
    super(Material.IRON, SoundType.METAL, "pickaxe", 1, 3.0F, 10.0F, 0F, 0);
  }

  @Override
  public String getBlockRegistryName() {
    return "parking_gate_arm";
  }

  /** The way the arm reaches: the cabinet's right, as a driver facing its front sees it. */
  public static EnumFacing armDirection(IBlockState state) {
    return state.getValue(FACING).rotateYCCW();
  }

  @Nonnull
  @Override
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING);
  }

  /** Metadata is the facing alone: bits 0-1, as before. */
  @Override
  public int getMetaFromState(IBlockState state) {
    return super.getMetaFromState(state);
  }

  /**
   * The facing from bits 0-1. Bit 2 was the old {@code open} property: a world saved before it
   * moved to the tile entity still has it set on a gate that was up, and it is dropped here rather
   * than read through the base class, which would take 4 and 5 for its legacy west and east.
   */
  @Nonnull
  @Override
  public IBlockState getStateFromMeta(int meta) {
    return super.getStateFromMeta(facingMeta(meta));
  }

  /**
   * The facing bits of a gate's metadata, old or new.
   *
   * @param meta the metadata, 0-15
   *
   * @return its facing bits, 0-3
   */
  static int facingMeta(int meta) {
    return meta & 3;
  }

  @Override
  public void onBlockPlacedBy(@Nonnull World world, @Nonnull BlockPos pos,
      @Nonnull IBlockState state, @Nonnull EntityLivingBase placer, @Nonnull ItemStack stack) {
    super.onBlockPlacedBy(world, pos, state, placer, stack);
    TileEntity te = world.getTileEntity(pos);
    if (!world.isRemote && placer instanceof EntityPlayer && te instanceof TileEntityParkingGate) {
      ((TileEntityParkingGate) te).setOwner(placer.getUniqueID());
    }
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (!player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    TileEntity te = world.getTileEntity(pos);
    if (!world.isRemote && te instanceof TileEntityParkingGate) {
      TileEntityParkingGate gate = (TileEntityParkingGate) te;
      if (!gate.mayConfigure(player.getUniqueID(), player.canUseCommand(2, ""))) {
        player.sendStatusMessage(new TextComponentString(
            "Only this gate's owner can change it"), true);
      } else if (player.isSneaking()) {
        TileEntityParkingGate.Mode[] modes = TileEntityParkingGate.Mode.values();
        gate.setMode(modes[(gate.getMode().ordinal() + 1) % modes.length]);
        player.sendStatusMessage(new TextComponentString("Gate: " + gate.getMode().label), true);
      } else {
        int next = gate.getArmLength() + 1;
        gate.setArmLength(next > TileEntityParkingGate.MAX_LENGTH
            ? TileEntityParkingGate.MIN_LENGTH : next);
        player.sendStatusMessage(new TextComponentString(
            "Gate arm: " + gate.getArmLength() + " blocks"), true);
      }
    }
    return true;
  }

  /**
   * Lifts the gate nearest {@code from} within four blocks, for a ticket issued or paid there.
   *
   * @return whether there was a gate to lift
   */
  public static boolean grantNearest(World world, BlockPos from) {
    TileEntityParkingGate best = null;
    double bestDistance = Double.MAX_VALUE;
    for (BlockPos at : BlockPos.getAllInBoxMutable(from.add(-4, -2, -4), from.add(4, 2, 4))) {
      if (world.getBlockState(at).getBlock() instanceof BlockParkingGate) {
        TileEntity te = world.getTileEntity(at);
        double d = at.distanceSq(from);
        if (te instanceof TileEntityParkingGate && d < bestDistance) {
          best = (TileEntityParkingGate) te;
          bestDistance = d;
        }
      }
    }
    if (best != null) {
      best.grant();
    }
    return best != null;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return BOX;
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return true;
  }

  @Nonnull
  @Override
  public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }

  @Override
  public boolean hasTileEntity(IBlockState state) {
    return true;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityParkingGate.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityparkinggate";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityParkingGate();
  }
}
