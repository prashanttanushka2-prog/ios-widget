  /* ======================= Motu Board: a light board of live cards =======================
     Added to the shared app by board/assemble.py. Everything behind the home screen is the shared code. */
  document.documentElement.setAttribute('data-board', '1');
  uiLook = function () { return 'motion'; };
  NB_COL = {
    paper: { n: 'Light', p: ['#dfe6ff', '#4f7df5', '#2b3fb5', 'rgba(79,125,245,.3)'], e: '#2b3fb5', h: '#fff', a: '79,125,245', b: '79,125,245', t: '79,125,245', w: '255,255,255', s: '79,125,245', d: '#f3f3f3' },
    coal: { n: 'Dark', p: ['#dfe6ff', '#4f7df5', '#2b3fb5', 'rgba(79,125,245,.3)'], e: '#2b3fb5', h: '#fff', a: '79,125,245', b: '79,125,245', t: '79,125,245', w: '255,255,255', s: '79,125,245', d: '#141415' }
  };
  NB_COL.midnight = NB_COL.paper; nbCol = 'paper';
  function bdUi() { if (uiCfg.day !== 'paper' && uiCfg.day !== 'coal') { uiCfg.day = 'paper'; } if (uiCfg.eve !== 'paper' && uiCfg.eve !== 'coal') { uiCfg.eve = 'same'; } }
  bdUi();
  nbColApply = function () { bdUi(); var c = uiCfg.eve !== 'same' && nbIsEve() ? uiCfg.eve : uiCfg.day; document.documentElement.setAttribute('data-col', c); nbCol = c; colPaint(); };
  colPaint = function () {
    colMake(); var b = $('colrow'), h; if (!b) { return; }
    function row(at, cur, o) { var i, s = ''; for (i = 0; i < o.length; i++) { s += '<button type="button" class="sw' + (cur === o[i][0] ? ' on' : '') + '" aria-pressed="' + (cur === o[i][0]) + '" data-' + at + '="' + o[i][0] + '"><i style="background:' + o[i][2] + ';border:1px solid rgba(128,128,128,.4);box-sizing:border-box"></i>' + o[i][1] + '</button>'; } return '<div class="cw">' + s + '</div>'; }
    h = '<b>Day</b>' + row('cd', uiCfg.day, [['paper', 'Light', '#fff'], ['coal', 'Dark', '#1f1f21']]) + '<b>Evening</b>' + row('ce', uiCfg.eve, [['same', 'Same as day', 'linear-gradient(90deg,#fff 50%,#1f1f21 50%)'], ['paper', 'Light', '#fff'], ['coal', 'Dark', '#1f1f21']]) + '<p>Evening runs from sunset to 6 am.</p>';
    if (b._h !== h) { b._h = h; b.innerHTML = h; }
  };
  /* the route picture, in light colors */
  rcH = function () { return 74; };
  var _rcg = rcGoogle; rcGoogle = function (dir, cb) { _rcg(dir, function (o, m) { if (o && o.img) { o.img = o.img.replace('size=190x', 'size=150x').replace(/0x1b2150/g, '0xf1f1f1').replace(/0xaab4dc/g, '0x777777').replace(/0x0c1130/g, '0xdde6f2').replace(/0x3a4486/g, '0xffffff').replace(/0x8ff3ffff/g, '0x3f83f0ff').replace(/weight:5/, 'weight:4'); } cb(o, m); }); };

  /* ---- drawings ---- */
  var BDN = 0;
  function bdRad(id, a, b, c) { return '<radialGradient id="' + id + '" cx=".34" cy=".28" r=".85"><stop offset="0" stop-color="' + a + '"/><stop offset=".48" stop-color="' + b + '"/><stop offset="1" stop-color="' + c + '"/></radialGradient>'; }
  function bdArt(k) {
    var p = 'bg' + (++BDN), d = '', g = '', s = function (x) { return 'url(#' + p + x + ')'; }, leaf = function (x, y, r) { return '<path transform="translate(' + x + ' ' + y + ') rotate(' + r + ')" d="M0 0c4-11 17-15 28-11C24 0 11 6 0 0z" fill="' + s('l') + '"/>'; };
    var shine = function (x, y, rx, ry, r) { return '<ellipse cx="' + x + '" cy="' + y + '" rx="' + rx + '" ry="' + ry + '" transform="rotate(' + (r || -35) + ' ' + x + ' ' + y + ')" fill="#fff" opacity=".42"/>'; };
    d = bdRad(p + 'l', '#8fdc74', '#3fa34a', '#1f6d33') + '<radialGradient id="' + p + 's"><stop offset="0" stop-color="#000" stop-opacity=".22"/><stop offset="1" stop-color="#000" stop-opacity="0"/></radialGradient>';
    if (k === 'aam') { d += bdRad(p + 'a', '#ffe27a', '#ffb42e', '#e2622a'); g = '<path d="M84 26c24 4 36 30 27 54-9 24-36 38-60 31C31 105 17 92 17 82c0-7 8-9 15-14 12-9 12-22 23-32 8-8 18-12 29-10z" fill="' + s('a') + '"/>' + shine(62, 50, 8, 16, 38) + '<path d="M85 28c-1-6 1-10 5-13" stroke="#7a5230" stroke-width="4.500" stroke-linecap="round" fill="none"/>' + leaf(89, 18, 14); }
    else if (k === 'seb') { d += bdRad(p + 'a', '#ff9a86', '#e23b36', '#96161f'); g = '<path d="M68 40c10-9 40-8 42 22 1 26-18 52-32 50-5-1-6-3-10-3s-5 2-10 3c-14 2-33-24-32-50 2-30 32-31 42-22z" fill="' + s('a') + '"/>' + shine(46, 58, 8, 15, 24) + '<path d="M68 42c-1-9 1-17 7-23" stroke="#6b4327" stroke-width="5" stroke-linecap="round" fill="none"/>' + leaf(73, 28, 12); }
    else if (k === 'kela') { d += bdRad(p + 'a', '#fff0a0', '#ffd23a', '#d69a14'); g = '<path d="M34 28c4-4 10-4 12 1 4 34 26 52 62 52 7 0 8 7 3 10-44 25-92-14-77-63z" fill="' + s('a') + '"/><path d="M40 40c4 32 26 50 58 53" stroke="#fff" stroke-width="5" stroke-linecap="round" opacity=".45" fill="none"/><path d="M35 29l3-9 7 1 1 9z" fill="#7a5a22"/><path d="M107 80l6 1-1 9-6 1z" fill="#7a5a22"/>'; }
    else if (k === 'santara') { d += bdRad(p + 'a', '#ffd08a', '#ff962b', '#cf5a10'); g = '<circle cx="68" cy="70" r="42" fill="' + s('a') + '"/>' + shine(51, 50, 9, 14, 35) + '<circle cx="70" cy="31" r="4" fill="#4f7a2c"/>' + leaf(72, 30, -4); }
    else if (k === 'suraj') { d += bdRad(p + 'a', '#fff2a8', '#ffc62f', '#f08c12'); for (var i = 0; i < 12; i++) { g += '<rect x="63" y="8" width="10" height="21" rx="5" fill="#ffb52b" transform="rotate(' + i * 30 + ' 68 68)"/>'; } g += '<circle cx="68" cy="68" r="33" fill="' + s('a') + '"/>' + shine(56, 54, 7, 11, 40); }
    else if (k === 'chaand') { d += bdRad(p + 'a', '#fffdf0', '#f0e2b4', '#b79f63'); g = '<path d="M88 24a46 46 0 1 0 24 62A38 38 0 0 1 88 24z" fill="' + s('a') + '"/><circle cx="52" cy="66" r="6" fill="#c9b27a" opacity=".5"/><circle cx="66" cy="92" r="8" fill="#c9b27a" opacity=".45"/><circle cx="48" cy="86" r="4" fill="#c9b27a" opacity=".5"/><path d="M102 34l3 8 8 3-8 3-3 8-3-8-8-3 8-3z" fill="#ffcf4a"/>'; }
    else if (k === 'machhli') { d += bdRad(p + 'a', '#ffc48a', '#ff7a3c', '#c93f1c'); g = '<path d="M96 68l25-20c4 13 4 27 0 40z" fill="#f0662e"/><path d="M52 44c8-14 24-16 34-10l-8 14z" fill="#f0662e"/><path d="M14 68c12-24 34-30 52-28 18 2 30 14 38 28-8 14-20 26-38 28-18 2-40-4-52-28z" fill="' + s('a') + '"/><path d="M56 42c8 16 8 36 0 52M76 42c8 16 8 36 0 52" stroke="#fff" stroke-width="7" opacity=".85" fill="none"/><circle cx="35" cy="62" r="7" fill="#fff"/><circle cx="34" cy="62" r="3.600" fill="#1c1c1c"/>'; }
    else if (k === 'phool') { d += bdRad(p + 'a', '#ffb0b8', '#ec4a63', '#a91d3f') + bdRad(p + 'b', '#fff0a0', '#ffc531', '#cf8a10'); g = '<path d="M68 76c2 18 0 30-4 44" stroke="#3d9447" stroke-width="6" stroke-linecap="round" fill="none"/>' + leaf(67, 108, -6); for (var j = 0; j < 6; j++) { g += '<ellipse cx="68" cy="33" rx="14" ry="20" fill="' + s('a') + '" transform="rotate(' + j * 60 + ' 68 55)"/>'; } g += '<circle cx="68" cy="55" r="12.500" fill="' + s('b') + '"/>'; }
    else if (k === 'ghar') { d += bdRad(p + 'a', '#fff6e4', '#f2dcb6', '#c9a673') + bdRad(p + 'b', '#ff9b84', '#dc4a3a', '#93261f'); g = '<rect x="88" y="26" width="13" height="26" rx="2" fill="#b8473a"/><rect x="32" y="56" width="74" height="56" rx="5" fill="' + s('a') + '"/><path d="M64 20c3-2.500 6-2.500 9 0l45 37c4 4 2 10-4 10H23c-6 0-8-6-4-10z" fill="' + s('b') + '"/><rect x="58" y="80" width="21" height="32" rx="4" fill="#4a7fd6"/><rect x="39" y="76" width="13" height="14" rx="3" fill="#9fd0f5"/><rect x="86" y="76" width="13" height="14" rx="3" fill="#9fd0f5"/>'; }
    else if (k === 'gubbara') { d += bdRad(p + 'a', '#a8c6ff', '#3f83f0', '#1b45a5'); g = '<path d="M68 98c-6 8 6 13 0 23" stroke="#9a9a9a" stroke-width="2.500" fill="none" stroke-linecap="round"/><path d="M68 14c22 0 36 17 36 38 0 22-20 40-36 40S32 74 32 52c0-21 14-38 36-38z" fill="' + s('a') + '"/><path d="M61 98l7-8 7 8z" fill="#2458c4"/>' + shine(52, 38, 7, 14, 24); }
    else if (k === 'naav') { d += bdRad(p + 'a', '#ff9b84', '#dc4a3a', '#8f2520') + bdRad(p + 'b', '#ffffff', '#eef1f6', '#c2ccd9'); g = '<rect x="65" y="14" width="5" height="70" rx="2.500" fill="#8a5a35"/><path d="M74 20c18 10 30 30 33 50H74z" fill="' + s('b') + '"/><path d="M61 32C49 42 38 56 34 70h27z" fill="#ffd45a"/><path d="M20 80h96c-4 18-16 28-30 28H50c-14 0-26-10-30-28z" fill="' + s('a') + '"/><path d="M12 114c9-6 18-6 28 0s18 6 28 0 18-6 28 0 18 6 28 0" stroke="#58a6f0" stroke-width="6" stroke-linecap="round" fill="none"/>'; }
    else { d += bdRad(p + 'a', '#fff2a8', '#ffcb2e', '#dd8d0c'); g = '<path d="M68 16c3 0 5 2 7 6l11 23 25 4c8 1 10 8 4 13L97 80l4 25c1 8-5 11-11 7l-22-12-22 12c-6 4-12 1-11-7l4-25-18-18c-6-5-4-12 4-13l25-4 11-23c2-4 4-6 7-6z" fill="' + s('a') + '"/>' + shine(54, 56, 6, 11, 30); }
    return '<svg viewBox="0 0 136 136" aria-hidden="true"><defs>' + d + '</defs><ellipse cx="68" cy="124" rx="38" ry="6" fill="' + s('s') + '"/>' + g + '</svg>';
  }
  var BDW = [['aam', 'mango', '\u0906\u092E', 'Yeh aam meetha hai.'], ['seb', 'apple', '\u0938\u0947\u092C', 'Ek seb kha lo.'], ['suraj', 'sun', '\u0938\u0942\u0930\u091C', 'Suraj nikal aaya.'], ['machhli', 'fish', '\u092E\u091B\u0932\u0940', 'Machhli paani mein hai.'], ['kela', 'banana', '\u0915\u0947\u0932\u093E', 'Kela peela hai.'], ['ghar', 'house', '\u0918\u0930', 'Yeh mera ghar hai.'], ['phool', 'flower', '\u092B\u0942\u0932', 'Phool laal hai.'], ['gubbara', 'balloon', '\u0917\u0941\u092C\u094D\u092C\u093E\u0930\u093E', 'Gubbara ud gaya.'], ['chaand', 'moon', '\u091A\u093E\u0901\u0926', 'Chaand chamak raha hai.'], ['naav', 'boat', '\u0928\u093E\u0935', 'Naav chal rahi hai.'], ['santara', 'orange', '\u0938\u0902\u0924\u0930\u093E', 'Santara gol hai.'], ['taara', 'star', '\u0924\u093E\u0930\u093E', 'Taara chamakta hai.']];
  var BDS = bdArt('suraj'), BDM = bdArt('chaand');
  function bdI(p, w) { return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="' + (w || 2) + '" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' + p + '</svg>'; }
  var BI = { prev: '<path d="M7 6v12M18 6l-8 6 8 6z" fill="currentColor"/>', next: '<path d="M17 6v12M6 6l8 6-8 6z" fill="currentColor"/>', play: '<path d="M8 5.500 18.500 12 8 18.500z" fill="currentColor"/>', pause: '<path d="M8.500 6v12M15.500 6v12" stroke-width="4"/>', find: '<circle cx="10.500" cy="10.500" r="6"/><path d="m15 15 5 5"/>', minus: '<path d="M6 12h12"/>', plus: '<path d="M6 12h12M12 6v12"/>', map: '<path d="M12 21s7-6.200 7-11.300a7 7 0 0 0-14 0C5 14.800 12 21 12 21z"/><circle cx="12" cy="9.700" r="2.300"/>', cal: '<rect x="4" y="5.500" width="16" height="14.500" rx="3"/><path d="M4 10h16M8.500 3v4M15.500 3v4"/>', stop: '<rect x="7" y="7" width="10" height="10" rx="2" fill="currentColor"/>', car: '<path d="M4 16.500v-5L6.300 7h11.400l2.300 4.500v5zM4 11.500h16M7 16.500V19M17 16.500V19"/>' };

  /* ---- state ---- */
  var bdV = load('hub.vol', { v: 0.7 }).v, bdDay = 0, bdDayAt = 0, bdWd = load('hub.words', { i: 0, n: 0 }), bdFlip = false, bdSong = '', bdWave = [], bdWaveN = -1, bdTmr = '', bdTotal = 0;

  /* only the digits that changed roll */
  function bdRoll(el, t) {
    var o = el._t, i, h = '', a, b; t = String(t); if (o === t) { return; } el._t = t; window.clearTimeout(el._k);
    if (o === undefined || moStill() || o.length > 14 || t.length > 14) { el.textContent = t; return; }
    for (i = 0; i < t.length; i++) { a = o.charAt(o.length - t.length + i); b = t.charAt(i); h += a === b ? escT(b) : '<span class="rl"><i>' + escT(a || ' ') + '</i><b>' + escT(b) + '</b></span>'; }
    el.innerHTML = h.replace(/ /g, function (m, at, all) { return all.charAt(at - 1) === 'n' && all.charAt(at - 2) === 'a' ? ' ' : m; }); el._k = window.setTimeout(function () { el.textContent = el._t; }, 480);
  }
  function bdPop(el) { if (moStill()) { return; } el.classList.remove('pop'); void el.offsetWidth; el.classList.add('pop'); }
  function bdShow(id, on) { var e = $(id); if (e._on !== on) { e._on = on; e.style.display = on ? '' : 'none'; } }

  /* ---- volume dial ---- */
  function bdDialMake() { var h = '', i, a; for (i = 0; i < 41; i++) { a = -130 + i * 6.5; h += '<line x1="100" y1="13" x2="100" y2="27" transform="rotate(' + a + ' 100 100)"/>'; } $('bdtk').innerHTML = h; }
  function bdDial() { var L = $('bdtk').childNodes, i, n = Math.round(bdV * 40); for (i = 0; i < L.length; i++) { L[i].setAttribute('class', bdV > 0 && i <= n ? 'on' : ''); } bdRoll($('bdvn'), Math.round(bdV * 100)); }
  function bdVol(v) { bdV = Math.max(0, Math.min(1, Math.round(v * 20) / 20)); try { if (NATIVE && NATIVE.setVolume) { NATIVE.setVolume(Math.round(bdV * 100)); } else if (radioAu) { radioAu.volume = bdV; } } catch (e) { } save('hub.vol', { v: bdV }); bdDial(); }

  /* ---- what matters now: the drive, an event, or the day itself ---- */
  function bdEvs(d) {
    var L = lanes(), a = dayEvents(d), o = [], i, l, m = fam.meals[ymd(d)]; for (i = 0; i < a.length; i++) { if (a[i].time) { l = laneOf(a[i], L); o.push({ a: hm(a[i]), b: evEnd(a[i]), t: a[i].title, w: l.n === 'Family' ? '' : l.n, c: l.c }); } }
    if (m) { o.push({ a: 19, b: 20, t: m, w: 'Dinner', c: '#9a9a9a' }); } return o.sort(function (x, y) { return x.a - y.a; });
  }
  function bdSoon(m) { return m < 60 ? m + ' min' : Math.floor(m / 60) + ' h' + (m % 60 ? ' ' + m % 60 : ''); }
  function bdFace(w, c) { return '<span class="fc" style="background:' + c + '">' + escT((w || 'F').charAt(0).toUpperCase()) + '</span>'; }
  function bdLive(d, now) {
    var n = d.getHours() + d.getMinutes() / 60 + d.getSeconds() / 3600, dir = rcDir(), E = bdEvs(d), i, e, nx = null, af = null, h, s, r, seg = [0, 0, 0, 0], ic, ins, up, late = 0, mins, q;
    up = []; q = []; for (i = 0; i < E.length; i++) { if (E[i].b > n) { (E[i].a > n ? up : q).push(E[i]); } }
    if (up[0] && (up[0].a - n <= 1 || !q.length)) { nx = up[0]; af = up[1] || q[q.length - 1]; } else if (q.length) { nx = q[q.length - 1]; af = up[0] || q[q.length - 2]; } /* what starts within the hour comes before what is already running */
    if (dir) {
      ic = '<span class="ic" style="background:#e5effe;color:#2f6fe0">' + bdI(BI.car) + '</span>'; h = dir === 'work' ? 'Drive to office' : 'Drive home';
      if (rcD && rcD.dir === dir && !rcD.err) { mins = Math.round(rcD.s / 60); late = Math.round(rcD.delay / 60); s = late >= 3 ? late + ' min of traffic' : 'Traffic is light'; r = mins + ' min'; q = (mins - (late >= 3 ? late : 0)) / Math.max(1, mins) * 4; for (i = 0; i < 4; i++) { seg[i] = Math.max(0, Math.min(1, q - i)); } e = new Date(now + rcD.s * 1000); ins = '<span class="mp" id="bdmap"></span><span class="tx"><b>Arrive ' + time12(pad(e.getHours()) + ':' + pad(e.getMinutes())) + '</b><small>' + (rcD.via ? 'Via ' + escT(rcD.via) : rcD.mi.toFixed(1) + ' miles') + ', ' + rcD.src + '</small></span><span class="rb">' + bdI(BI.map) + '</span>'; }
      else { s = rcD && rcD.err ? rcD.err : 'Checking traffic'; r = ''; ins = '<span class="tx"><b>Open the route</b><small>Google Maps</small></span><span class="rb">' + bdI(BI.map) + '</span>'; }
    } else if (nx && nx.a - n < 3) {
      ic = nx.w === 'Dinner' ? '<span class="ic" style="background:#fdf0d5;color:#b9770e">' + bdI('<path d="M7 3v7M4.500 3v4.500a2.500 2.500 0 0 0 5 0V3M7 10v11M17 21v-7M17 14c-2.200 0-3-2-3-5s1.300-6 3-6z"/>') + '</span>' : bdFace(nx.w || nx.t, nx.c); h = nx.t; mins = Math.ceil((nx.a - n) * 60);
      if (mins > 0) { s = (nx.w ? nx.w + ', ' : '') + 'at ' + t12(nx.a); r = bdSoon(mins); q = Math.max(0, 1 - (nx.a - n)) * 4; } else { s = (nx.w ? nx.w + ', ' : '') + 'until ' + t12(nx.b); r = 'Now'; q = (n - nx.a) / Math.max(0.1, nx.b - nx.a) * 4; }
      for (i = 0; i < 4; i++) { seg[i] = Math.max(0, Math.min(1, q - i)); }
    } else {
      var P = [[6, 12, 'Good morning'], [12, 17, 'Good afternoon'], [17, 21, 'Good evening'], [21, 24, 'Good night']], su = sunTimes(d); h = P[3][2];
      for (i = 0; i < 4; i++) { if (n >= P[i][0]) { seg[i] = Math.min(1, (n - P[i][0]) / (P[i][1] - P[i][0])); if (n < P[i][1]) { h = P[i][2]; } } }
      ic = '<span class="ic ar">' + (n > su[0] && n < su[1] ? BDS : BDM) + '</span>'; s = n < su[0] ? 'Sunrise at ' + t12(su[0]) : (n < su[1] ? 'Sunset at ' + t12(su[1]) : 'The sun set at ' + t12(su[1])); r = '';
    }
    if (!ins) {
      if (af && nx && nx.a - n < 3) { ins = bdFace(af.w || af.t, af.c) + '<span class="tx"><b>' + escT(af.t) + '</b><small>' + (af.w ? escT(af.w) + ', ' : '') + (af.a > n ? 'at ' + t12(af.a) : 'until ' + t12(af.b)) + '</small></span><span class="rb">' + bdI(BI.cal) + '</span>'; }
      else { up = upcoming(); for (i = 0; i < up.length && up[i].diff < 1; i++) { } up = up[i]; ins = up && up.diff < 8 ? bdFace(up.ev.title, '#cfe0fb') + '<span class="tx"><b>' + escT(up.ev.title) + '</b><small>' + cap(whenWord(up.diff)) + (up.ev.time ? ' at ' + t12(hm(up.ev)) : '') + '</small></span><span class="rb">' + bdI(BI.cal) + '</span>' : '<span class="tx"><b>Try "Hi Motu, good night"</b><small>Or ask for a song, a timer or the news</small></span><span class="rb">' + bdI(BI.cal) + '</span>'; }
    }
    $('bk-live').setAttribute('data-o', dir ? 'drive' : 'day'); $('bk-live').className = 'k' + (late >= 3 ? ' late' : ''); nbPut('bdli', ic); nbPut('bdlh', '<b>' + escT(h) + '</b><small>' + escT(s) + '</small>'); bdRoll($('bdlr'), r); nbPut('bdln', ins);
    for (i = 0; i < 4; i++) { $('bdseg').childNodes[i].firstChild.style.transform = 'scaleX(' + seg[i].toFixed(3) + ')'; }
    e = $('bdmap'); if (e && !e._d && rcD) { e._d = 1; if (rcD.img) { e.style.setProperty('background-image', 'url("' + rcD.img + '")', 'important'); } else if (rcD.rt) { cmDrawMap(rcD.rt, e, 74, 'light'); } }
  }

  /* ---- song ---- */
  function bdMusic(pl, now) {
    var c = $('bk-song'), i, h, x, L, f, ms, n, rad = radioOn; if (nbSrch && (!pl || (now - nbSrch > 60000 && !$('nbin').value))) { nbSrch = 0; } if (!pl || nbSrch) { nbQuick(); }
    c.className = 'k' + (rad && !nbSrch ? ' on rad' : pl ? (nbSrch ? ' srch' : ' on') : ''); if (rad && !nbSrch) { pl = { t: radioName || 'Radio', a: radioCat || 'Live radio', art: '', on: true }; }
    if (!pl) { bdSong = ''; bdCover(''); return; }
    bdCover(rad ? '' : pl.art); h = '<b>' + escT(pl.t) + '</b><small>' + escT(pl.a) + '</small>'; if (nbHtml.bdst !== h) { nbPut('bdst', h); bdPop($('bdst')); }
    nbPut('bdpp', rad ? bdI(BI.stop) : bdI(pl.on ? BI.pause : BI.play)); $('bdpp').setAttribute('data-o', rad ? 'rstop' : pl.on ? 'pause' : 'play'); $('bdpp').setAttribute('aria-label', rad ? 'Stop radio' : pl.on ? 'Pause' : 'Play');
    c.classList[pl.on ? 'add' : 'remove']('go'); if (rad) { return; }
    if (bdSong !== pl.t) { bdSong = pl.t; for (i = 0, n = 0; i < pl.t.length; i++) { n = (n * 31 + pl.t.charCodeAt(i)) % 9973; } for (i = 0, h = ''; i < 58; i++) { x = Math.abs(Math.sin(n + i * 0.9) * 0.5 + Math.sin(n * 0.3 + i * 0.37) * 0.35 + Math.sin(i * 2.3 + n) * 0.3); h += '<i style="height:' + Math.round(16 + 84 * Math.min(1, x)) + '%"></i>'; } $('bdwv').innerHTML = h; bdWaveN = -1; }
    if (!spPg || !spPg.dur) { $('bdsa').textContent = $('bdsb').textContent = ''; return; }
    ms = Math.min(spPg.dur, spPg.ms + (spPg.on && pl.on ? now - spPg.at : 0)); f = function (v) { v = Math.floor(v / 1000); return Math.floor(v / 60) + ':' + pad(v % 60); }; $('bdsa').textContent = f(ms); $('bdsb').textContent = f(spPg.dur);
    n = Math.floor(ms / spPg.dur * 58); if (n !== bdWaveN) { bdWaveN = n; L = $('bdwv').childNodes; for (i = 0; i < L.length; i++) { L[i].className = i <= n ? 'on' : ''; } } if (ms >= spPg.dur && now - spPg.at > 4000 && !spPg.ask) { spPg.ask = 1; spNow(); }
  }
  function bdCover(u) { /* the new cover wipes over the old one */
    var b = $('bdart'), n; if (b._u === u) { return; } b._u = u; nbTint2(u); if (!u) { b.innerHTML = '<div class="vin">' + bdVinyl() + '</div>'; return; }
    n = document.createElement('div'); n.className = 'cov'; n.style.setProperty('background-image', 'url("' + u.replace(/"/g, '') + '")', 'important'); b.appendChild(n); window.setTimeout(function () { while (b.childNodes.length > 1 && b.lastChild !== b.firstChild) { b.removeChild(b.firstChild); } }, 900);
  }
  function bdVinyl() { var i, h = ''; for (i = 0; i < 6; i++) { h += '<circle cx="68" cy="68" r="' + (58 - i * 5.500) + '" fill="none" stroke="#fff" stroke-opacity="' + (i % 2 ? 0.07 : 0.13) + '" stroke-width="1.500"/>'; } return '<svg viewBox="0 0 136 136" aria-hidden="true"><defs><radialGradient id="vn" cx=".35" cy=".28" r=".9"><stop offset="0" stop-color="#4a4a4e"/><stop offset="1" stop-color="#121214"/></radialGradient><radialGradient id="vl" cx=".35" cy=".28" r=".9"><stop offset="0" stop-color="#ffb78a"/><stop offset=".6" stop-color="#ee5a3c"/><stop offset="1" stop-color="#b5321f"/></radialGradient></defs><circle cx="68" cy="68" r="63" fill="url(#vn)"/>' + h + '<path d="M68 68 24 24a62 62 0 0 1 24-15zM68 68l44 44a62 62 0 0 1-24 15z" fill="#fff" opacity=".1"/><circle cx="68" cy="68" r="23" fill="url(#vl)"/><path d="M58 62h20M61 74h14" stroke="#fff" stroke-width="2.500" stroke-linecap="round" opacity=".8"/><circle cx="68" cy="68" r="3.500" fill="#f5f5f5"/></svg>'; }
  function nbTint2(u) { var m = $('bdart'), im; m.style.removeProperty('--tint'); if (!u) { return; } im = new Image(); im.crossOrigin = 'anonymous'; im.onload = function () { if (m._u !== u) { return; } try { var c = document.createElement('canvas'), x, d; c.width = c.height = 1; x = c.getContext('2d'); x.drawImage(im, 0, 0, 1, 1); d = x.getImageData(0, 0, 1, 1).data; m.style.setProperty('--tint', 'rgba(' + d[0] + ',' + d[1] + ',' + d[2] + ',.26)'); } catch (e) { } }; im.src = u; }
  function bdSeek(f) { if (!spPg || !spPg.dur) { return; } var ms = Math.round(Math.max(0, Math.min(0.98, f)) * spPg.dur); spPg.ms = ms; spPg.at = new Date().getTime(); nbRender(); spApi('PUT', '/me/player/seek?position_ms=' + ms, null, function (st) { if (st >= 400) { spNow(); } }); }

  /* ---- weather bars ---- */
  function bdWi(c, s) { return wIcon(c, s).replace(/#aab4dc|#cdd6f8/g, '#b4c1d4'); }
  function bdWx(now) {
    var c, y, i, p, dt, L, hi = -999, lo = 999, h, v; if (!lastWx || !lastWx.current || !lastWx.daily) { bdRoll($('bdwn'), '--'); $('bdwt').textContent = 'Waiting for the forecast'; return; }
    c = lastWx.current; y = lastWx.daily; if (bdDay && now - bdDayAt > 12000) { bdDay = 0; }
    h = ''; L = Math.min(6, y.time.length); for (i = 0; i < L; i++) { v = y.temperature_2m_max[i]; hi = Math.max(hi, v); lo = Math.min(lo, v); }
    for (i = 0; i < L; i++) { p = y.time[i].split('-'); dt = new Date(+p[0], +p[1] - 1, +p[2]); h += '<button type="button" data-b="wd" data-i="' + i + '" aria-label="' + DAYS_LONG[dt.getDay()] + '">' + bdWi(y.weather_code[i], 28) + '<i style="height:' + Math.round((lists.shopping.some(function (x) { return !x.done; }) ? 1 : 2.4) * (34 + 46 * (hi > lo ? (y.temperature_2m_max[i] - lo) / (hi - lo) : 0.5))) + 'px"></i><b>' + Math.round(y.temperature_2m_max[i]) + '\u00B0</b><em>' + Math.round(y.temperature_2m_min[i]) + '\u00B0</em><small>' + (i ? DAYS[dt.getDay()] : 'Now') + '</small></button>'; }
    nbPut('bdwb', h); L = $('bdwb').childNodes; for (i = 0; i < L.length; i++) { L[i].className = i === bdDay ? 'on' : ''; }
    p = y.time[bdDay].split('-'); dt = new Date(+p[0], +p[1] - 1, +p[2]); bdRoll($('bdwn'), Math.round(bdDay ? y.temperature_2m_max[bdDay] : c.temperature_2m) + '\u00B0');
    h = bdDay ? DAYS_LONG[dt.getDay()] + ', ' + wxText(y.weather_code[bdDay]).toLowerCase() : wxText(c.weather_code) + ' in ' + place.name.split(',')[0]; if ($('bdwt').textContent !== h) { $('bdwt').textContent = h; } nbPut('bdwi', bdWi(bdDay ? y.weather_code[bdDay] : c.weather_code, 58));
  }

  /* ---- lists, timer, day line, stars, word ---- */
  function bdShop() {
    var i, a = [], h = '', c; for (i = 0; i < lists.shopping.length; i++) { if (!lists.shopping[i].done) { a.push(i); } } bdShow('bk-shop', a.length > 0); if (!a.length) { return; }
    bdRoll($('bdsn'), a.length); for (i = 0; i < a.length && i < 4; i++) { c = lists.shopping[a[i]].t; h += '<button type="button" class="nli" data-li="' + a[i] + '" aria-label="Tick off ' + escT(c) + '"><i></i><span>' + escT(c) + '</span></button>'; } nbPut('bdsl', h);
  }
  function bdTimer(now) {
    var t = timerLeft(), f = 1, s; $('bk-tmr').className = 'k' + (t ? ' on' : ''); if (t) { f = Math.max(0, Math.min(1, (t.end - now) / (t.secs * 1000))); s = fmtDur(Math.max(0, Math.ceil((t.end - now) / 1000))); }
    $('bdtr').style.strokeDashoffset = (263.9 * (1 - f)).toFixed(1); bdRoll($('bdtn'), t ? s : 'Timer'); nbPut('bdtc', t ? '<button type="button" data-b="tplus">+1 min</button><button type="button" class="pri" data-b="tstop">Stop</button>' : '<button type="button" data-b="t" data-i="5">5</button><button type="button" data-b="t" data-i="10">10</button><button type="button" data-b="t" data-i="20">20</button><small>min</small>');
  }
  function bdToday(d) {
    var n = d.getHours() + d.getMinutes() / 60, E = bdEvs(d), i, k = 0, h = '', a, al = [], pos = 0, left = 0, D = dayEvents(d); for (i = 0; i < D.length; i++) { if (!D[i].time) { al.push(D[i].title); } } for (i = 0; i < E.length; i++) { if (E[i].b > n) { left++; } } bdShow('bk-day', left + al.length > 0); bdShow('bk-scn', left + al.length === 0); if (left + al.length === 0) { return; }
    while (k < E.length && E[k].b <= n) { k++; } a = E.slice(Math.max(0, Math.min(k - 1, E.length - 4)), Math.max(0, Math.min(k - 1, E.length - 4)) + 4);
    for (i = 0; i < a.length; i++) { h += '<div class="' + (a[i].b <= n ? 'past' : a[i].a <= n ? 'cur' : '') + '"><b>' + t12(a[i].a) + '</b><span>' + escT(a[i].t) + '</span></div>'; if (n >= a[i].a) { pos = i + (i < a.length - 1 ? Math.max(0, Math.min(1, (n - a[i].a) / Math.max(0.1, a[i + 1].a - a[i].a))) : 0); } }
    nbPut('bddl', h); $('bddl').className = 'n' + a.length; $('bdmk').style.transform = 'translateY(' + Math.round(pos * 44) + 'px)'; $('bdfl').style.transform = 'scaleY(' + (a.length > 1 ? pos / (a.length - 1) : 0).toFixed(3) + ')'; $('bdln2').style.height = Math.max(0, a.length - 1) * 44 + 'px'; $('bdline').style.display = a.length ? '' : 'none';
    nbPut('bddf', al.length ? 'All day <b>' + escT(al[0]) + (al.length > 1 ? ' +' + (al.length - 1) : '') + '</b>' : '<b>' + left + '</b> left today');
  }
  function bdStars() {
    var a = choresToday(), i, h = '', nx = null, ok = 0; bdShow('bk-star', a.length > 0); if (!a.length) { return; }
    for (i = 0; i < a.length; i++) { if (a[i].ok) { ok++; } else if (!nx) { nx = a[i].c; } } for (i = 0; i < a.length && i < 5; i++) { h += '<button type="button" data-b="star" data-i="' + escT(a[i].c.id) + '" class="' + (a[i].ok ? 'on' : '') + '" aria-label="' + escT(a[i].c.t) + (a[i].ok ? ', done' : '') + '"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 2.500 14.900 8.700l6.700.9-4.900 4.700 1.200 6.700L12 17.700 6.100 21l1.200-6.700L2.400 9.600l6.700-.9z"/></svg></button>'; }
    nbPut('bdss', h); h = nx ? nx.t + (nx.who ? ', ' + nx.who : '') : 'All chores done'; if ($('bdsh').textContent !== h) { $('bdsh').textContent = h; }
  }
  function bdWord(turn) {
    var w = BDW[bdWd.i % BDW.length]; nbPut('bdwf', '<div class="pic">' + bdArt(w[0]) + '</div><b>' + w[0] + '</b><small>' + w[2] + '</small>');
    nbPut('bdwk', '<b>' + w[1] + '</b><small>' + w[3] + '</small><div class="bt"><button type="button" data-b="again">Again</button><button type="button" class="pri" data-b="got">Got it</button></div>'); $('bk-word').className = 'k' + (bdFlip ? ' fl' : '');
  }

  /* ---- the orb: a glossy ball that changes color with what Motu is doing ---- */
  var BDO = { idle: ['#cfdcff', '#5b86f7', '#2b3fb5', 'rgba(120,225,255,.6)', 'rgba(190,120,255,.6)'], listening: ['#d3f7d8', '#45c763', '#14733a', 'rgba(190,255,150,.6)', 'rgba(60,220,200,.6)'], thinking: ['#fff2b8', '#f7bd2c', '#b8720a', 'rgba(255,245,170,.65)', 'rgba(255,140,60,.55)'], speaking: ['#ffd9cf', '#f2664a', '#a82a1c', 'rgba(255,200,130,.6)', 'rgba(255,90,150,.55)'], alert: ['#ffd9cf', '#f2664a', '#a82a1c', 'rgba(255,200,130,.6)', 'rgba(255,90,150,.55)'] }, bdBall = null, bdBallK = '';
  nbRes = function () { var w = window.innerWidth, h = window.innerHeight, pt = h > w * 1.1, k = Math.min(w / (pt ? 800 : 1280), h / (pt ? 1280 : 800)); return Math.max(200, Math.min(700, Math.round(200 * k * (window.devicePixelRatio || 1)))); };
  nbDraw = function (t) {
    var cv = $('nbBig'), S = nbRes(), st = ($('stage') && $('stage').getAttribute('data-state')) || 'idle', p = BDO[st] || BDO.idle, x, g, i, a, l, b, R = 56; if (!cv) { return; } if (cv.width !== S) { cv.width = cv.height = S; } x = cv.getContext('2d');
    if (bdBallK !== st + S) { bdBallK = st + S; bdBall = document.createElement('canvas'); bdBall.width = bdBall.height = S; b = bdBall.getContext('2d'); b.scale(S / 200, S / 200); g = b.createRadialGradient(80, 74, 4, 100, 100, R * 1.04); g.addColorStop(0, p[0]); g.addColorStop(0.42, p[1]); g.addColorStop(1, p[2]); b.fillStyle = g; b.beginPath(); b.arc(100, 100, R, 0, 7); b.fill(); }
    var act = st === 'listening' || st === 'speaking', br = 1 + (act ? 0.035 * Math.sin(t * 6) : 0.018 * Math.sin(t * 1.5)), up = act ? 0 : 2.5 * Math.sin(t * 1.5);
    x.setTransform(S / 200, 0, 0, S / 200, 0, 0); x.clearRect(0, 0, 200, 200);
    x.save(); x.translate(100, 178); x.scale(1, 0.14); g = x.createRadialGradient(0, 0, 0, 0, 0, 48 - up); g.addColorStop(0, 'rgba(0,0,0,.24)'); g.addColorStop(1, 'rgba(0,0,0,0)'); x.fillStyle = g; x.beginPath(); x.arc(0, 0, 50, 0, 7); x.fill(); x.restore();
    if (st !== 'idle') { x.lineCap = 'round'; for (i = 0; i < 48; i++) { a = i / 48 * 6.283; l = 3 + (act ? 11 * Math.abs(Math.sin(a * 4 + t * 5) * Math.sin(a * 3 - t * 3.7)) : 10 * Math.pow(1 - ((t * 4 - a) % 6.283 + 6.283) % 6.283 / 6.283, 3)); x.strokeStyle = p[1]; x.globalAlpha = act ? 0.75 : Math.min(1, 0.15 + (l - 3) / 9); x.lineWidth = 2.6; x.beginPath(); x.moveTo(100 + 68 * Math.cos(a), 100 + 68 * Math.sin(a)); x.lineTo(100 + (68 + l) * Math.cos(a), 100 + (68 + l) * Math.sin(a)); x.stroke(); } x.globalAlpha = 1; }
    x.save(); x.translate(100, 100 + up); x.scale(br, br); x.translate(-100, -100); x.drawImage(bdBall, 0, 0, 200, 200); x.beginPath(); x.arc(100, 100, R, 0, 7); x.clip();
    for (i = 0; i < 3; i++) { a = t * (0.5 + i * 0.17) * (st === 'thinking' ? 3 : 1) + i * 2.1; b = 100 + 30 * Math.cos(a); l = 106 + 24 * Math.sin(a * 0.8); g = x.createRadialGradient(b, l, 0, b, l, 44); g.addColorStop(0, i === 1 ? p[4] : p[3]); g.addColorStop(1, 'rgba(255,255,255,0)'); x.fillStyle = g; x.fillRect(40, 40, 120, 120); }
    g = x.createRadialGradient(80, 70, 0, 80, 70, 24); g.addColorStop(0, 'rgba(255,255,255,.95)'); g.addColorStop(0.5, 'rgba(255,255,255,.35)'); g.addColorStop(1, 'rgba(255,255,255,0)'); x.fillStyle = g; x.beginPath(); x.ellipse(80, 72, 22, 15, -0.6, 0, 7); x.fill(); x.restore();
  };
  nbStars = function () { };

  /* ---- build ---- */
  (function () {
    var st = $('nebst'), b = document.createElement('div'), i, h = ''; b.id = 'bd'; for (i = 0; i < 4; i++) { h += '<u><i></i></u>'; }
    b.innerHTML = '<div class="col" id="bca"><button type="button" class="k" id="bk-clock" data-n="events"><b id="bdt"></b><small id="bdap"></small><small id="bdd"></small></button><section class="k" id="bk-orb"><span id="bdol"></span></section><section class="k" id="bk-dial"><small class="ti">Volume</small><svg viewBox="0 0 200 170" id="bddl0" aria-hidden="true"><g id="bdtk"></g></svg><b id="bdvn"></b><div class="pm"><button type="button" data-b="vm" aria-label="Quieter">' + bdI(BI.minus, 2.4) + '</button><button type="button" data-b="vp" aria-label="Louder">' + bdI(BI.plus, 2.4) + '</button></div></section><button type="button" class="k" id="bk-wake" data-b="wake" role="switch"><span><b>Hi Motu</b><small id="bdws"></small></span><i class="sw2"></i></button></div>'
      + '<div class="col" id="bcb"><button type="button" class="k" id="bk-live"><span class="lt"><span id="bdli"></span><span id="bdlh"></span><strong id="bdlr"></strong></span><span id="bdseg">' + h + '</span><span id="bdln"></span></button><section class="k" id="bk-song"><button type="button" id="bdart" data-n="spot" aria-label="Open Spotify"></button><div class="pl"><div class="r1"><span id="bdst"></span><button type="button" class="ci" data-o="prev" aria-label="Previous song">' + bdI(BI.prev) + '</button><button type="button" class="ci bk" id="bdpp"></button><button type="button" class="ci" data-o="next" aria-label="Next song">' + bdI(BI.next) + '</button></div><div class="r2"><em id="bdsa"></em><button type="button" id="bdwv" data-b="seek" aria-label="Skip to a part of the song"></button><em id="bdsb"></em><button type="button" class="ci sm" data-o="srch" aria-label="Search for another song">' + bdI(BI.find) + '</button></div></div></section></div>'
      + '<div class="col" id="bcc"><section class="k" id="bk-wx"><button type="button" class="wt0" data-n="weather" aria-label="Weather"><span><b id="bdwn"></b><small id="bdwt"></small></span><span id="bdwi"></span></button><div id="bdwb"></div></section><section class="k" id="bk-shop"><button type="button" class="hd" data-n="lists"><b>Shopping</b><em id="bdsn"></em></button><div id="bdsl"></div></section><section class="k" id="bk-tmr"><svg viewBox="0 0 100 100" aria-hidden="true"><circle cx="50" cy="50" r="42"/><circle cx="50" cy="50" r="42" id="bdtr" transform="rotate(-90 50 50)"/></svg><div><button type="button" class="tn" data-n="timers"><b id="bdtn"></b></button><div id="bdtc"></div></div></section></div>'
      + '<div class="col" id="bcd"><button type="button" class="k" id="bk-day" data-o="day"><b class="ti2">Today</b><div class="dw"><div id="bdline"><div id="bdln2"><i id="bdfl"></i></div><i id="bdmk"></i></div><div id="bddl"></div></div><span id="bddf"></span></button><section class="k" id="bk-scn"><b class="ti2">Scenes</b><div>' + scenes.slice(0, 4).map(function (s) { return '<button type="button" data-b="scn" data-i="' + escT(s.id) + '">' + escT(s.n) + '</button>'; }).join('') + '</div></section><section class="k" id="bk-word" data-b="flip"><div class="fx"><div id="bdwf" data-b="flip"></div><div id="bdwk" data-b="flip"></div></div></section><section class="k" id="bk-star"><b id="bdsh"></b><div id="bdss"></div></section></div>';
    st.insertBefore(b, $('nbmsg')); $('bk-orb').insertBefore($('nbBig'), $('bdol')); $('bk-orb').appendChild($('nbhit')); $('bk-song').appendChild($('nbmi')); $('nbmi').removeAttribute('class'); b.appendChild($('nbtalk')); bdDialMake(); bdDial(); bdWord(); bdCover('');
    function up(n) { while (n && n !== b && !n.getAttribute('data-b')) { if (n.tagName === 'BUTTON') { return null; } n = n.parentNode; } return n === b ? null : n; }
    b.addEventListener('click', function (e) {
      var n = up(e.target), v, i, t; if (!n) { return; } v = n.getAttribute('data-b'); i = n.getAttribute('data-i');
      if (v === 'vm' || v === 'vp') { bdVol(bdV + (v === 'vp' ? 0.05 : -0.05)); }
      else if (v === 'wake') { $('setwake').checked = !settings.wake; $('setwake').onchange(); }
      else if (v === 'wd') { bdDay = +i; bdDayAt = new Date().getTime(); }
      else if (v === 't') { unlockAudio(); startTimer(+i * 60); } else if (v === 'tstop') { t = timerLeft(); if (t) { removeTimer(t.id); } } else if (v === 'tplus') { t = timerLeft(); if (t) { t.end += 60000; t.secs += 60; save('hub.timers', timers); renderTimers(); } }
      else if (v === 'star') { var on = !n.classList.contains('on'); choreTick(i, on); nbRender(); if (on) { t = b.querySelectorAll('#bdss button'); for (v = 0; v < t.length; v++) { if (t[v].getAttribute('data-i') === i) { bdPop(t[v]); } } } }
      else if (v === 'scn') { unlockAudio(); scRun(i); }
      else if (v === 'flip') { bdFlip = !bdFlip; bdWord(); } else if (v === 'again') { bdFlip = false; bdWord(); } else if (v === 'got') { bdFlip = false; $('bk-word').className = 'k'; bdWd.i = (bdWd.i + 1) % BDW.length; bdWd.n++; save('hub.words', bdWd); window.setTimeout(bdWord, moStill() ? 0 : 210); }
      else if (v === 'seek') { t = $('bdwv').getBoundingClientRect(); bdSeek((e.clientX - t.left) / t.width); }
      window.setTimeout(nbRender, 30);
    });
    /* drag around the dial */
    var dl = $('bk-dial'), drag = false; function at(e) { var r = $('bddl0').getBoundingClientRect(), a = Math.atan2(e.clientX - (r.left + r.width / 2), (r.top + r.width / 2) - e.clientY) * 57.3; if (a > -165 && a < 165) { bdVol((Math.max(-130, Math.min(130, a)) + 130) / 260); } }
    $('bddl0').addEventListener('pointerdown', function (e) { drag = true; try { $('bddl0').setPointerCapture(e.pointerId); } catch (x) { } at(e); }); $('bddl0').addEventListener('pointermove', function (e) { if (drag) { at(e); } }); dl.addEventListener('pointerup', function () { drag = false; }); dl.addEventListener('pointercancel', function () { drag = false; });
  })();
  nbRender = function () {
    if (!nbOn() || !$('bd')) { return; }
    var d = new Date(), now = d.getTime(), m = obMode(), talk = m === 'talk' || m === 'ask', pl = nbSpot(), st;
    $('neb').setAttribute('data-m', talk ? 'talk' : 'home'); st = ($('stage') && $('stage').getAttribute('data-state')) || 'idle'; $('neb').setAttribute('data-st', st);
    bdRoll($('bdt'), (d.getHours() % 12 || 12) + ':' + pad(d.getMinutes())); $('bdap').textContent = d.getHours() < 12 ? 'AM' : 'PM'; st = DAYS_LONG[d.getDay()] + ', ' + MONTHS_LONG[d.getMonth()] + ' ' + d.getDate(); if ($('bdd').textContent !== st) { $('bdd').textContent = st; }
    nbPut('nbsk', nbStock(now)); if (now > obToastUntil) { obToast = ''; } nbMsg(now, talk); nbPill();
    if ($('banner').style.display === 'block') { if (!obBan) { obBan = now; } else if (now - obBan > 120000) { $('banner').style.display = 'none'; obBan = 0; } } else { obBan = 0; }
    st = { listening: 'Listening', thinking: 'Thinking', speaking: 'Tap to stop' }[botState] || 'Tap to talk'; if ($('bdol').textContent !== st) { $('bdol').textContent = st; }
    $('bk-wake').setAttribute('aria-checked', !!settings.wake); $('bdws').textContent = settings.wake ? 'Listening for it' : 'Off, tap the ball';
    if (talk) { nbPut('nbtalk', '<div>' + talkHtml(m) + '</div>'); if (moStill()) { nbDraw(2); } return; }
    rcRender(now); bdLive(d, now); bdMusic(pl, now); bdWx(now); bdShop(); bdTimer(now); bdToday(d); bdStars();
  };
  (function () { var l = $('lookrow'), a, i; if (l) { a = l.querySelectorAll('[data-look]'); for (i = 0; i < a.length; i++) { a[i].style.display = 'none'; } } document.title = 'Motu Board'; homeApply(); nbRender(); })();

