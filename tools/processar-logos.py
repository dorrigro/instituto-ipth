from pathlib import Path
from PIL import Image

base = Path(r"d:\Sistema\src\main\resources\static\img")
src = Image.open(base / "logo-ipth.png").convert("RGBA")
w, h = src.size
px = src.load()
max_a = 1
for y in range(h):
    for x in range(w):
        max_a = max(max_a, px[x, y][3])


def colorize(rgb):
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    op = out.load()
    tr, tg, tb = rgb
    for y in range(h):
        for x in range(w):
            _r, _g, _b, a = px[x, y]
            if a < 10:
                op[x, y] = (0, 0, 0, 0)
            else:
                na = min(255, int(round(a * 255.0 / max_a)))
                op[x, y] = (tr, tg, tb, na)
    return out


white = colorize((255, 255, 255))
beige = colorize((236, 220, 186))
white.save(base / "logo-ipth-white.png", "PNG", optimize=True)
beige.save(base / "logo-ipth-beige.png", "PNG", optimize=True)

# also boost original blue logo opacity for lilás
boosted = Image.new("RGBA", (w, h), (0, 0, 0, 0))
bp = boosted.load()
for y in range(h):
    for x in range(w):
        r, g, b, a = px[x, y]
        if a < 10:
            bp[x, y] = (0, 0, 0, 0)
        else:
            bp[x, y] = (r, g, b, min(255, int(round(a * 255.0 / max_a))))
boosted.save(base / "logo-ipth.png", "PNG", optimize=True)
print("max_a", max_a, "white max", white.getchannel("A").getextrema())
