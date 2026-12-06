#!/usr/bin/env python3
"""Pack a Lawnicons checkout into assets/lawnicons.rgic.

Usage: pack_lawnicons.py /path/to/lawnicons app/src/main/assets/lawnicons.rgic

Reads svgs/*.svg and app/assets/appfilter.xml. Icons that use a transform
are left out; those apps use the live tint filter instead.
"""

from __future__ import annotations

import gzip
import os
import re
import struct
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict

NS = "{http://www.w3.org/2000/svg}"


def local(tag: str) -> str:
    return tag.rsplit("}", 1)[-1]


def parse_style(raw: str) -> dict[str, str]:
    found: dict[str, str] = {}
    for part in raw.split(";"):
        if ":" not in part:
            continue
        key, value = part.split(":", 1)
        found[key.strip()] = value.strip()
    return found


def element_attrs(el: ET.Element) -> dict[str, str]:
    attrs = {local(key): value for key, value in el.attrib.items()}
    attrs.update(parse_style(attrs.get("style", "")))
    return attrs


def num(attrs: dict[str, str], key: str, default: float = 0.0) -> float:
    raw = attrs.get(key, "")
    if not raw:
        return default
    match = re.match(r"[-+0-9.]+", raw)
    if not match:
        return default
    return float(match.group(0))


def view_box(root: ET.Element) -> float:
    attrs = element_attrs(root)
    box = attrs.get("viewBox", "")
    parts = box.replace(",", " ").split()
    if len(parts) == 4:
        return float(parts[2]) or 192.0
    return num(attrs, "width", 192.0) or 192.0


def shapes_of(path: str) -> tuple[float, list[tuple]] | None:
    text = open(path, encoding="utf-8", errors="replace").read()
    if "transform=" in text:
        return None
    root = ET.fromstring(text)
    box = view_box(root)
    root_attrs = element_attrs(root)
    default_stroke = num(root_attrs, "stroke-width", 12.0) or 12.0
    shapes: list[tuple] = []
    for el in root.iter():
        name = local(el.tag)
        if name not in {"path", "circle", "rect", "ellipse"}:
            continue
        attrs = element_attrs(el)
        stroke = num(attrs, "stroke-width", default_stroke) or default_stroke
        if name == "path":
            data = attrs.get("d", "").strip()
            if data:
                shapes.append(("P", stroke, data))
        elif name == "circle":
            shapes.append(("C", stroke, num(attrs, "cx"), num(attrs, "cy"), num(attrs, "r")))
        elif name == "rect":
            shapes.append(
                (
                    "R",
                    stroke,
                    num(attrs, "x"),
                    num(attrs, "y"),
                    num(attrs, "width"),
                    num(attrs, "height"),
                    num(attrs, "rx"),
                )
            )
        elif name == "ellipse":
            shapes.append(
                ("E", stroke, num(attrs, "cx"), num(attrs, "cy"), num(attrs, "rx"), num(attrs, "ry"))
            )
    if not shapes:
        return None
    return box, shapes


def normalize(value: str) -> str:
    return re.sub(r"[^a-z0-9]", "", value.lower())


def component_parts(raw: str) -> tuple[str, str] | None:
    match = re.search(r"\{([^}/]+)/([^}]+)\}", raw)
    if not match:
        return None
    return match.group(1), match.group(2)


def pack(source: str, dest: str) -> None:
    svg_dir = os.path.join(source, "svgs")
    appfilter = os.path.join(source, "app", "assets", "appfilter.xml")
    icons: list[tuple[str, float, list[tuple]]] = []
    index: dict[str, int] = {}
    skipped = 0
    for name in sorted(os.listdir(svg_dir)):
        if not name.endswith(".svg"):
            continue
        parsed = shapes_of(os.path.join(svg_dir, name))
        if parsed is None:
            skipped += 1
            continue
        box, shapes = parsed
        index[name[:-4]] = len(icons)
        icons.append((name[:-4], box, shapes))

    root = ET.parse(appfilter).getroot()
    components: list[tuple[str, str, int]] = []
    by_package: dict[str, list[tuple[str, int]]] = defaultdict(list)
    for el in root:
        name = local(el.tag)
        raw = el.attrib.get("component", "")
        parts = component_parts(raw)
        if parts is None:
            continue
        package, clazz = parts
        drawable = el.attrib.get("drawable")
        if name == "calendar":
            drawable = "themed_icon_calendar_1"
        if not drawable or drawable not in index:
            continue
        icon = index[drawable]
        components.append((package, clazz, icon))
        by_package[package].append((clazz, icon))

    def rank(clazz: str) -> tuple[int, int]:
        lowered = clazz.lower()
        if "launcher" in lowered:
            score = 0
        elif lowered.endswith("main") or ".main" in lowered:
            score = 1
        else:
            score = 2
        return score, len(clazz)

    packages: list[tuple[str, int]] = []
    for package, pairs in by_package.items():
        clazz, icon = sorted(pairs, key=lambda item: rank(item[0]))[0]
        packages.append((package, icon))

    simple_hits: dict[str, set[int]] = defaultdict(set)
    for package, clazz, icon in components:
        simple = clazz.rsplit(".", 1)[-1].rsplit("$", 1)[-1]
        simple_hits[normalize(simple)].add(icon)
    simples = [(key, next(iter(icons_))) for key, icons_ in simple_hits.items() if len(icons_) == 1 and key]

    drawable_hits: dict[str, set[int]] = defaultdict(set)
    for drawable, icon in index.items():
        drawable_hits[normalize(drawable)].add(icon)
    drawables = [(key, next(iter(icons_))) for key, icons_ in drawable_hits.items() if len(icons_) == 1 and len(key) >= 4]

    blob = bytearray()
    blob += b"RGIC"
    blob += struct.pack(
        "<HIIIII",
        1,
        len(icons),
        len(components),
        len(packages),
        len(simples),
        len(drawables),
    )

    def write_str(value: str) -> None:
        raw = value.encode("utf-8")
        blob.extend(struct.pack("<H", len(raw)))
        blob.extend(raw)

    for _name, box, shapes in icons:
        blob += struct.pack("<HH", int(round(box * 10)), len(shapes))
        for shape in shapes:
            kind = shape[0]
            stroke = int(round(float(shape[1]) * 100))
            blob += struct.pack("<BH", {"P": 1, "C": 2, "R": 3, "E": 4}[kind], min(stroke, 65535))
            if kind == "P":
                write_str(shape[2])
            else:
                for number in shape[2:]:
                    blob += struct.pack("<f", float(number))

    def write_map(kind: int, key: str, icon: int) -> None:
        blob.extend(struct.pack("<BI", kind, icon))
        write_str(key)

    for package, clazz, icon in components:
        write_map(1, f"{package}/{clazz}", icon)
    for package, icon in packages:
        write_map(2, package, icon)
    for key, icon in simples:
        write_map(3, key, icon)
    for key, icon in drawables:
        write_map(4, key, icon)

    os.makedirs(os.path.dirname(dest), exist_ok=True)
    with gzip.open(dest, "wb", compresslevel=9) as handle:
        handle.write(blob)
    print(
        f"icons {len(icons)} skipped {skipped} components {len(components)} "
        f"packages {len(packages)} simples {len(simples)} drawables {len(drawables)} "
        f"raw {len(blob)} gz {os.path.getsize(dest)}"
    )


if __name__ == "__main__":
    pack(sys.argv[1], sys.argv[2])
