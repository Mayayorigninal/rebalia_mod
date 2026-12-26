#!/usr/bin/env python3
"""Dibuja las cuatro monedas, el cajero y el buzón. Son provisionales: aún no tienen nombre ni diseño.

    python3 herramientas/dibujar_monedas.py

Cada moneda se distingue también por su forma, no solo por su color: con agujero, lisa, de ocho lados y con estrella.
"""
from pathlib import Path
from PIL import Image

DESTINO = Path(__file__).parent.parent / "src/main/resources/assets/rebalia_mod/textures"

# Contorno, sombra, base, luz y brillo.
COLORES = {
    "moneda_t1": ("#4a2413", "#8a4a28", "#b8693c", "#d98d58", "#f3bd8c"),
    "moneda_t2": ("#3a4048", "#79838f", "#a9b3bd", "#ccd5dc", "#f4f8fb"),
    "moneda_t3": ("#5c3a08", "#b57a14", "#e3a92b", "#f7d154", "#fff3b0"),
    "moneda_t4": ("#1c1240", "#4b34a0", "#7a5bd6", "#a78bf0", "#e6dcff"),
}
ESTRELLA = ["...##...", "...##...", "########", ".######.", "..####..", ".######.", ".##..##.", ".#....#."]


def color(texto):
    return tuple(int(texto[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def dentro(nombre, x, y):
    """Si ese punto es de la moneda. El centro está entre los cuatro puntos de en medio."""
    dx, dy = abs(x - 7.5), abs(y - 7.5)
    if nombre == "moneda_t1":
        return 1.6 < (dx * dx + dy * dy) ** 0.5 < 5.6
    if nombre == "moneda_t2":
        return (dx * dx + dy * dy) ** 0.5 < 6.4
    if nombre == "moneda_t3":
        return max(dx, dy) < 6.6 and dx + dy < 9.5
    return (dx * dx + dy * dy) ** 0.5 < 7.6


def moneda(nombre):
    contorno, sombra, base, luz, brillo = map(color, COLORES[nombre])
    imagen = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            if not dentro(nombre, x, y):
                continue
            if not all(dentro(nombre, x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                tono = contorno
            elif not all(dentro(nombre, x + a, y + b) for a, b in ((2, 0), (-2, 0), (0, 2), (0, -2))):
                tono = luz if x + y < 15 else sombra
            else:
                tono = base
            imagen.putpixel((x, y), tono)
    if nombre == "moneda_t2":
        for y in range(5, 11):
            imagen.putpixel((7, y), luz)
            imagen.putpixel((8, y), sombra)
    elif nombre == "moneda_t3":
        for x, y in ((7, 4), (8, 4), (6, 5), (9, 5), (5, 6), (10, 6), (4, 7), (11, 7), (4, 8), (11, 8), (5, 9), (10, 9), (6, 10),
                     (9, 10), (7, 11), (8, 11)):
            imagen.putpixel((x, y), luz if x + y < 15 else sombra)
    elif nombre == "moneda_t4":
        for y, fila in enumerate(ESTRELLA):
            for x, letra in enumerate(fila):
                if letra == "#":
                    imagen.putpixel((x + 4, y + 4), brillo if x + y < 7 else luz)
    if nombre != "moneda_t1":
        imagen.putpixel((5, 3 if nombre == "moneda_t4" else 4), brillo)
    return imagen


def caja(fondo, luz, sombra, borde):
    """Una lámina de metal con remaches."""
    imagen = Image.new("RGBA", (16, 16), color(fondo))
    for i in range(16):
        imagen.putpixel((i, 0), color(luz))
        imagen.putpixel((0, i), color(luz))
        imagen.putpixel((i, 15), color(sombra))
        imagen.putpixel((15, i), color(sombra))
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        imagen.putpixel((x, y), color(borde))
    return imagen


def rellenar(imagen, x1, y1, x2, y2, tono):
    for y in range(y1, y2 + 1):
        for x in range(x1, x2 + 1):
            imagen.putpixel((x, y), color(tono))


def cajero():
    metal = ("#5b6470", "#7d8894", "#3d444d", "#2c3138")
    lado = caja(*metal)
    rellenar(lado, 4, 6, 11, 6, "#3d444d")
    rellenar(lado, 4, 9, 11, 9, "#3d444d")
    arriba = caja(*metal)
    rellenar(arriba, 5, 5, 10, 10, "#4c545f")
    frente = caja(*metal)
    # La pantalla, con una moneda.
    rellenar(frente, 3, 2, 12, 8, "#1d2126")
    rellenar(frente, 4, 3, 11, 7, "#1f4a44")
    rellenar(frente, 7, 4, 8, 6, "#f7d154")
    rellenar(frente, 6, 5, 9, 5, "#f7d154")
    frente.putpixel((4, 3), color("#4f938a"))
    # Las teclas y la ranura.
    for x in (3, 5, 7):
        frente.putpixel((x, 10), color("#cdd5dc"))
        frente.putpixel((x, 12), color("#cdd5dc"))
    rellenar(frente, 9, 10, 12, 12, "#2c3138")
    rellenar(frente, 10, 11, 11, 11, "#e3a92b")
    return {"cajero_frente": frente, "cajero_lado": lado, "cajero_arriba": arriba}


def buzon():
    rojo = ("#a83a32", "#cf5a4c", "#6f221d", "#4d1613")
    lado = caja(*rojo)
    for y in (1, 8):
        rellenar(lado, 1, y, 14, y, "#cf5a4c")
    rellenar(lado, 1, 7, 14, 7, "#6f221d")
    # Arriba, la puerta con su manija; abajo, la parte de atrás. En la esquina, el color de la banderita.
    frente = caja(*rojo)
    rellenar(frente, 4, 0, 11, 15, "#a83a32")
    rellenar(frente, 5, 2, 10, 6, "#b9463c")
    rellenar(frente, 5, 6, 10, 6, "#6f221d")
    rellenar(frente, 6, 3, 9, 4, "#f4ead2")
    rellenar(frente, 7, 4, 8, 4, "#c4b190")
    rellenar(frente, 7, 5, 8, 5, "#2c3138")
    rellenar(frente, 0, 0, 2, 5, "#f7d154")
    return {"buzon_lado": lado, "buzon_frente": frente}


for nombre in COLORES:
    (DESTINO / "item").mkdir(parents=True, exist_ok=True)
    moneda(nombre).save(DESTINO / f"item/{nombre}.png")
(DESTINO / "block").mkdir(parents=True, exist_ok=True)
for nombre, imagen in (cajero() | buzon()).items():
    imagen.save(DESTINO / f"block/{nombre}.png")
