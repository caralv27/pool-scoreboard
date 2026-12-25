"""Run with: python3 -B -m unittest discover -s scripts -p 'test_*.py'."""

import contextlib
import io
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET

import add_translation as translations


class TranslationTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.base = self.root / translations.RESOURCE_DIR
        for locale, folder in translations.LOCALES.items():
            directory = self.base / folder
            directory.mkdir(parents=True)
            (directory / 'strings.xml').write_text(
                '<resources>\n    <!-- Common -->\n'
                f'    <string name="save">{"Save" if locale == "en" else "Guardar"}</string>\n'
                '</resources>\n')

    def file(self, locale='en', name='strings.xml'):
        return self.base / translations.LOCALES[locale] / name

    def test_interactive_sequence_writes_only_main_files(self):
        script = self.root / 'scripts/add_translation.py'
        script.parent.mkdir()
        script.write_text(Path(translations.__file__).read_text())
        result = subprocess.run([sys.executable, '-B', str(script)],
                                input='settings\nprinter_name\nPrinter name\nNombre de impresora\n',
                                text=True, capture_output=True, cwd=self.temp.name)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn('Res.string.settings_printer_name', result.stdout)
        self.assertIn('Section (', result.stdout)
        self.assertIn('English:', result.stdout)
        self.assertIn('Spanish:', result.stdout)
        for locale in translations.LOCALES:
            text = self.file(locale).read_text()
            self.assertIn('<!-- Section: settings -->', text)
            self.assertIn('name="settings_printer_name"', text)
        self.assertEqual(len(list(self.base.glob('values*/*.xml'))), 2)

    def test_merge_preserves_values_and_removes_only_merged_xml(self):
        for locale in translations.LOCALES:
            self.file(locale, 'pos_catalog.xml').write_text(
                '<resources><string name="pos_message" formatted="false">A &amp; B</string></resources>')
        sentinel = self.base / 'drawable/logo.png'
        sentinel.parent.mkdir()
        sentinel.write_bytes(b'unchanged')
        catalogs, snapshots = translations.load(self.root)
        changes = translations.changes_for(self.root, catalogs, snapshots)
        with contextlib.redirect_stdout(io.StringIO()) as output:
            translations.apply(changes, snapshots, dry_run=True)
        self.assertIn('/dev/null', output.getvalue())
        self.assertTrue(self.file('en', 'pos_catalog.xml').exists())
        translations.apply(changes, snapshots)
        self.assertFalse(self.file('en', 'pos_catalog.xml').exists())
        self.assertFalse(self.file('es', 'pos_catalog.xml').exists())
        self.assertEqual(sentinel.read_bytes(), b'unchanged')
        catalogs, snapshots = translations.load(self.root)
        self.assertEqual(catalogs['en']['pos_message'].element().text, 'A & B')
        self.assertEqual(catalogs['en']['pos_message'].element().get('formatted'), 'false')
        self.assertEqual(translations.changes_for(self.root, catalogs, snapshots), {})

    def test_conflicting_duplicates_rejected_identical_duplicates_merge(self):
        extra = self.file('en', 'pos_context.xml')
        extra.write_text('<resources><string name="save">Different</string></resources>')
        with self.assertRaisesRegex(ValueError, 'Conflicting duplicate'):
            translations.load(self.root)
        extra.write_text('<resources><string name="save">Save</string></resources>')
        catalogs, _ = translations.load(self.root)
        self.assertEqual(len(catalogs['en']), 1)
        self.assertEqual(catalogs['en']['save'].section, 'common')

    def test_prefixes_duplicates_and_explicit_legacy_update(self):
        catalogs, _ = translations.load(self.root)
        self.assertEqual(translations.add(catalogs, 'settings', 'printer', 'Printer', 'Impresora'), 'settings_printer')
        with self.assertRaisesRegex(ValueError, 'already exists'):
            translations.add(catalogs, 'settings', 'printer', 'Printer', 'Impresora')
        with self.assertRaisesRegex(ValueError, 'already exists'):
            translations.add(catalogs, 'common', 'save', 'Save', 'Guardar')
        self.assertEqual(translations.add(catalogs, 'common', 'save', 'Save now', 'Guardar ahora', True), 'save')
        self.assertEqual(translations.add(catalogs, 'auth', 'auth_title', 'Login', 'Acceder'), 'auth_title')
        with self.assertRaisesRegex(ValueError, 'missing key'):
            translations.add(catalogs, 'auth', 'absent', 'A', 'B', True)

    def test_escaping_xml_apostrophes_quotes_and_newlines(self):
        text = 'Don\'t use "A & B" <test>\\path\nNext\titem'
        entry = translations.make_entry('common_message', 'common', text)
        self.assertIn('&amp;', entry.raw)
        self.assertIn('&lt;test&gt;', entry.raw)
        self.assertIn("Don\\'t", entry.raw)
        self.assertIn('\\"', entry.raw)
        self.assertIn('\\nNext\\titem', entry.raw)
        ET.fromstring(entry.raw)

    def test_placeholder_reordering_types_and_counts(self):
        catalogs, _ = translations.load(self.root)
        translations.add(catalogs, 'common', 'count', '%1$d%% of %2$s', '%2$s: %1$d%%')
        self.assertEqual(translations.issues(catalogs), [])
        for en, es in (('%1$s', '%1$d'), ('%1$s', 'Text'), ('%1$s %1$s', '%1$s'), ('%s', '%s'),
                       ('%0$s', '%0$s'), ('%1$.2f', '%1$.2f')):
            with self.subTest(en=en, es=es), self.assertRaises(ValueError):
                translations.add(catalogs, 'common', 'bad', en, es)
        self.assertNotIn('common_bad', catalogs['en'])

    def test_invalid_inputs_do_not_mutate_catalogs(self):
        catalogs, _ = translations.load(self.root)
        for section, key, en, es in (('missing', 'name', 'A', 'B'), ('common', '../name', 'A', 'B'),
                                     ('common', 'valid', 'A', ''), ('common', 'valid', 'A', 'B\x01')):
            with self.subTest(key=key), self.assertRaises(ValueError):
                translations.add(catalogs, section, key, en, es)
        self.assertEqual(set(catalogs['en']), {'save'})
        self.assertEqual(set(catalogs['es']), {'save'})

    def test_missing_locale_keys_reported_without_fabricating_values(self):
        catalogs, _ = translations.load(self.root)
        del catalogs['es']['save']
        self.assertIn('Missing es: save', translations.issues(catalogs))

    def test_unexpected_locale_or_resource_type_rejected(self):
        extra = self.base / 'values-fr/strings.xml'
        extra.parent.mkdir()
        extra.write_text('<resources/>')
        with self.assertRaisesRegex(ValueError, 'Unexpected locale'):
            translations.load(self.root)
        extra.unlink()
        self.file().write_text('<resources><plurals name="count"/></resources>')
        with self.assertRaisesRegex(ValueError, 'Only named'):
            translations.load(self.root)

    def test_stray_text_rejected(self):
        with self.assertRaisesRegex(ValueError, 'Unexpected text'):
            translations.parse_file('<resources><string name="save">Save</string>"</resources>', 'strings.xml')

    def test_concurrent_edits_detected_before_any_write(self):
        catalogs, snapshots = translations.load(self.root)
        changes = translations.changes_for(self.root, catalogs, snapshots)
        original = self.file('en').read_text()
        self.file('es').write_text('<resources/>')
        with self.assertRaisesRegex(ValueError, 'changed during'):
            translations.apply(changes, snapshots)
        self.assertEqual(self.file('en').read_text(), original)

    def test_check_cli_and_dry_run(self):
        script = self.root / 'scripts/add_translation.py'
        with patch.object(translations, '__file__', str(script)):
            with patch.object(sys, 'argv', [str(script), '--organize', '--dry-run']), \
                    contextlib.redirect_stdout(io.StringIO()) as output:
                translations.main()
            self.assertIn('Section: common', output.getvalue())
            self.assertIn('<!-- Common -->', self.file().read_text())
            with patch.object(sys, 'argv', [str(script), '--check']), \
                    contextlib.redirect_stderr(io.StringIO()), self.assertRaises(SystemExit) as error:
                translations.main()
            self.assertEqual(error.exception.code, 1)
            catalogs, snapshots = translations.load(self.root)
            translations.apply(translations.changes_for(self.root, catalogs, snapshots), snapshots)
            with patch.object(sys, 'argv', [str(script), '--check']), \
                    contextlib.redirect_stdout(io.StringIO()) as output:
                translations.main()
            self.assertIn('Translations OK', output.getvalue())


if __name__ == '__main__':
    unittest.main()
