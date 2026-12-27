#!/usr/bin/env python3
"""Synthesise the Sports & Venues module's sounds and write them as OGG Vorbis.

Every sound here is made from sine waves, noise and envelopes by this script, never recorded
from real equipment or taken from a sound library, so the module owns them outright. Each entry
in SOUNDS names a function returning mono samples in -1..1 at RATE, and the level (RMS, of 32767)
it is normalised to; the script writes
modules/venues/src/main/resources/assets/csm/sounds/<name>.ogg through ffmpeg and adds a
"<name>" entry to that module's sounds.json (creating it if need be). The event still needs its
constant in VenuesSounds; CsmSoundsTest fails the build until it has one.

    py dev-env-utils/scripts/gen_venues_sounds.py                    # write every sound
    py dev-env-utils/scripts/gen_venues_sounds.py venue_turnstile

There is no --check: Vorbis output is not byte-stable across encoder builds. Re-run a sound
after changing its function, listen to it, and commit the OGG with the change.
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import sound_common  # noqa: E402
from sound_common import RATE, mix_at, silence, t_of  # noqa: E402



def tone(freq, seconds, harmonics=((1.0, 1.0),), attack=0.004, release=0.02):
    """A clean electronic tone: a sine and the partials given, with short ramps so it does not
    click."""
    t = t_of(seconds)
    out = np.zeros_like(t)
    for ratio, level in harmonics:
        out += level * np.sin(2 * np.pi * freq * ratio * t)
    a = max(1, int(RATE * attack))
    r = max(1, int(RATE * release))
    out[:a] *= np.linspace(0, 1, a)
    out[-r:] *= np.linspace(1, 0, r)
    return out


def venue_scanner_accept():
    """A ticket scanner's accept: two short rising beeps, high and bright, the way a handheld or
    pedestal barcode scanner chirps a good read. 0.32 s."""
    beep = ((1.0, 1.0), (2.0, 0.18), (3.0, 0.06))
    return np.concatenate([tone(2093.0, 0.09, beep), silence(0.04), tone(2637.0, 0.13, beep),
                           silence(0.06)])


def venue_scanner_deny():
    """A ticket scanner's refusal: one low, rough buzz, a square-ish wave at 220 Hz with a
    slow wobble. 0.5 s."""
    t = t_of(0.45)
    f = 220.0
    sq = np.zeros_like(t)
    for k in (1, 3, 5, 7, 9):
        sq += np.sin(2 * np.pi * f * k * t) / k
    sq *= 0.85 + 0.15 * np.sin(2 * np.pi * 18 * t)
    r = int(RATE * 0.03)
    sq[:r] *= np.linspace(0, 1, r)
    sq[-r:] *= np.linspace(1, 0, r)
    return np.concatenate([sq, silence(0.05)])


def click(seconds, freq, decay, noise=0.6, seed=0):
    """A metallic click: a burst of filtered noise and a damped ring."""
    rng = np.random.default_rng(seed)
    t = t_of(seconds)
    n = rng.standard_normal(len(t))
    # a crude high-pass: the difference of neighbours brightens the noise
    n = np.concatenate([[0.0], np.diff(n)])
    ring = np.sin(2 * np.pi * freq * t) + 0.5 * np.sin(2 * np.pi * freq * 2.76 * t)
    out = (noise * n + ring) * np.exp(-t / decay)
    a = int(RATE * 0.0015)
    out[:a] *= np.linspace(0, 1, a)
    return out


def venue_turnstile():
    """A tripod turnstile indexing a third of a turn: the pawl clicking over three teeth of the
    ratchet as the arms are pushed, then the heavier clunk of the hub dropping into its detent.
    About 0.75 s."""
    total = np.zeros(int(RATE * 0.78))
    for i, at in enumerate((0.0, 0.11, 0.21)):
        mix_at(total, 0.55 * click(0.08, 3100.0 - 150 * i, 0.012, seed=i + 1), at)
    mix_at(total, click(0.4, 640.0, 0.06, noise=0.9, seed=9), 0.34)
    mix_at(total, 0.5 * click(0.3, 1280.0, 0.03, noise=0.3, seed=10), 0.345)
    return total


def lowpass(x, cutoff):
    """A one-pole low-pass, enough to darken noise into a rumble."""
    a = np.exp(-2 * np.pi * cutoff / RATE)
    out = np.zeros_like(x)
    acc = 0.0
    for i, v in enumerate(x):
        acc = (1 - a) * v + a * acc
        out[i] = acc
    return out


def bowling_roll():
    """A bowling ball rolling 60 ft down a wooden lane: a low rumble that swells as it gathers
    speed and thins out as it goes away, with the slow knock of the ball turning over the boards.
    1.8 s, so the crash the pins make follows it."""
    rng = np.random.default_rng(41)
    t = t_of(1.8)
    n = lowpass(lowpass(rng.standard_normal(len(t)), 180.0), 260.0)
    hum = 0.5 * np.sin(2 * np.pi * (52 + 10 * t) * t) + 0.3 * np.sin(2 * np.pi * 97 * t)
    knock = 0.35 * (np.sin(2 * np.pi * 7.5 * t) > 0.92) * np.sin(2 * np.pi * 140 * t)
    env = np.minimum(1, t / 0.25) * np.exp(-np.maximum(0, t - 0.9) / 0.5)
    out = (n * 6 + hum + knock) * env
    r = int(RATE * 0.05)
    out[-r:] *= np.linspace(1, 0, r)
    return out


def bowling_strike():
    """The pins going down: the ball's hard hit on the head pin, then a scatter of wooden
    clacks as pins strike each other and the kickbacks, over a short rumble into the pit.
    About 1.4 s."""
    rng = np.random.default_rng(42)
    total = np.zeros(int(RATE * 1.45))
    mix_at(total, 1.4 * click(0.25, 900.0, 0.05, noise=1.2, seed=50), 0.0)
    for i in range(26):
        at = 0.02 + rng.exponential(0.16)
        if at > 1.1:
            continue
        f = rng.uniform(700.0, 1900.0)
        lvl = rng.uniform(0.3, 0.9) * np.exp(-at / 0.6)
        mix_at(total, lvl * click(0.12, f, rng.uniform(0.012, 0.03), noise=0.8,
                                  seed=60 + i), at)
    t = t_of(1.45)
    rum = lowpass(rng.standard_normal(len(t)), 220.0) * 5 * np.exp(-t / 0.45)
    total += rum
    r = int(RATE * 0.05)
    total[-r:] *= np.linspace(1, 0, r)
    return total


def track_lap_bell():
    """The bell lap: a hand bell rung hard and fast, a dozen strokes. Each stroke is a struck bell's
    inharmonic partials (the hum, the prime, the tierce and the higher ones), decaying at their
    own rates. About 2.6 s."""
    partials = ((0.5, 0.35, 1.6), (1.0, 1.0, 1.1), (1.183, 0.55, 0.8), (1.506, 0.45, 0.6),
                (2.0, 0.38, 0.5), (2.514, 0.25, 0.35), (3.011, 0.18, 0.25))
    base = 1180.0
    total = np.zeros(int(RATE * 2.6))
    t = t_of(1.4)
    rng = np.random.default_rng(7)
    for k in range(12):
        stroke = np.zeros_like(t)
        f0 = base * (1.0 + rng.uniform(-0.004, 0.004))
        for ratio, level, decay in partials:
            stroke += level * np.sin(2 * np.pi * f0 * ratio * t + rng.uniform(0, 6.28))                 * np.exp(-t / decay)
        a = int(RATE * 0.002)
        stroke[:a] *= np.linspace(0, 1, a)
        mix_at(total, stroke * rng.uniform(0.8, 1.0), 0.05 + k * 0.155)
    r = int(RATE * 0.3)
    total[-r:] *= np.linspace(1, 0, r)
    return total


SOUNDS = {
    'venue_scanner_accept': (venue_scanner_accept, 4600),
    'venue_scanner_deny': (venue_scanner_deny, 4200),
    'venue_turnstile': (venue_turnstile, 5000),
    'bowling_roll': (bowling_roll, 4200),
    'bowling_strike': (bowling_strike, 5600),
    'track_lap_bell': (track_lap_bell, 5200),
}


if __name__ == '__main__':
    sound_common.main(sys.argv[1:], 'venues', SOUNDS)
