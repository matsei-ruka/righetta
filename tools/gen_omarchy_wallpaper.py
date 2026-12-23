#!/usr/bin/env python3
"""Generates wallpaper_omarchy.webp: Tokyo Night slate, a faint tiling-window grid and an ambient glow."""
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

S = 1024
BG = np.array([0x1A, 0x1B, 0x26], dtype=np.float32)
DEEP = np.array([0x0E, 0x0E, 0x14], dtype=np.float32)
BLUE = np.array([0x7A, 0xA2, 0xF7], dtype=np.float32)
VIOLET = np.array([0xBB, 0x9A, 0xF7], dtype=np.float32)
CYAN = np.array([0x7D, 0xCF, 0xFF], dtype=np.float32)
PANEL = np.array([0x24, 0x28, 0x3B], dtype=np.float32)

yy, xx = np.mgrid[0:S, 0:S].astype(np.float32) / S
canvas = BG + (DEEP - BG) * (0.55 * yy[..., None] ** 1.4)


def glow(cx, cy, rx, ry, color, strength):
    d = ((xx - cx) / rx) ** 2 + ((yy - cy) / ry) ** 2
    return color * (strength * np.exp(-d * 2.2))[..., None]


canvas += glow(0.78, 0.18, 0.55, 0.45, BLUE, 0.16)
canvas += glow(0.18, 0.92, 0.6, 0.4, VIOLET, 0.10)
canvas += glow(0.62, 0.55, 0.35, 0.3, CYAN, 0.05)
base = Image.fromarray(np.clip(canvas, 0, 255).astype(np.uint8), "RGB").convert("RGBA")

# Tiling layout: one tall master tile and two stacked tiles, like a Hyprland dwindle workspace.
gap, margin = 26, 40
tiles = [
    (margin, margin, 560, S - margin),
    (560 + gap, margin, S - margin, 470),
    (560 + gap, 470 + gap, S - margin, S - margin),
]
layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(layer)
for i, box in enumerate(tiles):
    fill = tuple(int(v) for v in PANEL) + (34 if i else 26,)
    d.rectangle(box, fill=fill)
    d.rectangle(box, outline=(0x41, 0x48, 0x68, 120), width=2)
    # faint terminal rows inside each tile
    x0, y0, x1, y1 = box
    for row in range(y0 + 46, y1 - 30, 34):
        w = int((x1 - x0 - 70) * (0.35 + 0.55 * ((row * 7919) % 97) / 97))
        d.rectangle((x0 + 28, row, x0 + 28 + w, row + 3), fill=(0x56, 0x5F, 0x89, 26))
base = Image.alpha_composite(base, layer)

# Active tile: crisp blue-to-violet border with a soft bloom, as Omarchy draws the focused window.
active = tiles[1]
bloom = Image.new("RGBA", (S, S), (0, 0, 0, 0))
bd = ImageDraw.Draw(bloom)
bd.rectangle(active, outline=(0x7A, 0xA2, 0xF7, 200), width=10)
bloom = bloom.filter(ImageFilter.GaussianBlur(22))
base = Image.alpha_composite(base, bloom)
edge = Image.new("RGBA", (S, S), (0, 0, 0, 0))
ed = ImageDraw.Draw(edge)
x0, y0, x1, y1 = active
steps = 64
for k in range(steps):
    t = k / (steps - 1)
    col = tuple(int(BLUE[c] + (VIOLET[c] - BLUE[c]) * t) for c in range(3)) + (235,)
    xa = x0 + (x1 - x0) * k // steps
    xb = x0 + (x1 - x0) * (k + 1) // steps + 1
    ed.rectangle((xa, y0, xb, y0 + 2), fill=col)
    ed.rectangle((xa, y1 - 2, xb, y1), fill=col)
    ya = y0 + (y1 - y0) * k // steps
    yb = y0 + (y1 - y0) * (k + 1) // steps + 1
    ed.rectangle((x0, ya, x0 + 2, yb), fill=col)
    ed.rectangle((x1 - 2, ya, x1, yb), fill=col)
base = Image.alpha_composite(base, edge)

# Gentle vignette keeps the clock and the app list legible on top.
vig = np.clip(((xx - 0.5) ** 2 + (yy - 0.5) ** 2) * 1.5, 0, 1)
arr = np.asarray(base.convert("RGB"), dtype=np.float32) * (1 - 0.35 * vig[..., None])
out = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
out.save(sys.argv[1] if len(sys.argv) > 1 else "wallpaper_omarchy.webp", "WEBP", quality=82, method=6)
