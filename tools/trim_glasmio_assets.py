#!/usr/bin/env python3
"""Trim Glasmio SFCompose assets down to the glyphs this app actually uses.

Usage: trim_glasmio_assets.py <merged-assets-root>

<root> must contain glasmio/sfcompose/index.sfc + names.sfc + numeric shards.
The script rewrites the shards and index in place. Everything not referenced is
dropped, including the huge unused SF Symbol catalog and variant payloads.
"""
from __future__ import annotations

import gzip
import json
import os
import re
import sys
from collections import defaultdict

# SF Symbol names used by application code (WyuIcons.kt / direct SfIcon calls).
APP_NAMES = {
    "arrow.clockwise", "arrow.up.right.square", "basketball", "bolt", "calendar",
    "chart.line.uptrend.xyaxis", "checkmark", "checkmark.circle.fill",
    "checkmark.shield", "chevron.down", "chevron.left", "chevron.right",
    "chevron.up.chevron.down", "circle", "clock", "clock.arrow.circlepath",
    "drop", "dumbbell", "ellipsis", "exclamationmark.circle", "eye", "eye.slash",
    "figure.run", "gear", "graduationcap", "hand.draw", "icloud.slash",
    "line.3.horizontal", "list.clipboard", "lock", "pencil", "person", "plus",
    "qrcode", "rectangle.portrait.and.arrow.right", "square.and.arrow.down",
    "square.grid.2x2", "star.bubble", "trash", "wifi", "xmark",
}

# SF Symbols referenced as defaults inside Glasmio 0.1.7 itself. Extracted from
# the library's string constants; dropping these breaks built-in controls.
GLASMIO_NAMES = {
    "angle", "arrow.backward", "arrow.clockwise", "arrow.counterclockwise",
    "arrow.down", "arrow.down.circle", "arrow.down.circle.fill", "arrow.forward",
    "arrow.left", "arrow.right", "arrow.up", "arrow.up.arrow.down",
    "arrow.uturn.backward", "backward", "backward.fill", "bell", "book",
    "calendar", "camera", "capsule", "character", "checkmark", "chevron.backward",
    "chevron.down", "chevron.forward", "chevron.left", "chevron.right",
    "chevron.up", "chevron.up.chevron.down", "circle", "circle.dotted",
    "clipboard", "clock", "clock.fill", "cloud", "document.on.clipboard",
    "document.on.document", "dot.radiowaves.left.and.right", "ellipsis",
    "exclamationmark", "exclamationmark.triangle", "eye", "eyedropper",
    "face.smiling", "folder", "forward", "forward.fill", "gear", "gearshape",
    "globe", "grid", "heart", "house", "house.fill", "icloud", "icloud.fill",
    "info", "info.circle", "inset.filled.bottomthird.rectangle", "key",
    "line.3.horizontal", "lock", "magnifyingglass", "minus", "moon",
    "music.note", "music.note.list", "music.note.square.stack.fill",
    "paintpalette", "pause", "pause.fill", "pencil", "person", "person.fill",
    "photo", "pill", "play", "play.fill", "plus", "plus.square.on.square",
    "progress.indicator", "questionmark", "radio", "radio.fill", "rectangle",
    "rectangle.3.group", "safari", "safari.fill", "scissors", "scope", "scroll",
    "shadow", "sidebar.left", "sparkles", "speaker", "speaker.slash.fill",
    "speaker.wave.1.fill", "speaker.wave.2.fill", "speaker.wave.3.fill",
    "square", "square.3.layers.3d", "square.and.arrow.up", "square.dashed",
    "square.stack", "square.stack.fill", "star", "star.fill", "stop", "target",
    "trash", "tree", "waveform", "wifi", "xmark", "xmark.circle",
}

WANTED = APP_NAMES | GLASMIO_NAMES


def read_gzip_text(path: str) -> str:
    with open(path, "rb") as fh:
        return gzip.decompress(fh.read()).decode("utf-8")


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__, file=sys.stderr)
        return 2
    root = sys.argv[1]
    sf = os.path.join(root, "glasmio", "sfcompose")
    index_path = os.path.join(sf, "index.sfc")
    if not os.path.isfile(index_path):
        print("trim: index.sfc not found under " + sf, file=sys.stderr)
        return 1

    index_lines = read_gzip_text(index_path).splitlines()
    if not index_lines or index_lines[0] != "GSFC1":
        raise RuntimeError("unsupported SFCompose index")
    entries: dict[str, tuple[int, int, int]] = {}
    for line in index_lines[1:]:
        parts = line.split("\t")
        if len(parts) != 4:
            continue
        entries[parts[0]] = (int(parts[1]), int(parts[2]), int(parts[3]))

    aliases: dict[str, str] = {}
    for line in read_gzip_text(os.path.join(sf, "names.sfc")).splitlines():
        if "\t" in line:
            key, value = line.split("\t", 1)
            aliases[key] = value

    def canonical(name: str) -> str:
        seen: set[str] = set()
        while name in aliases and name not in seen:
            seen.add(name)
            name = aliases[name]
        return name

    symbol_paths: list[str] = []
    kept_names: set[str] = set()
    for requested in sorted(WANTED):
        name = canonical(requested)
        path = "symbols/%s.json" % name
        if path not in entries:
            print("trim: no payload for %s (alias of %s)" % (requested, name), file=sys.stderr)
            continue
        if path not in symbol_paths:
            symbol_paths.append(path)
        kept_names.add(name)

    def payload(path: str) -> bytes:
        shard, offset, length = entries[path]
        with open(os.path.join(sf, "%d.sfc" % shard), "rb") as fh:
            blob = fh.read()
        if offset + length > len(blob):
            raise RuntimeError("truncated shard for " + path)
        return blob[offset:offset + length]

    # Variant payloads are only needed when a kept symbol points at one by id.
    variant_ids: set[str] = set()
    for path in symbol_paths:
        doc = json.loads(gzip.decompress(payload(path)))
        for key in (doc.get("systemVariantId"),):
            if key:
                variant_ids.add(str(key))
        for variant in doc.get("systemVariants") or []:
            for key in (variant.get("id"), variant.get("asset")):
                if key:
                    variant_ids.add(str(key))
    variant_paths = [
        path for path in entries
        if path.startswith("symbols/variants/")
        and path.rsplit("/", 1)[-1][:-7] in variant_ids
    ]

    catalog_path = "symbols/index.json"
    catalog = json.loads(gzip.decompress(payload(catalog_path)))
    catalog["symbols"] = [n for n in catalog.get("symbols", []) if n in kept_names]
    catalog_bytes = json.dumps(catalog, separators=(",", ":"), ensure_ascii=False).encode("utf-8")

    resource_path = str(catalog.get("resourceSelectionAsset") or "symbols/resource-selection.json.sfgz")
    auxiliary = [
        resource_path,
        "symbols/fill-images/index.json",
        "symbols/fill-images/highlegibility-0.png",
        "symbols/fill-images/highlegibility-1.png",
    ]
    auxiliary = [p for p in auxiliary if p in entries]

    kept = symbol_paths + variant_paths + auxiliary
    new_index: list[tuple[str, int, int]] = []
    new_shard = bytearray()

    def append_existing(path: str) -> None:
        chunk = payload(path)
        # JSON payloads are independent gzip streams decompressed on demand;
        # binary assets (fill-image PNGs) are stored raw. Copy both verbatim.
        new_index.append((path, len(new_shard), len(chunk)))
        new_shard.extend(chunk)

    for path in kept:
        append_existing(path)
    new_index.append((catalog_path, len(new_shard), len(gzip.compress(catalog_bytes, mtime=0))))
    new_shard.extend(gzip.compress(catalog_bytes, mtime=0))

    for name in os.listdir(sf):
        if re.fullmatch(r"\d+\.sfc", name):
            os.remove(os.path.join(sf, name))
    with open(os.path.join(sf, "0.sfc"), "wb") as fh:
        fh.write(new_shard)

    lines = ["GSFC1"]
    for path, offset, length in new_index:
        lines.append("%s\t0\t%d\t%d" % (path, offset, length))
    with open(index_path, "wb") as fh:
        fh.write(gzip.compress(("\n".join(lines) + "\n").encode("utf-8"), mtime=0))

    before = sum(os.path.getsize(os.path.join(sf, n)) for n in os.listdir(sf))
    print("trim: kept %d symbols, %d variants, %d assets; sfcompose %.1f MiB" % (
        len(symbol_paths), len(variant_paths), len(new_index), before / 1048576))

    # Self-check: every rewritten slice must still inflate to JSON (or PNG).
    for path, offset, length in new_index:
        chunk = bytes(new_shard[offset:offset + length])
        if path.endswith(".png"):
            assert chunk[:8] == b"\x89PNG\r\n\x1a\n", path
            continue
        data = gzip.decompress(chunk)
        if data[:2] == b"\x1f\x8b":
            data = gzip.decompress(data)
        json.loads(data)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
