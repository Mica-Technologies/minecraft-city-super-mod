"""
Tests of the command lines the asset generators share: a check must fail on every kind of drift.

    python dev-env-utils/scripts/test_gen_cli.py
"""
import contextlib
import io
import os
import sys
import tempfile
import unittest

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_cli  # noqa: E402
import gen_common  # noqa: E402


def write(path, data):
    with open(path, "wb") as fh:
        fh.write(data)


class SharedCommandLineTest(unittest.TestCase):
    def setUp(self):
        # inside the repository, since drift is reported by its path from there
        tmp = tempfile.TemporaryDirectory(dir=os.path.dirname(os.path.abspath(__file__)))
        self.addCleanup(tmp.cleanup)
        self.dir = tmp.name
        self.path = os.path.join(self.dir, "a.json")

    @staticmethod
    def quiet(fn, *args):
        with contextlib.redirect_stdout(io.StringIO()):
            return fn(*args)

    def generate(self, folder):
        write(os.path.join(folder, "a.json"), b"{\n}\n")
        return ["a.json"]

    def check_all(self):
        """The three kinds of check, which must agree."""
        results = {
            self.quiet(gen_cli.check_tree, "test", self.dir, self.generate),
            self.quiet(gen_cli.check_folders, "test", {"state": self.dir},
                       lambda folder: [("state", name) for name in self.generate(folder)]),
            self.quiet(gen_cli.write_or_check, "test", {self.path: b"{\n}\n"}, True)}
        self.assertEqual(1, len(results))
        return results.pop()

    def test_missing_file_is_drift(self):
        self.assertEqual(1, self.check_all())
        self.assertFalse(os.path.exists(self.path), "a check writes nothing")

    def test_changed_file_is_drift(self):
        write(self.path, b"{ }\n")
        self.assertEqual(1, self.check_all())

    def test_line_endings_are_not_drift(self):
        write(self.path, b"{\r\n}\r\n")
        self.assertEqual(0, self.check_all())

    def test_png_is_compared_by_its_pixels(self):
        img = Image.new("RGBA", (16, 16), (10, 20, 30, 255))
        plain = io.BytesIO()
        img.save(plain, "PNG", compress_level=0)
        self.assertTrue(gen_cli.same_content("a.png", plain.getvalue(), gen_common.png(img)))
        img.putpixel((3, 3), (10, 20, 31, 255))
        self.assertFalse(gen_cli.same_content("a.png", plain.getvalue(), gen_common.png(img)))


if __name__ == "__main__":
    unittest.main()
