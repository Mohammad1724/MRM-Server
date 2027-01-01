#!/usr/bin/env python3
"""Render before/after previews of the launcher icon.

Not part of CI. It exists so the themed-icon change can be *looked at* without
an emulator: it redraws the same geometry the vectors describe (rounded bars
r=6, LED dots r=3, adaptive-icon viewport 108dp) for three cases —

  1. the current icon,
  2. the Android 13+ themed icon on a dark launcher surface,
  3. the same on a light launcher surface.

The geometry below is copied from ic_launcher_foreground.xml and
ic_launcher_monochrome.xml; if a path changes there, change it here too.

Usage:  pip install pillow && python3 tools/render_icon_preview.py
Output: docs/preview/launcher-icon-before-after.png (gitignored)
"""
import pathlib

from PIL import Image, ImageDraw

SIZE = 512
SCALE = SIZE / 108.0  # adaptive icons are drawn on a 108dp viewport
BACKGROUND = (14, 15, 18)   # #0E0F12, ic_launcher_background
ACCENT = (62, 207, 142)     # #3ECF8E, ic_launcher_foreground
GAP = 40


def px(value: float) -> float:
    return value * SCALE


def bars(draw: ImageDraw.ImageDraw, colour) -> None:
    draw.rounded_rectangle([px(24), px(32), px(84), px(52)], radius=px(6), fill=colour)
    draw.rounded_rectangle([px(24), px(58), px(84), px(78)], radius=px(6), fill=colour)


def dots(draw: ImageDraw.ImageDraw, colour) -> None:
    for centre_y in (39, 65):
        radius = 3
        draw.ellipse(
            [px(35 - radius), px(centre_y - radius), px(35 + radius), px(centre_y + radius)],
            fill=colour,
        )


def circle_mask(image: Image.Image) -> Image.Image:
    """Launchers mask adaptive icons to a shape; a circle is the common case."""
    mask = Image.new("L", image.size, 0)
    ImageDraw.Draw(mask).ellipse([0, 0, SIZE - 1, SIZE - 1], fill=255)
    out = Image.new("RGBA", image.size, (0, 0, 0, 0))
    out.paste(image, (0, 0), mask)
    return out


def silhouette() -> Image.Image:
    """Alpha of the monochrome layer: solid bars with the LED dots punched out."""
    alpha = Image.new("L", (SIZE, SIZE), 0)
    draw = ImageDraw.Draw(alpha)
    bars(draw, 255)
    dots(draw, 0)
    return alpha


def current_icon() -> Image.Image:
    image = Image.new("RGBA", (SIZE, SIZE), BACKGROUND + (255,))
    draw = ImageDraw.Draw(image)
    bars(draw, ACCENT)
    dots(draw, BACKGROUND)
    return circle_mask(image)


def themed_icon(surface_colour, tint) -> Image.Image:
    surface = Image.new("RGBA", (SIZE, SIZE), surface_colour + (255,))
    glyph = Image.new("RGBA", (SIZE, SIZE), tint + (255,))
    layer = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    layer.paste(glyph, (0, 0), silhouette())
    surface.alpha_composite(layer)
    return circle_mask(surface)


def main() -> None:
    out_dir = pathlib.Path(__file__).resolve().parent.parent / "docs" / "preview"
    out_dir.mkdir(parents=True, exist_ok=True)

    panels = [
        current_icon(),
        themed_icon((32, 34, 39), (255, 255, 255)),
        themed_icon((238, 240, 244), (28, 30, 34)),
    ]

    sheet = Image.new("RGB", (SIZE * 3 + GAP * 4, SIZE + GAP * 2), (24, 26, 30))
    for index, panel in enumerate(panels):
        sheet.paste(panel, (GAP + index * (SIZE + GAP), GAP), panel)
    sheet.save(out_dir / "launcher-icon-before-after.png")

    strip = Image.new("RGB", (96 * 3 + 24 * 4, 96 + 48), (24, 26, 30))
    for index, panel in enumerate(panels):
        small = panel.resize((96, 96), Image.LANCZOS)
        strip.paste(small, (24 + index * (96 + 24), 24), small)
    strip.save(out_dir / "launcher-icon-small.png")

    print(f"wrote previews to {out_dir}")


if __name__ == "__main__":
    main()
