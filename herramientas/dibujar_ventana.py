#!/usr/bin/env python3
"""Dibuja los marcos de la ventana de diálogo. Para cambiar sus colores, edita COLORES y vuelve a correrlo:

    python3 herramientas/dibujar_ventana.py

Cada marco es una imagen chica que el juego estira por el centro sin deformar las orillas.
"""
import json
from pathlib import Path
from PIL import Image

DESTINO = Path(__file__).parent.parent / "src/main/resources/assets/rebalia_mod/textures/gui/sprites/dialogo"
LADO = 16
ORILLA = 5

# Contorno de afuera, línea de adentro, y relleno arriba y abajo.
COLORES = {
    "panel": ("#0d0a08f0", "#a5783cff", "#2a211aee", "#1c1611ee"),
    "retrato": ("#0d0a08ff", "#6b4e29ff", "#4a5a5cff", "#2f3a3dff"),
    "opcion": ("#0d0a08d8", "#4c3a26ff", "#231b15e0", "#1a1410e0"),
    "opcion_elegida": ("#0d0a08f0", "#e0b05cff", "#4a3823f0", "#37291af0"),
    "opcion_bloqueada": ("#0d0a08b0", "#2f2821c0", "#17120fc0", "#120e0cc0"),
}


def color(texto):
    return tuple(int(texto[i:i + 2], 16) for i in (1, 3, 5, 7))


def marco(contorno, linea, arriba, abajo):
    imagen = Image.new("RGBA", (LADO, LADO))
    for y in range(LADO):
        for x in range(LADO):
            borde = min(x, y, LADO - 1 - x, LADO - 1 - y)
            esquina = min(x, LADO - 1 - x) + min(y, LADO - 1 - y)
            if esquina == 0:
                continue
            if borde == 0 or esquina == 2 and borde == 1:
                imagen.putpixel((x, y), color(contorno))
            elif borde == 1 or esquina == 4 and borde == 2:
                imagen.putpixel((x, y), color(linea))
            else:
                imagen.putpixel((x, y), color(arriba if y < LADO - ORILLA else abajo))
    return imagen


DESTINO.mkdir(parents=True, exist_ok=True)
for nombre, colores in COLORES.items():
    marco(*colores).save(DESTINO / f"{nombre}.png")
    estirar = {"gui": {"scaling": {"type": "nine_slice", "width": LADO, "height": LADO, "border": ORILLA}}}
    (DESTINO / f"{nombre}.png.mcmeta").write_text(json.dumps(estirar, indent=2) + "\n")
