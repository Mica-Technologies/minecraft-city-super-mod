package com.micatechnologies.minecraft.csm.transit;

import com.micatechnologies.minecraft.csm.codeutils.gui.ICsmGuiProvider;
import com.micatechnologies.minecraft.csm.transit.airport.BlockSplitFlapBoard;
import com.micatechnologies.minecraft.csm.transit.airport.GuiSplitFlapBoard;
import com.micatechnologies.minecraft.csm.transit.airport.TileEntitySplitFlapBoard;
import com.micatechnologies.minecraft.csm.transit.arrival.BlockBusArrivalBoard;
import com.micatechnologies.minecraft.csm.transit.arrival.GuiBusStopInfo;
import com.micatechnologies.minecraft.csm.transit.arrival.TileEntityBusArrivalBoard;
import com.micatechnologies.minecraft.csm.transit.fare.BlockFareGate;
import com.micatechnologies.minecraft.csm.transit.fare.BlockFareVendingMachine;
import com.micatechnologies.minecraft.csm.transit.fare.FareGateConfigGui;
import com.micatechnologies.minecraft.csm.transit.fare.FareVendingGui;
import com.micatechnologies.minecraft.csm.transit.fare.TileEntityFareGate;
import com.micatechnologies.minecraft.csm.transit.conveyor.BlockConveyor;
import com.micatechnologies.minecraft.csm.transit.conveyor.BlockConveyorWarning;
import com.micatechnologies.minecraft.csm.transit.conveyor.ConveyorType;
import com.micatechnologies.minecraft.csm.transit.conveyor.GuiConveyorFilter;
import com.micatechnologies.minecraft.csm.transit.conveyor.GuiConveyorTags;
import com.micatechnologies.minecraft.csm.transit.conveyor.GuiConveyorWarning;
import com.micatechnologies.minecraft.csm.transit.conveyor.TileEntityConveyorRouter;
import com.micatechnologies.minecraft.csm.transit.conveyor.TileEntityConveyorWarning;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The transit module's screens, handed to Core's GUI handler through {@code CsmGuiRegistry}: the
 * fare vending machine (16), the fare gate's configuration (17) and the arrival board's and info
 * totem's editor (80, {@code BlockBusArrivalBoard.GUI_ID}) and the split-flap board's (81,
 * {@code BlockSplitFlapBoard.GUI_ID}), the conveyor diverter's and screening machine's filter
 * (83, {@code BlockConveyor.GUI_ID}), the conveyor warning devices' settings (84,
 * {@code BlockConveyorWarning.GUI_ID}) and the bag tag printer's and reader's codes (85,
 * {@code BlockConveyor.TAG_GUI_ID}). GUI ids are global across the
 * mod; both kept the ids they had before the fare equipment moved here from Technology. The large
 * hanging sign's editor (46) is Core's, shared by every wayfinding panel.
 *
 * @since 2026.9
 */
public class TransitGuiProvider implements ICsmGuiProvider {

  @Nullable
  @Override
  public Object getClientGuiElement(int id, EntityPlayer player, World world, BlockPos pos) {
    if (id == BlockFareVendingMachine.GUI_ID
        && world.getBlockState(pos).getBlock() instanceof BlockFareVendingMachine) {
      return new FareVendingGui(pos);
    }
    if (id == BlockBusArrivalBoard.GUI_ID) {
      TileEntity tileEntity = world.getTileEntity(pos);
      if (tileEntity instanceof TileEntityBusArrivalBoard) {
        return new GuiBusStopInfo((TileEntityBusArrivalBoard) tileEntity);
      }
    }
    if (id == BlockSplitFlapBoard.GUI_ID) {
      TileEntity tileEntity = world.getTileEntity(pos);
      if (tileEntity instanceof TileEntitySplitFlapBoard) {
        return new GuiSplitFlapBoard((TileEntitySplitFlapBoard) tileEntity);
      }
    }
    if (id == BlockFareGate.OP_CONFIG_GUI_ID) {
      TileEntity tileEntity = world.getTileEntity(pos);
      if (tileEntity instanceof TileEntityFareGate) {
        return new FareGateConfigGui((TileEntityFareGate) tileEntity);
      }
    }
    if (id == BlockConveyor.GUI_ID) {
      TileEntity tileEntity = world.getTileEntity(pos);
      if (tileEntity instanceof TileEntityConveyorRouter
          && world.getBlockState(pos).getBlock() instanceof BlockConveyor) {
        return new GuiConveyorFilter((TileEntityConveyorRouter) tileEntity,
            ((BlockConveyor) world.getBlockState(pos).getBlock()).getType()
                == ConveyorType.SCREENING);
      }
    }
    if (id == BlockConveyor.TAG_GUI_ID) {
      TileEntity tileEntity = world.getTileEntity(pos);
      if (tileEntity instanceof TileEntityConveyorRouter
          && world.getBlockState(pos).getBlock() instanceof BlockConveyor) {
        return new GuiConveyorTags((TileEntityConveyorRouter) tileEntity,
            ((BlockConveyor) world.getBlockState(pos).getBlock()).getType()
                == ConveyorType.TAG_READER);
      }
    }
    if (id == BlockConveyorWarning.GUI_ID) {
      TileEntity tileEntity = world.getTileEntity(pos);
      if (tileEntity instanceof TileEntityConveyorWarning
          && world.getBlockState(pos).getBlock() instanceof BlockConveyorWarning) {
        return new GuiConveyorWarning((TileEntityConveyorWarning) tileEntity,
            ((BlockConveyorWarning) world.getBlockState(pos).getBlock()).getKind().sounds);
      }
    }
    return null;
  }
}
