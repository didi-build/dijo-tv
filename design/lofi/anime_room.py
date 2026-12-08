"""Generates the anime cozy-room scene SVG (sunny afternoon) and splices it into a board."""
import random, re, sys, pathlib

R = random.Random(7)
W, H = 1280, 720
o = []
a = o.append

# ---------- defs ----------
a('''<defs>
<linearGradient id="ar-sky" x1="0" y1="0" x2="0" y2="1">
  <stop offset="0" stop-color="#2E74D6"/><stop offset=".55" stop-color="#6FB2F2"/><stop offset="1" stop-color="#CDE8FB"/></linearGradient>
<linearGradient id="ar-cloud" x1="0" y1="0" x2="0" y2="1">
  <stop offset="0" stop-color="#FFFFFF"/><stop offset=".55" stop-color="#F4F7FF"/><stop offset="1" stop-color="#B7C5E8"/></linearGradient>
<linearGradient id="ar-wall" x1="0" y1="0" x2="1" y2="0">
  <stop offset="0" stop-color="#16213A"/><stop offset=".45" stop-color="#25355A"/><stop offset=".62" stop-color="#2E3F66"/><stop offset="1" stop-color="#1A2542"/></linearGradient>
<radialGradient id="ar-wallglow" cx=".6" cy=".35" r=".5">
  <stop offset="0" stop-color="#FFC98A" stop-opacity=".38"/><stop offset="1" stop-color="#FFC98A" stop-opacity="0"/></radialGradient>
<linearGradient id="ar-floor" x1="0" y1="0" x2="0" y2="1">
  <stop offset="0" stop-color="#1B2440"/><stop offset="1" stop-color="#0D1226"/></linearGradient>
<linearGradient id="ar-desktop" x1="0" y1="0" x2="0" y2="1">
  <stop offset="0" stop-color="#E7A86A"/><stop offset="1" stop-color="#A9663B"/></linearGradient>
<linearGradient id="ar-deskfront" x1="0" y1="0" x2="0" y2="1">
  <stop offset="0" stop-color="#5B3524"/><stop offset="1" stop-color="#2A1A18"/></linearGradient>
<linearGradient id="ar-shaft" x1="1" y1="0" x2="0" y2="1">
  <stop offset="0" stop-color="#FFF1C9" stop-opacity=".55"/><stop offset="1" stop-color="#FFE3A8" stop-opacity="0"/></linearGradient>
<linearGradient id="ar-screen" x1="0" y1="0" x2="1" y2="1">
  <stop offset="0" stop-color="#9FF3FF"/><stop offset="1" stop-color="#3B8FD8"/></linearGradient>
<linearGradient id="ar-leaf" x1="0" y1="0" x2="0" y2="1">
  <stop offset="0" stop-color="#7FD38A"/><stop offset="1" stop-color="#2F7A55"/></linearGradient>
<linearGradient id="ar-leafdark" x1="0" y1="0" x2="0" y2="1">
  <stop offset="0" stop-color="#3D8A5E"/><stop offset="1" stop-color="#173F38"/></linearGradient>
<linearGradient id="ar-curtain" x1="0" y1="0" x2="1" y2="0">
  <stop offset="0" stop-color="#FFFFFF" stop-opacity=".10"/><stop offset=".5" stop-color="#FFFFFF" stop-opacity=".32"/><stop offset="1" stop-color="#FFFFFF" stop-opacity=".12"/></linearGradient>
<filter id="ar-blur4" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="4"/></filter>
<filter id="ar-blur10" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="10"/></filter>
<filter id="ar-blur24" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="24"/></filter>
<clipPath id="ar-glass"><rect x="516" y="34" width="528" height="380"/></clipPath>
</defs>''')

# ---------- room shell ----------
a('<rect width="1280" height="720" fill="url(#ar-wall)"/>')
# ceiling shadow + baseboard
a('<rect width="1280" height="70" fill="#0E1528" opacity=".45" filter="url(#ar-blur10)"/>')
a('<rect y="560" width="1280" height="160" fill="url(#ar-floor)"/>')
a('<rect y="556" width="1280" height="6" fill="#0C1122" opacity=".8"/>')

# ---------- SKY LAYER (would be swapped by time of day / weather) ----------
a('<g id="sky" clip-path="url(#ar-glass)">')
a('<rect x="500" y="20" width="560" height="420" fill="url(#ar-sky)"/>')
# sun glow off to the upper right
a('<circle cx="1010" cy="40" r="120" fill="#FFF6D6" opacity=".55" filter="url(#ar-blur24)"/>')
a('<circle cx="1010" cy="40" r="34" fill="#FFFDF2"/>')

def cloud(cx, cy, s, anim, dur):
    parts = [(-60, 8, 30), (-30, -10, 38), (8, -22, 46), (48, -6, 36), (78, 10, 26), (-10, 12, 34), (30, 14, 32)]
    g = [f'<g style="animation: {anim} {dur}s ease-in-out infinite alternate"><g transform="translate({cx} {cy}) scale({s})">']
    # shadow underside
    g.append('<ellipse cx="10" cy="30" rx="96" ry="14" fill="#9FB1DD" opacity=".7"/>')
    for x, y, r in parts:
        g.append(f'<circle cx="{x}" cy="{y}" r="{r}" fill="url(#ar-cloud)"/>')
    # highlight rims
    for x, y, r in parts[:5]:
        g.append(f'<circle cx="{x-r*.25:.1f}" cy="{y-r*.3:.1f}" r="{r*.55:.1f}" fill="#FFFFFF" opacity=".9"/>')
    g.append('<rect x="-110" y="30" width="230" height="60" fill="url(#ar-sky)" opacity="0"/>')
    g.append('</g></g>')
    return ''.join(g)

a(cloud(640, 120, 1.25, 'lf-drift', 60))
a(cloud(900, 230, 0.9, 'lf-drift-slow', 70))
a(cloud(560, 270, 0.55, 'lf-drift', 80))
a(cloud(1010, 140, 0.6, 'lf-drift', 90))
# distant hazy rooftops
a('<g fill="#9DBCE3" opacity=".9">')
x = 510
while x < 1060:
    w = R.randint(30, 70); h = R.randint(26, 80)
    a(f'<rect x="{x}" y="{414-h}" width="{w}" height="{h}"/>')
    x += w + R.randint(-6, 4)
a('</g>')
a('<g fill="#7FA3D3">')
x = 520
while x < 1060:
    w = R.randint(40, 90); h = R.randint(14, 44)
    a(f'<rect x="{x}" y="{414-h}" width="{w}" height="{h}"/>')
    a(f'<polygon points="{x-4},{414-h} {x+w/2},{414-h-16} {x+w+4},{414-h}"/>')
    x += w + R.randint(6, 30)
a('</g>')
# outside tree, top-right and lower-left, leaves catching sun
def foliage(cx, cy, n, spread, rmin, rmax, dark=False):
    s = []
    for _ in range(n):
        x = cx + R.uniform(-spread, spread); y = cy + R.uniform(-spread * .6, spread * .6); r = R.uniform(rmin, rmax)
        s.append(f'<circle cx="{x:.0f}" cy="{y:.0f}" r="{r:.0f}" fill="url(#{"ar-leafdark" if dark else "ar-leaf"})"/>')
        if not dark and R.random() < .6:
            s.append(f'<circle cx="{x-r*.3:.0f}" cy="{y-r*.35:.0f}" r="{r*.45:.0f}" fill="#B4F0A0" opacity=".55"/>')
    return ''.join(s)
a('</g>')  # end sky

# ---------- window frame ----------
a('<g fill="#3B2A2A">')
a('<rect x="500" y="18" width="560" height="16"/><rect x="500" y="414" width="560" height="16"/>')
a('<rect x="500" y="18" width="16" height="412"/><rect x="1044" y="18" width="16" height="412"/>')
a('<rect x="688" y="34" width="10" height="380"/><rect x="862" y="34" width="10" height="380"/>')
a('<rect x="516" y="140" width="528" height="9"/>')
a('</g>')
# glass sheen
a('<g clip-path="url(#ar-glass)" opacity=".18"><polygon points="560,34 640,34 520,300 516,250" fill="#FFFFFF"/><polygon points="760,34 790,34 700,240 690,210" fill="#FFFFFF"/></g>')
# sill
a('<rect x="482" y="426" width="596" height="14" rx="2" fill="#C98A58"/><rect x="482" y="438" width="596" height="6" fill="#6B4130"/>')

# ---------- sheer curtains, opened to the sides, down to the floor ----------
a('<linearGradient id="ar-sheer" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#F4F1FF" stop-opacity=".34"/><stop offset="1" stop-color="#E6E9FF" stop-opacity=".22"/></linearGradient>')
def curtain(tx0, tx1, bx0, bx1, side, dur):
    """One sheer panel: narrow gathered top on the rod, flaring a little to a wavy hem on the floor."""
    top, hem = 12, 558
    folds = 6
    out = [f'<g style="transform-origin: {(tx0+tx1)/2:.0f}px {top}px; animation: lf-sway {dur}s ease-in-out infinite alternate">']
    # the panel body
    hem_d = ''
    for k in range(folds):
        xa = bx1 - (bx1 - bx0) * (k + .5) / folds; xb = bx1 - (bx1 - bx0) * (k + 1) / folds
        hem_d += f' Q{xa:.0f} {hem + (6 if k % 2 else -2)} {xb:.0f} {hem}'
    out.append(f'<path d="M{tx0} {top} L{tx1} {top} C{tx1 + side*4} 200 {bx1 - side*6} 400 {bx1} {hem}{hem_d} '
               f'C{bx0 + side*6} 400 {tx0 - side*4} 200 {tx0} {top} Z" fill="url(#ar-sheer)"/>')
    # soft vertical folds: alternating lighter and darker strips
    for k in range(1, folds):
        t = k / folds
        xt = tx0 + (tx1 - tx0) * t; xb = bx0 + (bx1 - bx0) * t
        op = .22 if k % 2 else .10
        col = '#FFFFFF' if k % 2 else '#1A2542'
        out.append(f'<path d="M{xt:.0f} {top + 4} C{xt + R.randint(-4,4):.0f} 200 {xb + R.randint(-6,6):.0f} 400 {xb:.0f} {hem - 2}" '
                   f'stroke="{col}" stroke-opacity="{op}" stroke-width="{R.randint(5,9)}" fill="none" stroke-linecap="round"/>')
    # gathered rings on the rod
    n = 6
    for k in range(n):
        x = tx0 + (tx1 - tx0) * (k + .5) / n
        out.append(f'<circle cx="{x:.0f}" cy="9" r="4" fill="none" stroke="#2A1E22" stroke-width="1.6"/>')
    out.append('</g>')
    return ''.join(out)
a('<rect x="458" y="6" width="644" height="6" rx="3" fill="#2A1E22"/><circle cx="458" cy="9" r="7" fill="#2A1E22"/><circle cx="1102" cy="9" r="7" fill="#2A1E22"/>')
a(curtain(470, 566, 446, 590, -1, 9))

# ---------- plant helpers: vines that grow out of the pot ----------
import math
def bez(p0, p1, p2, p3, t):
    u = 1 - t
    return (u**3*p0[0] + 3*u*u*t*p1[0] + 3*u*t*t*p2[0] + t**3*p3[0],
            u**3*p0[1] + 3*u*u*t*p1[1] + 3*u*t*t*p2[1] + t**3*p3[1])
def heart(x, y, L, ang, fill, variegated=False):
    w = L * .8
    s_ = (f'<g transform="translate({x:.1f} {y:.1f}) rotate({ang:.0f})">'
          f'<path d="M0 0 C{w*.15:.1f} {L*.15:.1f} {w*.7:.1f} {L*.25:.1f} {w*.55:.1f} {L*.7:.1f} C{w*.45:.1f} {L*.95:.1f} {w*.1:.1f} {L:.1f} 0 {L*.85:.1f} '
          f'C{-w*.1:.1f} {L:.1f} {-w*.45:.1f} {L*.95:.1f} {-w*.55:.1f} {L*.7:.1f} C{-w*.7:.1f} {L*.25:.1f} {-w*.15:.1f} {L*.15:.1f} 0 0 Z" fill="{fill}"/>'
          f'<path d="M0 {L*.08:.1f} L0 {L*.8:.1f}" stroke="#A8E6A0" stroke-width="1" opacity=".55"/>')
    if variegated:
        s_ += f'<path d="M{w*.08:.1f} {L*.2:.1f} C{w*.4:.1f} {L*.3:.1f} {w*.4:.1f} {L*.6:.1f} {w*.12:.1f} {L*.75:.1f}" stroke="#F1F5D8" stroke-width="{L*.12:.1f}" fill="none" opacity=".55" stroke-linecap="round"/>'
    return s_ + '</g>'
LEAVES = ['url(#ar-leaf)', 'url(#ar-leafdark)', 'url(#ar-leaf)']
def vine(rx, ry, side, L, curl=0, leaf_len=13, variegated=False, stroke='#2F7A55'):
    """A vine starting inside the pot at (rx, ry), arching over the rim on `side` (-1/1), hanging L px."""
    p0 = (rx - side * R.uniform(4, 12), ry - 2)
    p1 = (rx - side * 2, ry - 16)
    p2 = (rx + side * 8, ry - 14)
    p3 = (rx + side * 10, ry + 6)
    drift = side * R.uniform(2, 20)
    q1 = (p3[0] + side * 8 + drift * .5, p3[1] + L * .35)
    q2 = (p3[0] - side * 4 + drift + curl * .3, p3[1] + L * .7)
    q3 = (p3[0] + drift + curl, p3[1] + L)
    out = [f'<path d="M{p0[0]:.1f} {p0[1]:.1f} C{p1[0]:.1f} {p1[1]:.1f} {p2[0]:.1f} {p2[1]:.1f} {p3[0]:.1f} {p3[1]:.1f} '
           f'C{q1[0]:.1f} {q1[1]:.1f} {q2[0]:.1f} {q2[1]:.1f} {q3[0]:.1f} {q3[1]:.1f}" stroke="{stroke}" stroke-width="1.8" fill="none"/>']
    n = max(5, int(L / 13))
    for k in range(1, n + 1):
        t = k / n
        x, y = bez(p3, q1, q2, q3, t)
        alt = 1 if k % 2 else -1
        size = leaf_len * (1 - .3 * t)
        out.append(heart(x + alt * 2, y, size, alt * R.randint(25, 55), R.choice(LEAVES), variegated and R.random() < .6))
    return ''.join(out)
def crown(cx, ry, half, n, size=14, variegated=False):
    """Leaves bunched on top of the pot, so the plant reads as one mass."""
    out = []
    for _ in range(n):
        dx = R.uniform(-half, half)
        ang = 180 + dx / half * 70 + R.randint(-15, 15)
        out.append(heart(cx + dx, ry + 3 - R.uniform(0, size * .5), size * R.uniform(.85, 1.2), ang,
                         R.choice(LEAVES), variegated and R.random() < .5))
    return ''.join(out)
def pot(cx, ry, w, h, color, rim):
    return (f'<path d="M{cx-w/2} {ry} h{w} l{-w*.12:.1f} {h} h{-w*.76:.1f} z" fill="{color}"/>'
            f'<rect x="{cx-w/2-2}" y="{ry-3}" width="{w+4}" height="7" rx="2" fill="{rim}"/>'
            f'<path d="M{cx-w/2+3} {ry+6} l{w*.08:.1f} {h-8}" stroke="#FFFFFF" stroke-width="2" opacity=".15"/>')
def trailing_plant(cx, ry, w, h, color, rim, vines, crown_n=9, leaf_len=13, variegated=False):
    s_ = [crown(cx, ry, w * .45, crown_n // 2, leaf_len, variegated)]           # back leaves
    s_.append(pot(cx, ry, w, h, color, rim))
    for side, L, curl in vines:                                                 # vines over the rim
        s_.append(vine(cx + side * (w / 2 - 6), ry, side, L, curl, leaf_len, variegated))
    s_.append(crown(cx, ry - 2, w * .5, crown_n - crown_n // 2, leaf_len * 1.05, variegated))  # front leaves cover the rim
    return ''.join(s_)
def hanger(cx, top, ry, w):
    return (f'<line x1="{cx}" y1="{top}" x2="{cx - w/2 + 2}" y2="{ry}" stroke="#D9C7A8" stroke-width="1.5"/>'
            f'<line x1="{cx}" y1="{top}" x2="{cx + w/2 - 2}" y2="{ry}" stroke="#D9C7A8" stroke-width="1.5"/>'
            f'<line x1="{cx}" y1="{top}" x2="{cx}" y2="{ry}" stroke="#D9C7A8" stroke-width="1.5"/>'
            f'<circle cx="{cx}" cy="{top}" r="3" fill="#2A1E22"/>')
def strands(cx, ry, w, n, Lmin, Lmax):
    """String-of-pearls / rhipsalis style: thin strands spilling over both sides of the rim."""
    s_ = []
    for i in range(n):
        side = -1 if i % 2 else 1
        x0 = cx + side * R.uniform(w * .2, w * .5); L = R.randint(Lmin, Lmax)
        d = f'M{cx + side*4:.0f} {ry-4} Q{x0 + side*6:.0f} {ry-10} {x0 + side*3:.0f} {ry+6} T{x0 + R.randint(-4,4):.0f} {ry + L}'
        s_.append(f'<path d="{d}" stroke="{R.choice(["#2E6B45", "#3F8A58", "#24573C"])}" stroke-width="2.4" fill="none" stroke-linecap="round"/>')
    return ''.join(s_)
def snake(cx, base, n, hmax):
    s_ = []
    for i in range(n):
        dx = (i - (n - 1) / 2) * 6; h = hmax * R.uniform(.7, 1); lean = dx * .6
        s_.append(f'<path d="M{cx+dx-5:.0f} {base} Q{cx+dx-6+lean*.3:.0f} {base-h*.6:.0f} {cx+dx+lean:.0f} {base-h:.0f} Q{cx+dx+6+lean*.3:.0f} {base-h*.6:.0f} {cx+dx+5:.0f} {base} Z" fill="url(#ar-leafdark)"/>'
                  f'<path d="M{cx+dx-3:.0f} {base-h*.3:.0f} h6 M{cx+dx-3:.0f} {base-h*.55:.0f} h6" stroke="#9BCF8A" stroke-width="1.5" opacity=".6"/>'
                  f'<path d="M{cx+dx-5:.0f} {base} Q{cx+dx-6+lean*.3:.0f} {base-h*.6:.0f} {cx+dx+lean:.0f} {base-h:.0f}" stroke="#D6E68A" stroke-width="1.2" fill="none" opacity=".7"/>')
    return ''.join(s_)
def minima(cx, base, n, h):
    """Small monstera-minima: split leaves on long upright stems."""
    s_ = []
    for i in range(n):
        ang = -50 + i * (100 / max(1, n - 1)) + R.randint(-8, 8); L = h * R.uniform(.7, 1)
        tx = cx + L * math.sin(math.radians(ang)); ty = base - L * math.cos(math.radians(ang))
        s_.append(f'<path d="M{cx} {base} Q{cx + (tx-cx)*.2:.0f} {base - L*.6:.0f} {tx:.0f} {ty:.0f}" stroke="#2F6B4A" stroke-width="1.6" fill="none"/>')
        s_.append(f'<g transform="translate({tx:.0f} {ty:.0f}) rotate({ang + 180:.0f})">'
                  f'<path d="M0 0 C10 2 14 14 0 24 C-14 14 -10 2 0 0 Z" fill="{R.choice(LEAVES)}"/>'
                  f'<path d="M3 8 l8 -2 M3 14 l9 0 M-3 8 l-8 -2 M-3 14 l-9 0" stroke="#22314F" stroke-width="2"/></g>')
    return ''.join(s_)

# hanging pothos in the window, in a macrame-style hanger
a('<g style="transform-origin: 610px 0px; animation: lf-sway 5s ease-in-out infinite alternate">')
a(hanger(610, 0, 50, 46))
a(trailing_plant(610, 50, 46, 30, '#D9825B', '#F0A57A', [(-1, 150, -10), (-1, 110, 8), (1, 170, 12), (1, 120, -6), (1, 80, 4)], crown_n=16, leaf_len=20, variegated=True))
a('</g>')

# ---------- jungle corner (left) + ambient lamps ----------
def leaf(x, y, L, w, ang, fill='url(#ar-leaf)', rib='#A8E6A0', op=1):
    return (f'<g transform="translate({x} {y}) rotate({ang})" opacity="{op}">'
            f'<path d="M0 0 C{w*.65:.0f} {-L*.25:.0f} {w*.55:.0f} {-L*.8:.0f} 0 {-L} C{-w*.55:.0f} {-L*.8:.0f} {-w*.65:.0f} {-L*.25:.0f} 0 0 Z" fill="{fill}"/>'
            f'<path d="M0 0 Q{w*.06:.1f} {-L*.5:.0f} 0 {-L*.96:.0f}" stroke="{rib}" stroke-width="1.4" fill="none" opacity=".6"/></g>')
def glow(cx, cy, r, color='#FFC27A', op=.55, dur=6):
    return (f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{color}" opacity="{op}" filter="url(#ar-blur24)" style="animation: lf-glow {dur}s ease-in-out infinite"/>')

# bird of paradise in a tall pot, far left
a('<g style="transform-origin: 110px 480px; animation: lf-sway 8s ease-in-out infinite alternate">')
for x, y, L, w, ang in [(110, 480, 250, 70, -28), (110, 480, 270, 74, -8), (110, 480, 240, 66, 12), (110, 480, 210, 60, 30), (110, 480, 190, 56, -46), (110, 480, 170, 52, 48)]:
    a(f'<line x1="110" y1="480" x2="{110 + (L*.5) * __import__("math").sin(__import__("math").radians(ang)):.0f}" y2="{480 - (L*.5) * __import__("math").cos(__import__("math").radians(ang)):.0f}" stroke="#2F6B4A" stroke-width="3"/>')
    a(f'<g transform="translate({110 + (L*.45) * __import__("math").sin(__import__("math").radians(ang)):.0f} {480 - (L*.45) * __import__("math").cos(__import__("math").radians(ang)):.0f})">' + leaf(0, 0, L*.6, w, ang, 'url(#ar-leafdark)' if ang < 0 else 'url(#ar-leaf)') + '</g>')
a('</g>')
a('<path d="M70 560 h80 l-8 -84 h-64 z" fill="#3C3046"/><rect x="66" y="472" width="88" height="8" rx="3" fill="#57476A"/>')

# fiddle-leaf fig, middle left, partly behind the desk
a('<g style="transform-origin: 300px 500px; animation: lf-sway 10s ease-in-out infinite alternate">')
a('<path d="M300 500 C296 420 306 360 300 260" stroke="#4A3226" stroke-width="5" fill="none"/>')
for i in range(22):
    y = 270 + i * 10 + R.randint(-6, 6); side = 1 if i % 2 else -1
    a(leaf(300 + side * R.randint(2, 10), y, R.randint(44, 62), R.randint(34, 44), side * R.randint(35, 80) + R.randint(-10, 10),
           R.choice(['url(#ar-leaf)', 'url(#ar-leafdark)', 'url(#ar-leafdark)']), op=1))
a('</g>')
a('<path d="M268 560 h64 l-6 -58 h-52 z" fill="#C9805A"/><rect x="264" y="498" width="72" height="8" rx="3" fill="#E39A6F"/>')

# trailing pothos on a small stool at the very left edge
a('<rect x="0" y="430" width="64" height="10" rx="3" fill="#B9844F"/><rect x="8" y="440" width="7" height="120" fill="#8A5E3C"/><rect x="48" y="440" width="7" height="120" fill="#8A5E3C"/>')
a(trailing_plant(30, 404, 40, 26, '#ECE6DA', '#FFFFFF', [(-1, 110, 4), (1, 60, -10), (-1, 70, 8)], crown_n=14, leaf_len=18, variegated=True))

# ---------- right wall: plant shelf, a mix like the reference photo ----------
a('<rect x="1084" y="300" width="186" height="9" rx="2" fill="#B9844F"/><rect x="1084" y="300" width="186" height="2" fill="#E2B27A"/><rect x="1084" y="307" width="186" height="3" fill="#6B4130"/>')
# snake plant (straight up), terracotta
a(snake(1104, 278, 5, 62)); a(pot(1104, 278, 30, 22, '#C9805A', '#E39A6F'))
# trailing pothos, terracotta
a(trailing_plant(1146, 280, 34, 20, '#C46F4F', '#DE8A64', [(-1, 120, -6), (1, 150, 10), (1, 90, -4)], crown_n=12, leaf_len=16, variegated=True))
# monstera minima (upright), white pot
a(minima(1192, 278, 6, 54)); a(pot(1192, 278, 30, 22, '#ECE6DA', '#FFFFFF'))
# string plant spilling down, grey pot
a(strands(1240, 280, 34, 11, 110, 190)); a(pot(1240, 280, 32, 20, '#8E96A3', '#A9B0BC'))
a(crown(1240, 278, 12, 5, 8))



# coffee mug on the windowsill, with steam
a('<ellipse cx="902" cy="427" rx="17" ry="2.5" fill="#000" opacity=".25"/>')
a('<path d="M888 400 h28 v22 a5 5 0 0 1 -5 5 h-18 a5 5 0 0 1 -5 -5 z" fill="#F2E6D8"/>')
a('<path d="M916 405 a8 8 0 0 1 0 15" stroke="#F2E6D8" stroke-width="4" fill="none"/>')
a('<rect x="888" y="408" width="28" height="5" fill="#D9825B"/>')
a('<ellipse cx="902" cy="400" rx="14" ry="2.6" fill="#6B4130"/><ellipse cx="902" cy="400" rx="14" ry="2.6" fill="none" stroke="#FFF7EC" stroke-width="1.2"/>')
a('<path d="M890 403 v18" stroke="#FFFFFF" stroke-width="2" opacity=".35"/>')
a('<filter id="ar-steamblur" x="-50%" y="-20%" width="200%" height="140%"><feGaussianBlur stdDeviation="0.9"/></filter>')
for i, (dx, dur) in enumerate([(895, 3.4), (902, 3.9), (908, 3.6), (899, 4.2)]):
    # each wisp rises, sways, widens and fades; staggered so there is always some steam
    a(f'<g style="transform-box: fill-box; transform-origin: 50% 100%; animation: lf-steam-rise {dur}s ease-out {i * .95:.2f}s infinite; opacity: 0">'
      f'<g style="transform-box: fill-box; transform-origin: 50% 100%; animation: lf-steam-sway {1.5 + i * .2:.1f}s ease-in-out {i * .4:.1f}s infinite alternate">'
      f'<path d="M{dx} 398 c-5 -6 5 -12 0 -18 c-5 -6 5 -12 0 -18" stroke="#FFFFFF" stroke-width="3" fill="none" stroke-linecap="round" filter="url(#ar-steamblur)"/>'
      '</g></g>')

# right curtain hangs in front of the wall shelf
a(curtain(994, 1090, 970, 1114, 1, 10))

# ---------- round rug on the floor ----------
a('<ellipse cx="830" cy="652" rx="452" ry="78" fill="#000" opacity=".25" filter="url(#ar-blur10)"/>')
a('<ellipse cx="830" cy="646" rx="446" ry="74" fill="#7E4540"/>')
a('<ellipse cx="830" cy="646" rx="420" ry="66" fill="#A8927F"/>')
a('<ellipse cx="830" cy="646" rx="370" ry="54" fill="none" stroke="#8E5A4C" stroke-width="5" stroke-dasharray="14 9"/>')
a('<ellipse cx="830" cy="646" rx="300" ry="42" fill="#957A69"/>')
a('<ellipse cx="830" cy="646" rx="220" ry="30" fill="none" stroke="#7E4540" stroke-width="3"/>')
# soft pile texture
for _ in range(140):
    ang = R.uniform(0, 2 * math.pi); rr = math.sqrt(R.uniform(0, 1))
    x = 830 + 430 * rr * math.cos(ang); y = 646 + 70 * rr * math.sin(ang)
    a(f'<path d="M{x:.0f} {y:.0f} l{R.uniform(-2,2):.1f} -3" stroke="{R.choice(["#FFFFFF", "#8A4A3A"])}" stroke-opacity=".18" stroke-width="1.4" stroke-linecap="round"/>')
# fringe along the front edge
for k in range(46):
    t = math.pi * (k + .5) / 46
    x = 830 - 446 * math.cos(t); y = 646 + 74 * math.sin(t)
    a(f'<path d="M{x:.0f} {y:.0f} l0 6" stroke="#A8927F" stroke-width="1.5" opacity=".8"/>')

# ---------- beanbag + Frenchie: shared colours and helpers ----------
BX, BY = 1112, 544           # centre of the bed's top ring (tall, poofy bed)
BH = 98                      # height of the bed's side, floor at BY + BH
a('<linearGradient id="ar-bedside" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#C8A797"/><stop offset="1" stop-color="#8E6E62"/></linearGradient>')
a('<linearGradient id="ar-bedtop" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#E6CBBE"/><stop offset="1" stop-color="#C7A595"/></linearGradient>')
a('<linearGradient id="ar-fawn" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#C08A58"/><stop offset="1" stop-color="#8F5E36"/></linearGradient>')
def bumps(cx, cy, rx, ry, a0, a1, n, r, fill):
    """Overlapping soft lumps along an ellipse arc: reads as plush, shaggy fabric."""
    s_ = []
    for k in range(n):
        t = math.radians(a0 + (a1 - a0) * (k + R.random() * .5) / n)
        x = cx + rx * math.cos(t); y = cy + ry * math.sin(t)
        s_.append(f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{r * R.uniform(.75, 1.15):.1f}" fill="{fill}"/>')
    return ''.join(s_)
def fur(cx, cy, rx, ry, a0, a1, n, out, col, length=6, width=2.2, op=.8):
    """Short tufts sticking out along an ellipse arc, for a shaggy edge."""
    s_ = []
    for k in range(n):
        t = math.radians(a0 + (a1 - a0) * (k + R.random() * .6) / n)
        x = cx + rx * math.cos(t); y = cy + ry * math.sin(t)
        dx = math.cos(t) * out; dy = math.sin(t) * out * (ry / rx) - R.uniform(0, 1.5)
        L = length * R.uniform(.6, 1.2)
        s_.append(f'<path d="M{x:.1f} {y:.1f} l{dx*L:.1f} {dy*L:.1f}" stroke="{col}" stroke-width="{width}" stroke-linecap="round" opacity="{op}"/>')
    return ''.join(s_)
# ---------- big, poofy beanbag chair (bucket style, like the user's photo) ----------
a('<linearGradient id="ar-bbback" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#CDAE9E"/><stop offset="1" stop-color="#94736A"/></linearGradient>')
a('<linearGradient id="ar-bbfront" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#D8BAAA"/><stop offset=".45" stop-color="#B48F80"/><stop offset="1" stop-color="#76574E"/></linearGradient>')
CX = 1114
a(f'<ellipse cx="{CX}" cy="642" rx="138" ry="16" fill="#000" opacity=".4" filter="url(#ar-blur4)"/>')
# tall rounded back, made of soft panels
a(f'<path d="M{CX-124} 600 C{CX-142} 510 {CX-96} 432 {CX} 428 C{CX+96} 432 {CX+142} 510 {CX+124} 600 Z" fill="url(#ar-bbback)"/>')
for dx, bend in [(-84, -30), (-42, -14), (0, 0), (42, 14), (84, 30)]:   # panel seams fanning up from the seat
    a(f'<path d="M{CX + dx*.45:.0f} 560 C{CX + dx*.8 + bend*.2:.0f} 520 {CX + dx + bend*.4:.0f} 470 {CX + dx*1.05 + bend*.3:.0f} {446 + abs(dx)*.28:.0f}" stroke="#7E5F55" stroke-width="2.2" fill="none" opacity=".55"/>')
for dx in (-63, -21, 21, 63):                                            # puffy highlight on each panel
    a(f'<ellipse cx="{CX + dx*1.08:.0f}" cy="{470 + abs(dx)*.35:.0f}" rx="13" ry="26" fill="#E6CDBF" opacity=".35" transform="rotate({dx*.35:.0f} {CX + dx*1.08:.0f} {470 + abs(dx)*.35:.0f})"/>')
a(f'<path d="M{CX-46} 446 C{CX-20} 438 {CX+20} 438 {CX+46} 446" stroke="#EAD3C6" stroke-width="5" fill="none" stroke-linecap="round" opacity=".45"/>')
# the seat hollow
a(f'<ellipse cx="{CX-4}" cy="544" rx="100" ry="24" fill="#7E5F55"/>')

# ---------- Frenchie: pose options (POSE env var: curl | photo | loaf) ----------
import os
POSE = os.environ.get('POSE', 'curl')
def frenchie_head(HX, HY, tilt=0, ear_fold=False):
    o_ = [f'<g transform="rotate({tilt} {HX} {HY})"><g style="transform-origin: {HX}px {HY+14}px; animation: lf-breathe-head 4.6s ease-in-out infinite">']
    o_.append(f'<path d="M{HX-25} {HY-6} C{HX-34} {HY-20} {HX-34} {HY-36} {HX-24} {HY-38} C{HX-14} {HY-36} {HX-6} {HY-24} {HX-4} {HY-16} Z" fill="#A87146"/>')
    o_.append(f'<path d="M{HX-22} {HY-10} C{HX-29} {HY-21} {HX-29} {HY-32} {HX-23} {HY-33} C{HX-16} {HY-31} {HX-10} {HY-22} {HX-9} {HY-16} Z" fill="#D8957C"/>')
    if ear_fold:   # right ear relaxed and tipped over
        o_.append(f'<path d="M{HX+6} {HY-18} C{HX+14} {HY-26} {HX+30} {HY-30} {HX+38} {HY-22} C{HX+36} {HY-14} {HX+28} {HY-8} {HX+22} {HY-6} Z" fill="#A87146"/>')
        o_.append(f'<path d="M{HX+11} {HY-17} C{HX+17} {HY-22} {HX+28} {HY-25} {HX+33} {HY-20} C{HX+31} {HY-15} {HX+25} {HY-11} {HX+21} {HY-10} Z" fill="#D8957C"/>')
    else:
        o_.append(f'<path d="M{HX+4} {HY-16} C{HX+6} {HY-26} {HX+14} {HY-38} {HX+25} {HY-38} C{HX+34} {HY-34} {HX+32} {HY-18} {HX+25} {HY-6} Z" fill="#A87146"/>')
        o_.append(f'<path d="M{HX+9} {HY-16} C{HX+11} {HY-24} {HX+16} {HY-32} {HX+23} {HY-33} C{HX+29} {HY-30} {HX+27} {HY-20} {HX+22} {HY-10} Z" fill="#D8957C"/>')
    o_.append(f'<ellipse cx="{HX}" cy="{HY}" rx="27" ry="21" fill="url(#ar-fawn)"/>')
    o_.append(f'<ellipse cx="{HX-4}" cy="{HY-10}" rx="14" ry="6" fill="#D9A574" opacity=".55"/>')
    o_.append(f'<ellipse cx="{HX}" cy="{HY+9}" rx="15" ry="10" fill="#4A3329"/>')
    o_.append(f'<ellipse cx="{HX}" cy="{HY+5}" rx="6.5" ry="4" fill="#1E1512"/>')
    o_.append(f'<ellipse cx="{HX-2}" cy="{HY+3.5}" rx="2" ry="1" fill="#FFFFFF" opacity=".35"/>')
    o_.append(f'<path d="M{HX} {HY+9} v4" stroke="#2A1D18" stroke-width="1.4"/>')
    o_.append(f'<path d="M{HX-8} {HY-4} q8 -4 16 0" stroke="#7A4E2E" stroke-width="1.5" fill="none"/>')
    o_.append(f'<path d="M{HX-20} {HY-1} q5 4 10 0" stroke="#2A1D18" stroke-width="2" fill="none" stroke-linecap="round"/>')
    o_.append(f'<path d="M{HX+10} {HY-1} q5 4 10 0" stroke="#2A1D18" stroke-width="2" fill="none" stroke-linecap="round"/>')
    o_.append('</g></g>')
    return ''.join(o_)
def paw(x, y, rx=11, ry=6, fill='#B07A4C'):
    return (f'<ellipse cx="{x}" cy="{y}" rx="{rx}" ry="{ry}" fill="{fill}"/>'
            f'<path d="M{x-4} {y+1} v3 M{x+2} {y+1} v3" stroke="#6E4628" stroke-width="1"/>')
def breathe(inner, ox, oy):
    return f'<g style="transform-origin: {ox}px {oy}px; animation: lf-breathe 4.6s ease-in-out infinite">{inner}</g>'

behind, front = [], []
if POSE == 'curl':
    # curled into a ball like the donut-bed photo: round back, haunch on the right, head tucked at the front-left
    behind.append(breathe(
        f'<ellipse cx="{CX+4}" cy="520" rx="62" ry="30" fill="url(#ar-fawn)"/>'
        f'<path d="M{CX-50} 506 C{CX-20} 486 {CX+40} 486 {CX+62} 508" stroke="#D9A574" stroke-width="5" fill="none" stroke-linecap="round" opacity=".6"/>'
        f'<ellipse cx="{CX+44}" cy="528" rx="26" ry="20" fill="#A87146"/>'
        f'<path d="M{CX+30} 520 C{CX+44} 512 {CX+60} 516 {CX+64} 530" stroke="#C08A58" stroke-width="3" fill="none" opacity=".7"/>', CX, 545))
    front.append(paw(CX+40, 543, 12, 6, '#9A6640'))                       # back foot on the rim
    front.append(paw(CX-6, 544))                                            # front paw under the chin
    front.append(frenchie_head(CX-32, 528, -10))
elif POSE == 'photo':
    # like the user's photo: lying on its side, body stretched back, paws folded, cheek tilted onto the rim
    behind.append(breathe(
        f'<ellipse cx="{CX-34}" cy="524" rx="62" ry="24" fill="url(#ar-fawn)"/>'
        f'<ellipse cx="{CX-80}" cy="528" rx="24" ry="18" fill="#A87146"/>'
        f'<ellipse cx="{CX+6}" cy="524" rx="26" ry="20" fill="#B07A4C"/>'                     # shoulder
        f'<path d="M{CX-92} 510 C{CX-60} 498 {CX-10} 498 {CX+16} 508" stroke="#D9A574" stroke-width="4" fill="none" stroke-linecap="round" opacity=".6"/>', CX-30, 545))
    front.append(f'<path d="M{CX-6} 536 C{CX+2} 546 {CX+14} 548 {CX+22} 544" stroke="#A87146" stroke-width="10" fill="none" stroke-linecap="round"/>')  # folded front leg
    front.append(paw(CX+22, 543, 9, 5.5, '#9A6640'))
    front.append(paw(CX+6, 546, 10, 5.5))
    front.append(frenchie_head(CX+44, 530, 24, ear_fold=True))
else:
    # loaf: facing the room, round back behind the head, chin on both paws
    behind.append(breathe(
        f'<ellipse cx="{CX}" cy="512" rx="50" ry="28" fill="url(#ar-fawn)"/>'
        f'<path d="M{CX-36} 496 C{CX-12} 486 {CX+12} 486 {CX+36} 496" stroke="#D9A574" stroke-width="4" fill="none" stroke-linecap="round" opacity=".6"/>'
        f'<ellipse cx="{CX-40}" cy="524" rx="18" ry="15" fill="#A87146"/><ellipse cx="{CX+40}" cy="524" rx="18" ry="15" fill="#A87146"/>', CX, 540))
    front.append(paw(CX-18, 545, 12, 6.5))
    front.append(paw(CX+18, 545, 12, 6.5))
    front.append(frenchie_head(CX, 528, 0))

for x in behind:
    a(x)

# rolled front edge of the seat, over the body
a(f'<path d="M{CX-132} 600 C{CX-136} 560 {CX-100} 540 {CX} 542 C{CX+100} 540 {CX+136} 560 {CX+132} 600 C{CX+138} 628 {CX+110} 646 {CX} 648 C{CX-110} 646 {CX-138} 628 {CX-132} 600 Z" fill="url(#ar-bbfront)"/>')
a(f'<path d="M{CX-104} 552 C{CX-50} 541 {CX+50} 541 {CX+104} 552" stroke="#EAD3C6" stroke-width="5" fill="none" stroke-linecap="round" opacity=".5"/>')
for dx in (-90, -30, 30, 90):                                            # soft vertical creases in the fabric
    a(f'<path d="M{CX+dx} 562 C{CX+dx*1.05} 600 {CX+dx*1.02} 625 {CX+dx*.98} 644" stroke="#6E5048" stroke-width="2" fill="none" opacity=".4"/>')
a(f'<path d="M{CX-120} 612 C{CX-60} 624 {CX+60} 624 {CX+120} 612" stroke="#6E5048" stroke-width="1.5" fill="none" opacity=".3"/>')

# the Frenchie's head and paws, in front of the rolled edge
for x in front:
    a(x)

# ---------- brass arm lamp beside the beanbag, shade tipped toward the Frenchie ----------
a('<linearGradient id="ar-brass" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#8C6A3C"/><stop offset=".5" stop-color="#D8B67C"/><stop offset="1" stop-color="#9A7744"/></linearGradient>')
BXL, BYL = 1262, 630        # base, on the floor beside the beanbag
EX, EY = 1272, 474          # elbow
SXL, SYL = 1214, 392        # shade pivot
# soft pool of light falling down-left onto the beanbag
a(f'<polygon points="{SXL-30},{SYL+4} {SXL-4},{SYL+34} {SXL-40},{SYL+170} {SXL-160},{SYL+130}" fill="#FFE1A8" opacity=".16" filter="url(#ar-blur10)"/>')
a(f'<circle cx="{SXL-18}" cy="{SYL+18}" r="46" fill="#FFD08A" opacity=".35" filter="url(#ar-blur24)" style="animation: lf-glow 6s ease-in-out infinite"/>')
# contact shadow, base, arms, joints
a(f'<ellipse cx="{BXL+2}" cy="{BYL+2}" rx="30" ry="6" fill="#000" opacity=".35" filter="url(#ar-blur4)"/>')
a(f'<ellipse cx="{BXL}" cy="{BYL}" rx="24" ry="6" fill="#7A5A30"/><path d="M{BXL-22} {BYL-1} C{BXL-20} {BYL-12} {BXL+20} {BYL-12} {BXL+22} {BYL-1} Z" fill="url(#ar-brass)"/>')
a(f'<path d="M{BXL} {BYL-10} L{EX} {EY}" stroke="url(#ar-brass)" stroke-width="5" stroke-linecap="round"/>')
a(f'<path d="M{EX} {EY} L{SXL+12} {SYL-4}" stroke="url(#ar-brass)" stroke-width="5" stroke-linecap="round"/>')
a(f'<circle cx="{EX}" cy="{EY}" r="6" fill="#C9A66C"/><circle cx="{EX}" cy="{EY}" r="2.5" fill="#7A5A30"/>')
a(f'<circle cx="{BXL+1}" cy="{BYL-14}" r="5" fill="#C9A66C"/>')
# shade: dark green enamel dome, glowing cream inside, tipped down-left
a(f'<g transform="rotate(38 {SXL} {SYL})">')
a(f'<rect x="{SXL-5}" y="{SYL-14}" width="10" height="14" rx="2" fill="#C9A66C"/>')
a(f'<path d="M{SXL-30} {SYL+26} C{SXL-30} {SYL+4} {SXL-16} {SYL-6} {SXL} {SYL-6} C{SXL+16} {SYL-6} {SXL+30} {SYL+4} {SXL+30} {SYL+26} Z" fill="#1F3B33"/>')
a(f'<path d="M{SXL-20} {SYL+6} C{SXL-12} {SYL-2} {SXL-4} {SYL-3} {SXL+4} {SYL-3}" stroke="#6FA08F" stroke-width="2.5" fill="none" stroke-linecap="round" opacity=".7"/>')
a(f'<ellipse cx="{SXL}" cy="{SYL+26}" rx="30" ry="7" fill="#FFF1D0"/>')
a(f'<ellipse cx="{SXL}" cy="{SYL+25}" rx="10" ry="4" fill="#FFFFFF"/>')
a('</g>')

# ---------- tall monstera on a moss pole (left of the window) ----------
import math
def monstera(x, y, size, ang, fill):
    s_ = size
    g = [f'<g transform="translate({x} {y}) rotate({ang}) scale({s_/100:.2f})">',
         f'<path d="M0 0 C60 -10 80 -70 40 -100 C25 -110 8 -104 0 -92 C-8 -104 -25 -110 -40 -100 C-80 -70 -60 -10 0 0 Z" fill="{fill}"/>',
         '<path d="M0 -4 L0 -90" stroke="#9BDDA0" stroke-width="2.5" opacity=".6"/>']
    for k, (yy, L) in enumerate([(-30, 40), (-58, 42)]):
        g.append(f'<path d="M{L+18} {yy-8} L22 {yy+2}" stroke="#22314F" stroke-width="3.5" stroke-linecap="round"/>')
        g.append(f'<path d="M{-L-18} {yy-8} L-22 {yy+2}" stroke="#22314F" stroke-width="3.5" stroke-linecap="round"/>')
    g.append('</g>')
    return ''.join(g)
a('<g style="transform-origin: 415px 560px; animation: lf-sway 11s ease-in-out infinite alternate">')
a('<rect x="409" y="70" width="12" height="470" rx="6" fill="#6B4E3A"/><rect x="409" y="70" width="4" height="470" fill="#8A6A4E" opacity=".6"/>')
a('<path d="M415 540 C405 440 428 340 412 240 C402 170 424 120 415 66" stroke="#2F6B4A" stroke-width="4" fill="none"/>')
for i, (yy, side, size) in enumerate([(500, -1, 78), (460, 1, 74), (410, -1, 70), (360, 1, 66), (312, -1, 60), (268, 1, 56), (226, -1, 50), (186, 1, 46), (150, 1, 40), (116, -1, 34), (84, 1, 30), (64, -1, 24)]):
    ang = side * (58 if yy > 160 else 40) + R.randint(-8, 8)
    fill = 'url(#ar-leafdark)' if i % 3 == 0 else 'url(#ar-leaf)'
    # keep the top leaves leaning right so they clear the date line
    if yy < 170 and side < 0:
        ang = -20
    a(monstera(415, yy, size, ang, fill))
a('</g>')
a('<path d="M386 560 h58 l-6 -50 h-46 z" fill="#B86E4B"/><rect x="382" y="506" width="66" height="8" rx="3" fill="#D98A62"/>')

# ---------- hanging plant, top-right corner (fully visible, grows out of its pot) ----------
a('<g style="transform-origin: 1250px 0px; animation: lf-sway 6s ease-in-out infinite alternate">')
a(hanger(1250, 0, 44, 36))
a(trailing_plant(1250, 44, 36, 24, '#ECE6DA', '#FFFFFF', [(-1, 70, 14), (1, 190, -6), (1, 150, 6), (1, 110, -2)], crown_n=12, leaf_len=17))
a('</g>')


# ---------- tortoiseshell glass mushroom lamp on the floor, between the pots ----------
MX, MB = 356, 560           # centre, floor
a(f'<circle cx="{MX}" cy="{MB-38}" r="60" fill="#FF9A3C" opacity=".38" filter="url(#ar-blur24)" style="animation: lf-glow 5s ease-in-out infinite"/>')
a('<radialGradient id="ar-tort" cx=".5" cy=".55" r=".6"><stop offset="0" stop-color="#FFD27A"/><stop offset=".45" stop-color="#E08A2E"/><stop offset="1" stop-color="#7A3E14"/></radialGradient>')
a(f'<clipPath id="ar-mushclip"><path d="M{MX-26} {MB-36} C{MX-26} {MB-58} {MX-14} {MB-66} {MX} {MB-66} C{MX+14} {MB-66} {MX+26} {MB-58} {MX+26} {MB-36} Z"/>'
  f'<ellipse cx="{MX}" cy="{MB-15}" rx="16" ry="15"/><rect x="{MX-7}" y="{MB-40}" width="14" height="14"/></clipPath>')
a(f'<ellipse cx="{MX}" cy="{MB}" rx="17" ry="3" fill="#000" opacity=".35"/>')
a(f'<g clip-path="url(#ar-mushclip)">')
a(f'<rect x="{MX-30}" y="{MB-70}" width="60" height="72" fill="url(#ar-tort)"/>')
for _ in range(26):   # tortoiseshell mottling
    x = MX + R.uniform(-26, 26); y = MB - R.uniform(2, 66)
    a(f'<ellipse cx="{x:.0f}" cy="{y:.0f}" rx="{R.uniform(2,5):.1f}" ry="{R.uniform(1.5,3.5):.1f}" transform="rotate({R.randint(0,180)} {x:.0f} {y:.0f})" fill="#3A1A08" opacity="{R.uniform(.45,.8):.2f}"/>')
a(f'<ellipse cx="{MX}" cy="{MB-40}" rx="6" ry="9" fill="#FFF0C0" opacity=".9"/>')     # the glowing bulb
a('</g>')
a(f'<path d="M{MX-25} {MB-36} C{MX-12} {MB-33} {MX+12} {MB-33} {MX+25} {MB-36}" stroke="#5A2A0C" stroke-width="1.5" fill="none" opacity=".5"/>')
a(f'<path d="M{MX-18} {MB-54} C{MX-14} {MB-60} {MX-8} {MB-63} {MX-2} {MB-64}" stroke="#FFFFFF" stroke-width="2" fill="none" opacity=".45" stroke-linecap="round"/>')

# readability: darken top-left (clock), top-right (buttons) and bottom (favorites)
a('<radialGradient id="ar-tl" cx=".12" cy=".08" r=".45"><stop offset="0" stop-color="#0A1022" stop-opacity=".65"/><stop offset="1" stop-color="#0A1022" stop-opacity="0"/></radialGradient>')
a('<linearGradient id="ar-bottom" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#0A1022" stop-opacity="0"/><stop offset="1" stop-color="#0A1022" stop-opacity=".7"/></linearGradient>')
a('<rect width="1280" height="720" fill="url(#ar-tl)"/>')
a('<rect y="470" width="1280" height="250" fill="url(#ar-bottom)"/>')

scene = '<svg aria-hidden="true" width="1280" height="720" viewBox="0 0 1280 720" style="position: absolute; inset: 0; z-index: -3">' + '\n'.join(o) + '</svg>'

src = pathlib.Path(sys.argv[1]).read_text()
lines = src.split('\n')
start = next(i for i, l in enumerate(lines) if l.startswith('  <svg aria-hidden="true" width="1280" height="720" viewBox'))
end = next(i for i in range(start, len(lines)) if lines[i].strip() == '</svg>')
lines[start:end + 1] = [scene]
out = '\n'.join(lines)
out = out.replace('<title>LofiB Panorama</title>', '<title>Lofi Anime Room</title>').replace('lf-grain-LofiB', 'lf-grain-LofiD')
out = re.sub(r'background: #2F5F98', 'background: #1A2542', out)
out = re.sub(r'<div aria-hidden="true" style="position: absolute; inset: 0; z-index: -2;[^"]*"></div>', '', out)
out = out.replace('</style>\n</helmet>', '@keyframes lf-breathe{0%,100%{transform:scale(1,1)}38%{transform:scale(1.015,1.075)}50%{transform:scale(1.015,1.075)}}@keyframes lf-breathe-head{0%,100%{transform:translateY(0) rotate(0)}38%{transform:translateY(-2px) rotate(-1deg)}50%{transform:translateY(-2px) rotate(-1deg)}}@keyframes lf-steam-rise{0%{transform:translateY(6px) scale(.6);opacity:0}22%{opacity:.75}65%{opacity:.4}100%{transform:translateY(-30px) scale(1.3,1.15);opacity:0}}@keyframes lf-steam-sway{0%{transform:translateX(-3px) skewX(8deg)}100%{transform:translateX(3px) skewX(-8deg)}}' + '\n</style>\n</helmet>')
pathlib.Path(sys.argv[2]).write_text(out)
print(len(out))
