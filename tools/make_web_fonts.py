#!/usr/bin/env python3
"""Session 24: subset Android's own fonts for the Kotlin/Wasm web build, so its text looks like the phone's.

Skia in the browser has no system fonts, so the web edition ships the fonts Android renders Froddom with:
Roboto (the default UI face; Android's variable font, cut into static weights), Noto Serif (`MedievalFont` =
FontFamily.Serif), and the Noto Sans Symbols / Noto Color Emoji fallbacks for the HUD glyphs (◆ ✦ ★ 🔍 ⚱ ...).

Text faces keep Latin (Basic, Latin-1, Extended-A/B), General Punctuation and every non-ASCII character found in
shared/src/commonMain (hero names are typed by players, so Latin coverage matters). Symbol and emoji fonts keep only the
characters the code uses. Output: shared/src/wasmJsMain/composeResources/files/fonts/*.ttf (loaded by WebFonts.kt).

Usage (needs fontTools; no pip in the sandbox: unzip the py3-none-any wheel and point PYTHONPATH at it):
  python3 tools/make_web_fonts.py [SRC_DIR]
SRC_DIR holds the fonts from an Android 15+ image (`adb pull /system/fonts/<name>`); without it they are pulled from
emulator-5554 into a temp dir.
"""
import pathlib
import re
import subprocess
import sys
import tempfile

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

ROOT = pathlib.Path(__file__).resolve().parent.parent
CODE = ROOT / "shared/src/commonMain/kotlin"
OUT = ROOT / "shared/src/wasmJsMain/composeResources/files/fonts"

SOURCES = [
  "Roboto-Regular.ttf", "NotoSerif-Regular.ttf", "NotoSerif-Bold.ttf", "NotoSerif-Italic.ttf", "NotoSerif-BoldItalic.ttf",
  "NotoSansSymbols-Regular-Subsetted.ttf", "NotoSansSymbols-Regular-Subsetted2.ttf", "NotoColorEmoji.ttf",
]
# (output name, wght, ital): the weights Compose asks for (Material's Normal / Medium, the game's Bold / Black).
ROBOTO = [("roboto-400", 400, 0), ("roboto-500", 500, 0), ("roboto-700", 700, 0), ("roboto-900", 900, 0),
          ("roboto-400-italic", 400, 1), ("roboto-700-italic", 700, 1)]
SERIF = {"NotoSerif-Regular.ttf": "notoserif-400", "NotoSerif-Bold.ttf": "notoserif-700",
         "NotoSerif-Italic.ttf": "notoserif-400-italic", "NotoSerif-BoldItalic.ttf": "notoserif-700-italic"}
SYMBOLS = {"NotoSansSymbols-Regular-Subsetted.ttf": "notosanssymbols", "NotoSansSymbols-Regular-Subsetted2.ttf": "notosanssymbols2",
           "NotoColorEmoji.ttf": "notocoloremoji"}

LATIN = set(range(0x20, 0x7F)) | set(range(0xA0, 0x250)) | set(range(0x2000, 0x2070)) | {0x20AC, 0x2122, 0xFFFD}


def used_codepoints() -> set[int]:
  cps: set[int] = set()
  for f in CODE.rglob("*.kt"):
    text = f.read_text(encoding="utf-8")
    cps |= {ord(c) for c in text if ord(c) > 0x7E}
    # \\uXXXX escapes in string literals
    cps |= {int(h, 16) for h in re.findall(r"\\u([0-9A-Fa-f]{4})", text)}
  return cps | {0xFE0F, 0x200D}


def cut(font: TTFont, cps: set[int], out: pathlib.Path) -> None:
  opts = subset.Options()
  opts.layout_features = ["*"]
  opts.name_IDs = ["*"]
  opts.notdef_outline = True
  opts.glyph_names = False
  opts.hinting = True
  s = subset.Subsetter(opts)
  s.populate(unicodes=sorted(cps))
  s.subset(font)
  font.save(out)
  print(f"  {out.name}: {out.stat().st_size // 1024} KB")


def main() -> None:
  if len(sys.argv) > 1:
    src = pathlib.Path(sys.argv[1])
  else:
    src = pathlib.Path(tempfile.mkdtemp())
    for name in SOURCES:
      subprocess.run(["adb", "-s", "emulator-5554", "pull", f"/system/fonts/{name}", str(src)], check=True, capture_output=True)
  OUT.mkdir(parents=True, exist_ok=True)
  for old in OUT.glob("*.ttf"):
    old.unlink()
  used = used_codepoints()
  text = LATIN | used
  print(f"{len(used)} non-ASCII code points in the shared code")
  for name, wght, ital in ROBOTO:
    font = instancer.instantiateVariableFont(TTFont(src / "Roboto-Regular.ttf"), {"wght": wght, "wdth": 100, "ital": ital})
    cut(font, text, OUT / f"{name}.ttf")
  for file, name in SERIF.items():
    cut(TTFont(src / file), text, OUT / f"{name}.ttf")
  for file, name in SYMBOLS.items():
    cut(TTFont(src / file), used, OUT / f"{name}.ttf")


if __name__ == "__main__":
  main()
