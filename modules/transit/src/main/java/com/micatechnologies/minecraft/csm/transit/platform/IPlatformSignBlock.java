package com.micatechnologies.minecraft.csm.transit.platform;

import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import javax.annotation.Nonnull;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/**
 * A block whose sign is stepped by a click and kept in a {@link TileEntityPlatformSign}
 * ({@link PlatformSigns}).
 *
 * @since 2026.12
 */
public interface IPlatformSignBlock extends ICsmTileEntityProvider {

  @Override
  default Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityPlatformSign.class;
  }

  @Override
  default String getTileEntityName() {
    return PlatformSigns.TILE_ENTITY_NAME;
  }

  @Override
  default TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityPlatformSign();
  }
}
