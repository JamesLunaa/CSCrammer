#!/usr/bin/env python3
"""Cut static Archivo instances from the variable font, for PDF embedding.

PDF writers (PDFBox in particular) don't apply variable-font axes, so print/PDF
export embeds these static files. Archivo has no Reserved Font Name (OFL), so
instances may keep the name. Requires fonttools: pip install fonttools
Usage: scripts/make-pdf-fonts.py
"""
from pathlib import Path
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

root = Path(__file__).resolve().parent.parent
res = root / "shared/src/commonMain/composeResources"
out = res / "files/pdf"
out.mkdir(parents=True, exist_ok=True)

FONTS = [
    # file name, wght, wdth, full name
    ("archivo_regular", 400, 100, "Archivo Regular"),
    ("archivo_bold", 700, 100, "Archivo Bold"),
    ("archivo_narrow_bold", 800, 68, "Archivo Narrow ExtraBold"),
]

for name, wght, wdth, full in FONTS:
    font = TTFont(res / "font/archivo.ttf")
    instantiateVariableFont(font, {"wght": wght, "wdth": wdth}, inplace=True)
    # The font's STAT table has no wdth 68 entry, so set the names by hand.
    family, style = full.rsplit(" ", 1)
    ps = full.replace(" ", "")
    table = font["name"]
    for rec in list(table.names):
        if rec.nameID in (1, 2, 4, 6, 16, 17):
            table.removeNames(nameID=rec.nameID)
    table.setName(family, 1, 3, 1, 0x409)
    table.setName(style if style in ("Regular", "Bold") else "Regular", 2, 3, 1, 0x409)
    table.setName(full, 4, 3, 1, 0x409)
    table.setName(ps, 6, 3, 1, 0x409)
    font.save(out / f"{name}.ttf")
    print(out / f"{name}.ttf")
