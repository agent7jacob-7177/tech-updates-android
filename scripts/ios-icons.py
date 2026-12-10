#!/usr/bin/env python3
"""Renders the iOS app icon and launch image from the Android launcher artwork.

Source: app/src/main/res/drawable/ic_launcher_foreground.xml (three white round-capped lines on the
32-unit web favicon grid: M9,11h14 M9,16h14 M9,21h9, stroke 2.5) over ic_launcher_background
(#4F46E5). iOS masks the icon itself, so the 1024 px icon is the adaptive icon's visible area, which
is the favicon grid. Usage: python3 scripts/ios-icons.py (writes into iosApp/iosApp/Assets.xcassets).
"""

from pathlib import Path

from PIL import Image, ImageDraw

BACKGROUND = (0x4F, 0x46, 0xE5, 255)
LINES = [((9, 11), (23, 11)), ((9, 16), (23, 16)), ((9, 21), (18, 21))]
STROKE = 2.5
GRID = 32
SUPERSAMPLE = 4
ASSETS = Path(__file__).resolve().parent.parent / "iosApp" / "iosApp" / "Assets.xcassets"


def render(size: int, circle: bool) -> Image.Image:
    big = size * SUPERSAMPLE
    scale = big / GRID
    image = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    if circle:
        draw.ellipse((0, 0, big - 1, big - 1), fill=BACKGROUND)
    else:
        draw.rectangle((0, 0, big, big), fill=BACKGROUND)
    radius = STROKE * scale / 2
    for (x1, y1), (x2, y2) in LINES:
        # A round-capped stroke is a fully rounded rectangle around the segment.
        box = (x1 * scale - radius, y1 * scale - radius, x2 * scale + radius, y2 * scale + radius)
        draw.rounded_rectangle(box, radius=radius, fill="white")
    image = image.resize((size, size), Image.LANCZOS)
    # App Store icons must be opaque.
    return image if circle else image.convert("RGB")


def main() -> None:
    render(1024, circle=False).save(ASSETS / "AppIcon.appiconset" / "icon-1024.png")
    # Launch image: the icon in a circle, 120 pt like Android's splash icon background.
    for scale in (1, 2, 3):
        suffix = "" if scale == 1 else f"@{scale}x"
        render(120 * scale, circle=True).save(ASSETS / "LaunchIcon.imageset" / f"launch-icon{suffix}.png")


if __name__ == "__main__":
    main()
