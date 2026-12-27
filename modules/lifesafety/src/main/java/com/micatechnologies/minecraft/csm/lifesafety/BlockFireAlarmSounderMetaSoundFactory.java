package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Factory for sounders offering a CHOICE OF TWO tones, kept in the block's own metadata.
 * Sneak-right-click cycles the tone and reports the new one. Used as is by devices with no strobe;
 * {@link BlockFireAlarmSounderStrobeMetaSoundFactory} adds a strobe.
 *
 * <p>Two is the limit, and the reason is arithmetic: metadata has four bits, a NSEWUD appliance
 * spends six values of it on rotation, and 6 x 2 = 12 is the last multiple that fits. An appliance
 * wanting more has to keep the choice in a tile entity instead, which is what
 * {@link BlockFireAlarmSoundIndexFactory} is for. Where a sound is fixed altogether,
 * {@link BlockFireAlarmSounderFactory} is simpler than either.</p>
 *
 * @since 2026.12
 */
public class BlockFireAlarmSounderMetaSoundFactory extends AbstractBlockFireAlarmSounder {

  /** What the message on a change calls the sound of a horn. */
  public static final String ALARM_HORN_SOUND = "Alarm horn sound";
  /** What the message on a change calls the sound of any other sounder. */
  public static final String ALARM_SOUND = "Alarm sound";

  /**
   * The tone selection. One property object serves every instance: a block state property is
   * compared by name and type, so sharing it is what lets these blocks be built by a factory
   * rather than a class apiece.
   */
  public static final PropertyInteger SOUND = PropertyInteger.create("sound", 0, 1);

  private final AxisAlignedBB boundingBox;
  private final String[] soundResourceNames;
  private final String[] soundDisplayNames;
  private final String soundNoun;

  /**
   * @param registryName       the block's registry name
   * @param boundingBox        its box, facing north
   * @param soundResourceNames its two sounds
   * @param soundDisplayNames  their names, in the same order
   * @param soundNoun          {@link #ALARM_HORN_SOUND} or {@link #ALARM_SOUND}
   */
  public BlockFireAlarmSounderMetaSoundFactory(String registryName, AxisAlignedBB boundingBox,
      String[] soundResourceNames, String[] soundDisplayNames, String soundNoun) {
    super(registryName);
    this.boundingBox = boundingBox;
    this.soundResourceNames = soundResourceNames;
    this.soundDisplayNames = soundDisplayNames;
    this.soundNoun = soundNoun;
  }

  @Override
  public String getSoundResourceName(IBlockState blockState) {
    return soundResourceNames[blockState.getValue(SOUND)];
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return boundingBox;
  }

  @Override
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SOUND);
  }

  @Override
  public IBlockState getStateFromMeta(int meta) {
    return this.getDefaultState()
        .withProperty(FACING, EnumFacing.byIndex(meta % 6))
        .withProperty(SOUND, (int) Math.floor((double) meta / 6.0));
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getIndex() + state.getValue(SOUND) * 6;
  }

  @Override
  public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state,
      EntityPlayer playerIn, EnumHand hand, EnumFacing facing,
      float hitX, float hitY, float hitZ) {
    if (playerIn.isSneaking()) {
      IBlockState cycled = state.cycleProperty(SOUND);
      worldIn.setBlockState(pos, cycled);
      if (!worldIn.isRemote) {
        playerIn.sendMessage(new TextComponentString(
            soundNoun + " changed to: " + soundDisplayNames[cycled.getValue(SOUND)]));
      }
      return true;
    }
    return super.onBlockActivated(worldIn, pos, state, playerIn, hand, facing, hitX, hitY, hitZ);
  }
}
