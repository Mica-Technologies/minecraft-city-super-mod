package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;

/**
 * Which blocks join as one piece whatever their colour or finish (#428): a red rug and a navy rug
 * lie as one rug, an orange water-filled barrier and a white one stand as one wall, a walnut
 * dining table and an oak one make one long table. Each still draws its own colour.
 *
 * <p>A family is the block's class and its registry name without its last word, which is the
 * colour, finish or livery in every family this is used for: {@code rug_red} and
 * {@code rug_southwest} are both {@code rug}, {@code canopy_deck_flat_cityline} and
 * {@code canopy_deck_flat_verdant} both {@code canopy_deck_flat}, while {@code bath_mat_white} is a
 * {@code bath_mat} and joins no rug. Only use it for a class whose names are built that way.</p>
 *
 * @since 2026.12
 */
public final class CsmJoinFamilies {

  private CsmJoinFamilies() {
  }

  /**
   * Whether two blocks are the same thing in any colour or finish.
   *
   * @param self  the block asking
   * @param other its neighbour
   *
   * @return whether they join as one piece
   *
   * @since 2026.12
   */
  public static boolean same(Block self, @Nullable Block other) {
    if (other == self) {
      return true;
    }
    if (other == null || other.getClass() != self.getClass()) {
      return false;
    }
    String a = family(self.getRegistryName());
    return a != null && a.equals(family(other.getRegistryName()));
  }

  /**
   * A registry name without its last word: the family it belongs to.
   *
   * @param name a registry name
   *
   * @return the family, or null for none
   *
   * @since 2026.12
   */
  @Nullable
  public static String family(@Nullable ResourceLocation name) {
    return name == null ? null : family(name.getPath());
  }

  /**
   * A registry path without its last word.
   *
   * @param path a registry path, such as {@code rug_red}
   *
   * @return the family, such as {@code rug}; a path of one word is its own family
   *
   * @since 2026.12
   */
  public static String family(String path) {
    int cut = path.lastIndexOf('_');
    return cut <= 0 ? path : path.substring(0, cut);
  }
}
