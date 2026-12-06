#!/usr/bin/env node
// Tests for tools/triage. Run: node tools/triage/test/run.js
// The samples are real logs from our own handhelds, redacted (card ids, on-screen text, game file names).
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const zlib = require('zlib');
const { spawnSync } = require('child_process');
const T = require('../triage.js');

const SAMPLES = path.join(__dirname, 'samples');
const TRIAGE = path.join(__dirname, '..', 'triage.js');
let passed = 0, failed = 0;
function test(name, fn) {
  try { fn(); passed++; console.log(`ok    ${name}`); }
  catch (err) { failed++; console.log(`FAIL  ${name}\n      ${String(err.message).split('\n').join('\n      ')}`); }
}
const eq = (a, b, what) => { if (JSON.stringify(a) !== JSON.stringify(b)) throw new Error(`${what}: expected ${JSON.stringify(b)}, got ${JSON.stringify(a)}`); };
const ok = (v, what) => { if (!v) throw new Error(what); };

function run(input, extra) {
  const files = input ? T.loadInput(input).map(f => Object.assign(f, { kind: T.kindOf(f.name, f.text) })) : [];
  return T.report(files, Object.assign({ raw: false, verbose: false, deviceOnly: !input }, extra || {}));
}
const ids = (r, i = 0) => r.json.files[i].matched.map(m => m.id);
const has = (r, list, i = 0) => { const got = ids(r, i); for (const id of list) ok(got.includes(id), `expected signature "${id}", got: ${got.join(', ')}`); };
const hasNot = (r, list, i = 0) => { const got = ids(r, i); for (const id of list) ok(!got.includes(id), `did not expect signature "${id}"`); };
const linesOf = (r, id, i = 0) => (r.json.files[i].matched.find(m => m.id === id) || { lines: [] }).lines;

// ---------------------------------------------------------------- data files

test('signatures.json: every regex compiles, ids are unique, every entry has cause, fix and a lessons reference', () => {
  const j = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'signatures.json'), 'utf8'));
  T.compile(j.signatures);
  eq(new Set(j.signatures.map(s => s.id)).size, j.signatures.length, 'unique ids');
  for (const s of j.signatures) {
    ok(s.title && s.cause && s.fix && s.lessons && s.evidence, `"${s.id}" is missing a field`);
    ok(['fault', 'info', 'user-report'].includes(s.level), `"${s.id}" has a bad level`);
    ok(s.match || s.check || s.level === 'user-report', `"${s.id}" has no regex, no check and is not a user-report`);
    if (s.fixedIn) ok(T.buildRank(s.fixedIn) != null, `"${s.id}" fixedIn "${s.fixedIn}" is not a build`);
  }
  ok(j.signatures.length >= 90, 'fewer signatures than were seeded');
});

test('devices.json and signatures.json hold no serials, addresses or email addresses', () => {
  for (const f of ['devices.json', 'signatures.json']) {
    const t = fs.readFileSync(path.join(__dirname, '..', f), 'utf8');
    ok(!/[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+\.[A-Za-z]{2,}/.test(t), `${f} has an email address`);
    ok(!/\b\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}\b/.test(t), `${f} has an IP address`);
    ok(!/"serial"|adb serial|\b[0-9A-F]{4}-[0-9A-F]{4}\b/.test(t), `${f} has a serial or a card id`);
  }
});

test('samples are redacted: no email, no address, no real card id, no user folder', () => {
  const walk = d => fs.readdirSync(d, { withFileTypes: true }).flatMap(e => e.isDirectory() ? walk(path.join(d, e.name)) : [path.join(d, e.name)]);
  for (const f of walk(SAMPLES)) {
    const t = fs.readFileSync(f, 'utf8');
    ok(!/[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+\.[A-Za-z]{2,}/.test(t), `${f} has an email address`);
    ok(!/\b(?:192\.168|10\.\d+|172\.(?:1[6-9]|2\d|3[01]))\.\d+\.\d+\b/.test(t), `${f} has a private address`);
    ok(!/Users[\\/](?!\(user\))[A-Za-z]/.test(t), `${f} has a user folder`);
    for (const m of t.match(/\b[0-9A-F]{4}-[0-9A-F]{4}\b/g) || []) ok(/^ABCD-000\d$/.test(m), `${f} has a card id ${m}`);
  }
});

test('build order: tests, the 1.0.0 release (= 72x) and 1.0.1', () => {
  const r = T.buildRank;
  ok(r('test 72b') < r('72c') && r('72c') < r('test 72s-next3') && r('test 72z') < r('73a') && r('74e') < r('74f'), 'tester builds');
  ok(r('1.0.0') > r('72w') && r('1.0.0') < r('72y') && r('1.0.1') > r('test 74l') && r('1.0.2') > r('1.0.1'), 'releases');
  eq(r('not a build'), null, 'unknown');
});

// ---------------------------------------------------------------- sample logs

test('Odin 3 Portal export (test 74e): overlay stop, fixed in 74f, update first', () => {
  const r = run(path.join(SAMPLES, 'odin3portal-74e-export.txt'));
  eq(r.json.device.name, 'Ayn Odin3 Portal', 'device');
  eq([r.json.device.android, r.json.device.sdk, r.json.device.rgf], ['15', 35, 'test 74e'], 'android / sdk / rgf');
  eq(r.json.device.owned, true, 'owned');
  eq(r.json.device.nearest, 'AYN Odin 3 Portal', 'nearest');
  has(r, ['not-in-front', 'app-crashed', 'armsx2-ini', 'untested-version', 'nested-roms']);
  eq(linesOf(r, 'not-in-front'), [163, 176, 388, 389, 412, 443], 'not-in-front lines');
  ok(/Fixed in 74f; the newest hit is from test 74e \(older\): tell the user to update/.test(r.text), 'fixed-in note for 74f');
  eq(r.json.files[0].runs.length, 2, 'runs');
  const v = Object.fromEntries(r.json.files[0].versions.map(x => [x.app, x.status]));
  eq([v.ARMSX2, v.Azahar, v['ES-DE'], v.PPSSPP, v.Dolphin, v.RAOfflineProxy], ['UNTESTED', 'UNTESTED', 'UNTESTED', 'proven', 'proven', 'no list'], 'version marks');
  ok(/UNTESTED {2}ARMSX2 3\.0 {2}\(not proven: RGF Setup knows 2\.9\.6, 2\.9\.7, 2\.9\.5\)/.test(r.text), 'version line text');
  eq(r.json.files[0].new.length, 0, 'NEW lines: ' + JSON.stringify(r.json.files[0].new));
  ok(!/75D7-DC5F/.test(r.text) && /\/storage\/XXXX-XXXX/.test(r.text), 'storage id masked');
});

test('RG Rotate live log (test 72b): no header, device from the run line, Cannoli fixed in 72c, NEW lines flagged', () => {
  const r = run(path.join(SAMPLES, 'rotate-72b-live.txt'));
  eq(r.json.files[0].kind, 'live', 'kind');
  eq([r.json.device.rgf, r.json.device.android, r.json.device.owned, r.json.device.nearest], ['test 72b', undefined, true, 'Anbernic RG Rotate'], 'rgf / android / owned / nearest');
  has(r, ['cannoli-settings', 'wd-dropped', 'conn-none', 'vita3k-firmware', 'stayed-on-welcome', 'row-below-fold', 'needs-newer-android', 'github-limit', 'turnip-not-adreno']);
  ok(/Fixed in 72c; the newest hit is from test 72b \(older\)/.test(r.text), 'Cannoli fixed-in note');
  const fresh = r.json.files[0].new.map(x => x.text);
  ok(fresh.some(t => /ES-DE setup: stopped \("\^Storage permission\$/.test(t)), 'the unknown ES-DE stop is listed as NEW');
  ok(fresh.some(t => /couldn't find the folder "ROMs" in its firmware browser/.test(t)), 'the unknown ARMSX3 stop is listed as NEW');
  eq(fresh.length, 2, 'NEW count: ' + JSON.stringify(fresh));
  ok(/reading rule: RGF pressed something and the next page never showed/.test(r.text), 'generic reading rule shown on a NEW line');
  ok(/App versions: none in this file/.test(r.text), 'no version lines in this old build');
});

test('Konkr Pocket Advance app log (test 70): keypad chosen as the pad, crash, one NEW line', () => {
  const r = run(path.join(SAMPLES, 'konkradvance-70-applog.txt'));
  eq([r.json.device.name, r.json.device.owned, r.json.device.nearest], ['Arbor GT78-VN', true, 'Konkr Pocket Advance'], 'device');
  has(r, ['keypad-chosen', 'app-crashed', 'row-below-fold', 'turnip-not-adreno', 'yaba-play-wall']);
  ok(r.json.files[0].new.some(x => /iiSU setup: stopped \(couldn't find "\^Start\$"\)/.test(x.text)), 'iiSU ^Start$ is NEW');
  ok(/built-in input device is a keypad \(mtk-kpd\)/.test(r.text), 'the Advance trap is printed');
});

test('RP6 1.0.0 clean export: no faults, no NEW lines, all versions proven', () => {
  const r = run(path.join(SAMPLES, 'rp6-1.0.0-clean-export.txt'));
  eq([r.json.device.name, r.json.device.android, r.json.device.rgf, r.json.device.chip, r.json.device.screen], ['Retroid Pocket 6', '13', '1.0.0', 'Snapdragon 8 Gen 2', '1920x1080'], 'device');
  eq(r.json.files[0].matched.filter(m => m.level !== 'info').map(m => m.id), [], 'faults');
  eq(r.json.files[0].new, [], 'NEW lines');
  eq(r.json.files[0].versions.length, 26, 'version lines');
  ok(r.json.files[0].versions.every(v => v.status === 'proven'), 'all proven');
  has(r, ['low-memory']);
  ok(!/older than the public 1\.0\.0/.test(r.text), 'no update-first note on 1.0.0');
});

test('RP6 export (test 72b): cut-off run, Wireless debugging drop, a run with no end line', () => {
  const r = run(path.join(SAMPLES, 'rp6-72b-cutoff-wifi-export.txt'));
  has(r, ['run-cut-off', 'run-unfinished', 'wd-dropped', 'cannoli-settings', 'iisu-0-consoles', 'picker-folder-not-found', 'conn-stop']);
  eq(linesOf(r, 'run-unfinished'), [29], 'the run that never ended');
  eq(r.json.files[0].runs.map(x => x.how), [null, 'stopped'], 'runs');
  eq(r.json.files[0].new, [], 'NEW lines');
  ok(/older than the public 1\.0\.0\. Answer "update first"/.test(r.text), 'update-first note');
});

// ---------------------------------------------------------------- zip, folder, cli

function makeZip(entries) { // [name, text, store?]
  const locals = [], central = []; let off = 0;
  for (const [name, text, store] of entries) {
    const raw = Buffer.from(text, 'utf8'), nm = Buffer.from(name, 'utf8'), data = store ? raw : zlib.deflateRawSync(raw), crc = zlib.crc32(raw);
    const lh = Buffer.alloc(30); lh.writeUInt32LE(0x04034b50, 0); lh.writeUInt16LE(20, 4); lh.writeUInt16LE(store ? 0 : 8, 8); lh.writeUInt32LE(crc, 14); lh.writeUInt32LE(data.length, 18); lh.writeUInt32LE(raw.length, 22); lh.writeUInt16LE(nm.length, 26);
    const ch = Buffer.alloc(46); ch.writeUInt32LE(0x02014b50, 0); ch.writeUInt16LE(20, 4); ch.writeUInt16LE(20, 6); ch.writeUInt16LE(store ? 0 : 8, 10); ch.writeUInt32LE(crc, 16); ch.writeUInt32LE(data.length, 20); ch.writeUInt32LE(raw.length, 24); ch.writeUInt16LE(nm.length, 28); ch.writeUInt32LE(off, 42);
    locals.push(lh, nm, data); central.push(ch, nm); off += 30 + nm.length + data.length;
  }
  const cd = Buffer.concat(central), end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0); end.writeUInt16LE(entries.length, 8); end.writeUInt16LE(entries.length, 10); end.writeUInt32LE(cd.length, 12); end.writeUInt32LE(off, 16);
  return Buffer.concat([...locals, cd, end]);
}
// Written in the format of saveDeviceReport() (MainViewModel.kt); no real device report exists on this PC, so this one is made up.
const DEVICE_REPORT = [
  'RGF Setup device report (2026-12-02 10:00)', 'Detected as: Anbernic RG406H · Unisoc T820 · Mid',
  'manufacturer=Anbernic brand=Anbernic model=RG406H device=RG406H product=RG406H', 'board=ums9620_2h10 hardware=ums9620_2h10 android=13 (sdk 33)',
  'soc=Unisoc T820', 'ro.soc.model= ro.board.platform=ums9620 ro.hardware.chipname=', 'screen=960x720 px, 240 dpi, font scale 1.0', 'ram=7.4 GB', 'controllers=retrogame_joypad (1:1)', ''
].join('\n');

test('diagnostics zip (read in memory): device report + live log + blackbox', () => {
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'rgf-triage-test-'));
  try {
    const zip = path.join(tmp, 'RGFSetup-diagnostics.zip');
    fs.writeFileSync(zip, makeZip([
      ['AutoSetup/device-report.txt', DEVICE_REPORT, true],
      ['AutoSetup/setup-log-live.txt', fs.readFileSync(path.join(SAMPLES, 'rotate-72b-live.txt'), 'utf8')],
      ['AutoSetup/blackbox/com.github.stenzek.duckstation.txt', fs.readFileSync(path.join(SAMPLES, 'blackbox', 'com.github.stenzek.duckstation.txt'), 'utf8')],
      ['AutoSetup/blackbox/com.armsx2.ok.txt', 'ARMSX2 setup: done\n'],
      ['AutoSetup/blackbox/com.github.stenzek.duckstation.png', 'not a picture']
    ]));
    const r = run(zip);
    eq(r.json.files.map(f => f.kind).sort(), ['blackbox', 'live'], 'kinds analysed');
    eq([r.json.device.name, r.json.device.android, r.json.device.screen, r.json.device.owned], ['Anbernic RG406H', '13', '960x720', false], 'device from the report');
    eq(r.json.device.nearest, 'Konkr Pocket Block', 'nearest for a 960x720 Unisoc T820');
    ok(r.json.device.unproven.some(u => /Unisoc T820: we own none/.test(u)), 'T820 flagged unproven');
    const bb = r.json.files.findIndex(f => f.kind === 'blackbox');
    has(r, ['row-below-fold'], bb);
    ok(/Passed scripts \(blackbox \.ok\): com\.armsx2/.test(r.text), '.ok files listed');
    const cli = spawnSync(process.execPath, [TRIAGE, zip], { encoding: 'utf8' });
    eq(cli.status, 0, 'cli exit code'); ok(/== AutoSetup\/setup-log-live\.txt \(live, /.test(cli.stdout), 'cli output names the log inside the zip');
  } finally { fs.rmSync(tmp, { recursive: true, force: true }); }
});

test('folder input: every log in the samples folder is read', () => {
  const r = run(SAMPLES);
  eq(r.json.files.filter(f => f.kind !== 'blackbox').length, 5, 'log files');
  ok(r.json.files.some(f => f.kind === 'blackbox'), 'blackbox file');
});

// ---------------------------------------------------------------- device lookup

const look = q => run(null, { device: q });
test('--device: a handheld we own', () => {
  const r = look('Retroid Pocket Flip2');
  eq([r.json.device.owned, r.json.device.nearest], [true, 'Retroid Pocket Flip 2'], 'Flip 2');
  ok(/Snapdragon 865 \/ Adreno 650/.test(r.text) && /Games on internal ROMs; BIOS on a second volume/.test(r.text), 'chip and storage printed');
  eq(look('Odin3 Portal').json.device.nearest, 'AYN Odin 3 Portal', 'Odin 3 Portal by Build.MODEL');
  eq(look('GT78-VN').json.device.nearest, 'Konkr Pocket Advance', 'Advance by Build.MODEL');
});
test('--device: handhelds we do not own go to the right stand-in', () => {
  const cases = [
    ['Anbernic RG Cube', 'Anbernic RG Rotate'],          // 720x720, Unisoc
    ['Anbernic RG-406H', 'Konkr Pocket Block'],          // 960x720 4:3
    ['AYANEO Pocket DS', 'AYN Thor'],                    // two screens, Android 13
    ['Anbernic RG-477M', 'Anbernic RG557'],              // Dimensity 8300, Android 14, Anbernic
    ['AYN Odin 2 Mini', 'AYN Odin 2 Portal'],            // AYN, Android 13, 8 Gen 2
    ['Retroid Pocket 5', 'Retroid Pocket Flip 2']        // Retroid, Android 13, SD 865
  ];
  for (const [q, want] of cases) eq(look(q).json.device.nearest, want, q);
});
test('--device: nothing of ours stands in for Android 10, PowerVR, 640x480', () => {
  const r = look('MagicX Mini Zero 28');
  ok(r.json.device.unproven.some(u => /Android 10/.test(u)) && r.json.device.unproven.some(u => /PowerVR/.test(u)) && r.json.device.unproven.some(u => /640x480/.test(u)), 'unproven: ' + r.json.device.unproven.join(' | '));
  ok(/use the PC emulator at the user's resolution/.test(r.text), 'PC emulator advice');
  ok(/Not in devices\.json: an unknown handheld/.test(look('Totally Unknown Thing 9000').text), 'unknown model says so');
});

test('--find searches signatures that have no log text', () => {
  ok(/\[gammaos-cant-pair\]/.test(T.findSignatures('gammaos pair')), 'gammaos');
  ok(/\[odin-icons\]/.test(T.findSignatures('icons odin')), 'odin icons');
  const cli = spawnSync(process.execPath, [TRIAGE], { encoding: 'utf8' });
  eq(cli.status, 2, 'no arguments = usage, exit 2');
});

console.log(`\n${passed} passed, ${failed} failed`);
process.exitCode = failed ? 1 : 0;
