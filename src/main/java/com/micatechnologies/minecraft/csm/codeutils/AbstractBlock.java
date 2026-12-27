package com.micatechnologies.minecraft.csm.codeutils;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.CsmConstants;
import com.micatechnologies.minecraft.csm.CsmRegistry;
import java.util.Objects;
import java.util.Random;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import mcp.MethodsReturnNonnullByDefault;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.jetbrains.annotations.NotNull;

/**
 * Abstract block class which provides common methods and properties for all blocks in this mod.
 *
 * @version 1.0
 * @see Block
 * @since 2023.3
 */
@MethodsReturnNonnullByDefault
public abstract class AbstractBlock extends Block implements IHasModel, ICsmBlock {

  private static final CsmPending<String> NAME = new CsmPending<>();

  /** The name given to the constructor; {@code null} for a class that names itself. */
  @Nullable
  private final String givenName;

  /**
   * Constructs an {@link AbstractBlock} instance.
   *
   * @param material The material of the block.
   *
   * @since 1.0
   */
  public AbstractBlock(Material material) {
    this(null, material);
  }

  /**
   * Constructs an {@link AbstractBlock} instance whose class is used for more than one block.
   *
   * @param registryName The registry name, or {@code null} if the class overrides
   *                     {@link #getBlockRegistryName()}.
   * @param material     The material of the block.
   *
   * @since 2026.12
   */
  public AbstractBlock(@Nullable String registryName, Material material) {
    super(NAME.stash(registryName, material));
    this.givenName = registryName;
    NAME.clear();
    nameBlock();
    registerBlock();
  }

  /**
   * Constructs an {@link AbstractBlock} instance.
   *
   * @param material         The material of the block.
   * @param soundType        The sound type of the block.
   * @param harvestToolClass The harvest tool class of the block.
   * @param harvestLevel     The harvest level of the block.
   * @param hardness         The block's hardness.
   * @param resistance       The block's resistance to explosions.
   * @param lightLevel       The block's light level.
   * @param lightOpacity     The block's light opacity.
   *
   * @since 1.0
   */
  public AbstractBlock(Material material,
      SoundType soundType,
      String harvestToolClass,
      int harvestLevel,
      float hardness,
      float resistance,
      float lightLevel,
      int lightOpacity) {
    this(null, material, soundType, harvestToolClass, harvestLevel, hardness, resistance,
        lightLevel, lightOpacity);
  }

  /**
   * Constructs an {@link AbstractBlock} instance whose class is used for more than one block.
   *
   * @param registryName     The registry name, or {@code null} if the class overrides
   *                         {@link #getBlockRegistryName()}.
   * @param material         The material of the block.
   * @param soundType        The sound type of the block.
   * @param harvestToolClass The harvest tool class of the block.
   * @param harvestLevel     The harvest level of the block.
   * @param hardness         The block's hardness.
   * @param resistance       The block's resistance to explosions.
   * @param lightLevel       The block's light level.
   * @param lightOpacity     The block's light opacity.
   *
   * @since 2026.12
   */
  public AbstractBlock(@Nullable String registryName,
      Material material,
      SoundType soundType,
      String harvestToolClass,
      int harvestLevel,
      float hardness,
      float resistance,
      float lightLevel,
      int lightOpacity) {
    super(NAME.stash(registryName, material));
    this.givenName = registryName;
    NAME.clear();
    nameBlock();
    setSoundType(soundType);
    setHarvestLevel(harvestToolClass, harvestLevel);
    setHardness(hardness);
    setResistance(resistance);
    setLightLevel(lightLevel);
    setLightOpacity(lightOpacity);
    registerBlock();
  }

  private void nameBlock() {
    setTranslationKey(getBlockRegistryName());
    setRegistryName(CsmConstants.MOD_NAMESPACE, getBlockRegistryName());
  }

  private void registerBlock() {
    CsmRegistry.registerBlock(this);
    CsmRegistry.registerItem(
        createItemBlock().setRegistryName(Objects.requireNonNull(this.getRegistryName())));
  }

  /**
   * The name given to the constructor. It answers from inside {@code Block}'s constructor on, so
   * {@code createBlockState()} may use it. A class that is only ever one block overrides this
   * with its name instead.
   */
  @Override
  public String getBlockRegistryName() {
    String name = NAME.resolve(givenName);
    if (name == null) {
      throw new IllegalStateException(getClass().getName()
          + " needs a registry name: pass one to the constructor or override"
          + " getBlockRegistryName()");
    }
    return name;
  }

  /**
   * Factory hook for the per-block {@link ItemBlock} registered alongside this block.
   * Defaults to a stock {@link ItemBlock} pointing at this block; subclasses may override
   * to return a custom item-block subclass (e.g. one that shifts the placement position
   * before delegating to the vanilla placement flow).
   *
   * <p>This is called from the constructor before subclass fields are initialized — only
   * use {@code this} in the override and avoid touching subclass state.</p>
   *
   * @since 2026.5
   */
  protected ItemBlock createItemBlock() {
    return new ItemBlock(this);
  }

  /**
   * Overridden method from {@link Block} which determines if the block is a full cube. This method
   * is overridden and passed to a required abstract method to ensure all blocks are developed and
   * implemented using a consistent API.
   *
   * @param state the block state
   *
   * @return true if the block is a full cube, false otherwise
   *
   * @see Block#isFullCube(IBlockState)
   * @since 1.0
   */
  @Override
  public boolean isFullCube(IBlockState state) {
    return getBlockIsFullCube(state);
  }

  /**
   * Whether this block leaves free space in its cell although it answers {@code true} to
   * {@link #getBlockIsFullCube(IBlockState)}: a pole, a signal head, a wire. Such a block keeps
   * what being a full cube gives it (torches stand on it, signals mount to it, redstone passes
   * through it), but it must not push players out of its cell, suffocate them or shade the blocks
   * round it, which vanilla does to anything it takes for a solid cube.
   *
   * @param state the block state
   *
   * @return {@code true} if a player can be in this block's cell
   */
  protected boolean leavesRoomInCell(IBlockState state) {
    return false;
  }

  @Override
  @SuppressWarnings("deprecation")
  public boolean isNormalCube(IBlockState state) {
    return !leavesRoomInCell(state) && super.isNormalCube(state);
  }

  @Override
  @SuppressWarnings("deprecation")
  public boolean isBlockNormalCube(IBlockState state) {
    return !leavesRoomInCell(state) && super.isBlockNormalCube(state);
  }

  @Override
  @SuppressWarnings("deprecation")
  public boolean causesSuffocation(IBlockState state) {
    return !leavesRoomInCell(state) && super.causesSuffocation(state);
  }

  /** Whether redstone passes through: as vanilla asks it, whatever room the block leaves. */
  @Override
  @SuppressWarnings("deprecation")
  public boolean shouldCheckWeakPower(IBlockState state, IBlockAccess world, BlockPos pos,
      EnumFacing side) {
    return leavesRoomInCell(state) ? super.isNormalCube(state)
        : super.shouldCheckWeakPower(state, world, pos, side);
  }

  /**
   * Overridden method from {@link Block} which retrieves the bounding box of the block from
   * {@link #getBlockBoundingBox(IBlockState, IBlockAccess, BlockPos)}.
   *
   * @param state  the block state
   * @param source the block access
   * @param pos    the block position
   *
   * @return the bounding box of the block
   *
   * @since 1.0
   */
  @Override
  public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    AxisAlignedBB blockBoundingBox = getBlockBoundingBox(state, source, pos);
    return blockBoundingBox == null ? SQUARE_BOUNDING_BOX : blockBoundingBox;
  }

  /**
   * Whether {@link #getBlockBoundingBox} reads properties that only the actual state has. The box
   * is asked for on every collision, ray trace and path check, so a block whose actual state looks
   * at its neighbours and whose box does not use it returns {@code false}.
   *
   * @return {@code true} to work the actual state out before asking for the box
   */
  protected boolean boundingBoxNeedsActualState() {
    return true;
  }

  /**
   * The state to work a rotated box out from. Vanilla also asks a block that has just been replaced
   * (its path listener wants the old state's collision box after the swap), when the world here
   * already holds another block: reading that block's state would read our properties off a state
   * that has none of them, so this falls back to the state the block was given.
   */
  final IBlockState getStateForBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    IBlockState here = source.getBlockState(pos);
    return here.getBlock() != this ? state
        : boundingBoxNeedsActualState() ? here.getActualState(source, pos) : here;
  }

  /**
   * {@link #getBlockBoundingBox} turned to a facing property, or a whole cube if the state has no
   * such property.
   */
  final AxisAlignedBB getBoxTurnedTo(IProperty<EnumFacing> facing, IBlockState state,
      IBlockAccess source, BlockPos pos) {
    IBlockState actual = getStateForBox(state, source, pos);
    return actual.getPropertyKeys().contains(facing)
        ? RotationUtils.rotateBoundingBoxByFacing(getBlockBoundingBox(actual, source, pos),
        actual.getValue(facing)) : SQUARE_BOUNDING_BOX;
  }

  /**
   * Returns the collision bounding box matching the selection bounding box exactly, including any
   * extents beyond the 0.0-1.0 block cell range. This allows fixtures whose models extend into
   * adjacent cells (e.g. two-block-long strip lights, overhanging pendants) to physically block
   * the player rather than being walk-through-able in those regions.
   */
  @Nullable
  @Override
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return getBoundingBox(state, source, pos);
  }

  /**
   * Overridden method from {@link Block} which determines if the block is an opaque cube. This
   * method is overridden and passed to a required abstract method to ensure all blocks are
   * developed and implemented using a consistent API.
   *
   * @param state the block state
   *
   * @return true if the block is an opaque cube, false otherwise
   *
   * @see Block#isOpaqueCube(IBlockState)
   * @since 1.0
   */
  @Override
  public boolean isOpaqueCube(IBlockState state) {
    return getBlockIsOpaqueCube(state);
  }

  /**
   * Blocks implementing {@link ICsmNoSnowAccumulation} report their UP face shape as
   * {@link BlockFaceShape#UNDEFINED} so vanilla's snow-placement check
   * ({@code Blocks.SNOW_LAYER.canPlaceBlockAt}, which gates on
   * {@code getBlockFaceShape(...UP) == SOLID}) skips them. Other sides still delegate to
   * the default {@link Block#getBlockFaceShape} behaviour, except that a block smaller than its
   * cell is solid only on the sides its bounding box covers ({@link CsmFaceShapes}): vanilla calls
   * every side solid, and a block that hides its own side against a solid one then showed a hole
   * round a ceiling light. Default {@code isSideSolid}
   * derives from this method, so the deprecated {@code isSideSolid(UP)} also returns false
   * automatically — no separate override needed.
   */
  @Override
  public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos,
      EnumFacing face) {
    if (face == EnumFacing.UP && this instanceof ICsmNoSnowAccumulation) {
      return BlockFaceShape.UNDEFINED;
    }
    BlockFaceShape shape = super.getBlockFaceShape(worldIn, state, pos, face);
    return shape == BlockFaceShape.SOLID && !state.isOpaqueCube()
        ? CsmFaceShapes.of(getBoundingBox(state, worldIn, pos), face) : shape;
  }

  /**
   * Overridden method from {@link Block} which handles the removal of the block. This method
   * removes the tile entity from the world if the block has a tile entity.
   *
   * @param worldIn the world
   * @param pos     the block position
   * @param state   the block state
   *
   * @since 1.0
   */
  @Override
  public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
    if (hasTileEntity(state)) {
      worldIn.removeTileEntity(pos);
    }
    super.breakBlock(worldIn, pos, state);
  }

  /**
   * Overridden method from {@link Block} which retrieves the block's render layer. This method is
   * overridden and passed to a required abstract method to ensure all blocks are developed and
   * implemented using a consistent API.
   *
   * @return the block's render layer
   *
   * @see Block#getRenderLayer()
   * @since 1.0
   */
  @Override
  @SideOnly(Side.CLIENT)
  public BlockRenderLayer getRenderLayer() {
    return getBlockRenderLayer();
  }

  /**
   * Whether the block draws in {@code layer}. A glass-fronted block ({@link ICsmGlassFronted})
   * draws in two passes, its glass in the translucent one and the rest in the cutout one
   * ({@link CsmGlassLayer}); any other block in its own layer only.
   *
   * @param state the block state
   * @param layer the pass
   *
   * @return whether the block has faces in the pass
   */
  @Override
  public boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
    if (this instanceof ICsmGlassFronted && ((ICsmGlassFronted) this).isGlassFronted()) {
      return CsmGlassLayer.drawsIn(layer);
    }
    return super.canRenderInLayer(state, layer);
  }

  /**
   * Indicates whether the block has a tile entity. This method returns {@code true} if the block
   * implements the {@link ICsmTileEntityProvider} interface.
   *
   * @param blockState the block state
   *
   * @return {@code true} if the block has a tile entity, {@code false} otherwise
   *
   * @since 1.0
   */
  @Override
  @ParametersAreNonnullByDefault
  public boolean hasTileEntity(IBlockState blockState) {
    return this instanceof ICsmTileEntityProvider;
  }

  /**
   * Overridden method from {@link Block} which determines if the block connects to redstone. This
   * method is overridden and passed a value set by the constructor to ensure all blocks are
   * developed and implemented using a consistent API.
   *
   * @param state  the block state
   * @param access the block access
   * @param pos    the block position
   * @param facing the block facing direction
   *
   * @return true if the block connects to redstone, false otherwise
   *
   * @see Block#canConnectRedstone(IBlockState, IBlockAccess, BlockPos, EnumFacing)
   * @since 1.0
   */
  @Override
  public boolean canConnectRedstone(IBlockState state,
      IBlockAccess access,
      BlockPos pos,
      @Nullable
      EnumFacing facing) {
    return getBlockConnectsRedstone(state, access, pos, facing);
  }

  /**
   * Registers the block's model.
   *
   * @see IHasModel#registerModels()
   * @since 1.0
   */
  @Override
  public void registerModels() {
    Csm.proxy.setCustomModelResourceLocation(Item.getItemFromBlock(this), 0, "inventory");
  }

  /**
   * Called randomly when setTickRandomly is set to true (used by e.g. crops to grow, etc.)
   *
   * @param worldIn the world
   * @param pos     the block position
   * @param state   the block state
   * @param random  the random number generator
   *
   * @since 2024.8.7
   */
  @Override
  public void randomTick(
      @NotNull
      World worldIn,
      @NotNull
      BlockPos pos,
      @NotNull
      IBlockState state,
      @NotNull
      Random random) {
    super.randomTick(worldIn, pos, state, random);
    Block block = state.getBlock();
    if (block instanceof ICsmRetiringBlock) {
      String replacementBlockId = ((ICsmRetiringBlock) block).getReplacementBlockId();
      if (replacementBlockId == null) {
        // Factory block classes may implement ICsmRetiringBlock unconditionally; a null id
        // means this particular instance isn't scheduled for retirement, so skip.
        return;
      }
      Block replacementBlock = CsmRegistry.getBlock(replacementBlockId);
      if (replacementBlock != null) {
        // Save old tile entity data before replacement
        TileEntity oldTE = worldIn.getTileEntity(pos);
        NBTTagCompound oldNBT = null;
        if (oldTE != null) {
          oldNBT = new NBTTagCompound();
          oldTE.writeToNBT(oldNBT);
        }

        // The facing carries over only where the replacement has the same property: a mapping
        // to a block rotated another way would otherwise throw on every random tick.
        IBlockState replacement = replacementBlock.getDefaultState();
        if (block instanceof AbstractBlockRotatableNSEW) {
          replacement = withPropertyIfPresent(replacement, AbstractBlockRotatableNSEW.FACING,
              state.getValue(AbstractBlockRotatableNSEW.FACING));
        } else if (block instanceof AbstractBlockRotatableNSEWUD) {
          replacement = withPropertyIfPresent(replacement, AbstractBlockRotatableNSEWUD.FACING,
              state.getValue(AbstractBlockRotatableNSEWUD.FACING));
        } else if (block instanceof AbstractBlockRotatableHZEight) {
          replacement = withPropertyIfPresent(replacement, AbstractBlockRotatableHZEight.FACING,
              state.getValue(AbstractBlockRotatableHZEight.FACING));
        }
        java.util.Map<String, String> named =
            ((ICsmRetiringBlock) block).getReplacementProperties();
        if (named != null) {
          for (java.util.Map.Entry<String, String> entry : named.entrySet()) {
            replacement = withNamedProperty(replacement, entry.getKey(), entry.getValue());
          }
        }
        worldIn.setBlockState(pos, replacement);

        // Configure the replacement block's tile entity with old data
        if (oldNBT != null) {
          ((ICsmRetiringBlock) block).configureReplacement(worldIn, pos, oldNBT);
        }
      }
    }
  }

  /**
   * {@code state} with the property called {@code name} set to the value called
   * {@code valueName}, or unchanged if it has no such property or the property no such value.
   */
  private static IBlockState withNamedProperty(IBlockState state, String name,
      String valueName) {
    IProperty<?> property = state.getBlock().getBlockState().getProperty(name);
    return property == null ? state : withParsedValue(state, property, valueName);
  }

  private static <T extends Comparable<T>> IBlockState withParsedValue(IBlockState state,
      IProperty<T> property, String valueName) {
    com.google.common.base.Optional<T> value = property.parseValue(valueName);
    return value.isPresent() ? state.withProperty(property, value.get()) : state;
  }

  /** {@code state} with {@code property} set to {@code value}, or unchanged if it has none. */
  private static <T extends Comparable<T>> IBlockState withPropertyIfPresent(IBlockState state,
      IProperty<T> property, T value) {
    return state.getPropertyKeys().contains(property)
        ? state.withProperty(property, value) : state;
  }
}
