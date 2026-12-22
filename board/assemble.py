#!/usr/bin/env python3
"""Builds the Motu Board edition from the shared Motu code.

  assemble.py page OUT     write the finished web page to OUT (used for testing)
  assemble.py android      also set the Android project up as a separate app (used by the build)
"""
import base64, pathlib, shutil, sys
R = pathlib.Path(__file__).resolve().parent.parent
B = R / 'board'

def one(text, a, b, n=1):
    if text.count(a) != n:
        sys.exit('Motu Board: expected %d of %r, found %d. The shared code changed; update board/assemble.py.' % (n, a[:70], text.count(a)))
    return text.replace(a, b)

def page():
    t = (R / 'index.html').read_text(encoding='utf-8')
    css = (B / 'board.css').read_text(encoding='utf-8').replace('@@INTER@@', base64.b64encode((B / 'inter.woff2').read_bytes()).decode())
    t = one(t, '\n</style>\n</head>\n<body', '\n' + css + '\n</style>\n</head>\n<body')
    t = one(t, "'Nebula Motion, ' + NB_COL[nbColNow()].n", 'NB_COL[nbColNow()].n')
    m = '  /* ======================= wire up ======================= */'
    return one(t, m, (B / 'board.js').read_text(encoding='utf-8') + m)

def patch(rel, pairs):
    f = R / rel; t = f.read_text(encoding='utf-8')
    for p in pairs: t = one(t, *p)
    f.write_text(t, encoding='utf-8')

if sys.argv[1:2] == ['page']:
    pathlib.Path(sys.argv[2]).write_text(page(), encoding='utf-8')
elif sys.argv[1:] == ['android']:
    A = R / 'android/app/src/main'; (A / 'assets').mkdir(parents=True, exist_ok=True)
    (A / 'assets/index.html').write_text(page(), encoding='utf-8')
    shutil.copy(B / 'ic_launcher.png', A / 'res/mipmap-xxxhdpi/ic_launcher.png')
    J = 'android/app/src/main/java/com/prashant/motu/'
    patch('android/app/build.gradle', [("applicationId 'com.prashant.motu'", "applicationId 'com.prashant.motu.board'")])
    patch('android/app/src/main/AndroidManifest.xml', [('android:label="Motu"', 'android:label="Motu Board"', 2), ('android:authorities="com.prashant.motu.files"', 'android:authorities="com.prashant.motu.board.files"')])
    patch(J + 'MainActivity.java', [('releases/tags/latest', 'releases/tags/board')])
    patch(J + 'RemoteServer.java', [('PORT = 8765', 'PORT = 8766')])
else:
    sys.exit(__doc__)
