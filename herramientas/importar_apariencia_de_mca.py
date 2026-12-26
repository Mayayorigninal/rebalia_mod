#!/usr/bin/env python3
"""Copia las texturas de apariencia de MCA Reborn, con nombres en español, y anota cada una en procedencia.csv.

Uso: python3 herramientas/importar_apariencia_de_mca.py <carpeta de minecraft-comes-alive>
Necesita Pillow.

Las imágenes se copian byte por byte. Se puede repetir con una versión más nueva de MCA:
las filas y los archivos anteriores se reemplazan.
"""
import datetime
import json
import pathlib
import re
import shutil
import subprocess
import sys

from PIL import Image

RAIZ = pathlib.Path(__file__).resolve().parent.parent
RECURSOS = 'common/src/main/resources/'
DESTINO = 'src/main/resources/assets/rebalia_mod/textures/apariencia/'
INDICE = 'src/main/resources/assets/rebalia_mod/apariencia/'
PROYECTO = 'Minecraft Comes Alive Reborn'

GENERO = {'female': 'mujer', 'male': 'hombre', 'neutral': 'unisex'}
OFICIO = {
    'archer': 'arquero', 'armorer': 'armero', 'baby': 'bebe', 'baker': 'panadero', 'butcher': 'carnicero',
    'cartographer': 'cartografo', 'child': 'nino', 'cleric': 'clerigo', 'cultist': 'cultista',
    'farmer': 'granjero', 'fisherman': 'pescador', 'fletcher': 'flechero', 'guard': 'guardia',
    'leatherworker': 'peletero', 'librarian': 'bibliotecario', 'mason': 'albanil', 'miner': 'minero',
    'nitwit': 'ocioso', 'none': 'civil', 'shepherd': 'pastor', 'toddler': 'pequeno',
    'toolsmith': 'herrero', 'weaponsmith': 'espadero',
}
CAPA = {'base': 'base', 'back': 'atras', 'bangs': 'flequillo', 'front': 'frente', 'extra': 'extra'}


def numero(nombre):
    return {'14_test': '20', '15_test': '15'}.get(nombre, nombre.replace('_classic', '_clasica'))


def nombre_nuevo(ruta):
    """'skins/clothing/normal/female/baker/0.png' -> 'ropa/mujer/panadero/0.png'; None si no se usa."""
    partes = ruta[:-len('.png')].split('/')
    match partes:
        case ['skins', 'clothing', 'normal', genero, oficio, n]:
            return f'ropa/{GENERO[genero]}/{OFICIO[oficio]}/{n}.png'
        case ['skins', 'hair', genero, n]:
            return f'peinado/{GENERO[genero]}/{n}.png'
        case ['skins', 'layered_hair', capa, n]:
            return f'pelo/{CAPA[capa]}/{numero(n)}.png'
        case ['skins', 'skin', genero, n]:
            return f'piel/{GENERO[genero]}/{numero(n)}.png'
        case ['skins', 'face', 'normal', 'blink']:
            return 'ojos/cerrados.png'
        case ['skins', 'face', 'normal', genero, n]:
            return f'ojos/{GENERO[genero]}_{n}.png'
        case ['skins', 'face', 'normal', n]:
            return f'ojos/{n}.png'
    return None


def orden(texto):
    return [int(p) if p.isdigit() else p for p in re.split(r'(\d+)', texto)]


def main():
    mca = pathlib.Path(sys.argv[1]).resolve()
    commit = subprocess.check_output(['git', '-C', str(mca), 'rev-parse', 'HEAD'], text=True).strip()
    hoy = datetime.date.today().isoformat()
    assets = mca / RECURSOS / 'assets/mca'
    shutil.rmtree(RAIZ / DESTINO, ignore_errors=True)

    filas, indice = [], []
    for original in sorted(assets.rglob('*.png')):
        relativo = original.relative_to(assets).as_posix()
        nuevo = nombre_nuevo(relativo)
        if nuevo is None:
            continue
        destino = RAIZ / DESTINO / nuevo
        destino.parent.mkdir(parents=True, exist_ok=True)
        if destino.exists():
            raise SystemExit(f'Dos archivos de MCA terminan en {nuevo}')
        shutil.copyfile(original, destino)
        filas.append([DESTINO + nuevo, PROYECTO, 'GPL-3.0-only', f'{RECURSOS}assets/mca/{relativo}',
                      commit, hoy, 'Solo cambia el nombre'])
        indice.append(nuevo[:-len('.png')])

    estilos = []
    for genero in ('neutral', 'female', 'male'):
        ruta = f'{RECURSOS}data/mca/skins/hair_styles/{genero}.json'
        for estilo in json.loads((mca / ruta).read_text()).values():
            capas = []
            for capa, nueva in CAPA.items():
                textura = estilo.get(capa)
                if textura:
                    capas.append(nombre_nuevo(textura.split(':')[1])[:-len('.png')])
            estilos.append(GENERO[genero] + ' ' + ' '.join(capas))

    carpeta = RAIZ / INDICE
    shutil.rmtree(carpeta, ignore_errors=True)
    carpeta.mkdir(parents=True, exist_ok=True)
    (carpeta / 'indice.txt').write_text('\n'.join(sorted(indice, key=orden)) + '\n')
    (carpeta / 'peinados.txt').write_text('\n'.join(estilos) + '\n')
    filas.append([INDICE + 'peinados.txt', PROYECTO, 'GPL-3.0-only',
                  f'{RECURSOS}data/mca/skins/hair_styles/*.json', commit, hoy,
                  'Convertido a una línea por peinado, con los nombres en español'])

    # La paleta de piel pasa a texto para que el servidor la lea sin abrir imágenes.
    ruta = f'{RECURSOS}assets/mca/textures/colormap/villager_skin.png'
    imagen = Image.open(mca / ruta).convert('RGB')
    lineas = (' '.join('%02x%02x%02x' % imagen.getpixel((x, y)) for x in range(imagen.width))
              for y in range(imagen.height))
    (carpeta / 'colores_piel.txt').write_text('\n'.join(lineas) + '\n')
    filas.append([INDICE + 'colores_piel.txt', PROYECTO, 'GPL-3.0-only', ruta, commit, hoy,
                  'Imagen convertida a texto, un color por pixel'])

    procedencia = RAIZ / 'procedencia.csv'
    lineas = procedencia.read_text().splitlines()
    se_quedan = [l for l in lineas if not l.startswith((DESTINO, INDICE))]
    procedencia.write_text('\n'.join(se_quedan + [';'.join(f) for f in filas]) + '\n')
    print(f'{len(filas)} archivos anotados, {len(estilos)} peinados')


if __name__ == '__main__':
    main()
