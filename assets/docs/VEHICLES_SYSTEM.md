# Vehicles and Emergency Vehicle Preemption

CSM: Vehicles (`csm_vehicles`, `modules/vehicles`) is the City Super Mod's side of Immersive
Vehicles (IV, mod id `mts`, formerly Minecraft Transport Simulator). It does two things:

- **Preemption.** Any IV vehicle running its emergency lights towards an intersection calls that
  intersection's emergency preempt, through Roads' preempt detector.
- **Parts.** Its jar carries an IV content pack, `csmvehicles`: an LED lightbar in four colour
  schemes, a preemption emitter and a siren speaker, which fit the vehicles other packs already
  provide.

- **The tree crew** (#251). A chip bed for UNU's Contractor trucks, with a chipper on its tail that
  turns the logs, brush and leaves dropped behind the truck into Parks' Mulch; a towed brush
  chipper that does the same into its own hopper; a self-propelled stump grinder, and an equipment
  trailer to carry it. The hand-guided stump grinder is in Parks, beside the chainsaw
  (`PARKS_GREENERY_SYSTEM.md`), and the vehicle grinds by the same rules.

- **The fleet.** Our own fire engine, ladder truck, ambulance and police SUV, with their lights,
  siren, horn and emitter built in; three city work trucks (a public works dump truck, a power
  company bucket truck, a rollback tow truck); and a Metro transit bus. There are 35 liveries
  across the eight. Each spawns ready to drive with nothing but IV
  installed: its wheels, seats and engine are this pack's own parts, set as default parts, and it
  spawns fuelled.

It requires Roads & Traffic and Immersive Vehicles.

---

## Preemption

### What existed

ADVANCED mode already ran a full ASC/3-style preemption sequence: entry clearance, track clear,
dwell and exit, with the yellow guarantee intact (`ADVANCED_MODE_ASC3.md`, "Preemption
clearances"). The only thing that could call a preempt was a vehicle count in a circuit's sensor
zone, which sees a vehicle at the stop bar and counts any player. The fire station alert relay's
"preemption" powered the preempt beacon, which is a lamp and changes no signal.

### The preempt detector (Roads)

`BlockPreemptDetector` (`csm:preempt_detector`) is the optical head real intersections carry on
the mast arm (`TRAFFIC_SIGNAL_SYSTEM.md`, "The preempt detector"). It is linked to a circuit like a
sensor, and a preempt whose **Trig MOV** is **DET** fires while any of that circuit's detectors has
a call. Redstone calls it too, which is how the station relay now really preempts; the call is
checked against the redstone actually there whenever the controller reads it, so it cannot latch
(issue #319). To test a preempt without a vehicle, give it a timed call:
`/blockdata x y z {tst:200}` calls for 10 s and then ends (writing `pw:1b` now ends at the next
read, since nothing powers the detector). It sits on
top of the mast arm, and a preemption beacon linked to the same circuit is its confirmation
light. A junction on span wire takes the span versions instead (`csm:preempt_detector_span` and
the three `preempt_confirm_*_span` lights, #321): the same blocks hung in the cell under a span
wire mount (`TRAFFIC_SIGNAL_SYSTEM.md`, "Span wire versions").

### The source service (Core)

Roads must not name a vehicle mod, and a module may reference only Core and the modules it
declares. So Core holds the meeting point:

- `ICsmPreemptSource`: something that can list the emitters that are on in a world.
- `CsmPreemptEmitter`: one emitter's position, horizontal heading, and kind (`EMERGENCY`, or
  `TRANSIT`, which calls transit signal priority rather than a preempt).
- `CsmPreemptSources`: the registry, plus the geometry (`sees`). Emitters are collected once a world
  tick, the first time any detector asks, and shared by every detector that tick. A source that
  throws is logged once and skipped. With no source registered a detector does not tick at all.

A detector sees an emitter when:

- it is within the detector's range (60/120/200/300 blocks) and cone (10/20/35 degrees either side);
- the detector lies within 45 degrees of the vehicle's heading.

That last condition is a real emitter's forward-facing beam. It is what keeps a vehicle that has
passed through, and is driving away inside the opposite approach's cone, from calling anything.

### Immersive Vehicles as a source

`IvPreemptSource` reads IV's own entity list for the world
(`WrapperWorld.getWrapperFor(world).getEntitiesOfType(EntityVehicleF_Physics.class)`), the same
list IV's own signal controller reads. A vehicle's heading is `(0, 0, 1)` rotated by its
`orientation`.

**Emergency lights are a naming convention, not an IV feature.** Each pack declares *custom
variables* that its lights and sirens animate on, and the panel shows a switch for each:

- IV's own pack, UNU and DKZ use `EMERLTS` (and `siren`);
- Craftspeed names its switches in words ("Emergency Lights", "City Siren").

A vehicle counts while any custom variable declared by it or by one of its parts is on, and is
`EMERLTS` or contains "emergency" or "siren". Parts count because the panel toggles every variable
of the same name together, so a lightbar fitted from another pack flashes with the vehicle's own
switch.

**Only declared variables are read.** `getOrCreateVariable` creates a variable that does not
exist, and doing that to every vehicle in the world four times a second would be a leak.

---

## The pack

### How IV finds it

IV scans every jar in the mods folder for `assets/<packID>/packdefinition.json`. It reads the pack's
JSON straight out of the zip, and its OBJ, PNG and OGG files off the classpath. So the module jar is
the pack, as UNU's jars are, and nothing registers it.

- **Item models** are IV's: every pack item is `mts:<packID>.<name>`, with its model at
  `assets/mts/models/item/<packID>.<name>.json`.
- **Sounds** are `"<packID>:<name>"`, at `assets/csmvehicles/sounds/<name>.ogg`. There is no
  `sounds.json`, so `CsmSoundsTest` and the CSM sound enums have no part in them.

**The dev client.** It loads the module from its dev jar on the classpath, which IV's scan never
sees. `modules.gradle`'s `vehiclesDevPack` task zips `assets/csmvehicles` into
`run/mods/csm-vehicles-devpack.jar` whenever the module runs. That jar has no classes and no
`mcmod.info`, so FML loads nothing from it, and it does nothing in a run without the module. A
release install needs none of this.

### The parts

Everything is written by `dev-env-utils/scripts/gen_vehicle_parts.py` from one catalogue, and its
`--check` fails on drift. The siren tones come from `gen_vehicle_sounds.py`, synthesised as seamless
loops.

| Part | Slot type | Notes |
|---|---|---|
| `csm_lightbar_led_redblue` / `_red` / `_redwhite` / `_amber` | `generic_lightbar` | One OBJ (`modelName`), a texture per scheme. Eight lamp modules flash in pairs, left then right, with the emitter strobing in the middle |
| `csm_preempt_emitter` | `generic_roofdevice` | For vehicles that keep their own lights |
| `csm_siren_speaker` | `generic_siren` | Wail (`siren`), yelp (`siren_yelp`) and hi-lo (`siren_hilo`), each its own switch |

| `csm_chipbed` | `generic_bodypart_unu_truckbed_contractor` | The tree crew's chip bed, below. Loads only with CSM: Parks & Greenery |

Those slot types are what UNU's vehicles and DKZ's parts use. A part fits another pack's vehicle by
its type string alone, as DKZ's parts already fit UNU's vehicles.

**Lights.** Lamps are OBJ objects named with a leading `&`.

- Each is `emissive`, so IV draws it in its JSON colour while lit. One model therefore serves every
  colour scheme, and a scheme's texture is only what the lenses look like dark.
- Brightness is `visibility` on `EMERLTS`, plus `translation` on `a_b_c_cycle` variables. A cycle
  variable is lit for **b − 1** ticks of every a + b + c, not b (measured off the parser in
  `AEntityD_Definable`). The fastest strobe a tick clock allows is `0_2_1_cycle`: one tick in three.

**OBJ format.** IV's parser needs `v/vt/vn` on every face, with indices global to the file. It flips
V itself, so V is written bottom-up, as in any OBJ.

### The chip bed

A chip box for a UNU Contractor's bed slot (its envelope: x ±1.40, z −1.52 to 1.50), with a chipper
on its tail. Immersive Vehicles' effectors do the work in pack JSON alone, and the part tree is
shaped by how IV links them:

```
csm_chipbed            the body in the bed slot: box, chipper, tail lights, the CHIPPER switch
  csm_chipbox          a crate (no model): click inside the box to open its 54 slots
    csm_chipper_intake      COLLECTOR: takes dropped items behind the feed tray
    csm_chipper_logs        CRAFTER: oredict:logWood x1 -> 2 Mulch
    csm_chipper_brush       CRAFTER: 8 sticks -> 1 Mulch
    csm_chipper_leaves      CRAFTER: oredict:treeLeaves x4 -> 1 Mulch
```

**How the parts link.** An effector that is a sub-part of a crate pushes what it collects or makes
into that crate. A crafter pulls its inputs from the crates it is linked to, but only those with
`feedsVehicles` set (`PartEffector.updatePartList`). So the intake drops logs into the box, and
the crafters chip them where they lie.

**One switch.** Each effector is active only while `CHIPPER` is on (`generic.activeAnimations`).
Only the chip bed declares it: a part asking for a variable it does not declare gets its
parent's (`APart.createComputedVariable`), so every effector reads the bed's one switch.

**What it takes.** The collector takes *any* dropped item in its box, not just wood. The part's
description says to switch it off after use. It runs the chipper's sound while on, and a crunch
whenever a crafter chips something.

**Loading.** The chipper's output is Parks' `csm:ground_mulch`, so the tree crew's JSON sits in the
pack's `treecrew/` subfolder, and `packdefinition.json` activates it only when `csm_parks` is
loaded. Models and textures stay at the pack's top level, since IV resolves them from the pack id,
not from the folder the JSON was in.

**A crate's slot needs its size.** IV fits an interactable part to a slot only when the slot's
`minValue`..`maxValue` holds the part's `inventoryUnits` (`ItemPartInteractable
.isPartValidForPackDef`). The chip box is 6 units, and its slot on the chip bed first declared no
range, so IV refused it without a word: a chip bed fitted from its item came without its box, and
nothing chipped. Both chip box slots (the bed's and the chipper trailer's) now take 6..6
(`CHIPBOX_UNITS` in `gen_vehicle_parts.py`). Verified 2026-10-04 on a real UNU Contractor pickup
(the bed fitted through saved data, since MCMCP cannot fit parts) and on the chipper trailer placed
from its item: the whole chain is there, and logs, sticks and leaves dropped behind it come out as
Mulch at 2 a log, 1 for 8 sticks and 1 for 4 leaves.

### The chipper trailer, the equipment trailer and the stump grinder

Three more of the tree crew, in the fleet generator (`gen_vehicle_fleet.py`), as the issue asked:

| Vehicle | What it is | Loads |
|---|---|---|
| `csm_chipper_trailer` | A towed brush chipper: tongue, the chip hopper over its axle, engine, drum with its discharge chute blowing forward into the hopper, and the infeed hood and feed table at the back. Three liveries | with Parks (`treecrew/`) |
| `csm_equipment_trailer` | A low tread-plate deck between fenders, ramps stood up at the tail, and a tie-down at the front of the deck. Two liveries | always |
| `csm_stump_grinder` | A self-propelled grinder on rubber tracks, driven from a platform at its back, with its cutter wheel on a boom at the front. Three liveries | with Parks (`treecrew/`) |

**Trailers.** A trailer is `motorized.isTrailer` with no engine or seats; its lamps follow the
towing vehicle through `hookupVariables` (running lights, brakes, turn signals). Both hook up by
`trailer_standard`, the type UNU's hitch bumpers offer (16 hookups across the installed packs, the
most common), and the DPW dump truck, the bucket truck and the tow truck now carry a rear
`trailer_standard` hitch, connected from their panel.

**The chipper's start lever.** IV's panel lists the custom switches of the vehicle you sit in and
of its parts, never a towed trailer's, so the chipper cannot be switched from the cab. It has a
lever on the engine housing instead: a `click` collision box whose action toggles `CHIPPER`. Its
chip box is the chip bed's own part (`csm_chipbox` with the intake and three crafters), placed so
the intake's offset lands behind the feed table.

**Loading the grinder.** The equipment trailer's deck is a mounted `tow_flatbed` hitch, as the tow
truck's bed is, and every fleet vehicle has the `tow_flatbed` hookup at its front. Nobody rides in
a trailer, so the hitch is worked by a `click` box on the striped tie-down that sets IV's
`connection_requested` to the deck group (UNU's hitch bumpers do the same): drive the grinder onto
the deck, click the tie-down, and it is carried; click again to unload. IV connects a hitch to a
hookup of the same type within the hitch's `distance` (3 blocks here); whatever the reason it does
not, it reports "No trailers were found anywhere near this vehicle".

**The grinder.** GRIND lowers the boom 20 degrees about its pin (40 ticks) and runs the grind
sound, Parks' own `csm:stump_grinder_grind`. IV knows nothing of stumps (its DRILL effector breaks
whatever is in its box), so `StumpGrinderMachines` does the grinding: every 5 ticks it finds the
pack's grinders with GRIND on, works out where the cutter wheel is (the boom's geometry, in the
vehicle's frame, turned by its orientation), and once the boom is down and the wheel has stayed on
one log for 2 seconds (the hand-guided grinder's pace), grinds it through Core's
`CsmStumpGrinders`. Parks registers its rules there (`ParksStumpGrinder`, shared with
`ItemStumpGrinder`), so a stump standing in the ground goes with its roots and leaves Mulch, and a
standing tree or a log on a floor is left alone. It grinds as the player at the controls (the
controller seat's rider; IV sets `lastController` only once a control is used), or else the last
driver, for build permissions; one nobody has driven grinds nothing. Verified 2026-10-04: a stump
and its root ground to Mulch; a standing oak in the same place left alone; the grinder loaded onto
the equipment trailer by the tie-down; the chipper trailer towed by the dump truck's hitch.

### The fleet

`dev-env-utils/scripts/gen_vehicle_fleet.py` writes the vehicles and their parts from one
catalogue (`--check` fails on drift). The engine and horn sounds come from
`gen_vehicle_sounds.py`.

| Vehicle | Liveries | Wheels | Engine | Seats |
|---|---|---|---|---|
| `csm_fire_engine` (custom-cab pumper, 9.4 m) | `_red`, `_lime`, `_blackred`, `_white`, `_airport` | `csm_wheel_truck` (1.1 m), duals behind | `csm_engine_diesel` | 4 |
| `csm_ladder_truck` (rear-mount aerial, 11.2 m) | `_red`, `_lime`, `_blackred`, `_white` | `csm_wheel_truck`, duals behind | `csm_engine_diesel` | 4 |
| `csm_ambulance` (Type III, 7.2 m) | `_red`, `_orange`, `_blue`, `_green` (stripes), `_yellow` (high-vis) | `csm_wheel_van` (0.8 m), duals behind | `csm_engine_diesel` | 3 |
| `csm_police_suv` (5.4 m) | `_blackwhite`, `_white`, `_blue`, `_sheriff`, `_state`, `_unmarked` | `csm_wheel_car` (0.78 m) | `csm_engine_petrol` (V8) | 4 |
| `csm_dpw_truck` (dump truck with plow, 9.7 m) | `_orange`, `_yellow`, `_white` | `csm_wheel_truck`, duals behind | `csm_engine_diesel` | 2 |
| `csm_tow_truck` (rollback carrier, 10.0 m) | `_white`, `_red`, `_yellow`, `_black` | `csm_wheel_truck`, duals behind | `csm_engine_diesel` | 2 |
| `csm_transit_bus` (40 ft low floor, 13.2 m) | `_metro`, `_cityline`, `_riverway`, `_verdant`, `_emberline` | `csm_wheel_truck`, duals behind | `csm_engine_diesel` (rear) | 13 |
| `csm_bucket_truck` (aerial lift, 9.1 m) | `_white`, `_yellow`, `_green` | `csm_wheel_truck`, duals behind | `csm_engine_diesel` | 2 |
| `csm_pickup_h150_xl` (Halden H-150 XL, crew cab, 5.9 m) | `_white` | `csm_wheel_car` (black steel) | `csm_engine_petrol` | 4 |
| `csm_pickup_h150_xlt` (Halden H-150 XLT) | `_blue`, `_black`, `_red`, `_publicworks` | `csm_wheel_van` (silver) | `csm_engine_petrol` | 4 |
| `csm_pickup_h150_service` (H-150 with the utility cap fitted) | `_publicworks`, `_white` | `csm_wheel_van` | `csm_engine_petrol` | 4 |
| `csm_pickup_silverline` (Chevrolay Silverline 1500, crew cab, 5.9 m) | `_black`, `_blue`, `_white`, `_silver`, `_red` | `csm_wheel_van` | `csm_engine_petrol` | 4 |
| `csm_subaroo_impressa` (Subaroo Impressa 5-door, 4.5 m, AWD) | `_black`, `_blue`, `_red`, `_white`, `_silver` | `csm_wheel_compact` (0.64 m) | `csm_engine_flat4` | 4 |
| `csm_subaroo_wrz_stx` (Subaroo WRZ STX sedan, 4.6 m, AWD) | `_blue`, `_gray`, `_red`, `_white`, `_black` | `csm_wheel_sport` (0.66 m, dark grey) | `csm_engine_turbo4` | 4 |
| `csm_subaroo_wrz_stx_gold` (the STX on gold wheels) | `_blue` | `csm_wheel_sport_gold` | `csm_engine_turbo4` | 4 |

**How a vehicle is built.**
- **Model:** a spec of boxes, each wearing a named cell of a 128 px texture. Liveries are only
  textures: the same cells painted differently, one PNG per definition's `subName`.
- **Lettering:** FIRE RESCUE, AMBULANCE and POLICE are set in Life Safety's 3 x 5 pixel font, so
  every machine draws them the same.
- **Lamps:** the spec records each `&` lamp as it places it, so `lightObjects` is written from the
  same spec as the model and the two cannot disagree.
- **Item icon:** each vehicle's icon is its own side view, projected off its boxes.

**What the panel shows.**
- The default car panel has four custom switches: `EMERLTS` (the lights, and so preemption),
  `siren`, `siren_yelp` and `siren_hilo` (the siren speaker's tones).
- The horn plays on IV's `horn`.
- Headlights, brake, turn and reverse lights use IV's own variables; high beams and fog lamps
  are the panel's own buttons ("Headlights, high beams and fog lamps", below).

**The IV rules this follows** (each silently breaks a vehicle when missed):
- Wheel and engine slots carry `minValue`/`maxValue` around the part's height or fuel
  consumption, or IV rejects the part, default parts included.
- The engine's `linkedParts` are the driven (rear) wheel slots, 1-based.
- One seat is the controller, and the front wheels `turnsWithSteer`.
- Enum values are lowercase.
- Right-hand wheels are `isMirrored` and turned 180 degrees.

**The ladder truck's aerial.** One switch, `AERIAL`, in place of the hi-lo tone, runs the whole
deployment:
- **Deploying:** raise to 60 degrees, then swing 90 degrees to the truck's left, then run the fly
  section out 8 m.
- **Stowing:** the same in reverse.

The aerial is three animated objects, each a group of boxes written as one OBJ object (`Obj.box`
with a `None` name adds to the object before it):
- `turntable` rotates about +y.
- `ladder_base` rotates about −x on the turntable's pivot, with `applyAfter: turntable`.
- `ladder_fly` translates along the ladder, with `applyAfter: ladder_base`.

`applyAfter` carries each with the one it rides on, and its own animation happens first, in its
own frame. The sequence comes from `forwardsDelay`, `duration` and `reverseDelay` on one 0-1
variable (`AERIAL_RAISE`, `AERIAL_TURN`, `AERIAL_EXTEND`).

**The work trucks.** Their amber lights run on `BEACONS`, which is deliberately *not* an
emergency name: `IvPreemptSource` takes `EMERLTS` and names saying emergency or siren, so a
public works or power company truck never preempts a signal. `IvPreemptSourceTest` pins this.
They carry no emitter and no siren. Each has one deployment switch:
- **`DUMP`** tips the dump body 45 degrees about its rear hinge.
- **`BOOM`** deploys the bucket truck's boom: raise 55 degrees, swing to the left, run the upper
  boom out 4 m. The bucket counter-rotates by the raise as it rides the boom, so it stays level.

**Towing.** Every vehicle in the fleet has a `Towing` hookup group with the three hookups the
community packs' tow trucks look for, placed from its own geometry:
- `tow_bumper` at the front bumper;
- `tow_wheel` under the front axle;
- `tow_flatbed` at the front, at ground level.

The tow truck has two hitches, each with a panel button (`canInitiateConnections`):
- **Flatbed:** a `mounted` `tow_flatbed` connection near the front of the deck, which carries the
  towed vehicle.
- **Wheel Lift:** a `tow_wheel` connection behind the tail, which drags it.

UNU's and the official pack's cars offer the same hookups, so the tow truck takes those too. Its
`BED` switch slides the deck back 2.6 m and tilts it 14 degrees, its tail down to the road. This
is two objects: `flatbed` rides `bed_slide`, so the tilt pivots about the truck's tail wherever
the deck has slid to. The connection point does not move with the animation; the bed is for show
and loading.

**The Metro bus.** It is lettered METRO and its destination signs read METRO BUS. That is the
Metro, the city's own name for its bus and train system. The other four liveries are the Transit
module's invented agencies (CITYLINE, RIVERWAY, VERDANT, EMBERLINE) in their flag colours, so a
bus matches its stops and shelters. The destination sign is a cell of amber LED text in the
pixel font, the livery's eighth field. `DOORS` slides the front and rear doors out and back. The
bus seats a driver and twelve passengers.

**Transit signal priority.** The bus's `TSP` switch is its priority emitter (the small box on the
roof's front edge), and it starts on: the definition lists it in `rendering.initialVariables`.
`IvPreemptSource` reports a vehicle with a `TSP` switch, or one named for transit priority, on as
a `TRANSIT` emitter; one that also has an emergency switch on is an emergency emitter, the call
that outranks it. A detector that sees the bus calls priority on an ADVANCED controller whose
priority trigger is DET: the transit phase is called and held for it, its green extended or
brought back sooner, and with queue jump heads on its circuit it leaves first. See
`ADVANCED_MODE_ASC3.md` §5d. Standard mode has no transit priority.

The lettering differs by livery (FIRE RESCUE, AIRPORT FIRE, AMBULANCE, EMS, POLICE, SHERIFF,
STATE POLICE, PUBLIC WORKS, CITY POWER; the unmarked SUV has none). `DECAL_ON` says whether it
sits on the main paint or the second colour.

**Fuel.** The vehicles spawn full (`defaultFuelQty`). A fresh install has no `diesel` or
`gasoline` fluid without a mod that adds one, and lava is the fallback.

**Testing traps.**
- A vehicle item carrying NBT is placed as a saved vehicle: its parts come from the data, so a
  `/give` with only `EMERLTS` spawns a vehicle with no wheels, seats or engine. That is still
  enough to test lights and preemption.
- Driving and the panel need IV's own key polling, which MCMCP does not drive, so both have to be
  tried by hand.

Verified 2026-10-03 in the dev client, at a four-way test intersection: two roads, an ADVANCED
controller, and an emergency preempt per street, each with two detectors (one per approach):
- the ladder truck with `EMERLTS` and `AERIAL` on, westbound on the east approach, called only the
  east detector, and the controller went N-S yellow, all red, then E-W green. Its aerial
  raised, swung to its left and ran out;
- a police SUV with its lights on, heading away down the west road: no call;
- an ambulance southbound on the north approach while E-W was held: the north detector called
  but did not take over (the same priority). The ladder truck removed, E-W cleared through
  yellow and all red, then N-S went green for the ambulance.

- the DPW truck (amber beacons on, `DUMP` on) westbound on the east approach and the bucket truck
  (beacons on, `BOOM` on) southbound on the north approach: no detector called, the body tipped
  and the boom deployed with the bucket level.

- the tow truck (beacons and `BED` on): the deck slid back and tilted down to the road; the
  Metro bus (`DOORS` on) opened its doors, which then slid forward past the nose and now slide
  back (that fix is not yet seen in game); the CITYLINE bus spawned on its own wheels. Towing
  through the panel has not been tried.

- transit signal priority, at the test intersection with the E-W phase as the transit phase,
  DET trigger, queue jump add-ons under both E-W heads: a Metro bus placed 35 blocks out, facing
  the east detector, cleared N-S, lit the bar for 4.0 s (and 10 s when set to 10) with E-W held
  red, then E-W green with the bar dark; no confirmation lamp lit.

Earlier, also verified:
- All three spawn on their own wheels, level, with every livery's texture.
- The fire engine with `EMERLTS` on, facing the detector, preempted the test intersection.
- Driving, the panel and the sounds have not been tried.

### The pickups and the utility cap

Two civilian half-ton crew cabs with a 5.5 ft bed. Each has a builder of its own, after its
real truck's signature features, so the two are told apart by shape and not only by grille;
they share only the crew cab (`raked_cab`, whose windshield leans back in steps rather than
standing upright like the cab-overs'), the bed and the lights (`pickup_lights`):

- **Halden H-150** (an invented maker, shaped after a 2018 F-150): a hood stepping down to its
  nose with two ribs, a two-bar grille with the headlights in a C of lens trim, round-cornered
  wheel openings, a low body crease, C-shaped tail lamps and HALDEN across the tailgate.
- **Chevrolay Silverline 1500** (a parody, shaped after a 2015 Silverado): a taller, flat front
  with a power dome, a two-tier grille split by a bar that runs out through square stacked
  headlights, square wheel openings under flares proud of the body, a shoulder crease, tall
  mirrors, a step under the doors, stepped tail lamps, a spoiler lip on the tailgate and a gold
  diamond badge where the bowtie would be.

**Trim by livery, wheels by vehicle.** The pickups' own cells (`trim`, `mesh`, `badge`) are drawn
only into their textures. `trim` (bumpers, bars, handles) is chrome or black per livery, so one
model is both a work-truck XL and a chrome XLT. Wheels are default parts, which a livery cannot
change, so the XL (black steel) and the XLT (silver alloys) are two vehicles. The XLT and the
service truck share the XL's OBJ through each definition's `modelName` (`model` in the spec).

**The utility cap** (`csm_pickup_cap`) is a part, not a vehicle, so it goes on any pickup, those
already on the road included. Every pickup has a bed slot of type `generic_csm_pickup_cap` at
the bed's middle on the rails, and `csm_pickup_h150_service` comes with the cap fitted. The cap
carries compartment doors, a rear door with a third brake light, a ladder rack and an amber
beacon on `BEACONS` (the part's own switch, so it shows on the panel only with the cap on; not
an emergency switch, so it never preempts). It is white only: IV finds a `defaultPart` by its
plain name, so a cap per colour would need a part per colour.

The public works livery's door lettering is a round seal ringed in the stripe colour beside
PUBLIC WORKS, after a real highway division truck.

### The Subaroos

Two parody cars (Subaroo, after Subaru), both all-wheel drive (`awd`: the engine's
`linkedParts` take every wheel, and the speed model counts four driven wheels):

- **Impressa 5-Door** (after a 2019 Impreza hatchback): a sloped hood, a hexagonal grille
  crossed by a chrome wing out to swept headlights, fog lamps in chrome-edged pods, roof rails,
  a steep hatch under a roof spoiler, wraparound tail lamps.
- **WRZ STX** (after a 2019 WRX STI): a hood scoop, a red pinstripe in the grille, big bumper
  intakes over a splitter, flared arches and side skirts, a tall wing on the trunk, four
  exhaust tips and the STX badge in red. It is the fleet's fastest, geared and powered for
  about 100 mph (its spec carries its own speed band, `band`, past the road vehicles' 82). The
  gold-wheeled WR Blue car is its own vehicle sharing the STX's model, as wheels are per vehicle.

A car is `car_cabin` (a hollow cabin from the foot of the rear glass to the cowl, wheel openings
cut from its sills and walls, wheel tubs inside, both ends' glass raked by `rake`) between two
`solid_section`s, the nose under a `sloped_hood` and the tail.

### Speed: geared to a ceiling

The fleet's first engines topped out near 40 mph (a fire engine reached about 38 in game). The
cause was IV's physics:

- **The speed factor.** IV moves a car by the motion its physics computes times the server's
  `carSpeedFactor` (0.35 by default, in `mtsconfig.json`), and the speedometer shows that world
  speed (`indicatedSpeed = axialVelocity * speedFactor * 20`).
- **Drag on the unscaled motion.** Drag (`0.5 * 1.225 * v^2 * crossSectionalArea * dragCoefficient`,
  the area 5 when a vehicle sets none) acts on the unscaled motion. A car showing 75 mph is
  running at about 2.9 times that inside the physics, against about eight times the drag.
- **Power.** An engine's push is
  `(targetRPM - rpm) / maxRPM * gear * axle * fuelConsumption * 18`. So `fuelConsumption` is the
  engine's power, and the push fades to nothing at maximum rpm.

So each vehicle is now geared to a ceiling, as a governed truck is:

- `axleRatio` comes from its `ceiling_mph`: the speed at which top gear reaches the engine's
  maximum rpm.
- Its engine has the power, and its body the drag (`drag=(cd, area)`, game figures rather than a
  real truck's), to run up close to that ceiling.
- The top speed then hardly depends on the drag figures.
- The engines are four times as strong (diesel 4.0, petrol 2.2) with six-speed automatics, so
  the tanks are four times as big (`FUEL_CAPACITY`, about twenty minutes at full throttle, as
  before).
- The engine slot's `maxValue` is 5.0. IV checks an engine's `fuelConsumption` against the
  slot's `minValue`/`maxValue` and refuses one outside them, the fleet's own default engine
  included.
- The stump grinder keeps its old speed on its own axle ratio (7.0).

`gen_vehicle_fleet.py --speeds` prints what a straight, level, full-throttle model of IV's code
(`simulate()`: rpm following the wheels, the automatic's shift points, wheelspin, drag) predicts
at the default speed factor. The model gave 43 mph for the old fire engine, against the 38 seen
in game:

| Vehicle | Top speed | 0-60 |
|---|---|---|
| Fire engine | 75 mph | 25 s |
| Tow truck | 74 mph | 25 s |
| Ambulance | 74 mph | 20 s |
| Dump truck, bucket truck | 73 mph | 24-27 s |
| Ladder truck | 71 mph | 33 s |
| Transit bus | 67 mph | 44 s |
| Police SUV | 82 mph | 13 s |

`--check` fails if a road vehicle's predicted top speed leaves 60-82 mph.

A server with another `carSpeedFactor`, or a `packSpeedFactors` entry for `csmvehicles`, scales
every one of these speeds in proportion.

Driving can be scripted: MCMCP's `client_key` with `rawKeys` (`W`, `S`, `A`, `D`) holds keys
where IV reads them. Sit in the driver's seat with a `use` click on it (the engine starts by
itself, `autostartEng`), hold the keys, and read the **vehicle entity's** position
(`nearby_entities`, type `mts:mts_entity`) at fixed tick intervals. A raw hold lasts 200 ticks
at most a call. Do not read the position with `/tp @p ~ ~ ~`: a teleport takes the player out of
the seat.

### Braking and steering

Both were IV's defaults until 2026-11, and both were weak for the reason the top speeds were:
the physics runs on the unscaled motion.

**Braking.** With the brake on, IV takes
`20 * brakingFactor * (sum of the grounded wheels' motiveFriction) / mass` off the motion every
tick (`AEntityVehicleD_Moving.performGroundOperations`). The pedal is on or off; its travel is
not read. In world terms that is `2800 * brakingFactor * friction / mass` m/s^2 at the default
speed factor. The mass is the vehicle's plus its parts' plus its fuel's, and a full tank
(`FUEL_CAPACITY / 50`) is 1,200 kg. At `brakingFactor` 1 a police SUV stopped at 0.23 g and a
fire engine at 0.14 g: 15 and 25 seconds from 75 mph.

`brakingFactor` is now worked out per vehicle (`braking_factor`) to stop it at its `brake_g`
with a full tank. Braking gets a little stronger as the tank empties, as it does on a real
vehicle. The wheels' `motiveFriction` was left alone, since it is also the traction that limits
acceleration.

**Steering.** At full lock the heading turns `(45 / wheelbase) * v / 2` degrees a tick, times
`0.3 ^ (v * (1 - steeringForceFactor) - 0.35)` once the unscaled motion `v` passes 0.35 (about
5 mph). That fade is what keeps a car steerable at speed, but at the default factor of 0 it
suits a speed factor of 1. At 0.35 the motion inside the physics is 2.9 times the speed on the
road and the fade bites that much sooner: a car held 1 g of lateral grip at 30 mph, 0.4 g at 60
and 0.2 g at 75, a turning circle half a kilometre across, and a truck about 60% of that on its
longer wheelbase.

`steeringForceFactor` is now worked out per vehicle (`steering_force_factor`) to give its
`corner_g` at `STEER_MPH` (65). One number cannot flatten the curve, so a vehicle turns tighter
than its figure below that speed and less tightly above it. `STEER_MPH` is the knob for the
whole fleet.

| Class (by `mass`) | `brake_g` | 60-0 mph | `corner_g` at 65 mph |
|---|---|---|---|
| Cars, to 1,700 kg | 1.0 | 2.7 s, 37 m | 0.95 |
| SUV, pickups, vans, to 3,000 kg | 0.9 | 3.0 s, 41 m | 0.85 |
| Ambulance, to 5,000 kg | 0.8 | 3.4 s, 46 m | 0.7 |
| Trucks and the bus | 0.7 | 3.9 s, 52 m | 0.6 |

A spec can set its own `brake_g` or `corner_g`. `--speeds` prints each vehicle's stop from
60 mph and its cornering at 40 mph and at `STEER_MPH`; `--check` fails if a vehicle's brakes
leave 0.6-1.1 g.

Both formulas were measured in the dev client (2026-11-10, a police SUV on flat ground): 0.91 g
of braking against 0.90 predicted, and 34 degrees a second of yaw at 51 mph against 34.9.

**What the pack cannot change** is how fast the steering wheel itself turns under the keys:
2 degrees a tick to a 45 degree lock, a second and a bit, and 4 degrees a tick back. That is
each player's own `steeringControlRate` and `steeringReturnRate` in `mtsconfigclient.json`.

### Performance: one object for what does not move

Immersive Vehicles makes **every OBJ object its own renderable**, positioned, checked for
animations and lights, and drawn on its own every frame. What a model costs is therefore close to
how many objects it has, not how many faces. The fleet was first written with every box its own
object and every wheel as 48 one-face objects: about 345 objects a vehicle (a body of 39 to 60,
six wheels of 48), each a few faces. Thirty-five of them parked in the demo world's lot took the
dev client from about 500 to 43 FPS looking along the lot (21.3 ms of render work a frame).

The generators now write:

- **`body`**: every box that neither moves nor lights, in one object. `Obj` collects faces by
  object name and writes each object once, so boxes given the same name merge wherever they are
  added.
- **one object per animated group** (`turntable`, `boom`, `door_front`, ...), which IV must move on
  its own.
- **one object per kind of lamp**: lamps of the same cell, colour and brightness animations share
  an object named for the first of them, its light carrying every lamp's flare in
  `blendableComponents`.
- **a wheel as one object.**

That is 8 to 16 objects a body, one a wheel and one a seat. From the same seat in the same lot,
render work fell from 21.3 ms to 2.47 ms (43 to 354 FPS); from the lot's aisle with all 35 in view
the vehicles cost under half a millisecond. Keep it that way: a new box is `body` unless it moves
or lights, and a lamp joins an existing lamp object whenever it lights the same.

The doors (2026-11) roughly doubled the objects: each door is an object and its glass another,
and the high beam, fog lamps and dome are lamps of their own. The fire engine went from 14 to 30,
the ladder truck 17 to 35, the cars 7 to about 20. Measured in the demo lot from the aisle (x 554,
z 201, dev client at 854 x 480, every module): render work 2.80 ms looking along the lot with all
38 vehicles in view, 2.32 ms from the same spot facing away. The 0.48 ms between them is an
upper bound on what all 38 vehicles cost with their doors (it includes the lot's own blocks).
No before-and-after pair was taken; the earlier "under half a millisecond" figure is the nearest.

### Inside: hollow cabins

The rider's eye is in the vehicle, and a face is drawn only from the side it faces. The first
fleet's cabs were solid boxes with glass painted on the outside, so from the driver's seat every
wall vanished, the trim floated in the air, and the third-person camera ended up inside the truck.
Every space a seat is in is now built by `cabin()`: a floor (a hundredth proud of the sill under
it, or the two fight), a roof, walls up to the belt line, pillars between the windows, a header,
the front and rear walls, a dash and a steering wheel drawn as a ring. The fire engine's and
ladder truck's crew cabs, the conventional cab (DPW, bucket, tow), the ambulance's cab and patient
module (with a pass-through window), the police SUV's greenhouse and the whole bus behind its
engine bay (with its two door openings) are cabins.

**Seat height.** IV puts a seated rider's eyes about 0.92 above the seat slot's point, so the
seat's height is what sets the driver's headroom. The Subaroos' seats first stood 0.2 above the
floor and the driver's eyes were at the headliner, looking out over the roof; a car's seats now
sit at the floor (`CAR_SEATS`, y 0.0, about 0.19 of headroom), on `csm_vehicle_seat_low`, whose
pedestal is 0.04 deep and stops on the floor's top where the trucks' 0.15 would go through it.
Check a new vehicle from its seats in game: forward, up at the roof, out the side and back.

Windows are objects named `window`: IV draws them in its own glass, from inside too when the
player's config turns on inner windows. An object named `translucent` would take the texture's
alpha instead.

### The HUD, the panel and the instruments

**The panel is U.** Every switch a vehicle declares (the lightbar, the siren tones, a deployment)
is on IV's panel, which a driver opens with U; IV's default car panel shows four. There is no
direct key per switch: IV's ten custom keys (numpad 0 to 9) are momentary inputs a pack would have
to wire up.

**Our own HUD.** Each vehicle has a HUD texture (`motorized.hudTexture`,
`textures/guis/<vehicle>_hud.png` and the `_lit` copy IV takes at night) of our own drawing: the
panel key and that vehicle's own switches on the left, the controls (W S, G lights, C horn, N
park, X view, Shift to get out) on the right. IV draws the HUD's top half by default, so
everything lies in y 0 to 70 of the 400 by 140 panel.

**Instruments.** A vehicle without instruments has a blank HUD; packs ship their own. Ours are a
speedometer (`speed`, metres a second: 0 to 120 mph over 240 degrees, numbered every 20), a
tachometer (`engine_rpm`, 0 to 8,000 over 270, numbered in thousands) and a fuel gauge (`fuel`,
a fraction, over 90, marked E, 1/2 and F). The ranges hold the fastest of the fleet (the WRZ
STX, about 100 mph at up to 7,000 rpm) without pegging a needle. All are drawn on one 1024 sheet (`textures/instruments.png`, IV's sheet size), with their own items. They
are default instruments, which IV fits only when a vehicle is created: one placed before they
existed keeps a blank HUD until it is placed again. They are HUD only: placed on the dash they
never showed, faced either way, so they stay off it until that is understood.

### Getting in: the body takes no clicks, the doors do

A seat is entered by right-clicking it. The body's collision group lists `block`, `entity` and
`attack` but **not `click`**: its boxes enclose the cab, and with `click` they took every
right-click before it reached a seat, so there was no way into a vehicle. The official pack uses
`click` only on small door and hatch boxes, and so do we (below): IV takes the **nearest** click
box a ray meets (`EntityManager.getMultipartEntityIntersect`), so a closed door is in front of
its seat. Open the door, then click the seat through the opening.

### Doors

Every cab and passenger door opens, and so do the hatches, trunks, tailgates, the ambulance's
rear and curb-side doors and the fire apparatus' compartments. Right-click a door to open or
shut it.

| Vehicle | Doors |
|---|---|
| Fire engine, ladder truck | four crew cab doors; a roll-up door on every compartment (3 or 4 a side) |
| Ambulance | two cab doors, the module's curb-side door, two rear barn doors |
| Police SUV | four doors, the rear hatch (lifts on its roof hinge) |
| Dump truck | two cab doors |
| Bucket truck | two cab doors; a hinged door on each of the service body's compartments (4 a side), shelves behind |
| Tow truck | two cab doors; two tool box doors a side |
| Pickups | four doors, the tailgate (drops) |
| Utility cap (part) | a compartment door each side and the rear door, all lifting on top hinges |
| Impressa | four doors, the hatch |
| WRZ STX | four doors, the trunk lid with its wing |
| Transit bus | either door, clicked from the curb, works DOORS (both doors, as the driver's switch does) |

**A click box that stays put blocks its own doorway.** The bus's door boxes first sat on the
body; open, the doors slid away and the boxes stayed, so the click meant for the driver's seat
hit the door box and shut the door. Every door's boxes now ride the door (`applyAfter`; the bus's
through `clicks` entries that name the leaf). **A part's own box takes clicks too.** The utility
cap's `generic` box is 2.0 wide, so it stands 0.15 behind the cap's rear door and is nearer than
a box on the door's face: the rear door's boxes reach out past it, and so do the pickups'
tailgate boxes (0.2 behind the tailgate), which the cap's box otherwise covered whenever a cap
was fitted.

**Steering wheels turn** with the front wheels: the ring is its own object
(`Vehicle.steering_wheel`), rotating about its column on IV's `rudder` (the front wheels' angle),
`STEERING_RATIO` (6) times as far, the sign the official pack uses.

**The bus's saloon lights**, a strip down each side of the ceiling, are lit while the engine runs
(`engines_on`).

**Wipers** (`Vehicle.wipers`): two arms along the foot of every driver's windshield, parked
pointing to the vehicle's right, sweeping up 95 degrees while the panel's WIPERS is on. Each arm
is an object of its own whose animations are an INHIBITOR on WIPERS (clamp 0..0: while it is off,
the animations after it do not run, so the arm rests) and a rotation on the flash cycle
`0_16_16_cycle`, eased over 14 ticks each way. A raked windshield (the pickups, the cars) has its
arms on the slope, turning about the glass's own normal (`raked_wipers`), so they stay on it.
The WIPERS button shows only on a vehicle with the constant `wipers_present`.

**Two kinds of boom.** The power company's bucket truck and the signal truck carry a **knuckle
boom** (`knuckle_boom`, `knuckle_animations`), as such trucks really do: a turret at the back of
the body, a lower boom stowed lying forward along it, an elbow at its front end, and an upper
boom folded back on top with the bucket hung at the rear. LIFT raises the lower boom about its
pin (`KNUCKLE_PIVOT`); ELBOW opens the upper boom about the elbow (`KNUCKLE_ELBOW`), a positive
turn about x lifting its tip as it points back; the bucket turns back by the lift less the
elbow and stays level. BOOM's working pose is 70 degrees up, the elbow open 140 and 90 to the
left (`KNUCKLE_POSE`). The **boom truck** (`csm_boom_truck`, `telescopic_boom`,
`tele_animations`) carries the long telescopic boom: three sections, the mid and the fly each
running out half the reach, 8 m in all; its working pose is 55 up, 6 m out and 90 left
(`TELE_POSE`).

**One set of variables moves the boom.** Every boom object animates on its manual variable
alone, read straight onto its axis:

- `BOOM_LIFT`: 0-80 degrees.
- `BOOM_SWING`: -180 to 180, + to the truck's left.
- `BOOM_ELBOW`: 0-170, knuckle booms.
- `BOOM_REACH`: 0-8 m, telescopic booms.

There is no BOOM animation and no inhibitor. Three things move those variables, and since they
all work on the same values there is never a jump between them:

- **The held keys.** CSM: Vehicles' `BoomControls` is client-only. Hold Up/Down to lift,
  Left/Right to swing, and `]`/`[` to open and close the elbow (or extend and retract the reach).
  The keys are rebindable under CSM: Vehicles in Controls.
  - **Rates per tick:** 1 degree up, 1.5 round, 1.5 at the elbow, 0.05 m out (`BoomAxes`).
  - **Message:** each tick a key is down sends the panel's own message, a
    `PacketEntityVariableIncrement` clamped to the range, to the server and nothing locally. IV's
    panel does exactly that (`GUIPanel`), and the server passes it to every client.
  - **When:** keys are read straight from LWJGL, as IV reads its own, only with no screen open
    and only for a player in the cab's controller seat or in the bucket.
  - **WASD in the bucket.** There IV's own drive keys work the boom too, as the player has them
    bound in IV's config: gas and brake (W/S) lift, turn left and right (A/D) swing, with the
    same truck-relative sense as the arrows. They are read from `ControlsKeyboard.config`, never
    through `isPressed()`, which keeps IV's own pressed state. A key held both ways, or an arrow
    and a letter the same way, still moves at one rate. In the cab WASD drives as usual.
- **The panel's buttons** step the same variables (`BOOM_MANUAL`: 5 degrees, 10, 10 and 0.5 m a
  click). Which buttons show is set by the constants `boom_present`, `elbow_present` and
  `reach_present`.
- **B, or the panel's BOOM switch.** Either flips BOOM, and CSM's server (`BoomAutoDriver`) turns
  the flip into a drive of the same variables at the same rates:
  - from stowed, to the working pose: lift, then elbow or reach, then swing; BOOM is left on;
  - from any other pose, back to stowed in the reverse order; BOOM is left off.
  - **Takeover:** a key or button that moves an axis while it drives takes over. The drive stops
    where the boom is, BOOM goes off, and steering carries on with no jump.
  - **Loading:** a truck seen for the first time only has its BOOM recorded, so loading a world
    never starts a drive.

The poses and ranges are the truck's own constants (`boom_constants`: `boom_lift_max`,
`boom_elbow_max` or `boom_reach_max`, `boom_deploy_*`), which is where the Java reads them.

**The HUD.** A player in a boom truck's controller seat or bucket sees a readout above IV's
dashboard: LIFT, ELBOW or REACH and SWING, each with its value and keys, and the B line ("B:
deploy" when stowed, "B: stow" otherwise). Key names come from the bindings, so a rebind shows.
In the bucket the lift and swing rows add IV's keys ("Up / Down, W / S"); IV draws no dashboard
there, as the bucket is not a controller seat.

Verified 2026-11-24:

- held keys from the cab, on both kinds of boom;
- B stowing from a hand pose, with an Up press partway through taking over at the pose it had
  reached;
- B stowing fully, then deploying to 70 / 140 / 90 left;
- a save and reload keeping every truck's pose with no drive starting.

A truck saved under the old animations with BOOM on loads stowed with its switch on, and one B
deploys it.

**The bucket's place** (`KNUCKLE_SEAT`, `TELE_SEAT`): a seat slot with `applyAfter: bucket`, so
its rider goes up with the boom, and `dismountPos` on the ground beside the truck.

- **Standing.** Its default part is `csm_bucket_standing`, a seat part with `seat.standing`
  and only a rubber mat for a model. IV puts a standing rider's feet on the seat's point (no
  seat offset, `WrapperEntity.getSeatOffset`) and their eyes 1.62 above it, so the slot sits on
  the bucket's floor (`ty - 0.85` on the knuckle bucket, `ty - 0.23` on the telescopic one) and
  the rim comes to the lineman's waist: they see over it and down to the road.
- **Not a controller.** IV drives the truck from any controller seat
  (`ControlSystem.controlGroundVehicle` returns before gas, brake and steering only for a
  non-controller), so until 2026-11-24 the bucket's rider could drive with WASD. Now IV never
  drives from it; `BoomControls` knows the slot by its `applyAfter` and turns WASD to the boom.
  The server takes the boom's increments from any rider: IV's variable packets check no seat.
- **The panel.** IV opens it only for a controller seat, so `BoomControls` opens and closes
  `GUIPanel` on IV's panel key (U) for the bucket, with IV's own guards
  (`canPlayerStartEngines`, not over another screen, not while its text is being edited).
- **Climbing up from the cab** leaves no controller in the truck, so IV's autostart (when on)
  stops the engine and sets the parking brake, as it does for any driver getting out. The boom
  needs neither.
- **Trucks placed before this** were spawned with the sitting seat (`defaultPart` is read only
  at spawn). `BoomAutoDriver.refitBucket` swaps it on the server: an empty `csm_vehicle_seat`
  in a bucket slot is removed and the slot's default part added from its stack with no player,
  as IV itself moves a part (`removePart`, then `addPartFromStack`). It checks every tick
  (a dozen slots per boom truck), so a seat with a rider should be swapped once they get out
  (not yet seen in game). A seat from another pack is left alone, but a CSM sitting seat fitted
  to a bucket by hand is swapped too. Verified on a copy of the demo world, whose 12 boom
  trucks all had `csm_vehicle_seat` in `part_8` on disk: on load every one held
  `csm_bucket_standing`, with the cab seats unchanged. Standing in one refitted bucket worked
  as in a new truck.
- **Verified 2026-11-24.** Control: in a cab, holding W set the truck's `throttle` to 1 (read
  from its NBT mid-hold) and the truck rolled off. In the refitted demo bucket, holding W
  raised LIFT and no `throttle` was set at all (IV sends throttle from the keys whether or not
  the engine runs, so its absence is the evidence). On freshly
  spawned trucks: in the knuckle bucket, W held raised LIFT to
  its 80 degree stop and A swung 45 left, with the truck not moving; `]`
  opened the elbow; U opened the panel and U again closed it; B stowed. In third person the
  rider stands with the rim at the waist, on both the knuckle and the telescopic bucket (W and D
  there too). From the cab, W drove the truck 22 blocks with the boom left stowed.

Verified before the standing change: on the telescopic boom, steered 40 degrees up, 60 round and
2 m out from the bucket, riding up to 12 m; on the knuckle boom, entered from the ground at the
rear (5.7 m), 30 up, 120 at the elbow and 60 round from the bucket, riding up to 12.1 m; got out
on the ground both times. The knuckle's one-touch deploy, the signal truck's knuckle steered by
hand and the boom truck's deploy were seen in game the same day.

**The signal maintenance truck** (`csm_signal_truck`, `signal_truck`): the bucket truck with an
arrow board on a frame behind the cab, its foot above the stowed booms and bucket so the
traffic behind sees it over them (`arrow_board`). `ARROWBOARD` picks its pattern,
stepped by the panel's ARROW + and - (0 dark, 1 an arrow to the truck's left, 2 to its right, 3
caution, the corners flashing in pairs), each pattern lamps lit by a visibility on its value.
Liveries: TRAFFIC SIGNALS (public works orange, and yellow) and HIGHWAY DEPT (white and
orange). The boom and arrow buttons show only on vehicles with the constants `boom_present`
and `arrow_present`.

**The plow** (`plow_boxes`, `plow_moldboard`): a moldboard curving back in the middle and
rolling forward at the top, written as slanted segments sharing their edges (`Vehicle.slab`), a
black cutting edge, end plates, ribs, an A-frame back to a push plate on the bumper with a lift
cylinder, and a marker rod at each end. The push plate runs down past the A-frame's lowest
place: the plow moves as one group, so on a short mount the lowered plow's A-frame hung in the
air beside the truck. It is one group carried raised (its edge 0.32 off the road, its top just
under the headlights) and PLOW lets it down 0.3 onto the road.

**The plow clears snow.** It uses IV's own SNOWPLOW effector (`snowplow_json`,
`csm_snowplow`):

- The part is invisible, on a permanent slot (`isPermanent`, so the wrench cannot take it off)
  at the lowered blade (`SNOWPLOW_SLOT`).
- Each effector box removes the snow layer or snow block at its centre
  (`WrapperWorld.removeSnow`). The four boxes sit 0.8 apart across the blade, closer than a
  block, in the block just above the road.
- It runs only while PLOW is down: the part's `activeAnimations` read PLOW, which it does not
  declare, so it gets the truck's (as the chip bed's effectors do).

Verified 2026-11-24: lowered, the truck cut a lane about 4 blocks wide through two-layer snow, a
snow block wall and a two-high wall, leaving only what lay outside the blade's width. Only trucks
placed after this change carry the part.

**The dump truck's tail and chassis** are built so nothing floats:

- the body rides on a black subframe from the frame up to its floor;
- a light panel across the frame end carries the tail, turn and reversing lamps and the rear
  beacons, with hinge brackets from the panel up to the body floor;
- a low underride bar hangs on two hangers below the panel, with the reversing alarm under the
  panel's outer end;
- mud flaps on brackets sit behind the rear wheels.

Before this, the lamps and beacons hung in the air beside a 1 m frame end, and the body floated
0.7 above the rails.

**Raked windshields** (`raked_windshield`): the pickups' and cars' windshields are one sloped
pane (`Vehicle.slab`), a slim slanted A-pillar each side and a triangle of side glass under it
(`Vehicle.poly`). They were stepped boxes, which put a staircase of pillar across the driver's
view and a seam in the glass at every step. The mirror and visors were made smaller and set
higher for the same reason.

**Cab fittings** (`interior`): every driver's cab has an instrument cluster on the dash face behind
the steering wheel (the `gauges` cell: two dials; a lamp lit 0.6 on `running_light`, so it glows
when the lights are on), a rear-view mirror on a stem from the roof (the `mirror` cell), a sun
visor each side and, except in the bus (whose aisle runs there), a console with a shifter between
the front seats, 0.1 either side of the middle because the cars' front seats stand from 0.11. The
seat part has side bolsters and a headrest on two posts, still one object.

**Wheels** (`wheel_obj`, `wheel_texture`): still one object each (IV draws every object on its
own), now 32 sides with a rounded shoulder between the tread and each sidewall, the sidewall
down to the rim, and on the outside the rim's lip with its face set back into it (`dish`). Each
wheel has a rim style (`WHEELS`' last field) for its face and its size in the tyre
(`RIM_RATIO`): `truck` (steel, hand holes, ten lug nuts), `steel` (the XL's black steel),
`spoke6` (the vans' alloys), `spoke5` (the Impressa), `spoke10` (the STX, grey or gold). Faces
are drawn at four times size and scaled into a 64 px texture; the item icon is the wheel's own
face in its tyre. **A set-back rim can be hidden by the body:** the cars' rear wheel tubs ran out
to the body side and stood in front of the rim's face, so they now stop inboard of the tyre.

**Wheel openings** (`Vehicle.wheel_arch`): a region cut from every body box added after it (as a
door region, but what falls in it is dropped), the cut faces closing the opening, with a black
liner on its roof and inner wall written past the cut. The police SUV had none and hid all but
the bottom of its wheels; its rear doors and front doors' lower corners now take the notch.

**Hazards.** The panel's HAZARDS flashes all the turn lamps (`turn_signal`). A turn lamp's
visibility is the flash cycle and its brightness the sum of two translations, its own turn
signal and HAZARDS: visibilities AND and translations add, so either one lights it. Trailers
carry HAZARDS over the hitch (`hookupVariables`), and so does the chip bed's tail lamps on
another pack's truck, when that truck has a HAZARDS variable.

**How a door is built** (`gen_vehicle_fleet.py`, `Vehicle.door`). A door is declared as a region
of the body *before* the boxes it takes are added. Every box added afterwards that lies in the
region is cut along the region's edges (`_cut`, along the axes the region names), and the piece
inside goes into the door's own OBJ object. So the cab wall, the window glass, the lettering, the
handles and the stripes that cross a door all come apart at the door's edges and swing with it,
and the wall and the door can never disagree. The rules:

- **Thin shell only, for side doors.** A side door's region is the wall's thickness out to 0.06
  past it, so mirrors, steps and fenders (thicker) stay on the body.
- **Glass** goes into `<door>_window`, an animated object with `applyAfter` the door. IV draws
  any object whose name contains "window" as glass, so the door itself must not.
- **Lamps are never cut.** A lamp object whose every box lies on one door rides it (`applyAfter`,
  the police SUV's rear warning lamps on its hatch); one that is partly off it stays.
- **Order matters.** A box added before the door is declared is not taken, which is how the
  compartments' shelves stay behind their roll-up doors.

**Click boxes.** IV's collision box is `width` in both x and z, so a door is a row of small cubes
(`click_row`), in a `click` group with `applyAfter` the door: the boxes swing with it, and an open
door is clicked shut where it now stands. Each box toggles the door's variable
(`variableName`/`variableType: toggle`, the official Mustang's form). The variable is the door's
object name (`door_fl`, `door_hatch`, `tailgate`, `comp_2r`).

**Swings.** Side doors are hinged at their front edge and open 70 degrees (`DOOR_SWING`) in 12
ticks: about y, negative on the left (+x) and positive on the right, as the Mustang's. The barn
doors open 100 degrees on their outer edges; a hatch or trunk lifts about x (75 and 55 degrees),
a tailgate drops 90. Door sounds are animation sounds: `door_open` as the swing starts,
`door_close` as it ends (`gen_vehicle_sounds.py`).

**Roll-up doors** shrink into their top edge. IV's SCALING animation scales by the unit axis
times `value x |axis| + offset`, a zero component meaning 1
(`AnimationSwitchbox.runScaling`, `DurationDelayClock.clampAndScale`), so a y axis of -0.96 with
an offset of -1 is a scale of 1 shut and 0.04 open, about the `centerPoint` on the door's top.
Behind each door, a hair behind its face so it is hidden while the door is down, is a dark recess
with two shelves (`compartment_shelves`). The roll-up runs 18 ticks to the `rollup` sound.

**The dome light.** A cab with doors has a dome lamp (`Vehicle.dome`) whose brightness is one
translation per `door_*` variable: they add, so it is on while any door is open. Tailgates, trunks
and compartments (not `door_*`) light no cabin.

## Reversing alarms

The work trucks have a reversing alarm (the dump/plow truck, the bucket, signal, boom and tow
trucks). It is a part, not part of the body, so the wrench takes it off and either kind goes on.
It sits on a slot of its own type (`generic_csm_backup_alarm`, `BACKUP_ALARM_TYPE`) under the
tail beside the frame rail, the spec's `backup_alarm` position. The white noise alarm comes
fitted (`BACKUP_ALARM_DEFAULT`).

- **`csm_backup_alarm_whitenoise`**: a black housing. It plays `backup_whitenoise`, a
  broadband alarm.
- **`csm_backup_alarm_beeper`**: a yellow housing. It plays `backup_beeper`, the classic beep.

Each part has one looping sound with a visibility animation on `vehicle_engine_reversed_1`. The `vehicle_` prefix matters. A part resolves the vehicle's computed variables (`engine_*`, `brake` and the like) only through that prefix (`APart.createComputedVariable`), and the bare `engine_reversed_1` on a part is silently 0. Switch variables such as the siren speaker's `siren` reach a part without the prefix, which is why that part works without one. `engine_reversed` is IV's "gear < 0" (`PartEngine`), so the alarm runs while the truck is in reverse, moving or not, as a real one wired to the reverse light does.

Both sounds are recreated in `gen_vehicle_sounds.py` from measurements of real recordings; no
audio is cut from them.

- **The white noise alarm:** bursts of 0.38 s every 0.745 s, of noise shaped to the
  recording's third-octave levels (`WHITENOISE_BANDS`). It peaks at 1-1.6 kHz, with a second
  rise at 3-4 kHz.
- **The beeper:** a 1,186 Hz tone with its weak 2nd and 3rd harmonics (-33 and -40 dB), on
  0.54 s of every 1.03 s. That recording's background static has no part in it.

Each sound is a whole number of periods, starting on a burst, so it loops clean.

**Verified** 2026-11-24, by ear in an unmuted client with the user listening:

- a DPW truck backing up gave the white noise alarm;
- the wrench took that part off and fitted the beeper;
- the same truck then beeped in reverse.

The truck was driven with fuel use set to 0 in the dev run's `mtsconfig.json` for the test, then put back. Trucks placed before the alarm existed do not have one, because IV fits default parts only when a vehicle is created.

## Headlights, high beams and fog lamps

**The cone.** IV draws a light cone for any blendable component of a light that has a
`beamDiameter` (`RenderableVertices.createLightBeams`): its apex 0.15 behind `pos`, `beamDiameter`
metres across at `beamLength` along the axis, which must be a unit vector. The flare and the cone
are drawn only in the blended pass, at alpha `(1 - world light at the vehicle) x brightness`
(`RenderableModelObject.render`), so **they show at night and not at noon**, and only with the
player's `renderBeams` config on. Do not set `isBeam`: that is a different mode (the object itself
is the beam mesh), and the renderer then skips the light's flares and cones.

| Lamp | Variable | Axis (down) | Diameter x length | Brightness |
|---|---|---|---|---|
| Low beam (`&Headlight`) | IV's `headlight` (G) | about 4.6 degrees | 4.5 x 12 m | 1 |
| High beam (`&HighBeam`) | `headlight` and `HIGHBEAM` | about 0.9 degrees | 6.5 x 30 m | 0.55 |
| Fog (`&Fog`) | `FOG` | about 8 degrees | 7 x 6 m | 1 |

A light is bound to its OBJ object by name, so the high beam has an object of its own: a box
hidden inside each headlamp, not emissive (it adds only its flare and its cone). Its brightness
animations are two visibilities (an AND: any false is 0) and a translation of 0.55. At 1 the long
cone washed out everything seen head-on. The Silverline and the Impressa have fog lamps.

**The panel.** HIGH BEAM and FOG (and WIPERS and HAZARDS, below) are buttons on our own panel (`csmvehicles:csm_car`,
`jsondefs/panels/csm_car.json`): IV's default car panel component for component, plus a fifth
column. They are not custom variables, because the default panel has four custom switch slots and
the fire apparatus already fill them. A panel button with a `clickAction` toggles any variable,
and FOG's button shows only on a vehicle whose definition sets the constant `fog_present`
(`constantValues`). The HUD lists HIGH BEAM and FOG LAMPS with the vehicle's switches.

**Testing.** Put the vehicle in the dark (`/time set 18000` in a test world), sit in it, press G,
and open the panel (U) for the high beams.

Verified 2026-11-24 in the dev client, in a flat test world at night: the police SUV's four doors
and hatch opened from their click boxes, the driver's seat was entered through the open door, the
dome lit, low beams on G, high beams from the panel (whose FOG button stays hidden on the SUV);
one of each other kind opened from a click: a fire engine compartment (rolled up onto its
shelves), the ambulance's barn doors and curb door, the Impressa's door and hatch, the
Silverline's tailgate, the STX's trunk and wing, the bus doors from the curb; the Silverline's fog
lamps from its panel. Then every door vehicle spawned with all its doors open (a `/give` carrying
the door variables, through a command block for the long ones), seen whole by day, and one of each
kind clicked shut where it stood open: an SUV door, its hatch, the STX's trunk, the H-150's
tailgate, an ambulance barn leaf and a fire engine compartment (whose click boxes are scaled up
into the rolled shutter, not swung). Later the same day: a bucket truck compartment, a tow truck
tool box and the utility cap's side and rear doors opened from clicks; the bus boarded through
its open door to the driver's seat; the bus's steering wheel turned with A held; the saloon lights
lit with the engine running. Then WIPERS and HAZARDS from the police SUV's panel: its wipers swept
the upright windshield and its turn lamps flashed together; an Impressa spawned with both on swept
its raked windshield. Then the cab fittings seen from the drivers' seats of the police SUV (its
cluster lit with its lights on), the Impressa, the H-150 and the fire engine, and the SUV's seats
and console from the back. Then the new wheels on an Impressa, a gold-wheeled STX, the police SUV
(in its new openings), a bucket truck and a service pickup. Not heard: the door sounds (the test
client is muted).

---

## Getting unstuck

With lag or a wonky turn, an IV vehicle can end up partly inside blocks: sunk into the ground, a
road deck or a wall. IV boosts a wheel out of the ground only when nothing is above it, so a vehicle
with blocks over its wheels stays stuck, and its collision holds it in every direction.
`VehicleRescue` (server, every IV vehicle, not only the pack's) gets it out.

- **Automatic.** Each tick it tests every vehicle's block collision boxes (body and wheels, the
  boxes IV collides with), each shrunk by 1/8 block so a wheel resting a hair into the road never
  counts. Leaves and liquids never count, as IV ignores them. A vehicle with a box inside a solid
  block for 60 ticks (3 seconds) in a row is lifted straight up to the first height where every box
  is clear, in 1/16 block steps, at most 32 blocks. The lowest clear height is the top of what it
  was stuck in, so a truck that fell through a road comes back up onto it. Heading, parts, fuel,
  inventory and riders all stay. A tunnel or a garage is open air, so a vehicle driven into one is
  never touched. With no room within 32 blocks it is left alone and tried again in 30 seconds.
  Every loaded vehicle of every pack is watched, parked ones too, and the test reads every block
  its boxes cover (about 30 for the grinder, 150 for a truck, 270 for the bus), so it runs on one
  tick in ten for each vehicle, spread over the ticks by the vehicle's id; the stuck count goes up
  ten at a time from the first test that finds it stuck, so the lift comes 3 to 3.5 seconds after it
  was buried.
- **The unstick key** (Home by default, under CSM: Vehicles in Controls; `VehicleRescueKey`, any
  seat of any vehicle). It flips the vehicle's `csm_unstick` variable through IV's own toggle
  packet, and a flip acts at once:
  - inside a block by even a little (the test shrunk only 0.02 at the sides and top): lifted as
    above, with no wait;
  - in no block but with blocks directly above (the air pocket under a road it fell through, or
    a hole): it climbs up through them to the first clear height on top. This also takes a
    vehicle in a parking garage up to the deck above, which is what the key is for;
  - nothing within 6 blocks above (`MAX_HEADROOM`): it says the vehicle isn't stuck, so a press
    under a bridge, in a tunnel or in a tall hall does not put the vehicle on its roof.

  The key is answered at most once a second for each vehicle: a press reads every block the
  vehicle's boxes cover at up to 512 heights.
- **The move.** It is IV's own server movement: the position moves, the server's sync total
  (`serverDeltaM`) takes the move, and every client gets the `PacketVehicleServerMovement` IV sends
  each tick, so clients slide the vehicle up with their usual correction. A load mounted on a
  flatbed is never tested or moved; it rides its hitch. A towed trailer that is not mounted is
  tested on its own.
- **Chat.** Every player riding is told what happened (`csm_vehicles.rescue.*`), and the server
  log gets a `Lifted stuck vehicle` line.

Its watch list is kept per world (`AbstractVehicleTicker`, which all three of these extend), so each
dimension ticking prunes only its own vehicles.
`BoomAutoDriver` was fixed the same way: one map across worlds was wiped every tick by any second
loaded dimension, so B could never start a drive on a server with the Nether loaded. The stump
grinder's lowering and grinding state (`StumpGrinderMachines`) is kept per world for the same
reason: with one map, any second loaded dimension reset a grinder to the start of its lowering
every 5 ticks, so it never ground.

**Verified 2026-11-24** (Roads + Vehicles dev client, flat world, one bucket truck):
- A placed truck left alone 6 seconds was not lifted.
- Stone filled 2 and then 3 blocks deep around it was climbed out of by IV's own wheel boost, with
  no rescue. This is IV's behaviour, not a bug: the boost works while a wheel has open air above.
- Fully encased in stone, the truck was lifted 3.06 blocks onto the top after 3 seconds, at the
  same height above the surface as when it was placed. The client saw it there too.
- In the cab on open ground, Home said "isn't stuck".
- Under a 2-block ceiling with air between (the pocket under a road), nothing happened on its own.
  Home climbed it 6.7 blocks onto the ceiling with the rider aboard, and W then drove it off
  normally.
- Not tested in game: the multi-dimension fix (a single-player flat world unloads its other
  dimensions), and a towed trailer being rescued.

---

## Build

`csm_vehicles` is the module system's one module that depends on another mod. Its `modules.gradle`
entry has `external: true`, which puts the `vehiclesExternal` configuration on the module's
compile, test and reobfuscation classpaths. That configuration is IV 25.0.0 from CurseForge
through Curse Maven (`curse.maven:immersive-vehicles-286703:10155435`), deobfuscated: Modrinth had
no 25.0.0 when it came out. It goes on the dev run classpath only when the module runs
(`MODULE_SYSTEM.md`, "Another mod as a dependency").

**Version.** Compile against what the Alto packs ship: 25.0.0 since 2026-12-09 (24.0.0 before).

**IV 25.0.0 (2026-12-09).** No source change was needed. Between 24.0.0 and 25.0.0 IV removed
one built-in variable the module never read (`part_isSpare`, now a computed variable), changed
`JSONParticle.scale` to accept an `[x, y, z]` array as well as a number (the pack has no
particles), and added fields elsewhere; every class, field, method and `ControlsKeyboard` constant
the module touches is unchanged. Checked in a dev client with every module, IV 25, Official
Content Pack V30, UNU Civilian and Parts 6.8.0 and Craftspeed 1.7.5, on a copy of the demo world
saved under IV 24:

- all 83 saved vehicles loaded and rendered, doors and booms as saved, and the pack loaded with
  no `csmvehicles` error;
- a fire engine with `EMERLTS` on, coming down Main St, preempted the junction (its approach went
  green against Transit Ave's recall); removed, the controller ran yellow 4 s and all red 2 s
  and went back to normal service;
- in the bucket truck's cab, held W drove it (IV auto-started the engine), S braked, B
  (`BoomAutoDriver`) stowed and deployed the boom, a held arrow key swung it 90 to 150 degrees;
- the bucket's standing place took a rider by a click, and U there opened IV's panel;
- encased in stone, the truck was lifted onto it by `VehicleRescue` after 3 s;
- a chipper trailer placed from its item came with its chip box, intake and crafters; its start
  lever turned `CHIPPER` on, and logs, sticks and leaves dropped at the feed table came out as
  Mulch (2 a log, 1 for 8 sticks, 1 for 4 leaves);
- the stump grinder, its cutter on an oak stump standing in dirt, ground it away and left Mulch
  once GRIND was on.

**Custom keybinds.** IV 25 lets a vehicle bind its custom variables to IV's Custom 1 to 10 keys
(`customKeybinds`, each a name, a `keyIndex` and an action), listed on the HUD. The grinder binds
GRIND to Custom 1 (numpad 0 by default), so it no longer needs the panel. `keyIndex` counts from
1: IV's HUD reads the key at `keyIndex - 1`, and a 0 crashes the client the moment someone sits
in the vehicle.

UNU Parts 6.8.0 drops two
items, `unuparts_connection_unu_pallet_carrier` and `_pallet_mover`; a world that held them asks
about the missing entries on load. Nothing of CSM's uses them.

---

## Testing in game

**The demo world**, "CSM Vehicles Demo" (built by `build_vehicles_demo.py` in a dev client with
every module): the preempt junction of Main St and Transit Ave, a lot with every livery, and a
showroom east of the lot with one of every model, its doors clicked open, and signs on what to
try (the panel's switches, getting in, `/time set 18000` for the light cones).

```
./gradlew runClient -PcsmRunModules=vehicles
```

This runs Core, Roads, Vehicles and IV. Copy any vehicle packs you want into `run/mods` first
(`iv-official-content-pack.jar`, UNU's).

**Switching a vehicle's lights on without the panel.** IV loads a vehicle item's saved variables
when it is placed:

```
/give @p mts:mtsofficialpack.firetruck 1 0 {variablescount:1,variables0:"EMERLTS",EMERLTS:1.0d}
```

**Traps:**

- **A placed vehicle faces 90 degrees from its placer** (`ItemVehicle`: yaw + 90). To place one
  facing west, stand facing north. A vehicle that looks wrong in a screenshot is probably right;
  log its heading.
- **IV polls the mouse itself** (`ControlSystem.controlGlobal`). MCMCP's `use` key reaches vanilla
  but not IV's part fitting, so fitting a part to a slot has to be done by hand.
- **IV can crash a fresh world on its first load in dev**, with a `LinkageError` (duplicate
  `ASMEventHandler_..._WrapperWorld_onIVWorldTick`). The client and integrated-server threads both
  register a world wrapper's event handler, and Forge's handler cache is not thread-safe. It is
  IV's race, not CSM's. Relaunch.

Verified 2026-10-03 against IV's fire truck in the dev client:

- lights on, facing the detector: entry yellow 3.5 s, all red 2 s, the emergency approach green;
- vehicle removed: exit yellow, red, back to normal service;
- trucks parked across the approach with their lights on: ignored;
- redstone on the detector: the same sequence.

---

## What is next

- A hand check of the tree crew's panel, lever and tie-down by a player, and of fitting the chip
  bed with the wrench (MCMCP drives clicks on collision boxes, but not part fitting or the panel).
- The ladder truck, with an animated aerial; more liveries; driving and sound tuning from play.
- Transit signal priority for other packs' buses: they have no `TSP` switch, so they would
  need one fitted as a part, or a name list like the emergency one.
