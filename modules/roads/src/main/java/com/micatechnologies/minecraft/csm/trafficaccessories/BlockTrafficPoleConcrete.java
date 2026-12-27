package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockTrafficPole;
import com.micatechnologies.minecraft.csm.codeutils.CsmExtendedBlockState;
import com.micatechnologies.minecraft.csm.codeutils.ICsmModelStateRules;
import com.micatechnologies.minecraft.csm.codeutils.ICsmPostTopFixture;
import com.micatechnologies.minecraft.csm.codeutils.ICsmRetiringBlock;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleBystander;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import java.util.Locale;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;
import org.jetbrains.annotations.NotNull;

/**
 * A concrete traffic pole: a spun round pole or a precast octagonal one, in the 12-across thick
 * width or the 8-across thin width.
 *
 * <p>A member of the {@link AbstractBlockTrafficPole} family like the painted thin and thick
 * poles: one block type stacked to any height, growing a mount stub toward anything mountable on
 * its four flanks, and sized for the pole-fitted arms through {@link #getPoleRadius()}. What it
 * adds is the pedestal pole's idea (see {@link BlockTrafficPolePedestal}): each block decides what
 * the two ends of its shaft show, from its neighbours alone, so there is no separate base, middle
 * or top block to place:
 *
 * <ul>
 *   <li>nothing, where another concrete pole continues the shaft, or where it runs into some
 *       other solid block;</li>
 *   <li>a cap, wherever the shaft ends in the open, or the metal finial if its owner chose
 *       one ({@link #TOP});</li>
 *   <li>a collar and tenon, under a post-top fixture ({@link ICsmPostTopFixture});</li>
 *   <li>a stepped plinth, at the bottom of a vertical pole standing on the ground: its own,
 *       the other profile's, or none at all, as its owner chose ({@link #BASE}).</li>
 * </ul>
 *
 * <p>Those four pieces replace the hand-placed base, middle and top blocks the concrete poles
 * used to be ({@code rcpb}, {@code rcpb2}, {@code rcpm}, {@code rcpt}, {@code ocpb},
 * {@code ocpm}, {@code ocpt}), which now retire into this block.
 *
 * <p>The end properties are named in model space, exactly as the pedestal pole's are, and for
 * the same reason: see {@link BlockTrafficPolePedestal#endDirection}. They are unlisted: worked
 * out from the neighbours in {@link #getExtendedState}, never part of the state table, and turned
 * into a model by {@code ConcretePoleModels}, which draws the variant the blockstate names for
 * the pair, exactly as it was drawn when they were listed. Unlike the pedestal pole,
 * each end model carries its own half of the shaft, because the cap and the octagon's tapered
 * tenon are narrower than the shaft and need it to stop short. Geometry, blockstates and lang come
 * from {@code dev-env-utils/scripts/gen_concrete_poles.py}.
 *
 * @since 2026.9
 */
public class BlockTrafficPoleConcrete extends AbstractBlockTrafficPole
    implements ICsmModelStateRules {

  /**
   * What one end of the shaft shows. Values are lower-cased for the blockstate.
   */
  public enum EndStyle implements IStringSerializable {
    /** Plain shaft end: another concrete pole continues it, or it runs into a solid block. */
    NONE,
    /** The cap: the shaft ends in the open. */
    CAP,
    /** The collar and tenon: a post-top fixture sits on this end. */
    TENON,
    /** The stepped plinth: the bottom of a vertical pole standing on the ground. */
    BASE,
    /**
     * The other profile's plinth, at this pole's width: an octagon plinth under a round pole, a
     * round one under an octagon. Only ever shown by the owner's choice ({@link #BASE}).
     */
    BASEALT,
    /**
     * The metal finial of the legacy top pieces: a ball on a collar on the round pole, a stepped
     * pyramid on the octagon. Only ever shown by the owner's choice ({@link #TOP}), where the
     * shaft ends in the open.
     */
    FINIAL;

    @Override
    public String getName() {
      return name().toLowerCase(Locale.ROOT);
    }
  }

  /** What the model-north end of the shaft shows (unlisted; the blockstate's {@code endn}). */
  public static final IUnlistedProperty<EndStyle> END_NORTH = new EndProperty("endn");

  /** What the model-south end of the shaft shows (unlisted; the blockstate's {@code ends}). */
  public static final IUnlistedProperty<EndStyle> END_SOUTH = new EndProperty("ends");

  /** An unlisted end property: one {@link EndStyle}, named as the blockstate names it. */
  private static final class EndProperty implements IUnlistedProperty<EndStyle> {

    private final String name;

    EndProperty(String name) {
      this.name = name;
    }

    @Override
    public String getName() {
      return name;
    }

    @Override
    public boolean isValid(EndStyle value) {
      return value != null;
    }

    @Override
    public Class<EndStyle> getType() {
      return EndStyle.class;
    }

    @Override
    public String valueToString(EndStyle value) {
      return value.getName();
    }
  }

  /**
   * What the owner picked for the top of the pole. Stored, and only an input to
   * {@link #getActualState}: it never reaches a model location
   * ({@link ICsmModelStateRules}).
   */
  public enum TopStyle implements IStringSerializable {
    /** The cap in the open, the tenon under a post-top fixture. */
    AUTO("Flat cap"),
    /**
     * The metal finial in the open: the ball of the round pole, the stepped pyramid of the
     * octagon. What the legacy top pieces ({@code rcpt}, {@code ocpt}) showed, and what they
     * keep when they retire into this block. Under a post-top fixture the tenon still shows.
     */
    FINIAL("Finial");

    private final String friendlyName;

    TopStyle(String friendlyName) {
      this.friendlyName = friendlyName;
    }

    @Override
    public String getName() {
      return name().toLowerCase(Locale.ROOT);
    }

    /**
     * The name the Street Light Configuration Tool reports.
     *
     * @return the display name
     */
    public String getFriendlyName() {
      return friendlyName;
    }
  }

  /**
   * The owner's choice of top. It applies to the end a finial can stand on: the upper end of an
   * upright pole, and the end a pole lying on its side faces.
   */
  public static final PropertyEnum<TopStyle> TOP = PropertyEnum.create("top", TopStyle.class);

  /** How many values of the combined choice number each top takes: one per base. */
  private static final int CHOICES_PER_TOP = BaseStyle.values().length;

  /**
   * What the owner picked for the foot of an upright pole. Stored, and only an input to
   * {@link #getActualState}, as {@link TopStyle} is.
   */
  public enum BaseStyle implements IStringSerializable {
    /** The pole's own plinth, wherever it stands on the ground. */
    AUTO("Matching plinth"),
    /** The other profile's plinth: octagon under a round pole, round under an octagon. */
    OTHER("Other profile's plinth"),
    /** No plinth: the shaft runs straight into the ground, as a direct-buried pole does. */
    NONE("No base");

    private final String friendlyName;

    BaseStyle(String friendlyName) {
      this.friendlyName = friendlyName;
    }

    @Override
    public String getName() {
      return name().toLowerCase(Locale.ROOT);
    }

    /**
     * The name the Street Light Configuration Tool reports.
     *
     * @return the display name
     */
    public String getFriendlyName() {
      return friendlyName;
    }
  }

  /** The owner's choice of base. It applies to the foot of an upright pole only. */
  public static final PropertyEnum<BaseStyle> BASE = PropertyEnum.create("base",
      BaseStyle.class);

  /** First metadata value of an upright pole with a choice other than the defaults. */
  private static final int META_UPRIGHT_CHOICES = 6;

  /** First metadata value of a pole lying on its side with a finial. */
  private static final int META_SIDEWAYS_FINIAL = 11;

  /**
   * Carries the constructor arguments past {@code super()}: {@link #getBlockRegistryName()} is
   * called from the superclass constructor, before this class's fields exist. Same trick as
   * {@link BlockTrafficPolePedestal}.
   */
  private static final ThreadLocal<Object[]> PENDING = new ThreadLocal<>();

  private final String registryName;
  private final double poleRadius;
  private final AxisAlignedBB shaftBoundingBox;
  private final AxisAlignedBB baseBoundingBox;

  /**
   * Constructs a concrete pole block.
   *
   * @param registryName the block's registry name
   * @param poleRadius   the shaft's radius in sixteenths of a block: 6 for the thick pole, 4
   *                     for the thin one ({@code d / 2} in {@code gen_concrete_poles.py})
   * @param baseRadius   the plinth's widest radius, likewise ({@code 8} and {@code 6})
   */
  public BlockTrafficPoleConcrete(String registryName, double poleRadius, double baseRadius) {
    super(stash(registryName));
    this.registryName = registryName;
    this.poleRadius = poleRadius;
    this.shaftBoundingBox = centredBox(poleRadius);
    this.baseBoundingBox = centredBox(baseRadius);
    PENDING.remove();
  }

  private static Material stash(String registryName) {
    PENDING.set(new Object[]{registryName});
    return Material.ROCK;
  }

  private static AxisAlignedBB centredBox(double radius) {
    double lo = (8.0 - radius) / 16.0;
    double hi = (8.0 + radius) / 16.0;
    return new AxisAlignedBB(lo, lo, 0.0, hi, hi, 1.0);
  }

  @Override
  public String getBlockRegistryName() {
    if (registryName != null) {
      return registryName;
    }
    return (String) PENDING.get()[0];
  }

  @Override
  public Class<?>[] getIgnoreBlock() {
    return null;
  }

  /**
   * Silver: the finish a post light takes on a concrete pole. A concrete pole has no paint to
   * lend its fixture, and the fixture on one is bare metal.
   */
  @Override
  public TRAFFIC_POLE_COLOR getTrafficPoleColor() {
    return TRAFFIC_POLE_COLOR.SILVER;
  }

  @Override
  public double getPoleRadius() {
    return poleRadius;
  }

  /**
   * The plinth's box where the pole stands upright on the ground with a plinth, the shaft's
   * otherwise. A plinth only ever shows at the end that points down, so only that end is worked
   * out.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    IBlockState here = source.getBlockState(pos);
    IBlockState s = here.getBlock() == this ? here : state;
    if (s.getBlock() == this) {
      EnumFacing facing = s.getValue(FACING);
      if (facing.getAxis() == EnumFacing.Axis.Y && isPlinth(endStyle(source, pos, facing,
          EnumFacing.DOWN, s.getValue(TOP), s.getValue(BASE)))) {
        return baseBoundingBox;
      }
    }
    return shaftBoundingBox;
  }

  private static boolean isPlinth(EndStyle end) {
    return end == EndStyle.BASE || end == EndStyle.BASEALT;
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmExtendedBlockState(this,
        new IProperty<?>[]{FACING, MOUNT_EAST, MOUNT_WEST, MOUNT_UP, MOUNT_DOWN, TOP, BASE},
        new IUnlistedProperty<?>[]{END_NORTH, END_SOUTH});
  }

  @Override
  public IProperty<?>[] getModelIgnoredProperties() {
    return new IProperty<?>[]{TOP, BASE};
  }

  /**
   * The ends a state's own model location names: the blockstate file still names {@code endn}
   * and {@code ends} in every variant, so a location without them would load the missing model.
   * Plain ends at both, a pair every facing can have; {@code ConcretePoleModels} draws a state's
   * real ends from there.
   */
  public static final String MODEL_VARIANT_PREFIX =
      "endn=" + EndStyle.NONE.getName() + ",ends=" + EndStyle.NONE.getName() + ",";

  @Override
  public String getModelVariantPrefix() {
    return MODEL_VARIANT_PREFIX;
  }

  /**
   * Whether {@link #getExtendedState} can give a pole facing {@code facing} this pair of ends: a
   * plinth only at the end that points down, a finial only at the end {@link #topEnd} names. 88
   * pairs of facing and ends out of 216; {@code ConcretePoleModels} bakes a variant for each, with
   * each of the 16 mount combinations.
   *
   * @param facing the pole's facing
   * @param north  the model-north end
   * @param south  the model-south end
   *
   * @return {@code true} if the pair can be drawn
   */
  public static boolean isEndPairReachable(EnumFacing facing, EndStyle north, EndStyle south) {
    return isEndReachable(north, facing, BlockTrafficPolePedestal.endDirection(facing, true))
        && isEndReachable(south, facing, BlockTrafficPolePedestal.endDirection(facing, false));
  }

  private static boolean isEndReachable(EndStyle style, EnumFacing facing, EnumFacing end) {
    if (isPlinth(style)) {
      return end == EnumFacing.DOWN;
    }
    return style != EndStyle.FINIAL || end == topEnd(facing);
  }

  /**
   * The facing in the six values the pole always stored, so every pole already in a world reads
   * back as it was, and the owner's choices in the ten values that were spare:
   *
   * <ul>
   *   <li>0-5: the facing, every choice at its default;</li>
   *   <li>6-10: upright, with one of the five combinations of top and base other than the
   *       defaults (two tops by three bases, less the default pair);</li>
   *   <li>11-14: lying on its side (north, south, west, east), with a finial.</li>
   * </ul>
   *
   * <p>An upright pole with a choice is always stored facing {@code UP}. A pole facing
   * {@code DOWN} draws the same shaft, and the choices are about the world's up and down, not
   * the model's ends, so nothing is lost by standing it the usual way round.
   */
  @Override
  public int getMetaFromState(IBlockState state) {
    EnumFacing facing = state.getValue(FACING);
    int choice = choiceIndex(state);
    if (choice == 0) {
      return facing.getIndex();
    }
    if (facing.getAxis() == EnumFacing.Axis.Y) {
      return META_UPRIGHT_CHOICES + choice - 1;
    }
    return state.getValue(TOP) == TopStyle.FINIAL
        ? META_SIDEWAYS_FINIAL + facing.getIndex() - 2 : facing.getIndex();
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    if (meta >= META_UPRIGHT_CHOICES && meta < META_SIDEWAYS_FINIAL) {
      return withChoiceIndex(getDefaultState().withProperty(FACING, EnumFacing.UP),
          meta - META_UPRIGHT_CHOICES + 1);
    }
    if (meta >= META_SIDEWAYS_FINIAL && meta < META_SIDEWAYS_FINIAL + 4) {
      return getDefaultState()
          .withProperty(FACING, EnumFacing.byIndex(meta - META_SIDEWAYS_FINIAL + 2))
          .withProperty(TOP, TopStyle.FINIAL);
    }
    return super.getStateFromMeta(meta);
  }

  /** The owner's choices as one number, 0 for every default. */
  private static int choiceIndex(IBlockState state) {
    return state.getValue(TOP).ordinal() * CHOICES_PER_TOP + state.getValue(BASE).ordinal();
  }

  private static IBlockState withChoiceIndex(IBlockState state, int choice) {
    TopStyle[] tops = TopStyle.values();
    return state
        .withProperty(TOP, tops[Math.min(choice / CHOICES_PER_TOP, tops.length - 1)])
        .withProperty(BASE, BaseStyle.values()[choice % CHOICES_PER_TOP]);
  }

  /**
   * The world direction of the end the {@link #TOP} choice is about: up for an upright pole,
   * whichever way round it was placed, and the facing for one on its side.
   *
   * @param facing the pole's facing
   *
   * @return the end a finial can stand on
   */
  public static EnumFacing topEnd(EnumFacing facing) {
    return facing.getAxis() == EnumFacing.Axis.Y ? EnumFacing.UP : facing;
  }

  /**
   * The flank mounts come from the superclass's actual state; this adds what each end of the
   * shaft shows, for the model ({@code ConcretePoleModels}).
   */
  @Override
  public @NotNull IBlockState getExtendedState(@NotNull IBlockState state,
      @NotNull IBlockAccess worldIn, @NotNull BlockPos pos) {
    if (!(state instanceof IExtendedBlockState)) {
      return state;
    }
    EnumFacing facing = state.getValue(FACING);
    TopStyle top = state.getValue(TOP);
    BaseStyle base = state.getValue(BASE);
    return ((IExtendedBlockState) state)
        .withProperty(END_NORTH, endStyle(worldIn, pos, facing,
            BlockTrafficPolePedestal.endDirection(facing, true), top, base))
        .withProperty(END_SOUTH, endStyle(worldIn, pos, facing,
            BlockTrafficPolePedestal.endDirection(facing, false), top, base));
  }

  /**
   * Decides what one end of the shaft shows from the block beyond it. The pedestal pole's rules,
   * in the same order, plus the tenon.
   *
   * @param worldIn the world
   * @param pos     the pole's position
   * @param facing  the pole's facing
   * @param end     the world direction of the end being decided
   * @param top     the owner's choice of top
   * @param base    the owner's choice of base
   *
   * @return what that end shows
   */
  private static EndStyle endStyle(IBlockAccess worldIn, BlockPos pos, EnumFacing facing,
      EnumFacing end, TopStyle top, BaseStyle base) {
    BlockPos beyond = pos.offset(end);
    Block beyondBlock = worldIn.getBlockState(beyond).getBlock();

    // Another concrete pole continues the shaft: seamless, whatever its profile or facing.
    if (isConcretePole(beyondBlock)) {
      return EndStyle.NONE;
    }

    // A post light slips over the tenon.
    if (beyondBlock instanceof ICsmPostTopFixture) {
      return EndStyle.TENON;
    }

    // Nothing worth abutting: air, plants, snow layers, water. The shaft ends in the open.
    if (worldIn.isAirBlock(beyond) || beyondBlock.isReplaceable(worldIn, beyond)
        || isNaturalClutter(beyondBlock)) {
      return top == TopStyle.FINIAL && end == topEnd(facing) ? EndStyle.FINIAL : EndStyle.CAP;
    }

    // Standing vertically on something that is not itself pole hardware: the plinth. Another
    // pole type below, or a CSM block that draws its own mounting hardware, meets it flush.
    if (end == EnumFacing.DOWN && facing.getAxis() == EnumFacing.Axis.Y
        && !(beyondBlock instanceof AbstractBlockTrafficPole)
        && !(beyondBlock instanceof ICsmTrafficPoleIgnored)) {
      switch (base) {
        case OTHER:
          return EndStyle.BASEALT;
        case NONE:
          return EndStyle.NONE;
        default:
          return EndStyle.BASE;
      }
    }
    return EndStyle.NONE;
  }

  /**
   * Whether a block continues the shaft: a concrete pole, or a legacy piece that has not yet
   * retired into one. Without the second, a pole stacked on a legacy base drew a plinth of its
   * own on top of it, and one under a legacy top a cap inside it, until the random tick that
   * converts the piece came round.
   *
   * @param block the block beyond the shaft end
   *
   * @return {@code true} if the shaft runs on into it
   */
  private static boolean isConcretePole(Block block) {
    if (block instanceof BlockTrafficPoleConcrete) {
      return true;
    }
    if (block instanceof ICsmRetiringBlock) {
      String replacement = ((ICsmRetiringBlock) block).getReplacementBlockId();
      return replacement != null
          && CsmRegistry.getBlock(replacement) instanceof BlockTrafficPoleConcrete;
    }
    return false;
  }

  /**
   * Whether a block is one of the vanilla natural/decorative blocks the pole family ignores for
   * mounting. An end against them still wears its cap. The CSM opt-out marker is left out on
   * purpose, as in {@link BlockTrafficPolePedestal}: a signal head on the pole top is solid
   * hardware the shaft should run straight into. A {@link ICsmTrafficPoleBystander} is not
   * hardware, so it counts as clutter, as vanilla leaves and carpet do.
   *
   * @param block the block beyond the shaft end
   *
   * @return {@code true} if the block is clutter the end should ignore
   */
  static boolean isNaturalClutter(Block block) {
    if (block instanceof ICsmTrafficPoleBystander) {
      return true;
    }
    Class<?> blockClass = block.getClass();
    for (Class<?> ignored : IGNORE_BLOCK) {
      if (ignored != ICsmTrafficPoleIgnored.class && ignored.isAssignableFrom(blockClass)) {
        return true;
      }
    }
    return false;
  }
}
