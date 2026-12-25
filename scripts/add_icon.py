#!/usr/bin/env python3
"""Import a Google Material Symbols Kotlin vector into DobifyIcons (Python 3.9+)."""

import argparse
import difflib
import gzip
import io
from pathlib import Path
import re
import sys
from urllib.parse import parse_qs, unquote, urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener


ICON_DIR = Path("core/designsystem/src/commonMain/kotlin/mx/dobify/core/ui/icons")
MAX_BYTES = 1_000_000
NUMBER = r"-?(?:\d+(?:\.\d*)?|\.\d+)f"
ARITIES = {
    "moveTo": 2, "moveToRelative": 2,
    "lineTo": 2, "lineToRelative": 2,
    "horizontalLineTo": 1, "horizontalLineToRelative": 1,
    "verticalLineTo": 1, "verticalLineToRelative": 1,
    "quadTo": 4, "quadToRelative": 4,
    "reflectiveQuadTo": 2, "reflectiveQuadToRelative": 2,
    "curveTo": 6, "curveToRelative": 6,
    "reflectiveCurveTo": 4, "reflectiveCurveToRelative": 4,
    "close": 0,
}


def parse_url(url):
    """Restrict downloads to the Google Fonts Kotlin-vector endpoint."""
    parsed = urlsplit(url)
    if (parsed.scheme != "https" or parsed.netloc != "fonts.gstatic.com"
            or parsed.fragment):
        raise ValueError("Use an HTTPS fonts.gstatic.com Material Symbols Kotlin URL.")
    match = re.fullmatch(
        r"/render/v1/Material\+Symbols\+(Outlined|Rounded|Sharp)/(\d+)dp/([a-z0-9_]+)\.kt",
        unquote(parsed.path),
    )
    if not match:
        raise ValueError("Unsupported URL path; copy the Material Symbols Kotlin download URL.")
    variables = parse_qs(parsed.query).get("var", [])
    if len(variables) != 1 or variables[0].count("@") != 1:
        raise ValueError("The URL must specify Material Symbols axes, including FILL.")
    axes, values = (part.split(",") for part in variables[0].split("@"))
    if len(axes) != len(values) or len(set(axes)) != len(axes):
        raise ValueError("Invalid Material Symbols axes.")
    fill = dict(zip(axes, values)).get("FILL")
    if fill not in ("0", "1"):
        raise ValueError("FILL must be 0 (Outlined) or 1 (Filled).")
    name = "".join(word.capitalize() for word in match[3].split("_"))
    return name, "Filled" if fill == "1" else "Outlined"


class GoogleOnlyRedirects(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        parse_url(newurl)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def download(url):
    parse_url(url)
    request = Request(url, headers={"Accept-Encoding": "gzip"})
    with build_opener(GoogleOnlyRedirects()).open(request, timeout=30) as response:
        data = response.read(MAX_BYTES + 1)
    if len(data) > MAX_BYTES:
        raise ValueError("Download exceeds the 1 MB limit.")
    if data.startswith(b"\x1f\x8b"):
        with gzip.GzipFile(fileobj=io.BytesIO(data)) as compressed:
            data = compressed.read(MAX_BYTES + 1)
    if len(data) > MAX_BYTES:
        raise ValueError("Decompressed download exceeds the 1 MB limit.")
    return data.decode("utf-8")


def vector_geometry(source):
    """Read numeric geometry only; downloaded Kotlin is never executed or copied."""
    dimensions = []
    for key, unit in (("defaultWidth", ".dp"), ("defaultHeight", ".dp"),
                      ("viewportWidth", "f"), ("viewportHeight", "f")):
        matches = re.findall(r"\b" + key + r"\s*=\s*(\d+(?:\.\d+)?)"
                             + re.escape(unit) + r"\s*[,)]", source)
        if len(matches) != 1 or not 0 < float(matches[0]) <= 960:
            raise ValueError("Unsupported or invalid vector dimensions: " + key)
        dimensions.append(matches[0])
    paths = list(re.finditer(r"\bpath\s*\(", source))
    if len(paths) != 1:
        raise ValueError("Only single-path Material Symbols vectors are supported.")
    start = source.find("{", paths[0].end())
    end = source.find("}", start)
    if start == -1 or end == -1:
        raise ValueError("Missing vector path body.")
    style = re.sub(r"\s+", "", source[paths[0].end():start])
    expected = (
        "fill=SolidColor(Color.Black),fillAlpha=1f,stroke=null,strokeAlpha=1f,"
        "strokeLineWidth=1f,strokeLineCap=StrokeCap.Butt,strokeLineJoin=StrokeJoin.Bevel,"
        "strokeLineMiter=1f,pathFillType=PathFillType.Companion.NonZero,)"
    )
    if style.replace("PathFillType.NonZero", "PathFillType.Companion.NonZero") != expected:
        raise ValueError("Unsupported path styling; import this vector manually.")
    body = source[start + 1:end].strip()
    commands = []
    while body:
        match = re.match(r"(\w+)\(([^()]*)\)\s*", body)
        if not match or match[1] not in ARITIES:
            raise ValueError("Unsupported vector path command.")
        args = [arg.strip() for arg in match[2].split(",")] if match[2].strip() else []
        if len(args) != ARITIES[match[1]] or any(not re.fullmatch(NUMBER, arg) for arg in args):
            raise ValueError("Invalid numeric path arguments.")
        commands.append(f"{match[1]}({', '.join(args)})")
        body = body[match.end():]
    if not commands:
        raise ValueError("Empty vector path.")
    return dimensions, commands


def render_vector(symbol, source):
    dimensions, commands = vector_geometry(source)
    backing = "_" + symbol[0].lower() + symbol[1:]
    lines = [f"val {symbol}: ImageVector", "    get() {",
             f"        if ({backing} != null) return {backing}!!",
             f"        {backing} = ImageVector.Builder(", f'            name = "{symbol}",']
    for index, (key, value, unit) in enumerate(zip(
            ("defaultWidth", "defaultHeight", "viewportWidth", "viewportHeight"),
            dimensions, (".dp", ".dp", "f", "f"))):
        lines.append(f"            {key} = {value}{unit}" + ("," if index < 3 else ""))
    lines += ["        ).apply {", "            path(fill = SolidColor(Color.Black)) {"]
    lines += ["                " + command for command in commands]
    lines += ["            }", "        }.build()", f"        return {backing}!!", "    }",
              f"private var {backing}: ImageVector? = null"]
    return "\n".join(lines) + "\n"


def register(source, name, symbol, group):
    lines = source.splitlines(keepends=True)
    stack = []
    entries = []
    insertion = None
    for index, line in enumerate(lines):
        obj = re.fullmatch(r"\s*object (\w+) \{\s*", line)
        if obj:
            stack.append(obj[1])
        if stack == group:
            prop = re.fullmatch(r"\s*val (\w+): ImageVector get\(\) = (\w+)\s*", line)
            if prop:
                entries.append((index, prop[1], prop[2]))
            if line.strip() == "}":
                insertion = index
        if line.strip() == "}":
            stack.pop()
    if insertion is None:
        raise ValueError("Cannot locate registry group: " + ".".join(group))
    if any(entry[1] == name for entry in entries):
        if len(group) == 1:
            return source  # Preserve the default alias when importing another variant.
        raise ValueError("Icon already registered: " + ".".join(group + [name]))
    mappings = [(entry[1], entry[2]) for entry in entries] + [(name, symbol)]
    indent = "    " * len(group)
    replacement = [f"{indent}val {key}: ImageVector get() = {value}\n"
                   for key, value in sorted(mappings)]
    indices = {entry[0] for entry in entries}
    first = entries[0][0] if entries else insertion
    return "".join(("".join(replacement) if i == first else "")
                   + ("" if i in indices else line) for i, line in enumerate(lines))


def plan_changes(root, url, name=None, fetch=download):
    default_name, variant = parse_url(url)
    name = name or default_name
    if not re.fullmatch(r"[A-Z][A-Za-z0-9]*", name):
        raise ValueError("Icon name must be PascalCase; use --name for names starting with digits.")
    directory = root / ICON_DIR
    target = directory / (variant + "Icons.kt")
    registry = directory / "DobifyIcons.kt"
    symbol = variant + name
    backing = "_" + symbol[0].lower() + symbol[1:]
    for path in directory.glob("*.kt"):
        if re.search(r"\b(?:" + re.escape(symbol) + "|" + re.escape(backing) + r")\b", path.read_text()):
            raise ValueError("Icon already exists: " + symbol)
    original = target.read_text()
    updated = registry.read_text()
    updated = register(updated, name, symbol, ["DobifyIcons", variant])
    updated = register(updated, name, symbol, ["DobifyIcons"])
    vector = render_vector(symbol, fetch(url))
    return {target: original.rstrip() + "\n\n" + vector, registry: updated}, variant, name


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("url", nargs="?", help="Google Fonts Kotlin download URL (quote it)")
    parser.add_argument("--name", help="Override the PascalCase icon name")
    parser.add_argument("--dry-run", action="store_true", help="Show a diff without writing files")
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    try:
        url = args.url or input("Icon URL: ").strip()
        changes, variant, name = plan_changes(root, url, args.name)
        for path, content in changes.items():
            if args.dry_run:
                relative = str(path.relative_to(root))
                sys.stdout.writelines(difflib.unified_diff(
                    path.read_text().splitlines(keepends=True), content.splitlines(keepends=True),
                    fromfile="a/" + relative, tofile="b/" + relative))
            else:
                path.write_text(content)
        if not args.dry_run:
            print(f"Added DobifyIcons.{variant}.{name}.")
            print(f"Default alias: DobifyIcons.{name} (existing defaults are preserved).")
    except (ValueError, OSError, EOFError) as error:
        parser.exit(1, f"Error: {error}\n")


if __name__ == "__main__":
    main()
