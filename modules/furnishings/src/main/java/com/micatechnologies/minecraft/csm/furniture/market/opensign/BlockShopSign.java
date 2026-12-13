package com.micatechnologies.minecraft.csm.furniture.market.opensign;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.ICsmCentredThinWall;
import com.micatechnologies.minecraft.csm.codeutils.ICsmDoorCard;
import com.micatechnologies.minecraft.csm.codeutils.ICsmDoorLeaf;
import com.micatechnologies.minecraft.csm.codeutils.ICsmDoorLeaf.DoorLeafPose;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import com.micatechnologies.minecraft.csm.furniture.residential.SurfaceRest;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockPane;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.statemap.StateMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A shop window sign (#423): a neon or LED OPEN sign, a flip OPEN/CLOSED card or a store hours
 * card, in one of its {@link ShopSignMount mounts}.
 *
 * <p><b>Switching.</b> A neon or LED sign is lit or dark; a click switches it, and so does a
 * redstone signal changing (powered lights it, unpowered puts it out), so a switch or a daylight
 * sensor can run it and a click still overrides it until the signal next changes. A flip card is
 * turned the same way (powered shows OPEN). {@link #POWERED} remembers the last signal, so only a
 * change acts; it draws nothing, and the state mapper leaves it out of the model.</p>
 *
 * <p><b>On a door.</b> A card placed against a glazed door's glass ({@link ICsmDoorLeaf}) becomes
 * the door mount: its own block in the cell in front of the door, drawing nothing itself. Its tile
 * entity's renderer asks the door where its leaf is and draws the card's against-glass model
 * there, so it swings with the door ({@link TileEntityShopDoorCardRenderer}). Its box is the card's
 * too, so a click on the card from its side flips it rather than opening the door.</p>
 *
 * @since 2026.12
 */
public class BlockShopSign extends AbstractBlockRotatableNSEW
    implements ICsmTileEntityProvider, ICsmDoorCard {

  /** A neon or LED sign is lit. */
  public static final PropertyBool LIT = PropertyBool.create("lit");
  /** A flip card shows CLOSED to its front. */
  public static final PropertyBool CLOSED = PropertyBool.create("closed");
  /** The redstone signal last seen. Not drawn. */
  public static final PropertyBool POWERED = PropertyBool.create("powered");
  /** A sign against a pane reaches across to the pane's centre plane. Read, never stored. */
  public static final PropertyBool PANE = PropertyBool.create("pane");
  /** What a standing sign stands on. Read, never stored. */
  public static final PropertyEnum<SurfaceRest> REST =
      PropertyEnum.create("rest", SurfaceRest.class);

  /** How far a sign against a pane reaches toward it: the pane's centre plane, less its half. */
  public static final double PANE_REACH_PX = 7.0;

  private static final ThreadLocal<Object[]> PENDING = new ThreadLocal<>();

  private final String base;
  private final ShopSignKind kind;
  private final ShopSignMount mount;
  private final int light;
  private final AxisAlignedBB box;

  /**
   * @param registryName this mount's registry name: the standing sign's, plus the mount's suffix
   * @param kind  what it does
   * @param mount where it is fixed
   * @param light the light it gives when lit (a lit sign)
   * @param box   its box in north-facing model space, pixels; for the door mount, the card's box
   *              against glass
   */
  public BlockShopSign(String registryName, ShopSignKind kind, ShopSignMount mount, int light,
      int[] box) {
    super(stash(registryName, kind, mount),
        kind == ShopSignKind.LIT ? SoundType.GLASS : SoundType.CLOTH, "pickaxe", 0, 0.5F, 1.0F,
        0.0F, 0, false);
    this.base = registryName.substring(0, registryName.length() - mount.suffix().length());
    this.kind = kind;
    this.mount = mount;
    this.light = light;
    this.box = new AxisAlignedBB(box[0] / 16.0, box[1] / 16.0, box[2] / 16.0, box[3] / 16.0,
        box[4] / 16.0, box[5] / 16.0);
    PENDING.remove();
    IBlockState state = blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH);
    if (kind.changes()) {
      state = state.withProperty(toggle(), kind == ShopSignKind.LIT)
          .withProperty(POWERED, false);
    }
    setDefaultState(state);
  }

  private static Material stash(String registryName, ShopSignKind kind, ShopSignMount mount) {
    if (!registryName.endsWith(mount.suffix())) {
      throw new IllegalArgumentException(registryName + " lacks its mount's suffix " + mount);
    }
    PENDING.set(new Object[]{registryName, kind, mount});
    return kind == ShopSignKind.LIT ? Material.GLASS : Material.CIRCUITS;
  }

  @Override
  public String getBlockRegistryName() {
    return base != null ? base + mount.suffix() : (String) PENDING.get()[0];
  }

  /** The kind, also while the base constructor is still running (it reads the states). */
  private ShopSignKind kind() {
    return kind != null ? kind : (ShopSignKind) PENDING.get()[1];
  }

  private ShopSignMount mount() {
    return mount != null ? mount : (ShopSignMount) PENDING.get()[2];
  }

  public ShopSignKind getKind() {
    return kind;
  }

  public ShopSignMount getMount() {
    return mount;
  }

  /** The property a click and redstone change: lit, or which side of the card is to the front. */
  private PropertyBool toggle() {
    return kind() == ShopSignKind.LIT ? LIT : CLOSED;
  }

  // --- state ----------------------------------------------------------------------------------

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    List<IProperty<?>> props = new ArrayList<>();
    props.add(FACING);
    if (kind().changes()) {
      props.add(toggle());
      props.add(POWERED);
    }
    if (mount() == ShopSignMount.STAND) {
      props.add(REST);
    } else if (mount() == ShopSignMount.GLASS) {
      props.add(PANE);
    }
    return new CsmBlockStateContainer(this, props.toArray(new IProperty<?>[0]));
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    IBlockState state = getDefaultState().withProperty(FACING,
        EnumFacing.byHorizontalIndex(meta & 3));
    if (kind().changes()) {
      state = state.withProperty(toggle(), (meta & 4) != 0).withProperty(POWERED, (meta & 8) != 0);
    }
    return state;
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    int meta = state.getValue(FACING).getHorizontalIndex();
    if (kind().changes()) {
      meta |= (state.getValue(toggle()) ? 4 : 0) | (state.getValue(POWERED) ? 8 : 0);
    }
    return meta;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    if (mount == ShopSignMount.STAND) {
      return state.withProperty(REST, SurfaceRest.under(world, pos));
    }
    if (mount == ShopSignMount.GLASS) {
      return state.withProperty(PANE, pane(world, pos.offset(state.getValue(FACING))));
    }
    return state;
  }

  /** Whether the block at {@code pos} is a pane on its cell's centre plane. */
  static boolean pane(IBlockAccess world, BlockPos pos) {
    IBlockState s = world.getBlockState(pos);
    Block b = s.getBlock();
    return b instanceof BlockPane
        || b instanceof ICsmCentredThinWall
        && ((ICsmCentredThinWall) b).isCentredThinWall(s, world, pos);
  }

  /** Whether the block at {@code pos} is glass a sign is read through: a sign faces into it. */
  static boolean glassLike(IBlockAccess world, BlockPos pos) {
    IBlockState s = world.getBlockState(pos);
    return s.getMaterial() == Material.GLASS || pane(world, pos);
  }

  @Override
  @SideOnly(Side.CLIENT)
  public void registerModels() {
    super.registerModels();
    if (mount == ShopSignMount.DOOR) {
      // Drawn only by its renderer: every state is the one empty model.
      ModelLoader.setCustomStateMapper(this, new StateMap.Builder()
          .ignore(getBlockState().getProperties().toArray(new IProperty<?>[0])).build());
    } else if (kind.changes()) {
      ModelLoader.setCustomStateMapper(this, new StateMap.Builder().ignore(POWERED).build());
    }
  }

  // --- placing ----------------------------------------------------------------------------------

  /**
   * Picks the mount from the face clicked: a top stands it, an underside hangs it, a side puts
   * it against that block -- facing into glass, out from a wall, or, for a card, onto a glazed
   * door's leaf.
   */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing face, float hitX,
      float hitY, float hitZ, int meta, EntityLivingBase placer) {
    ShopSignMount m = ShopSignMount.forFace(face);
    EnumFacing facing = placer.getHorizontalFacing().getOpposite();
    if (m == ShopSignMount.GLASS) {
      BlockPos behind = pos.offset(face.getOpposite());
      if (kind.card() && leafAt(world, behind) != null) {
        m = ShopSignMount.DOOR;
        facing = face.getOpposite();
      } else if (glassLike(world, behind)) {
        facing = face.getOpposite();
      } else {
        m = ShopSignMount.WALL;
        facing = face;
      }
    }
    BlockShopSign target = sibling(m);
    if (target == null) {
      target = this;
    }
    return target.getDefaultState().withProperty(FACING, facing);
  }

  /** This sign in another mount, or null if it has none. */
  @Nullable
  public BlockShopSign sibling(ShopSignMount m) {
    if (m == mount) {
      return this;
    }
    Block b = Block.REGISTRY.getObject(new ResourceLocation("csm", base + m.suffix()));
    return b instanceof BlockShopSign ? (BlockShopSign) b : null;
  }

  /** The leaf of a glazed door at {@code pos} that takes a card, or null. */
  @Nullable
  static DoorLeafPose leafAt(IBlockAccess world, BlockPos pos) {
    return leafAt(world, pos, 0F);
  }

  @Nullable
  static DoorLeafPose leafAt(IBlockAccess world, BlockPos pos, float partialTicks) {
    Block b = world.getBlockState(pos).getBlock();
    return b instanceof ICsmDoorLeaf ? ((ICsmDoorLeaf) b).leafPose(world, pos, partialTicks) : null;
  }

  /** Whether what holds this sign up is still there. */
  private boolean supported(World world, BlockPos pos, IBlockState state) {
    switch (mount) {
      case STAND:
        return !world.isAirBlock(pos.down());
      case HANG:
        return !world.isAirBlock(pos.up());
      case DOOR:
        return leafAt(world, pos.offset(state.getValue(FACING))) != null;
      default:
        return !world.isAirBlock(pos.offset(mount == ShopSignMount.GLASS
            ? state.getValue(FACING) : state.getValue(FACING).getOpposite()));
    }
  }

  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    if (world.isRemote) {
      return;
    }
    if (!supported(world, pos, state)) {
      dropBlockAsItem(world, pos, state, 0);
      world.setBlockToAir(pos);
      return;
    }
    if (kind.changes()) {
      boolean powered = world.isBlockPowered(pos);
      if (powered != state.getValue(POWERED)) {
        // A flip card shows OPEN while powered; a lit sign is lit while powered.
        boolean value = kind == ShopSignKind.LIT ? powered : !powered;
        world.setBlockState(pos, state.withProperty(POWERED, powered)
            .withProperty(toggle(), value), 3);
      }
    }
  }

  // --- using ------------------------------------------------------------------------------------

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (!kind.changes() || player.isSneaking() || hand != EnumHand.MAIN_HAND) {
      return false;
    }
    if (!world.isRemote) {
      world.setBlockState(pos, state.cycleProperty(toggle()), 3);
      world.playSound(null, pos, kind == ShopSignKind.LIT ? SoundEvents.BLOCK_LEVER_CLICK
              : SoundEvents.ENTITY_ITEMFRAME_ROTATE_ITEM, SoundCategory.BLOCKS, 0.4F,
          kind == ShopSignKind.LIT ? 1.4F : 1.0F);
    }
    return true;
  }

  @Override
  @SuppressWarnings("deprecation")
  public int getLightValue(@Nonnull IBlockState state) {
    return kind == ShopSignKind.LIT && state.getValue(LIT) ? light : 0;
  }

  @Override
  public int getLightValue(@Nonnull IBlockState state, IBlockAccess world, @Nonnull BlockPos pos) {
    return getLightValue(state);
  }

  // --- drops ------------------------------------------------------------------------------------

  /** The standing sign, which is the item for every mount. */
  private Block standing() {
    BlockShopSign s = sibling(ShopSignMount.STAND);
    return s != null ? s : this;
  }

  @Override
  @Nonnull
  public Item getItemDropped(IBlockState state, Random rand, int fortune) {
    return Item.getItemFromBlock(standing());
  }

  @Override
  public int damageDropped(IBlockState state) {
    return 0;
  }

  @Override
  @Nonnull
  public ItemStack getPickBlock(@Nonnull IBlockState state, RayTraceResult target,
      @Nonnull World world, @Nonnull BlockPos pos, EntityPlayer player) {
    return new ItemStack(standing());
  }

  // --- shape ------------------------------------------------------------------------------------

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    if (state.getPropertyKeys().contains(REST)) {
      return box.offset(0, -state.getValue(REST).getDrop() / 16.0, 0);
    }
    if (state.getPropertyKeys().contains(PANE) && state.getValue(PANE)) {
      return box.offset(0, 0, -PANE_REACH_PX / 16.0);
    }
    return box;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public AxisAlignedBB getBoundingBox(@Nonnull IBlockState state, @Nonnull IBlockAccess source,
      @Nonnull BlockPos pos) {
    if (mount != ShopSignMount.DOOR) {
      return super.getBoundingBox(state, source, pos);
    }
    IBlockState here = source.getBlockState(pos);
    EnumFacing toward = (here.getBlock() == this ? here : state).getValue(FACING);
    BlockPos doorPos = pos.offset(toward);
    DoorLeafPose pose = leafAt(source, doorPos);
    if (pose == null) {
      return box;
    }
    double[][] corners = cardCorners(pose, toward);
    double x0 = 9, y0 = 9, z0 = 9, x1 = -9, y1 = -9, z1 = -9;
    for (double[] c : corners) {
      double[] p = pose.apply(c[0], c[1], c[2]);
      // From the door's cell to this one.
      double x = p[0] + toward.getXOffset();
      double z = p[2] + toward.getZOffset();
      x0 = Math.min(x0, x);
      x1 = Math.max(x1, x);
      y0 = Math.min(y0, p[1]);
      y1 = Math.max(y1, p[1]);
      z0 = Math.min(z0, z);
      z1 = Math.max(z1, z);
    }
    return new AxisAlignedBB(x0, y0, z0, x1, y1, z1);
  }

  /**
   * The corners of the card's box on the shut leaf, in the door's model space (blocks): the
   * against-glass box, turned to face out through the leaf and laid on the leaf's face on this
   * card's side.
   */
  double[][] cardCorners(DoorLeafPose pose, EnumFacing toward) {
    double[][] out = new double[8][];
    int i = 0;
    for (int xi = 0; xi < 2; xi++) {
      for (int yi = 0; yi < 2; yi++) {
        for (int zi = 0; zi < 2; zi++) {
          double x = xi == 0 ? box.minX : box.maxX;
          double y = yi == 0 ? box.minY : box.maxY;
          double z = zi == 0 ? box.minZ : box.maxZ;
          out[i++] = onLeaf(pose, toward, x, y, z);
        }
      }
    }
    return out;
  }

  /**
   * Carries a point of the against-glass model (north-facing, glass at z 0) onto the leaf: on the
   * inside face a card faces south (out through the leaf), on the outside face north.
   *
   * @return the point in the door's model space
   */
  static double[] onLeaf(DoorLeafPose pose, EnumFacing toward, double x, double y, double z) {
    if (inside(pose, toward)) {
      // Turned half round: x mirrored, glass plane z 0 to the leaf's inside face, card north.
      return new double[]{pose.centreX - (x - 0.5), y, pose.insideZ - z};
    }
    return new double[]{pose.centreX + (x - 0.5), y, pose.outsideZ + z};
  }

  /** Whether a card whose door lies {@code toward} hangs on the door's inside. */
  static boolean inside(DoorLeafPose pose, EnumFacing toward) {
    return toward == pose.facing.getOpposite();
  }

  @Override
  @SuppressWarnings("deprecation")
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world,
      BlockPos pos) {
    return mount == ShopSignMount.STAND ? super.getCollisionBoundingBox(state, world, pos)
        : NULL_AABB;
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
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(@Nonnull IBlockAccess world, @Nonnull IBlockState state,
      @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public EnumBlockRenderType getRenderType(@Nonnull IBlockState state) {
    return mount == ShopSignMount.DOOR ? EnumBlockRenderType.ENTITYBLOCK_ANIMATED
        : super.getRenderType(state);
  }

  // --- the door mount's tile entity -------------------------------------------------------------

  @Override
  public boolean hasTileEntity(IBlockState state) {
    return mount == ShopSignMount.DOOR;
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World worldIn, int meta) {
    return mount == ShopSignMount.DOOR ? new TileEntityShopDoorCard() : null;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityShopDoorCard.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityshopdoorcard";
  }

  /** The against-glass sign whose model the door mount draws on the leaf. */
  @Nullable
  public BlockShopSign glassModel() {
    return sibling(ShopSignMount.GLASS);
  }
}
