"""Prende la pantalla del celular: pinta un cielo y unas aplicaciones donde el dibujo de Blockphone la trae apagada.

Uso: python3 herramientas/prender_celular.py phone_body.png src/main/resources/assets/rebalia_mod/textures/item/celular.png
"""
import sys

from PIL import Image

ARRIBA, ABAJO = (58, 110, 165), (155, 93, 229)
APLICACIONES = [(52, 199, 89), (255, 149, 0), (10, 132, 255), (255, 204, 0), (255, 59, 48), (142, 142, 147)]


def main(entrada, salida):
    # A 32 puntos, para que quepan las aplicaciones. Lo demás queda igual, al doble.
    dibujo = Image.open(entrada).convert("RGBA").resize((32, 32), Image.NEAREST)
    for y in range(16):
        color = tuple(round(a + (b - a) * y / 15) for a, b in zip(ARRIBA, ABAJO))
        for x in range(16):
            dibujo.putpixel((x, 16 + y), color + (255,))
    for i, color in enumerate(APLICACIONES):
        x, y = 2 + i % 3 * 5, 18 + i // 3 * 3
        for a in range(2):
            for b in range(2):
                dibujo.putpixel((x + a, y + b), color + (255,))
    for x in range(5, 11):
        dibujo.putpixel((x, 30), (255, 255, 255, 255))
    dibujo.save(salida)


main(*sys.argv[1:])
