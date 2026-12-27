package com.micatechnologies.minecraft.csm.furniture.market.pawn;

import com.micatechnologies.minecraft.csm.codeutils.CsmContainer;
import javax.annotation.Nullable;

/**
 * A pawn counter's screen, the pawn one or the resale one: what is in its slots is quoted by the
 * server, which sends the quotes ({@link PawnQuotePacket}) whenever the slots change. The client
 * only shows them.
 *
 * @since 2026.12
 */
public abstract class AbstractContainerPawn extends CsmContainer {

  protected final TileEntityPawnCounter counter;

  /** Server: what was last quoted, so quotes go out only when it changes. */
  @Nullable
  private String quoted;
  /** Client: the latest quote. */
  @Nullable
  private PawnQuotePacket quote;

  protected AbstractContainerPawn(TileEntityPawnCounter counter) {
    super(counter);
    this.counter = counter;
  }

  public TileEntityPawnCounter getCounter() {
    return counter;
  }

  /** Server: a text that changes whenever the quotes would. */
  protected abstract String quoteKey();

  /** Server: works the quotes out and sends them to whoever has the screen open. */
  protected abstract void sendQuotes();

  /** Server: quotes again at the next change check, even if nothing has changed. */
  void requote() {
    quoted = null;
  }

  @Override
  public void detectAndSendChanges() {
    super.detectAndSendChanges();
    if (counter.getWorld() == null || counter.getWorld().isRemote) {
      return;
    }
    String key = quoteKey();
    if (!key.equals(quoted)) {
      quoted = key;
      sendQuotes();
    }
  }

  /** Client: keeps the latest quote. */
  void setQuote(PawnQuotePacket quote) {
    this.quote = quote;
  }

  /** Client: the latest quote, or null before the first arrives. */
  @Nullable
  public PawnQuotePacket getQuote() {
    return quote;
  }
}
