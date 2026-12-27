#!/usr/bin/env python3
"""Run every asset generator's ``--check`` that works offline, and fail if one of them fails.

    python dev-env-utils/scripts/run_generator_checks.py                 # all of them
    python dev-env-utils/scripts/run_generator_checks.py gen_doors gen_cmu
    python dev-env-utils/scripts/run_generator_checks.py --list          # what runs, and what cannot

A generator whose table has fallen behind the committed files deletes the newer edits the next
time someone runs it; a ``--check`` nobody runs does not prevent that. Needs Pillow, numpy and
fontTools.
Several generators draw text in Windows fonts, so run it on Windows. It keeps the machine busy:
use ``--jobs`` to hold it back.
"""

import argparse
import concurrent.futures
import glob
import os
import re
import subprocess
import sys
import time

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
REPO_ROOT = os.path.dirname(os.path.dirname(SCRIPT_DIR))
TIMEOUT_SECONDS = 900
# a shared command line (gen_cli, sound_common) has --check without the script saying so
HAS_CHECK = re.compile(
    r"""\.py --check\b|["']--check["']|\bgen_cli\.\w+_main\b|\bsound_common\.main\b""")

FONTS = "downloads its fonts"
DRAWINGS = "downloads the official sign drawings"
SKIPPED = {
    "gen_ads": FONTS,
    "gen_address_plaques": FONTS,
    "gen_technology_school": FONTS,
    "gen_bike_route_shield": DRAWINGS,
    "gen_gap_signs": DRAWINGS,
    "gen_guide_sign_symbols": DRAWINGS,
    "gen_mica_open_highway": DRAWINGS,
    "gen_official_faces": DRAWINGS,
    "gen_push_button_plates": DRAWINGS,
    "gen_road_markers": DRAWINGS,
    "gen_road_paint": DRAWINGS,
    "gen_road_reflectors": DRAWINGS,
    "gen_route_markers": DRAWINGS,
}


def generators():
    """Return ``(names with a check, names without one)``; a shared library is in neither."""
    checked, unchecked = [], []
    for path in sorted(glob.glob(os.path.join(SCRIPT_DIR, "gen_*.py"))):
        with open(path, encoding="utf-8") as handle:
            text = handle.read()
        if "__main__" in text:
            name = os.path.basename(path)[:-len(".py")]
            (checked if HAS_CHECK.search(text) else unchecked).append(name)
    return checked, unchecked


def run(name):
    """Run one check; return ``(name, passed, seconds, output)``."""
    started = time.time()
    try:
        done = subprocess.run(
            [sys.executable, os.path.join(SCRIPT_DIR, name + ".py"), "--check"],
            cwd=REPO_ROOT, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, timeout=TIMEOUT_SECONDS,
            env=dict(os.environ, PYTHONIOENCODING="utf-8"))
        passed, output = done.returncode == 0, done.stdout
    except subprocess.TimeoutExpired as expired:
        passed = False
        output = (expired.stdout or b"") + b"\ntimed out"
    return name, passed, time.time() - started, output.decode("utf-8", "replace")


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("names", nargs="*", metavar="NAME", help="only these generators")
    parser.add_argument("--jobs", type=int, default=os.cpu_count() or 1)
    parser.add_argument("--list", action="store_true", help="list the generators and run nothing")
    args = parser.parse_args()
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")

    checked, unchecked = generators()
    names = [name[:-len(".py")] if name.endswith(".py") else name for name in args.names]
    unknown = [name for name in names if name not in checked]
    if unknown:
        parser.error("no generator with a --check: " + ", ".join(unknown))
    selected = names or [name for name in checked if name not in SKIPPED]

    if args.list or not names:
        print("not run:")
        for name, reason in sorted(SKIPPED.items()):
            print("  {0}: {1}".format(name, reason))
        for name in unchecked:
            print("  {0}: has no --check".format(name))
    if args.list:
        print("run:\n  " + "\n  ".join(selected))
        return 0

    failed = []
    with concurrent.futures.ThreadPoolExecutor(max(1, args.jobs)) as pool:
        for name, passed, seconds, output in pool.map(run, selected):
            print("{0} {1} ({2:.0f} s)".format("ok  " if passed else "FAIL", name, seconds),
                  flush=True)
            if not passed:
                failed.append(name)
                print("    " + "\n    ".join(output.strip().splitlines()[-40:]))
    print("\n{0} of {1} checks failed{2}".format(
        len(failed), len(selected), ": " + ", ".join(failed) if failed else ""))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
