"""
sound_common.py -- what the sound generators share: the clock, a few basic sources, the OGG
writer and the command line.

Not run on its own. A generator lists its sounds as {name: (function returning mono samples in
-1..1 at RATE, RMS level of 32767 to normalise to)} and calls ``main``.
"""
import json
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import csm_layout as layout  # noqa: E402

REPO = layout.REPO_ROOT
RATE = 44100


def t_of(seconds):
    return np.arange(int(RATE * seconds)) / RATE


def silence(seconds):
    return np.zeros(int(RATE * seconds))


def piezo(freq, seconds):
    """A piezo sounder: a square-ish wave (a sine with its odd harmonics), bright and harsh."""
    t = t_of(seconds)
    out = (np.sin(2 * np.pi * freq * t) + 0.33 * np.sin(2 * np.pi * 3 * freq * t)
           + 0.2 * np.sin(2 * np.pi * 5 * freq * t))
    ramp = int(RATE * 0.003)
    out[:ramp] *= np.linspace(0, 1, ramp)
    out[-ramp:] *= np.linspace(1, 0, ramp)
    return out


def mix_at(total, part, at):
    """Adds ``part`` into ``total`` from ``at`` seconds, cut at the end of ``total``."""
    i = int(RATE * at)
    seg = part[:max(0, len(total) - i)]
    total[i:i + len(seg)] += seg


def write_ogg(assets, name, samples, target_rms):
    """Normalises ``samples`` to ``target_rms`` and encodes them through ffmpeg."""
    samples = samples / max(1e-9, np.max(np.abs(samples)))
    rms = np.sqrt(np.mean(samples ** 2)) * 32767
    samples = np.clip(samples * (target_rms / max(1e-9, rms)), -1, 1)
    pcm = (samples * 32767).astype('<i2')
    out = os.path.join(assets, 'sounds', name + '.ogg')
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, name + '.wav')
        with wave.open(wav, 'wb') as fh:
            fh.setnchannels(1)
            fh.setsampwidth(2)
            fh.setframerate(RATE)
            fh.writeframes(pcm.tobytes())
        subprocess.check_call(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav,
                               '-c:a', 'libvorbis', '-q:a', '4', out])
    print('wrote %s  (%.2f s, rms %d)' % (os.path.relpath(out, REPO), len(pcm) / RATE,
                                        target_rms))


def ensure_sounds_json(assets, names, category='block'):
    """Adds an entry to the module's sounds.json for each name it does not have."""
    path = os.path.join(assets, 'sounds.json')
    data = {}
    if os.path.exists(path):
        with open(path, encoding='utf-8') as fh:
            data = json.load(fh)
    added = [n for n in names if n not in data]
    for n in added:
        data[n] = {'category': category, 'sounds': [{'name': 'csm:' + n, 'stream': False}]}
    if added:
        with open(path, 'w', encoding='utf-8', newline='\n') as fh:
            json.dump(data, fh, indent=2)
            fh.write('\n')
        print('added to sounds.json: ' + ', '.join(added))


def main(argv, module, sounds, category='block'):
    """Writes the sounds named in ``argv``, or all of them, into the module's tree; ``--check``
    only looks that each is there, since Vorbis output is not byte-stable."""
    if '--check' in argv:
        sys.exit(layout.check_generated_sounds(list(sounds)))
    names = argv or list(sounds)
    for n in names:
        if n not in sounds:
            sys.exit('no such sound: %s (have: %s)' % (n, ', '.join(sounds)))
    assets = os.path.join(REPO, 'modules', module, 'src', 'main', 'resources', 'assets', 'csm')
    for n in names:
        fn, rms = sounds[n]
        write_ogg(assets, n, fn(), rms)
    ensure_sounds_json(assets, names, category)
