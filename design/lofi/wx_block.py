# ===================== WEATHER (spliced into a copy of tod.py by make_weather.py) =====================
import os as _os, math as _m
R3 = random.Random(123)   # weather details get their own RNG: the locked room never shifts

# One entry per weather look. Day and night versions of the old 15 collapse into one, because the loop already runs day and night.
#   cover   overcast sheet over the sky (0 = none)      tone   sheet colour family
#   sunvis  how much sun, moon and stars show through   direct strength of sun/moon patches on the floor
#   wash    daylight wash in the room                   gloom  0..1, darkens and desaturates room, clouds and roofs
#   lamps   lamp brightness [dawn, day, dusk, night]    text   clock-line weather per phase
WEATHERS = {
 'clear':      dict(name='Clear', codes='codes 0–1 (Sun + Clear night)', cover=0, tone='light', sunvis=1, direct=1, wash=1, gloom=0, lamps=[.5, 0, .7, 1],
                    text=['−3° Clear', '2° Sunny', '0° Clear', '−5° Clear']),
 'partly':     dict(name='Partly cloudy', codes='code 2 (day + night)', cover=0, tone='light', sunvis=.9, direct=.75, wash=.95, gloom=.1, lamps=[.5, 0, .7, 1], clouds=True,
                    text=['−2° Partly cloudy', '3° Partly cloudy', '1° Partly cloudy', '−3° Partly cloudy']),
 'cloudy':     dict(name='Cloudy', codes='code 3 (day + night)', cover=.9, tone='grey', sunvis=.08, direct=.1, wash=.7, gloom=.5, lamps=[.65, .3, .8, 1], clouds=True,
                    text=['0° Cloudy', '2° Cloudy', '1° Cloudy', '0° Cloudy']),
 'fog':        dict(name='Fog', codes='codes 45, 48', cover=.75, tone='light', sunvis=.22, direct=.18, wash=.75, gloom=.45, lamps=[.7, .35, .85, 1], fog=True,
                    text=['1° Fog', '3° Fog', '2° Fog', '1° Fog']),
 'drizzle':    dict(name='Drizzle (light rain)', codes='codes 51–55', cover=.85, tone='grey', sunvis=.1, direct=.12, wash=.65, gloom=.55, lamps=[.8, .5, .9, 1],
                    rain=[(14, 9, 1, .30, 2.0), (16, 12, 1.2, .36, 1.6)], drops=30, trickles=2,
                    text=['4° Drizzle', '6° Drizzle', '5° Drizzle', '4° Drizzle']),
 'rain':       dict(name='Rain', codes='codes 61, 63, 80, 81', cover=.92, tone='dark', sunvis=.04, direct=.06, wash=.55, gloom=.75, lamps=[.8, .5, .9, 1],
                    rain=[(30, 14, 1, .28, 1.3), (34, 20, 1.3, .38, 1.0), (16, 26, 1.6, .45, .8)], drops=55, trickles=5,
                    text=['5° Rain', '7° Rain', '6° Rain', '5° Rain']),
 'heavyrain':  dict(name='Heavy rain', codes='codes 65, 82', cover=.96, tone='dark', sunvis=0, direct=.03, wash=.45, gloom=.9, lamps=[.85, .55, .95, 1],
                    rain=[(50, 18, 1, .30, .9), (56, 26, 1.4, .42, .7), (30, 34, 1.8, .5, .55)], drops=80, trickles=8, slant=14,
                    text=['6° Heavy rain', '8° Heavy rain', '7° Heavy rain', '6° Heavy rain']),
 'storm':      dict(name='Thunderstorm', codes='codes 95–99', cover=.98, tone='storm', sunvis=0, direct=.03, wash=.4, gloom=1, lamps=[.85, .6, .95, 1],
                    rain=[(50, 18, 1, .30, .85), (56, 26, 1.4, .42, .65), (30, 34, 1.8, .5, .5)], drops=80, trickles=8, slant=18, bolt=True,
                    text=['12° Thunderstorm', '14° Thunderstorm', '13° Thunderstorm', '12° Thunderstorm']),
 'sleet':      dict(name='Sleet / freezing rain', codes='codes 56–57, 66–67', cover=.92, tone='grey', sunvis=.04, direct=.06, wash=.55, gloom=.75, lamps=[.8, .5, .9, 1],
                    rain=[(20, 14, 1, .28, 1.2), (20, 20, 1.3, .36, .95)], pellets=[(40, 1.6, .85, 2.4)], drops=40, trickles=3, snowcap=.45,
                    text=['0° Freezing rain', '1° Freezing rain', '0° Freezing rain', '−1° Freezing rain']),
 'flurries':   dict(name='Flurries (light snow)', codes='codes 71, 77, 85', cover=.6, tone='light', sunvis=.4, direct=.35, wash=.85, gloom=.3, lamps=[.6, .2, .8, 1],
                    snow=[(16, 1.4, .7, 16), (10, 2.2, .85, 12)], snowcap=.55, mound=2,
                    text=['−3° Flurries', '−2° Flurries', '−2° Flurries', '−4° Flurries']),
 'snow':       dict(name='Snow', codes='code 73', cover=.85, tone='light', sunvis=.1, direct=.12, wash=.8, gloom=.45, lamps=[.7, .35, .85, 1],
                    snow=[(40, 1.3, .6, 14), (30, 2.1, .8, 11), (14, 3.0, .95, 9)], snowcap=.95, mound=6,
                    text=['−4° Snow', '−3° Snow', '−3° Snow', '−5° Snow']),
 'heavysnow':  dict(name='Heavy snow', codes='codes 75, 86', cover=.94, tone='light', sunvis=0, direct=.06, wash=.7, gloom=.6, lamps=[.75, .45, .9, 1],
                    snow=[(80, 1.4, .6, 10), (60, 2.3, .8, 8), (28, 3.4, .95, 6.5)], snowcap=1, mound=11, slant=10,
                    text=['−6° Heavy snow', '−5° Heavy snow', '−5° Heavy snow', '−7° Heavy snow']),
}
# Round 2: sun and moon stay findable through weather, and their light still reaches the floor (softly).
#   sunvis  crisp sun/moon/stars behind the cloud     direct  floor light patches     thru  soft glow seen through the cloud
#   wind    how fast the clouds drift across
for _k, (_sv, _d, _t, _w) in {'cloudy': (.3, .3, .75, 1), 'fog': (.4, .3, .7, .7), 'drizzle': (.3, .28, .7, 1.1),
                              'rain': (.2, .2, .55, 1.3), 'heavyrain': (.14, .14, .4, 1.6), 'storm': (.12, .12, .35, 2),
                              'sleet': (.2, .2, .5, 1.3), 'flurries': (.55, .5, .8, 1), 'snow': (.3, .3, .65, 1), 'heavysnow': (.2, .2, .45, 1.3)}.items():
    WEATHERS[_k].update(sunvis=_sv, direct=_d, thru=_t, wind=_w)
WXKEY = _os.environ.get('WEATHER', 'rain')
WX = WEATHERS[WXKEY]
G = WX['gloom']
TONES = {'light': ['#A9A1B0', '#C9CFD8', '#9F909A', '#232A40'], 'grey': ['#8F899A', '#A6AFBC', '#867784', '#1A2034'],
         'dark': ['#6F6B7B', '#7E8797', '#685C69', '#121726'], 'storm': ['#4E4B5D', '#5B6373', '#4D4453', '#0C101C']}

def _scale(s, fn, f):
    return re.sub(rf'{fn}\(([\d.]+)\)', lambda mm: f'{fn}({float(mm.group(1)) * f:.3f})', s)
def wx_vals(name, prop, v):
    """Weather adjusts the locked time-of-day keyframes instead of redrawing anything."""
    d, vis, L = WX['direct'], WX['sunvis'], WX['lamps']
    if name in ('tod-patch-dawn', 'tod-patch-day', 'tod-patch-dusk', 'tod-pots-dawn', 'tod-pots-day', 'tod-pots-dusk', 'tod-shade-dawn', 'tod-hi-win'):
        return [x * d for x in v]                                   # direct sunlight and the shadows it casts
    if name in ('tod-bshadow-dawn', 'tod-bshadow-day', 'tod-dshadow-dawn', 'tod-dshadow-day'):
        return [x * max(d, .35) for x in v]                         # a soft contact shadow stays under grey skies
    if name in ('tod-patch-night', 'tod-stars', 'tod-moon'):
        return [x * vis for x in v]
    if name == 'tod-wash':
        return [x * WX['wash'] for x in v]
    if name == 'tod-lamps':
        return L
    if name == 'tod-hi-lamp':
        return [v[0], max(v[1], L[1] * .5), v[2], v[3]]
    if name == 'tod-shade-lamp':
        return [v[0], max(v[1], L[1] * .35), v[2], v[3]]
    if name == 'tod-citylights' and WX.get('fog'):
        return [x * .45 for x in v]
    if name == 'tod-room':
        bf = [1 - .15 * G, 1 - .24 * G, 1 - .15 * G, 1 - .06 * G]
        return [_scale(_scale(s, 'brightness', bf[i]), 'saturate', 1 - .3 * G) for i, s in enumerate(v)]
    if name == 'tod-clouds':
        return [_scale(_scale(s, 'brightness', 1 - .3 * G), 'saturate', 1 - .7 * G) for s in v]
    if name == 'tod-roofs':
        return [_scale(_scale(s, 'brightness', 1 - .3 * G), 'saturate', 1 - .8 * G) for s in v]
    return v

def drift(cx, half, speed):
    """Endless left-to-right drift across the glass: enters and leaves fully outside the window, so the loop never pops.
    A negative delay puts the shape exactly where the layout drew it at the start."""
    a, b = 516 - half - cx, 1044 + half - cx
    speed *= WX.get('wind', 1)
    dur = (b - a) / speed
    name = _name('drift')
    CSS.append(f'@keyframes {name}{{from{{transform:translateX({a:.0f}px)}}to{{transform:translateX({b:.0f}px)}}}}')
    return f'animation: {name} {dur:.1f}s linear {-(-a) / (b - a) * dur:.1f}s infinite'
R4 = random.Random(5)    # cloud speeds only, so nothing else shifts
CLOUD_PACE = [.5, 1.6, .8, 2.2, 1.1, .65, 1.9, 1.3]   # a deliberate spread: some crawl, some hurry
def cloud_anim(cx, s):
    pace = CLOUD_PACE[_uid[0] % len(CLOUD_PACE)] * R4.uniform(.9, 1.1)
    speed = 4 * pace * (.7 + .4 * s)
    if CLOUDS and CLOUDS[-1].get('speed') is None:
        CLOUDS[-1]['speed'] = round(speed, 3)                  # px/s before wind
    return drift(cx, 150 * s, speed)     # nearer (bigger) clouds also move a little faster

def wx_through():
    """Sun and moon seen through cloud, fog or snow: a soft diffuse glow that still follows the sun's path and the real moon phase."""
    t = WX.get('thru', 0)
    if not t:
        return ''
    sun = (f'<g class="lf-t" style="animation-name:tod-sun" opacity="{t}">'
           '<circle r="120" fill="#FFF4DC" opacity=".45" filter="url(#ar-blur24)"/>'
           f'<circle r="100" fill="#FF9A55" filter="url(#ar-blur24)" {kf("wx-thru-warm", "opacity", [.6, 0, .7, 0])}/>'
           '<circle r="30" fill="#FFFBEC" opacity=".8" filter="url(#ar-blur10)"/>'
           '<circle r="22" fill="#FFFDF5" opacity=".55" filter="url(#ar-blur4)"/></g>')
    moon = (f'<g {kf("wx-moonthru", "opacity", [0, 0, 0, t])}>'
            '<circle cx="790" cy="88" r="60" fill="#DDE6FF" opacity=".35" filter="url(#ar-blur24)"/>'
            '<path d="{{ moonPath }}" fill="#F4F1E4" opacity=".75" filter="url(#ar-blur4)"/></g>')
    return sun + moon

ROOFS, PEAKS = [], []
KF, STARS, CLOUDS = {}, [], []
LAYOUT = {}   # the weather's own shapes, recorded for the app (written by DUMP); recording never changes a draw
_uid = [0]
def _name(p):
    _uid[0] += 1
    return f'wx-{p}{_uid[0]}'

def wx_extra_clouds():
    if not WX.get('clouds'):
        return ''
    return (cloud(760, 180, 1.0, 'lf-drift-slow', 75) + cloud(980, 290, .8, 'lf-drift', 85)
            + cloud(600, 60, .9, 'lf-drift', 95) + cloud(860, 70, .7, 'lf-drift-slow', 65))

def wx_sheet():
    """Overcast: a soft grey sheet over the sky, with slow darker and lighter masses drifting in it."""
    if not WX['cover']:
        return ''
    c = WX['cover']
    s = [f'<g opacity="{c}">', f'<rect x="500" y="20" width="560" height="420" {kf("wx-sheet", "fill", TONES[WX["tone"]])}/>']
    s.append('<linearGradient id="wx-top" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#05070E" stop-opacity=".35"/><stop offset=".6" stop-color="#05070E" stop-opacity="0"/></linearGradient>')
    s.append('<rect x="500" y="20" width="560" height="420" fill="url(#wx-top)"/>')
    s.append(f'<g filter="url(#ar-blur24)" {kf("wx-masses", "opacity", [1, 1, 1, .45])}>')
    for i in range(7):
        x, y = R3.uniform(480, 1040), R3.uniform(40, 300)
        dark = i % 2 == 0
        rx = R3.uniform(90, 160)
        speed = R4.uniform(2, 8)
        anim = drift(x, rx + 60, speed)
        ry = R3.uniform(30, 55)
        LAYOUT.setdefault('masses', []).append(dict(cx=round(x), cy=round(y), rx=round(rx), ry=round(ry), dark=dark, speed=round(speed, 3)))
        s.append(f'<g style="{anim}">'
                 f'<ellipse cx="{x:.0f}" cy="{y:.0f}" rx="{rx:.0f}" ry="{ry:.0f}" fill="{"#141826" if dark else "#FFFFFF"}" opacity="{(.28 if dark else .16):.2f}"/></g>')
    s.append('</g></g>')
    return ''.join(s)

def wx_bolt():
    """Thunderstorm: one bolt far away in the sky, with the sky behind the rooftops flashing. The room itself never flashes."""
    if not WX.get('bolt'):
        return ''
    CSS.append('@keyframes wx-bolt{0%,88%,100%{opacity:0}88.6%{opacity:1}89.6%{opacity:.15}90.4%{opacity:.85}92.5%{opacity:0}}')
    CSS.append('@keyframes wx-flash{0%,88%,100%{opacity:0}88.6%{opacity:.42}89.6%{opacity:.08}90.4%{opacity:.32}93.5%{opacity:0}}')
    pts = '742,36 728,110 748,112 720,200 738,202 706,300'
    return ('<rect x="500" y="20" width="560" height="420" fill="#DCE3FF" style="opacity: 0; animation: wx-flash 9s linear 2s infinite"/>'
            '<g style="opacity: 0; animation: wx-bolt 9s linear 2s infinite">'
            f'<polyline points="{pts}" fill="none" stroke="#C9D6FF" stroke-width="9" opacity=".5" filter="url(#ar-blur4)"/>'
            f'<polyline points="{pts}" fill="none" stroke="#FFFFFF" stroke-width="2.6" stroke-linejoin="round"/>'
            '<polyline points="728,110 712,150" fill="none" stroke="#FFFFFF" stroke-width="1.6"/></g>')

def wx_caps_flat():
    if not WX.get('snowcap'):
        return ''
    return '<g id="wx-caps-flat" fill="#F3F6FB" opacity="{:.2f}">'.format(WX['snowcap']) + ''.join(
        f'<rect x="{x}" y="{y - 2.5:.1f}" width="{w}" height="{2 + 3 * WX["snowcap"]:.1f}" rx="1.5"/>' for x, y, w in ROOFS[:len(ROOFS) - len(PEAKS)]) + '</g>'
def wx_caps_peaks():
    if not WX.get('snowcap'):
        return ''
    sw = 2 + 3 * WX['snowcap']
    return f'<g id="wx-caps-peaks" fill="none" stroke="#F3F6FB" stroke-width="{sw:.1f}" stroke-linejoin="round" stroke-linecap="round" opacity="{WX["snowcap"]:.2f}">' + ''.join(
        f'<polyline points="{x-3},{y} {x + w/2:.0f},{y-15} {x+w+3},{y}"/>' for x, y, w in PEAKS) + '</g>'

def wx_fog():
    if not WX.get('fog'):
        return ''
    CSS.append('@keyframes wx-fog{0%{transform:translateX(-40px)}100%{transform:translateX(40px)}}')
    tone = ['#BDB2BA', '#D6DBE2', '#B6A6AB', '#2E354C']
    attr = kf('wx-fogtone', 'fill', tone)
    s = ['<g filter="url(#ar-blur10)">']
    for i, (y, h, op) in enumerate([(90, 90, .28), (170, 80, .45), (240, 70, .55), (300, 70, .5), (350, 80, .55), (385, 40, .6)]):
        s.append(f'<g style="animation: wx-fog {R3.uniform(30, 55):.0f}s ease-in-out {-i * 7}s infinite alternate">'
                 f'<rect x="440" y="{y}" width="680" height="{h}" opacity="{op}" {attr}/></g>')
    s.append('</g>')
    s.append(f'<rect x="500" y="20" width="560" height="420" opacity=".3" {attr}/>')   # an even veil over everything
    return ''.join(s)

def _tile(items_fn, dx, Hh, name, dur, extra=''):
    """A sheet of particles drawn twice, one tile apart, sliding by exactly one tile: a seamless endless fall from one animation."""
    CSS.append(f'@keyframes {name}{{from{{transform:translate(0,0)}}to{{transform:translate({dx:.1f}px,{Hh}px)}}}}')
    return f'<g style="animation: {name} {dur}s linear infinite{extra}">' + items_fn(0, 0) + items_fn(-dx, -Hh) + '</g>'

def wx_rain():
    if not WX.get('rain'):
        return ''
    th = _m.radians(WX.get('slant', 10)); Hh = 440
    dx = -Hh * _m.tan(th)
    s = [f'<g {kf("wx-rainvis", "opacity", [.85, 1, .85, .6])}>']
    for n, ln, wd, al, dur in WX['rain']:
        pts = [(R3.uniform(460, 1120 - dx), R3.uniform(0, Hh)) for _ in range(n)]
        LAYOUT.setdefault('rain', []).append(dict(length=ln, width=wd, alpha=round(min(.85, al * 1.6), 2), seconds=dur,
                                                  points=[[round(x), round(y)] for x, y in pts]))
        vx, vy = -_m.sin(th) * ln, _m.cos(th) * ln
        def items(ox, oy, pts=pts, vx=vx, vy=vy, wd=wd, al=al):
            return f'<g stroke="#CFDDF5" stroke-width="{wd}" stroke-linecap="round" opacity="{min(.85, al * 1.6):.2f}">' + ''.join(
                f'<line x1="{x+ox:.0f}" y1="{y+oy:.0f}" x2="{x+ox+vx:.0f}" y2="{y+oy+vy:.0f}"/>' for x, y in pts) + '</g>'
        s.append(_tile(items, dx, Hh, _name('rain'), dur))
    s.append('</g>')
    return ''.join(s)

def _flakes(spec, kind):
    th = _m.radians(WX.get('slant', 0)); Hh = 440
    dx = -Hh * _m.tan(th)
    s = []
    for n, r, al, dur in spec:
        pts = [(R3.uniform(470, 1100 - dx), R3.uniform(0, Hh), r * R3.uniform(.75, 1.25)) for _ in range(n)]
        def items(ox, oy, pts=pts, al=al):
            return f'<g fill="#FFFFFF" opacity="{al}">' + ''.join(f'<circle cx="{x+ox:.0f}" cy="{y+oy:.0f}" r="{rr:.1f}"/>' for x, y, rr in pts) + '</g>'
        sway = _name('sway')
        amp = 0 if kind == 'pellet' else 6 + r * 2
        CSS.append(f'@keyframes {sway}{{0%{{transform:translateX(-{amp:.0f}px)}}100%{{transform:translateX({amp:.0f}px)}}}}')
        sway_s = R3.uniform(3, 5.5)
        LAYOUT.setdefault('snow' if kind == 'snow' else 'pellets', []).append(dict(
            alpha=al, seconds=dur, sway=round(amp), swaySeconds=round(sway_s, 1), points=[[round(x), round(y), round(rr, 1)] for x, y, rr in pts]))
        s.append(f'<g style="animation: {sway} {sway_s:.1f}s ease-in-out infinite alternate">' + _tile(items, dx, Hh, _name(kind), dur) + '</g>')
    return ''.join(s)
def wx_snow():
    s = ''
    if WX.get('snow'):
        s += _flakes(WX['snow'], 'snow')
    if WX.get('pellets'):
        s += _flakes(WX['pellets'], 'pellet')
    return f'<g {kf("wx-snowvis", "opacity", [.9, 1, .9, .6])}>' + s + '</g>' if s else ''

PANES_LO = [(516, 688), (698, 862), (872, 1044)]
PANES = [(x0, x1, y0, y1) for x0, x1 in PANES_LO for y0, y1 in [(34, 140), (149, 414)]]
def wx_mound():
    """Snow piled on the outside sill, along the bottom of the lower panes."""
    h = WX.get('mound', 0)
    if not h:
        return ''
    s = [f'<g {kf("wx-mound", "filter", ["brightness(.85)", "brightness(1)", "brightness(.78)", "brightness(.4)"])}>']
    for x0, x1 in PANES_LO:
        n = 5; seg = (x1 - x0) / n
        d = f'M{x0} 415 L{x0} {415 - h * .6:.1f} '
        for i in range(n):
            xa = x0 + seg * i; xb = xa + seg
            d += f'Q{xa + seg / 2:.1f} {415 - h * R3.uniform(.9, 1.35):.1f} {xb:.1f} {415 - h * R3.uniform(.55, .85):.1f} '
        d += f'L{x1} 415 Z'
        LAYOUT.setdefault('mound', []).append(d)
        s.append(f'<path d="{d}" fill="#EEF2F8"/><path d="{d}" fill="none" stroke="#FFFFFF" stroke-width="1.2" opacity=".8"/>')
    s.append('</g>')
    return ''.join(s)

def wx_drops():
    """Raindrops beading on the glass, with a few running down."""
    n = WX.get('drops', 0)
    if not n:
        return ''
    s = [f'<g {kf("wx-dropvis", "opacity", [.85, 1, .85, .55])}>']
    for _ in range(n):
        x0, x1, y0, y1 = R3.choice(PANES)
        x, y, r = R3.uniform(x0 + 4, x1 - 4), R3.uniform(y0 + 4, y1 - 4), R3.uniform(1.2, 3.4)
        LAYOUT.setdefault('drops', []).append([round(x, 1), round(y, 1), round(r, 1)])
        s.append(f'<ellipse cx="{x:.1f}" cy="{y:.1f}" rx="{r:.1f}" ry="{r * 1.18:.1f}" fill="#DCE8FF" opacity=".22"/>'
                 f'<ellipse cx="{x:.1f}" cy="{y + r * .45:.1f}" rx="{r * .8:.1f}" ry="{r * .5:.1f}" fill="#0A1022" opacity=".22"/>'
                 f'<circle cx="{x - r * .35:.1f}" cy="{y - r * .4:.1f}" r="{max(.5, r * .3):.1f}" fill="#FFFFFF" opacity=".7"/>')
    CSS.append('@keyframes wx-trickle{0%{transform:translateY(0);opacity:0}8%{opacity:1}80%{opacity:1}100%{transform:translateY(130px);opacity:0}}')
    s.append('<linearGradient id="wx-trail" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#DCE8FF" stop-opacity="0"/><stop offset="1" stop-color="#DCE8FF" stop-opacity=".35"/></linearGradient>')
    for i in range(WX.get('trickles', 0)):
        x0, x1, y0, y1 = R3.choice(PANES[1::2])                       # tall lower panes
        x, y = R3.uniform(x0 + 8, x1 - 8), R3.uniform(y0 + 10, y0 + 90)
        dur = R3.uniform(5, 9)
        delay = -R3.uniform(0, dur)
        LAYOUT.setdefault('trickles', []).append(dict(x=round(x, 1), y=round(y, 1), seconds=round(dur, 1), delay=round(delay, 1)))
        s.append(f'<g style="animation: wx-trickle {dur:.1f}s ease-in {delay:.1f}s infinite">'
                 f'<rect x="{x - 1:.1f}" y="{y - 34:.1f}" width="2" height="34" rx="1" fill="url(#wx-trail)"/>'
                 f'<ellipse cx="{x:.1f}" cy="{y:.1f}" rx="2.6" ry="3.2" fill="#DCE8FF" opacity=".45"/>'
                 f'<circle cx="{x - .9:.1f}" cy="{y - 1.1:.1f}" r=".9" fill="#FFFFFF" opacity=".85"/></g>')
    s.append('</g>')
    return ''.join(s)
# ===================== end WEATHER =====================
