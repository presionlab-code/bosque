"""Dibuja desde cero el paisaje de Bosque: cielo, sol, montañas y pinos. Uso: paisaje.py CARPETA_DRAWABLE   (numpy y Pillow)"""
import sys, numpy as np
from PIL import Image, ImageDraw
W, H, E = 1440, 3120, 2; az = np.random.default_rng(29)
hexa = lambda s: tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))
def ruido(n, pasos, caida):
    y = np.zeros(n); x = np.arange(n)
    for i in range(pasos): k = 3 * 2 ** i + 1; y += np.interp(x, np.linspace(0, n, k), az.uniform(-1, 1, k)) * caida ** i
    return y
def monte(picos, tosco, base):
    x = np.arange(W * E) / E; y = np.full(W * E, base, float)
    for cx, cy, an in picos: y = np.minimum(y, cy + np.abs(x - cx) * (base - cy) / an)
    return y + ruido(W * E, 8, .6) * tosco
def pinta(d, y, color): d.polygon([(0, H * E)] + [(i, v * E) for i, v in enumerate(y)][::3] + [(W * E, H * E)], fill=color)
def pino(d, x, pie, alto, color):
    d.rectangle([(x - alto * .012) * E, (pie - alto * .2) * E, (x + alto * .012) * E, (pie + 12) * E], fill=color); n = max(6, int(alto / 17)); iz, de = [], []
    for i in range(n):
        t = i / n; y = pie - alto + alto * .93 * t; a = alto * .215 * (t ** .85) + alto * .012
        for l, s in ((iz, -1), (de, 1)): b = a * az.uniform(.78, 1.12); l += [(x + s * b * .34, y), (x + s * b, y + alto / n * az.uniform(1.0, 1.45))]
    d.polygon([((q[0]) * E, q[1] * E) for q in [(x, pie - alto * 1.03)] + de + iz[::-1]], fill=color)
def bosque(d, y, color, alto, cada):
    x = -20.0
    while x < W + 20: h = alto * az.uniform(.6, 1.2); pino(d, x, y[int(np.clip(x * E, 0, W * E - 1))] + h * .12, h, color); x += cada * az.uniform(.5, 1.5)
g = np.linspace(0, 1, H)[:, None]; cielo = np.array(hexa('FFDDB8')) * (1 - g) + np.array(hexa('FFCFA2')) * g
fondo = Image.fromarray(np.broadcast_to(cielo[:, None], (H, W, 3)).round().astype('uint8')).convert('RGBA')
sol = Image.new('L', (W * E, H * E), 0); ImageDraw.Draw(sol).ellipse([(820) * E, 1130 * E, 1240 * E, 1550 * E], fill=255); sol = sol.resize((W, H), Image.LANCZOS)
fondo.paste(Image.new('RGBA', (W, H), hexa('FFB07A') + (255,)), (0, 0), sol)
f = Image.new('RGBA', (W * E, H * E), hexa('5A0A2C') + (0,)); d = ImageDraw.Draw(f); x = np.arange(W * E) / E
pinta(d, monte([(1010, 1450, 640), (300, 1610, 620)], 26, 1960), hexa('FF8142')); pinta(d, monte([(420, 1560, 560), (1330, 1640, 480)], 30, 2010), hexa('FF5F31'))
c = 1905 + 60 * np.sin(x / 260) + ruido(W * E, 7, .5) * 26; pinta(d, c, hexa('F03A2E')); bosque(d, c, hexa('F03A2E'), 60, 22)
c = 2075 - .09 * x + 45 * np.sin(x / 330 + 2) + ruido(W * E, 6, .5) * 20; pinta(d, c, hexa('BE1535')); bosque(d, c, hexa('BE1535'), 130, 38)
c = 2130 + .13 * x + 40 * np.sin(x / 280 + 4) + ruido(W * E, 6, .5) * 18; pinta(d, c, hexa('8A0A35')); bosque(d, c, hexa('8A0A35'), 210, 62)
c = 2440 - .11 * x + 40 * np.sin(x / 300 + 1) + ruido(W * E, 6, .5) * 14; pinta(d, c, hexa('5A0A2F')); bosque(d, c, hexa('5A0A2F'), 330, 105)
c = 2690 + 40 * np.sin(x / 250) + ruido(W * E, 6, .5) * 12; bosque(d, c, hexa('2F1028'), 560, 210); pinta(d, c, hexa('2F1028'))
f = f.resize((W, H), Image.LANCZOS); f.save(f'{sys.argv[1]}/paisaje_frente.webp', quality=90, method=5); fondo.alpha_composite(f); fondo.convert('RGB').save(f'{sys.argv[1]}/paisaje.webp', quality=92, method=5)
