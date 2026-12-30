"""Makes every file of the app icon and the README header from the master drawings in branding/.

Usage: python tools/export_logo.py [repo-root]

Run it by hand after changing a master drawing, then commit the masters and the files it wrote together.
What it does, each check and what to do when it fails:
https://github.com/thomaswening/abendkasse/blob/main/docs/development.md#logo-export
"""
import pathlib
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET

from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.ttLib import TTFont

SVG_NS = "http://www.w3.org/2000/svg"
ANDROID_NS = "http://schemas.android.com/apk/res/android"
ET.register_namespace("", SVG_NS)

# The launcher's background behind the hand, chosen by Thomas on 19 December 2026.
BACKGROUND = "#252A3F"
# The test build's background, so that nobody writes a real invoice in it by mistake.
TEST_BUILD_BACKGROUND = "#C2410C"
# The name in the README header: dark on GitHub's light theme, light on its dark theme.
NAME_COLOUR_LIGHT = "#1F1F24"
NAME_COLOUR_DARK = "#ECEAE4"
NAME = "abendkasse"
# The name is drawn in the font the invoice already uses, so the header needs no font of its own.
NAME_FONT = "app/src/main/assets/fonts/NotoSans-Bold.ttf"

CANVAS = 108                 # the adaptive-icon canvas, in dp, shared by every master
TILE_CORNER = 24             # corner radius of the icon tile in the README header
VISIBLE = 72                 # the part of the canvas a launcher shows; the README tile shows the same
NAME_GAP = 26                # space between the tile and the name
NAME_HEIGHT = 58             # height of the name's capital letters, in canvas units
NAME_BASELINE = 77           # baseline of the name, in canvas units from the top

FORBIDDEN = ("text", "filter", "linearGradient", "radialGradient", "image", "mask", "clipPath", "use")

EXIT_OK = 0
EXIT_BAD_MASTER = 1
EXIT_NO_RASTERISER = 2

# GitHub's social preview: the picture a link to the repository shows in a chat or a post.
SOCIAL_WIDTH = 1280
SOCIAL_HEIGHT = 640
SOCIAL_LOCKUP_WIDTH = 840    # the lockup's width on the preview, leaving a margin on every side
RASTERISER = "resvg"         # https://github.com/linebender/resvg, on Windows: winget install linebender.resvg


def tag(element):
    return element.tag.split("}")[-1]


def check_master(path):
    """Returns the problems that would make a master unusable on Android or without fonts."""
    problems = []
    for element in ET.parse(path).iter():
        if tag(element) in FORBIDDEN:
            problems.append(f"{path.name}: <{tag(element)}> is not allowed in a master")
        transform = element.get("transform", "")
        if "matrix" in transform or "skew" in transform:
            problems.append(f"{path.name}: transform '{transform}' has no Android equivalent; "
                            "use translate, rotate and scale")
        elif transform:
            try:
                parse_transform(transform)
            except ValueError as error:
                problems.append(f"{path.name}: {error}")
    root = ET.parse(path).getroot()
    if root.get("viewBox") != f"0 0 {CANVAS} {CANVAS}":
        problems.append(f"{path.name}: the viewBox must be '0 0 {CANVAS} {CANVAS}'")
    return problems


def parse_transform(transform):
    """Splits 'translate(x y) rotate(a) scale(s)' into Android group attributes."""
    group = {}
    for name, args in re.findall(r"(\w+)\(([^)]*)\)", transform):
        values = [float(v) for v in re.split(r"[ ,]+", args.strip())]
        if name == "translate":
            group["translateX"], group["translateY"] = values[0], values[1] if len(values) > 1 else 0.0
        elif name == "rotate":
            group["rotation"] = values[0]
        elif name == "scale":
            group["scaleX"], group["scaleY"] = values[0], values[1] if len(values) > 1 else values[0]
    order = [name for name, _ in re.findall(r"(\w+)\(([^)]*)\)", transform)]
    # Android applies scale, then rotation, then translation. SVG applies the list from right to left,
    # so only lists in the order translate, rotate, scale mean the same on both.
    expected = [n for n in ("translate", "rotate", "scale") if n in order]
    if order != expected:
        raise ValueError(f"transform '{transform}' must list translate, rotate, scale in that order")
    return group


def number(value):
    return f"{value:g}"


def colour(value, monochrome):
    if monochrome:
        return "#FF000000"
    return "#FF" + value.lstrip("#").upper()


def vector_children(element, monochrome, indent):
    lines = []
    pad = "    " * indent
    for child in element:
        if tag(child) == "g":
            attributes = "".join(f' android:{key}="{number(value)}"'
                                 for key, value in parse_transform(child.get("transform", "")).items())
            lines.append(f"{pad}<group{attributes}>")
            lines += vector_children(child, monochrome, indent + 1)
            lines.append(f"{pad}</group>")
        elif tag(child) == "path":
            attributes = [f'android:pathData="{child.get("d")}"']
            fill = child.get("fill", "#000000")
            if fill != "none":
                attributes.append(f'android:fillColor="{colour(fill, monochrome)}"')
            if child.get("stroke"):
                attributes.append(f'android:strokeColor="{colour(child.get("stroke"), monochrome)}"')
                attributes.append(f'android:strokeWidth="{child.get("stroke-width", "1")}"')
                if child.get("stroke-linecap"):
                    attributes.append(f'android:strokeLineCap="{child.get("stroke-linecap")}"')
            joined = f"\n{pad}    ".join(attributes)
            lines.append(f"{pad}<path\n{pad}    {joined} />")
    return lines


def vector_drawable(master, monochrome=False):
    root = ET.parse(master).getroot()
    body = "\n".join(vector_children(root, monochrome, 1))
    return (f'<?xml version="1.0" encoding="utf-8"?>\n'
            f"<!-- Made by tools/export_logo.py from branding/{master.name}. Do not edit by hand. -->\n"
            f'<vector xmlns:android="{ANDROID_NS}"\n'
            f'    android:width="{CANVAS}dp"\n    android:height="{CANVAS}dp"\n'
            f'    android:viewportWidth="{CANVAS}"\n    android:viewportHeight="{CANVAS}">\n'
            f"{body}\n</vector>\n")


ADAPTIVE_ICON = f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Made by tools/export_logo.py. Do not edit by hand. -->
<adaptive-icon xmlns:android="{ANDROID_NS}">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
"""


def background_colour(value):
    """The resource file that holds the launcher background of one build."""
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Made by tools/export_logo.py. Do not edit by hand. -->
<resources>
    <color name="ic_launcher_background">{value}</color>
</resources>
"""


def name_outline(font_path):
    """The project's name as one SVG path in canvas units, and its width."""
    font = TTFont(font_path)
    glyphs = font.getGlyphSet()
    cmap = font.getBestCmap()
    scale = NAME_HEIGHT / font["OS/2"].sCapHeight
    parts = []
    advance = 0
    for character in NAME:
        glyph_name = cmap[ord(character)]
        pen = SVGPathPen(glyphs)
        glyphs[glyph_name].draw(pen)
        parts.append(f'<path transform="translate({number(advance)} 0)" d="{pen.getCommands()}"/>')
        advance += glyphs[glyph_name].width
    # Font units point up, SVG units point down: flip and scale around the baseline.
    group = (f'<g transform="translate(0 {NAME_BASELINE}) scale({number(scale)} {number(-scale)})">'
             + "".join(parts) + "</g>")
    return group, advance * scale


def lockup(master, name_group, name_width, name_colour):
    root = ET.parse(master).getroot()
    mark = "".join(ET.tostring(child, encoding="unicode") for child in root)
    mark = mark.replace(f' xmlns="{SVG_NS}"', "")
    width = CANVAS + NAME_GAP + name_width
    margin = (CANVAS - VISIBLE) / 2
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {number(round(width, 1))} {CANVAS}" '
            f'role="img" aria-label="{NAME}">\n'
            f"<!-- Made by tools/export_logo.py from branding/{master.name}. Do not edit by hand. -->\n"
            f'<clipPath id="tile"><rect width="{CANVAS}" height="{CANVAS}" rx="{TILE_CORNER}"/></clipPath>\n'
            f'<g clip-path="url(#tile)"><rect width="{CANVAS}" height="{CANVAS}" fill="{BACKGROUND}"/>'
            f'<g transform="scale({number(CANVAS / VISIBLE)}) translate({number(-margin)} {number(-margin)})">{mark}</g></g>\n'
            f'<g transform="translate({CANVAS + NAME_GAP} 0)" fill="{name_colour}">{name_group}</g>\n'
            f"</svg>\n")


def social_preview(lockup_svg):
    """The dark lockup centred on the background colour, as an SVG of the social preview's size."""
    view_box = re.search(r'viewBox="0 0 ([0-9.]+) ([0-9.]+)"', lockup_svg)
    width, height = float(view_box[1]), float(view_box[2])
    shown_height = SOCIAL_LOCKUP_WIDTH * height / width
    x = (SOCIAL_WIDTH - SOCIAL_LOCKUP_WIDTH) / 2
    y = (SOCIAL_HEIGHT - shown_height) / 2
    inner = re.sub(r"<svg [^>]*>", (f'<svg x="{number(x)}" y="{number(round(y, 1))}" '
                                    f'width="{SOCIAL_LOCKUP_WIDTH}" height="{number(round(shown_height, 1))}" '
                                    f'viewBox="0 0 {number(width)} {number(height)}">'), lockup_svg, count=1)
    inner = inner.replace("<!-- Made by tools/export_logo.py from branding/mark.svg. Do not edit by hand. -->\n", "")
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{SOCIAL_WIDTH}" height="{SOCIAL_HEIGHT}" '
            f'viewBox="0 0 {SOCIAL_WIDTH} {SOCIAL_HEIGHT}">\n'
            f"<!-- Made by tools/export_logo.py from branding/mark.svg. Do not edit by hand. -->\n"
            f'<rect width="{SOCIAL_WIDTH}" height="{SOCIAL_HEIGHT}" fill="{BACKGROUND}"/>\n'
            f"{inner}</svg>\n")


def write(path, text, written):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8", newline="\n")
    written.append(path)


def main(root):
    branding = root / "branding"
    masters = [branding / name for name in ("mark.svg", "mark-simple.svg", "mark-mono.svg")]
    problems = [problem for master in masters for problem in check_master(master)]
    if problems:
        print("\n".join(problems), file=sys.stderr)
        return EXIT_BAD_MASTER
    rasteriser = shutil.which(RASTERISER)
    if rasteriser is None:
        print(f"{RASTERISER} was not found. Install it (Windows: winget install linebender.resvg) "
              "and open a new terminal.", file=sys.stderr)
        return EXIT_NO_RASTERISER

    written = []
    res = root / "app/src/main/res"
    write(res / "drawable/ic_launcher_foreground.xml", vector_drawable(branding / "mark.svg"), written)
    write(res / "drawable/ic_launcher_monochrome.xml",
          vector_drawable(branding / "mark-mono.svg", monochrome=True), written)
    write(res / "mipmap-anydpi-v26/ic_launcher.xml", ADAPTIVE_ICON, written)
    write(res / "values/ic_launcher_background.xml", background_colour(BACKGROUND), written)
    write(root / "app/src/debug/res/values/ic_launcher_background.xml",
          background_colour(TEST_BUILD_BACKGROUND), written)

    name_group, name_width = name_outline(root / NAME_FONT)
    write(branding / "generated/lockup-light.svg",
          lockup(branding / "mark.svg", name_group, name_width, NAME_COLOUR_LIGHT), written)
    dark = lockup(branding / "mark.svg", name_group, name_width, NAME_COLOUR_DARK)
    write(branding / "generated/lockup-dark.svg", dark, written)

    preview_svg = branding / "generated/social-preview.svg"
    preview_png = preview_svg.with_suffix(".png")
    write(preview_svg, social_preview(dark), written)
    subprocess.run([rasteriser, str(preview_svg), str(preview_png)], check=True)
    written.append(preview_png)

    for path in written:
        print(f"wrote {path.relative_to(root).as_posix()}")
    return EXIT_OK


if __name__ == "__main__":
    sys.exit(main(pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve()))
