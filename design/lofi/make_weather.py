"""Builds weather.py from the locked tod.py plus wx_block.py. tod.py itself is never changed."""
import pathlib
s = pathlib.Path('tod.py').read_text()
block = pathlib.Path('wx_block.py').read_text()
def rep(a_, b_, count=1):
    global s
    assert s.count(a_) >= 1, a_[:80]
    s = s.replace(a_, b_) if count == 'all' else s.replace(a_, b_, 1)
rep("W, H = 1280, 720", block + "\n_kf_raw = kf\ndef kf(name, prop, v):\n    v = wx_vals(name, prop, list(v))\n    KF[name] = {'prop': prop, 'values': v}\n    return _kf_raw(name, prop, v)\nW, H = 1280, 720")
rep('"translate(975px,480px)"])}>\')', '"translate(975px,480px)"])} opacity="{WX[\'sunvis\']}">\')')
rep("a('</g>')\n# distant hazy rooftops", "a(wx_extra_clouds())\na('</g>')\na(wx_sheet())\na(wx_bolt())\n# distant hazy rooftops")
rep("""    a(f'<rect x="{x}" y="{414-h}" width="{w}" height="{h}"/>')""", """    a(f'<rect x="{x}" y="{414-h}" width="{w}" height="{h}"/>'); ROOFS.append((x, 414-h, w))""", 'all')
rep("""    a(f'<polygon points="{x-4},{414-h} {x+w/2},{414-h-16} {x+w+4},{414-h}"/>')""", """    a(f'<polygon points="{x-4},{414-h} {x+w/2},{414-h-16} {x+w+4},{414-h}"/>'); PEAKS.append((x, 414-h, w))""")
rep("a('</g>')\na('<g fill=\"#7FA3D3\">')", "a('</g>')\na(wx_caps_flat())\na('<g fill=\"#7FA3D3\">')")
rep("a('</g>')\n# lit windows in the city", "a(wx_caps_peaks())\na('</g>')\n# lit windows in the city")
rep("a('</g>')  # end sky", "a(wx_fog())\na(wx_mound())\na(wx_rain())\na(wx_snow())\na(wx_drops())\na('</g>')  # end sky")
rep("phase_text(['−3° Clear', '2° Sunny', '0° Clear', '−5° Clear'], 'wx')", "phase_text(WX['text'], 'wx')")
rep("'<title>Lofi Time of Day</title>'", "f'<title>Lofi weather · {WX[\"name\"]}</title>'")
rep('''g = [f'<g style="animation: {anim} {dur}s ease-in-out infinite alternate"><g transform''', '''g = [f'<g style="{cloud_anim(cx, s)}"><g transform''')
rep("a(wx_sheet())\na(wx_bolt())", "a(wx_sheet())\na(wx_through())\na(wx_bolt())")
# under a grey sky the light patches on the floor are diffuse: blur them more
rep('''filter="url(#ar-blur4)" {bean_block("dawn"''', '''filter="url(#{'ar-blur10' if WX['cover'] > .5 else 'ar-blur4'})" {bean_block("dawn"''')
rep('''filter="url(#ar-blur4)" {bean_block("day"''', '''filter="url(#{'ar-blur10' if WX['cover'] > .5 else 'ar-blur4'})" {bean_block("day"''')
rep('''filter="url(#ar-blur4)" {bean_block("dusk"''', '''filter="url(#{'ar-blur10' if WX['cover'] > .5 else 'ar-blur4'})" {bean_block("dusk"''')
rep('''filter="url(#ar-blur4)" {bean_block("night"''', '''filter="url(#{'ar-blur10' if WX['cover'] > .5 else 'ar-blur4'})" {bean_block("night"''')
# record what the app needs to redraw live: stars, cloud placements
rep('    a(f\'<circle cx="{R2.uniform(520, 1040):.0f}" cy="{R2.uniform(38, 330):.0f}" r="{R2.uniform(.6, 1.8):.1f}" fill="#FFFFFF" opacity="{R2.uniform(.4, 1):.2f}" style="animation: lf-glow {R2.uniform(2, 5):.1f}s ease-in-out {R2.uniform(0, 3):.1f}s infinite"/>\')', '    _st = (R2.uniform(520, 1040), R2.uniform(38, 330), R2.uniform(.6, 1.8), R2.uniform(.4, 1), R2.uniform(2, 5), R2.uniform(0, 3))\n    STARS.append(dict(x=round(_st[0]), y=round(_st[1]), r=round(_st[2], 1), opacity=round(_st[3], 2), period=round(_st[4], 1), delay=round(_st[5], 1)))\n    a(f\'<circle cx="{_st[0]:.0f}" cy="{_st[1]:.0f}" r="{_st[2]:.1f}" fill="#FFFFFF" opacity="{_st[3]:.2f}" style="animation: lf-glow {_st[4]:.1f}s ease-in-out {_st[5]:.1f}s infinite"/>\')')
rep("def cloud(cx, cy, s, anim, dur):\n", "def cloud(cx, cy, s, anim, dur):\n    CLOUDS.append(dict(cx=cx, cy=cy, scale=s, speed=None))\n")
s += '''
# DUMP=<file>: also write the numbers the app redraws live, so nothing is copied by hand
if _os.environ.get('DUMP'):
    import json as _json
    pathlib.Path(_os.environ['DUMP']).write_text(_json.dumps(dict(
        weather=WXKEY, keyframes=KF, stars=STARS, clouds=CLOUDS, layout=LAYOUT,
        roofs=[dict(x=x, y=y, w=w) for x, y, w in ROOFS], peaks=[dict(x=x, y=y, w=w) for x, y, w in PEAKS],
        weathers=WEATHERS, tones=TONES, panes=[dict(x0=a, x1=b, y0=c, y1=d) for a, b, c, d in PANES]), indent=1, ensure_ascii=False))
'''
pathlib.Path('weather.py').write_text(s)
print('weather.py written')
