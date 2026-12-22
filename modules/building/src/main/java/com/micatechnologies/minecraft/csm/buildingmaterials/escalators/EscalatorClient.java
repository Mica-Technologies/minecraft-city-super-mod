package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.codeutils.CsmLifecycleHooks;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The client's half of the planner: the screen, the preview, and the last pair of landings, so a
 * click in the air after a preview opens the screen again. Installed from the Building client
 * proxy ({@link #register}); forgets everything on disconnect.
 *
 * @version 1.0
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class EscalatorClient implements EscalatorClientHooks.Client {

  @Nullable
  private static BlockPos lastFirst;
  @Nullable
  private static BlockPos lastSecond;

  private EscalatorClient() {
  }

  public static void register() {
    EscalatorClientHooks.install(new EscalatorClient());
    EscalatorPreview.register();
    EscalatorCellModel.register();
    CsmLifecycleHooks.onClientDisconnect(EscalatorClient::forget);
  }

  /** Forgets the last landings and hides the preview (after a build, or starting over). */
  static void forget() {
    lastFirst = null;
    lastSecond = null;
    EscalatorPreview.hide();
  }

  @Override
  public void openPlanner(BlockPos first, BlockPos second) {
    lastFirst = first;
    lastSecond = second;
    Minecraft.getMinecraft().displayGuiScreen(new EscalatorPlannerGui(first, second));
  }

  @Override
  public void openSettings(BlockPos cell) {
    TileEntity te = Minecraft.getMinecraft().world.getTileEntity(cell);
    if (te instanceof TileEntityEscalatorCell && ((TileEntityEscalatorCell) te).hasRun()) {
      Minecraft.getMinecraft().displayGuiScreen(
          new EscalatorPlannerGui(cell, (TileEntityEscalatorCell) te));
    }
  }

  @Override
  public boolean reopenPlanner() {
    if (lastFirst == null || lastSecond == null) {
      return false;
    }
    Minecraft.getMinecraft().displayGuiScreen(new EscalatorPlannerGui(lastFirst, lastSecond));
    return true;
  }

  @Override
  public void clear() {
    forget();
  }
}
