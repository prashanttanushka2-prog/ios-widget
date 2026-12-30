/* understanding times and commands; no page code in here, so it can be tested on its own */
var DAYN = ['sunday', 'monday', 'tuesday', 'wednesday', 'thursday', 'friday', 'saturday'], MONN = ['january', 'february', 'march', 'april', 'may', 'june', 'july', 'august', 'september', 'october', 'november', 'december'];
var NUMW = { a: 1, an: 1, one: 1, two: 2, three: 3, four: 4, five: 5, six: 6, seven: 7, eight: 8, nine: 9, ten: 10, eleven: 11, twelve: 12, fifteen: 15, twenty: 20, thirty: 30, forty: 40, 'forty five': 45, fifty: 50, sixty: 60, ninety: 90 };
var NUMR = '(\\d+(?:\\.\\d+)?|forty five|a|an|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|fifteen|twenty|thirty|forty|fifty|sixty|ninety)';
function num(s) { return NUMW[s] || parseFloat(s) || 0; }
function tidy(t) { return String(t || '').replace(/[’‘]/g, "'").replace(/\b([ap])\.\s?m\b\.?/gi, '$1m').replace(/\s+/g, ' ').replace(/[.?!।\s]+$/, '').trim(); }
/* a length of time in seconds: "10 minutes", "an hour and a half", "1 hour 20 minutes" */
function span(t) {
  t = ' ' + t.toLowerCase().replace(/-/g, ' ') + ' '; var s = 0, m, re = new RegExp('\\b' + NUMR + ' ?(?:(and a half) )?(hours?|hrs?|minutes?|mins?|seconds?|secs?)\\b(?: (and a half))?', 'g');
  if (/half an hour|half hour/.test(t)) { return 1800; } while ((m = re.exec(t))) { s += (num(m[1]) + (m[2] || m[4] ? .5 : 0)) * (/^h/.test(m[3]) ? 3600 : /^m/.test(m[3]) ? 60 : 1); } return Math.round(s);
}
/* finds when, and gives back the words that are left */
function when(text, now) {
  var t = ' ' + text + ' ', d = new Date(now), every = '', day = null, h = -1, mi = 0, ap = '', at = 0, m, dow = -1, part = '', had = false;
  function cut(re) { m = re.exec(t); if (m) { t = t.replace(m[0], ' '); had = true; } return m; }
  if ((m = new RegExp('\\b(?:in|after) ((?:half an hour|half hour|(?:' + NUMR + ' (?:and a half )?(?:hours?|minutes?|mins?|seconds?)(?: and a half)?)(?: (?:and )?' + NUMR + ' (?:minutes?|mins?))?))(?: from now)?\\b', 'i').exec(t))) { at = now + span(m[1]) * 1000; return { at: at, every: '', rest: tidy(t.replace(m[0], ' ')), had: true }; }
  if ((m = new RegExp('\\bin ' + NUMR + ' (days?|weeks?)\\b', 'i').exec(t))) { t = t.replace(m[0], ' '); day = num(m[1].toLowerCase()) * (/^w/i.test(m[2]) ? 7 : 1); had = true; }
  if (cut(/\b(?:every|each) (?:single )?(day|morning|evening|night|afternoon)\b|\bdaily\b/i)) { every = 'day'; part = (m[1] || '').toLowerCase(); if (part === 'day') { part = ''; } }
  else if (cut(/\b(?:every |each |on )?(?:weekdays?|working days?)\b/i)) { every = 'weekday'; }
  else if (cut(/\b(?:every|each) (sunday|monday|tuesday|wednesday|thursday|friday|saturday)s?\b/i)) { every = 'week'; dow = DAYN.indexOf(m[1].toLowerCase()); }
  if (cut(/\b(?:at |around |by )?(\d{1,2})(?:[:.](\d{2}))? ?(am|pm)\b/i)) { h = +m[1]; mi = +(m[2] || 0); ap = m[3].toLowerCase(); }
  else if (cut(/\b(?:at|around|by) (\d{1,2})(?:[:.](\d{2}))?(?: o'?clock)?\b(?! ?(?:minutes?|hours?|days?|percent))/i) || cut(/\b(\d{1,2}):(\d{2})\b/)) { h = +m[1]; mi = +(m[2] || 0); }
  else if (cut(/\b(?:at )?noon\b/i)) { h = 12; ap = 'pm'; } else if (cut(/\b(?:at )?midnight\b/i)) { h = 12; ap = 'am'; day = day === null ? 1 : day; }
  if (cut(/\bday after tomorrow\b/i)) { day = 2; } else if (cut(/\btomorrow(?: (morning|afternoon|evening|night))?\b/i)) { day = 1; part = part || m[1] || ''; } else if (cut(/\btonight\b/i)) { day = 0; part = 'night'; } else if (cut(/\bthis (morning|afternoon|evening)\b/i)) { day = 0; part = m[1]; } else if (cut(/\btoday\b/i)) { day = 0; }
  else if (cut(/\b(?:on |this |next )?(sunday|monday|tuesday|wednesday|thursday|friday|saturday)(?: (morning|afternoon|evening|night))?\b/i)) { dow = DAYN.indexOf(m[1].toLowerCase()); part = part || m[2] || ''; }
  else if (cut(new RegExp('\\b(?:on )?(?:the )?(?:(' + MONN.join('|') + ') (\\d{1,2})|(\\d{1,2})(?:st|nd|rd|th)?(?: of)? (' + MONN.join('|') + '))(?:st|nd|rd|th)?\\b', 'i'))) { var x = new Date(d.getFullYear(), MONN.indexOf((m[1] || m[4]).toLowerCase()), +(m[2] || m[3])); if (x.getTime() < now - 86400000) { x.setFullYear(x.getFullYear() + 1); } day = Math.round((x - new Date(d.getFullYear(), d.getMonth(), d.getDate())) / 86400000); }
  if (!part && cut(/\bin the (morning|afternoon|evening)\b|\bat night\b/i)) { part = m[1] || 'night'; }
  if (!had) { return { at: 0, every: '', rest: tidy(t), had: false }; }
  part = part.toLowerCase(); var bare = h > 0 && h <= 12 && !ap && !part;
  if (h < 0) { h = part === 'morning' ? 9 : part === 'afternoon' ? 14 : part === 'evening' ? 18 : part === 'night' ? 20 : 9; if (day === 0 && !part) { h = Math.min(23, d.getHours() + 1); mi = 0; } }
  else if (ap) { h = h % 12 + (ap === 'pm' ? 12 : 0); } else if (part && h <= 12) { h = part === 'morning' ? h % 12 : h % 12 + 12; }
  function mk(n, hh) { return new Date(d.getFullYear(), d.getMonth(), d.getDate() + n, hh, mi).getTime(); }
  if (dow >= 0) { day = (dow - d.getDay() + 7) % 7; if (bare && h < 7) { h += 12; } if (mk(day, h) <= now) { day += 7; } return { at: mk(day, h), every: every, rest: tidy(t), had: true }; }
  if (bare && (day === null || day === 0)) { if (mk(0, h % 12) > now) { at = mk(0, h % 12); } else if (mk(0, h % 12 + 12) > now) { at = mk(0, h % 12 + 12); } else { at = mk(1, h % 12 < 7 ? h % 12 + 12 : h % 12); } }
  else { if (bare && h < 7) { h += 12; } at = mk(day || 0, h); if (at <= now && day === null) { at = mk(1, h); } }
  if (every === 'weekday') { while ([0, 6].indexOf(new Date(at).getDay()) >= 0) { at += 86400000; } }
  return { at: at, every: every, rest: tidy(t), had: true };
}
var LISTW = '(?:(?:the|my|our) )?(shopping|grocery|groceries|to-? ?dos?|tasks?)(?: list)?';
function which(s) { return /shop|groc/i.test(s) ? 'shopping' : 'todo'; }
function things(s, list) { return list === 'todo' ? [tidy(s)] : s.split(/\s*,\s*(?:and )?|\s+and\s+|\s*&\s*/i).map(tidy).filter(Boolean); }
/* one spoken request can hold several */
function steps(t) { return tidy(t).split(/(?:,\s*|\s+)(?:and\s+)?then\s+|(?:,\s*|\s+)and\s+(?=(?:also\s+)?(?:remind me|set (?:a|an)|add |play |tell the|open |navigate|start (?:a|the)|call |cancel ))/i).map(function (s) { return tidy(s).replace(/^(?:also|please)\s+/i, ''); }).filter(Boolean); }
/* turns one step into {do: ...}; null means ask the AI */
function parse(raw, now) {
  var t = tidy(raw).replace(/^(?:hi|hey|hello|ok|okay) mo(?:tu|to|do)[, ]*/i, '').replace(/^(?:can|could|would|will) you (?:please )?|^please /i, ''), l = t.toLowerCase(), m, w; if (!l) { return { do: 'hello' }; }
  if (/^(?:hi|hello|hey|namaste|good (?:morning|evening|afternoon))(?: motu| moto)?$/.test(l)) { return { do: 'hello' }; }
  if (/^(?:undo|undo that|never ?mind|take that back)$/.test(l)) { return { do: 'undo' }; } if (/^(?:stop|quiet|be quiet|cancel|enough|thanks?|thank you)$/.test(l)) { return { do: 'stop' }; }
  if ((m = /^(?:tell|announce to|message|send) (?:the |to the )?(?:portal|home|everyone|family|kitchen)(?: that| to say| saying)?[: ]+(.+)$/i.exec(t)) || (m = /^(?:announce|say) (.+?)(?: (?:at home|on (?:the )?portal))$/i.exec(t)) || (m = /^announce (.+)$/i.exec(t))) { return { do: 'pSay', x: m[1] }; }
  if ((m = /^(.+?) on (?:the |my )?(?:portal|home (?:hub|screen))$/i.exec(t)) && !/^(?:what|who|how|why|when)\b/.test(l)) { m[1] = m[1].replace(/^show me /i, 'show '); return { do: 'pCmd', x: m[1] }; }
  if ((m = /^remind me\b(.*)$/i.exec(t)) || (m = /^set (?:a )?reminder\b(.*)$/i.exec(t))) { w = when(m[1], now); var tt = w.rest.replace(/^(?:for |to |about |that |of )+/i, '').replace(/\s+(?:to|at|on|for)$/i, ''); if (!tt) { tt = 'Reminder'; } return { do: 'remind', x: tt, at: w.at, every: w.every }; }
  if ((m = /^(?:wake me(?: up)?|set (?:an? )?alarm)\b(.*)$/i.exec(t))) { w = when(m[1].replace(/\bfor (?=\d)/i, 'at '), now); return { do: 'remind', x: 'Wake up', at: w.at, every: w.every, ring: true }; }
  if (/\btimer\b/.test(l)) { if (/^(?:cancel|stop|delete|clear|end)/.test(l)) { return { do: 'untimer' }; } var sec = span(l); if (/^(?:how|what)/.test(l)) { return { do: 'day', timers: true }; } if (sec > 0) { m = /\b(?:an?|the) ([a-z ]+?) timer/.exec(l); var nm = m && !span('1 ' + m[1]) && !/minutes?|hours?|seconds?|new|quick/.test(m[1]) ? m[1] : ''; m = /timer (?:for|of) .*? for (?:the )?([a-z ]+)$/.exec(l); return { do: 'timer', s: sec, x: nm || (m ? m[1] : '') }; } return { do: 'need', x: 'How long should the timer be? Try "set a timer for 10 minutes".' }; }
  if ((m = /^(?:cancel|delete|remove|forget) (?:the |my |all )?(?:reminders?|alarms?)(?: (?:to|for|about) )?(.*)$/i.exec(t)) || (m = /^(?:cancel|delete|remove) (?:the |my )?(.+?) (?:reminder|alarm)$/i.exec(t))) { return { do: 'unremind', x: tidy(m[1]) }; }
  if (/^(?:what|show|read|do i have|any).*\breminders?\b/.test(l)) { return { do: 'reminders' }; }
  if ((m = new RegExp('^(?:add|put|note) (.+?) (?:to|on|in|into) ' + LISTW + '$', 'i').exec(t))) { return { do: 'add', list: which(m[2]), x: things(m[1], which(m[2])) }; }
  if ((m = new RegExp('^add (?:to |on )?' + LISTW + '[:, ]+(.+)$', 'i').exec(t))) { return { do: 'add', list: which(m[1]), x: things(m[2], which(m[1])) }; }
  if ((m = new RegExp('^(?:remove|delete|take|cross|tick) (?:off )?(.+?) (?:from|off) ' + LISTW + '$', 'i').exec(t))) { return { do: 'del', list: which(m[2]), x: things(m[1], which(m[2])) }; }
  if ((m = new RegExp("^(?:what(?:'s| is)|show(?: me)?|read(?: me)?|open)(?: on)? " + LISTW + '$', 'i').exec(t))) { return { do: 'list', list: which(m[1]) }; }
  if ((m = new RegExp('^(?:clear|empty) ' + LISTW + '$', 'i').exec(t))) { return { do: 'clear', list: which(m[1]) }; }
  if ((m = /^(?:we need|i need|we are out of|we're out of|buy|get some|add) (?:some |more )?(.+)$/i.exec(t)) && l.length < 90 && !/\b(?:event|meeting|appointment|calendar)\b/.test(l) && !/^i need (?:to|help|you)\b/.test(l)) { return { do: 'add', list: 'shopping', x: things(m[1], 'shopping') }; }
  if ((m = /^(?:add|create|schedule|new|make) (?:an? |new )*(?:event|meeting|appointment)(?: for| called| to)?(.*)$/i.exec(t)) || (m = /^(?:add|put) (.+?) (?:to|on|in) (?:the |my )?calendar(.*)$/i.exec(t))) { w = when(m[1] + ' ' + (m[2] || ''), now); return { do: 'event', x: w.rest.replace(/^(?:for|on|at|called|with)\s+/i, function (z) { return /with/i.test(z) ? 'Meeting with ' : ''; }), at: w.at }; }
  if (/\b(?:weather|temperature|forecast|umbrella|raincoat|jacket)\b|\b(?:rain|snow|sunny|hot|cold)\b.*\b(?:today|tomorrow|tonight|outside)\b|^(?:will|is) it (?:going to )?(?:rain|snow)/.test(l) && l.length < 70) { m = /\b(?:in|at|for) ([a-z][a-z .,'-]+?)(?: (?:today|tomorrow|tonight|now|this week))?$/i.exec(t); w = when(t, now); var pl = m && !/^(?:the |my )?(?:morning|evening|afternoon|today|tomorrow|tonight|week|weekend|home|sunday|monday|tuesday|wednesday|thursday|friday|saturday)\b/i.test(m[1]) ? m[1] : ''; return { do: 'weather', place: pl, day: w.at && !/tonight/.test(l) ? Math.round((new Date(w.at).setHours(0, 0, 0, 0) - new Date(now).setHours(0, 0, 0, 0)) / 86400000) : 0 }; }
  if ((m = /^(?:navigate|directions?|take me|drive(?: me)?|start directions?) (?:to )?(.+)$/i.exec(t))) { return { do: 'nav', x: m[1].replace(/^(?:my |the )?(home|work|office)$/i, '$1') }; }
  if (/\b(?:commute|traffic)\b/.test(l) || /^how (?:long|far)\b.*\b(?:home|work|office)\b/.test(l)) { return { do: 'commute', x: /home/.test(l) ? 'home' : /work|office/.test(l) ? 'work' : '' }; }
  if (/^when (?:should|do) i (?:need to )?leave\b/.test(l)) { return { do: 'leave' }; }
  if (/\b(?:calendar|schedule|agenda|appointments?|meetings?|events?|my day)\b/.test(l) || /^what(?:'s| is| do i have)(?: (?:on|happening|planned))? ?(?:for )?(?:today|tomorrow|tonight|next|this week)?$/.test(l) || /^what do i have\b/.test(l)) { w = when(t, now); return { do: 'cal', day: w.at ? Math.round((new Date(w.at).setHours(0, 0, 0, 0) - new Date(now).setHours(0, 0, 0, 0)) / 86400000) : 0, next: /\bnext\b/.test(l) && !w.at }; }
  if (/^(?:pause|stop)(?: the)? (?:music|song|playback|spotify)$|^pause$/.test(l)) { return { do: 'media', x: 'pause' }; } if (/^(?:resume|continue|play)(?: the)?(?: music| song| spotify)?$/.test(l)) { return { do: 'media', x: 'play' }; } if (/^(?:next|skip)(?: (?:the |this )?(?:song|track))?$/.test(l)) { return { do: 'media', x: 'next' }; } if (/^(?:previous|last|go back)(?: (?:song|track))?$/.test(l)) { return { do: 'media', x: 'prev' }; }
  if ((m = /^play (.+?)(?: on (spotify|youtube))?$/i.exec(t))) { return { do: 'play', x: m[1], on: (m[2] || 'spotify').toLowerCase() }; }
  if (/\b(?:cricket|india).*\bscore\b|\bscore\b.*\b(?:cricket|india)\b|^(?:cricket|what's the score)$/.test(l)) { return { do: 'cricket' }; }
  if (/^what(?:'s| is) the time$|^what time is it$/.test(l)) { return { do: 'time' }; } if (/^what(?:'s| is) (?:the |today's )?date$|^what day is it$/.test(l)) { return { do: 'date' }; }
  if ((m = /^(?:call|dial|phone) ([+\d][\d ()-]{2,})$/i.exec(t))) { return { do: 'dial', x: m[1].replace(/[^\d+]/g, '') }; }
  if ((m = /^(?:open|launch|go to|show)(?: the| my| me)? (.+?)(?: app)?$/i.exec(t))) { return { do: 'open', x: m[1] }; }
  if ((m = /^(?:search(?: the web)?(?: for)?|google|look up) (.+)$/i.exec(t))) { return { do: 'web', x: m[1] }; }
  return null;
}
if (typeof module !== 'undefined') { module.exports = { when: when, span: span, parse: parse, steps: steps }; }
