package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import com.micatechnologies.minecraft.csm.transit.TransitSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Every conveyor cell: belts one and two wide, corners, inclines and declines, vertical lifts,
 * the end stop, merge, splitter, diverter, screening machine and the carousel feed head. Which
 * one a block is is its {@link ConveyorType}.
 *
 * <p>State: {@code facing} (the way items go), {@code stopped} and {@code reversed} in metadata
 * ({@code facing | stopped << 2 | reversed << 3}), set by its line ({@link ConveyorLines}) and read
 * by the client to predict items; and {@code sides} in actual state, which only the model reads
 * ({@link ConveyorSides}). The blockstates are multipart, so the 96 states share a handful of
 * models.</p>
 *
 * <p>Items ride as entities and the block moves them ({@link ConveyorTransport}). Clicking with an
 * empty hand while sneaking cycles the cell's redstone mode ({@link ConveyorRedstoneMode}); a
 * plain click on a diverter or screening machine opens its filter.</p>
 *
 * @since 2026.12
 */
public class BlockConveyor extends AbstractBlock implements ICsmTileEntityProvider,
    IConveyorBlock {

  public static final PropertyDirection FACING = BlockHorizontal.FACING;
  public static final PropertyBool STOPPED = PropertyBool.create("stopped");
  public static final PropertyBool REVERSED = PropertyBool.create("reversed");
  public static final PropertyEnum<ConveyorSides> SIDES =
      PropertyEnum.create("sides", ConveyorSides.class);

  /** The filter GUI's id (global across CSM). */
  public static final int GUI_ID = 83;
  /** The tag printer's and tag reader's GUI. */
  public static final int TAG_GUI_ID = 85;

  private static final AxisAlignedBB FLAT = new AxisAlignedBB(0, 0, 0, 1, 0.5, 1);
  private static final AxisAlignedBB OVERHEAD = new AxisAlignedBB(0, 0.3125, 0, 1, 0.5, 1);
  private static final AxisAlignedBB OVERHEAD_SELECT = new AxisAlignedBB(0, 0.3125, 0, 1, 1, 1);
  private static final AxisAlignedBB FULL = new AxisAlignedBB(0, 0, 0, 1, 1, 1);

  private static final ThreadLocal<Object[]> PENDING = new ThreadLocal<>();

  private final String registryName;
  private final ConveyorType type;

  /**
   * A conveyor cell.
   *
   * @param registryName its registry name
   * @param type         what it is
   */
  public BlockConveyor(String registryName, ConveyorType type) {
    super(stash(registryName, type), SoundType.METAL, "pickaxe", 1, 2.0F, 8.0F, 0F, 0);
    this.registryName = registryName;
    this.type = type;
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
        .withProperty(STOPPED, false).withProperty(REVERSED, false)
        .withProperty(SIDES, ConveyorSides.NONE));
    PENDING.remove();
  }

  private static Material stash(String registryName, ConveyorType type) {
    PENDING.set(new Object[]{registryName, type});
    return Material.IRON;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : (String) PENDING.get()[0];
  }

  public ConveyorType getType() {
    return type != null ? type : (ConveyorType) PENDING.get()[1];
  }

  @Override
  protected ItemBlock createItemBlock() {
    return getType().ramp ? new ItemBlockConveyorRamp(this) : new ItemBlock(this);
  }

  // ---------------------------------------------------------------------------------------------
  // State
  // ---------------------------------------------------------------------------------------------

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, STOPPED, REVERSED, SIDES);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
        .withProperty(STOPPED, (meta & 4) != 0).withProperty(REVERSED, (meta & 8) != 0);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() | (state.getValue(STOPPED) ? 4 : 0)
        | (state.getValue(REVERSED) ? 8 : 0);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateForPlacement(@Nonnull World world, @Nonnull BlockPos pos,
      @Nonnull EnumFacing facing, float hitX, float hitY, float hitZ, int meta,
      @Nonnull EntityLivingBase placer) {
    return getDefaultState().withProperty(FACING, placer.getHorizontalFacing());
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    EnumFacing facing = state.getValue(FACING);
    ConveyorType t = getType();
    boolean left;
    boolean right;
    // drawn from the forward direction only (outputs() ignores reversed), so a turn stays a turn
    // when its line runs backwards
    if (t.isLift()) {
      return state.withProperty(SIDES, ConveyorSides.shaft(
          sameShaft(world, pos.down(), state), sameShaft(world, pos.up(), state)));
    }
    if (t.turnsCorners()) {
      left = feeds(world, pos.offset(facing.rotateYCCW()), pos);
      right = feeds(world, pos.offset(facing.rotateY()), pos);
      if (left != right) {
        // a turn, or a side feed joining a line that goes on behind
        return state.withProperty(SIDES, ConveyorSides.of(left, right,
            feeds(world, pos.offset(facing.getOpposite()), pos)));
      }
    } else if (t == ConveyorType.MERGE) {
      left = feeds(world, pos.offset(facing.rotateYCCW()), pos);
      right = feeds(world, pos.offset(facing.rotateY()), pos);
    } else if (t.isWide()) {
      left = joins(world, t, facing, facing.rotateYCCW(), pos);
      right = joins(world, t, facing, facing.rotateY(), pos);
    } else {
      left = false;
      right = false;
    }
    return state.withProperty(SIDES, ConveyorSides.of(left, right));
  }

  /** Whether the conveyor at {@code from} passes items into {@code to}. */
  static boolean feeds(IBlockAccess world, BlockPos from, BlockPos to) {
    IBlockState other = world.getBlockState(from);
    if (!(other.getBlock() instanceof IConveyorBlock)) {
      return false;
    }
    List<BlockPos> outs = new ArrayList<>(3);
    ((IConveyorBlock) other.getBlock()).outputs(from, other, outs);
    return outs.contains(to);
  }

  /** Whether the wide piece beside {@code pos}, toward {@code side}, joins it with no rail. */
  private static boolean joins(IBlockAccess world, ConveyorType type, EnumFacing facing,
      EnumFacing side, BlockPos pos) {
    IBlockState other = world.getBlockState(pos.offset(side));
    if (!(other.getBlock() instanceof BlockConveyor)) {
      return false;
    }
    ConveyorType otherType = ((BlockConveyor) other.getBlock()).getType();
    return ConveyorSides.joinsLane(type, facing, otherType, other.getValue(FACING), side);
  }

  /** Whether the block at {@code at} is the same shaft piece, facing the same way. */
  private static boolean sameShaft(IBlockAccess world, BlockPos at, IBlockState state) {
    IBlockState other = world.getBlockState(at);
    return other.getBlock() == state.getBlock()
        && other.getValue(FACING) == state.getValue(FACING);
  }

  // ---------------------------------------------------------------------------------------------
  // IConveyorBlock
  // ---------------------------------------------------------------------------------------------

  @Nullable
  @Override
  public ConveyorCell describe(IBlockAccess world, BlockPos pos, IBlockState state) {
    if (state.getBlock() != this) {
      return null;
    }
    int facing = state.getValue(FACING).getHorizontalIndex();
    boolean reversed = state.getValue(REVERSED);
    ConveyorType t = getType();
    int reverseExit = ConveyorDirs.opposite(facing);
    if (reversed && !t.ramp && !t.isLift()) {
      reverseExit = feedSide(world, pos, state.getValue(FACING));
    }
    ConveyorRouter router = null;
    if (t.isRouter()) {
      TileEntity te = world.getTileEntity(pos);
      if (te instanceof TileEntityConveyorRouter) {
        TileEntityConveyorRouter r = (TileEntityConveyorRouter) te;
        // a gate or reader fires on its own redstone: every item goes off while it is powered
        r.getDiverter().setForced(t.ownsRedstone() && r.isPowered());
        router = r.routerFor(t);
      }
    }
    ConveyorCell cell = t.describe(facing, state.getValue(STOPPED), reversed, reverseExit,
        router);
    if (t == ConveyorType.ACCUMULATION && world instanceof World && ConveyorDirs.valid(cell.exit)
        && !cell.stopped) {
      World w = (World) world;
      TileEntity te = world.getTileEntity(pos);
      ConveyorRedstoneMode mode = te instanceof TileEntityConveyor
          ? ((TileEntityConveyor) te).getMode() : ConveyorRedstoneMode.STOP;
      int ax = pos.getX() + ConveyorDirs.dx(cell.exit);
      int az = pos.getZ() + ConveyorDirs.dz(cell.exit);
      boolean ahead = ConveyorSensors.occupied(w, BeltItem.pack(ax, pos.getY(), az));
      if (ConveyorAccumulation.holds(ahead, mode, w.isBlockPowered(pos))) {
        cell = new ConveyorCell(cell.kind, cell.exit, cell.base, cell.rise, false, cell.centring,
            true, cell.carriesLiving, null, false);
      }
    }
    return cell;
  }

  @Override
  public boolean votes(IBlockState state) {
    return !getType().ownsRedstone() && !getType().isUnpowered();
  }

  @Override
  public boolean drivenByLine(IBlockState state) {
    return !getType().isUnpowered();
  }

  /** Where a cell running backwards sends items: back to the conveyor that feeds it. */
  private static int feedSide(IBlockAccess world, BlockPos pos, EnumFacing facing) {
    if (feeds(world, pos.offset(facing.getOpposite()), pos)) {
      return facing.getOpposite().getHorizontalIndex();
    }
    if (feeds(world, pos.offset(facing.rotateYCCW()), pos)) {
      return facing.rotateYCCW().getHorizontalIndex();
    }
    if (feeds(world, pos.offset(facing.rotateY()), pos)) {
      return facing.rotateY().getHorizontalIndex();
    }
    return facing.getOpposite().getHorizontalIndex();
  }

  @Override
  public void outputs(BlockPos pos, IBlockState state, List<BlockPos> out) {
    EnumFacing f = state.getValue(FACING);
    ConveyorType t = getType();
    BlockPos ahead = pos.offset(f);
    if (t.ramp) {
      out.add(ahead.up(t.rampNextDy()));
    } else if (t == ConveyorType.LIFT_UP) {
      out.add(pos.up());
      out.add(ahead);
    } else if (t == ConveyorType.LIFT_DOWN || t == ConveyorType.CHUTE) {
      out.add(pos.down());
      out.add(ahead);
    } else if (t.isRouter()) {
      out.add(ahead);
      out.add(pos.offset(f.rotateYCCW()));
      out.add(pos.offset(f.rotateY()));
    } else {
      out.add(ahead);
    }
  }

  @Override
  public void peers(BlockPos pos, IBlockState state, List<BlockPos> out) {
    if (getType().isWide()) {
      EnumFacing f = state.getValue(FACING);
      out.add(pos.offset(f.rotateYCCW()));
      out.add(pos.offset(f.rotateY()));
    }
  }

  @Override
  public ConveyorStartSequence.Motion motionOf(IBlockState state) {
    if (state.getValue(STOPPED)) {
      return ConveyorStartSequence.Motion.STOPPED;
    }
    return state.getValue(REVERSED) ? ConveyorStartSequence.Motion.REVERSE
        : ConveyorStartSequence.Motion.FORWARD;
  }

  @Override
  public IBlockState withMotion(IBlockState state, ConveyorStartSequence.Motion motion) {
    if (getType().isUnpowered()) {
      return state;   // no motor: it runs whatever its line does
    }
    boolean stopped = motion == ConveyorStartSequence.Motion.STOPPED;
    boolean reversed = motion == ConveyorStartSequence.Motion.REVERSE;
    return state.withProperty(STOPPED, stopped).withProperty(REVERSED, reversed);
  }

  // ---------------------------------------------------------------------------------------------
  // Items and entities
  // ---------------------------------------------------------------------------------------------

  @Override
  public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity entity) {
    ConveyorTransport.onEntity(world, pos, state, entity);
  }

  /**
   * The same slope piece run the other way: an incline's first piece (0.5 up to 1.0) turned
   * round is a decline's second piece (1.0 down to 0.5), and so on, so a hill turned piece by
   * piece keeps its shape.
   */
  private String rampPartnerName() {
    String n = registryName;
    boolean second = n.endsWith("_b");
    String base = second ? n.substring(0, n.length() - 2) : n;
    String other = base.contains("incline") ? base.replace("incline", "decline")
        : base.replace("decline", "incline");
    return second ? other : other + "_b";
  }

  /** A routing cell routed an item (server): the splitter saves its turn, the scanner alarms. */
  void onRouted(World world, BlockPos pos, int exit, int straight) {
    TileEntity te = world.getTileEntity(pos);
    if (te instanceof TileEntityConveyorRouter) {
      ((TileEntityConveyorRouter) te).routed();
      if (getType() == ConveyorType.SCREENING && exit != straight) {
        ((TileEntityConveyorRouter) te).alarm(world.getTotalWorldTime());
        world.playSound(null, pos, TransitSounds.VALIDATOR_DENY.getSoundEvent(),
            SoundCategory.BLOCKS, 0.8F, 0.8F);
        world.updateComparatorOutputLevel(pos, this);
        world.scheduleUpdate(pos, this, TileEntityConveyorRouter.ALARM_TICKS + 1);
      }
    }
  }

  @Override
  public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
    if (getType() == ConveyorType.SCREENING) {
      world.updateComparatorOutputLevel(pos, this);
    }
  }

  @Override
  @SuppressWarnings("deprecation")
  public boolean hasComparatorInputOverride(IBlockState state) {
    return getType() == ConveyorType.SCREENING;
  }

  @Override
  @SuppressWarnings("deprecation")
  public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
    TileEntity te = world.getTileEntity(pos);
    return te instanceof TileEntityConveyorRouter
        && ((TileEntityConveyorRouter) te).isAlarming(world.getTotalWorldTime()) ? 15 : 0;
  }

  // ---------------------------------------------------------------------------------------------
  // Lines: power, placing and breaking
  // ---------------------------------------------------------------------------------------------

  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    if (world.isRemote) {
      return;
    }
    TileEntity te = world.getTileEntity(pos);
    // the power is recorded either way: gates and readers fire on it, but only a cell whose power
    // counts toward its line's can change what the line does
    if (te instanceof TileEntityConveyor
        && ((TileEntityConveyor) te).updatePowered(world.isBlockPowered(pos)) && votes(state)) {
      ConveyorLines.request(world, pos);
    }
  }

  @Override
  public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    super.onBlockAdded(world, pos, state);
    if (!world.isRemote) {
      TileEntity te = world.getTileEntity(pos);
      if (te instanceof TileEntityConveyor) {
        ((TileEntityConveyor) te).updatePowered(world.isBlockPowered(pos));
      }
      ConveyorLines.requestAround(world, pos);
    }
  }

  @Override
  public void breakBlock(World world, BlockPos pos, IBlockState state) {
    super.breakBlock(world, pos, state);
    // the items on it are entities: they stay where they are and fall
    if (!world.isRemote) {
      ConveyorLines.requestAround(world, pos);
    }
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (hand != EnumHand.MAIN_HAND) {
      return false;
    }
    ItemStack held = player.getHeldItem(hand);
    if (!held.isEmpty() && held.getItem() == Items.REDSTONE && !player.isSneaking()) {
      // redstone dust in hand: how this cell answers redstone
      if (!world.isRemote && player.capabilities.allowEdit) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityConveyor) {
          TileEntityConveyor conveyor = (TileEntityConveyor) te;
          conveyor.setMode(conveyor.getMode().next());
          player.sendStatusMessage(new TextComponentTranslation(
              "csm.conveyor.mode." + conveyor.getMode().key), true);
          ConveyorLines.request(world, pos);
        }
      }
      return true;
    }
    if (!held.isEmpty() && getType() == ConveyorType.TAG_PRINTER && !player.isSneaking()) {
      // a bag in hand: print its tag at the desk
      if (!world.isRemote) {
        TileEntity te = world.getTileEntity(pos);
        String code = te instanceof TileEntityConveyorRouter
            ? ((TileEntityConveyorRouter) te).getPrintCode() : "";
        if (code.isEmpty()) {
          player.sendStatusMessage(new TextComponentTranslation("csm.conveyor.tag.none"), true);
        } else {
          player.setHeldItem(hand, BagTags.print(held, code));
          player.sendStatusMessage(new TextComponentTranslation("csm.conveyor.tag.printed",
              code), true);
          world.playSound(null, pos, TransitSounds.KIOSK_PRINT.getSoundEvent(),
              SoundCategory.BLOCKS, 0.6F, 1.2F);
        }
      }
      return true;
    }
    if (!held.isEmpty()) {
      return false;
    }
    if (player.isSneaking()) {
      // turn the piece round: it runs the other way for good (its line's reverse still works)
      if (!world.isRemote && player.capabilities.allowEdit) {
        TileEntity before = world.getTileEntity(pos);
        IBlockState turned = state.withProperty(FACING, state.getValue(FACING).getOpposite());
        if (getType().ramp) {
          // a slope turned round is the other slope: an incline becomes a decline
          Block other = CsmRegistry.getBlock(rampPartnerName());
          if (other instanceof BlockConveyor) {
            turned = other.getDefaultState().withProperty(FACING,
                    state.getValue(FACING).getOpposite())
                .withProperty(STOPPED, state.getValue(STOPPED))
                .withProperty(REVERSED, state.getValue(REVERSED));
          }
        }
        world.setBlockState(pos, turned, 3);
        TileEntity after = world.getTileEntity(pos);
        if (after != before && before instanceof TileEntityConveyor
            && after instanceof TileEntityConveyor) {
          // the other slope is another block, with a tile entity of its own
          ((TileEntityConveyor) after).setMode(((TileEntityConveyor) before).getMode());
        }
        player.sendStatusMessage(new TextComponentTranslation("csm.conveyor.turned"), true);
        ConveyorLines.requestAround(world, pos);
      }
      return true;
    }
    if (getType().hasFilter()) {
      if (world.isRemote) {
        player.openGui(Csm.instance, GUI_ID, world, pos.getX(), pos.getY(), pos.getZ());
      }
      return true;
    }
    if (getType() == ConveyorType.TAG_PRINTER || getType() == ConveyorType.TAG_READER) {
      if (world.isRemote) {
        player.openGui(Csm.instance, TAG_GUI_ID, world, pos.getX(), pos.getY(), pos.getZ());
      }
      return true;
    }
    return false;
  }

  // ---------------------------------------------------------------------------------------------
  // Shape
  // ---------------------------------------------------------------------------------------------

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    ConveyorType t = getType();
    if (t == ConveyorType.BELT_OVERHEAD) {
      return OVERHEAD_SELECT;
    }
    if (t == ConveyorType.SCREENING || t.isLift()) {
      return FULL;
    }
    if (t.ramp) {
      double top = Math.max(t.rampBase(), t.rampBase() + t.rampRise());
      return new AxisAlignedBB(0, 0, 0, 1, Math.max(0.5, top), 1);
    }
    return FLAT;
  }

  @Nullable
  @Override
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    ConveyorType t = getType();
    if (t == ConveyorType.BELT_OVERHEAD) {
      return OVERHEAD;
    }
    if (t.ramp || t.isLift() || t == ConveyorType.SCREENING) {
      return NULL_AABB;   // addCollisionBoxToList gives the steps, the panel and the tunnel
    }
    return FLAT;
  }

  @Override
  @SuppressWarnings("deprecation")
  public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos,
      AxisAlignedBB entityBox, List<AxisAlignedBB> boxes, @Nullable Entity entity,
      boolean isActualState) {
    // ConveyorCollision: none of them may reach into an item the belt carries
    for (AxisAlignedBB b : ConveyorCollision.boxes(getType(), state.getValue(FACING))) {
      addCollisionBoxToList(pos, entityBox, boxes, b);
    }
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return face == EnumFacing.DOWN && getType() != ConveyorType.BELT_OVERHEAD
        ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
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
    return false;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }

  // ---------------------------------------------------------------------------------------------
  // Drops: a ramp's second piece is the incline's item
  // ---------------------------------------------------------------------------------------------

  /** The block whose item this one drops: itself, or for a second ramp piece its first. */
  private Block dropBlock() {
    ConveyorType t = getType();
    if (t.ramp && t.isSecondPiece()) {
      Block first = CsmRegistry.getBlock(ItemBlockConveyorRamp.firstPieceName(registryName));
      if (first != null) {
        return first;
      }
    }
    return this;
  }

  @Override
  @Nonnull
  public Item getItemDropped(IBlockState state, Random rand, int fortune) {
    return Item.getItemFromBlock(dropBlock());
  }

  @Override
  public int damageDropped(IBlockState state) {
    return 0;
  }

  @Override
  @Nonnull
  public ItemStack getPickBlock(@Nonnull IBlockState state, RayTraceResult target,
      @Nonnull World world, @Nonnull BlockPos pos, EntityPlayer player) {
    return new ItemStack(dropBlock());
  }

  // ---------------------------------------------------------------------------------------------
  // Tile entity
  // ---------------------------------------------------------------------------------------------

  /** Whether its tile entity is a router's (it routes, or keeps a tag printer's code). */
  private boolean routerTile() {
    return getType().isRouter() || getType() == ConveyorType.TAG_PRINTER;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    if (getType().isGate()) {
      return TileEntityConveyorGate.class;
    }
    return routerTile() ? TileEntityConveyorRouter.class : TileEntityConveyor.class;
  }

  @Override
  public String getTileEntityName() {
    if (getType().isGate()) {
      return "tileentityconveyorgate";
    }
    return routerTile() ? "tileentityconveyorrouter" : "tileentityconveyor";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    if (getType().isGate()) {
      return new TileEntityConveyorGate();
    }
    return routerTile() ? new TileEntityConveyorRouter() : new TileEntityConveyor();
  }

  /** A tag printer prints its code on every item it carries that does not carry it yet. */
  @Override
  public void onCarried(World world, BlockPos pos, EntityItem item) {
    if (getType() != ConveyorType.TAG_PRINTER) {
      return;
    }
    TileEntity te = world.getTileEntity(pos);
    if (!(te instanceof TileEntityConveyorRouter)) {
      return;
    }
    String code = ((TileEntityConveyorRouter) te).getPrintCode();
    ItemStack stack = item.getItem();
    if (!code.isEmpty() && !stack.isEmpty() && !BagTags.printed(stack, code)) {
      item.setItem(BagTags.print(stack, code));
      world.playSound(null, pos, TransitSounds.KIOSK_PRINT.getSoundEvent(), SoundCategory.BLOCKS,
          0.4F, 1.4F);
    }
  }
}
