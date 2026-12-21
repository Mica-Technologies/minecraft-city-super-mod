package com.micatechnologies.minecraft.csm.transit.conveyor;

import net.minecraft.util.math.AxisAlignedBB;

/**
 * A swing-arm or pop-up diverter's, or a right-angle transfer's, tile entity: a router's, plus,
 * on the client only, when its moving part last fired and to which side. The client learns of
 * a firing from the route packet the server sends for every routed item
 * ({@link ConveyorRoutePacket}), so firing costs no packet of its own; its renderer
 * ({@link TileEntityConveyorGateRenderer}) draws the moving part only while it is firing.
 *
 * @since 2026.12
 */
public class TileEntityConveyorGate extends TileEntityConveyorRouter {

  /** How long a swing arm or pop-up wheels stay out for one item. */
  public static final int FIRE_TICKS = 16;
  /** How long a transfer's strips are up for one item: to the middle, the wait, and off. */
  public static final int TRANSFER_FIRE_TICKS = 8 + ConveyorMotion.TRANSFER_TICKS + 10;

  private transient long fireStart = Long.MIN_VALUE;
  private transient boolean fireRight;

  /** The client saw an item routed {@code exit} here, going {@code straight} on otherwise. */
  public void fired(int exit, int straight, long now) {
    if (exit == straight || !ConveyorDirs.valid(exit)) {
      return;
    }
    fireStart = now;
    fireRight = exit == ConveyorDirs.right(straight);
  }

  /** Ticks since it fired (with the partial tick), or -1 if it is not firing. */
  public float firingFor(long now, float partial, int length) {
    if (fireStart == Long.MIN_VALUE) {
      return -1;
    }
    float t = (now - fireStart) + partial;
    return t >= 0 && t < length ? t : -1;
  }

  public boolean isFireRight() {
    return fireRight;
  }

  @Override
  public AxisAlignedBB getRenderBoundingBox() {
    return new AxisAlignedBB(pos, pos.add(1, 1, 1));
  }
}
