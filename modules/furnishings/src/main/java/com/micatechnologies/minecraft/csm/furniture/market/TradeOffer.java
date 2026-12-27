package com.micatechnologies.minecraft.csm.furniture.market;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/**
 * The terms a customer was shown, as one short text: what is for sale, in which currency, how
 * much of it and for how much. The server writes it and sends it with what the screen shows, the
 * screen sends it back with a click, and the server trades only if it would still write the same:
 * a price or an item changed in between is refused, never charged. The text is only ever compared,
 * so a client can gain nothing by inventing one.
 *
 * @since 2026.12
 */
public final class TradeOffer {

  /** The longest an offer is, in bytes. */
  public static final int MAX_BYTES = 512;

  private TradeOffer() {
  }

  /**
   * Writes an offer.
   *
   * @param item  the item, whose count does not matter
   * @param money whether the prices are money rather than emeralds
   * @param terms the amounts and prices
   *
   * @return the offer
   */
  public static String of(ItemStack item, boolean money, Object... terms) {
    ResourceLocation id = item.getItem().getRegistryName();
    StringBuilder text = new StringBuilder(money ? "$" : "E");
    for (Object term : terms) {
      text.append('|').append(term);
    }
    // The item last, so that a very long name is what is cut
    text.append('|').append(item.getMetadata()).append('|')
        .append(item.hasTagCompound() ? item.getTagCompound().hashCode() : 0).append('|')
        .append(id);
    return CsmPacketUtils.truncateUtf8(text.toString(), MAX_BYTES);
  }
}
