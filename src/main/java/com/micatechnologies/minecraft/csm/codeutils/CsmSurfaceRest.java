package com.micatechnologies.minecraft.csm.codeutils;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;

/**
 * The registry that tells a small piece set on top of furniture how far down to draw itself so
 * that it stands on the furniture's working surface instead of hovering at the top of the cell
 * above it: a monitor set on a reception desk drops 4 sixteenths, past the transaction counter
 * onto the receptionist's work surface at a desk's height.
 *
 * <p>Core knows no furniture. The module that owns the furniture registers a {@link Provider}
 * from its pre-initialization (Furniture &amp; Novelties registers its {@code SurfaceRest}), and a
 * piece in any other module (the Technology module's computers, monitors and keyboards) asks
 * here through {@link ICsmSurfaceRested}, so neither module depends on the other.</p>
 *
 * <p>The drop is read from the world every time it is asked, never stored: a piece follows the
 * furniture under it when that furniture is replaced or taken away.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public final class CsmSurfaceRest {

  /**
   * The furthest a piece is ever drawn down, in sixteenths: anything further is not a surface
   * this was written for, and a piece sunk through a block is worse than one hovering over it.
   *
   * @since 1.0
   */
  public static final double MAX_DROP = 12.0;

  /**
   * Says how far below its own cell a piece at a position stands, from what is under it.
   *
   * @since 1.0
   */
  @FunctionalInterface
  public interface Provider {

    /**
     * How far below its cell the piece at {@code pos} is drawn, in sixteenths, standing on the
     * block below it; zero when that block is not one this provider knows.
     *
     * @param world the block access to read from
     * @param pos   the piece's position, not the furniture's
     *
     * @return the drop in sixteenths, zero for none
     *
     * @since 1.0
     */
    double dropAt(IBlockAccess world, BlockPos pos);
  }

  /**
   * The registered providers, in registration order.
   *
   * @since 1.0
   */
  private static final List<Provider> PROVIDERS = new ArrayList<>();

  /**
   * Utility class; not instantiable.
   *
   * @since 1.0
   */
  private CsmSurfaceRest() {
    throw new AssertionError("CsmSurfaceRest is a static registry and must not be instantiated");
  }

  /**
   * Registers a provider. Call this from a mod's pre-initialization.
   *
   * @param provider the provider
   *
   * @since 1.0
   */
  public static void register(Provider provider) {
    if (provider != null) {
      PROVIDERS.add(provider);
    }
  }

  /**
   * How far below its cell the piece at {@code pos} stands, in sixteenths: the first provider
   * that knows the block below it, or zero.
   *
   * @param world the block access to read from
   * @param pos   the piece's position
   *
   * @return the drop in sixteenths, between zero and {@link #MAX_DROP}
   *
   * @since 1.0
   */
  public static double dropAt(IBlockAccess world, BlockPos pos) {
    if (world == null || pos == null) {
      return 0.0;
    }
    for (Provider provider : PROVIDERS) {
      double drop = provider.dropAt(world, pos);
      if (drop > 0.0) {
        return Math.min(drop, MAX_DROP);
      }
    }
    return 0.0;
  }

  /**
   * The vertical offset the piece at {@code pos} is drawn at, in blocks: at most zero.
   *
   * @param world the block access to read from
   * @param pos   the piece's position
   *
   * @return the offset in blocks
   *
   * @since 1.0
   */
  public static double offsetAt(IBlockAccess world, BlockPos pos) {
    return -dropAt(world, pos) / 16.0;
  }

  /**
   * The offset as a vector, for {@code Block#getOffset}.
   *
   * @param world the block access to read from
   * @param pos   the piece's position
   *
   * @return the offset, only vertical
   *
   * @since 1.0
   */
  public static Vec3d offsetVectorAt(IBlockAccess world, BlockPos pos) {
    double offset = offsetAt(world, pos);
    return offset == 0.0 ? Vec3d.ZERO : new Vec3d(0.0, offset, 0.0);
  }
}
