#!/usr/bin/env node
// RGF Setup remote triage: reads a setup log (or a diagnostics zip, or a folder of them), flags known failure
// signatures from signatures.json, lists unmatched red lines as NEW, and names the nearest handheld we own
// from devices.json. No npm dependencies. See README.md.
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const os = require('os');
const { execFileSync } = require('child_process');

const HERE = __dirname;
const loadJson = f => JSON.parse(fs.readFileSync(path.join(HERE, f), 'utf8'));

// ------------------------------------------------------------------ input

/** Reads a zip in memory (stored and deflated entries). Returns [{name, text}] or throws. */
function readZip(buf) {
  let e = buf.length - 22;
  const min = Math.max(0, buf.length - 22 - 65535);
  while (e >= min && buf.readUInt32LE(e) !== 0x06054b50) e--;
  if (e < min) throw new Error('not a zip (no end record)');
  const count = buf.readUInt16LE(e + 10);
  let p = buf.readUInt32LE(e + 16);
  if (count === 0xffff || p === 0xffffffff) throw new Error('zip64');
  const out = [];
  for (let i = 0; i < count; i++) {
    if (buf.readUInt32LE(p) !== 0x02014b50) throw new Error('bad zip directory');
    const method = buf.readUInt16LE(p + 10), csize = buf.readUInt32LE(p + 20), usize = buf.readUInt32LE(p + 24);
    const nlen = buf.readUInt16LE(p + 28), xlen = buf.readUInt16LE(p + 30), clen = buf.readUInt16LE(p + 32), lho = buf.readUInt32LE(p + 42);
    const name = buf.toString('utf8', p + 46, p + 46 + nlen);
    p += 46 + nlen + xlen + clen;
    if (name.endsWith('/') || !isTextName(name) || usize > 32 * 1024 * 1024) continue;
    const start = lho + 30 + buf.readUInt16LE(lho + 26) + buf.readUInt16LE(lho + 28);
    const raw = buf.subarray(start, start + csize);
    const data = method === 0 ? raw : method === 8 ? zlib.inflateRawSync(raw) : null;
    if (data) out.push({ name, text: data.toString('utf8') });
  }
  return out;
}

const isTextName = n => /\.(txt|log|json)$/i.test(n);

function walk(dir, depth, out) {
  for (const ent of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, ent.name);
    if (ent.isDirectory()) { if (depth < 5) walk(full, depth + 1, out); }
    else if (isTextName(ent.name) && fs.statSync(full).size <= 32 * 1024 * 1024) out.push(full);
  }
  return out;
}

/** A log file, a zip, or a folder -> [{name, text}]. */
function loadInput(input) {
  const st = fs.statSync(input);
  if (st.isDirectory()) return walk(input, 0, []).map(f => ({ name: path.relative(input, f).replace(/\\/g, '/'), text: fs.readFileSync(f, 'utf8') }));
  const buf = fs.readFileSync(input);
  if (buf.length > 4 && buf.readUInt32LE(0) === 0x04034b50) {
    try { return readZip(buf); } catch (err) {
      // Zip64 or an odd zip: let Windows' tar (bsdtar) unpack it to a temp folder.
      const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'rgf-triage-'));
      try {
        execFileSync('tar', ['-xf', input, '-C', tmp], { stdio: 'ignore' });
        return walk(tmp, 0, []).map(f => ({ name: path.relative(tmp, f).replace(/\\/g, '/'), text: fs.readFileSync(f, 'utf8') }));
      } finally { fs.rmSync(tmp, { recursive: true, force: true }); }
    }
  }
  return [{ name: path.basename(input), text: buf.toString('utf8') }];
}

function kindOf(name, text) {
  const head = text.slice(0, 400);
  if (/^RGF Setup device report/.test(head)) return 'device-report';
  if (/(^|\/)blackbox\//i.test(name) || /^.*\n?written \d{4}-\d\d-\d\d/.test(head) && /\nmain screen \d+x\d+ \d+ dpi, screens/.test(head)) return /\.ok\.txt$/i.test(name) ? 'blackbox-ok' : 'blackbox';
  if (/\.json$/i.test(name)) return 'json';
  if (/^RGF Setup log, /.test(head)) return 'export';
  if (/^RGF Setup .{1,30} live log, /.test(head)) return 'live';
  if (/=== SET UP |RGF Setup \S|: version .+\((proven|not proven)/.test(text.slice(0, 200000))) return 'log';
  return 'other';
}

// ------------------------------------------------------------------ lines

const TS = /^(?:\d{4}-\d\d-\d\d )?\d\d:\d\d:\d\d(?![.\d]) ?/;
const LOGCAT = /^(?:\d\d-\d\d )?\d\d:\d\d:\d\d\.\d+\s+(?:\d+\s+\d+\s+)?([VDIWEF])[ /]([^:(]+?)\s*(?:\(\s*\d+\))?: /;

/** One raw line -> {text, error} with the time stamp and ERROR marker removed; logcat lines of other tags become ''. */
function strip(raw) {
  let s = raw.replace(/\r$/, '');
  const lc = LOGCAT.exec(s);
  if (lc) { if (!/^GoldenCard/.test(lc[2])) return { text: '', error: false }; s = s.slice(lc[0].length); return { text: s, error: lc[1] === 'E' }; }
  s = s.replace(TS, '');
  const error = /^ERROR(?: |$)/.test(s);
  if (error) s = s.replace(/^ERROR ?/, '');
  return { text: s, error };
}

// ------------------------------------------------------------------ builds

/** "test 74e", "72s-next3", "1.0.0" -> a number that sorts in build order (1.0.0 = test 72x, 1.0.1 comes after 74l). */
function buildRank(v) {
  if (!v) return null;
  const s = String(v).trim().toLowerCase();
  let m = /^(?:v)?(\d+)\.(\d+)\.(\d+)/.exec(s);
  if (m) { const n = +m[1] * 10000 + +m[2] * 100 + +m[3]; return n <= 10000 ? 72 * 100 + 24 : 7500 + (n - 10001) * 100; }
  m = /^(?:test )?(\d{1,3})([a-z])?(?![a-z])/.exec(s);
  if (m) return +m[1] * 100 + (m[2] ? m[2].charCodeAt(0) - 96 : 0);
  return null;
}

// ------------------------------------------------------------------ header

function parseDevice(lines, info) {
  const d = info || {};
  const set = (k, v) => { if (d[k] == null && v != null && v !== '') d[k] = v; };
  let m;
  d.storages = d.storages || []; d.inputs = d.inputs || [];
  let headerDone = false;
  lines.forEach((l, i) => {
    const s = l.text;
    if (!s) { if (i > 3) headerDone = true; return; }
    if ((m = /^RGF Setup log, (.+)$/.exec(s))) set('exported', m[1]);
    else if ((m = /^app (.+?) updated (.+)$/.exec(s))) { set('rgf', m[1]); set('rgfUpdated', m[2]); }
    else if ((m = /^RGF Setup (.+?) live log, (.+)$/.exec(s))) { set('rgf', m[1]); set('exported', m[2] + ' (live log)'); }
    else if ((m = /^(.+?) \| (.+?) \| (Basic|Mid|Strong|Very strong) \| Android (\S+) \(sdk (\d+)\)$/.exec(s))) { set('name', m[1]); set('chip', m[2]); set('tier', m[3]); set('android', m[4]); set('sdk', +m[5]); }
    else if ((m = /^(.+?) \| board (.*?) \| hardware (.*?) \| memory ([\d.]+) GB$/.exec(s))) { set('raw', m[1]); set('board', m[2]); set('hardware', m[3]); set('ramGb', +m[4]); }
    else if ((m = /^main screen (\d+)x(\d+), (\d+) dpi, font ([\d.]+)/.exec(s))) { set('w', +m[1]); set('h', +m[2]); set('dpi', +m[3]); set('font', +m[4]); }
    else if ((m = /^system language (\S+) \| displays (.+)$/.exec(s))) { set('language', m[1]); set('displays', m[2]); }
    else if ((m = /^connection (.+?) \| all files (\w+) \| accessibility helper (\w+)/.exec(s))) set('connection', `${m[1]} | all files ${m[2]} | accessibility helper ${m[3]}`);
    else if ((m = /^This handheld: (.+), ([^,]+) \((.+) power\)$/.exec(s))) { set('name', m[1]); set('chip', m[2]); set('tier', m[3]); }
    else if ((m = /^=== SET UP .* as (\S+) ===$/.exec(s))) set('raw', m[1].replace(/_/g, ' '));
    else if ((m = /^model (.+?): (D-pad only .+)$/.exec(s))) { set('dpadLine', m[2]); if (d.dpadOnly == null) d.dpadOnly = /^D-pad only true/.test(m[2]); set('name', m[1]); }
    else if ((m = /^folders used: (.+)$/.exec(s))) set('folders', m[1]);
    else if ((m = /^folder map: (.+)$/.exec(s))) set('folderMap', m[1]);
    else if ((m = /^Wi-Fi: (.+)$/.exec(s))) d.wifi = m[1];
    else if (!headerDone || !d.storages.length || !d.inputs.length) {
      // The handheld block is printed in the header and again at each run start: keep the first copy.
      if ((m = /^storage (\S+): games (.+?) \| bios (.+?) \| Download (\w+)/.exec(s)) && !d.storages.some(x => x.path === m[1])) d.storages.push({ path: m[1], games: m[2], bios: m[3] });
      else if ((m = /^input "(.*?)": (.*)$/.exec(s)) && !d.inputs.some(x => x.name === m[1])) d.inputs.push({ name: m[1], rest: m[2], pad: /<- the pad/.test(m[2]), external: /external true/.test(m[2]) });
    }
    // device-report.txt
    if ((m = /^manufacturer=(\S*) brand=(\S*) model=(.*?) device=(\S*) product=(\S*)/.exec(s))) { set('raw', `${m[1]} ${m[3]}`); set('device', m[4]); set('product', m[5]); set('name', m[3]); }
    else if ((m = /^board=(\S*) hardware=(\S*) android=(\S+) \(sdk (\d+)\)/.exec(s))) { set('board', m[1]); set('hardware', m[2]); set('android', m[3]); set('sdk', +m[4]); }
    else if ((m = /^Detected as: (.+?) · (.+?) · (.+)$/.exec(s))) { set('name', m[1]); set('chip', m[2]); set('tier', m[3]); }
    else if ((m = /^screen=(\d+)x(\d+) px, (\d+) dpi, font scale ([\d.]+)/.exec(s))) { set('w', +m[1]); set('h', +m[2]); set('dpi', +m[3]); set('font', +m[4]); }
    else if ((m = /^ram=([\d.]+) GB/.exec(s))) set('ramGb', +m[1]);
    else if ((m = /^soc=(.+)$/.exec(s))) set('soc', m[1]);
    else if ((m = /^controllers=(.+)$/.exec(s))) set('controllers', m[1]);
  });
  return d;
}

// ------------------------------------------------------------------ analysis

const RED = /\bERROR\b|\b[Ff]ail(?:ed|ure|s)?\b|[Cc]ouldn['\u2019]t|[Cc]ould not|\b[Ss]top(?:ped)?\b|\bSTOPPED\b/;
const ROW = /^ {2}(done|checked|not checked|skipped|left alone|failed): /;
const norm = s => s.replace(/\d+/g, 'N').replace(/\s+/g, ' ').trim();

function compile(sigs) {
  return sigs.map(s => {
    let re = null;
    if (s.match) { try { re = new RegExp(s.match, s.flags || ''); } catch (err) { throw new Error(`signatures.json: "${s.id}" has a bad regex: ${err.message}`); } }
    return Object.assign({}, s, { re });
  });
}

function analyse(text, sigs) {
  const raw = text.split('\n');
  const lines = raw.map(strip);
  const found = new Map();       // sig id -> {sig, hits:[{n, text, build, lastRun}]}
  const fresh = new Map();       // normalised reason -> {text, lines:[], hint}
  const versions = new Map();    // app -> {version, status, detail, n}
  const runs = [];
  let build = null, lastPause = 0, lastBack = 0, m;
  const add = (sig, n, t) => { if (!found.has(sig.id)) found.set(sig.id, { sig, hits: [] }); found.get(sig.id).hits.push({ n, text: t, build }); };

  lines.forEach((l, i) => {
    const s = l.text, n = i + 1;
    if (!s) return;
    if ((m = /^RGF Setup (test \S+|\d+\.\d+\.\d+\S*)$/.exec(s)) || (m = /^RGF Setup (.+?) live log, /.exec(s)) || (m = /^=== continued: RGF Setup (.+?) opened again/.exec(s))) build = m[1];
    if (/^=== SET UP (?!FINISHED|STOPPED).* ===$/.test(s)) runs.push({ start: n, title: s, end: null, how: null });
    else if (/^=== SET UP (FINISHED|STOPPED)/.test(s) && runs.length) { const r = runs[runs.length - 1]; if (!r.end) { r.end = n; r.how = /FINISHED/.test(s) ? 'finished' : 'stopped'; } }
    if (/scan of installed apps paused/.test(s)) lastPause = n;
    if (/scan of installed apps is back on/.test(s)) lastBack = n;
    if ((m = /^(.+?): version (.+?) \((proven|not proven[^)]*|no proven versions listed[^)]*)\)$/.exec(s))) {
      versions.set(m[1], { version: m[2], status: m[3] === 'proven' ? 'proven' : /^not proven/.test(m[3]) ? 'UNTESTED' : 'no list', detail: m[3] === 'proven' ? '' : m[3], n });
      if (m[3] === 'proven' || /^no proven/.test(m[3])) return;
    }
    // Screen text, the step summary and the by-hand list repeat or quote other lines: never findings of their own.
    if (/^ {2}on screen:|^on screen:|^steps: |^installed: |^ {2}- /.test(s)) return;

    let specific = false, generic = null;
    for (const sig of sigs) {
      if (!sig.re || !sig.re.test(s)) continue;
      if (sig.generic) { generic = generic || sig; continue; }
      specific = true; add(sig, n, s);
    }
    if (specific) return;
    const row = ROW.exec(s);
    const red = l.error || (row ? row[1] === 'failed' : !/^ {2}- /.test(s) && RED.test(s.replace(/\b0 failed\b/g, '')));
    if (!red) return;
    const reason = (/^ {2}failed: [^(]*\((.*)\)$/.exec(s) || /: stopped \((.*)\), set it by hand$/.exec(s) || [])[1];
    const key = norm(reason || s);
    if (!fresh.has(key)) fresh.set(key, { text: s.trim(), lines: [], hint: generic });
    const f = fresh.get(key); f.lines.push(n); if (!row) f.text = s.trim(); if (generic && !f.hint) f.hint = generic;
  });

  // Built-in checks.
  const last = runs[runs.length - 1];
  for (const sig of sigs) {
    if (sig.check === 'unfinishedRun') for (const r of runs) if (!r.end) add(sig, r.start, r.title);
    if (sig.check === 'scanNotRestored' && lastPause > lastBack) add(sig, lastPause, lines[lastPause - 1].text);
  }
  const lastStart = last ? last.start : 0;
  for (const f of found.values()) for (const h of f.hits) h.lastRun = h.n >= lastStart;
  for (const f of fresh.values()) f.lastRun = f.lines.some(n => n >= lastStart);
  return { lines, found, fresh, versions, runs, build, lineCount: raw.length };
}

// ------------------------------------------------------------------ device lookup

const key = s => String(s || '').toLowerCase().replace(/[^a-z0-9]/g, '');
const tokens = s => String(s || '').toLowerCase().replace(/([a-z])(\d)/g, '$1 $2').replace(/(\d)([a-z])/g, '$1 $2').split(/[^a-z0-9]+/).filter(Boolean);

function gpuFamilyOf(text) {
  const t = String(text || '');
  if (/powervr/i.test(t)) return 'powervr';
  if (/xclipse|exynos/i.test(t)) return 'xclipse';
  if (/adreno|snapdragon|dragonwing|qcom|\bsm\d{4}|\bsd ?\d{3}/i.test(t)) return 'adreno';
  if (/mali|dimensity|helio|mediatek|genio|unisoc|rockchip|\brk\d{4}|allwinner|amlogic|\bmt\d{4}|\bt\d{3}\b/i.test(t)) return 'mali';
  return null;
}

/** Fills what the log did not say from the catalog, and derives the traits section 3.1 of the toolkit matches on. */
function describe(info, db) {
  const d = Object.assign({}, info);
  const cands = [d.name, d.raw, String(d.raw || '').replace(/^\S+\s+/, ''), d.query].filter(Boolean);
  const keys = new Set(cands.map(key));
  d.ownedExact = db.owned.find(o => [o.name, o.name.replace(/ \(.*/, ''), ...o.models].some(mo => keys.has(key(mo)))) || null;
  // Catalog row: exact key, else the best word overlap.
  let best = null, bestScore = 0;
  const pool = d.ownedExact ? [] : db.known.concat(db.owned.map(o => Object.assign({ ownedRow: o }, o)));
  for (const k of pool) {
    for (const c of cands) {
      const names = [k.name, ...(k.models || [])];
      for (const nm of names) {
        let sc = key(nm) === key(c) ? 1 : 0;
        if (!sc) { const a = new Set(tokens(nm)), b = new Set(tokens(c)); const inter = [...a].filter(x => b.has(x)).length; sc = inter / (a.size + b.size - inter || 1); if (inter === a.size && a.size >= 2) sc = Math.max(sc, 0.8); }
        if (sc > bestScore) { bestScore = sc; best = k; }
      }
    }
  }
  if (best && bestScore >= 0.6) {
    d.catalog = best; d.catalogScore = bestScore;
    if (best.ownedRow && bestScore >= 0.99) d.ownedExact = best.ownedRow;
    const scr = /(\d{3,4})x(\d{3,4})/.exec(best.screen || '');
    const fill = (k, v) => { if (d[k] == null && v != null && v !== '' && v !== 'not recorded') { d[k] = v; (d.filled = d.filled || []).push(k); } };
    fill('android', best.android != null ? String(best.android) : null);
    if (scr) { fill('w', +scr[1]); fill('h', +scr[2]); }
    fill('chip', best.chip); fill('gpu', best.gpu);
    if (d.dpadOnly == null && best.dpadOnly != null) d.dpadOnly = best.dpadOnly;
    if (d.dpadOnly == null && best.sticks === false) d.dpadOnly = true;
    if (d.twoScreens == null && best.secondScreen) d.twoScreens = true;
  }
  // Chip from the board / hardware codes when the log's chip name is missing or raw.
  for (const code of [d.soc && d.soc.split(' ').pop(), d.board, d.hardware]) {
    if (!code) continue;
    const row = db.chips.find(c => new RegExp(c.match, 'i').test(code));
    if (row) { d.chipRow = row; break; }
  }
  d.gpuFamily = gpuFamilyOf(d.gpu) || gpuFamilyOf(d.chip) || (d.chipRow && d.chipRow.gpuFamily) || gpuFamilyOf(d.hardware) || null;
  const a = parseFloat(d.android), min = d.w && d.h ? Math.min(d.w, d.h) : null, max = d.w && d.h ? Math.max(d.w, d.h) : null;
  const ratio = min ? max / min : null;
  const all = [d.name, d.raw, d.query, d.chip, d.hardware, d.board].join(' ');
  if (d.twoScreens == null) d.twoScreens = /,\s*\d+ /.test(d.displays || '');
  const st = d.storages || [], withGames = st.filter(x => x.games && x.games !== 'none');
  const card = st.filter(x => !/emulated/.test(x.path)), internal = st.find(x => /emulated/.test(x.path));
  const padIn = (d.inputs || []).find(x => x.pad);
  const keypad = /mtk-kpd|gpio[-_]keys|qpnp_pon|pmic_pwrkey|sprd-keypad/;
  d.traits = {
    small43: !!min && ((ratio >= 1.25 && ratio <= 1.55 && min <= 768) || (d.font || 1) >= 1.2),
    smallSquare: !!min && (min <= 720 || ratio === 1),
    twoScreens: !!d.twoScreens,
    android12: a >= 12 && a < 13, android13: a === 13, android14: a === 14, android15: a === 15, android16: a >= 16,
    maliOrMediatek: d.gpuFamily === 'mali' || /dimensity|helio|mediatek|\bmt\d{4}/i.test(all),
    unisoc: /unisoc|\bums\d|\bt6\d\d\b|\bt8\d\d\b/i.test(all),
    noCard: st.length > 0 && card.length === 0,
    gamesInternalBiosCard: !!internal && internal.games !== 'none' && card.some(x => x.games === 'none' && x.bios !== 'none'),
    gamesBoth: withGames.length >= 2,
    nestedRoms: /\/roms\/roms\b/i.test(d.folders || '') || st.some(x => /\/roms\/roms\b/i.test(x.games)),
    noSticks: d.dpadOnly === true,
    externalPad: !!padIn && (keypad.test(padIn.name) || (padIn.external && (d.inputs || []).some(x => keypad.test(x.name)))),
    anbernic: /anbernic|\brg ?\d{3}|\brg[ -]/i.test(all), ayn: /\bayn\b|odin|thor/i.test(all), retroid: /retroid|moorechip/i.test(all),
    lowRam: d.ramGb != null && d.ramGb < 7.6,
    gammaos: /gammaos|lineage/i.test(all)
  };
  if (d.traits.small43 && ratio !== 1 && !(min < 700 && ratio > 1.6)) d.traits.smallSquare = false; // the Konkr row wins for 4:3 / big font
  d.unproven = [];
  if (a && a <= 11) d.unproven.push(`Android ${d.android}: we own nothing on Android 10 or 11 (Android 10 is not supported at all)`);
  if (min && min <= 480) d.unproven.push(`${d.w}x${d.h}: no screen at or below 640x480 has been tested`);
  if (d.w && d.h && d.h > d.w) d.unproven.push('Portrait main screen: untested');
  if (d.gpuFamily === 'powervr') d.unproven.push('PowerVR GPU: we own none; never offer Turnip');
  if (d.gpuFamily === 'xclipse') d.unproven.push('Xclipse GPU: we own none; never offer Turnip');
  if (/t820|ums9620/i.test(all)) d.unproven.push('Unisoc T820: we own none');
  if (/dimensity/i.test(all) && !/8300/.test(all)) d.unproven.push('A Dimensity other than the RG557\'s 8300: we own none');
  if (/ayaneo/i.test(all) && !/konkr/i.test(all)) d.unproven.push('AYANEO\'s own models: we own none (only the Konkr ones)');
  if (d.language && !/^en\b/i.test(d.language)) d.unproven.push(`System language ${d.language}: screen steps do not run (files only)`);
  if (d.chip && /^(qcom|mt\d|ums|unknown)/i.test(d.chip)) d.unproven.push(`Chip shows as "${d.chip}": the chip table missed it, ask for AutoSetup/device-report.txt`);
  return d;
}

/** The owned handhelds, best stand-in first, with the traits that chose each. */
function nearest(d, db) {
  const score = new Map(db.owned.map(o => [o.name, { device: o, score: 0, why: [] }]));
  for (const r of db.standIns) {
    if (!d.traits[r.trait]) continue;
    r.use.forEach((nm, i) => { const s = score.get(nm); if (s) { s.score += r.weight - i * 2; s.why.push(r.when + (r.why ? ` (${r.why})` : '')); } });
  }
  const a = parseFloat(d.android);
  for (const s of score.values()) {
    const o = s.device;
    if (d.ownedExact === o) { s.score += 1000; s.why.unshift('We own this handheld'); }
    if (a && o.android && Math.abs(a - o.android) === 1) s.score += 5;
    if (d.gpuFamily && o.gpuFamily === d.gpuFamily) s.score += 6;
    // Same maker (same firmware habits) and same chip break ties between handhelds on the same Android.
    const fam = t => /retroid|moorechip/i.test(t) ? 'retroid' : /\bayn\b|odin|thor/i.test(t) ? 'ayn' : /anbernic/i.test(t) ? 'anbernic' : /konkr|ayaneo|arbor/i.test(t) ? 'konkr' : null;
    const mine = fam([d.name, d.raw, d.query, d.catalog && d.catalog.name].join(' '));
    if (mine && mine === fam(o.maker + ' ' + o.name)) s.score += 8;
    if (d.chip && o.chip && (d.chip.includes(o.chip) || o.chip.includes(d.chip))) s.score += 6;
    if (d.w && o.screen === `${Math.max(d.w, d.h)}x${Math.min(d.w, d.h)}`) s.score += 8;
    if (o.gammaos && !d.traits.gammaos) s.score -= 60; // GammaOS devices only stand in for GammaOS
  }
  return [...score.values()].filter(s => s.score > 0).sort((x, y) => y.score - x.score);
}

function deviceLines(d, db, opt) {
  const out = [];
  const ranked = nearest(d, db);
  const noMatch = d.unproven.some(u => /Android (?:[1-9]|1[01])\b|640x480|Portrait|PowerVR|language/.test(u));
  if (d.ownedExact) out.push(`We own this handheld: ${d.ownedExact.name}. Reproduce on it.`);
  else if (d.catalog) out.push(`Catalog match: ${d.catalog.name}${d.catalogScore < 0.99 ? ' (closest name, check it)' : ''}${d.catalog.ownedRow ? '' : ' - not owned, so everything about it is unproven'}${d.filled ? `; filled from the catalog: ${d.filled.join(', ')}` : ''}`);
  else out.push('Not in devices.json: an unknown handheld. Ask for AutoSetup/device-report.txt.');
  for (const u of d.unproven) out.push(`UNPROVEN here: ${u}`);
  if (!ranked.length) { out.push('Nearest handheld of ours: none stands in on what is known.'); out.push(db.noMatchAdvice); return out; }
  const top = ranked[0], o = top.device;
  if (!d.ownedExact) out.push(`Nearest handheld of ours: ${o.name}`);
  out.push(`  ${o.name}: Android ${o.android || 'not recorded'}, ${o.screen}${o.font && o.font !== 1 ? ` font ${o.font}` : ''}${o.secondScreen ? ` + second screen ${o.secondScreen}` : ''}, ${o.chip} / ${o.gpu}${o.ramGb ? `, ${o.ramGb} GB reported` : ''}, ${o.os}`);
  out.push(`  storage: ${o.storage}`);
  out.push(`  stands in for: ${o.standsFor}`);
  if (top.why.length) out.push(`  chosen because: ${[...new Set(top.why)].join('; ')}`);
  out.push('  known traps:');
  for (const t of o.traps) out.push(`    - ${t}`);
  out.push(`  read: LESSONS_LEARNED.md ${o.lessons.join('; ')}`);
  // Traits the top pick does not cover.
  const covered = new Set(db.standIns.filter(r => r.use.includes(o.name)).map(r => r.trait));
  const also = db.standIns.filter(r => d.traits[r.trait] && !covered.has(r.trait));
  for (const r of also) out.push(`  also: for "${r.when}" use ${r.use.join(' or ')}${r.why ? ` (${r.why})` : ''}`);
  if (opt && opt.verbose && ranked.length > 1) out.push(`  runners-up: ${ranked.slice(1, 4).map(s => `${s.device.name} (${s.score})`).join(', ')}`);
  if (noMatch) out.push(db.noMatchAdvice);
  return out;
}

// ------------------------------------------------------------------ report

const mask = (s, raw) => raw ? s : s.replace(/\b[0-9A-F]{4}-[0-9A-F]{4}\b/g, 'XXXX-XXXX');
const nums = (a, max = 12) => a.length <= max ? a.join(', ') : `${a.slice(0, max).join(', ')} (+${a.length - max} more)`;

function fixNote(sig, hits, headBuild) {
  if (!sig.fixedIn) return null;
  // The build is tracked from RGF's own start lines; a hit before the first one only gets the header's build if it is in the last run.
  const h = hits[hits.length - 1], b = h.build || (h.lastRun ? headBuild : null), fr = buildRank(sig.fixedIn), br = buildRank(b);
  if (br == null || fr == null) return `Fixed in ${sig.fixedIn}. This log's build ("${b || 'not stated'}") could not be compared: check it by hand.`;
  return br < fr ? `Fixed in ${sig.fixedIn}; the newest hit is from ${b} (older): tell the user to update RGF Setup first.`
    : `Was fixed in ${sig.fixedIn}, but the newest hit is from ${b} (the same or newer): a regression or a new variant. Look closer.`;
}

function report(files, opt) {
  const db = loadJson('devices.json');
  const sigs = compile(loadJson('signatures.json').signatures);
  const L = [], json = { files: [] };
  const logs = files.filter(f => ['export', 'live', 'log', 'blackbox'].includes(f.kind));
  const reports = files.filter(f => f.kind === 'device-report');
  // One handheld per bundle: the device report first, then the export header, then the rest.
  let info = {};
  for (const f of reports.concat(files.filter(f => f.kind === 'export'), files.filter(f => f.kind === 'live' || f.kind === 'log'))) info = parseDevice(f.text.split('\n').map(strip), info);
  if (opt.device) info.query = opt.device;
  const d = describe(info, db);
  json.device = { name: d.name, raw: d.raw, android: d.android, sdk: d.sdk, rgf: d.rgf, chip: d.chip, tier: d.tier, board: d.board, hardware: d.hardware, ramGb: d.ramGb, screen: d.w ? `${d.w}x${d.h}` : null, font: d.font, language: d.language, displays: d.displays, connection: d.connection, owned: !!d.ownedExact, nearest: (nearest(d, db)[0] || { device: {} }).device.name || null, unproven: d.unproven };

  L.push('== Handheld ==');
  L.push(`Device:   ${d.name || d.query || 'not stated in this log'}${d.raw && d.raw !== d.name ? `  (reports: ${d.raw})` : ''}`);
  L.push(`Android:  ${d.android ? `${d.android}${d.sdk ? ` (sdk ${d.sdk})` : ''}` : 'not stated'}`);
  const br = buildRank(d.rgf);
  L.push(`RGF:      ${d.rgf || 'not stated'}${d.rgf && /test/i.test(d.rgf) ? ' (tester build)' : ''}${d.rgfUpdated ? `, installed ${d.rgfUpdated}` : ''}${d.exported ? `; log of ${d.exported}` : ''}`);
  if (d.chip || d.board) L.push(`Chip:     ${d.chip || 'not stated'}${d.tier ? ` (${d.tier})` : ''}${d.board ? ` | board ${d.board}` : ''}${d.hardware ? ` | hardware ${d.hardware}` : ''}${d.ramGb != null ? ` | memory ${d.ramGb} GB` : ''}${d.chipRow && d.chip && !d.chip.includes(d.chipRow.name) && !d.chipRow.name.includes(d.chip) ? ` | chip table says: ${d.chipRow.name}` : ''}`);
  if (d.w) L.push(`Screen:   ${d.w}x${d.h}${d.dpi ? `, ${d.dpi} dpi` : ''}${d.font ? `, font ${d.font}` : ''}${d.displays ? ` | displays ${d.displays}` : ''}${d.language ? ` | language ${d.language}` : ''}`);
  if (d.connection) L.push(`Access:   ${d.connection}`);
  const pad = (d.inputs || []).find(x => x.pad);
  if (pad || d.dpadLine) L.push(`Controls: ${pad ? `pad "${pad.name}"${pad.external ? ' (external)' : ''}` : 'no pad line'}${d.dpadLine ? ` | ${d.dpadLine}` : ''}`);
  for (const s of d.storages || []) L.push(mask(`Storage:  ${s.path}: games ${s.games} | bios ${s.bios}`, opt.raw));
  if (d.wifi) L.push(`Wi-Fi:    ${d.wifi}`);
  L.push('');
  for (const x of deviceLines(d, db, opt)) L.push(x);
  if (opt.deviceOnly) return { text: L.join('\n') + '\n', json };

  for (const f of logs) {
    // A blackbox file is one stop reason (line 1) and then a step trace: only the reason is a finding.
    const a = analyse(f.kind === 'blackbox' ? f.text.split('\n')[0] : f.text, sigs);
    // noGamesFound is judged on the handheld block.
    const ng = sigs.find(s => s.check === 'noGamesFound');
    if (ng && (d.storages || []).length && d.storages.every(s => s.games === 'none') && f.kind !== 'blackbox') a.found.set(ng.id, { sig: ng, hits: [{ n: 1, text: 'every storage line says "games none"', build: a.build, lastRun: true }] });
    const all = [...a.found.values()];
    const faults = all.filter(x => x.sig.level !== 'info'), infos = all.filter(x => x.sig.level === 'info');
    const fresh = [...a.fresh.values()];
    const jf = { file: f.name, kind: f.kind, lines: a.lineCount, runs: a.runs, matched: all.map(x => ({ id: x.sig.id, level: x.sig.level, title: x.sig.title, lines: x.hits.map(h => h.n), fixedIn: x.sig.fixedIn || null })), new: fresh.map(x => ({ text: mask(x.text, opt.raw), lines: x.lines })), versions: [...a.versions].map(([app, v]) => Object.assign({ app }, v)) };
    json.files.push(jf);
    if (f.kind === 'blackbox' && !all.length && !fresh.length) continue;

    L.push('', `== ${f.name} (${f.kind}, ${f.text.split('\n').length} lines) ==`);
    if (f.kind === 'blackbox') { const scr = /^main screen .*$/m.exec(f.text), on = /^\s*on screen: .*$/m.exec(f.text); if (scr) L.push(scr[0].trim()); if (on) L.push(mask(on[0].trim().slice(0, 300), opt.raw)); }
    if (a.runs.length) {
      const r = a.runs[a.runs.length - 1];
      L.push(`Runs in this file: ${a.runs.length}. Last run starts at line ${r.start}: ${r.how ? `${r.how} at line ${r.end}` : 'NO end line (cut off, or still running)'}. "[last run]" marks findings in it.`);
    }
    L.push('', `-- Known failures: ${faults.length} --`);
    faults.sort((x, y) => y.hits[y.hits.length - 1].n - x.hits[x.hits.length - 1].n);
    for (const x of faults) {
      const s = x.sig, hs = x.hits;
      L.push(`[${s.id}] ${s.title}${hs.some(h => h.lastRun) ? '  [last run]' : ''}`);
      L.push(`   lines: ${nums(hs.map(h => h.n))}`);
      const seen = new Set();
      for (const h of hs.slice().reverse()) { const k = norm(h.text); if (seen.has(k) || seen.size >= 2) continue; seen.add(k); L.push(mask(`   > ${h.text.trim().slice(0, 240)}`, opt.raw)); }
      L.push(`   cause: ${s.cause}`);
      L.push(`   fix:   ${s.fix}`);
      const fnote = fixNote(s, hs, d.rgf); if (fnote) L.push(`   build: ${fnote}`);
      L.push(`   read:  ${s.lessons}${s.section !== 'logs' ? ` | TOOLKIT ${s.section}` : ''} | evidence: ${s.evidence}`);
    }
    L.push('', `-- NEW: unmatched red lines: ${fresh.length} --`);
    fresh.sort((x, y) => y.lines[y.lines.length - 1] - x.lines[x.lines.length - 1]);
    for (const x of fresh) {
      L.push(mask(`NEW  ${x.text.slice(0, 300)}${x.lastRun ? '  [last run]' : ''}`, opt.raw));
      L.push(`   lines: ${nums(x.lines)}`);
      if (x.hint) L.push(`   reading rule: ${x.hint.cause} ${x.hint.fix}`);
    }
    if (fresh.length) L.push('   (add each new one to signatures.json once its cause is known: README.md "Adding a signature")');
    if (infos.length) {
      L.push('', `-- Context, not faults: ${infos.length} --`);
      for (const x of infos) {
        L.push(`[${x.sig.id}] ${x.sig.title}: line${x.hits.length > 1 ? 's' : ''} ${nums(x.hits.map(h => h.n), 6)}`);
        if (opt.verbose) { L.push(`   cause: ${x.sig.cause}`); L.push(`   fix:   ${x.sig.fix}`); L.push(`   read:  ${x.sig.lessons}`); }
      }
    }
    if (a.versions.size) {
      const vs = [...a.versions].sort((x, y) => (x[1].status === 'proven') - (y[1].status === 'proven') || x[0].localeCompare(y[0]));
      L.push('', `-- App versions: ${vs.length} (${vs.filter(v => v[1].status !== 'proven').length} not proven) --`);
      for (const [app, v] of vs) L.push(`${v.status === 'proven' ? 'proven  ' : v.status === 'UNTESTED' ? 'UNTESTED' : 'no list '}  ${app} ${v.version}${v.detail ? `  (${v.detail})` : ''}  [line ${v.n}]`);
    } else if (f.kind !== 'blackbox') L.push('', '-- App versions: none in this file (version lines are only written when an app\'s script runs) --');
  }
  if (!logs.length) L.push('', 'No setup log found in the input (looked for an export, a live log or a blackbox file).');
  const others = files.filter(f => f.kind === 'blackbox-ok');
  if (others.length) L.push('', `Passed scripts (blackbox .ok): ${others.map(f => path.basename(f.name).replace(/\.ok\.txt$/, '')).join(', ')}`);
  if (br != null && br < buildRank('1.0.0')) L.push('', `Note: RGF ${d.rgf} is older than the public 1.0.0. Answer "update first" before any diagnosis (LESSONS 11 V11).`);
  return { text: L.join('\n') + '\n', json };
}

// ------------------------------------------------------------------ cli

function findSignatures(words) {
  const sigs = loadJson('signatures.json').signatures, w = words.toLowerCase().split(/\s+/).filter(Boolean);
  const hit = sigs.filter(s => w.every(x => JSON.stringify(s).toLowerCase().includes(x)));
  return hit.map(s => `[${s.id}] ${s.title}  (${s.level}${s.fixedIn ? `, fixed in ${s.fixedIn}` : ''})\n   cause: ${s.cause}\n   fix:   ${s.fix}\n   read:  ${s.lessons} | evidence: ${s.evidence}`).join('\n') || 'No signature mentions that.';
}

const USAGE = `RGF Setup triage
  node tools/triage/triage.js <log file | diagnostics zip | folder> [options]
  node tools/triage/triage.js --device "<model>"      look a handheld up without a log
  node tools/triage/triage.js --find "<words>"        search the signatures (also the ones with no log text)
Options:
  --device "<model>"  use this model for the lookup when the log does not name one (or to override nothing: the log wins)
  --verbose           causes and fixes for the context lines too, and the runner-up handhelds
  --raw               keep storage ids (XXXX-XXXX is shown by default)
  --json              machine-readable output
`;

function main(argv) {
  const opt = { raw: false, verbose: false, json: false, device: null, find: null };
  const rest = [];
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--raw') opt.raw = true; else if (a === '--verbose' || a === '-v') opt.verbose = true; else if (a === '--json') opt.json = true;
    else if (a === '--device') opt.device = argv[++i]; else if (a === '--find') opt.find = argv[++i];
    else if (a === '--help' || a === '-h') { process.stdout.write(USAGE); return 0; }
    else if (a.startsWith('--')) { process.stderr.write(`Unknown option ${a}\n${USAGE}`); return 2; }
    else rest.push(a);
  }
  if (opt.find) { process.stdout.write(findSignatures(opt.find) + '\n'); return 0; }
  if (!rest.length && !opt.device) { process.stderr.write(USAGE); return 2; }
  let files = [];
  if (rest.length) {
    if (!fs.existsSync(rest[0])) { process.stderr.write(`Not found: ${rest[0]}\n`); return 2; }
    files = loadInput(rest[0]).map(f => Object.assign(f, { kind: kindOf(f.name, f.text) }));
  } else opt.deviceOnly = true;
  const r = report(files, opt);
  process.stdout.write(opt.json ? JSON.stringify(r.json, null, 1) + '\n' : (rest.length ? `RGF triage: ${rest[0]}\n\n` : '') + r.text);
  return 0;
}

if (require.main === module) process.exitCode = main(process.argv.slice(2));
module.exports = { main, report, analyse, compile, loadInput, readZip, kindOf, parseDevice, describe, nearest, buildRank, strip, findSignatures };
