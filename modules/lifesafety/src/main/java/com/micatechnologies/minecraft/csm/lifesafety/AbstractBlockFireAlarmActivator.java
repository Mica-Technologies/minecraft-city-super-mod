package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import java.util.Random;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Abstract base class for fire alarm activator blocks (pull stations, detectors) that can
 * be linked to a fire alarm control panel. Provides redstone output and panel activation logic.
 *
 * <p>Nothing here keeps a scheduled update pending. Pull stations need none, and detectors look
 * for fire from {@link FireAlarmDeviceSampler}: an update that rescheduled itself kept one entry
 * per device in the server's pending-tick set, which vanilla walks for every chunk it saves
 * (#308). An update still pending from an older save runs {@link #onTick} once and ends.</p>
 *
 * @author Mica Technologies
 * @since 2026.4
 */

public abstract class AbstractBlockFireAlarmActivator extends AbstractBlockRotatableNSEWUD
    implements ICsmTileEntityProvider {

  private static final Logger LOGGER = LogManager.getLogger(AbstractBlockFireAlarmActivator.class);

  // TODO: Why is this here because it concerns me
  public static final PropertyDirection FACING = BlockDirectional.FACING;

  public AbstractBlockFireAlarmActivator(String registryName) {
    super(registryName, Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0);
  }

  @Override
  public void updateTick(World p_updateTick_1_,
      BlockPos p_updateTick_2_,
      IBlockState p_updateTick_3_,
      Random p_updateTick_4_) {
    try {
      onTick(p_updateTick_1_, p_updateTick_2_, p_updateTick_3_);
    } catch (Exception e) {
      LOGGER.error("An error occurred while ticking a fire alarm activator block", e);
    }
  }

  @Override
  public int tickRate(World p_tickRate_1_) {
    return getBlockTickRate();
  }

  @Override
  public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
    return 0;
  }

  abstract public void onTick(World world, BlockPos blockPos, IBlockState blockState);

  abstract public int getBlockTickRate();

  /**
   * The device reports an alarm to its panel: a pull, a detection, a residential alarm tripping or
   * {@code /csmfirealarm trigger}. Every caller is an alarm, never a routine look, so on the server
   * a panel whose chunk is not loaded is loaded here (synchronously, as the panel is one chunk) and
   * put in alarm; in alarm it then keeps its own chunk loaded ({@link FireAlarmChunkKeeper}). A pull
   * station at the far end of a large building used to report "lost connection" whenever no player
   * was near the panel. A device whose panel is gone or that has none still fails.
   *
   * @param world    the device's world
   * @param blockPos the device
   * @param p        the player who pulled it, or {@code null}
   *
   * @return whether a panel took the alarm
   */
  public boolean activateLinkedPanel(World world, BlockPos blockPos, EntityPlayer p) {
    boolean activated = false;
    TileEntity tileEntityAtPos = world.getTileEntity(blockPos);
    if (tileEntityAtPos instanceof TileEntityFireAlarmSensor) {
      TileEntityFireAlarmSensor tileEntityFireAlarmSensor =
          (TileEntityFireAlarmSensor) tileEntityAtPos;
      BlockPos linkedPanelPos = tileEntityFireAlarmSensor.getLinkedPanelPos(world);
      // On the server, World.getTileEntity below loads the panel's chunk if it must (and only a
      // generated one: a panel was placed there). The client only ever sees loaded chunks.
      boolean reachable = linkedPanelPos != null && (world.isRemote
          ? world.isBlockLoaded(linkedPanelPos)
          : world.isValid(linkedPanelPos) && (world.isBlockLoaded(linkedPanelPos)
              || world.getChunkProvider().isChunkGeneratedAt(linkedPanelPos.getX() >> 4,
              linkedPanelPos.getZ() >> 4)));
      if (reachable) {
        if (!world.isRemote && !world.isBlockLoaded(linkedPanelPos)) {
          // Woken for this report: a panel that goes into alarm keeps its chunk with a ticket,
          // and one that does not is let go again at the end of the tick.
          FireAlarmChunkKeeper.releaseLater(world,
              new net.minecraft.util.math.ChunkPos(linkedPanelPos));
        }
        TileEntity tileEntityAtLinkedPanelPos = world.getTileEntity(linkedPanelPos);
        if (tileEntityAtLinkedPanelPos instanceof TileEntityFireAlarmControlPanel) {
          TileEntityFireAlarmControlPanel fireAlarmControlPanel
              = (TileEntityFireAlarmControlPanel) tileEntityAtLinkedPanelPos;
          // Index this device on the panel as it reports. Doing it here as well as at link
          // time means a device linked before the panel kept a reverse index heals itself the
          // first time it fires, so existing worlds need no migration.
          fireAlarmControlPanel.addLinkedInitiatingDevice(blockPos);
          // Tell the panel which device is reporting, so it can annunciate the origin rather
          // than only the fact of an alarm, and its zone, which says what sounds (#335).
          fireAlarmControlPanel.activateAlarmFrom(blockPos, getRegistryNameString(world, blockPos),
              tileEntityFireAlarmSensor.getZone(), reportsCarbonMonoxide(),
              !(this instanceof AbstractBlockFireAlarmDetector));
          activated = true;
        }
      }
    }
    return activated;
  }

  /**
   * Whether this device reports carbon monoxide rather than fire. A panel whose every report in
   * an alarm was CO sounds its residential alarms in temporal-four.
   *
   * @return {@code true} for a CO alarm
   *
   * @since 2026.11
   */
  protected boolean reportsCarbonMonoxide() {
    return false;
  }

  /**
   * The registry name of the block at a position, as the panel's origin label. Resolved from the
   * world rather than from {@code this} so a device reports its own concrete type.
   */
  private static String getRegistryNameString(World world, BlockPos blockPos) {
    net.minecraft.util.ResourceLocation name =
        world.getBlockState(blockPos).getBlock().getRegistryName();
    return name == null ? "" : name.toString();
  }

  /**
   * Retrieves the bounding box of the block.
   *
   * @param state  the block state
   * @param source the block access
   * @param pos    the block position
   *
   * @return The bounding box of the block.
   *
   * @since 1.0
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return new AxisAlignedBB(0D, 0D, 0.8D, 1D, 1D, 1D);
  }

  /**
   * Retrieves whether the block is an opaque cube.
   *
   * @param state The block state.
   *
   * @return {@code true} if the block is an opaque cube, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  /**
   * Retrieves whether the block is a full cube.
   *
   * @param state The block state.
   *
   * @return {@code true} if the block is a full cube, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  /**
   * A wall or ceiling device, not a wall: panes, fences and levers do not attach to it. The default
   * is a solid face on every side.
   */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  /**
   * Retrieves whether the block connects to redstone.
   *
   * @param state  the block state
   * @param access the block access
   * @param pos    the block position
   * @param facing the block facing direction
   *
   * @return {@code true} if the block connects to redstone, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockConnectsRedstone(IBlockState state,
      IBlockAccess access,
      BlockPos pos,
      @Nullable
      EnumFacing facing) {
    return true;
  }

  /**
   * Retrieves the block's render layer.
   *
   * @return The block's render layer.
   *
   * @since 1.0
   */
  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  /**
   * Gets the tile entity class for the block.
   *
   * @return the tile entity class for the block
   *
   * @since 1.0
   */
  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityFireAlarmSensor.class;
  }

  /**
   * Gets the tile entity name for the block.
   *
   * @return the tile entity name for the block
   *
   * @since 1.0
   */
  @Override
  public String getTileEntityName() {
    return "tileentityfirealarmsensor";
  }

  /**
   * Gets a new tile entity for the block.
   *
   * @param worldIn the world
   * @param meta    the block metadata
   *
   * @return the new tile entity for the block
   *
   * @since 1.1
   */
  @Nullable
  @Override
  public TileEntity createNewTileEntity(World worldIn, int meta) {
    return new TileEntityFireAlarmSensor();
  }
}