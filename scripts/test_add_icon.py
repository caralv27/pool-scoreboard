"""Run with: python3 -m unittest discover -s scripts -p 'test_*.py'."""

import gzip
import contextlib
import io
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

import add_icon


URL = ("https://fonts.gstatic.com/render/v1/Material+Symbols+Outlined/24dp/"
       "print.kt?var=opsz,wght,FILL,GRAD@24,400,1,0")
SOURCE = """
ImageVector.Builder(
    name = "print",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(
        fill = SolidColor(Color.Black),
        fillAlpha = 1f,
        stroke = null,
        strokeAlpha = 1f,
        strokeLineWidth = 1f,
        strokeLineCap = StrokeCap.Butt,
        strokeLineJoin = StrokeJoin.Bevel,
        strokeLineMiter = 1f,
        pathFillType = PathFillType.Companion.NonZero,
    ) {
        moveTo(18f, 7f)
        horizontalLineTo(6f)
        close()
    }
}
"""
REGISTRY = """package mx.dobify.core.ui.icons

object DobifyIcons {
    val Zebra: ImageVector get() = FilledZebra

    object Filled {
        val Zebra: ImageVector get() = FilledZebra
    }

    object Outlined {
    }

    object AutoMirrored {
        object Filled {
            val List: ImageVector get() = AutoMirroredFilledList
        }
    }
}
"""


class ImportTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.directory = self.root / add_icon.ICON_DIR
        self.directory.mkdir(parents=True)
        (self.directory / "DobifyIcons.kt").write_text(REGISTRY)
        for variant in ("Filled", "Outlined"):
            (self.directory / (variant + "Icons.kt")).write_text("package mx.dobify.core.ui.icons\n")

    def plan(self, url=URL, name=None, source=SOURCE):
        return add_icon.plan_changes(self.root, url, name, fetch=lambda _: source)

    def test_filled_import_and_sorted_registry(self):
        changes, variant, name = self.plan()
        self.assertEqual((variant, name), ("Filled", "Print"))
        vector = changes[self.directory / "FilledIcons.kt"]
        self.assertIn("val FilledPrint: ImageVector", vector)
        self.assertIn("private var _filledPrint: ImageVector? = null", vector)
        self.assertIn("moveTo(18f, 7f)", vector)
        registry = changes[self.directory / "DobifyIcons.kt"]
        self.assertEqual(registry.count("val Print: ImageVector get() = FilledPrint"), 2)
        self.assertLess(registry.index("val Print"), registry.index("val Zebra"))
        self.assertIn("val List: ImageVector get() = AutoMirroredFilledList", registry)
        self.assertEqual((self.directory / "DobifyIcons.kt").read_text(), REGISTRY)

    def test_outlined_import_preserves_default(self):
        registry = self.directory / "DobifyIcons.kt"
        registry.write_text(REGISTRY.replace("    val Zebra", "    val Print: ImageVector get() = FilledPrint\n    val Zebra", 1))
        changes, variant, _ = self.plan(URL.replace("24,400,1,0", "24,400,0,0"))
        self.assertEqual(variant, "Outlined")
        self.assertIn("val Print: ImageVector get() = FilledPrint", changes[registry])
        self.assertIn("val Print: ImageVector get() = OutlinedPrint", changes[registry])

    def test_override_and_duplicate_rejection(self):
        changes, _, name = self.plan(name="Printer")
        self.assertEqual(name, "Printer")
        for path, content in changes.items():
            path.write_text(content)
        with self.assertRaisesRegex(ValueError, "already exists"):
            self.plan(name="Printer")

    def test_rejects_registered_duplicate(self):
        (self.directory / "DobifyIcons.kt").write_text(
            REGISTRY.replace("        val Zebra", "        val Print: ImageVector get() = CustomPrinter\n        val Zebra"))
        with self.assertRaisesRegex(ValueError, "already registered"):
            self.plan()

    def test_rejects_invalid_urls(self):
        for url in (URL.replace("https:", "http:"), URL.replace("fonts.gstatic.com", "example.com"),
                    URL.replace("fonts.gstatic.com", "fonts.gstatic.com@evil.example"),
                    URL.replace(".kt?", ".svg?"), URL.replace("FILL", "OTHER"),
                    URL.replace("24,400,1,0", "24,400,2,0"), URL + "#fragment"):
            with self.subTest(url=url), self.assertRaises(ValueError):
                self.plan(url)

    def test_rejects_invalid_names(self):
        for name in ("bad-name", "../Print", "3dRotation", "Print;run()"):
            with self.subTest(name=name), self.assertRaises(ValueError):
                self.plan(name=name)

    def test_rejects_unsupported_geometry_without_writes(self):
        for source in (SOURCE.replace("moveTo(18f, 7f)", 'execute("bad")'),
                       SOURCE.replace("moveTo(18f, 7f)", "moveTo(18f)"),
                       SOURCE.replace("Color.Black", "Color.Red"),
                       SOURCE + SOURCE, SOURCE.replace("24.dp", "0.dp")):
            with self.subTest(source=source), self.assertRaises(ValueError):
                self.plan(source=source)
        self.assertEqual((self.directory / "DobifyIcons.kt").read_text(), REGISTRY)

    def test_download_gzip_and_size_limit(self):
        from unittest.mock import MagicMock
        response = MagicMock()
        response.__enter__.return_value = response
        response.read.return_value = gzip.compress(SOURCE.encode())
        with patch.object(add_icon, "build_opener") as opener:
            opener.return_value.open.return_value = response
            self.assertEqual(add_icon.download(URL), SOURCE)
            response.read.return_value = gzip.compress(b"x" * (add_icon.MAX_BYTES + 1))
            with self.assertRaisesRegex(ValueError, "limit"):
                add_icon.download(URL)

    def test_cli_interactive_duplicate_is_non_destructive(self):
        scripts = self.root / "scripts"
        scripts.mkdir()
        script = scripts / "add_icon.py"
        script.write_text(Path(add_icon.__file__).read_text())
        (self.directory / "FilledIcons.kt").write_text("val FilledPrint: ImageVector\n")
        result = subprocess.run([sys.executable, str(script)], input=URL + "\n",
                                text=True, capture_output=True, cwd=self.temp.name)
        self.assertEqual(result.returncode, 1)
        self.assertIn("Icon URL:", result.stdout)
        self.assertIn("already exists", result.stderr)
        self.assertEqual((self.directory / "DobifyIcons.kt").read_text(), REGISTRY)

    def test_cli_dry_run_then_write(self):
        from unittest.mock import MagicMock
        response = MagicMock()
        response.__enter__.return_value = response
        response.read.return_value = SOURCE.encode()
        script = self.root / "scripts" / "add_icon.py"
        with patch.object(add_icon, "__file__", str(script)), \
                patch.object(add_icon, "build_opener") as opener:
            opener.return_value.open.return_value = response
            with patch.object(sys, "argv", [str(script), URL, "--dry-run"]), \
                    contextlib.redirect_stdout(io.StringIO()) as output:
                add_icon.main()
            self.assertIn("+val FilledPrint: ImageVector", output.getvalue())
            self.assertEqual((self.directory / "DobifyIcons.kt").read_text(), REGISTRY)
            with patch.object(sys, "argv", [str(script), URL]), \
                    contextlib.redirect_stdout(io.StringIO()) as output:
                add_icon.main()
            self.assertIn("Added DobifyIcons.Filled.Print", output.getvalue())
            self.assertIn("val FilledPrint", (self.directory / "FilledIcons.kt").read_text())
            self.assertIn("val Print", (self.directory / "DobifyIcons.kt").read_text())


if __name__ == "__main__":
    unittest.main()
