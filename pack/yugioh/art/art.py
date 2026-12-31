"""The pack's own artwork: the cards' pictures and the icon. usage: art.py ASSETS_ART_DIR RES_DIR (needs resvg_py, pillow)"""
import io
import math
import random
import sys
from pathlib import Path

import resvg_py
from PIL import Image

W, H = 900, 1200
GOLD, LIGHT, DEEP = "#F2C14E", "#FFF0BE", "#8A5A12"


def pt(cx, cy, r, deg):
    a = math.radians(deg)
    return cx + r * math.cos(a), cy + r * math.sin(a)


def svg(body, w=W, h=H):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}"><defs>'
            '<linearGradient id="sky" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#120A38"/><stop offset=".5" stop-color="#4B2FA8"/>'
            '<stop offset=".72" stop-color="#C75B8E"/><stop offset=".8" stop-color="#F7B267"/></linearGradient>'
            f'<linearGradient id="gold" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{LIGHT}"/><stop offset=".45" stop-color="{GOLD}"/><stop offset="1" stop-color="{DEEP}"/></linearGradient>'
            '<linearGradient id="stone" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#3B2A7D"/><stop offset="1" stop-color="#140B3A"/></linearGradient>'
            '<radialGradient id="halo"><stop offset="0" stop-color="#FFE9A8" stop-opacity=".9"/><stop offset=".35" stop-color="#FFC45E" stop-opacity=".4"/><stop offset="1" stop-color="#FFC45E" stop-opacity="0"/></radialGradient>'
            '<linearGradient id="floor" x1="0" y1="0" x2="0" y2="1"><stop offset=".6" stop-color="#0D0826" stop-opacity="0"/><stop offset="1" stop-color="#0D0826"/></linearGradient>'
            f'</defs>{body}</svg>')


# Signs cut in the slabs, round 0,0, about 150 wide: a sun over water, a spiral wind, a mountain with its star
def sun():
    s = f'<circle cy="-22" r="40" fill="url(#gold)"/>'
    for i in range(12):
        a, b = pt(0, -22, 54, i * 30), pt(0, -22, 82 if i % 2 else 70, i * 30)
        s += f'<path d="M{a[0]:.1f},{a[1]:.1f}L{b[0]:.1f},{b[1]:.1f}" stroke="{GOLD}" stroke-width="9" stroke-linecap="round"/>'
    for y in (84, 110):
        s += f'<path d="M-80,{y} q20,-22 40,0 t40,0 t40,0 t40,0" fill="none" stroke="{GOLD}" stroke-width="9" stroke-linecap="round"/>'
    return s


def wind():
    d = "M" + "L".join("%.1f,%.1f" % pt(0, 0, 10 + i * .92, i * 9 - 90) for i in range(86))
    return f'<path d="{d}" fill="none" stroke="{GOLD}" stroke-width="12" stroke-linecap="round" stroke-linejoin="round"/>'


def mountain():
    star = " ".join("%.1f,%.1f" % pt(0, -62, 34 if i % 2 == 0 else 12, i * 45 - 90) for i in range(8))
    return (f'<polygon points="{star}" fill="url(#gold)"/>'
            f'<path d="M-84,96 L-22,-6 L6,40 L30,8 L84,96 Z" fill="none" stroke="{GOLD}" stroke-width="11" stroke-linejoin="round"/>'
            f'<path d="M-40,96 L-10,50 L14,96" fill="none" stroke="{GOLD}" stroke-width="7" stroke-linejoin="round"/>')


def slab(sign, w=250, h=430):
    x, y = -w / 2, -h / 2
    def cut(i, c=34):  # a slab with its corners cut
        return (f"M{x + i + c},{y + i} H{-x - i - c} L{-x - i},{y + i + c} V{-y - i - c} L{-x - i - c},{-y - i} H{x + i + c} "
                f"L{x + i},{-y - i - c} V{y + i + c} Z")
    ticks = "".join(f'<path d="M{k * 26 - 65},{-y - 52} v{14 if k % 2 else 22}" stroke="{GOLD}" stroke-opacity=".7" stroke-width="6" stroke-linecap="round"/>'
                    for k in range(6))
    return (f'<path d="{cut(0)}" fill="url(#gold)"/><path d="{cut(9)}" fill="url(#stone)"/>'
            f'<path d="{cut(20, 28)}" fill="none" stroke="{GOLD}" stroke-opacity=".55" stroke-width="3"/>'
            f'<g transform="translate(0,-26)">{sign}</g>{ticks}')


def sacred():
    r = random.Random(3)
    b = '<rect width="900" height="1200" fill="url(#sky)"/>'
    b += "".join(f'<circle cx="{r.uniform(0, W):.0f}" cy="{r.uniform(0, 620):.0f}" r="{r.choice((1.6, 2.2, 3.4))}" fill="#FFF" fill-opacity="{r.uniform(.3, .95):.2f}"/>'
                 for _ in range(130))
    b += '<circle cx="450" cy="560" r="560" fill="url(#halo)"/>'
    rays = ""
    for i in range(24):
        p, q = pt(450, 560, 1300, i * 15), pt(450, 560, 1300, i * 15 + 5)
        rays += f"M450,560L{p[0]:.0f},{p[1]:.0f}L{q[0]:.0f},{q[1]:.0f}Z"
    b += f'<path d="{rays}" fill="#FFE9A8" fill-opacity=".08"/>'
    # a city of towers on the horizon, dunes before it
    x = -20
    while x < W:
        w, h = r.randint(34, 78), r.randint(60, 230)
        b += f'<rect x="{x}" y="{930 - h}" width="{w}" height="{h + 60}" fill="#2A1760"/>'
        b += "".join(f'<rect x="{x + 9 + 15 * i}" y="{944 - h + 24 * j}" width="7" height="11" fill="#FFD98A" fill-opacity=".8"/>'
                     for i in range((w - 12) // 15) for j in range(h // 26) if r.random() < .45)
        x += w + r.randint(0, 9)
    b += '<path d="M0,930 C220,870 380,960 560,925 S820,890 900,915 V1200 H0 Z" fill="#23124F"/><path d="M0,1010 C260,950 480,1050 900,985 V1200 H0 Z" fill="#150A36"/>'
    b += f'<g transform="translate(222,600) rotate(-13) scale(1.02)">{slab(wind())}</g><g transform="translate(678,600) rotate(13) scale(1.02)">{slab(mountain())}</g>'
    b += f'<g transform="translate(450,530) scale(1.3)">{slab(sun())}</g>'
    return svg(b + '<rect width="900" height="1200" fill="url(#floor)"/>')


def quad(ps, fill, extra=""):
    return f'<polygon points="{" ".join("%.1f,%.1f" % p for p in ps)}" fill="{fill}" {extra}/>'


def die(x, y, k, top, left, right, pips):
    """A die seen from above a corner; pips: (top, left, right)"""
    a, b = 104 * k, 60 * k
    e = 2 * b
    faces = (((x, y - e), (a, b), (-a, b), top), ((x - a, y - b), (a, b), (0, e), left), ((x, y), (a, -b), (0, e), right))
    spots = {1: [(.5, .5)], 2: [(.27, .27), (.73, .73)], 3: [(.25, .25), (.5, .5), (.75, .75)], 4: [(.27, .27), (.73, .27), (.27, .73), (.73, .73)],
             5: [(.25, .25), (.75, .25), (.5, .5), (.25, .75), (.75, .75)], 6: [(.27, .22), (.27, .5), (.27, .78), (.73, .22), (.73, .5), (.73, .78)]}
    o = ""
    for (px, py), u, v, fill in faces:
        o += quad([(px, py), (px + u[0], py + u[1]), (px + u[0] + v[0], py + u[1] + v[1]), (px + v[0], py + v[1])], fill,
                  f'stroke="{LIGHT}" stroke-width="{5 * k:.1f}" stroke-linejoin="round"')
    for (px, py), u, v, n in ((faces[0][0], faces[0][1], faces[0][2], pips[0]), (faces[1][0], faces[1][1], faces[1][2], pips[1]), (faces[2][0], faces[2][1], faces[2][2], pips[2])):
        for i, j in spots[n]:
            o += f'<g transform="matrix({u[0]:.2f},{u[1]:.2f},{v[0]:.2f},{v[1]:.2f},{px:.2f},{py:.2f})"><circle cx="{i}" cy="{j}" r=".1" fill="#FFF7DC"/></g>'
    return o


def board():
    """A path of raised tiles winding through the sky, two dice over it"""
    r = random.Random(9)
    b = ('<defs><linearGradient id="dawn" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#0B3B5E"/><stop offset=".55" stop-color="#1E8C93"/>'
         '<stop offset="1" stop-color="#0A2A3E"/></linearGradient></defs><rect width="900" height="1200" fill="url(#dawn)"/>')
    b += "".join(f'<circle cx="{r.uniform(0, W):.0f}" cy="{r.uniform(0, 700):.0f}" r="{r.choice((1.6, 2.4, 3.4))}" fill="#FFF" fill-opacity="{r.uniform(.25, .8):.2f}"/>' for _ in range(90))
    b += '<circle cx="470" cy="430" r="520" fill="url(#halo)"/>'
    path = [(0, 0), (1, 0), (2, 0), (2, 1), (2, 2), (1, 2), (0, 2), (0, 3), (0, 4), (1, 4), (2, 4), (3, 4), (4, 4), (4, 3), (4, 2), (4, 1), (4, 0), (3, 0)]
    colours = [("#E4574C", "#8E2A2C"), (GOLD, DEEP), ("#45B7A8", "#1B625F"), ("#6B63D6", "#332C80")]
    for n, (i, j) in sorted(enumerate(path), key=lambda t: t[1][0] + t[1][1]):
        x, y, a, h = 450 + (i - j) * 104, 560 + (i + j) * 60, 96, 40
        c, d = colours[n % 4]
        b += quad([(x - a, y), (x, y + a * .577), (x, y + a * .577 + h), (x - a, y + h)], d) + quad([(x + a, y), (x, y + a * .577), (x, y + a * .577 + h), (x + a, y + h)], d, 'fill-opacity=".8"')
        b += quad([(x, y - a * .577), (x + a, y), (x, y + a * .577), (x - a, y)], c, f'stroke="{LIGHT}" stroke-opacity=".7" stroke-width="4" stroke-linejoin="round"')
        if n % 4 == 1:
            star = [(x + p[0], y + p[1] * .577) for p in (pt(0, 0, 44 if k % 2 == 0 else 18, k * 36 - 90) for k in range(10))]
            b += quad(star, "#FFF7DC")
    b += die(330, 470, 1.35, "#F0695C", "#A52F35", "#C94743", (5, 3, 6)) + die(620, 330, 1.05, "#7F78EA", "#3A328F", "#554CB8", (2, 4, 1))
    return svg(b + '<rect width="900" height="1200" fill="url(#floor)"/>')


def arena():
    """A cup on a stand under the lights of a stadium"""
    r = random.Random(4)
    b = ('<defs><linearGradient id="night" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#2A0510"/><stop offset=".6" stop-color="#8E1B2B"/>'
         '<stop offset="1" stop-color="#1B0409"/></linearGradient><linearGradient id="beam" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FFF3C8" stop-opacity=".55"/>'
         '<stop offset="1" stop-color="#FFF3C8" stop-opacity="0"/></linearGradient></defs><rect width="900" height="1200" fill="url(#night)"/>')
    for row in range(9):  # the crowd
        y = 520 + row * 40
        for k in range(26):
            x = k * 37 + (row & 1) * 18 - 14 + r.uniform(-4, 4)
            b += f'<circle cx="{x:.0f}" cy="{y + abs(x - 450) * -.12:.0f}" r="{13 + row * .6:.1f}" fill="#{r.choice(("3D0A16", "520F1D", "300711", "64172A"))}"/>'
    for x, t in ((90, 470), (300, 330), (600, 570), (810, 430)):
        b += f'<path d="M{x - 16},40 L{x + 16},40 L{t + 170},1080 L{t - 170},1080 Z" fill="url(#beam)"/><circle cx="{x}" cy="40" r="22" fill="#FFF7DC"/>'
    b += '<circle cx="450" cy="500" r="470" fill="url(#halo)"/>'
    b += '<ellipse cx="450" cy="1010" rx="390" ry="92" fill="#1B0409"/><ellipse cx="450" cy="985" rx="390" ry="92" fill="#4A0E1B" stroke="url(#gold)" stroke-width="8"/>'
    b += '<path d="M330,900 H570 L600,985 H300 Z" fill="#23060D" stroke="url(#gold)" stroke-width="7" stroke-linejoin="round"/>'
    b += '<path d="M262,372 C120,360 130,610 350,622" fill="none" stroke="url(#gold)" stroke-width="30" stroke-linecap="round"/><path d="M638,372 C780,360 770,610 550,622" fill="none" stroke="url(#gold)" stroke-width="30" stroke-linecap="round"/>'
    b += '<path d="M240,320 H660 C660,560 590,690 490,722 V812 H560 V900 H340 V812 H410 V722 C310,690 240,560 240,320 Z" fill="url(#gold)"/>'
    b += f'<ellipse cx="450" cy="320" rx="210" ry="38" fill="{DEEP}" stroke="{LIGHT}" stroke-width="7"/><path d="M290,392 C300,530 340,620 392,660" fill="none" stroke="#FFF7DC" stroke-opacity=".65" stroke-width="16" stroke-linecap="round"/>'
    star = [pt(450, 510, 92 if k % 2 == 0 else 38, k * 36 - 90) for k in range(10)]
    b += quad(star, "#8E1B2B", f'stroke="{LIGHT}" stroke-width="6" stroke-linejoin="round"')
    for _ in range(90):
        x, y = r.uniform(0, W), r.uniform(60, 1150)
        b += f'<rect x="{x:.0f}" y="{y:.0f}" width="13" height="7" transform="rotate({r.uniform(0, 180):.0f} {x:.0f} {y:.0f})" fill="{r.choice((GOLD, LIGHT, "#E4574C", "#6B63D6"))}" fill-opacity=".85"/>'
    return svg(b + '<rect width="900" height="1200" fill="url(#floor)" fill-opacity=".6"/>')


def icon():  # adaptive icon foreground, 432 px, safe circle 264
    b = '<circle cx="216" cy="216" r="200" fill="url(#halo)" fill-opacity=".55"/>'
    b += f'<g transform="translate(160,224) rotate(-16) scale(.45)">{slab("")}</g><g transform="translate(272,224) rotate(16) scale(.45)">{slab("")}</g>'
    return svg(b + f'<g transform="translate(216,214) scale(.54)">{slab(sun())}</g>', 432, 432)


def png(s):
    return Image.open(io.BytesIO(bytes(resvg_py.svg_to_bytes(svg_string=s))))


if __name__ == "__main__":
    art, res = Path(sys.argv[1]), Path(sys.argv[2])
    for name, picture in (("sacred-cards", sacred), ("destiny-board-traveler", board), ("wct2006", arena)):
        png(picture()).convert("RGB").resize((750, 1000), Image.LANCZOS).save(art / f"{name}.webp", quality=90)
    # The rest: one of those three in other colours. With the boxes in the build only that of worldwide is seen.
    for name, picture, turn in (("reshef", sacred, 90), ("gx-duel-academy", arena, 40), ("seven-trials", arena, 200), ("wct2004", arena, 120), ("worldwide", sacred, 232),
                                ("eternal-duelist", sacred, 200), ("dungeon-dice", board, 150), ("dm6", sacred, 150)):
        h, c, v = png(picture()).convert("RGB").resize((750, 1000), Image.LANCZOS).convert("HSV").split()
        Image.merge("HSV", (h.point(lambda x: (x + turn) % 256), c, v)).convert("RGB").save(art / f"{name}.webp", quality=90)
    png(icon()).save(res / "drawable-xxxhdpi" / "icon_fg.webp", lossless=True)
