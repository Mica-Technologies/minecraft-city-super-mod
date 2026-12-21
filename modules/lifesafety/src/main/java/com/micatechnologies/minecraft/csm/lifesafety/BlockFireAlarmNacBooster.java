package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import com.micatechnologies.minecraft.csm.lifesafety.fireprotection.BlockFireProtectionProp;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/**
 * The NAC booster power supply ({@code fire_alarm_nac_booster}): a red wall cabinet, after the
 * Simplex 4009 NAC extender and the Edwards BPS booster, that drives the notification appliances
 * of a far part of a building for its panel. See {@link TileEntityFireAlarmNacBooster}.
 *
 * <p>Wired with the fire alarm linker: with a panel selected, click the booster (it is linked to
 * the panel, and becomes the linker's selection); then click the horns, strobes and speakers it
 * drives. A plain right-click without a linker says what it follows and what it is doing.
 * {@code gen_fire_protection.py} writes its model, texture, blockstate and names.</p>
 *
 * @since 2026.12
 */
public class BlockFireAlarmNacBooster extends BlockFireProtectionProp implements
    ICsmTileEntityProvider {

  /**
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths: {x0, y0, z0, x1, y1, z1}
   */
  public BlockFireAlarmNacBooster(String registryName, int[] box) {
    super(registryName, box, false);
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    Item held = player.getHeldItem(hand).getItem();
    if (held instanceof ItemFireAlarmLinker || held instanceof ItemFireAlarmConfigTool) {
      return false;   // the linker links it
    }
    if (hand != EnumHand.MAIN_HAND) {
      return true;
    }
    if (!world.isRemote) {
      TileEntity te = world.getTileEntity(pos);
      if (te instanceof TileEntityFireAlarmNacBooster) {
        player.sendMessage(new TextComponentString(
            ((TileEntityFireAlarmNacBooster) te).describeStatus()));
      }
    }
    return true;
  }

  @Override
  public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip,
      ITooltipFlag flag) {
    super.addInformation(stack, world, tooltip, flag);
    tooltip.add(net.minecraft.client.resources.I18n.format("csm.fire_alarm_nac_booster.note"));
    tooltip.add(net.minecraft.client.resources.I18n.format("csm.fire_alarm_nac_booster.howto"));
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityFireAlarmNacBooster.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityfirealarmnacbooster";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityFireAlarmNacBooster();
  }
}
