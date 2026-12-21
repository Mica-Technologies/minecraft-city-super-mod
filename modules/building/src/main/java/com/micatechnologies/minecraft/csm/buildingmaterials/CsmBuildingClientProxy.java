package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorClient;
import com.micatechnologies.minecraft.csm.buildingmaterials.plaques.PlaqueBakedModel;
import com.micatechnologies.minecraft.csm.codeutils.CsmBakedModelWrappers;
import com.micatechnologies.minecraft.csm.codeutils.CsmLifecycleHooks;
import com.micatechnologies.minecraft.csm.constructionsite.JobTrailerRenderUpdater;
import com.micatechnologies.minecraft.csm.constructionsite.ScaffoldClimbHandler;
import com.micatechnologies.minecraft.csm.constructionsite.TileEntityCraneHead;
import com.micatechnologies.minecraft.csm.constructionsite.TileEntityCraneHeadRenderer;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The building module's proxy on the client: the site climb handler, and the crane head's and
 * the moving garage door's and the swinging door's renderers, and the glazed doors' split model.
 *
 * @version 1.0
 * @since 2026.9
 */
public class CsmBuildingClientProxy extends CsmBuildingCommonProxy {

  @Override
  public void preInit(FMLPreInitializationEvent event) {
    // Jump-to-climb for scaffolding and crane masts. The client decides its own player's
    // movement, so this lives here and nowhere else.
    ScaffoldClimbHandler.register();
    // A job trailer face's inside or outside depends on trailer further off than the game
    // rebuilds round a changed block.
    JobTrailerRenderUpdater.register();
    // The crane head renderer's lists are not in a CsmDisplayListCache, so release them on
    // disconnect here.
    CsmLifecycleHooks.onClientDisconnect(TileEntityCraneHeadRenderer::releaseAll);
    // The custom door's baked model and moving-door renderer. Its block was made in Core's preInit.
    if (BlockCustomDoor.instance() != null) {
      CustomDoorRenderer.register(BlockCustomDoor.instance());
    }
    // A glazed door's glass in the translucent pass and its hardware in the cutout pass.
    CsmBakedModelWrappers.register(DoorLayerModel::wrap);
    // A door between panes moved to the panes' plane (#395); outside the pass split above.
    CsmBakedModelWrappers.register(DoorCentringModel::wrap);
    // A room plate's number and name, baked into the chunk from its tile entity.
    RoomPlateBakedModel.register();
    // An address plaque's plate, number and street line, baked from its tile entity.
    PlaqueBakedModel.register();
    // A glazing window's frame, sashes and trim, baked from its shape; its stack rebuilt whole.
    GlazingWindowBakedModel.register();
    // The escalator planner's screen and preview, and the escalator cells' baked model.
    EscalatorClient.register();
  }

  @Override
  public void init(FMLInitializationEvent event) {
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityCraneHead.class,
        new TileEntityCraneHeadRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityGarageDoor.class,
        new TileEntityGarageDoorRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityFoldingGrille.class,
        new TileEntityFoldingGrilleRenderer());
    ClientRegistry.bindTileEntitySpecialRenderer(TileEntityDoorSwing.class,
        new TileEntityDoorSwingRenderer());
  }
}
