# Power Grid

Utility poles, cross-arms and the hardware that hangs off them — plus a Forge Energy layer for the
blocks that actually carry power. It is the **Power Grid** tab of the **CSM: Utilities** module;
meters, water, sewer, gas and telecom are in its [Utilities](utilities.md) tab.

## Two halves

Most of the Power Grid tab is **structural**: poles, mounts and cross-arms that make a street look
like a street. A small part of it is **functional**, bridging to Forge Energy so other mods and
CSM's own equipment can draw from it.

## Building a pole

The pole system is modular and stacks:

| Segment | What it is |
|---|---|
| **Pole bottom** | The base section |
| **Pole middle** | Stackable middle sections — as many as you need |
| **Pole top** | The top, which cross-arms attach to |

All of them rotate in six directions, so poles can lean or run horizontally where you need them to.

## Cross-arms

Cross-arms attach to pole tops and carry insulators and wires. Four families, so a build can mix the
eras you would actually see on one street:

| Series | Style |
|---|---|
| **Old Brooks** | Traditional wooden arm |
| **New Brooks** | Updated arm design |
| **PCA** | Post-cap arms |
| **MLUVMB** | Multi-level utility mounts |

## Forge Energy

The functional blocks speak **Forge Energy** (FE), the standard energy capability most tech mods
use, so other mods' generators, cables and machines work with them. Two blocks in the tab carry
it:

| Block | What it does |
|---|---|
| **IE/IF Producer** | An endless power source. While it has a **redstone** signal, it pushes up to 10,000 FE into every FE block touching one of its faces. **Sneak + right-click** to change how often: every 1, 10, 20 ... up to 200 ticks, then back to 1. Chat says the new rate. A machine that pulls gets the same, and nothing without the signal |
| **IE/IF to Redstone Converter** | Takes FE from whatever touches it, uses 6 FE every 2 seconds, and gives off a full **redstone** signal while it has the power to. When the power stops, so does the signal |

**Wiring them.** Energy moves only between blocks that **touch**: the poles, arms and insulators are
structural and carry nothing. Put a producer, or another mod's generator or cable, against the
block that needs power. To run redstone things (lights, signals, a controller cabinet) from another
mod's power, end the cable at a converter and run redstone from the converter.

CSM's [HVAC heaters and coolers](hvac.md) take Forge Energy directly: put a producer or a cable
against the unit.

## What is in the tab

Poles, arms, insulators, wire mounts and the safety equipment that goes with them, listed in the
[Power Grid reference](../reference/power-grid.md).

!!! note "Overhead signal wiring is a different system"

    The messenger cable that carries traffic signals across an intersection is **not** part of the
    power grid. See [Span Wire](span-wire.md) — it is its own system, and the cable there is purely
    visual.
