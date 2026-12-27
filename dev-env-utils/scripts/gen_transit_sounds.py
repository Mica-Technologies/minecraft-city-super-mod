"""Synthesise the Transit module's sounds and write them as OGG Vorbis: the help point's connect
chime, the ticket validator's accept and refuse tones (which the boarding pass scanner uses too)
the self check-in kiosk printing a boarding pass, the split-flap board, and the baggage
conveyor's warning buzzer.

Made here from decaying sines and envelopes, never recorded or taken from a sound library, with
the helpers of gen_furniture_sounds.py (the door chime's struck bar, the card terminal's piezo)
and the writer of gen_life_safety_sounds.py. Each entry in SOUNDS names a function returning mono
samples in -1..1 at RATE and the level (RMS, of 32767) it is normalised to; the script writes
modules/transit/src/main/resources/assets/csm/sounds/<name>.ogg through ffmpeg and adds a
"<name>" entry to that module's sounds.json if it has none. The event still needs its constant in
TransitSounds; CsmSoundsTest fails the build until it has one.

    python dev-env-utils/scripts/gen_transit_sounds.py            # write every sound
    python dev-env-utils/scripts/gen_transit_sounds.py help_point_chime

There is no --check: Vorbis output is not byte-stable across encoder builds. Re-run a sound after
changing its function, listen to it, and commit the OGG with the change.
"""

import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import csm_layout as layout  # noqa: E402
import gen_furniture_sounds as fs  # noqa: E402
import gen_life_safety_sounds as ls  # noqa: E402

ls.ASSETS = os.path.join(ls.REPO, 'modules', 'transit', 'src', 'main', 'resources', 'assets',
                         'csm')
RATE = ls.RATE


def help_point_chime():
    """A help point connecting a call: three struck bars rising a major triad, the last ringing
    on -- the sound of a line opening rather than an alarm."""
    return fs.place(2.2, [(0.0, fs.chime_bar(1.2, 587.3, 91), 0.9),
                          (0.18, fs.chime_bar(1.2, 740.0, 92), 0.9),
                          (0.36, fs.chime_bar(1.8, 880.0, 93), 1.0)])


def validator_accept():
    """A validator taking a fare: one bright, short piezo beep."""
    return fs.place(0.25, [(0.0, fs.piezo(0.16, 2640), 1.0)])


def validator_deny():
    """A validator refusing: two low, buzzy beeps."""
    b = fs.tone(0.14, 520, ((1, 1.0), (3, 0.45), (5, 0.25), (7, 0.12)))
    b *= fs.env_ad(len(b), 0.004, 0.02)
    return fs.place(0.42, [(0.0, b, 1.0), (0.22, b, 1.0)])


def kiosk_print():
    """A kiosk printing a boarding pass: a thermal printer's stepper chattering as the pass feeds
    out, then the cutter's snap."""
    total = 1.1
    t = fs.t_of(0.8)
    step = np.sign(np.sin(2 * np.pi * 180 * t)) * 0.5 + np.sin(2 * np.pi * 360 * t) * 0.3
    step *= 0.75 + 0.25 * np.sin(2 * np.pi * 30 * t)
    feed = fs.band(fs.noise(0.8, 211), 1500, 6000)
    feed /= max(1e-9, np.max(np.abs(feed)))
    run = (0.5 * step + 0.35 * feed) * fs.env_ad(len(t), 0.03, 0.06)
    cut = fs.knock(0.12, [(1700, 1.0), (3400, 0.4)], 70, 212, click=0.8)
    return fs.place(total, [(0.0, run, 1.0), (0.86, cut, 0.9)])


def split_flap():
    """A split-flap board turning: a rush of card flaps slapping over, dense at first and
    thinning to the last few stragglers, each a short dry tick with a little body under it."""
    total = 1.9
    rng = np.random.RandomState(436)
    hits = []
    t = 0.0
    while t < 1.7:
        # flaps a second: about 70 falling to 8
        rate = 70.0 * (1.0 - t / 1.75) ** 1.6 + 8.0
        t += rng.exponential(1.0 / rate)
        f = 1500 + rng.rand() * 1400
        tick = fs.knock(0.035, [(f, 1.0), (f * 2.3, 0.35)], 160, int(rng.randint(1, 9999)),
                        click=0.9)
        hits.append((t, tick, 0.35 + 0.65 * rng.rand()))
    return fs.place(total, [h for h in hits if h[0] < total - 0.06])


def conveyor_buzzer():
    """A baggage belt's start-up buzzer: a harsh, slightly rough square-ish tone near 400 Hz
    (odd harmonics, a little 50 Hz flutter), held for most of a second with a quick attack and
    release, so played once a second it reads as the pulsing klaxon of a belt about to move."""
    dur = 0.7
    t = fs.t_of(dur)
    flutter = 1.0 + 0.012 * np.sin(2 * np.pi * 50 * t)
    phase = 2 * np.pi * 410 * np.cumsum(flutter) / RATE
    wave = np.zeros_like(t)
    for k, a in ((1, 1.0), (3, 0.55), (5, 0.35), (7, 0.22), (9, 0.14), (11, 0.08)):
        wave += a * np.sin(k * phase)
    wave *= 0.85 + 0.15 * np.sign(np.sin(2 * np.pi * 25 * t))
    wave = np.clip(wave / max(1e-9, np.max(np.abs(wave))) * 1.4, -1.0, 1.0)
    wave *= fs.env_ad(len(t), 0.01, 0.06)
    return fs.place(0.8, [(0.0, wave, 1.0)])


SOUNDS = {
    'help_point_chime': (help_point_chime, 3200),
    'validator_accept': (validator_accept, 2600),
    'validator_deny': (validator_deny, 3000),
    'kiosk_print': (kiosk_print, 2400),
    'split_flap': (split_flap, 2000),
    'conveyor_buzzer': (conveyor_buzzer, 3000),
}


def main(argv):
    if '--check' in argv:
        sys.exit(layout.check_generated_sounds(list(SOUNDS)))
    names = argv or list(SOUNDS)
    for n in names:
        if n not in SOUNDS:
            sys.exit('no such sound: %s (have: %s)' % (n, ', '.join(SOUNDS)))
    path = os.path.join(ls.ASSETS, 'sounds.json')
    if not os.path.exists(path):
        with open(path, 'w', encoding='utf-8', newline='\n') as fh:
            json.dump({}, fh)
    for n in names:
        fn, rms = SOUNDS[n]
        ls.write_ogg(n, fn(), rms)
    ls.ensure_sounds_json(names)


if __name__ == '__main__':
    main(sys.argv[1:])
