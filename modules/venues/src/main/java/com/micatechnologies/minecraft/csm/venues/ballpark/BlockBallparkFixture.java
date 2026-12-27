package com.micatechnologies.minecraft.csm.venues.ballpark;

import static com.micatechnologies.minecraft.csm.codeutils.RotationUtils.box16;

import com.micatechnologies.minecraft.csm.venues.BlockVenueFixture;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * A ballpark fixture that is one block turned to a facing: home plate, a base, the pitcher's
 * rubber, the dugout's helmet rack, bat rack and water cooler, the batting cage's roof net and
 * the pitching machine. Some keep a variant in bits 2-3:
 *
 * <ul>
 *   <li>{@code home_plate}: 0 its point on the block's back edge, as the field lays it (the
 *   plate's point is home's corner, where the foul lines meet), 1 centred in the block;</li>
 *   <li>{@code baseball_base}, {@code softball_base}: 0 first, 1 second, 2 third base, each
 *   placed off the block's middle to where a full-size diamond laid with its centre line along
 *   the grid puts it and turned 45 degrees to the base paths; 3 centred and square to the
 *   block. Softball's first base is the double base, its orange half in foul ground.</li>
 * </ul>
 *
 * <p><b>Metadata</b>: bits 0-1 the facing (S 0, W 1, N 2, E 3): the field's centre line, towards
 * centre field, for the plate and the bases; the way the rack or machine faces otherwise. A
 * sneak-click with an empty hand steps the variant.</p>
 *
 * @since 2026.10
 */
public class BlockBallparkFixture extends BlockVenueFixture {

  /** Which fixture. */
  public enum Kind {
    /** Home plate. */
    HOME_PLATE(2, "home_plate", Material.ROCK, SoundType.STONE, box16(0, 0, 0, 16, 0.6, 16), true),
    /** A base. */
    BASE(4, "base", Material.CLOTH, SoundType.CLOTH, box16(0, 0, 0, 16, 1.6, 16), true),
    /** The pitcher's rubber, flush in any ground. */
    RUBBER(1, null, Material.ROCK, SoundType.STONE, box16(3, 0, 6.5, 13, 0.6, 9.5), true),
    /** Helmet cubbies against the dugout wall. */
    HELMET_RACK(1, null, Material.IRON, SoundType.METAL, box16(0.5, 2, 10, 15.5, 15, 16), false),
    /** A bat rack against the dugout wall. */
    BAT_RACK(1, null, Material.WOOD, SoundType.WOOD, box16(1, 0, 11, 15, 14.6, 15.5), false),
    /** A ten-gallon water cooler on its stand. */
    WATER_COOLER(1, null, Material.IRON, SoundType.METAL, box16(3, 0, 3.5, 15, 15.5, 12.5), false),
    /** A batting cage's roof net at the top of its cell: no collision. */
    NET_ROOF(1, null, Material.CLOTH, SoundType.CLOTH, box16(0, 15, 0, 16, 16, 16), false),
    /** A two-wheel pitching machine on its stand. */
    PITCHING_MACHINE(1, null, Material.IRON, SoundType.METAL, box16(2, 0, 2, 14, 15, 15), false);

    final int variants;
    @Nullable
    final String key;
    final Material material;
    final SoundType sound;
    final AxisAlignedBB box;
    final boolean flat;

    Kind(int variants, @Nullable String key, Material material, SoundType sound,
        AxisAlignedBB box, boolean flat) {
      this.variants = variants;
      this.key = key;
      this.material = material;
      this.sound = sound;
      this.box = box;
      this.flat = flat;
    }
  }

  private final Kind kind;

  /**
   * Constructs a fixture.
   *
   * @param registryName its registry name
   * @param kind         which fixture
   */
  public BlockBallparkFixture(String registryName, Kind kind) {
    super(registryName, kind.material, kind.sound, kind.flat ? 0.8F : 1.5F, kind.variants,
        kind.box, kind != Kind.NET_ROOF);
    this.kind = kind;
  }

  @Override
  protected ITextComponent variantMessage(int v) {
    return new TextComponentTranslation("csm.venues.ballpark.variant",
        new TextComponentTranslation("csm.venues.ballpark.variant." + kind.key + "." + v));
  }
}
