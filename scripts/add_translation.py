#!/usr/bin/env python3
"""Add paired EN/ES Compose strings, organize sections, or check translations."""

import argparse
from collections import Counter
from dataclasses import dataclass
import difflib
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET
from xml.sax.saxutils import escape


RESOURCE_DIR = Path("core/designsystem/src/commonMain/composeResources")
LOCALES = {"en": "values", "es": "values-es"}
SECTIONS = (
    "common", "auth", "navigation", "pos", "checkout", "products", "categories",
    "inventory", "locations", "transactions", "receipts", "users", "settings",
    "payments", "reports", "expenses", "subscriptions", "permissions", "dates", "validation",
)
LEGACY_SECTIONS = {
    "common": "common", "common string": "common", "search placeholders": "common",
    "form actions": "common", "bottom navigation": "navigation", "auth": "auth",
    "pos": "pos", "checkout": "checkout", "products": "products", "categories": "categories",
    "locations": "locations", "transactions": "transactions", "users": "users",
    "settings": "settings", "stripe connect": "payments", "reports": "reports",
    "permissions": "permissions", "free tier plan": "subscriptions", "receipt": "receipts",
    "plan requirement dialogs": "subscriptions", "subscription dialogs": "subscriptions",
    "sales cap": "subscriptions", "expenses": "expenses", "inventory": "inventory",
    "date ranges": "dates", "validation errors": "validation", "paywall": "subscriptions",
    "plan names": "subscriptions", "plan limits": "subscriptions", "plan features": "subscriptions",
}
TOKEN = re.compile(r"<!--.*?-->|<string\b[^>]*>.*?</string\s*>", re.DOTALL)
KEY = re.compile(r"[a-z][a-z0-9]*(?:_[a-z0-9]+)*")


@dataclass
class Entry:
    key: str
    section: str
    raw: str

    def element(self):
        return ET.fromstring(self.raw)


def signature(element):
    return (element.tag, tuple(sorted(element.attrib.items())), element.text,
            tuple((signature(child), child.tail) for child in element))


def placeholders(text):
    """Allow reordered indexed Compose placeholders and escaped percent signs."""
    remainder = re.sub(r"%%|%[1-9]\d*\$[sdf]", "", text)
    if re.search(r"%(?:\d+\$|[A-Za-z])", remainder):
        raise ValueError("Use indexed Compose placeholders such as %1$s, %1$d, or %1$f.")
    result = Counter()
    for match in re.finditer(r"%%|%([1-9]\d*)\$([A-Za-z])|%([A-Za-z])", text):
        if match[0] == "%%":
            continue
        if match[3] or match[2] not in ("s", "d", "f"):
            raise ValueError("Use indexed Compose placeholders such as %1$s, %1$d, or %1$f.")
        result[(int(match[1]), match[2])] += 1
    return result


def legacy_section(comment, key, filename):
    if comment.startswith("Section:"):
        section = comment.partition(":")[2].strip()
        if section not in SECTIONS:
            raise ValueError("Unknown section: " + section)
        return section
    if key in {"available_plans", "cancel_subscription", "choose_plan", "manage_billing",
               "manage_billing_button", "on_trial", "subscription", "subscriptions", "upgrade",
               "upgrade_to", "upgrade_to_starter", "current_plan"}:
        return "subscriptions"
    if key in {"add", "back", "cancel", "clear", "clear_search_query", "close", "confirm",
               "create", "delete", "dismiss", "done", "got_it", "next", "no", "none", "not_now",
               "ok", "optional", "processing", "refresh", "retry", "save", "saving", "search",
               "submit_search", "try_again", "unknown", "unnamed", "yes"}:
        return "common"
    if filename.startswith("pos_"):
        return "pos"
    label = comment.lower().removesuffix(" - additional")
    if label == "top bar titles":
        for word, section in (("expense", "expenses"), ("product_category", "categories"),
                              ("product", "products"), ("location", "locations"),
                              ("transaction", "transactions"), ("user", "users")):
            if word in key:
                return section
        raise ValueError("Cannot classify title: " + key)
    if label not in LEGACY_SECTIONS:
        raise ValueError(f"Unknown section comment {comment!r}; use <!-- Section: common -->.")
    return LEGACY_SECTIONS[label]


def parse_file(content, filename):
    root = ET.fromstring(content)
    if root.tag != "resources" or root.attrib:
        raise ValueError("Expected a plain <resources> root in " + filename)
    if (root.text or "").strip():
        raise ValueError("Unexpected text outside resources in " + filename)
    for child in root:
        if child.tag != "string" or not KEY.fullmatch(child.get("name", "")):
            raise ValueError("Only named snake_case <string> resources are supported: " + filename)
        if (child.tail or "").strip():
            raise ValueError("Unexpected text after " + child.attrib["name"] + " in " + filename)
    comment = "POS" if filename.startswith("pos_") else "Common"
    entries = []
    for token in TOKEN.finditer(content):
        raw = token[0]
        if raw.startswith("<!--"):
            comment = raw[4:-3].strip()
            continue
        element = ET.fromstring(raw)
        key = element.attrib["name"]
        entries.append(Entry(key, legacy_section(comment, key, filename), raw))
    if len(entries) != len(root):
        raise ValueError("Unsupported XML structure in " + filename)
    return entries


def load(root):
    base = root / RESOURCE_DIR
    allowed = {base / folder for folder in LOCALES.values()}
    unexpected = [p for p in base.glob("values*/*.xml") if p.parent not in allowed]
    if unexpected:
        raise ValueError("Unexpected locale XML; review before consolidating: "
                         + ", ".join(str(p.relative_to(root)) for p in unexpected))
    snapshots = {}
    catalogs = {}
    for locale, folder in LOCALES.items():
        directory = base / folder
        if not (directory / "strings.xml").is_file():
            raise ValueError("Missing main translation file: " + str(directory / "strings.xml"))
        entries = {}
        files = sorted(directory.glob("*.xml"), key=lambda p: (p.name != "strings.xml", p.name))
        for path in files:
            snapshots[path] = path.read_text()
            for entry in parse_file(snapshots[path], path.name):
                previous = entries.get(entry.key)
                if previous and signature(previous.element()) != signature(entry.element()):
                    raise ValueError(f"Conflicting duplicate {locale}:{entry.key} in {path}")
                entries.setdefault(entry.key, entry)
        catalogs[locale] = entries
    # Use the same section for each key in both languages; English is authoritative.
    for key in catalogs["en"].keys() | catalogs["es"].keys():
        section = (catalogs["en"].get(key) or catalogs["es"][key]).section
        for entries in catalogs.values():
            if key in entries:
                entries[key].section = section
    return catalogs, snapshots


def render(entries):
    lines = ["<resources>"]
    for section in SECTIONS:
        selected = sorted((e for e in entries.values() if e.section == section), key=lambda e: e.key)
        if not selected:
            continue
        if len(lines) > 1:
            lines.append("")
        lines.append(f"    <!-- Section: {section} -->")
        lines.extend("    " + entry.raw for entry in selected)
    return "\n".join(lines) + "\n</resources>\n"


def issues(catalogs):
    result = []
    en, es = catalogs["en"], catalogs["es"]
    for locale, missing in (("es", en.keys() - es.keys()), ("en", es.keys() - en.keys())):
        if missing:
            result.append(f"Missing {locale}: " + ", ".join(sorted(missing)))
    for key in sorted(en.keys() & es.keys()):
        elements = [catalogs[locale][key].element() for locale in LOCALES]
        try:
            signatures = [placeholders("".join(e.itertext())) if e.get("formatted") != "false"
                          else Counter() for e in elements]
            if signatures[0] != signatures[1]:
                result.append("Placeholder mismatch: " + key)
        except ValueError as error:
            result.append(f"{key}: {error}")
    return result


def make_entry(key, section, text):
    if not text.strip():
        raise ValueError("Translations cannot be empty.")
    if any(ord(char) < 32 and char not in "\n\t\r" for char in text):
        raise ValueError("Translations contain unsupported control characters.")
    # Prompt/CLI values are plain text, not XML or pre-escaped resource syntax.
    encoded = escape(text.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"')
                     .replace("\r\n", "\n").replace("\r", "\n")
                     .replace("\n", "\\n").replace("\t", "\\t"))
    return Entry(key, section, f'<string name="{key}">{encoded}</string>')


def add(catalogs, section, key, en, es, update=False):
    if section not in SECTIONS:
        raise ValueError("Choose a section from: " + ", ".join(SECTIONS))
    if not KEY.fullmatch(key):
        raise ValueError("Use a snake_case key, such as printer_name.")
    existing = catalogs["en"].keys() | catalogs["es"].keys()
    if update:
        if key not in existing:
            raise ValueError("Cannot update a missing key; use its exact existing ID.")
        resolved = key
    else:
        if key in existing:
            raise ValueError("Key already exists; use --update with its exact ID: " + key)
        resolved = key if key.startswith(section + "_") else section + "_" + key
        if resolved in existing:
            raise ValueError("Key already exists: " + resolved)
    if placeholders(en) != placeholders(es):
        raise ValueError("English and Spanish placeholders must match (index, type, and count).")
    entries = {locale: make_entry(resolved, section, text) for locale, text in (("en", en), ("es", es))}
    for locale, entry in entries.items():
        catalogs[locale][resolved] = entry
    return resolved


def changes_for(root, catalogs, snapshots):
    changes = {root / RESOURCE_DIR / folder / "strings.xml": render(catalogs[locale])
               for locale, folder in LOCALES.items()}
    changes.update({p: None for p in snapshots if p.name != "strings.xml"})
    return {p: content for p, content in changes.items() if snapshots.get(p) != content}


def apply(changes, snapshots, dry_run=False):
    for path in snapshots:
        if path.read_text() != snapshots[path]:
            raise ValueError("A translation file changed during this operation; retry: " + str(path))
    for path, content in changes.items():
        if dry_run:
            sys.stdout.writelines(difflib.unified_diff(
                snapshots[path].splitlines(keepends=True), (content or "").splitlines(keepends=True),
                fromfile=str(path), tofile=str(path) if content is not None else "/dev/null"))
        elif content is not None:
            path.write_text(content)
    # Remove merged files only after both main catalogs have been written successfully.
    if not dry_run:
        for path, content in changes.items():
            if content is None:
                path.unlink()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--organize", action="store_true", help="Merge extra shared XML files and sort sections")
    mode.add_argument("--check", action="store_true", help="Check pairs, placeholders, and canonical file layout")
    parser.add_argument("--section", choices=SECTIONS)
    parser.add_argument("--key", help="New snake_case key, or exact existing ID with --update")
    parser.add_argument("--en", help="English plain text")
    parser.add_argument("--es", help="Spanish plain text")
    parser.add_argument("--update", action="store_true", help="Explicitly replace an existing translation pair")
    parser.add_argument("--dry-run", action="store_true", help="Show the diff without writing files")
    args = parser.parse_args()
    if (args.organize or args.check) and (args.update or any(v is not None for v in (args.section, args.key, args.en, args.es))):
        parser.error("--organize/--check cannot be combined with translation inputs or --update")
    root = Path(__file__).resolve().parents[1]
    try:
        catalogs, snapshots = load(root)
        key = None
        if not (args.organize or args.check):
            print("Sections: " + ", ".join(SECTIONS))
            section = args.section or input("Section (e.g. settings, common, auth): ").strip()
            resource_key = args.key or input("Translation key (snake_case): ").strip()
            en = args.en if args.en is not None else input("English: ")
            es = args.es if args.es is not None else input("Spanish: ")
            key = add(catalogs, section, resource_key, en, es, args.update)
        problems = issues(catalogs)
        changes = changes_for(root, catalogs, snapshots)
        if args.check:
            if changes:
                problems.append("Translation layout is not canonical; run --organize.")
            if problems:
                raise ValueError("\n".join(problems))
            print(f"Translations OK: {len(catalogs['en'])} paired keys in two shared XML files.")
            return
        if problems and not args.organize:
            raise ValueError("\n".join(problems))
        apply(changes, snapshots, args.dry_run)
        if not args.dry_run:
            print((f"Saved Res.string.{key}. " if key else "Organized translations. ")
                  + "Only values/strings.xml and values-es/strings.xml are used for shared translations.")
        for problem in problems:
            print("Warning: " + problem, file=sys.stderr)
    except (ValueError, OSError, EOFError, ET.ParseError) as error:
        parser.exit(1, f"Error: {error}\n")


if __name__ == "__main__":
    main()
