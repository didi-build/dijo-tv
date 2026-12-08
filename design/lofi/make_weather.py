"""Builds weather.py from the locked tod.py plus wx_block.py. tod.py itself is never changed."""
import pathlib
s = pathlib.Path('tod.py').read_text()
block = pathlib.Path('wx_block.py').read_text()
def rep(a_, b_, count=1):
    global s
    assert s.count(a_) >= 1, a_[:80]
    s = s.replace(a_, b_) if count == 'all' else s.replace(a_, b_, 1)
rep("W, H = 1280, 720", block + "\n_kf_raw = kf\ndef kf(name, prop, v):\n    return _kf_raw(name, prop, wx_vals(name, prop, list(v)))\nW, H = 1280, 720")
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
pathlib.Path('weather.py').write_text(s)
print('weather.py written')
