"""Puts the page together: phone/web/* -> phone/app/src/main/assets/index.html"""
import json, os
H = os.path.dirname(os.path.abspath(__file__)); W = os.path.join(H, 'web')
def f(n): return open(os.path.join(W, n), encoding='utf-8').read()
js = 'var ICONS=' + f('icons.json').strip() + ';\n' + f('links.js') + f('parse.js') + f('app.js')
assert '</script' not in js
open(os.path.join(H, 'app/src/main/assets/index.html'), 'w', encoding='utf-8').write(f('app.html').replace('/*CSS*/', f('app.css')).replace('/*JS*/', js))
