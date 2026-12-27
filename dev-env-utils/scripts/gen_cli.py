"""
gen_cli.py -- the command lines the asset generators share: write the files, ``--check`` them
against the tree without writing (exit code 1 on drift), or print ``--fragments``.

Not run on its own. A generator picks the entry that suits how it makes its files:

  * ``folders_main``: ``write_all(folder, ...)`` writes each kind of file into its own folder;
  * ``tree_main``: ``generate(assets)`` writes into an ``assets/csm`` folder;
  * ``outputs_main``: ``outputs()`` returns ``{path: bytes}`` and writes nothing.
"""
import argparse
import io
import os
import shutil
import sys
import tempfile

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import csm_layout as layout  # noqa: E402
import gen_common  # noqa: E402
import model_depth  # noqa: E402

REPO = layout.REPO_ROOT


# ------------------------------------------------------------------------------------------
# Comparing
# ------------------------------------------------------------------------------------------
def _pixels(png):
    img = Image.open(io.BytesIO(png)).convert("RGBA")
    return img.size, img.tobytes()


def same_content(path, have, want):
    """Whether the bytes of a file match the generated ones: pixels for a PNG, and otherwise text
    with its line endings ignored, since Git may check a file out with CRLF."""
    if have == want:
        return True
    if path.endswith(".png"):
        return _pixels(have) == _pixels(want)
    return have.replace(b"\r\n", b"\n") == want.replace(b"\r\n", b"\n")


def same_file(generated, in_tree):
    """``same_content`` of two files; a file missing from the tree differs."""
    if not os.path.exists(in_tree):
        return False
    with open(in_tree, "rb") as have, open(generated, "rb") as want:
        return same_content(in_tree, have.read(), want.read())


# ------------------------------------------------------------------------------------------
# Command lines
# ------------------------------------------------------------------------------------------
def arguments(description, has_fragments=True):
    ap = argparse.ArgumentParser(description=description,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true",
                    help="write nothing; exit 1 if the tree differs from what would be generated")
    if has_fragments:
        ap.add_argument("--fragments", action="store_true",
                        help="print the lang and tab-registration lines to paste and exit")
    args = ap.parse_args()
    if has_fragments and args.fragments:
        # the names are in four languages, which a Windows console's own encoding cannot all print
        sys.stdout.reconfigure(encoding="utf-8")
    return args


def _report(what, stale, count):
    """Prints the result of a check and returns its exit code."""
    if stale:
        print("DRIFT: %d %s file(s) differ from the generator:\n  %s"
              % (len(stale), what, "\n  ".join(stale)))
        return 1
    print("%d generated %s files are up to date" % (count, what))
    return 0


def folders_main(description, what, roots, write_all, fragments):
    """
    :param what:      what the files are, for the messages
    :param roots:     {kind: folder}, in the order ``write_all`` takes the folders
    :param write_all: writes every file into the folders given and returns (kind, filename) pairs
    :param fragments: returns the text ``--fragments`` prints
    """
    args = arguments(description)
    if args.fragments:
        print(fragments())
        return 0
    if args.check:
        return check_folders(what, roots, write_all)
    print("Wrote %d %s files" % (len(write_all(*roots.values())), what))
    return 0


def check_folders(what, roots, write_all, home=None):
    """The check of ``folders_main``. ``home(kind, filename)`` gives where a file lives, for a
    generator whose files are not all in ``roots``."""
    home = home or (lambda kind, filename: os.path.join(roots[kind], filename))
    tmp = tempfile.mkdtemp(prefix="csm_gen_")
    try:
        folders = {kind: os.path.join(tmp, kind) for kind in roots}
        for path in folders.values():
            os.makedirs(path)
        written = write_all(*folders.values())
        stale = [os.path.relpath(home(kind, filename), REPO) for kind, filename in written
                 if not same_file(os.path.join(folders[kind], filename), home(kind, filename))]
        return _report(what, stale, len(written))
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def write_folders(parts):
    """Writes each kind of file into its folder, then lets model_depth separate and prune the
    models. Returns the (kind, filename) pairs written.

    :param parts: (kind, folder to write to, folder in the tree it stands for, {name: content})
                  for each kind. An image is written as <name>.png, a string to <name> itself and
                  anything else as <name>.json
    """
    written = []
    for kind, folder, _home, contents in parts:
        os.makedirs(folder, exist_ok=True)
        for name, content in sorted(contents.items()):
            if isinstance(content, Image.Image):
                name += ".png"
                content.save(os.path.join(folder, name))
            elif isinstance(content, str):
                with open(os.path.join(folder, name), "w", encoding="utf-8", newline="\n") as fh:
                    fh.write(content)
            else:
                name += ".json"
                gen_common.write_json(os.path.join(folder, name), content)
            written.append((kind, name))
    model_depth.separate_dirs([(folder, home) for _kind, folder, home, _contents in parts],
                              written, gen_common.write_json)
    return written


def tree_main(description, what, assets, generate, fragments=None, problems=None):
    """
    :param what:      what the files are, for the messages
    :param assets:    the assets/csm folder the files live in
    :param generate:  writes every file under the folder given and returns their paths in it
    :param fragments: returns the text ``--fragments`` prints
    :param problems:  returns the mistakes in the catalogue itself, checked before anything else
    """
    args = arguments(description, fragments is not None)
    bad = problems() if problems else []
    if bad:
        print("\n".join(bad))
        return 1
    if fragments and args.fragments:
        print(fragments())
        return 0
    if args.check:
        return check_tree(what, assets, generate)
    print("wrote %d files under %s" % (len(generate(assets)), assets))
    return 0


def check_tree(what, assets, generate):
    """The check of ``tree_main``."""
    tmp = tempfile.mkdtemp(prefix="csm_gen_")
    try:
        # lang files hold other lines too: start the copy from the tree's own
        lang = os.path.join(assets, "lang")
        if os.path.isdir(lang):
            shutil.copytree(lang, os.path.join(tmp, "lang"))
        written = generate(tmp)
        stale = [rel for rel in written
                 if not same_file(os.path.join(tmp, rel), os.path.join(assets, rel))]
        return _report(what, stale, len(written))
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def outputs_main(description, what, outputs, fragments=None):
    """
    :param what:      what the files are, for the messages
    :param outputs:   returns every file as {path: bytes}
    :param fragments: prints the ``--fragments`` text itself
    """
    args = arguments(description, fragments is not None)
    if fragments and args.fragments:
        fragments()
        return 0
    return write_or_check(what, outputs(), args.check)


def write_or_check(what, outputs, check):
    """Writes the files of ``outputs`` ({path: bytes}), or compares them with the tree."""
    if not check:
        for path, data in outputs.items():
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "wb") as fh:
                fh.write(data)
        print("wrote %d %s files" % (len(outputs), what))
        return 0
    stale = []
    for path, data in outputs.items():
        have = None
        if os.path.exists(path):
            with open(path, "rb") as fh:
                have = fh.read()
        if have is None or not same_content(path, have, data):
            stale.append(os.path.relpath(path, REPO))
    return _report(what, stale, len(outputs))
