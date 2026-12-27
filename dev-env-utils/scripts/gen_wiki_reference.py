#!/usr/bin/env python3
"""Generate the block reference pages of the CSM guidebook, under ``docs/reference/``.

Why this is generated and not written
-------------------------------------

There are over sixteen hundred blocks and the mod gains more most weeks. A hand-maintained
catalogue is a catalogue that is wrong by the next release, and the old GitHub Wiki is the proof:
it was **415 blocks short**, including the entire Furniture tab, because its generator found blocks
only through ``initTabBlock(Foo.class)`` and never saw the ones registered as instances --

    initTabBlock(new BlockTrafficSign("stopahead"))

-- which is how most new content is registered. This builds on ``csm_block_index``, which handles
both forms and is already the shared source of truth for the recipe tooling, so the catalogue cannot
drift from the mod again.

Block stats
-----------

Only about 260 block classes call ``super(Material.…)`` themselves; the rest inherit the call from
an abstract base. So stats are resolved by walking the ``extends`` chain until a call is found --
every road sign, for example, gets its hardness from ``AbstractBlockSign`` four levels up. Where no
call can be found the columns are left blank rather than guessed at: a wrong number in a reference
is worse than an absent one.

Keeping it current
------------------

The site publishes only what is committed; nothing regenerates this at deploy time. So a block added
without re-running this is simply missing from the guidebook -- 58 were, before ``--check`` existed.
``--check`` writes nothing and exits 1 if ``docs/reference/`` differs from what the sources would
produce, and every pull request runs it.
"""

import argparse
import io
import os
import re
import sys

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, SCRIPT_DIR)

import csm_block_index as index_tool  # noqa: E402  (path set above)

REPO_ROOT = index_tool.REPO_ROOT
LANG_FILES = index_tool.lang_files("en_us")
OUT_DIR = os.path.join(REPO_ROOT, "docs", "reference")

# The AbstractBlock constructor every stat in the old wiki came from:
#     super(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0)
#            material      sound            tool       lvl hard  resist
#
# Matched by position rather than by shape, because the shape varies. A factory writes
#     super(initRegistryName(name), SoundType.STONE, "pickaxe", 1, hardness, 10F, 0F, 0)
# where the first argument is a call and the hardness is a constructor parameter. Splitting the
# argument list keeps the four literals that are still there instead of throwing the call away.
_SUPER_CALL_RE = re.compile(r'super\(')
# A block made by a factory from CsmBlockSettings; see read_factory_stats.
_TAB_FACTORY_RE = re.compile(r'initTabBlock\(\s*new\s+[\w.]+\s*\(')
_SETTINGS_CONST_RE = re.compile(r'\bCsmBlockSettings (\w+) = ([^;]+);')
_SETTINGS_OF_RE = re.compile(r'CsmBlockSettings\s*\.\s*of\s*\(')
_SETTINGS_NAME_RE = re.compile(r'(?:(\w+)\s*\.\s*)?([A-Z][A-Z0-9_]*)\b')
_NUMBER_RE = re.compile(r'^-?\d+(?:\.\d+)?[FfDd]?$')
_TOOL_RE = re.compile(r'^(?:null|"[^"]*")$')


def _split_args(text, start):
    """Split the argument list of a call whose '(' is at ``start``, on top-level commas."""
    depth = 0
    args = []
    current = []
    for i in range(start, len(text)):
        ch = text[i]
        if ch in "([":
            depth += 1
            if depth == 1:
                continue
        elif ch in ")]":
            depth -= 1
            if depth == 0:
                args.append("".join(current).strip())
                return args
        if depth == 1 and ch == ",":
            args.append("".join(current).strip())
            current = []
        else:
            current.append(ch)
    return None


def _number(arg):
    """A literal number as written, or None when the argument is a name rather than a value."""
    return arg.rstrip("FfDd") if _NUMBER_RE.match(arg) else None

# tile.<registry>.name=Display Name
_LANG_RE = re.compile(r'^tile\.([a-z0-9_]+)\.name=(.*)$')

# tab id -> (page slug, human title, one-line description)
TABS = {
    "tabbuildingmaterials": ("building-materials", "Building Materials",
                             "Bulk material sets, with matching stairs, slabs and fences."),
    "tabconstructionsite": ("construction-site", "Construction Site",
                            "What stands around a building while it goes up: scaffolding, "
                            "formwork, earthworks, site logistics and facilities."),
    "tabfurniture": ("furniture", "Furniture",
                     "Interior fittings: seating, counters, appliances and fixtures."),
    "tabgaming": ("gaming", "Gaming",
                  "Arcade cabinets and the playable machines that go with them."),
    "tabhvac": ("hvac", "HVAC",
                "Heating and cooling that actually simulates room temperature."),
    "tabinteriorfinishes": ("interior-finishes", "Interior Finishes",
                            "The surfaces that go on last: ceiling finishes, and the floor "
                            "and wall finishes that join them."),
    "tabexitsemergency": ("exits-and-emergency-lighting", "Exits & Emergency Lighting",
                          "Exit and stair signs, and the emergency lights that take over when "
                          "the power fails."),
    "tabemergencyservices": ("emergency-services", "Emergency Services",
                             "Fire, police and ambulance station fittings, community warning "
                             "sirens and dispatch."),
    "tabfireprotection": ("fire-protection", "Fire Protection",
                          "Sprinklers and the rest of what a building fights a fire with "
                          "besides its alarm."),
    "tablifesafety": ("life-safety", "Fire Alarm & Detection",
                      "Fire alarm panels, pull stations, horns, strobes, speakers and "
                      "detectors."),
    "tablighting": ("lighting", "Lighting",
                    "Street lights, floodlights, pendants and sconces, all switchable."),
    "tabmarketstore": ("market-store", "Market & Store",
                       "Grocery stores and shops: stocked refrigerated displays, gondola "
                       "shelving, produce, the checkout lane and its registers and card "
                       "terminals, carts, aisle signs and the shop floor's fixtures."),
    "tabstairsrailings": ("stairs-and-railings", "Stairs & Railings",
                          "Stairs, and the railings, guards and wall handrails that follow a "
                          "flight up and level off across its landings."),
    "tabescalators": ("escalators-and-walkways", "Escalators & Walkways",
                      "Escalators and moving walkways for malls, stations and airport "
                      "concourses, built whole between two landings by the Escalator "
                      "Planner."),
    "tabmaterials": ("materials", "Materials",
                     "The CSM Fabricator, which turns vanilla ingots into CSM blocks."),
    "tabnovelties": ("novelties", "Novelties",
                     "Decorative oddities that did not belong anywhere else."),
    "tabparks": ("parks", "Parks",
                 "Park amenities: benches, tables, bins, playground pieces, fountains and "
                 "irrigation."),
    "tabcommercialoffice": ("commercial-office", "Commercial & Office",
                            "The furniture of offices, schools and studios: desks that join "
                            "into runs and L-shapes, cubicle panels, office seating, boards "
                            "that join into one of any size, classroom seating, lecterns, "
                            "lockers, a trophy case, projectors, the cafeteria table, the "
                            "things on a desk and a copier that copies books."),
    "tabresidential": ("residential", "Residential",
                       "The furniture of homes: dining and living room furniture and sofas "
                       "that join into runs, kitchens with working appliances, beds you can "
                       "sleep in, bathrooms and laundry, living room extras, and the backyard."),
    "tabpowergrid": ("power-grid", "Power Grid",
                     "Utility poles, transformers and the Forge Energy that runs through them."),
    "tabroadmarkings": ("road-markings", "Road Markings",
                        "Road paint: straight and slanted lane lines, centre lines, stop bars "
                        "and crosswalk bars in white, yellow and red, for streets at any angle "
                        "to the grid, and the shared lane and bike lane symbols."),
    "tabroadsigns": ("road-signs", "Road Signs",
                     "The MUTCD sign set, grouped the way the manual groups it."),
    "tabsignage": ("signage", "Signage & Advertising",
                   "Street ad kiosks, wall poster boards and billboards built to size."),
    "tabstreetscape": ("streetscape", "Streetscape",
                       "Street fixtures between the curb and the building line: fire "
                       "hydrants, bollards, delineators, manhole covers, utility lids, drainage "
                       "grates, pad-mount transformers, utility pedestals, news racks, "
                       "mailboxes and parking meters."),
    "tabstructureframing": ("structure-framing", "Structure & Framing",
                            "Steel and wood stud walls, the structure that spans between "
                            "them, and structural steel."),
    "tabtechnology": ("technology", "Technology",
                      "Computers, network gear, TV accessories and speakers, and the school clock, bell and PA set."),
    "tabtechcomputers": ("technology-computers", "Technology - Computers & Peripherals",
                         "Gaming rigs, workstations, monitors, keyboards of every kind, mice "
                         "and the rest of what sits on a desk around a computer."),
    "tabtechnetworking": ("technology-networking", "Technology - Networking & IT",
                          "Micafi network gear: desktop and rack switches, gateways, wireless "
                          "access points and bridges, server racks and the cabling a building's "
                          "network runs on."),
    "tabtransit": ("transit", "Transit",
                   "Public transit: bus stop flags, timetable and map cases and the arrival "
                   "display (road signs, stood on the Road Signs tab's sign posts), bus "
                   "shelters, bus station departure boards, fare gates, the fare vending "
                   "machine and the tickets and cards they take, station and platform fit-out, "
                   "station entrances and fare lines, and the airport terminal and airside."),
    "tabtransitconveyors": ("transit-conveyors", "Transit - Baggage & Conveyors",
                            "Baggage handling and item logistics: belts one and two wide, "
                            "corners, end rollers, inclines and lifts, merges, splitters, "
                            "diverters and accumulation zones, the inline screening machine "
                            "and the carousels, photo-eyes, emergency stops, warning beacons "
                            "and buzzers, and the bags that ride them."),
    "tabhealthcarepatientcare": ("healthcare-patient-care", "Healthcare - Patient Care",
                                 "Patient rooms and wards: hospital beds, patient headwalls, "
                                 "bedside monitors, IV poles, the room's furniture and TV, "
                                 "cubicle curtains on their ceiling track, the nurse call "
                                 "devices and corridor dome lights, and the corridor rails."),
    "tabhealthcareclinical": ("healthcare-clinical", "Healthcare - Clinical",
                              "The clinical side of a hospital: the nurse call master panel, "
                              "wall dispensers, infection control carts and bins, linen, "
                              "medical gas outlets and the eyewash station."),
    "tabvenuesseating": ("venues-seating", "Sports & Venues - Seating & Venue",
                         "What every sports venue shares, starting with the seating bowl: "
                         "stadium seats in ten "
                         "colours, aisle-end standards with their row letters, the "
                         "companion seat and wheelchair space, aisle step lights and "
                         "handrails, glass guards for tier and suite fronts, and the "
                         "section and portal signs over the vomitories."),
    "tabvenuesarena": ("venues-arena", "Sports & Venues - Arena",
                       "An arena's event floor: rink ice and its lines, the painted circles, "
                       "crease and spots laid round their anchors, dasher boards and glass "
                       "(straights, 45 degree corners, the true curve of a rink's corner, the "
                       "bench gate and penalty box door), the hockey goal, benches, the "
                       "scorer's table, the ice resurfacer and ice plant; the maple court, its "
                       "lines and painted keys, and the portable basketball stanchion."),
    "tabvenuesballpark": ("venues-ballpark", "Sports & Venues - Ballpark",
                          "Baseball and softball: turf in two mowing tones, infield clay, "
                          "packing clay and the warning track, the grass edges and chalk lines "
                          "that run at 45 degrees across a diamond laid along the grid, the "
                          "marking anchors and painted cells that draw the home plate area, base "
                          "cutouts, coach's boxes, on-deck circles, the infield arc and "
                          "softball's circle, the pitcher's mound, home plate, the bases and the "
                          "rubber; the dugout's bench, rail, canopy, helmet and bat racks and "
                          "water cooler; backstop and batting cage nets; the outfield wall with "
                          "its distance markers and the foul pole; the line score scoreboard, "
                          "the count board and a pitching machine."),
    "tabvenuesfootball": ("venues-football", "Sports & Venues - Football & Soccer",
                          "American football and soccer at full size, one block a metre: field "
                          "turf in two mowing tones, white paint and the surround, the end zone "
                          "in any team colour, and the marking anchors and painted cells that "
                          "draw every yard line, hash mark, number, arrow and pitch line where it "
                          "really falls; the end zone lettering; the football goal post, the "
                          "soccer goal and a small-sided goal; end zone pylons, team benches, a "
                          "sideline heater and fan, the down box and chain set, corner flags, "
                          "the substitutes' shelter and the fourth official's board; and the "
                          "football and soccer scoreboards."),
    "tabvenuesbowling": ("venues-bowling", "Sports & Venues - Bowling",
                         "A ten-pin bowling centre, one block a metre: lanes and approaches in "
                         "maple or synthetic laid end to end to any length, a lane two blocks "
                         "wide, that mark themselves (the foul line, the dots, the targeting "
                         "arrows, the range finders, the pin deck and the pit) and raise bumpers "
                         "on a sneak-click; the ten pins, knocked down by a click; the "
                         "pinsetter and masking unit with four lit graphics; the ball return; "
                         "settees that join round curved corners and the scorer's console; the "
                         "overhead scoring monitors with a full ten-frame score for every "
                         "bowler; the house ball rack; the shoe counter, cubbies and shoe "
                         "spray."),
    "tabvenuescourts": ("venues-courts", "Sports & Venues - Courts, Track & Pool",
                        "Courts, a running track and a competition pool, one block a metre, "
                        "every line where it really falls (worked out per cell, at the true radii "
                        "on a track's bends): acrylic courts in sixteen colours for tennis, "
                        "pickleball (alone or over tennis in a second line colour), basketball "
                        "full and half court, volleyball and sand volleyball, laid from an anchor "
                        "and painted cells; the tennis, pickleball and volleyball nets, the umpire "
                        "chair, players' benches, a chain-link fence with windscreen, a divider "
                        "curtain, a ball machine, the courtside scoreboard and a pole-mounted "
                        "hoop; a World Athletics 400 m track in polyurethane with its staggers, "
                        "relay zones, hurdle marks and lane numbers, the jumps and throws, "
                        "hurdles, starting blocks, the finish camera tower, a lap counter and "
                        "bell, the high jump and pole vault landing areas, the shot put toe "
                        "board, the discus and hammer cage and the steeplechase barrier; a 25 m "
                        "or 50 m pool round real water: tile, deck and a deck-level gutter, the "
                        "floor's lane lines, the end walls' targets and touch pads, lane ropes at "
                        "the water line, backstroke flags, numbered starting blocks, a lifeguard "
                        "chair, ladders, 1 m and 3 m springboards and a 5 m platform, a pace "
                        "clock and the scoreboard."),
    "tabvenuesgolf": ("venues-golf", "Sports & Venues - Golf",
                      "A golf course, a driving range and mini-golf, decor without ball "
                      "physics: turf in five cuts whose mowing stripes line up across blocks, the "
                      "cup and a flagstick in four colours, raked bunker sand, tee markers, "
                      "yardage markers, a tee sign with the hole, par and yards typed in, a ball "
                      "washer, a bench, the cart path and its curb; a hitting mat, the bay "
                      "divider, a ball dispenser, a bucket of balls and distance flags; mini-golf "
                      "carpet in sixteen colours, the cup, a border along any side of a block, a "
                      "ramp, a windmill, a loop and a scorecard stand."),
    "tabvenuesskate": ("venues-skate", "Sports & Venues - Skate Park",
                       "Skate park basics in smooth concrete: quarter pipes of 1 m and 2 m, a "
                       "bowl corner that turns two quarter pipes round an inside corner, a "
                       "kicker, a bank and a box top for a funbox, a grind rail and a ledge that "
                       "join into runs. The curves are drawn true; the collision is a staircase "
                       "under them that a player can walk up."),
    "tabvenuesconcourse": ("venues-concourse", "Sports & Venues - Concourse",
                           "An arena's concourse and premium spaces: concession counters "
                           "(straight, outside corner and back counter in four finishes), the lit "
                           "concession sign over a stand, the digital menu board, the hot dog "
                           "roller grill, popcorn machine, pretzel warmer, nacho station and "
                           "soft-serve machine, the portable beer kiosk, the stadium turnstile and "
                           "ticket scanner with the Venue Ticket, the suite bar counter and drink "
                           "rail, and the team store's jersey rack, hat wall, apparel table and "
                           "jersey mannequin in any team's colours."),
    "tabtrafficpoles": ("traffic-poles", "Traffic Poles & Arms",
                        "Traffic poles and every pole part: painted, concrete, pedestal, "
                        "impact and decorative street light poles, their bases, connectors, "
                        "mounts and finials, and the mast arm curves, angled mast arms, truss "
                        "and NYC signal arms and luminaire arms."),
    "tabtrafficaccessories": ("traffic-accessories", "Traffic Accessories",
                              "Signal hardware: control boxes, backplates, covers and mount "
                              "kits, span wire and bridge cables, cameras, message and speed "
                              "signs, beacons and street name signs."),
    "tabworkzone": ("work-zone", "Work Zone & Roadside Safety",
                    "Work zone channelizing devices, barricades and arrow boards, and "
                    "roadside safety: guardrails with their ends and transitions, box "
                    "beam, cable barrier and crash cushions, with the Guardrail Tool."),
    "tabtrafficsignals": ("traffic-signals", "Traffic Signals",
                          "Signal heads, crosswalk signals and the controllers that drive them."),
    "tabutilities": ("utilities", "Utilities",
                     "The services a city runs to its buildings: electric meters single and in "
                     "banks, the meter socket, service disconnect, main breaker panel and "
                     "switchboard, gas meters single and in banks, the water meter setter and "
                     "utility room labels; and the water system: the water tower built to size "
                     "(legs, riser, bracing, the pedestal column, tanks with their balcony and "
                     "name band, the caged ladder), ground storage tanks, the pump station's "
                     "pipes, valves, pumps and panel, air release and backflow enclosures, and "
                     "the treatment skid; and sewer and stormwater: the lift station's access "
                     "hatches, control panel and standby generator, the curb inlet, the outfall's "
                     "headwall, flap gate, wingwalls and riprap, the detention pond's outlet riser "
                     "and emergency spillway, and precast manhole sections whole and cut away; "
                     "the gas yard: a regulator station's skid, gas pipe, ball valves, pressure "
                     "regulator, turbine meter, line heater, vent stack and odorant tank, and its "
                     "warning signs; and telecom: the fibre distribution cabinet, a cell site's "
                     "cabinets, ice bridge and GPS antenna, a monopole built to height with its "
                     "antenna arrays (standard, large and a macro site's extra large), and a "
                     "small cell's canister antenna and radio for the street "
                     "poles."),
    "tabtreesplants": ("trees-and-plants", "Trees & Plants",
                       "Street trees built block by block from thin, leaning logs and leaves, "
                       "the Tree Planting Tool, and plantings."),
    "tabnone": ("unlisted", "Unlisted",
                "Blocks that appear in no creative tab: retired ones kept so old worlds still "
                "load, and the hidden pieces other blocks place for themselves."),
}

PAGE_ORDER = ["tabbuildingmaterials", "tabcommercialoffice", "tabconstructionsite", "tabfurniture", "tabgaming",
              "tabemergencyservices", "tabescalators", "tabexitsemergency", "tabfireprotection",
              "tabhealthcareclinical", "tabhealthcarepatientcare",
              "tabhvac", "tabinteriorfinishes", "tablifesafety", "tablighting", "tabmarketstore",
              "tabmaterials",
              "tabnovelties", "tabparks", "tabpowergrid", "tabresidential", "tabroadmarkings", "tabroadsigns", "tabsignage", "tabstairsrailings", "tabstreetscape", "tabstructureframing",
              "tabtechnology", "tabtechcomputers", "tabtechnetworking", "tabtrafficaccessories", "tabtrafficpoles", "tabtrafficsignals", "tabtransit", "tabtransitconveyors",
              "tabtreesplants", "tabutilities", "tabvenuesseating", "tabvenuesarena",
              "tabvenuesconcourse", "tabvenuesballpark", "tabvenuesfootball", "tabvenuesbowling",
              "tabvenuescourts", "tabvenuesgolf", "tabvenuesskate", "tabworkzone",
              "tabnone"]


def page_tab(tab_id):
    """The page a tab's blocks belong on.

    A tab with no page of its own -- every module's hidden tab, and anything added later --
    lands on Unlisted rather than vanishing. It vanished once: the module split renamed the
    hidden tabs to ``tabroadshidden`` and ``tablightinghidden``, and 112 blocks silently left
    the catalogue with nothing but a one-line warning to say so.
    """
    return tab_id if tab_id in TABS else "tabnone"


def read_lang():
    """Display names, keyed by registry name."""
    names = {}
    for path in LANG_FILES:
        with io.open(path, encoding="utf-8") as handle:
            for line in handle:
                match = _LANG_RE.match(line.strip())
                if match:
                    names[match.group(1)] = match.group(2).strip()
    return names


def read_class_stats():
    """{class_name: (material, tool, harvest_level, hardness, resistance)} where declared."""
    stats = {}
    for dirpath, _dirs, filenames in (
            entry
            for _module, root in index_tool.source_roots()
            for entry in os.walk(root)):
        for filename in filenames:
            if not filename.endswith(".java"):
                continue
            with io.open(os.path.join(dirpath, filename), encoding="utf-8",
                         errors="replace") as handle:
                text = re.sub(r"\s+", " ", handle.read())
            for call in _SUPER_CALL_RE.finditer(text):
                args = _split_args(text, call.end() - 1)
                # A block whose registry name is a constructor argument passes it on first.
                found = _stats_of(args) or _stats_of(args[1:])
                if found:
                    stats[filename[:-5]] = found
                    break
    return stats


def _stats_of(args):
    """The stats in the arguments (material, sound, tool, harvest, hardness, resistance, ...).

    The tool at 2 and the harvest level at 3 are what identify a call as one that gives a
    block's stats rather than some other call; anything else is None.
    """
    if len(args) < 6 or not _TOOL_RE.match(args[2]) or _number(args[3]) is None:
        return None
    return {
        "tool": "" if args[2] == "null" else args[2].strip('"'),
        "harvest": _number(args[3]) or "",
        "hardness": _number(args[4]) or "",
        "resistance": _number(args[5]) or "",
    }


def read_factory_stats():
    """{registry_name: stats} for the blocks a tab makes from a factory and CsmBlockSettings.

    The settings are written on the registration itself, or are a constant of the tab or of
    another class, which may in turn be made from another constant:

        initTabBlock(new BlockFactory("foo", CsmBlockSettings.of(Material.ROCK, ...)));
        initTabBlock(new BlockFactory("foo", BRICK.light(1F, 0)));
        initTabBlock(new BlockFactory("foo", MasonrySettings.BRICK));
    """
    constants = {}
    for _module, root in index_tool.source_roots():
        for dirpath, _dirs, filenames in os.walk(root):
            for filename in filenames:
                if filename.endswith(".java"):
                    with io.open(os.path.join(dirpath, filename), encoding="utf-8",
                                 errors="replace") as handle:
                        text = handle.read()
                    if "CsmBlockSettings" in text:
                        for match in _SETTINGS_CONST_RE.finditer(re.sub(r"\s+", " ", text)):
                            constants[(filename[:-5], match.group(1))] = match.group(2)

    def resolve(expression, owner, depth=0):
        call = _SETTINGS_OF_RE.match(expression)
        if call:
            return _stats_of(_split_args(expression, call.end() - 1))
        name = _SETTINGS_NAME_RE.match(expression)
        if not name or depth > 8:
            return None
        holder = name.group(1) or owner
        value = constants.get((holder, name.group(2)))
        return resolve(value, holder, depth + 1) if value else None

    stats = {}
    for _module, path in index_tool.tab_files():
        with io.open(path, encoding="utf-8", errors="replace") as handle:
            text = re.sub(r"\s+", " ", handle.read())
        for call in _TAB_FACTORY_RE.finditer(text):
            args = _split_args(text, call.end() - 1)
            if len(args) < 2 or not args[0].startswith('"'):
                continue
            found = resolve(args[1], os.path.basename(path)[:-5])
            if found:
                registry = args[0].strip('"')
                for suffix in ("",) + index_tool.BLOCK_SET_SUFFIXES:
                    stats[registry + suffix] = found
    return stats


def resolve_stats(class_name, classes, stats):
    """Walk the extends chain until a class declares the stats, or give up."""
    seen = set()
    current = class_name
    while current and current not in seen:
        seen.add(current)
        if current in stats:
            return stats[current]
        current = (classes.get(current) or {}).get("extends")
    return None


def escape(text):
    """Keep a display name from breaking the table it sits in."""
    return text.replace("|", "\\|")


def render_page(tab_id, entries, names, classes, stats, factory_stats):
    slug, title, blurb = TABS[tab_id]
    lines = [
        "# {0}".format(title),
        "",
        blurb,
        "",
        '!!! info "{0} block{1} in this tab"'.format(len(entries),
                                                     "" if len(entries) == 1 else "s"),
        "",
        "    Every block below is registered in the mod and has a blockstate on disk. This page is",
        "    generated from the source, so it cannot fall behind what the mod actually ships.",
        "",
        # Wrapped so the site can style *these* tables -- sticky header, monospace id column,
        # nowrap -- without that styling leaking onto every other table in the guidebook. It did
        # leak once, and turned a prose table on the landing page into clipped monospace.
        '<div class="block-table" markdown>',
        "",
        "| Block | Registry ID | Hardness | Resistance | Tool | Harvest |",
        "|---|---|---|---|---|---|",
    ]

    for registry in entries:
        info = classes.get(registry, {})
        display = names.get(registry, registry)
        resolved = (factory_stats.get(registry)
                    or resolve_stats(info.get("class"), classes, stats) or {})
        lines.append("| {0} | `csm:{1}` | {2} | {3} | {4} | {5} |".format(
            escape(display),
            registry,
            resolved.get("hardness", ""),
            resolved.get("resistance", ""),
            resolved.get("tool", ""),
            resolved.get("harvest", ""),
        ))

    lines.append("")
    lines.append("</div>")
    lines.append("")
    return slug + ".md", "\n".join(lines), len(entries)


def render_index(counts, total):
    lines = [
        "# Block Reference",
        "",
        "Every block the City Super Mod registers, grouped by the creative tab it appears in.",
        "",
        '!!! tip "Looking for one particular block?"',
        "",
        "    Use the search box at the top. It matches display names *and* registry ids, so",
        "    `csm:tlitevertwiremount` finds the page it is listed on.",
        "",
        "| Tab | Blocks | What is in it |",
        "|---|---|---|",
    ]
    for tab_id in PAGE_ORDER:
        slug, title, blurb = TABS[tab_id]
        lines.append("| [{0}]({1}.md) | {2} | {3} |".format(title, slug, counts.get(tab_id, 0),
                                                            blurb))
    lines += [
        "| **Total** | **{0}** | |".format(total),
        "",
        "## How to read the table",
        "",
        "**Registry ID** is what the block is called in commands and configs -- `/give`,",
        "`/setblock`, and any mod that addresses blocks by name. It is rarely a tidy version of the",
        "display name, so take it from here rather than guessing at it.",
        "",
        "**Hardness** is how long the block takes to break; **resistance** is how well it stands up",
        "to explosions. **Tool** and **harvest** are what you need to be holding to get the block",
        "back rather than nothing.",
        "",
        "Blank stat columns mean the block does not declare them anywhere this can read, not that",
        "they are zero.",
        "",
    ]
    return "index.md", "\n".join(lines)


def check(pages):
    """Compare what would be generated against the tree. Returns the exit status.

    Line endings are ignored: a Windows checkout with ``core.autocrlf`` holds these pages as CRLF
    while this writes LF, and a byte comparison would fail on every such machine with nothing
    actually out of date.
    """
    stale = []
    for filename in sorted(pages):
        try:
            with io.open(os.path.join(OUT_DIR, filename), encoding="utf-8",
                         newline="") as handle:
                current = handle.read().replace("\r\n", "\n")
        except OSError:
            stale.append(filename + "  (missing)")
            continue
        if current != pages[filename]:
            stale.append(filename)
    if stale:
        print("docs/reference/ is out of date with the sources. Regenerate it with\n"
              "    python dev-env-utils/scripts/gen_wiki_reference.py\n"
              "and commit the result. Stale:\n  " + "\n  ".join(stale))
        return 1
    print("docs/reference/ is up to date ({0} pages)".format(len(pages)))
    return 0


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--check", action="store_true",
                        help="write nothing; exit 1 if docs/reference/ differs from what the "
                             "sources would generate")
    args = parser.parse_args(argv)

    index, tabs, classes = index_tool.build_index()
    names = read_lang()
    stats = read_class_stats()
    factory_stats = read_factory_stats()

    # Registry names carry the class they came from; fold that in so a page can resolve stats.
    for registry, info in index.items():
        classes.setdefault(registry, {})
    merged = dict(classes)
    for registry, info in index.items():
        merged[registry] = {"class": info["class"], "extends": info.get("extends")}
    for class_name, info in classes.items():
        merged.setdefault(class_name, info)

    pages = {}
    counts = {}
    total = 0
    for tab_id in PAGE_ORDER:
        entries = sorted((r for r in index if page_tab(index[r]["tab"]) == tab_id),
                         key=lambda r: (names.get(r, r).lower(), r))
        filename, text, counts[tab_id] = render_page(tab_id, entries, names, merged, stats,
                                                     factory_stats)
        pages[filename] = text
        total += counts[tab_id]
    filename, text = render_index(counts, total)
    pages[filename] = text

    unknown = sorted({index[r]["tab"] for r in index} - set(TABS))
    named = sum(1 for r in index if r in names)
    statted = sum(1 for r in index
                  if r in factory_stats
                  or resolve_stats(index[r]["class"], classes, stats))

    print("Blocks              : {0}".format(total))
    print("With a display name : {0}  ({1} missing a lang entry)".format(named, total - named))
    print("With resolved stats : {0}  ({1} left blank)".format(statted, total - statted))
    if unknown:
        print("Tabs with no page of their own, listed under Unlisted: {0}"
              .format(", ".join(unknown)))

    if args.check:
        return check(pages)

    os.makedirs(OUT_DIR, exist_ok=True)
    for filename, text in pages.items():
        with io.open(os.path.join(OUT_DIR, filename), "w", encoding="utf-8",
                     newline="\n") as handle:
            handle.write(text)
    print("Wrote {0} pages to docs/reference/".format(len(pages)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
