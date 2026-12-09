package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.trafficaccessories.BlockWorkZoneDeviceDiagonal;
import com.micatechnologies.minecraft.csm.trafficsigns.BlockDoubleOneWaySign;
import com.micatechnologies.minecraft.csm.trafficsigns.BlockDynamicRouteMarkerSign;
import com.micatechnologies.minecraft.csm.trafficsigns.BlockMileMarkerSign;
import com.micatechnologies.minecraft.csm.trafficsigns.MileMarkerLayout;
import com.micatechnologies.minecraft.csm.trafficaccessories.streetsign.StreetSignMount;
import com.micatechnologies.minecraft.csm.trafficsigns.BlockPoweredTrafficSign;
import com.micatechnologies.minecraft.csm.trafficsigns.BlockStreetNameBlade;
import com.micatechnologies.minecraft.csm.trafficsigns.BlockSignpost;
import com.micatechnologies.minecraft.csm.trafficsigns.BlockSignpostmount;
import com.micatechnologies.minecraft.csm.trafficsigns.BlockInStreetSign;
import com.micatechnologies.minecraft.csm.trafficsigns.BlockTrafficSign;
import net.minecraft.block.Block;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The tab for road sign blocks. Most signs are registered using {@link BlockTrafficSign}, a
 * parameterized factory class that replaces the hundreds of single-method subclasses that
 * previously only overrode {@code getBlockRegistryName()}.
 *
 * @version 2.0
 */
@CsmTab.Load(order = 7)
public class CsmTabRoadSigns extends CsmTab {

  /**
   * Gets the ID (unique identifier) of the tab.
   *
   * @return the ID of the tab
   *
   * @since 1.0
   */
  @Override
  public String getTabId() {
    return "tabroadsigns";
  }

  /**
   * Gets the block to use as the icon of the tab
   *
   * @return the block to use as the icon of the tab
   *
   * @since 1.0
   */
  @Override
  public Block getTabIcon() {
    return CsmRegistry.getBlock("signpoststopsign");
  }

  /**
   * Gets a boolean indicating if the tab is searchable (has its own search bar).
   *
   * @return {@code true} if the tab is searchable, otherwise {@code false}
   *
   * @since 1.0
   */
  @Override
  public boolean getTabSearchable() {
    return true;
  }

  /**
   * Gets a boolean indicating if the tab is hidden (not displayed in the inventory).
   *
   * @return {@code true} if the tab is hidden, otherwise {@code false}
   *
   * @since 1.0
   */
  @Override
  public boolean getTabHidden() {
    return false;
  }

  /**
   * Initializes all the elements belonging to the tab.
   *
   * <p>Registration order is display order: a creative tab renders its contents by walking
   * the item registry, and {@code CsmRegistry} keeps blocks in the order they were
   * registered. The signs below are therefore grouped into MUTCD categories -- hardware
   * first, then regulatory, warning, pedestrian/bike, school, work zone, guide, services,
   * recreational -- and sorted alphabetically by display name inside each group. Add a new
   * sign to the section it belongs to rather than to the end of the method, or it lands on
   * its own at the bottom of the tab.</p>
   *
   * @param fmlPreInitializationEvent the {@link FMLPreInitializationEvent} that is being processed
   *
   * @since 1.0
   */
  @Override
  public void initTabElements(FMLPreInitializationEvent fmlPreInitializationEvent) {
    // --- Sign hardware and structure: poles, mounts, backing panels, blank faces ---
    initTabBlock(new BlockTrafficSign("signmetalpost"));
    initTabBlock(new BlockTrafficSign("sign"));
    initTabBlock(BlockSignpost.class, fmlPreInitializationEvent);
    initTabBlock(new BlockTrafficSign("signpostbackcircle"));
    initTabBlock(new BlockTrafficSign("signpostbackdiamond"));
    initTabBlock(new BlockTrafficSign("signpostbackhalfwide"));
    initTabBlock(new BlockTrafficSign("signpostbackhalf"));
    initTabBlock(BlockSignpostmount.class, fmlPreInitializationEvent);
    initTabBlock(new BlockTrafficSign("signpostbackoctagon"));
    // The two street name blades. Registry names kept: they are what placed blocks in
    // existing worlds are saved as, and the pair has always been crossed (the one named
    // ...mount1 is the one displayed as Mount 2).
    initTabBlock(new BlockStreetNameBlade("signpoststreetnamesignmount2",
        StreetSignMount.POST_TOP_CLAMP));
    initTabBlock(new BlockStreetNameBlade("signpoststreetnamesignmount1",
        StreetSignMount.POST_TOP_CROSS));
    initTabBlock(new BlockTrafficSign("signpostbacktall"));
    initTabBlock(new BlockTrafficSign("signpostwallmountbottom1"));
    initTabBlock(new BlockTrafficSign("signpostwallmounttop1"));
    initTabBlock(new BlockTrafficSign("signpostwallmountbottom2"));
    initTabBlock(new BlockTrafficSign("signpostwallmounttop2"));
    initTabBlock(new BlockTrafficSign("signstripgreen"));
    initTabBlock(new BlockTrafficSign("signstripred"));
    initTabBlock(new BlockTrafficSign("signstripwhite"));
    initTabBlock(new BlockTrafficSign("signstripyellow"));
    initTabBlock(new BlockTrafficSign("signstripyellowgreen"));

    // --- Regulatory signs: black-on-white and red: what road users must or must not do ---
    initTabBlock(new BlockTrafficSign("signfine150plaque"));
    initTabBlock(new BlockTrafficSign("signpost4way"));
    initTabBlock(new BlockTrafficSign("carelesspersonsign"));
    initTabBlock(new BlockTrafficSign("signupleft"));
    initTabBlock(new BlockTrafficSign("signupright"));
    initTabBlock(new BlockTrafficSign("signupslightleft"));
    initTabBlock(new BlockTrafficSign("signupslightright"));
    initTabBlock(new BlockTrafficSign("signaheadleft"));
    initTabBlock(new BlockTrafficSign("signaheadright"));
    initTabBlock(new BlockTrafficSign("signahead"));
    initTabBlock(new BlockTrafficSign("signaheadplaque"));
    initTabBlock(new BlockTrafficSign("signaheadleftright"));
    initTabBlock(new BlockTrafficSign("signaheadonly"));
    initTabBlock(new BlockTrafficSign("signpostallway"));
    initTabBlock(new BlockTrafficSign("signalt"));
    initTabBlock(new BlockTrafficSign("signalternate"));
    initTabBlock(new BlockTrafficSign("signaxle5tonlimit"));
    initTabBlock(new BlockTrafficSign("bearcrossingsign"));
    initTabBlock(new BlockTrafficSign("beginfwysign"));
    initTabBlock(new BlockTrafficSign("beginhwysign"));
    initTabBlock(new BlockTrafficSign("beginpkwysign"));
    initTabBlock(new BlockTrafficSign("signbeginplaque"));
    initTabBlock(new BlockTrafficSign("signbikelane"));
    initTabBlock(new BlockTrafficSign("signbikelanelarge"));
    initTabBlock(new BlockTrafficSign("signpostweightlimit"));
    initTabBlock(new BlockTrafficSign("buslaneahead"));
    initTabBlock(new BlockTrafficSign("signbuslane"));
    initTabBlock(new BlockTrafficSign("signbustaxionly"));
    initTabBlock(new BlockTrafficSign("signbusiness"));
    initTabBlock(new BlockTrafficSign("signbypass"));
    initTabBlock(new BlockTrafficSign("cars_only_banner_sign"));
    initTabBlock(new BlockTrafficSign("signcenterlanebusonly69"));
    initTabBlock(new BlockTrafficSign("signcenterhov6a9a"));
    initTabBlock(new BlockTrafficSign("signcenterlanenouse79"));
    initTabBlock(new BlockTrafficSign("signcenterlaneturnsonly"));
    initTabBlock(new BlockTrafficSign("signcityspeed35"));
    initTabBlock(new BlockTrafficSign("signcommercialexclude"));
    initTabBlock(new BlockTrafficSign("signcrossatcrosswalks"));
    initTabBlock(new BlockTrafficSign("dangerbadwatersign"));
    initTabBlock(new BlockTrafficSign("dangerfallingmaterialsign"));
    initTabBlock(new BlockTrafficSign("generichvdangersign"));
    initTabBlock(new BlockTrafficSign("signdividedhw1"));
    initTabBlock(new BlockTrafficSign("signdividedhw2"));
    initTabBlock(new BlockTrafficSign("signpostdonotblock"));
    initTabBlock(new BlockTrafficSign("signdonotenter"));
    initTabBlock(new BlockTrafficSign("signdonotenterflashingled"));
    initTabBlock(new BlockTrafficSign("signdonotpass"));
    initTabBlock(new BlockTrafficSign("signdonotstopontracks"));
    initTabBlock(new BlockTrafficSign("signdontthinkparking"));
    initTabBlock(new BlockDoubleOneWaySign("signdoubleoneway"));
    initTabBlock(new BlockDoubleOneWaySign("signdoubleonewayb"));
    initTabBlock(new BlockTrafficSign("signdownleftupright"));
    initTabBlock(new BlockTrafficSign("signarrowdownleft"));
    initTabBlock(new BlockTrafficSign("signarrowdownright"));
    initTabBlock(new BlockTrafficSign("altodwphvdangersign"));
    initTabBlock(new BlockTrafficSign("signeast"));
    initTabBlock(new BlockTrafficSign("signemergencyparkingonly"));
    initTabBlock(new BlockTrafficSign("signevchargingonly"));
    initTabBlock(new BlockTrafficSign("signesignal"));
    initTabBlock(new BlockTrafficSign("signemergencystoppingonly"));
    initTabBlock(new BlockTrafficSign("signendspeed35"));
    initTabBlock(new BlockTrafficSign("signend"));
    initTabBlock(new BlockTrafficSign("signendplaque"));
    initTabBlock(new BlockTrafficSign("signendsplaque"));
    initTabBlock(new BlockTrafficSign("signexceptbus"));
    initTabBlock(new BlockTrafficSign("signfdcstandpipe"));
    initTabBlock(new BlockTrafficSign("forestryvehiclesonlysign"));
    initTabBlock(new BlockTrafficSign("signhov2ormorepervehicle"));
    initTabBlock(new BlockTrafficSign("signhov6a9a"));
    initTabBlock(new BlockTrafficSign("signhov2onlyoverhead"));
    initTabBlock(new BlockTrafficSign("signhovahead"));
    initTabBlock(new BlockTrafficSign("signhovends"));
    initTabBlock(new BlockTrafficSign("signhovlaneahead"));
    initTabBlock(new BlockTrafficSign("signhovlaneends"));
    initTabBlock(new BlockTrafficSign("signhovrules"));
    initTabBlock(new BlockTrafficSign("kathieevanssign"));
    initTabBlock(new BlockTrafficSign("signkeepoffmedian"));
    initTabBlock(new BlockTrafficSign("signkeepright1"));
    initTabBlock(new BlockTrafficSign("signkeepright2"));
    initTabBlock(new BlockTrafficSign("signpostkeepright"));
    initTabBlock(new BlockTrafficSign("signpostkeepleft"));
    initTabBlock(new BlockTrafficSign("signmetro"));
    initTabBlock(new BlockTrafficSign("ladotantigridlockzone"));
    initTabBlock(new BlockTrafficSign("ladotnostopping"));
    initTabBlock(new BlockTrafficSign("signla2hourparking"));
    initTabBlock(new BlockTrafficSign("signmeteredparking2hr"));
    initTabBlock(new BlockTrafficSign("signevparking2hrtimes"));
    initTabBlock(new BlockTrafficSign("signevparking2hrdays"));
    initTabBlock(new BlockTrafficSign("signevparking2hr"));
    initTabBlock(new BlockTrafficSign("signresidentlarge"));
    initTabBlock(new BlockTrafficSign("signleftright"));
    initTabBlock(new BlockTrafficSign("signleftahead"));
    initTabBlock(new BlockTrafficSign("signleftmustturnleft"));
    initTabBlock(new BlockTrafficSign("signleftongreenarrow"));
    initTabBlock(new BlockTrafficSign("signleftonly"));
    initTabBlock(new BlockTrafficSign("signleftplaque"));
    initTabBlock(new BlockTrafficSign("signleft"));
    initTabBlock(new BlockTrafficSign("signr105"));
    initTabBlock(new BlockTrafficSign("signleftturnsignal"));
    initTabBlock(new BlockTrafficSign("signltyofy"));
    initTabBlock(new BlockTrafficSign("lhsstopsign"));
    initTabBlock(new BlockTrafficSign("signlitteringillegal"));
    initTabBlock(new BlockTrafficSign("signpostmbtalogo"));
    initTabBlock(new BlockTrafficSign("signpostmin40"));
    initTabBlock(new BlockTrafficSign("signmotorcycleprohibit"));
    initTabBlock(new BlockTrafficSign("signnobikes"));
    initTabBlock(new BlockTrafficSign("signnodumping"));
    initTabBlock(new BlockTrafficSign("signnobridgefishing"));
    initTabBlock(new BlockTrafficSign("noforestparkingsign"));
    initTabBlock(new BlockTrafficSign("signnohm"));
    initTabBlock(new BlockTrafficSign("signnohitchhiker"));
    initTabBlock(new BlockTrafficSign("signnohitchhiking"));
    initTabBlock(new BlockTrafficSign("signnoleftred"));
    initTabBlock(new BlockTrafficSign("signnoleftturn"));
    initTabBlock(new BlockTrafficSign("signnoleftoruturn"));
    initTabBlock(new BlockTrafficSign("signnomotorvehicles"));
    initTabBlock(new BlockTrafficSign("noovernightparkingsign"));
    initTabBlock(new BlockTrafficSign("signnoovernightparking"));
    initTabBlock(new BlockTrafficSign("noparkinglogo830530"));
    initTabBlock(new BlockTrafficSign("signnoparkingtext"));
    initTabBlock(new BlockTrafficSign("noparking830530"));
    initTabBlock(new BlockTrafficSign("signnoparkinganytime"));
    initTabBlock(new BlockTrafficSign("signnoparkingbikelane"));
    initTabBlock(new BlockTrafficSign("signnoparkingbikelanesymbol"));
    initTabBlock(new BlockTrafficSign("signbusstopnoparking"));
    initTabBlock(new BlockTrafficSign("noparkingeairssign"));
    initTabBlock(new BlockTrafficSign("signnoparkingexceptshoulder"));
    initTabBlock(new BlockTrafficSign("noparkingsundayholiday"));
    initTabBlock(new BlockTrafficSign("noparkinginalleysign"));
    initTabBlock(new BlockTrafficSign("signloadzonenoparking"));
    initTabBlock(new BlockTrafficSign("noparkingonbridgesign"));
    initTabBlock(new BlockTrafficSign("signnoparkingonpave"));
    initTabBlock(new BlockTrafficSign("signnoparking"));
    initTabBlock(new BlockTrafficSign("signnopedestrians"));
    initTabBlock(new BlockTrafficSign("signnorightred"));
    initTabBlock(new BlockTrafficSign("signnorightturn"));
    initTabBlock(new BlockTrafficSign("nostandingsign"));
    initTabBlock(new BlockTrafficSign("signnostoppingexceptshoulder"));
    initTabBlock(new BlockTrafficSign("signnostoppingpavement"));
    initTabBlock(new BlockTrafficSign("signnotrucksleftlane"));
    initTabBlock(new BlockTrafficSign("signnotrucksover7000"));
    initTabBlock(new BlockTrafficSign("signnotrucks"));
    initTabBlock(new BlockTrafficSign("signnoturnred"));
    initTabBlock(new BlockTrafficSign("signoturnonred"));
    initTabBlock(new BlockTrafficSign("signnoturnsofficialonly"));
    initTabBlock(new BlockTrafficSign("signnoturns"));
    initTabBlock(new BlockTrafficSign("signnouturn"));
    initTabBlock(new BlockTrafficSign("signnonmotorprohibit"));
    initTabBlock(new BlockTrafficSign("signnorth"));
    initTabBlock(new BlockTrafficSign("signonbridge"));
    initTabBlock(new BlockTrafficSign("signonpavement"));
    initTabBlock(new BlockTrafficSign("signonecarpergreeneachlane"));
    initTabBlock(new BlockTrafficSign("signonecarpergreen"));
    initTabBlock(new BlockTrafficSign("onewaytlsignright"));
    initTabBlock(new BlockTrafficSign("onewaytlsignleft"));
    initTabBlock(new BlockTrafficSign("signonewayleft"));
    initTabBlock(new BlockTrafficSign("signonewayright"));
    initTabBlock(new BlockTrafficSign("signpostonewayleft"));
    initTabBlock(new BlockTrafficSign("signpostonewayright"));
    initTabBlock(new BlockTrafficSign("signpasswithcare"));
    initTabBlock(new BlockTrafficSign("signpedestrianprohibit"));
    initTabBlock(new BlockTrafficSign("signresidentnormal"));
    initTabBlock(new BlockTrafficSign("signphotoenforced"));
    initTabBlock(new BlockTrafficSign("signrailroadcrossbuck"));
    initTabBlock(new BlockTrafficSign("signrailroadtracks2"));
    initTabBlock(new BlockTrafficSign("signadvlanecontrol3only"));
    initTabBlock(new BlockTrafficSign("signadvlanecontrol3"));
    initTabBlock(new BlockTrafficSign("signadvlanecontrol2"));
    initTabBlock(new BlockTrafficSign("signaheadorslightright"));
    initTabBlock(new BlockTrafficSign("signatsignalplaque"));
    initTabBlock(new BlockTrafficSign("signauthorizedvehiclesonly"));
    initTabBlock(new BlockTrafficSign("signbackinparkingonly"));
    initTabBlock(new BlockTrafficSign("signbeginhigherfineszone"));
    initTabBlock(new BlockTrafficSign("signbeginoneway"));
    initTabBlock(new BlockTrafficSign("signbeginrightturnlane"));
    initTabBlock(new BlockTrafficSign("signcitywideplaque"));
    initTabBlock(new BlockTrafficSign("signcrosswalkstoponred"));
    initTabBlock(new BlockTrafficSign("signdonotdriveontracks"));
    initTabBlock(new BlockTrafficSign("positivelynosmokingsign"));
    initTabBlock(new BlockTrafficSign("signredlightphoto"));
    initTabBlock(new BlockTrafficSign("signfine400"));
    initTabBlock(new BlockTrafficSign("signpostreduced30"));
    initTabBlock(new BlockTrafficSign("signpostreducedspeedahead"));
    initTabBlock(new BlockTrafficSign("restrictedareasign"));
    initTabBlock(new BlockTrafficSign("signrightahead"));
    initTabBlock(new BlockTrafficSign("signrightmustturnright"));
    initTabBlock(new BlockTrafficSign("rightlanefreewayonlysign"));
    initTabBlock(new BlockTrafficSign("signrightonly"));
    initTabBlock(new BlockTrafficSign("signrightplaque"));
    initTabBlock(new BlockTrafficSign("signright"));
    initTabBlock(new BlockTrafficSign("signr105a"));
    initTabBlock(new BlockTrafficSign("signroundaboutdirectional"));
    initTabBlock(new BlockTrafficSign("signroundaboutplaque"));
    initTabBlock(new BlockTrafficSign("streetsweepfrischool"));
    initTabBlock(new BlockTrafficSign("streetsweeptuesschool"));
    initTabBlock(new BlockTrafficSign("streetsweepthursschool"));
    initTabBlock(new BlockTrafficSign("streetsweepwedschool"));
    initTabBlock(new BlockTrafficSign("signaheadsharpleft"));
    initTabBlock(new BlockTrafficSign("signaheadsharpright"));
    initTabBlock(new BlockTrafficSign("signpostsidewalkclosed"));
    initTabBlock(new BlockTrafficSign("signpostsidewalkclosedright"));
    initTabBlock(new BlockTrafficSign("signdontblockthebox"));
    initTabBlock(new BlockTrafficSign("signendhigherfineszone"));
    initTabBlock(new BlockTrafficSign("signendoneway"));
    initTabBlock(new BlockTrafficSign("signexceptlocaldeliveryplaque"));
    initTabBlock(new BlockTrafficSign("signexceptrightturnplaque"));
    initTabBlock(new BlockTrafficSign("signfinesdoubleplaque"));
    initTabBlock(new BlockTrafficSign("signfineshigherplaque"));
    initTabBlock(new BlockTrafficSign("signlaneforleftturnonly"));
    initTabBlock(new BlockTrafficSign("signlaneforuandleftturns"));
    initTabBlock(new BlockTrafficSign("signlaneforuturnonly"));
    initTabBlock(new BlockTrafficSign("signleftlaneplaque"));
    initTabBlock(new BlockTrafficSign("signlightrailcenterlane"));
    initTabBlock(new BlockTrafficSign("signlightrailleftlane"));
    initTabBlock(new BlockTrafficSign("signlightrailrightlane"));
    initTabBlock(new BlockTrafficSign("signlook"));
    initTabBlock(new BlockTrafficSign("signmeteredparkingtimes"));
    initTabBlock(new BlockTrafficSign("signminimumspeed40plaque"));
    initTabBlock(new BlockTrafficSign("signmobileparkingpaymentplaque"));
    initTabBlock(new BlockTrafficSign("signneighborhoodplaque"));
    initTabBlock(new BlockTrafficSign("signnohandheldphone"));
    initTabBlock(new BlockTrafficSign("signnohandheldphonetall"));
    initTabBlock(new BlockTrafficSign("signnomotorvehiclesontracks"));
    initTabBlock(new BlockTrafficSign("signnoparkingtimesymbol"));
    initTabBlock(new BlockTrafficSign("signnoparkingexceptevtimes"));
    initTabBlock(new BlockTrafficSign("signnoparkingtimeleft"));
    initTabBlock(new BlockTrafficSign("signnoparkingtimeright"));
    initTabBlock(new BlockTrafficSign("signnoparkinganytimeleft"));
    initTabBlock(new BlockTrafficSign("signnoparkinganytimeright"));
    initTabBlock(new BlockTrafficSign("signnoparkingbusstopsymbol"));
    initTabBlock(new BlockTrafficSign("signnoparkingbusstoplogo"));
    initTabBlock(new BlockTrafficSign("signnoparkingexceptev"));
    initTabBlock(new BlockTrafficSign("signnoparkingexceptwhilecharging"));
    initTabBlock(new BlockTrafficSign("signnopedestrianstext"));
    initTabBlock(new BlockTrafficSign("signnorightturntimes"));
    initTabBlock(new BlockTrafficSign("signnorightturnexceptbuses"));
    initTabBlock(new BlockTrafficSign("signnorightturnexceptbusestaxis"));
    initTabBlock(new BlockTrafficSign("signnoskaters"));
    initTabBlock(new BlockTrafficSign("signnostraightthrough"));
    initTabBlock(new BlockTrafficSign("signnothrutraffic"));
    initTabBlock(new BlockTrafficSign("signnothrutrucks"));
    initTabBlock(new BlockTrafficSign("signparkingfeestation"));
    initTabBlock(new BlockTrafficSign("signresidentialplaque"));
    initTabBlock(new BlockTrafficSign("signrightlaneplaque"));
    initTabBlock(new BlockTrafficSign("signrightturnsignal"));
    initTabBlock(new BlockTrafficSign("signroadclosedlocaltraffic"));
    initTabBlock(new BlockTrafficSign("signroundaboutcirculationplaque"));
    initTabBlock(new BlockTrafficSign("signsidewalkclosedaheadleft"));
    initTabBlock(new BlockTrafficSign("signsidewalkclosedaheadright"));
    initTabBlock(new BlockTrafficSign("signsidewalkclosedmutcd"));
    initTabBlock(new BlockTrafficSign("signsidewalkclosedotherside"));
    initTabBlock(new BlockTrafficSign("signaheadslightleft"));
    initTabBlock(new BlockTrafficSign("signslightleft"));
    initTabBlock(new BlockTrafficSign("signaheadslightright"));
    initTabBlock(new BlockTrafficSign("signslightright"));
    initTabBlock(new BlockTrafficSign("signslowertraffickeepright"));
    initTabBlock(new BlockTrafficSign("signsnowemergencyroute"));
    initTabBlock(new BlockTrafficSign("snownotremovedsign"));
    initTabBlock(new BlockTrafficSign("signsouth"));
    initTabBlock(new BlockTrafficSign("signspeed0"));
    initTabBlock(new BlockTrafficSign("signspeed10"));
    initTabBlock(new BlockTrafficSign("signspeed15"));
    initTabBlock(new BlockTrafficSign("signspeed20"));
    initTabBlock(new BlockTrafficSign("signspeed25"));
    initTabBlock(new BlockTrafficSign("signpostspeed30"));
    initTabBlock(new BlockTrafficSign("signspeed35"));
    initTabBlock(new BlockTrafficSign("signspeed40"));
    initTabBlock(new BlockTrafficSign("signspeed45"));
    initTabBlock(new BlockTrafficSign("signspeed5"));
    initTabBlock(new BlockTrafficSign("signpost50min30"));
    initTabBlock(new BlockTrafficSign("signpost55min40"));
    initTabBlock(new BlockTrafficSign("signpost65min45"));
    initTabBlock(new BlockTrafficSign("signpostspeed50"));
    initTabBlock(new BlockTrafficSign("signpostspeed55"));
    initTabBlock(new BlockTrafficSign("signspeed60"));
    initTabBlock(new BlockTrafficSign("signspeed65"));
    initTabBlock(new BlockTrafficSign("signspeed70"));
    initTabBlock(new BlockTrafficSign("signspeed75"));
    initTabBlock(new BlockTrafficSign("signpostspeedzoneahead"));
    initTabBlock(new BlockTrafficSign("signstatepropertynotrasspassing"));
    initTabBlock(new BlockTrafficSign("signstayinlane"));
    initTabBlock(new BlockTrafficSign("signgatecode"));
    initTabBlock(new BlockTrafficSign("extremeheatdangersign"));
    initTabBlock(new BlockTrafficSign("signstopherepedleft"));
    initTabBlock(new BlockTrafficSign("signstopherepedright"));
    initTabBlock(new BlockTrafficSign("signstopherered"));
    initTabBlock(new BlockTrafficSign("signstopherered2"));
    initTabBlock(new BlockTrafficSign("signstophereflashing"));
    initTabBlock(new BlockTrafficSign("signstophereflashred2"));
    initTabBlock(new BlockTrafficSign("stopbridgeclearancesign"));
    initTabBlock(new BlockTrafficSign("signpoststopsign"));
    initTabBlock(new BlockTrafficSign("signpoststopsignflashingled"));
    initTabBlock(new BlockTrafficSign("signpoststopsignflashingleddense"));
    initTabBlock(new BlockTrafficSign("signstreetclosedlocaltraffic"));
    initTabBlock(new BlockTrafficSign("streetsweepfri"));
    initTabBlock(new BlockTrafficSign("streetsweepmon"));
    initTabBlock(new BlockTrafficSign("streetsweepthurs"));
    initTabBlock(new BlockTrafficSign("streetsweeptues"));
    initTabBlock(new BlockTrafficSign("streetsweepwed"));
    initTabBlock(new BlockTrafficSign("signtaxilaneplaque"));
    initTabBlock(new BlockTrafficSign("signtemporary"));
    initTabBlock(new BlockTrafficSign("doorsunlockedbiz"));
    initTabBlock(new BlockTrafficSign("signthissideofsignplaque"));
    initTabBlock(new BlockTrafficSign("signtooncomingtrafficplaque"));
    initTabBlock(new BlockTrafficSign("signto"));
    initTabBlock(new BlockTrafficSign("signtowawayzone"));
    initTabBlock(new BlockTrafficSign("signtowawayplaque"));
    initTabBlock(new BlockTrafficSign("signtowawayplaquesymbol"));
    initTabBlock(new BlockTrafficSign("signtrafficctlpoint"));
    initTabBlock(new BlockTrafficSign("signtrafficlawsphotoenforced"));
    initTabBlock(new BlockTrafficSign("shouldertravelongreenarrowsign"));
    initTabBlock(new BlockTrafficSign("signtrucklane500ft"));
    initTabBlock(new BlockTrafficSign("signtruckroute"));
    initTabBlock(new BlockTrafficSign("signtruckhalf"));
    initTabBlock(new BlockTrafficSign("signposttruck40"));
    initTabBlock(new BlockTrafficSign("signtruckspeed40plaque"));
    initTabBlock(new BlockTrafficSign("truckers_use_expressways_sign"));
    initTabBlock(new BlockTrafficSign("signtrucksuserightlanes"));
    initTabBlock(new BlockTrafficSign("signturnflashred"));
    initTabBlock(new BlockTrafficSign("signturnsonly"));
    initTabBlock(new BlockTrafficSign("signuturnorleftturn"));
    initTabBlock(new BlockTrafficSign("signr1016"));
    initTabBlock(new BlockTrafficSign("signunlessotherwisepostedplaque"));
    initTabBlock(new BlockTrafficSign("signupleftdownright"));
    initTabBlock(new BlockTrafficSign("signuselanewithgreenarrow"));
    initTabBlock(new BlockTrafficSign("utilityvehiclesonlysign"));
    initTabBlock(new BlockTrafficSign("signvacatestallplaque"));
    initTabBlock(new BlockTrafficSign("signvehiclemustbepluggedinplaque"));
    initTabBlock(new BlockTrafficSign("signvehiclelugsprohibit"));
    initTabBlock(new BlockTrafficSign("signwalkleft"));
    initTabBlock(new BlockTrafficSign("deadlyforcesign"));
    initTabBlock(new BlockTrafficSign("fallhazzardsign"));
    initTabBlock(new BlockTrafficSign("verizondig"));
    initTabBlock(new BlockTrafficSign("signweightlimit10ton"));
    initTabBlock(new BlockTrafficSign("signweightlimit2peraxle"));
    initTabBlock(new BlockTrafficSign("signwest"));
    initTabBlock(new BlockTrafficSign("signwrongway"));
    initTabBlock(new BlockTrafficSign("signwrongwayflashingled"));
    initTabBlock(new BlockTrafficSign("yieldsign"));

    // --- Warning signs: yellow diamonds and their supplemental plaques ---
    initTabBlock(new BlockTrafficSign("sign14_4"));
    initTabBlock(new BlockTrafficSign("sign3wayt"));
    initTabBlock(new BlockTrafficSign("sign4way"));
    initTabBlock(new BlockTrafficSign("sign500feet"));
    initTabBlock(new BlockTrafficSign("sign1000feet"));
    initTabBlock(new BlockTrafficSign("sign2milesplaque"));
    initTabBlock(new BlockTrafficSign("sign2milesplaquewide"));
    initTabBlock(new BlockTrafficSign("absolutelynothingsign"));
    initTabBlock(new BlockTrafficSign("signaddleft"));
    initTabBlock(new BlockTrafficSign("signaddright"));
    initTabBlock(new BlockTrafficSign("signadvancestreetnameplaque2"));
    initTabBlock(new BlockTrafficSign("signadvancestreetnameplaque"));
    initTabBlock(new BlockTrafficSign("signturnarrowplaqueyellowleft"));
    initTabBlock(new BlockTrafficSign("signturnarrowplaqueyellowright"));
    initTabBlock(new BlockTrafficSign("signadvisoryspeed10"));
    initTabBlock(new BlockTrafficSign("signadvisoryspeed15"));
    initTabBlock(new BlockTrafficSign("signadvisoryspeed20"));
    initTabBlock(new BlockTrafficSign("signadvisoryspeed25"));
    initTabBlock(new BlockTrafficSign("signadvisoryspeed30"));
    initTabBlock(new BlockTrafficSign("signadvisoryspeed35"));
    initTabBlock(new BlockTrafficSign("signadvisoryspeed40"));
    initTabBlock(new BlockTrafficSign("signadvisoryspeed45"));
    initTabBlock(new BlockTrafficSign("signaheadplaqueyellow"));
    initTabBlock(new BlockTrafficSign("signarrowplaqueyellowdownleft"));
    initTabBlock(new BlockTrafficSign("signarrowplaqueyellowdownright"));
    initTabBlock(new BlockTrafficSign("signarrowplaqueyellowleft"));
    initTabBlock(new BlockTrafficSign("signarrowplaqueyellowright"));
    initTabBlock(new BlockTrafficSign("basestationradiosign"));
    initTabBlock(new BlockTrafficSign("signbepreparedtostop"));
    initTabBlock(new BlockTrafficSign("signduststor"));
    initTabBlock(new BlockTrafficSign("signbump"));
    initTabBlock(new BlockTrafficSign("signcautiondriveslowly"));
    initTabBlock(new BlockTrafficSign("cautiondriveways"));
    initTabBlock(new BlockTrafficSign("earprotectionsign"));
    initTabBlock(new BlockTrafficSign("switchequipmentwarningsign"));
    initTabBlock(new BlockTrafficSign("signcow"));
    initTabBlock(new BlockTrafficSign("signcrosstrafficdoesnotstop"));
    initTabBlock(new BlockTrafficSign("signcurve15"));
    initTabBlock(new BlockTrafficSign("signcurve25"));
    initTabBlock(new BlockTrafficSign("signcurve35"));
    initTabBlock(new BlockTrafficSign("signcurve45"));
    initTabBlock(new BlockTrafficSign("signpostcurvyroad"));
    initTabBlock(new BlockTrafficSign("danger_low_clearance_sign"));
    initTabBlock(new BlockTrafficSign("dangerousroadcurves"));
    initTabBlock(new BlockTrafficSign("signdeadend"));
    initTabBlock(new BlockTrafficSign("signdeer"));
    initTabBlock(new BlockTrafficSign("signdip"));
    initTabBlock(new BlockTrafficSign("signdivhwend"));
    initTabBlock(new BlockTrafficSign("signdivhw"));
    initTabBlock(new BlockTrafficSign("signdividedhwend"));
    initTabBlock(new BlockTrafficSign("signdividedroad"));
    initTabBlock(new BlockTrafficSign("signdividedhwstart"));
    initTabBlock(new BlockTrafficSign("endcountymaintainedroadsign"));
    initTabBlock(new BlockTrafficSign("roadend"));
    initTabBlock(new BlockTrafficSign("signexit25"));
    initTabBlock(new BlockTrafficSign("signfallingrocks"));
    initTabBlock(new BlockTrafficSign("faweincidentsign"));
    initTabBlock(new BlockTrafficSign("signfiretruck"));
    initTabBlock(new BlockTrafficSign("signemergencysignalplaque"));
    initTabBlock(new BlockTrafficSign("signemergencysignalahead"));
    initTabBlock(new BlockTrafficSign("fwyintersectionsign"));
    initTabBlock(new BlockTrafficSign("signhardleftshift"));
    initTabBlock(new BlockTrafficSign("signhardrightshift"));
    initTabBlock(new BlockTrafficSign("signhwintersection"));
    initTabBlock(new BlockTrafficSign("signhill"));
    initTabBlock(new BlockTrafficSign("signhorse"));
    initTabBlock(new BlockTrafficSign("signtrainleft"));
    initTabBlock(new BlockTrafficSign("signtrainright"));
    initTabBlock(new BlockTrafficSign("landslidearea"));
    initTabBlock(new BlockTrafficSign("signmergeleftlanends"));
    initTabBlock(new BlockTrafficSign("calaneendsignleft"));
    initTabBlock(new BlockTrafficSign("calaneendsignright"));
    initTabBlock(new BlockTrafficSign("signleftends"));
    initTabBlock(new BlockTrafficSign("sign3left"));
    initTabBlock(new BlockTrafficSign("signleftarrow"));
    initTabBlock(new BlockTrafficSign("signleftchevron"));
    initTabBlock(new BlockTrafficSign("signleftcurve"));
    initTabBlock(new BlockTrafficSign("signhairpinleft"));
    initTabBlock(new BlockTrafficSign("signleftlaneends"));
    initTabBlock(new BlockTrafficSign("signleftshift"));
    initTabBlock(new BlockTrafficSign("signleftturn"));
    initTabBlock(new BlockTrafficSign("signyleft"));
    initTabBlock(new BlockTrafficSign("signleftrightarrow"));
    initTabBlock(new BlockTrafficSign("signloosegravel"));
    initTabBlock(new BlockTrafficSign("massdotheavymergesign"));
    initTabBlock(new BlockTrafficSign("massdotsidestreettrafficsign"));
    initTabBlock(new BlockTrafficSign("signmergeleft"));
    initTabBlock(new BlockTrafficSign("signmergeright"));
    initTabBlock(new BlockTrafficSign("limitedmaintroadsign"));
    initTabBlock(new BlockTrafficSign("signnarrowbridgeimg"));
    initTabBlock(new BlockTrafficSign("signnarrowbridge"));
    initTabBlock(new BlockTrafficSign("signnewsignal"));
    initTabBlock(new BlockTrafficSign("signnext2miles"));
    initTabBlock(new BlockTrafficSign("nofwyaccesssign"));
    initTabBlock(new BlockTrafficSign("noguardrailssign"));
    initTabBlock(new BlockTrafficSign("nohwyaccesssign"));
    initTabBlock(new BlockTrafficSign("signnooutlet"));
    initTabBlock(new BlockTrafficSign("signnopassingzone"));
    initTabBlock(new BlockTrafficSign("nopkwyaccesssign"));
    initTabBlock(new BlockTrafficSign("signnosigns"));
    initTabBlock(new BlockTrafficSign("signoncominghasextendedgreen"));
    initTabBlock(new BlockTrafficSign("signoncomingmayextendedgreen"));
    initTabBlock(new BlockTrafficSign("signonelanebridge"));
    initTabBlock(new BlockTrafficSign("parkwayintersectionsign"));
    initTabBlock(new BlockTrafficSign("signpavementends"));
    initTabBlock(new BlockTrafficSign("plantentrancesign"));
    initTabBlock(new BlockTrafficSign("signplayground"));
    initTabBlock(new BlockTrafficSign("signradioradiation"));
    initTabBlock(new BlockTrafficSign("signrailroadadvance"));
    initTabBlock(new BlockTrafficSign("signramp15"));
    initTabBlock(new BlockTrafficSign("signramp25"));
    initTabBlock(new BlockTrafficSign("signramp35"));
    initTabBlock(new BlockTrafficSign("signrampsignalahead"));
    initTabBlock(new BlockTrafficSign("signreversecurveleft"));
    initTabBlock(new BlockTrafficSign("signreversecurveright"));
    initTabBlock(new BlockTrafficSign("signreverseturnleft"));
    initTabBlock(new BlockTrafficSign("signreverseturnright"));
    initTabBlock(new BlockTrafficSign("signloopright"));
    initTabBlock(new BlockTrafficSign("sign3right"));
    initTabBlock(new BlockTrafficSign("signrightarrow"));
    initTabBlock(new BlockTrafficSign("signrightchevron"));
    initTabBlock(new BlockTrafficSign("signrightcurve"));
    initTabBlock(new BlockTrafficSign("signhairpinright"));
    initTabBlock(new BlockTrafficSign("signrightlaneends"));
    initTabBlock(new BlockTrafficSign("signrightshift"));
    initTabBlock(new BlockTrafficSign("signrightturn"));
    initTabBlock(new BlockTrafficSign("signyright"));
    initTabBlock(new BlockTrafficSign("signroadends"));
    initTabBlock(new BlockTrafficSign("signhightideroadflood"));
    initTabBlock(new BlockTrafficSign("signroadnarrows"));
    initTabBlock(new BlockTrafficSign("notmaintainedroadsign"));
    initTabBlock(new BlockTrafficSign("signroadsplit"));
    initTabBlock(new BlockTrafficSign("signroughroad"));
    initTabBlock(new BlockTrafficSign("signroundabout"));
    initTabBlock(new BlockTrafficSign("signrunawaytruckramp"));
    initTabBlock(new BlockTrafficSign("rualintersectionsign"));
    initTabBlock(new BlockTrafficSign("ruralroadsign"));
    initTabBlock(new BlockTrafficSign("signseverestorm"));
    initTabBlock(new BlockTrafficSign("signshareroad"));
    initTabBlock(new BlockTrafficSign("signsignalahead"));
    initTabBlock(new BlockTrafficSign("signslippery"));
    initTabBlock(new BlockTrafficSign("signslowdangerousintersection"));
    initTabBlock(new BlockTrafficSign("slowtruckssign"));
    initTabBlock(new BlockTrafficSign("signsoftshoulder"));
    initTabBlock(new BlockTrafficSign("signspeedhump"));
    initTabBlock(new BlockTrafficSign("signpsotstopahead"));
    initTabBlock(new BlockTrafficSign("thicklysettledsign"));
    initTabBlock(new BlockTrafficSign("signtractor"));
    initTabBlock(new BlockTrafficSign("signtrafficislands"));
    initTabBlock(new BlockTrafficSign("signloookbothways"));
    initTabBlock(new BlockTrafficSign("signtrolley"));
    initTabBlock(new BlockTrafficSign("signtruck8grade"));
    initTabBlock(new BlockTrafficSign("signtruckcrossing"));
    initTabBlock(new BlockTrafficSign("signtruckhill"));
    initTabBlock(new BlockTrafficSign("signtruckroll"));
    initTabBlock(new BlockTrafficSign("truckturnaroundsign"));
    initTabBlock(new BlockTrafficSign("signtruck"));
    initTabBlock(new BlockTrafficSign("signtwowaytraffic"));
    initTabBlock(new BlockTrafficSign("signunevenlanes"));
    initTabBlock(new BlockTrafficSign("watchdownhillspeedsign"));
    initTabBlock(new BlockTrafficSign("signwatchemergency"));
    initTabBlock(new BlockTrafficSign("signbridgeice"));
    initTabBlock(new BlockTrafficSign("signenteringroadwaymerge"));
    initTabBlock(new BlockTrafficSign("signhandicappedwarning"));
    initTabBlock(new BlockTrafficSign("signinroadplaque"));
    initTabBlock(new BlockTrafficSign("signinstreetplaque"));
    initTabBlock(new BlockTrafficSign("signnewplaque"));
    initTabBlock(new BlockTrafficSign("signnewsignaloperationahead"));
    initTabBlock(new BlockTrafficSign("signphotoenforcedplaquesymbol"));
    initTabBlock(new BlockTrafficSign("signphotoenforcedplaque"));
    initTabBlock(new BlockTrafficSign("signroadmayflood"));
    initTabBlock(new BlockTrafficSign("signspeedhumpmutcd"));
    initTabBlock(new BlockTrafficSign("signstreetends500ft"));
    initTabBlock(new BlockTrafficSign("signlowaircraft"));
    initTabBlock(new BlockTrafficSign("signwhenflashingplaque"));
    initTabBlock(new BlockTrafficSign("signyintersection"));
    initTabBlock(new BlockTrafficSign("signyieldahead"));

    // Object markers (OM1 to OM3) and end of roadway markers (OM4), each standing on its
    // own post and settling onto the road (gen_road_markers.py --fragments).
    initTabBlock(new BlockWorkZoneDeviceDiagonal("object_marker_om1_1",
        new AxisAlignedBB(0.102188, 0.000000, 0.390625, 0.897813, 1.712500, 0.640625)));
    initTabBlock(new BlockWorkZoneDeviceDiagonal("object_marker_om1_2",
        new AxisAlignedBB(0.102188, 0.000000, 0.390625, 0.897813, 1.712500, 0.640625)));
    initTabBlock(new BlockWorkZoneDeviceDiagonal("object_marker_om1_3",
        new AxisAlignedBB(0.102188, 0.000000, 0.390625, 0.897813, 1.712500, 0.640625)));
    initTabBlock(new BlockWorkZoneDeviceDiagonal("object_marker_om2_1v",
        new AxisAlignedBB(0.375000, 0.000000, 0.390625, 0.625000, 1.375000, 0.640625)));
    initTabBlock(new BlockWorkZoneDeviceDiagonal("object_marker_om2_2v",
        new AxisAlignedBB(0.375000, 0.000000, 0.390625, 0.625000, 1.375000, 0.640625)));
    initTabBlock(new BlockWorkZoneDeviceDiagonal("object_marker_om2_1h",
        new AxisAlignedBB(0.312500, 0.000000, 0.390625, 0.687500, 1.312500, 0.640625)));
    initTabBlock(new BlockWorkZoneDeviceDiagonal("object_marker_om2_2h",
        new AxisAlignedBB(0.312500, 0.000000, 0.390625, 0.687500, 1.312500, 0.640625)));
    initTabBlock(new BlockWorkZoneDeviceDiagonal("object_marker_om3_l",
        new AxisAlignedBB(0.312500, 0.000000, 0.390625, 0.687500, 1.750000, 0.640625)));
    initTabBlock(new BlockWorkZoneDeviceDiagonal("object_marker_om3_c",
        new AxisAlignedBB(0.312500, 0.000000, 0.390625, 0.687500, 1.750000, 0.640625)));
    initTabBlock(new BlockWorkZoneDeviceDiagonal("object_marker_om3_r",
        new AxisAlignedBB(0.312500, 0.000000, 0.390625, 0.687500, 1.750000, 0.640625)));
    initTabBlock(new BlockWorkZoneDeviceDiagonal("end_of_road_marker_om4_1",
        new AxisAlignedBB(0.102188, 0.000000, 0.390625, 0.897813, 1.712500, 0.640625)));
    initTabBlock(new BlockWorkZoneDeviceDiagonal("end_of_road_marker_om4_2",
        new AxisAlignedBB(0.102188, 0.000000, 0.390625, 0.897813, 1.712500, 0.640625)));
    initTabBlock(new BlockWorkZoneDeviceDiagonal("end_of_road_marker_om4_3",
        new AxisAlignedBB(0.102188, 0.000000, 0.390625, 0.897813, 1.712500, 0.640625)));

    // --- Pedestrian and bicycle signs: including the fluorescent yellow-green series ---
    initTabBlock(new BlockTrafficSign("signtwowaybikecrosstrafficplaque"));
    initTabBlock(new BlockTrafficSign("signbikepassingclearance"));
    initTabBlock(new BlockTrafficSign("signadvlanecontrolbikec"));
    initTabBlock(new BlockTrafficSign("signadvlanecontrolbikeb"));
    initTabBlock(new BlockTrafficSign("signadvlanecontrolbikea"));
    initTabBlock(new BlockTrafficSign("signaheadplaquefloyellow"));
    initTabBlock(new BlockTrafficSign("signarrowplaquefloyellowdownleft"));
    initTabBlock(new BlockTrafficSign("signarrowplaquefloyellowdownleftflashingled"));
    initTabBlock(new BlockTrafficSign("signarrowplaquefloyellowdownright"));
    initTabBlock(new BlockTrafficSign("signarrowplaquefloyellowdownrightflashingled"));
    initTabBlock(new BlockTrafficSign("signbeginleftlaneyieldbikes"));
    initTabBlock(new BlockTrafficSign("signbeginrightlaneyieldbikes"));
    initTabBlock(new BlockTrafficSign("signbikeallturnsfromlane"));
    initTabBlock(new BlockTrafficSign("signbikeallturnsdiagonal"));
    initTabBlock(new BlockTrafficSign("signbikeallturnsright"));
    initTabBlock(new BlockTrafficSign("signbikedetector"));
    initTabBlock(new BlockTrafficSign("signbicyclelaneends"));
    initTabBlock(new BlockTrafficSign("signbikeleftturnfromlane"));
    initTabBlock(new BlockTrafficSign("signbikeleftturnmustuseturnbox"));
    initTabBlock(new BlockTrafficSign("signbikeleftturnmustuseturnboxarrow"));
    initTabBlock(new BlockTrafficSign("signbikeleftturnahead"));
    initTabBlock(new BlockTrafficSign("signbikeleftturndiagonal"));
    initTabBlock(new BlockTrafficSign("signbikeleftturnright"));
    initTabBlock(new BlockTrafficSign("signbicycle"));
    initTabBlock(new BlockTrafficSign("signbikesignalall"));
    initTabBlock(new BlockTrafficSign("signbikesignalleftright"));
    initTabBlock(new BlockTrafficSign("signbikesignalleftthru"));
    initTabBlock(new BlockTrafficSign("signbikesignalleftonly"));
    initTabBlock(new BlockTrafficSign("signbikesignalthruright"));
    initTabBlock(new BlockTrafficSign("signbikesignalthruonly"));
    initTabBlock(new BlockTrafficSign("signbikesurfacecondition"));
    initTabBlock(new BlockTrafficSign("signbikesurfaceconditionplaque"));
    initTabBlock(new BlockTrafficSign("signbikeuleftturnsahead"));
    initTabBlock(new BlockTrafficSign("signbikeuleftturnsdiagonal"));
    initTabBlock(new BlockTrafficSign("signbikeuleftturnsright"));
    initTabBlock(new BlockTrafficSign("signbikeuturnahead"));
    initTabBlock(new BlockTrafficSign("signbikeuturndiagonal"));
    initTabBlock(new BlockTrafficSign("signbikeuturnright"));
    initTabBlock(new BlockTrafficSign("signbicyclewrongway"));
    initTabBlock(new BlockTrafficSign("signbicyclesmerging"));
    initTabBlock(new BlockTrafficSign("signbikesmustexit"));
    initTabBlock(new BlockTrafficSign("signbikesuseshoulderonly"));
    initTabBlock(new BlockTrafficSign("signbikelaneahead"));
    initTabBlock(new BlockTrafficSign("signbikelaneclosed"));
    initTabBlock(new BlockTrafficSign("signbikelaneends"));
    initTabBlock(new BlockTrafficSign("signbikelaneplaque"));
    initTabBlock(new BlockTrafficSign("signbikelaneplaquemutcd"));
    initTabBlock(new BlockTrafficSign("signbikesignal"));
    initTabBlock(new BlockTrafficSign("signbikesignaldoublesided"));
    initTabBlock(new BlockTrafficSign("signbikesignalsquare"));
    initTabBlock(new BlockTrafficSign("signbikeyieldtopeds"));
    initTabBlock(new BlockTrafficSign("signbikesallowedusefulllane"));
    initTabBlock(new BlockTrafficSign("signbikesallowedusefulllanelarge"));
    initTabBlock(new BlockTrafficSign("bikesusepedsignalsign"));
    initTabBlock(new BlockTrafficSign("signbusstopahead"));
    initTabBlock(new BlockTrafficSign("campgroundcrossingsign"));
    initTabBlock(new BlockTrafficSign("signexceptbicycle"));
    initTabBlock(new BlockTrafficSign("signexceptbicycleicon"));
    initTabBlock(new BlockTrafficSign("signexceptbusbicycle"));
    initTabBlock(new BlockTrafficSign("hikersaheadsign"));
    initTabBlock(new BlockTrafficSign("signleftbikerightpark"));
    initTabBlock(new BlockTrafficSign("mivehiclessharecenterlanesign"));
    initTabBlock(new BlockTrafficSign("paytocrosssign"));
    initTabBlock(new BlockTrafficSign("signpedestrian"));
    initTabBlock(new BlockTrafficSign("signpedestrianflashingled"));
    initTabBlock(new BlockTrafficSign("signrightlanebikeonly"));
    initTabBlock(new BlockTrafficSign("signslowdownpedestriantraffic"));
    initTabBlock(new BlockTrafficSign("signslowschool"));
    initTabBlock(new BlockInStreetSign("signstatelawstopforpeds"));
    initTabBlock(new BlockInStreetSign("signstatelawstopforpedsflashingled"));
    initTabBlock(new BlockTrafficSign("thicklysettledspeedlimit25mphsign"));
    initTabBlock(new BlockTrafficSign("trailheadcrossingssign"));
    initTabBlock(new BlockTrafficSign("signturnleftyieldpedbike"));
    initTabBlock(new BlockTrafficSign("signturnleftyieldped"));
    initTabBlock(new BlockTrafficSign("signturnrightyieldpedbike"));
    initTabBlock(new BlockTrafficSign("signturnrightyieldped"));
    initTabBlock(new BlockTrafficSign("signturningvehiclesyieldtopedbike"));
    initTabBlock(new BlockTrafficSign("signturningvehiclesyieldtoped"));
    initTabBlock(new BlockTrafficSign("signusecrosswalkleft"));
    initTabBlock(new BlockTrafficSign("signusecrosswalkright"));
    initTabBlock(new BlockTrafficSign("signyieldheretopeds"));
    initTabBlock(new BlockTrafficSign("signyieldheretopedsflashingled"));
    initTabBlock(new BlockTrafficSign("signendschoolzone"));
    initTabBlock(new BlockTrafficSign("signexceptbicyclesplaqueyellow"));
    initTabBlock(new BlockInStreetSign("signinstreetpedstop"));
    initTabBlock(new BlockInStreetSign("signinstreetpedyield"));
    initTabBlock(new BlockInStreetSign("signinstreettrailstop"));
    initTabBlock(new BlockInStreetSign("signinstreettrailyield"));
    initTabBlock(new BlockTrafficSign("signleftturnyieldtobike"));
    initTabBlock(new BlockTrafficSign("signoverheadtrailstop"));
    initTabBlock(new BlockTrafficSign("signoverheadtrailyield"));
    initTabBlock(new BlockTrafficSign("signpedestriancrosswalk"));
    initTabBlock(new BlockTrafficSign("signridewithtrafficplaque"));
    initTabBlock(new BlockTrafficSign("signschoolbusstopahead"));
    initTabBlock(new BlockTrafficSign("signschoolcrossing"));
    initTabBlock(new BlockTrafficSign("signschoolcrossingflashingled"));
    initTabBlock(new BlockTrafficSign("signsharedusepathrestriction"));
    initTabBlock(new BlockTrafficSign("signtrailcrossing"));
    initTabBlock(new BlockTrafficSign("signtrailcrossingtext"));
    initTabBlock(new BlockTrafficSign("signtrailxingplaque"));

    // --- School zone signs: fluorescent yellow-green pentagons and plaques ---
    initTabBlock(new BlockTrafficSign("signendschoolspeedlimit"));
    initTabBlock(new BlockInStreetSign("signinstreetschoolstop"));
    initTabBlock(new BlockInStreetSign("signinstreetschoolyield"));
    initTabBlock(new BlockTrafficSign("signreducedschoolspeedahead"));
    initTabBlock(new BlockTrafficSign("signreducedschoolspeedaheadtext"));
    initTabBlock(new BlockTrafficSign("signschooldaysplaque"));
    initTabBlock(new BlockTrafficSign("signschooltimesplaque"));
    initTabBlock(new BlockTrafficSign("schoolsafetyzonesign"));
    initTabBlock(new BlockTrafficSign("signschoolplaque"));
    initTabBlock(new BlockTrafficSign("signschoolspeedlimit20flashing"));
    initTabBlock(new BlockTrafficSign("streetsweepmonschool"));
    initTabBlock(new BlockTrafficSign("signschoolwhenflashingplaque"));
    initTabBlock(new BlockTrafficSign("signwhenchildrenpresentplaque"));

    // --- Temporary traffic control: orange work zone signs ---
    initTabBlock(new BlockTrafficSign("99onlypricesignold"));
    initTabBlock(new BlockTrafficSign("signallmergeleft"));
    initTabBlock(new BlockTrafficSign("signallmergeright"));
    initTabBlock(new BlockTrafficSign("alwaysroadworksign"));
    initTabBlock(new BlockTrafficSign("beachclosedsign"));
    initTabBlock(new BlockTrafficSign("signbikelaneclosedahead"));
    initTabBlock(new BlockTrafficSign("signblastingzone"));
    initTabBlock(new BlockTrafficSign("signbridgeout"));
    initTabBlock(new BlockTrafficSign("signconstructionaheadliability"));
    initTabBlock(new BlockTrafficSign("safetyglassesandfaceshieldsign"));
    initTabBlock(new BlockTrafficSign("dangerousroadcurvesrr"));
    initTabBlock(new BlockTrafficSign("signdetourahead"));
    initTabBlock(new BlockTrafficSign("signdetourarrowright"));
    initTabBlock(new BlockTrafficSign("signdetourplaque"));
    initTabBlock(new BlockTrafficSign("castraightdetoursign"));
    initTabBlock(new BlockTrafficSign("caltransduicheckpointaheadsign"));
    initTabBlock(new BlockTrafficSign("signenddetour"));
    initTabBlock(new BlockTrafficSign("endlandworksign"));
    initTabBlock(new BlockTrafficSign("signendroadwork"));
    initTabBlock(new BlockTrafficSign("signenddetourplaque"));
    initTabBlock(new BlockTrafficSign("signendworkzonespeedlimit"));
    initTabBlock(new BlockTrafficSign("signexitclosed"));
    initTabBlock(new BlockTrafficSign("freewaydetoursign"));
    initTabBlock(new BlockTrafficSign("buildathoneventsign"));
    initTabBlock(new BlockTrafficSign("landworkaheadsign"));
    initTabBlock(new BlockTrafficSign("signleftlaneclosedahead"));
    initTabBlock(new BlockTrafficSign("massdotheavymergesignrw"));
    initTabBlock(new BlockTrafficSign("noguardrailssignrr"));
    initTabBlock(new BlockTrafficSign("signonelaneroadahead"));
    initTabBlock(new BlockTrafficSign("signfreshoilandchips"));
    initTabBlock(new BlockTrafficSign("signfreshchipsandsalsa"));
    initTabBlock(new BlockTrafficSign("signleftshoulderclosed"));
    initTabBlock(new BlockTrafficSign("signnocenterline"));
    initTabBlock(new BlockTrafficSign("signworkpulloffleft"));
    initTabBlock(new BlockTrafficSign("signworkpulloffright"));
    initTabBlock(new BlockTrafficSign("signrampclosedahead"));
    initTabBlock(new BlockTrafficSign("rgraheadsign"));
    initTabBlock(new BlockTrafficSign("rgrbabysign"));
    initTabBlock(new BlockTrafficSign("rgrchickensign"));
    initTabBlock(new BlockTrafficSign("signrightlaneclosedahead"));
    initTabBlock(new BlockTrafficSign("signrightshoulderclosedahead"));
    initTabBlock(new BlockTrafficSign("signroadclosedahead"));
    initTabBlock(new BlockTrafficSign("signrdclosed"));
    initTabBlock(new BlockTrafficSign("signrdclosedthrutraffic"));
    initTabBlock(new BlockTrafficSign("roadendsinwatersign"));
    initTabBlock(new BlockTrafficSign("rwrkshiftleft2lanes"));
    initTabBlock(new BlockTrafficSign("rwrkshiftright2lanes"));
    initTabBlock(new BlockTrafficSign("signpostroadwork"));
    initTabBlock(new BlockTrafficSign("rwrkbepreptostop"));
    initTabBlock(new BlockTrafficSign("signworkdetouerleft"));
    initTabBlock(new BlockTrafficSign("signworkdetourright"));
    initTabBlock(new BlockTrafficSign("signrworkfinesdouble"));
    initTabBlock(new BlockTrafficSign("rwrkflagger"));
    initTabBlock(new BlockTrafficSign("signworkexitleft"));
    initTabBlock(new BlockTrafficSign("rwrklowshoulder"));
    initTabBlock(new BlockTrafficSign("rwrknewtrafficpatternsign"));
    initTabBlock(new BlockTrafficSign("signroadworknext5miles"));
    initTabBlock(new BlockTrafficSign("rwrknoshouldersign"));
    initTabBlock(new BlockTrafficSign("signpeddetourleft"));
    initTabBlock(new BlockTrafficSign("signpeddetourright"));
    initTabBlock(new BlockTrafficSign("signworkexitright"));
    initTabBlock(new BlockTrafficSign("signrwrkshiftleftsingle"));
    initTabBlock(new BlockTrafficSign("signrwrkshiftrightsingle"));
    initTabBlock(new BlockTrafficSign("rwrksignalahead"));
    initTabBlock(new BlockTrafficSign("rwrkstopahead"));
    initTabBlock(new BlockTrafficSign("seniorsafetyzonesign"));
    initTabBlock(new BlockTrafficSign("signsignalworkahead"));
    initTabBlock(new BlockTrafficSign("signshoulderwork"));
    initTabBlock(new BlockTrafficSign("conezonesign"));
    initTabBlock(new BlockTrafficSign("specialeventsign"));
    initTabBlock(new BlockTrafficSign("signsteelplateahead"));
    initTabBlock(new BlockTrafficSign("signstreetworkahead"));
    initTabBlock(new BlockTrafficSign("signworkturnlaneleft"));
    initTabBlock(new BlockTrafficSign("signworkturnlaneright"));
    initTabBlock(new BlockTrafficSign("signturnoffradioandcellphone"));
    initTabBlock(new BlockTrafficSign("signturnoff2way"));
    initTabBlock(new BlockTrafficSign("signunmarkedpavement"));
    initTabBlock(new BlockTrafficSign("signutilityworkahead"));
    initTabBlock(new BlockTrafficSign("signworkzoneplaque"));
    initTabBlock(new BlockTrafficSign("signworkers"));
    initTabBlock(new BlockTrafficSign("signworkerssymbol"));

    // --- Guide and route signs: green: destinations, routes, parking ---
    // The route marker leads the group: it is the one sign here whose face is chosen in
    // world rather than baked, and every marker in the catalogue is behind this one block.
    initTabBlock(BlockDynamicRouteMarkerSign.class, fmlPreInitializationEvent);
    // The mile markers (D10-1 to D10-5) follow it, their number also set in world
    // (gen_road_markers.py --fragments).
    initTabBlock(new BlockMileMarkerSign(MileMarkerLayout.D10_1));
    initTabBlock(new BlockMileMarkerSign(MileMarkerLayout.D10_2));
    initTabBlock(new BlockMileMarkerSign(MileMarkerLayout.D10_3));
    initTabBlock(new BlockMileMarkerSign(MileMarkerLayout.D10_1A));
    initTabBlock(new BlockMileMarkerSign(MileMarkerLayout.D10_2A));
    initTabBlock(new BlockMileMarkerSign(MileMarkerLayout.D10_3A));
    initTabBlock(new BlockMileMarkerSign(MileMarkerLayout.D10_4));
    initTabBlock(new BlockMileMarkerSign(MileMarkerLayout.D10_5));
    initTabBlock(new BlockTrafficSign("1hrtruckparkingsign"));
    initTabBlock(new BlockTrafficSign("twohourpark830530"));
    initTabBlock(new BlockTrafficSign("sign24hrparking"));
    initTabBlock(new BlockTrafficSign("signadvancestreetnamenextsignal"));
    initTabBlock(new BlockTrafficSign("signairport"));
    initTabBlock(new BlockTrafficSign("signbusstation"));
    initTabBlock(new BlockTrafficSign("signcrossoverquartermile"));
    initTabBlock(new BlockTrafficSign("signcrossoverleft"));
    initTabBlock(new BlockTrafficSign("signfreewayentrance"));
    initTabBlock(new BlockTrafficSign("signhandicapreservedparking"));
    initTabBlock(new BlockTrafficSign("signhandicapreservedparkingaccessibleicon"));
    initTabBlock(new BlockTrafficSign("signvanaccessibleplaque"));
    initTabBlock(new BlockTrafficSign("signhm"));
    initTabBlock(new BlockTrafficSign("hwyentrance"));
    initTabBlock(new BlockTrafficSign("signhiking"));
    initTabBlock(new BlockTrafficSign("signjct"));
    initTabBlock(new BlockTrafficSign("signroutearrowright"));
    initTabBlock(new BlockTrafficSign("signroutearrowleft"));
    initTabBlock(new BlockTrafficSign("signroutearrowdiagonalright"));
    initTabBlock(new BlockTrafficSign("signroutearrowdiagonalleft"));
    initTabBlock(new BlockTrafficSign("signroutearrowahead"));
    initTabBlock(new BlockTrafficSign("signroutearrowleftright"));
    initTabBlock(new BlockTrafficSign("signrouteadvanceturnleft"));
    initTabBlock(new BlockTrafficSign("signrouteadvanceturnright"));
    initTabBlock(new BlockTrafficSign("signrouteadvanceturndiagonalleft"));
    initTabBlock(new BlockTrafficSign("signrouteadvanceturndiagonalright"));
    initTabBlock(new BlockTrafficSign("signroutearrowdiagonaltwoway"));
    initTabBlock(new BlockTrafficSign("signroutearrowaheadorright"));
    initTabBlock(new BlockTrafficSign("signroutearrowaheadorleft"));
    initTabBlock(new BlockTrafficSign("signroutearrowaheadordiagonalright"));
    initTabBlock(new BlockTrafficSign("signroutearrowaheadordiagonalleft"));
    initTabBlock(new BlockTrafficSign("signroutearrowaheadandright"));
    initTabBlock(new BlockTrafficSign("signroutearrowaheadandleft"));
    initTabBlock(new BlockTrafficSign("signroutearrowsplitleftright"));
    initTabBlock(new BlockTrafficSign("signjctinterstate"));
    initTabBlock(new BlockTrafficSign("signtempplaque"));
    initTabBlock(new BlockTrafficSign("signtointerstate"));
    initTabBlock(new BlockTrafficSign("signbeginbikeroute"));
    initTabBlock(new BlockTrafficSign("signbikeleftturnboxleft"));
    initTabBlock(new BlockTrafficSign("signbikeleftturnboxright"));
    initTabBlock(new BlockTrafficSign("signbikeleftturnmayuseturnbox"));
    initTabBlock(new BlockTrafficSign("signbikeparkingarea"));
    initTabBlock(new BlockTrafficSign("signbikelockers"));
    initTabBlock(new BlockTrafficSign("signendbikeroute"));
    initTabBlock(new BlockTrafficSign("signtobikeroute"));
    initTabBlock(new BlockTrafficSign("signbikeroute"));
    initTabBlock(new BlockTrafficSign("signbikerouteright"));
    initTabBlock(new BlockTrafficSign("signbikerouteahead"));
    initTabBlock(new BlockTrafficSign("signbikeroutediagonaltwoway"));
    initTabBlock(new BlockTrafficSign("signbikeroutediagonalright"));
    initTabBlock(new BlockTrafficSign("signbikerouteleftright"));
    initTabBlock(new BlockTrafficSign("signbikerouteaheadorright"));
    initTabBlock(new BlockTrafficSign("signbikerouteaheadordiagonalright"));
    initTabBlock(new BlockTrafficSign("signbikerouteplaque"));
    initTabBlock(new BlockTrafficSign("signbikeroutedestination"));
    initTabBlock(new BlockTrafficSign("signbikesharestation"));
    initTabBlock(new BlockTrafficSign("signlibrary"));
    initTabBlock(new BlockTrafficSign("signboats"));
    initTabBlock(new BlockTrafficSign("signonehrparking97"));
    initTabBlock(new BlockTrafficSign("signparkandride"));
    initTabBlock(new BlockTrafficSign("signparkingahead"));
    initTabBlock(new BlockTrafficSign("signparkingl"));
    initTabBlock(new BlockTrafficSign("signparkingr"));
    initTabBlock(new BlockTrafficSign("signparkingnoarrow"));
    initTabBlock(new BlockTrafficSign("signparkingleft"));
    initTabBlock(new BlockTrafficSign("signparkingright"));
    initTabBlock(new BlockTrafficSign("pkwyentrancesign"));
    initTabBlock(new BlockTrafficSign("signpostca_pch"));
    initTabBlock(new BlockTrafficSign("respectuianatparkssign"));
    initTabBlock(new BlockTrafficSign("signsignalssetfor25"));
    initTabBlock(new BlockTrafficSign("signsnowflake"));
    initTabBlock(new BlockTrafficSign("signtrainstation"));
    initTabBlock(new BlockTrafficSign("signvisitornolongtermparking"));
    initTabBlock(new BlockTrafficSign("signweighstation1mile"));
    initTabBlock(new BlockTrafficSign("signweighstationnextright"));
    initTabBlock(new BlockTrafficSign("signweighstationright"));

    // --- Motorist services: blue: fuel, food, lodging, hospitals ---
    initTabBlock(new BlockTrafficSign("99onlypricesignnew"));
    initTabBlock(new BlockTrafficSign("altowelcomesyousign"));
    initTabBlock(new BlockTrafficSign("signambulance"));
    initTabBlock(new BlockTrafficSign("signbluestop"));
    initTabBlock(new BlockTrafficSign("buslanesign"));
    initTabBlock(new BlockTrafficSign("buslanesignnohours"));
    initTabBlock(new BlockTrafficSign("signcamping"));
    initTabBlock(new BlockTrafficSign("signdiesel"));
    initTabBlock(new BlockTrafficSign("signevcharging"));
    initTabBlock(new BlockTrafficSign("signevchargingplaque"));
    initTabBlock(new BlockTrafficSign("signevchargingarrowleft"));
    initTabBlock(new BlockTrafficSign("signevchargingarrowright"));
    initTabBlock(new BlockTrafficSign("signeisenhower"));
    initTabBlock(new BlockTrafficSign("falloutsheltersign"));
    initTabBlock(new BlockTrafficSign("falloutsheltersignalt"));
    initTabBlock(new BlockTrafficSign("signfood"));
    initTabBlock(new BlockTrafficSign("signgas"));
    initTabBlock(new BlockTrafficSign("signhandicap"));
    initTabBlock(new BlockTrafficSign("signhandicapaccessibleicon"));
    initTabBlock(new BlockTrafficSign("hgblissgreenhwysign"));
    initTabBlock(new BlockTrafficSign("signhospital"));
    initTabBlock(new BlockTrafficSign("signhurricane"));
    initTabBlock(new BlockTrafficSign("signhurricaneleft"));
    initTabBlock(new BlockTrafficSign("signhurricaneright"));
    initTabBlock(new BlockTrafficSign("signinformation"));
    initTabBlock(new BlockTrafficSign("ladotsignalsync"));
    initTabBlock(new BlockTrafficSign("landareastudysign"));
    initTabBlock(new BlockTrafficSign("signlodging"));
    initTabBlock(new BlockTrafficSign("99onlypricesignnew2"));
    initTabBlock(new BlockTrafficSign("signparkingarea1mile"));
    initTabBlock(new BlockTrafficSign("signparkingarearight"));
    initTabBlock(new BlockTrafficSign("signpolice"));
    initTabBlock(new BlockTrafficSign("reportdrunkdriversign"));
    initTabBlock(new BlockTrafficSign("signrestarea1mile"));
    initTabBlock(new BlockTrafficSign("signrestarearight"));
    initTabBlock(new BlockTrafficSign("signcamper"));
    initTabBlock(new BlockTrafficSign("signscenicoverlook2miles"));
    initTabBlock(new BlockTrafficSign("signscenicoverlookright"));
    initTabBlock(new BlockTrafficSign("sheriffstation"));
    initTabBlock(new BlockTrafficSign("signsignalremovalstudy"));
    initTabBlock(new BlockTrafficSign("signphone"));
    initTabBlock(new BlockTrafficSign("uiawelcomesyousign"));

    // --- Recreational and cultural interest: brown ---
    initTabBlock(new BlockTrafficSign("signaheadbrown"));
    initTabBlock(new BlockTrafficSign("signarchery"));
    initTabBlock(new BlockTrafficSign("signarv"));
    initTabBlock(new BlockTrafficSign("signatv"));
    initTabBlock(new BlockTrafficSign("altextremeheatdangersign"));
    initTabBlock(new BlockTrafficSign("signdog"));
    initTabBlock(new BlockTrafficSign("signfamily"));
    initTabBlock(new BlockTrafficSign("signfishing"));
    initTabBlock(new BlockTrafficSign("signhangglider"));
    initTabBlock(new BlockTrafficSign("hearbanjossign"));
    initTabBlock(new BlockTrafficSign("signhelicopter"));
    initTabBlock(new BlockTrafficSign("signhikingbrown"));
    initTabBlock(new BlockTrafficSign("signkayak"));
    initTabBlock(new BlockTrafficSign("signlaundry"));
    initTabBlock(new BlockTrafficSign("signbrownleft"));
    initTabBlock(new BlockTrafficSign("signmotorbike"));
    initTabBlock(new BlockTrafficSign("signoffroad"));
    initTabBlock(new BlockTrafficSign("signpicnic"));
    initTabBlock(new BlockTrafficSign("signgolf"));
    initTabBlock(new BlockTrafficSign("signrightarrowbrown"));
    initTabBlock(new BlockTrafficSign("signseaplane"));
    initTabBlock(new BlockTrafficSign("signshelter"));
    initTabBlock(new BlockTrafficSign("signskilift"));
    initTabBlock(new BlockTrafficSign("signswimming"));
    initTabBlock(new BlockTrafficSign("signwindsurf"));

    // --- Other and novelty signs: no MUTCD colour or shape to classify them by ---
    initTabBlock(new BlockTrafficSign("tolledbikelanesign"));
    initTabBlock(new BlockTrafficSign("steepedgesign"));
    initTabBlock(new BlockTrafficSign("signpostleftturnyieldgreen"));
    initTabBlock(new BlockTrafficSign("rightlanebussign"));
    initTabBlock(new BlockTrafficSign("signsharedpathway"));
    initTabBlock(new BlockTrafficSign("r1012uturn"));

    // Redstone-powered two-state electronic signs (energized face vs. blank/dark face). These
    // use BlockPoweredTrafficSign; the on/off texture swap is driven by the POWERED blockstate.
    // The adaptive no-U-turn and train legends live on the blankout box instead (see
    // BlankoutBoxType), which is what an intersection actually uses for them.
    initTabBlock(new BlockPoweredTrafficSign("lightsoutnopowersign"));
  }
}
