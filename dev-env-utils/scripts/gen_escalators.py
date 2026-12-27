#!/usr/bin/env python3
"""Every asset the Building module's Escalators & Walkways tab ships, and its lang.

    py -3 dev-env-utils/scripts/gen_escalators.py
    py -3 dev-env-utils/scripts/gen_escalators.py --check
    py -3 dev-env-utils/scripts/gen_escalators.py --fragments   # tab lines

The run itself is one block, ``escalator_cell`` (BlockEscalatorCell, hidden tab), whose every
part is baked in Java (EscalatorCellModel) from its shape and look: its blockstate's model holds
only a particle texture. What is written here is what that model and the tab need:

* **Treads** (``tread_<finish>``, and ``tread_<finish>_moving`` with its ``.mcmeta``): grooved
  steps or pallets, grooves running along the run (texture v), a dark seam every 8 px across it
  (an escalator step is 8 px deep), and for ``safety`` yellow demarcation either side of each
  seam and along both edges. The moving sprite is eight frames, each the still one moved a pixel
  down v, one copy a belt speed (``_moving`` normal, ``_moving_slow``, ``_moving_fast``,
  ``_moving_express``: EscalatorOptions.Speed) whose ``.mcmeta`` holds each frame for as long as
  the belt takes to move a pixel. Frame i starts at tick floor(i / v) for v px a tick, over the
  fewest whole 8 px periods that end on a whole tick, so the loop is exact: normal (0.4 px a
  tick) is 2 and 3 ticks in turn over 20 ticks, slow 25 ticks, fast 13 periods in 200, express
  9 periods in 100. The model maps v along the direction of travel.
* **The landing plate**, the **brushed steel** and **panelled** balustrades. Glass, the skirt
  (stainless) and the handrail colours are reused: the Stairs & Railings glass and stainless, and
  vanilla's concrete for black, red and blue.
* **The Escalator Module** (a crated truss section, a cube) and the **Escalator Planner** icon.

Blockstates and models: the cell's 16 states (facing x motion) all name the one particle-only
model; the module is a plain cube.
"""
import math
import os
import random
import sys
from fractions import Fraction

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_utilities_meters as um  # noqa: E402
import life_safety_gen_common as lc  # noqa: E402

GEN = "gen_escalators.py"
TAB = "CsmTabEscalators"
HIDDEN = "CsmTabBuildingHidden"
ASSETS = os.path.join(um.REPO, "modules", "building", "src", "main", "resources", "assets",
                      "csm")
C = um.Catalogue(GEN, "escalators", "escalators", assets=ASSETS)

ALUMINIUM = (176, 180, 184)
BLACK = (44, 44, 48)
YELLOW = (232, 190, 28)
STEEL = (188, 192, 196)
ENAMEL = (234, 232, 226)
FRAME = (120, 124, 130)
CRATE = (150, 118, 78)

FINISHES = ("aluminium", "safety", "black")
FRAMES = 8          # moving tread frames, a pixel each: the tread pattern repeats every 8 px

# EscalatorOptions.Speed: sprite suffix and belt speed in blocks a tick (exact fractions)
SPEEDS = (("", Fraction(1, 40)), ("_slow", Fraction(1, 50)), ("_fast", Fraction(13, 400)),
          ("_express", Fraction(9, 200)))


def frame_times(blocks_per_tick):
    """The moving sprite's frame list for a belt speed: (index, ticks) pairs."""
    v = blocks_per_tick * 16                      # px a tick, under 1 so no frame is skipped
    periods = 1
    while (FRAMES * periods / v).denominator != 1:
        periods += 1
    starts = [math.floor(i / v) for i in range(FRAMES * periods + 1)]
    return [(i % FRAMES, starts[i + 1] - starts[i]) for i in range(FRAMES * periods)]


def tread(finish):
    """The still tread: v (y in the image) runs along the run."""
    base = BLACK if finish == "black" else ALUMINIUM
    img = Image.new("RGBA", (16, 16))
    for t in range(16):
        for s in range(16):
            groove = s % 2 == 1
            c = lc.shade(base, 0.78 if groove else 1.0)
            if t % 8 == 0:
                c = lc.shade(base, 0.55)            # the seam between two steps
            elif t % 8 == 1:
                c = lc.shade(base, 1.12)            # the nosing
            if finish == "safety" and (t % 8 in (1, 7) or s in (0, 15)) and t % 8 != 0:
                c = lc.shade(YELLOW, 0.85 if groove else 1.0)
            img.putpixel((s, t), c + (255,))
    return img


def moving(finish):
    still = tread(finish)
    img = Image.new("RGBA", (16, 16 * FRAMES))
    for k in range(FRAMES):
        for t in range(16):
            for s in range(16):
                img.putpixel((s, k * 16 + t), still.getpixel((s, (t - k) % 16)))
    return img


for _f in FINISHES:
    C.textures["tread_" + _f] = (lambda f: (lambda: tread(f)))(_f)
    for _suffix, _speed in SPEEDS:
        _name = "tread_%s_moving%s" % (_f, _suffix)
        C.textures[_name] = (lambda f: (lambda: moving(f)))(_f)
        C.extra["textures/blocks/escalators/%s.png.mcmeta" % _name] = (
            '{\n  "animation": {\n    "frames": [\n' + ",\n".join(
                '      {"index": %d, "time": %d}' % ft for ft in frame_times(_speed))
            + '\n    ]\n  }\n}\n')


@C.texture("landing_plate")
def _landing():
    """A landing's floor plate: aluminium with a raised lozenge pattern, a frame round it."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = lc.shade(ALUMINIUM, 0.95)
            if (x + y) % 4 == 0 and (x // 2 + y // 2) % 2 == 0:
                c = lc.shade(ALUMINIUM, 1.15)
            if x in (0, 15) or y in (0, 15):
                c = lc.shade(ALUMINIUM, 0.7)
            img.putpixel((x, y), c + (255,))
    return img


@C.texture("balustrade_steel")
def _steel():
    """Brushed steel balustrade panels, streaked along the run."""
    rnd = random.Random(5101)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        k = rnd.uniform(0.93, 1.05)
        for x in range(16):
            n = rnd.uniform(-4, 4)
            c = lc.shade(STEEL, k)
            if x == 0:
                c = lc.shade(STEEL, 0.75)           # the joint between panels
            img.putpixel((x, y), lc.clamp((c[0] + n, c[1] + n, c[2] + n)) + (255,))
    return img


@C.texture("balustrade_panel")
def _panel():
    """Solid enamelled balustrade panels, a seam at each panel's end."""
    img = lc.fill(ENAMEL, 16, 2, 5102)
    for y in range(16):
        img.putpixel((0, y), lc.shade(ENAMEL, 0.72) + (255,))
        img.putpixel((1, y), lc.shade(ENAMEL, 0.9) + (255,))
    return img


@C.texture("module_side")
def _module_side():
    """The Escalator Module's crate: a timber frame round a steel truss section."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = lc.shade(FRAME, 0.9)
            if x in (0, 15) or y in (0, 15):
                c = lc.shade(CRATE, 1.0 if (x + y) % 3 else 0.85)
            elif abs(x - y) <= 0 or abs(x - (15 - y)) <= 0:
                c = lc.shade(STEEL, 1.05)           # the truss diagonals
            elif y in (1, 14):
                c = lc.shade(STEEL, 0.95)           # its chords
            img.putpixel((x, y), c + (255,))
    return img


@C.texture("escalator_planner")
def _planner_icon():
    """The planner: a tablet showing an escalator's side view."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    case = (52, 56, 62)
    screen = (210, 228, 236)
    for y in range(1, 15):
        for x in range(2, 14):
            img.putpixel((x, y), case + (255,))
    for y in range(2, 13):
        for x in range(3, 13):
            img.putpixel((x, y), screen + (255,))
    # the escalator: a stepped line climbing left to right, and a handrail over it
    steps = [(3, 11), (4, 11), (5, 10), (6, 10), (7, 9), (8, 8), (9, 7), (10, 6), (11, 6),
             (12, 6)]
    for x, y in steps:
        img.putpixel((x, y), (60, 64, 70, 255))
        if y + 1 <= 12:
            img.putpixel((x, y + 1), (120, 126, 134, 255))
    for x, y in steps:
        if y - 3 >= 2:
            img.putpixel((x, y - 3), (30, 30, 34, 255))
    img.putpixel((7, 13), (120, 200, 120, 255))
    return img


# --- the cell ---------------------------------------------------------------------------------
CELL = "escalator_cell"
_cell_variants = {}
for _facing, _ in um.FACINGS:
    for _motion in ("forward", "backward", "stopped", "static"):
        _cell_variants["facing=%s,motion=%s" % (_facing, _motion)] = {"model": C.M(CELL)}
C.add(CELL, "new BlockEscalatorCell()",
      ("Escalator / Moving Walkway", "Rolltreppe / Fahrsteig", "Escalera mecánica / pasillo rodante",
       "Rulltrappa / rullband"),
      {CELL: {"parent": "block/block",
              "textures": {"particle": "csm:blocks/stairsrailings/stainless"}}},
      {"variants": _cell_variants},
      item={"parent": "csm:block/escalators/escalator_module"}, tab=HIDDEN)

# --- the module -------------------------------------------------------------------------------
MODULE = "escalator_module"
C.add(MODULE, "new BlockEscalatorModule()",
      ("Escalator Module", "Rolltreppenmodul", "Módulo de escalera mecánica", "Rulltrappsmodul"),
      {MODULE: {"parent": "block/cube",
                "textures": {"up": C.T("tread_aluminium"), "down": C.T("module_side"),
                             "north": C.T("module_side"), "south": C.T("module_side"),
                             "east": C.T("module_side"), "west": C.T("module_side"),
                             "particle": C.T("module_side")}}},
      {"variants": {"normal": {"model": C.M(MODULE)}}},
      item={"parent": "csm:block/escalators/escalator_module"}, tab=TAB)

# --- the planner ------------------------------------------------------------------------------
C.add_item("escalator_planner", "new ItemEscalatorPlanner()",
           ("Escalator Planner", "Rolltreppenplaner", "Planificador de escaleras mecánicas",
            "Rulltrappsplanerare"), "escalator_planner", tab=TAB)

# --- lang -------------------------------------------------------------------------------------
LANG = {
    "itemGroup.tabescalators": (
        "CSM: Escalators & Walkways", "CSM: Rolltreppen & Fahrsteige",
        "CSM: Escaleras mecánicas y pasillos", "CSM: Rulltrappor & rullband"),
    "csm.escalator.planner.tooltip": (
        "Click the bottom landing, then the top landing. Sneak-click to start over.",
        "Unteren Absatz anklicken, dann den oberen. Schleichend klicken: neu beginnen.",
        "Haz clic en el rellano inferior y luego en el superior. Agáchate y haz clic para empezar de nuevo.",
        "Klicka på nedre avsatsen, sedan på den övre. Smygklicka för att börja om."),
    "csm.escalator.planner.first": (
        "First landing at %s: now click the other landing",
        "Erster Absatz bei %s: jetzt den anderen Absatz anklicken",
        "Primer rellano en %s: ahora haz clic en el otro rellano",
        "Första avsatsen vid %s: klicka nu på den andra avsatsen"),
    "csm.escalator.planner.cleared": (
        "Escalator plan cleared", "Rolltreppenplan verworfen", "Plan de escalera borrado",
        "Rulltrappsplanen rensad"),
    "csm.escalator.module.tooltip": (
        "A run takes one for each block of it (not in creative). Taking the run down returns them.",
        "Eine Anlage braucht eines pro Block (nicht im Kreativmodus). Beim Abbau gibt es sie zurück.",
        "Una instalación usa uno por bloque (no en creativo). Al desmontarla se devuelven.",
        "En anläggning tar en per block (inte i kreativt läge). Rivs den får du tillbaka dem."),
    "csm.escalator.built": (
        "Built: %1$s, %2$s blocks long, rising %3$s",
        "Gebaut: %1$s, %2$s Blöcke lang, %3$s hoch",
        "Construido: %1$s, %2$s bloques de largo, %3$s de altura",
        "Byggd: %1$s, %2$s block lång, %3$s hög"),
    "csm.escalator.ready": (
        "Ready: %1$s, %2$s blocks long, rising %3$s, %4$s blocks (Escalator Modules in survival)",
        "Bereit: %1$s, %2$s Blöcke lang, %3$s hoch, %4$s Blöcke (Rolltreppenmodule im Überlebensmodus)",
        "Listo: %1$s, %2$s bloques de largo, %3$s de altura, %4$s bloques (módulos en supervivencia)",
        "Klar: %1$s, %2$s block lång, %3$s hög, %4$s block (rulltrappsmoduler i överlevnadsläge)"),
    "csm.escalator.err.same": (
        "Pick two different landings", "Zwei verschiedene Absätze wählen",
        "Elige dos rellanos distintos", "Välj två olika avsatser"),
    "csm.escalator.err.inline": (
        "The landings must line up along X or Z (they are %s blocks out sideways)",
        "Die Absätze müssen entlang X oder Z fluchten (seitlich %s Blöcke versetzt)",
        "Los rellanos deben alinearse en X o Z (están desplazados %s bloques)",
        "Avsatserna måste ligga i linje längs X eller Z (de är %s block förskjutna i sidled)"),
    "csm.escalator.err.level": (
        "A flat moving walkway starts and ends at the same height (these are %s apart)",
        "Ein ebener Fahrsteig beginnt und endet auf gleicher Höhe (hier %s Unterschied)",
        "Un pasillo rodante plano empieza y acaba a la misma altura (hay %s de diferencia)",
        "Ett plant rullband börjar och slutar på samma höjd (skillnaden är %s)"),
    "csm.escalator.err.norise": (
        "An escalator or inclined walkway needs a rise: pick a landing on another floor",
        "Rolltreppe oder geneigter Fahrsteig brauchen Höhe: einen Absatz auf einer anderen Ebene wählen",
        "Una escalera o pasillo inclinado necesita desnivel: elige un rellano en otra planta",
        "En rulltrappa eller lutande rullband behöver höjd: välj en avsats på ett annat plan"),
    "csm.escalator.err.toohigh": (
        "Too high: at most %1$s blocks of rise (this is %2$s)",
        "Zu hoch: höchstens %1$s Blöcke Höhe (hier %2$s)",
        "Demasiado alto: como máximo %1$s bloques de desnivel (este tiene %2$s)",
        "För högt: högst %1$s block höjd (denna har %2$s)"),
    "csm.escalator.err.short": (
        "Too short: rising %1$s, the landings must be %2$s to %3$s blocks apart (these are %4$s)",
        "Zu kurz: bei %1$s Höhe müssen die Absätze %2$s bis %3$s Blöcke auseinander liegen (hier %4$s)",
        "Demasiado corto: con %1$s de desnivel, los rellanos deben distar de %2$s a %3$s bloques (distan %4$s)",
        "För kort: med %1$s höjd måste avsatserna ligga %2$s till %3$s block isär (de ligger %4$s)"),
    "csm.escalator.err.long": (
        "Too long: rising %1$s, the landings must be %2$s to %3$s blocks apart (these are %4$s)",
        "Zu lang: bei %1$s Höhe müssen die Absätze %2$s bis %3$s Blöcke auseinander liegen (hier %4$s)",
        "Demasiado largo: con %1$s de desnivel, los rellanos deben distar de %2$s a %3$s bloques (distan %4$s)",
        "För långt: med %1$s höjd måste avsatserna ligga %2$s till %3$s block isär (de ligger %4$s)"),
    "csm.escalator.err.landing": (
        "The landing at %s must be a plain solid floor block",
        "Der Absatz bei %s muss ein einfacher fester Bodenblock sein",
        "El rellano en %s debe ser un bloque de suelo sólido normal",
        "Avsatsen vid %s måste vara ett vanligt fast golvblock"),
    "csm.escalator.err.blocked": (
        "Something is in the way at %s", "Bei %s ist etwas im Weg",
        "Hay algo en medio en %s", "Något är i vägen vid %s"),
    "csm.escalator.err.headroom": (
        "Not enough headroom at %s: riders need two clear blocks above the run",
        "Zu wenig Kopffreiheit bei %s: Fahrgäste brauchen zwei freie Blöcke darüber",
        "Falta altura libre en %s: los usuarios necesitan dos bloques libres encima",
        "För lite fri höjd vid %s: åkande behöver två fria block ovanför"),
    "csm.escalator.err.unloaded": (
        "Part of the run at %s is not loaded: stand nearer the middle of the run and open this again",
        "Ein Teil der Anlage bei %s ist nicht geladen: näher an die Mitte der Anlage gehen und erneut öffnen",
        "Parte de la instalación en %s no está cargada: acércate al centro del tramo y abre esto de nuevo",
        "En del av anläggningen vid %s är inte laddad: gå närmare banans mitt och öppna igen"),
    "csm.escalator.err.protected": (
        "You may not build at %s", "Bei %s darfst du nicht bauen", "No puedes construir en %s",
        "Du får inte bygga vid %s"),
    "csm.escalator.err.modules": (
        "This run takes %1$s Escalator Modules; you have %2$s",
        "Diese Anlage braucht %1$s Rolltreppenmodule; du hast %2$s",
        "Esta instalación necesita %1$s módulos de escalera; tienes %2$s",
        "Denna anläggning kräver %1$s rulltrappsmoduler; du har %2$s"),
    "csm.escalator.err.reach": (
        "Stand closer to the run to build",
        "Zum Bauen näher an die Anlage herangehen",
        "Acércate más al tramo para construir",
        "Gå närmare banan för att bygga"),
    "gui.csm.escalator.title": (
        "Escalator Planner", "Rolltreppenplaner", "Planificador de escaleras mecánicas",
        "Rulltrappsplanerare"),
    "gui.csm.escalator.landings": (
        "Landings %1$s and %2$s", "Absätze %1$s und %2$s", "Rellanos %1$s y %2$s",
        "Avsatser %1$s och %2$s"),
    "gui.csm.escalator.type": ("Type", "Art", "Tipo", "Typ"),
    "gui.csm.escalator.type.escalator": (
        "Escalator", "Rolltreppe", "Escalera mecánica", "Rulltrappa"),
    "gui.csm.escalator.type.walkway": (
        "Moving walkway", "Fahrsteig", "Pasillo rodante", "Rullband"),
    "gui.csm.escalator.type.ramp": (
        "Inclined walkway", "Geneigter Fahrsteig", "Rampa mecánica", "Lutande rullband"),
    "gui.csm.escalator.width": ("Width", "Breite", "Ancho", "Bredd"),
    "gui.csm.escalator.width.1": ("1 person", "1 Person", "1 persona", "1 person"),
    "gui.csm.escalator.width.2": ("2 people", "2 Personen", "2 personas", "2 personer"),
    "gui.csm.escalator.lane": ("2nd lane", "2. Spur", "2.º carril", "2:a filen"),
    "gui.csm.escalator.lane.right": ("Right", "Rechts", "Derecha", "Höger"),
    "gui.csm.escalator.lane.left": ("Left", "Links", "Izquierda", "Vänster"),
    "gui.csm.escalator.direction": ("Runs", "Fährt", "Sentido", "Går"),
    "gui.csm.escalator.direction.up": ("Up", "Aufwärts", "Subida", "Uppåt"),
    "gui.csm.escalator.direction.down": ("Down", "Abwärts", "Bajada", "Nedåt"),
    "gui.csm.escalator.direction.up_level": (
        "To 2nd landing", "Zum 2. Absatz", "Hacia el 2.º rellano", "Mot 2:a avsatsen"),
    "gui.csm.escalator.direction.down_level": (
        "To 1st landing", "Zum 1. Absatz", "Hacia el 1.er rellano", "Mot 1:a avsatsen"),
    "gui.csm.escalator.redstone": ("Redstone", "Redstone", "Redstone", "Rödsten"),
    "gui.csm.escalator.redstone.stop": (
        "Stops it", "Hält an", "La detiene", "Stoppar den"),
    "gui.csm.escalator.redstone.reverse": (
        "Reverses it", "Kehrt um", "La invierte", "Vänder den"),
    "gui.csm.escalator.balustrade": ("Balustrade", "Balustrade", "Balaustrada", "Balustrad"),
    "gui.csm.escalator.balustrade.glass": ("Glass", "Glas", "Vidrio", "Glas"),
    "gui.csm.escalator.balustrade.steel": (
        "Brushed steel", "Gebürsteter Stahl", "Acero cepillado", "Borstat stål"),
    "gui.csm.escalator.balustrade.panelled": (
        "Panelled", "Paneele", "Paneles", "Paneler"),
    "gui.csm.escalator.finish": ("Steps", "Stufen", "Peldaños", "Steg"),
    "gui.csm.escalator.finish.aluminium": (
        "Aluminium", "Aluminium", "Aluminio", "Aluminium"),
    "gui.csm.escalator.finish.safety": (
        "Yellow edges", "Gelbe Kanten", "Bordes amarillos", "Gula kanter"),
    "gui.csm.escalator.finish.black": ("Black", "Schwarz", "Negro", "Svart"),
    "gui.csm.escalator.trim": ("Handrail", "Handlauf", "Pasamanos", "Ledstång"),
    "gui.csm.escalator.trim.black": ("Black", "Schwarz", "Negro", "Svart"),
    "gui.csm.escalator.trim.red": ("Red", "Rot", "Rojo", "Röd"),
    "gui.csm.escalator.trim.blue": ("Blue", "Blau", "Azul", "Blå"),
    "gui.csm.escalator.slope": ("Slope", "Neigung", "Pendiente", "Lutning"),
    "gui.csm.escalator.slope.normal": (
        "1 in 2", "1 zu 2", "1 de cada 2", "1 på 2"),
    "gui.csm.escalator.slope.steep": (
        "1 in 1 (steep)", "1 zu 1 (steil)", "1 de cada 1 (empinada)", "1 på 1 (brant)"),
    "gui.csm.escalator.speed": ("Speed", "Tempo", "Velocidad", "Hastighet"),
    "gui.csm.escalator.speed.slow": (
        "Slow (0.4 m/s)", "Langsam (0,4 m/s)", "Lenta (0,4 m/s)", "Långsam (0,4 m/s)"),
    "gui.csm.escalator.speed.normal": (
        "Normal (0.5 m/s)", "Normal (0,5 m/s)", "Normal (0,5 m/s)", "Normal (0,5 m/s)"),
    "gui.csm.escalator.speed.fast": (
        "Fast (0.65 m/s)", "Schnell (0,65 m/s)", "Rápida (0,65 m/s)", "Snabb (0,65 m/s)"),
    "gui.csm.escalator.speed.express": (
        "Express (0.9 m/s)", "Express (0,9 m/s)", "Exprés (0,9 m/s)", "Express (0,9 m/s)"),
    "gui.csm.escalator.preview": ("Preview", "Vorschau", "Vista previa", "Förhandsvisa"),
    "gui.csm.escalator.build": ("Build", "Bauen", "Construir", "Bygg"),
}
for _key, _names in LANG.items():
    C.add_lang(_key, _names)


if __name__ == "__main__":
    sys.exit(C.main())
