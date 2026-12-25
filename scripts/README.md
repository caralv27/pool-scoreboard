# Icon importer

Requires Python 3.9+; no extra packages are needed. Run from any directory.

```bash
# Paste a Google Fonts Kotlin download URL when prompted:
python3 scripts/add_icon.py

# Or pass the URL directly (keep the quotes):
python3 scripts/add_icon.py 'https://fonts.gstatic.com/render/v1/Material+Symbols+Outlined/24dp/print.kt?var=opsz,wght,FILL,GRAD@24,400,1,0'

# Preview changes without writing files; optionally override the name:
python3 scripts/add_icon.py '<url>' --name Printer --dry-run
```

The importer downloads a single-path Material Symbols Kotlin vector, validates
its numeric drawing commands, and generates a locally cached `ImageVector`.
Downloaded Kotlin is never executed. Unsupported styles or geometry are rejected
instead of silently changing their appearance.

- `FILL=1` adds `Filled<Name>` to `FilledIcons.kt` and `DobifyIcons.Filled.<Name>`.
- `FILL=0` adds `Outlined<Name>` to `OutlinedIcons.kt` and `DobifyIcons.Outlined.<Name>`.
- Adds `DobifyIcons.<Name>` unless that default alias already exists. Importing
  the other variant never changes your existing default.
- Alphabetizes entries within the affected registry groups. Existing aliases
  and unrelated groups are preserved. New vectors are appended to the relevant
  implementation file without moving existing vectors.
- Rejects duplicate symbols; does not overwrite them. The print icon is already
  installed, so its URL will report a duplicate unless you supply a different name.
- Does not commit changes, run Gradle, or modify dependencies. Review the diff and
  compile the design-system module after importing.

Use the Kotlin download link, not the SVG link or the Google Fonts browser page.
The font family can be Outlined, Rounded, or Sharp; the `FILL` axis determines the
registry group. Auto-mirrored icons and multi-path vectors need manual integration.

Run the importer tests:

```bash
python3 -m unittest discover -s scripts -p 'test_*.py'
```

# Translation manager

Requires Python 3.9+ with no additional packages. Shared UI translations live only
in these two files:

- `core/designsystem/src/commonMain/composeResources/values/strings.xml` — English default.
- `core/designsystem/src/commonMain/composeResources/values-es/strings.xml` — Spanish.

Each file has the same section headings, with resource keys sorted within each
section. Do not create per-screen XML files or a separate metadata/translation
database. Section comments in the XML are the source of truth.

## Add a translation

```bash
python3 scripts/add_translation.py
```

The script prompts in this order:

```text
Section (e.g. settings, common, auth): settings
Translation key (snake_case): printer_name
English: Printer name
Spanish: Nombre de impresora
```

This adds `Res.string.settings_printer_name` to both files. New keys receive the
section prefix automatically (an existing prefix is not repeated). Reuse existing
common strings where appropriate; existing resource IDs are not renamed.

Non-interactive equivalent:

```bash
python3 scripts/add_translation.py --section settings --key printer_name \
  --en 'Printer name' --es 'Nombre de impresora'
```

Use `--dry-run` to preview any add, update, or organization operation. To explicitly
replace an existing pair, use its **exact current resource ID** with `--update`:

```bash
python3 scripts/add_translation.py --update --section common --key save \
  --en 'Save' --es 'Guardar' --dry-run
```

Enter plain text, not XML-escaped or resource-escaped text. The script escapes XML,
apostrophes, quotes, backslashes, and actual newlines/tabs. It rejects empty values,
duplicate keys, and mismatched placeholders. Use indexed placeholders such as
`%1$s`, `%1$d`, `%1$f`; literal `%%` and reordered matching placeholders are allowed.
When passing `$` placeholders in a shell, use single quotes to prevent expansion.
Translations are supplied by you; the script does not call a translation service.

## Organize and validate

```bash
# Merge extra shared XML files into the two main files, then remove merged sources:
python3 scripts/add_translation.py --organize --dry-run
python3 scripts/add_translation.py --organize

# Read-only check suitable for CI (nonzero exit on problems):
python3 scripts/add_translation.py --check
```

Organization preserves existing resource IDs, text, and attributes. Identical
duplicates are deduplicated; conflicting duplicate values abort before any writes.
Existing missing translations are reported, never fabricated. Organization can
run while pairs are incomplete, but adding/updating requires a clean paired
catalog afterward. `--check` also rejects extra XML files or unsorted sections.

Supported sections are listed by `--help` and by the interactive prompt. New custom
sections must be added to `SECTIONS` in the script, not to a new resource file.
Only `<string>` resources are supported; plurals, arrays, other locale directories,
or unknown legacy section comments require explicit review rather than an unsafe
automatic merge.

The Android `composeApp/src/main/res/values/strings.xml` remains separate because
the Android manifest needs its native `app_name` resource. Compose resources do
not replace Android `R.string` resources. The iOS `Localizable.strings` files are
empty localization scaffolding (comments only), not additional UI translations.
Neither platform's scaffolding is modified by this script.

Run all tooling tests with:

```bash
python3 -B -m unittest discover -s scripts -p 'test_*.py'
```
