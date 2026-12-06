# RGF Setup triage

Reads a user's setup log on the PC and says what is already known about it. Tools 3 and 4 of `REMOTE_TRIAGE_TOOLKIT.md`:
a log reader that flags known failures, with a handheld lookup built in.

Node.js only, no npm packages. Nothing here touches a handheld or the network.

## Use it

```
node tools/triage/triage.js <log file | diagnostics zip | folder>
node tools/triage/triage.js --device "Anbernic RG-406H"     # look a handheld up without a log
node tools/triage/triage.js --find "gammaos pair"           # search the signatures by words
```

| Input | What is read |
|---|---|
| A log file | An exported log (`RGFSetup-log-*.txt`), `setup-log.txt`, `setup-log-live.txt`, the app's own log, a blackbox `.txt`, or a logcat capture (only `GoldenCard` lines are used) |
| A zip | Read in memory. Every `.txt`, `.log` and `.json` inside; `device-report.txt` fills in the handheld, blackbox files are listed. A zip64 file falls back to Windows' `tar` and a temp folder |
| A folder | The same, for every text file up to five folders deep |

Options: `--verbose` (causes and fixes for the context lines, runner-up handhelds), `--raw` (keep storage ids; they print
as `XXXX-XXXX` by default), `--json`, `--device "<model>"` (adds a model for the lookup when the log names none).

## What the report says

1. **Handheld**: device and model, Android, RGF version, chip, screen and font, language, connection, pad, storages.
   Then the lookup: whether we own it, else the catalog match, the **nearest handheld of ours**, why it was chosen,
   its known traps and the `LESSONS_LEARNED.md` sections to read. `UNPROVEN here:` lines name what we have never tested
   (Android 10/11, 640x480, PowerVR, Unisoc T820, a language other than English...).
2. **Known failures**: each matched signature with its line numbers, cause, fix and where it is written up.
   `[last run]` = it happened in the newest run in the file. `build:` compares the log's RGF build with the build that
   fixed it: either "update first", or "fixed earlier but seen again: look closer".
3. **NEW: unmatched red lines**: every `ERROR` line, `failed:` row, "couldn't", "stopped" or "failure" line that no
   signature knows. These are the ones worth a human's time. A "reading rule" under one is general advice only.
4. **Context, not faults**: expected lines (missing BIOS, GitHub's hourly limit, skipped steps, low memory...).
5. **App versions**: every `<App>: version X` line, marked `proven`, `UNTESTED` or `no list`.

Line numbers are those of the file as given. The step summary, `on screen:` text and the by-hand list are never findings
on their own: they repeat other lines.

## Add a signature

One JSON edit in `signatures.json`. Copy an entry and change it:

```json
{
 "id": "cocoon-art-sync",
 "section": "2.4",
 "level": "fault",
 "title": "Cocoon did not say it synced the pictures",
 "match": "didn.t say it synced the pictures",
 "cause": "The artwork link's \"Synced!\" never showed.",
 "fix": "Re-Connect; \"already linked\" counts since 72w.",
 "lessons": "LESSONS 13 Cocoon FE; 14 rule 1",
 "evidence": "RELEASE_GATE",
 "fixedIn": "72w"
}
```

- `match` is a JavaScript regex, tested against each line **after** its time stamp and `ERROR` marker are removed.
  Write `.` for an apostrophe (`couldn.t`). In JSON every backslash is doubled: `\\(`, `\\d`, `\"`.
  Match the reason text, not the app name, unless the cause really is per app.
- `level`: `fault`, `info` (expected, or not a fault) or `user-report` (no log text; found with `--find`, `match` is `null`).
- `fixedIn` (optional): the build that fixed it, as `72c`, `74f` or `1.0.1`. 1.0.0 counts as test 72x.
- `generic: true` marks a reading rule: lines it matches still count as NEW.
- `check` instead of `match` names a built-in check: `unfinishedRun`, `scanNotRestored`, `noGamesFound`.
- Don't guess a cause. If the notes don't say why, write "Cause not written down" and what to check.

Then add the user's line (redacted) to a sample, assert it in `test/run.js`, and run the tests. When the wording of a log
line changes in the app, change its regex in the same commit: signatures match on English text until error codes exist.

## Add or change a handheld

`devices.json`:

- `owned`: the handhelds we have, with Android, screen, chip, storage layout, what each stands in for and its traps.
  `models` are the strings Android reports (`Build.MODEL`), compared without case, spaces or punctuation.
- `standIns`: section 3.1 of the toolkit as data. Each rule gives its first-listed handheld `weight` points.
  The trait names are computed in `describe()` in `triage.js`.
- `chips`: `DeviceInfo.CHIPS`, same order, first match wins.
- `known`: catalog rows for handhelds we don't own. Everything about them is unproven.

**No serials, addresses, card ids, account names or email addresses in either JSON file or in a sample.** The repo may
be exported publicly. `test/run.js` fails if one gets in.

## Tests

```
node tools/triage/test/run.js
```

`test/samples/` holds real logs from our own handhelds, redacted: card ids replaced, `on screen:` text and game file
names removed. The zip test builds its zip (and a made-up `device-report.txt` in the app's format) at run time.

## Limits

- It reads text. It can't tell stock from GammaOS or a custom ROM (the export doesn't carry the ROM yet), and it
  doesn't know which overlay took focus unless the log names it.
- In an export that holds old runs, the build of a line is taken from the nearest `RGF Setup <version>` start line
  above it. Lines before the first one are only compared with the header's build when they are in the last run.
- The nearest-handheld pick is a score, not a proof. Read the "also:" lines.
