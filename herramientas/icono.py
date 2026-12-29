"""El ícono de Bosque: el ciervo en relieve frente al sol. Todo dibujado aquí, sin imágenes ajenas. Uso: icono.py CARPETA [todo]   (con «todo» saca también las capas para Android)"""
import sys, os, numpy as np
from PIL import Image, ImageDraw, ImageFilter
D = sys.argv[1]; V = sys.argv[2] if len(sys.argv) > 2 else 'a'; os.makedirs(D, exist_ok=True)
N = 2160; E = N / 108                                             # se dibuja grande y se reduce: bordes finos
hexa = lambda h: np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], float)
def bez(p, n=90):
    t = np.linspace(0, 1, n)[:, None]; a, b, c, d = map(np.array, p); return (1 - t) ** 3 * a + 3 * (1 - t) ** 2 * t * b + 3 * (1 - t) * t * t * c + t ** 3 * d
def nueva(): return Image.new('L', (N, N), 0)
def forma(im, tramos):
    q = np.vstack([bez(x) for x in tramos]) * E; ImageDraw.Draw(im).polygon([tuple(x) for x in q], fill=255)
def rama(im, p, r0, r1):                                           # un trazo que se afina hacia la punta
    q = bez(p, 500); d = ImageDraw.Draw(im)
    for i, (x, y) in enumerate(q): r = (r0 + (r1 - r0) * (i / 499) ** .9) * E; d.ellipse((x * E - r, y * E - r, x * E + r, y * E + r), fill=255)
esp = lambda tr: [[(108 - x, y) for x, y in p] for p in tr]
def suave(m, r): return np.asarray(Image.fromarray(m.astype('uint8')).filter(ImageFilter.GaussianBlur(r * E)), float) / 255
def relieve(m, alto):                                              # el volumen: sube desde el borde hacia el centro de cada pieza
    q = 3; n = N // q; s = Image.fromarray(m.astype('uint8')).resize((n, n), Image.BOX); h = np.zeros((n, n))
    for r, p in ((.35, .12), (.7, .18), (1.4, .30), (2.8, .40)): h += p * np.clip(np.asarray(s.convert('F').resize((n, n)) if False else s.filter(ImageFilter.GaussianBlur(r * E / q)), float) / 255 * 2 - 1, 0, 1)
    f = Image.fromarray(h.astype('float32'), 'F'); k = np.ones(9) / 9
    for eje in (0, 1, 0, 1): h = np.apply_along_axis(lambda v: np.convolve(v, k, 'same'), eje, h)
    h = np.asarray(Image.fromarray(h.astype('float32'), 'F').resize((N, N), Image.BICUBIC), float)
    gy, gx = np.gradient(h * alto * E); n = np.sqrt(gx * gx + gy * gy + 1); return h, -gx / n, -gy / n, 1 / n
Y = np.linspace(0, 1, N)[:, None]
def degrada(*c):
    o = [a for a, _ in c]; k = np.array([hexa(b) for _, b in c]); return np.stack([np.interp(Y[:, 0], o, k[:, i]) for i in range(3)], -1)[:, None, :].repeat(N, 1)
def pega(f, c, a): return f * (1 - a[..., None]) + c * a[..., None]
def sombra(f, m, dy, r, fuerza, color='#3A0620'): k = int(dy * E); s = np.pad(suave(m, r), ((k, 0), (0, 0)), mode='constant')[:N]; return pega(f, hexa(color)[None, None], s * fuerza)
def pieza(f, m, color, alto=2.6, brillo=.55, filo=.30, luz=(-.30, -.78)):
    M = np.asarray(m, float); h, nx, ny, nz = relieve(M, alto); lx, ly = luz; lz = np.sqrt(1 - lx * lx - ly * ly)
    d = np.clip(nx * lx + ny * ly + nz * lz, 0, 1); base = lz; tono = 1 + (d - base) * .95; c = color * tono[..., None]
    hy = ly / 1.35; hx = lx / 1.35; hz = np.sqrt(1 - hx * hx - hy * hy); e = np.clip(nx * hx + ny * hy + nz * hz, 0, 1) ** 34
    c = c + (255 - c) * (e * brillo)[..., None] * np.array([1, .80, .70]); borde = np.clip(1 - h * 5, 0, 1) * (ny > .12); c = c + (hexa('#FF7A45') - c) * (borde * filo)[..., None]   # la luz del sol se cuela por debajo
    return pega(f, np.clip(c, 0, 255), M / 255)
# ── Cielo y sol ──
X = np.linspace(0, 1, N)[None, :]; cielo = degrada((.16, '#FFE9CF'), (.5, '#FFD0A0'), (.84, '#FFA468')); luz = np.exp(-(((X - .5) / .42) ** 2 + ((Y - .47) / .42) ** 2)); cielo = cielo + (hexa('#FFF1DC') - cielo) * (luz * .45)[..., None]
sol = nueva(); ImageDraw.Draw(sol).ellipse([v * E for v in (54 - 26, 51.5 - 26, 54 + 26, 51.5 + 26)], fill=255); so = np.asarray(sol.filter(ImageFilter.GaussianBlur(.055 * E)), float)
f = sombra(cielo, so, 1.6, 2.4, .26, '#B02A10'); cs = degrada((.24, '#FF9A52'), (.48, '#FB5F35'), (.72, '#DB2530')); f = pega(f, cs, so / 255)
r = np.sqrt(((X - .5) * 108) ** 2 + ((Y - 51.5 / 108) * 108) ** 2); aro = np.clip(1 - np.abs(r - 25.3) / .8, 0, 1) * np.clip((.50 - Y) / .24, 0, 1); f = f + (hexa('#FFE2BE') - f) * (aro * .75)[..., None]
r2 = np.sqrt(((X - .5) * 108) ** 2 + ((Y - 38 / 108) * 108) ** 2); f = f + (hexa('#FFC98A') - f) * (np.exp(-(r2 / 13) ** 2) * .32 * (so / 255))[..., None]
fondo = np.clip(f, 0, 255)
# ── Ciervo ──
cu = nueva(); L = [([(50.6, 53), (46.5, 49.5), (40.6, 47.5), (38.6, 40.5)], 1.95, 1.75), ([(38.6, 40.5), (37.2, 35.8), (38.2, 31.6), (40.6, 27.8)], 1.75, .75), ([(41.2, 46.4), (36.0, 45.4), (31.9, 42.2), (30.8, 36.6)], 1.4, .7), ([(38.3, 38.6), (35.4, 36.2), (33.9, 33.0), (34.6, 28.8)], 1.5, .7), ([(43.9, 48.4), (45.3, 45.6), (45.7, 42.6), (44.7, 38.6)], 1.25, .7)]
for p, a, b in L: rama(cu, p, a, b); rama(cu, esp([p])[0], a, b)
def par(im, tr): forma(im, tr); forma(im, esp(tr))
ore = nueva(); par(ore, [[(48.5, 56.5), (45.5, 53.0), (40.0, 51.2), (34.6, 53.2)], [(34.6, 53.2), (36.4, 58.6), (42.0, 61.4), (48.6, 60.8)]])
den = nueva(); par(den, [[(46.4, 57.0), (44.0, 54.8), (40.8, 53.9), (37.4, 54.6)], [(37.4, 54.6), (39.4, 57.6), (42.8, 59.2), (46.6, 59.0)]])
cab = nueva(); mitad = [[(54, 51.0), (50.9, 51.0), (48.3, 53.0), (47.6, 56.8)], [(47.6, 56.8), (47.0, 60.6), (48.4, 65.0), (49.7, 69.2)], [(49.7, 69.2), (50.4, 71.6), (49.9, 74.0), (50.3, 75.8)], [(50.3, 75.8), (50.8, 78.0), (52.4, 78.9), (54, 78.9)]]
q = mitad + [[(108 - x, y) for x, y in p[::-1]] for p in mitad[::-1]]; forma(cab, q)
cue = nueva(); lado = [[(48.6, 60), (48.4, 70), (46.4, 77), (43.2, 84)], [(43.2, 84), (40.6, 90), (38.8, 99), (38.2, 110)]]; ab = [[(38.2, 110), (45, 110), (63, 110), (69.8, 110)]]
forma(cue, lado + ab + [[(108 - x, y) for x, y in p[::-1]] for p in lado[::-1]])
A = lambda i: np.asarray(i.filter(ImageFilter.GaussianBlur(.055 * E)), float)
def ciervo(f):
    todo = np.maximum.reduce([A(cu), A(ore), A(cab), A(cue)]); f = sombra(f, todo, 1.1, 1.5, .42); f = sombra(f, todo, .35, .45, .30)
    f = pieza(f, cue, degrada((.55, '#7E1838'), (.72, '#58112F'), (.86, '#350B27')), 3.4, .28)
    f = pieza(f, cu, degrada((.24, '#6B2A49'), (.42, '#43142F'), (.52, '#2C0B22')), 1.9, .62)
    m = A(ore); f = sombra(f, m, .7, .9, .40, '#1C0414'); f = pieza(f, ore, degrada((.47, '#5A1F3E'), (.58, '#2C0B22')), 1.8, .45); f = pieza(f, den, degrada((.49, '#B23A45'), (.56, '#7E1838')), .6, .1)
    m = A(cab); f = sombra(f, m, 1.0, 1.3, .62, '#1C0414'); f = pieza(f, cab, degrada((.46, '#6B2A49'), (.58, '#3E122D'), (.73, '#240A1C')), 3.2, .34, .16)
    return f, todo
f, todo = ciervo(fondo); f = np.clip(f, 0, 255)
fin = lambda a, n, modo='RGB': Image.fromarray(a.astype('uint8'), modo).resize((n, n), Image.LANCZOS)
fin(f, 1080).save(f'{D}/entero.png'); fin(fondo, 1080).save(f'{D}/fondo.png')
# como se ve: el centro de 72, con la esquina continua de los demás
c = Image.fromarray(f.astype('uint8')).crop((360, 360, 1800, 1800)).resize((1024, 1024), Image.LANCZOS); g = np.linspace(-1, 1, 4096); s = (np.abs(g)[None] ** 5 + np.abs(g)[:, None] ** 5 <= 1); a = Image.fromarray((s * 255).astype('uint8')).resize((1024, 1024), Image.LANCZOS); c.putalpha(a); c.save(f'{D}/visto.png')
# el ciervo aparte, con su sombra, para que Android lo pueda mover sobre el fondo: se despeja de dos fondos lisos
if V != 'todo': sys.exit()
n0, _ = ciervo(np.zeros((N, N, 3))); n1, _ = ciervo(np.full((N, N, 3), 255.)); al = np.clip(1 - (n1 - n0).mean(-1) / 255, 0, 1); rgb = np.where(al[..., None] > .002, n0 / np.maximum(al[..., None], .002), 0)
rgba = np.dstack([np.clip(rgb, 0, 255), al * 255]); pm = np.dstack([rgba[..., :3] * al[..., None], rgba[..., 3]]); im = [Image.fromarray(pm[..., i].astype('float32'), 'F').resize((1080, 1080), Image.LANCZOS) for i in range(4)]; k = np.stack([np.asarray(x) for x in im], -1); k[..., :3] = k[..., :3] / np.maximum(k[..., 3:], 1) * 255; Image.fromarray(np.clip(k, 0, 255).astype('uint8'), 'RGBA').save(f'{D}/ciervo.png')
