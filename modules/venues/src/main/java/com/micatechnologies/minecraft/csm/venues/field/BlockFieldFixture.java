package com.micatechnologies.minecraft.csm.venues.field;

import static com.micatechnologies.minecraft.csm.codeutils.RotationUtils.box16;

import com.micatechnologies.minecraft.csm.venues.BlockVenueFixture;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * A football or soccer sideline fixture: an end zone pylon, the down box (its number, 1-4, the
 * variant), a chain stake, a length of the ten yard chain lying on the ground, a sideline heater,
 * a misting fan, a corner flag or the fourth official's board. Decor: baked models, nothing ticks.
 *
 * <p><b>Metadata</b>: bits 0-1 the facing (S 0, W 1, N 2, E 3); for the down box bits 2-3 the
 * down less one. A sneak-click with an empty hand on the down box steps the down. The pylon, the
 * chain and the flag have no collision.</p>
 *
 * @since 2026.10
 */
public class BlockFieldFixture extends BlockVenueFixture {

  /** Which fixture. */
  public enum Kind {
    /** An end zone pylon: soft orange foam, 4 in square and 18 in tall. */
    PYLON(1, Material.CLOTH, SoundType.CLOTH, box16(6.75, 0, 6.75, 9.25, 7.5, 9.25), false),
    /** The down box: a pole with the down on a box at its top. */
    DOWN_BOX(4, Material.IRON, SoundType.METAL, box16(6.5, 0, 6.5, 9.5, 24, 9.5), true),
    /** A chain stake: a pole with a red head. */
    CHAIN_STAKE(1, Material.IRON, SoundType.METAL, box16(6.5, 0, 6.5, 9.5, 24, 9.5), true),
    /** A length of the ten yard chain, lying along the facing's axis. */
    CHAIN(1, Material.IRON, SoundType.METAL, box16(7, 0, 0, 9, 1, 16), false),
    /** A sideline heater: a propane cylinder, a mast, a burner and a reflector. */
    HEATER(1, Material.IRON, SoundType.METAL, box16(4.5, 0, 4.5, 11.5, 24, 11.5), true),
    /** A misting drum fan on a wheeled stand. */
    FAN(1, Material.IRON, SoundType.METAL, box16(1.5, 0, 3, 14.5, 17, 14), true),
    /** A soccer corner flag on its post. */
    CORNER_FLAG(1, Material.CLOTH, SoundType.CLOTH, box16(7, 0, 7, 9, 24, 9), false),
    /** The fourth official's board on a stand. */
    BOARD(1, Material.IRON, SoundType.METAL, box16(3, 0, 6, 13, 18, 10), true);

    final int variants;
    final Material material;
    final SoundType sound;
    final AxisAlignedBB box;
    final boolean solid;

    Kind(int variants, Material material, SoundType sound, AxisAlignedBB box, boolean solid) {
      this.variants = variants;
      this.material = material;
      this.sound = sound;
      this.box = box;
      this.solid = solid;
    }
  }

  private final Kind kind;

  /**
   * Constructs a fixture.
   *
   * @param registryName its registry name
   * @param kind         which fixture
   */
  public BlockFieldFixture(String registryName, Kind kind) {
    super(registryName, kind.material, kind.sound, 1.0F, kind.variants, kind.box, kind.solid);
    this.kind = kind;
  }

  @Override
  protected ITextComponent variantMessage(int v) {
    return new TextComponentTranslation("csm.venues.football.down", v + 1);
  }
}
