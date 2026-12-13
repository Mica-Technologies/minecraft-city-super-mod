package com.micatechnologies.minecraft.csm.roadpaint;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A raised pavement marker (road reflector) on a road paint line, straight or slanted: it sits on
 * the line's centre in the middle of its cell, turned to the line's angle.
 *
 * <p>Its metadata is the road paint's ({@link RoadPaintShape}), unchanged: a world generator
 * puts in a gap cell of a dashed line the metadata that cell's paint would have. The facing is in
 * the registry name, as the paint's layout has no spare bit for it:
 * {@code road_reflector_<colours>_<slope>_pos} shows its bright face to traffic travelling toward +
 * on the line's run axis, {@code _neg} toward -; {@code road_reflector_yellow_yellow_<slope>} is
 * the same both ways and has no facing.</p>
 *
 * <p>Placed by hand it continues the line it is put beside (paint or reflectors of the same
 * slope) and shows its bright face to traffic travelling the way the player faces, whichever
 * facing the item was. With an empty hand, right-clicking steps it to the next cell, and
 * sneak-right-clicking turns it: through the line's orientations and, for a two-colour marker,
 * both facings. How it lies on the road and stacks on paint is {@link AbstractBlockRoadMarking}'s.
 * Models and blockstates are written by {@code dev-env-utils/scripts/gen_road_reflectors.py}.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class BlockRoadReflector extends AbstractBlockRoadMarking {

  /** The metadata: the road paint's shape ({@link RoadPaintShape}). See {@link BlockRoadPaint}. */
  public static final PropertyInteger SHAPE = PropertyInteger.create("shape", 0, 15);

  /** The colour pairs, bright face first, in creative order. */
  public enum Colours {
    WHITE_RED("white_red", true),
    YELLOW_RED("yellow_red", true),
    YELLOW_YELLOW("yellow_yellow", false);

    private final String token;
    private final boolean faced;

    Colours(String token, boolean faced) {
      this.token = token;
      this.faced = faced;
    }

    /** The token in registry names. */
    public String getToken() {
      return token;
    }

    /** Whether its two faces differ, so that it has a facing ({@code _pos} / {@code _neg}). */
    public boolean isFaced() {
      return faced;
    }
  }

  private final Colours colours;
  private final RoadPaintSlope slope;

  /** {@code TRUE} for {@code _pos}, {@code FALSE} for {@code _neg}, {@code null} for none. */
  @Nullable
  private final Boolean positive;

  /**
   * Constructs the {@link BlockRoadReflector} a registry name names, as the tab lists them.
   *
   * @param registryName {@code road_reflector_<colours>_<slope>[_pos|_neg]}
   *
   * @throws IllegalArgumentException if the name is not a road reflector's
   */
  public BlockRoadReflector(String registryName) {
    super(checked(registryName));
    Object[] parsed = parse(registryName);
    this.colours = (Colours) parsed[0];
    this.slope = (RoadPaintSlope) parsed[1];
    this.positive = (Boolean) parsed[2];
    setDefaultState(blockState.getBaseState().withProperty(SHAPE, 0));
  }

  private static String checked(String registryName) {
    parse(registryName);
    return registryName;
  }

  private static Object[] parse(String name) {
    for (Colours c : Colours.values()) {
      for (RoadPaintSlope s : RoadPaintSlope.values()) {
        for (Boolean f : c.isFaced() ? new Boolean[]{Boolean.TRUE, Boolean.FALSE}
            : new Boolean[]{null}) {
          if (registryName(c, s, f).equals(name)) {
            return new Object[]{c, s, f};
          }
        }
      }
    }
    throw new IllegalArgumentException("Not a road reflector block: " + name);
  }

  /**
   * Gets the registry name of a reflector: {@code road_reflector_<colours>_<slope>}, plus
   * {@code _pos} or {@code _neg} for a two-colour marker.
   *
   * @param colours  the colour pair
   * @param slope    the slope
   * @param positive {@code true} for {@code _pos}, {@code false} for {@code _neg}; ignored, and may
   *                 be {@code null}, for a marker with no facing
   *
   * @return the registry name
   */
  public static String registryName(Colours colours, RoadPaintSlope slope,
      @Nullable Boolean positive) {
    String name = "road_reflector_" + colours.getToken() + "_" + slope.getToken();
    if (!colours.isFaced()) {
      return name;
    }
    return name + (positive == null || positive ? "_pos" : "_neg");
  }

  public Colours getColours() {
    return colours;
  }

  public RoadPaintSlope getSlope() {
    return slope;
  }

  /**
   * Gets which way the bright face looks: {@code TRUE} toward traffic travelling + along the
   * line's axis, {@code FALSE} toward -, {@code null} for a marker the same both ways.
   *
   * @return the facing
   */
  @Nullable
  public Boolean getPositive() {
    return positive;
  }

  /**
   * Gets the shape a state of this block draws.
   *
   * @param state the state
   *
   * @return the shape
   */
  public RoadPaintShape getShape(IBlockState state) {
    return RoadPaintShape.fromMeta(slope, state.getValue(SHAPE));
  }

  // --- state --------------------------------------------------------------------------------

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, SHAPE);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(SHAPE, meta & 15);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(SHAPE);
  }

  /** Cutout, not solid: the lens's emissive companion is drawn over it, and only a cutout pass cuts
   * out its clear texels (CsmEmissiveOverlay). */
  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  /**
   * The state of the reflector of these colours and this slope facing a given way that draws a
   * shape, or of this block when it has no facing or its sibling is not registered.
   */
  private IBlockState stateFor(RoadPaintShape shape, @Nullable Boolean facing) {
    Block block = this;
    if (colours.isFaced() && facing != null && !facing.equals(positive)) {
      Block sibling = CsmRegistry.getBlock(registryName(colours, slope, facing));
      if (sibling instanceof BlockRoadReflector) {
        block = sibling;
      }
    }
    return block.getDefaultState().withProperty(SHAPE, RoadPaintShape.toMeta(slope, shape));
  }

  // --- placing and keeping it ------------------------------------------------------------------

  /**
   * Continues the line of paint or reflectors of this slope placed beside it, or starts one running
   * the way the player faces, and shows its bright face to traffic going the way the player faces.
   */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
    List<RoadPaintShape> orientations = RoadPaintLines.orientationsFor(slope, placer);
    RoadPaintShape shape = orientations.get(0);
    for (RoadPaintShape orientation : orientations) {
      RoadPaintShape continued = RoadPaintLines.continuation(world, pos, slope, orientation,
          this::lineShapeOf, BlockRoadReflector::straightShapeOf);
      if (continued != null) {
        shape = continued;
        break;
      }
    }
    return stateFor(shape, RoadPaintLines.facesPositive(placer, shape.alongX));
  }

  /** The shape of a state if it is a cell of a line of this slope: paint or a reflector. */
  @Nullable
  private RoadPaintShape lineShapeOf(IBlockState state) {
    Block block = state.getBlock();
    if (block instanceof BlockRoadReflector && ((BlockRoadReflector) block).slope == slope) {
      return ((BlockRoadReflector) block).getShape(state);
    }
    if (block instanceof BlockRoadPaint && ((BlockRoadPaint) block).getSlope() == slope) {
      return ((BlockRoadPaint) block).getShape(state);
    }
    return null;
  }

  /** The shape of a state if it is a straight line: paint of any stroke, or a reflector. */
  @Nullable
  private static RoadPaintShape straightShapeOf(IBlockState state) {
    Block block = state.getBlock();
    if (block instanceof BlockRoadReflector
        && ((BlockRoadReflector) block).slope == RoadPaintSlope.STRAIGHT) {
      return ((BlockRoadReflector) block).getShape(state);
    }
    if (block instanceof BlockRoadPaint
        && ((BlockRoadPaint) block).getSlope() == RoadPaintSlope.STRAIGHT) {
      return ((BlockRoadPaint) block).getShape(state);
    }
    return null;
  }

  /**
   * With an empty hand, steps the reflector to the next cell of its line, or with sneak turns it:
   * to the next orientation of the line and, for a two-colour marker, through both facings of
   * each. Holding anything, the click goes on to place it.
   */
  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    if (hand != EnumHand.MAIN_HAND || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (!world.isRemote) {
      RoadPaintShape shape = getShape(state);
      if (player.isSneaking()) {
        List<RoadPaintShape> orientations = RoadPaintLines.orientationsFor(slope, null);
        int at = 0;
        for (int i = 0; i < orientations.size(); i++) {
          if (orientations.get(i).sameRun(shape)) {
            at = i;
          }
        }
        Boolean nextFacing = positive;
        int nextAt = at;
        if (colours.isFaced() && Boolean.TRUE.equals(positive)) {
          nextFacing = Boolean.FALSE;
        } else {
          nextAt = (at + 1) % orientations.size();
          nextFacing = colours.isFaced() ? Boolean.TRUE : null;
        }
        RoadPaintShape turned = orientations.get(nextAt);
        world.setBlockState(pos, stateFor(new RoadPaintShape(shape.cell, turned.driftNegative,
            turned.alongX), nextFacing), 3);
      } else {
        world.setBlockState(pos, stateFor(new RoadPaintShape(RoadPaintRuns.nextCell(slope,
            shape.cell), shape.driftNegative, shape.alongX), positive), 3);
      }
    }
    return true;
  }
}
