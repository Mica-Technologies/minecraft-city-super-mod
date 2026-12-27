package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.transit.platform.BlockPlatformFixture;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.block.properties.IProperty;
import net.minecraft.client.renderer.block.statemap.StateMap;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * An airfield light: an edge, threshold or centreline light, the approach light bar, the airport
 * beacon, or the red obstruction light on the wind sock and the antenna mast. It is lit or not
 * ({@link #LIT}), and that is all it does: the blockstate swaps its lens for the lit one, and a
 * lit light gives the block light it was made with. There is no renderer.
 *
 * <p>Lights are switched a circuit at a time, as an airfield's are. Every light of the same
 * circuit (runway, taxiway, beacon, obstruction) within {@link #REACH} blocks of another is on
 * that circuit, so a row of edge lights set a few blocks apart is one circuit however long it is.
 * A click with an empty hand on any of them, or a change of redstone power at any of them (on when
 * power comes, off when it goes, as the shelters' lights are), switches the whole circuit. A light
 * placed beside a lit circuit comes on with it.</p>
 *
 * <p>The metadata holds the facing in its low two bits, {@link #LIT} above it and
 * {@link #POWERED} (the redstone the light last saw) above that.</p>
 *
 * @since 2026.9
 */
public class BlockAirfieldLight extends BlockPlatformFixture {

  /** Whether the light is on. */
  public static final PropertyBool LIT = PropertyBool.create("lit");
  /** Whether redstone powered the light when it last looked. */
  public static final PropertyBool POWERED = PropertyBool.create("powered");

  /** How far apart two lights of a circuit may be, across. */
  static final int REACH = 8;
  /** How far apart two lights of a circuit may be, up or down. */
  static final int REACH_Y = 2;
  /** The most lights one switch reaches. */
  static final int MAX_LIGHTS = 512;

  /** A circuit walked to its end: when, which way it was switched, and its lights. */
  private static final class Walk {

    final long tick;
    final boolean lit;
    final String circuit;
    final Set<BlockPos> lights;
    final int count;

    Walk(long tick, boolean lit, String circuit, Set<BlockPos> lights, int count) {
      this.tick = tick;
      this.lit = lit;
      this.circuit = circuit;
      this.lights = lights;
      this.count = count;
    }
  }

  /** The last walk in each world: lights on one power line ask for the same one in turn. */
  private static final Map<World, Walk> LAST = new WeakHashMap<>();

  private final String circuit;
  private final int light;

  /**
   * Constructs an airfield light.
   *
   * @param registryName its registry name
   * @param box          its box facing north: x0, y0, z0, x1, y1, z1 in sixteenths
   * @param circuit      the circuit it switches with
   * @param light        the light it gives when lit, 0 to 15
   */
  public BlockAirfieldLight(String registryName, double[] box, String circuit, int light) {
    super(registryName, box);
    this.circuit = circuit;
    this.light = light;
    setDefaultState(getDefaultState().withProperty(LIT, false).withProperty(POWERED, false));
  }

  /** The circuit this light switches with. */
  public String getCircuit() {
    return circuit;
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, LIT, POWERED);
  }

  /**
   * The properties no model reads, which the blockstate therefore has no variants for. They are
   * left out of the model locations, so they do not multiply them.
   *
   * @return the properties the state mapper ignores
   */
  protected IProperty<?>[] propertiesNoModelReads() {
    return new IProperty<?>[]{POWERED};
  }

  /** Registers the item model, and a state mapper that leaves {@link #propertiesNoModelReads}
   * out of the model locations. */
  @Override
  @SideOnly(Side.CLIENT)
  public void registerModels() {
    super.registerModels();
    ModelLoader.setCustomStateMapper(this,
        new StateMap.Builder().ignore(propertiesNoModelReads()).build());
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
        .withProperty(LIT, (meta & 4) != 0).withProperty(POWERED, (meta & 8) != 0);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() | (state.getValue(LIT) ? 4 : 0)
        | (state.getValue(POWERED) ? 8 : 0);
  }

  @Override
  @SuppressWarnings("deprecation")
  public int getLightValue(@Nonnull IBlockState state) {
    return state.getValue(LIT) ? light : 0;
  }

  @Override
  public int getLightValue(@Nonnull IBlockState state, IBlockAccess world,
      @Nonnull BlockPos pos) {
    return getLightValue(state);
  }

  /** A click with an empty hand switches the light's circuit. */
  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (hand != EnumHand.MAIN_HAND || player.isSneaking()
        || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (!world.isRemote) {
      boolean lit = !state.getValue(LIT);
      int count = switchCircuit(world, pos, lit);
      world.playSound(null, pos, SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, SoundCategory.BLOCKS,
          0.3F, lit ? 0.6F : 0.5F);
      player.sendStatusMessage(new TextComponentTranslation("csm.transit.airfield_lights",
          new TextComponentTranslation(lit ? "csm.transit.airfield_lights.on"
              : "csm.transit.airfield_lights.off"), String.valueOf(count)), true);
    }
    return true;
  }

  /** A change of redstone power switches the circuit: on when power comes, off when it goes. */
  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block,
      BlockPos fromPos) {
    super.neighborChanged(state, world, pos, block, fromPos);
    if (world.isRemote) {
      return;
    }
    boolean powered = world.isBlockPowered(pos);
    if (powered != state.getValue(POWERED)) {
      world.setBlockState(pos, state.withProperty(POWERED, powered), 2);
      switchCircuit(world, pos, powered);
    }
  }

  /** A new light takes the power it stands in, or else the state of the circuit it joins. */
  @Override
  public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    super.onBlockAdded(world, pos, state);
    if (world.isRemote) {
      return;
    }
    boolean powered = world.isBlockPowered(pos);
    if (powered) {
      world.setBlockState(pos, state.withProperty(POWERED, true), 2);
      switchCircuit(world, pos, true);
      return;
    }
    BlockPos other = nearestOnCircuit(world, pos);
    if (other != null && world.getBlockState(other).getValue(LIT) != state.getValue(LIT)) {
      world.setBlockState(pos, state.withProperty(LIT, world.getBlockState(other).getValue(LIT)),
          2);
    }
  }

  /**
   * Sets every light on the circuit {@code start} belongs to on or off. A circuit already
   * switched the same way this tick is not walked again.
   *
   * @return how many lights the circuit has
   */
  int switchCircuit(World world, BlockPos start, boolean lit) {
    long tick = world.getTotalWorldTime();
    Walk last = LAST.get(world);
    if (last != null && last.tick == tick && last.lit == lit && last.circuit.equals(circuit)
        && last.lights.contains(start)) {
      IBlockState here = world.getBlockState(start);
      if (onCircuit(here) && here.getValue(LIT) != lit) {
        world.setBlockState(start, here.withProperty(LIT, lit), 2);
      }
      return last.count;
    }
    Set<BlockPos> seen = new HashSet<>();
    Deque<BlockPos> open = new ArrayDeque<>();
    seen.add(start);
    open.add(start);
    int count = 0;
    while (!open.isEmpty() && count < MAX_LIGHTS) {
      BlockPos pos = open.poll();
      IBlockState here = world.getBlockState(pos);
      if (!onCircuit(here)) {
        continue;
      }
      count++;
      if (here.getValue(LIT) != lit) {
        world.setBlockState(pos, here.withProperty(LIT, lit), 2);
      }
      addInReach(world, pos, seen, open);
    }
    if (open.isEmpty()) {
      LAST.put(world, new Walk(tick, lit, circuit, seen, count));
    } else {
      LAST.remove(world);   // cut short: another light's walk may reach other lights
    }
    return count;
  }

  /**
   * Adds the lights of this circuit in reach of {@code pos} to both collections. Reads the chunk
   * sections themselves and passes over empty ones, as each light looks at 1,445 positions, most
   * of them air.
   */
  private void addInReach(World world, BlockPos pos, Set<BlockPos> seen, Deque<BlockPos> open) {
    int minX = pos.getX() - REACH;
    int maxX = pos.getX() + REACH;
    int minZ = pos.getZ() - REACH;
    int maxZ = pos.getZ() + REACH;
    int minY = Math.max(0, pos.getY() - REACH_Y);
    int maxY = Math.min(255, pos.getY() + REACH_Y);
    for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
      for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
        if (!world.isBlockLoaded(new BlockPos(cx << 4, pos.getY(), cz << 4))) {
          continue;
        }
        ExtendedBlockStorage[] sections = world.getChunk(cx, cz).getBlockStorageArray();
        for (int y = minY; y <= maxY; y++) {
          ExtendedBlockStorage section = sections[y >> 4];
          if (section == Chunk.NULL_BLOCK_STORAGE || section.isEmpty()) {
            continue;
          }
          for (int x = Math.max(minX, cx << 4); x <= Math.min(maxX, (cx << 4) + 15); x++) {
            for (int z = Math.max(minZ, cz << 4); z <= Math.min(maxZ, (cz << 4) + 15); z++) {
              if (onCircuit(section.get(x & 15, y & 15, z & 15))) {
                BlockPos found = new BlockPos(x, y, z);
                if (seen.add(found)) {
                  open.add(found);
                }
              }
            }
          }
        }
      }
    }
  }

  /** The nearest other light on this circuit, or null. */
  private BlockPos nearestOnCircuit(World world, BlockPos pos) {
    BlockPos best = null;
    double bestDistance = Double.MAX_VALUE;
    for (BlockPos at : BlockPos.getAllInBoxMutable(pos.add(-REACH, -REACH_Y, -REACH),
        pos.add(REACH, REACH_Y, REACH))) {
      if (!at.equals(pos) && world.isBlockLoaded(at) && onCircuit(world.getBlockState(at))) {
        double d = at.distanceSq(pos);
        if (d < bestDistance) {
          bestDistance = d;
          best = at.toImmutable();
        }
      }
    }
    return best;
  }

  private boolean onCircuit(IBlockState state) {
    return state.getBlock() instanceof BlockAirfieldLight
        && ((BlockAirfieldLight) state.getBlock()).circuit.equals(circuit);
  }
}
