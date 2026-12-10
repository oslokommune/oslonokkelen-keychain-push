package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.report

/**
 * The report's stylesheet. Kept in code, not as a resource, so the report is one file whichever way the CLI is built.
 *
 * Colour says one thing each: green is access running and people who have joined, amber is waiting, blue is what is
 * ahead and how busy a day was, red is a problem, and grey is over. Nothing is said by colour alone, there is always
 * a label next to it.
 *
 * The palette is Oslo kommune's: navy text and header band, light blue on navy, and the city's green, yellow and red
 * for the states.
 */
internal const val REPORT_STYLE = """
:root {
  color-scheme: light;
  --hero: #2a2859;
  --hero-text: #ffffff;
  --hero-muted: #b3f5ff;
  --bg: #f5f5f9;
  --surface: #ffffff;
  --text: #2a2859;
  --muted: #5f5e83;
  --border: #e3e2ee;
  --line: #c9c8de;
  --head: #eef0fb;
  --shadow: 0 1px 2px rgba(42, 40, 89, .06), 0 6px 16px rgba(42, 40, 89, .05);
  --accent: #1f42aa;
  --accent-soft: #e5ecff;
  --good: #0b9e75;
  --good-soft: #d8fbef;
  --warn: #f5a524;
  --warn-soft: #fdf0d6;
  --crit: #e04f3f;
  --crit-soft: #ffe4e0;
  --crit-text: #b3261e;
  --neutral: #9a99b5;
  --neutral-soft: #ececf3;
  --level-1: #d9f9ff;
  --level-2: #8fe9fb;
  --level-3: #1f42aa;
  --level-4: #2a2859;
  --level-4-text: #ffffff;
}
@media (prefers-color-scheme: dark) {
  :root {
    color-scheme: dark;
    --hero: #22214d;
    --bg: #12112b;
    --surface: #1b1a3a;
    --text: #ecebff;
    --muted: #a5a4c8;
    --border: #2c2b52;
    --line: #3d3c6a;
    --head: #222148;
    --shadow: 0 6px 16px rgba(0, 0, 0, .25);
    --accent: #8fb1ff;
    --accent-soft: #232a5e;
    --good: #2fd9a0;
    --good-soft: #10392f;
    --warn: #f9c66b;
    --warn-soft: #3a2f14;
    --crit: #ff8274;
    --crit-soft: #3f1f24;
    --crit-text: #ffaaa0;
    --neutral: #6f6e96;
    --neutral-soft: #27264b;
    --level-1: #1e2a66;
    --level-2: #2f4fbf;
    --level-3: #57c7f0;
    --level-4: #b3f5ff;
    --level-4-text: #12112b;
  }
}
[hidden] { display: none !important; }
* { box-sizing: border-box; }
body { margin: 0; background: var(--bg); color: var(--text); font: 14.5px/1.5 system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; }
.page-header, main, .page-footer { max-width: 1200px; margin: 0 auto; padding-inline: 16px; }
/* A navy band across the page, with a key in the corner. The box shadow and clip path take its colour to the edges. */
.page-header { --key: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cpath fill-rule='evenodd' d='M7 14a5 5 0 1 1 4.9-6H22v3h-2v3h-3v-3h-5.4A5 5 0 0 1 7 14zM5.5 7.2a1.8 1.8 0 1 0 0 3.6 1.8 1.8 0 1 0 0-3.6z'/%3E%3C/svg%3E"); position: relative; padding-block: 44px 84px; color: var(--hero-text); background: var(--hero); box-shadow: 0 0 0 100vmax var(--hero); clip-path: inset(0 -100vmax); }
.page-header::after { content: ""; position: absolute; right: 24px; top: 22px; width: 150px; height: 150px; background: var(--hero-muted); opacity: .14; -webkit-mask: var(--key) center / contain no-repeat; mask: var(--key) center / contain no-repeat; transform: rotate(-30deg); }
/* Only the overview has a strip to tuck under the band */
body:has(#overview[hidden]) .page-header { padding-bottom: 40px; }
.eyebrow { margin: 0; color: var(--hero-muted); text-transform: uppercase; letter-spacing: .14em; font-size: 12px; font-weight: 600; }
h1 { margin: 6px 0 0; font-size: 42px; font-weight: 800; letter-spacing: -.02em; }
h2 { margin: 44px 0 12px; font-size: 22px; font-weight: 800; letter-spacing: -.01em; }
h3 { margin: 32px 0 12px; font-size: 16px; font-weight: 750; }
h4 { margin: 0 0 8px; font-size: 14px; }
p { margin: 0 0 8px; }
.count { color: var(--muted); font-weight: normal; }
h2 > .count, h3 > .count { display: inline-block; min-width: 1.7em; margin-left: 4px; padding: 0 8px; border-radius: 999px; background: var(--accent-soft); color: var(--accent); font-size: 13px; font-weight: 700; text-align: center; vertical-align: 3px; }
/* One strip of cells with hairlines between them: the gaps let the border colour through */
.meta { position: relative; display: flex; flex-wrap: wrap; gap: 1px; margin: -48px 0 0; overflow: hidden; background: var(--border); border: 1px solid var(--border); border-radius: 14px; box-shadow: 0 10px 30px rgba(42, 40, 89, .14); }
.meta > div { flex: 1 1 auto; padding: 10px 16px 11px; background: var(--surface); }
.meta dt { margin-bottom: 2px; color: var(--muted); font-size: 11px; font-weight: 600; text-transform: uppercase; letter-spacing: .06em; }
.meta dd { margin: 0; font-size: 15px; font-weight: 550; }
.meta code { font-size: 14px; font-weight: 600; }
.meta .unit { color: var(--muted); font-size: 13px; font-weight: normal; }
.meta .limit { margin-right: 12px; white-space: nowrap; }
.meta .limit:last-child { margin-right: 0; }
main { padding-block: 0 48px; }
a { color: var(--accent); text-decoration: none; }
a:hover { text-decoration: underline; }
code { font: 13px ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; }
.muted { color: var(--muted); }
.empty { color: var(--muted); font-style: italic; }
.note { color: var(--muted); font-size: 12px; margin: 8px 0 0; }
.note.above { margin: -4px 0 10px; }
.nowrap { white-space: nowrap; }
.sub { display: block; font-size: 12px; color: var(--muted); }
.card, .stat { background: var(--surface); border: 1px solid var(--border); border-radius: 14px; box-shadow: var(--shadow); }

/* What a colour stands for, shared by the bars, their keys and the pills. Grey unless one of these says otherwise. */
.pill, .seg-ended { --c: var(--neutral); --soft: var(--neutral-soft); }
.seg-active, .seg-joined, .access-active, .status-joined { --c: var(--good); --soft: var(--good-soft); }
.seg-upcoming, .access-upcoming, .status-guest { --c: var(--accent); --soft: var(--accent-soft); }
.seg-waiting, .status-invited { --c: var(--warn); --soft: var(--warn-soft); }

.pill { display: inline-flex; align-items: center; gap: 6px; padding: 2px 10px 2px 8px; border-radius: 999px; font-size: 12px; font-weight: 700; white-space: nowrap; vertical-align: middle; background: var(--soft); color: var(--text); }
.pill::before { content: ""; flex: none; width: 7px; height: 7px; border-radius: 50%; background: var(--c); }
.key { display: inline-flex; align-items: center; gap: 6px; margin-right: 12px; white-space: nowrap; }
.key::before { content: ""; flex: none; width: 8px; height: 8px; border-radius: 2px; background: var(--c); }
.bar { display: flex; gap: 2px; height: 8px; margin: 8px 0; border-radius: 4px; overflow: hidden; background: var(--neutral-soft); }
.bar i { min-width: 3px; background: var(--c); }
.chip { display: inline-block; padding: 1px 8px; margin: 2px 0; border-radius: 999px; background: var(--accent-soft); font-weight: 600; }
.tag { padding: 1px 6px; border-radius: 5px; background: var(--accent-soft); color: var(--accent); font-size: 12px; font-weight: 600; white-space: nowrap; }
.opens-nothing { color: var(--crit-text); font-weight: 600; }

.stats { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 16px; margin-top: 20px; }
/* Each number has a colour along its top edge, the colour of what its bar or text is about */
.stat { --stat: var(--accent); position: relative; overflow: hidden; padding: 16px 20px 18px; display: flex; flex-direction: column; }
.stat::before { content: ""; position: absolute; inset: 0 0 auto; height: 4px; background: var(--stat); }
.stat:nth-child(2) { --stat: var(--good); }
.stat:nth-child(3) { --stat: var(--level-2); }
.stat:nth-child(4) { --stat: var(--warn); }
.stat-label { font-size: 12px; font-weight: 700; text-transform: uppercase; letter-spacing: .08em; color: var(--muted); }
.stat-value { font-size: 40px; font-weight: 800; letter-spacing: -.02em; line-height: 1.15; }
.stat-detail { font-size: 12px; color: var(--muted); }
.stat .bar { margin: 6px 0 8px; }

.findings { list-style: none; margin: 0; padding: 0; display: grid; gap: 8px; }
.finding { --c: var(--accent); display: flex; gap: 12px; padding: 11px 14px; background: color-mix(in srgb, var(--c) 6%, var(--surface)); border: 1px solid color-mix(in srgb, var(--c) 22%, var(--border)); border-left: 5px solid var(--c); border-radius: 14px; box-shadow: var(--shadow); }
.finding.is-problem, .flag.is-problem { --c: var(--crit); }
.finding.is-warning, .flag.is-warning { --c: var(--warn); }
.finding p { margin: 0; }
.finding-detail { color: var(--muted); }
.severity, .flag { flex: none; display: inline-flex; align-items: center; justify-content: center; border-radius: 50%; background: var(--c); color: #fff; font-weight: 700; }
.severity { width: 20px; height: 20px; margin-top: 1px; font-size: 13px; }
.flag { --c: var(--accent); width: 16px; height: 16px; font-size: 11px; vertical-align: 1px; cursor: help; }
.is-warning > .severity, .flag.is-warning { color: #191c21; }
.all-good { margin: 0; padding: 11px 14px; background: var(--good-soft); border: 1px solid transparent; border-left: 5px solid var(--good); border-radius: 14px; box-shadow: var(--shadow); }
.list-view > .findings { margin-top: 20px; }

.toolbar { display: flex; flex-wrap: wrap; align-items: center; gap: 8px 12px; margin-bottom: 10px; }
input[type=search] { min-width: 0; padding: 9px 12px; font: inherit; color: var(--text); background: var(--surface); border: 1px solid var(--border); border-radius: 10px; }
input[type=search]:focus-visible, button:focus-visible, a:focus-visible { outline: 2px solid var(--accent); outline-offset: 1px; }
#list-filter { flex: 1 1 320px; max-width: 440px; }
.filters { display: flex; flex-wrap: wrap; gap: 6px; }
.filter, .toggle-codes, .clear-filter { font: inherit; font-size: 13px; font-weight: 600; padding: 5px 13px; border-radius: 999px; border: 1px solid var(--border); background: var(--surface); color: var(--text); cursor: pointer; }
.filter:hover, .toggle-codes:hover, .clear-filter:hover { border-color: var(--muted); }
.filter[aria-pressed=true], .toggle-codes[aria-pressed=true] { background: var(--hero); border-color: var(--hero); color: var(--hero-text); }
.filter[aria-pressed=true] .count { color: inherit; opacity: .7; }
.link { padding: 0; font: inherit; color: var(--accent); background: none; border: 0; cursor: pointer; }
.link:hover { text-decoration: underline; }

.table-wrap { overflow-x: auto; background: var(--surface); border: 1px solid var(--border); border-radius: 14px; box-shadow: var(--shadow); }
table { width: 100%; min-width: 640px; border-collapse: collapse; }
table.lists { min-width: 860px; }
th, td { text-align: left; padding: 11px 16px; border-bottom: 1px solid var(--border); vertical-align: top; }
th { font-size: 11px; color: var(--text); font-weight: 700; text-transform: uppercase; letter-spacing: .07em; background: var(--head); white-space: nowrap; }
tbody tr:last-child td { border-bottom: none; }
th.num, td.num { text-align: right; white-space: nowrap; font-variant-numeric: tabular-nums; }
table.lists tbody tr { cursor: pointer; }
table.lists tbody tr:hover { background: var(--accent-soft); }
.list-name { display: flex; flex-direction: column; }
.list-name a { font-size: 15px; font-weight: 600; }
.pill + .sub { margin-top: 3px; }
.members-cell .bar { width: 96px; height: 4px; margin: 5px 0 2px; }
.last-event .sub { max-width: 280px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.assets { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 12px; }
.asset { display: flex; flex-direction: column; padding: 18px 20px; }
.asset h3 { margin: 0 0 10px; }
.asset h3 code { padding: 2px 8px; border-radius: 6px; background: var(--hero); color: var(--hero-text); font-size: 14px; font-weight: 700; }
.operations { list-style: none; margin: 0; padding: 0; display: grid; gap: 8px; }
.operations li { display: flex; gap: 10px; align-items: center; }
.thumb { flex: none; width: 56px; height: 56px; border-radius: 10px; overflow: hidden; background: var(--bg); border: 1px solid var(--border); display: flex; align-items: center; justify-content: center; }
.thumb img { width: 100%; height: 100%; object-fit: cover; }
.thumb.none::before { content: ""; width: 22px; height: 22px; background: var(--line); -webkit-mask: var(--door) center / contain no-repeat; mask: var(--door) center / contain no-repeat; }
.thumb { --door: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cpath fill-rule='evenodd' d='M7 2h10a1 1 0 0 1 1 1v19H6V3a1 1 0 0 1 1-1zm7.5 9.5a1.25 1.25 0 1 0 0 2.5 1.25 1.25 0 0 0 0-2.5z'/%3E%3C/svg%3E"); }
.operation-name { display: flex; flex-direction: column; min-width: 0; }
.operation-name .muted { font-size: 12px; }
.asset-use { margin-top: auto; padding-top: 12px; font-size: 12px; }
.asset-use p { margin: 0 0 4px; }
.used-by { color: var(--muted); }

.back { display: inline-block; margin-top: 24px; font-weight: 600; }
.list-header .muted { margin: 4px 0 0; }
.list-title { margin: 12px 0 0; font-size: 32px; letter-spacing: -.02em; display: flex; flex-wrap: wrap; align-items: center; gap: 10px; }
.description { margin-top: 12px; white-space: pre-wrap; max-width: 70ch; }
.links { margin-top: 8px; }
.summary { display: grid; grid-template-columns: repeat(auto-fit, minmax(270px, 1fr)); gap: 12px; margin-top: 20px; }
.summary .card { padding: 18px 20px; }
.summary h3 { margin: 0; font-size: 12px; font-weight: 800; color: var(--accent); text-transform: uppercase; letter-spacing: .06em; }
.lead { margin: 2px 0 10px; font-size: 22px; font-weight: 800; letter-spacing: -.01em; }
.facts { margin: 10px 0 0; padding-left: 18px; color: var(--muted); }
.life { list-style: none; margin: 0; padding: 0; }
.life li { position: relative; display: flex; flex-wrap: wrap; justify-content: space-between; gap: 0 12px; padding: 4px 0 4px 20px; color: var(--muted); }
.life li.done { color: var(--text); }
.life li::before { content: ""; position: absolute; left: 0; top: 9px; width: 10px; height: 10px; border-radius: 50%; border: 2px solid var(--line); background: var(--surface); }
.life li.done::before { border-color: var(--accent); background: var(--accent); }
.life li::after { content: ""; position: absolute; left: 4px; top: 21px; bottom: -7px; width: 2px; background: var(--line); }
.life li:last-child::after { display: none; }
.life-time { white-space: nowrap; }

.section-head { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 0 12px; }
.head-actions { display: inline-flex; flex-wrap: wrap; align-items: baseline; gap: 6px 14px; }
.keystudio { white-space: nowrap; }
.keystudio::after { content: " ↗"; font-size: .85em; }
.section-head .keystudio { font-size: 13px; }
.keystudio.button { margin-left: auto; padding: 4px 12px; font-size: 13px; font-weight: normal; border: 1px solid var(--border); border-radius: 999px; background: var(--surface); }
.keystudio.button:hover { border-color: var(--accent); text-decoration: none; }
.code { letter-spacing: .06em; }
.copy-code { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cpath fill-rule='evenodd' d='M9 2h10a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2zm0 2v12h10V4H9z'/%3E%3Cpath d='M3 8a2 2 0 0 1 2-2v14h12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8z'/%3E%3C/svg%3E"); display: inline-flex; align-items: center; justify-content: center; width: 22px; height: 22px; margin: -2px 0 -2px 6px; padding: 0; vertical-align: middle; border: 0; border-radius: 5px; background: none; color: var(--muted); cursor: pointer; }
.copy-code::before { content: ""; width: 14px; height: 14px; background: currentColor; -webkit-mask: var(--icon) center / contain no-repeat; mask: var(--icon) center / contain no-repeat; }
.copy-code:hover { background: var(--neutral-soft); color: var(--text); }
.copy-code.copied { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cpath d='M9 16.2 4.8 12l-1.4 1.4L9 19 21 7l-1.4-1.4z'/%3E%3C/svg%3E"); color: var(--good); }
.guest-row td { padding-block: 6px; background: var(--bg); }
.window-assets { list-style: none; margin: 0; padding: 0; display: grid; gap: 5px; }
.window-ended td { color: var(--muted); }

.legend { display: flex; flex-wrap: wrap; gap: 6px 20px; margin: -4px 0 12px; font-size: 12px; color: var(--muted); }
.legend span { display: inline-flex; align-items: center; gap: 6px; }
.swatch { display: inline-block; width: 14px; height: 14px; border-radius: 50%; }
.swatch.heat { background: linear-gradient(135deg, var(--level-1) 50%, var(--level-3) 50%); }
.swatch.access-bar { width: 20px; height: 5px; border-radius: 3px; background: var(--good); }
.swatch.today { box-shadow: inset 0 0 0 2px var(--text); }
.calendar { display: flex; flex-wrap: wrap; gap: 14px; }
.month { padding: 12px 12px 8px; }
.month h4 { font-weight: 800; }
.grid { display: grid; grid-template-columns: repeat(7, 36px); row-gap: 2px; }
.weekday { font-size: 11px; color: var(--muted); text-align: center; padding-bottom: 4px; }
.day { position: relative; height: 38px; display: flex; align-items: flex-start; justify-content: center; padding: 3px 0 0; font: inherit; font-size: 12px; color: var(--muted); border: 0; background: none; }
.day.blank { visibility: hidden; }
.day-number { width: 28px; height: 28px; border-radius: 50%; display: flex; align-items: center; justify-content: center; font-variant-numeric: tabular-nums; }
button.day { cursor: pointer; color: var(--text); }
button.day:hover .day-number { box-shadow: inset 0 0 0 1px var(--muted); }
.day.level-1 .day-number { background: var(--level-1); }
.day.level-2 .day-number { background: var(--level-2); }
.day.level-3 .day-number { background: var(--level-3); color: #fff; }
.day.level-4 .day-number { background: var(--level-4); color: var(--level-4-text); font-weight: 600; }
.day.today .day-number { box-shadow: inset 0 0 0 2px var(--text); }
.day.access::after { content: ""; position: absolute; left: 0; right: 0; bottom: 2px; height: 5px; background: var(--good); }
.day.access-start::after { left: 6px; border-top-left-radius: 3px; border-bottom-left-radius: 3px; }
.day.access-end::after { right: 6px; border-top-right-radius: 3px; border-bottom-right-radius: 3px; }
.day.selected .day-number { outline: 2px solid var(--accent); outline-offset: 1px; }

.events-card { padding: 0 16px 8px; }
.filter-bar { position: sticky; top: 0; z-index: 1; display: flex; flex-wrap: wrap; align-items: center; gap: 8px 12px; margin: 0 -16px 12px; padding: 10px 16px; background: var(--surface); border-bottom: 1px solid var(--border); border-radius: 14px 14px 0 0; }
.events-card input[type=search] { background: var(--bg); }
.events-card .no-events { margin: 12px 0; }
.event-filter { flex: 0 1 280px; }
.filter-label { color: var(--muted); }
.timeline { --tl-date: 210px; list-style: none; margin: 0; padding: 0; }
.tl-day { display: grid; grid-template-columns: var(--tl-date) 1fr; }
.tl-date { margin: 0; padding: 6px 20px 10px 0; font-size: 13px; text-align: right; }
.tl-date .count { display: block; font-size: 12px; }
.tl-events { list-style: none; margin: 0; padding: 2px 0 10px 22px; border-left: 2px solid var(--line); }
.tl-day:first-child .tl-events { padding-top: 6px; }
.tl-events li { position: relative; display: flex; gap: 14px; padding: 5px 0; }
.tl-events .ev-icon { position: absolute; left: -34px; top: 4px; }
.tl-events .ev-other, .tl-events .ev-unknown { left: -29px; top: 10px; background: var(--surface); }
.tl-events time { flex: none; color: var(--muted); font: 12px/1.75 ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; }
.tl-title { min-width: 0; overflow-wrap: anywhere; }
.tl-member { margin-left: 6px; color: var(--muted); font-size: 12px; white-space: nowrap; }
/* An icon per type of event. A member is a filled person and a guest an outlined one; a plus is being invited, a tick is joining and a dash is losing access. An envelope is an invitation: a tick in it is an SMS that arrived, an exclamation mark one that didn't and a cross one that was cancelled. */
.ev-icon { --c: var(--muted); --soft: var(--surface); flex: none; display: inline-flex; align-items: center; justify-content: center; box-sizing: border-box; width: 22px; height: 22px; border-radius: 50%; border: 1.5px solid var(--c); background: var(--soft); color: var(--c); }
.ev-icon::before { content: ""; width: 13px; height: 13px; background: currentColor; -webkit-mask: var(--icon) center / contain no-repeat; mask: var(--icon) center / contain no-repeat; }
/* What people did in the app stands out from what a push did, and an SMS that didn't arrive from both */
.ev-member-joined, .ev-guest-joined { --c: var(--good); --soft: var(--good-soft); }
.ev-member-invited, .ev-guest-invited, .ev-member-invitation-delivered { --c: var(--accent); --soft: var(--accent-soft); }
.ev-member-invitation-failed { --c: var(--crit); --soft: var(--crit-soft); }
.ev-other, .ev-unknown { width: 12px; height: 12px; border: 2px solid var(--neutral); }
.ev-other::before, .ev-unknown::before { content: none; }
.ev-list-created { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cg fill='none' stroke='black' stroke-width='2.3' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpath d='M12 5v14M5 12h14' stroke-width='2.8'/%3E%3C/g%3E%3C/svg%3E"); }
.ev-rules-changed { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cg fill='none' stroke='black' stroke-width='2.3' stroke-linecap='round' stroke-linejoin='round'%3E%3Ccircle cx='12' cy='12' r='8.5'/%3E%3Cpath d='M12 7.5V12l3 2'/%3E%3C/g%3E%3C/svg%3E"); }
.ev-member-invited { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cg fill='none' stroke='black' stroke-width='2.3' stroke-linecap='round' stroke-linejoin='round'%3E%3Crect x='3' y='5.5' width='18' height='13' rx='2'/%3E%3Cpath d='M3.6 7.6l8.4 6 8.4-6'/%3E%3C/g%3E%3C/svg%3E"); }
.ev-member-invitation-delivered { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cg fill='none' stroke='black' stroke-width='2.3' stroke-linecap='round' stroke-linejoin='round'%3E%3Crect x='3' y='5.5' width='18' height='13' rx='2'/%3E%3Cpath d='M8 12.3l2.8 2.8 5.2-5.6'/%3E%3C/g%3E%3C/svg%3E"); }
.ev-member-invitation-failed { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cg fill='none' stroke='black' stroke-width='2.3' stroke-linecap='round' stroke-linejoin='round'%3E%3Crect x='3' y='5.5' width='18' height='13' rx='2'/%3E%3Cpath d='M12 8.6v3.6'/%3E%3Ccircle cx='12' cy='15.4' r='1.4' fill='black' stroke='none'/%3E%3C/g%3E%3C/svg%3E"); }
.ev-member-joined { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cg fill='none' stroke='black' stroke-width='2.3' stroke-linecap='round' stroke-linejoin='round'%3E%3Ccircle cx='9' cy='7.5' r='3.9' fill='black' stroke='none'/%3E%3Cpath d='M2 20.5c0-4 3-6.5 7-6.5s7 2.5 7 6.5z' fill='black' stroke='none'/%3E%3Cpath d='M15.6 9l2.3 2.4 4.2-4.9'/%3E%3C/g%3E%3C/svg%3E"); }
.ev-member-removed { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cg fill='none' stroke='black' stroke-width='2.3' stroke-linecap='round' stroke-linejoin='round'%3E%3Ccircle cx='9' cy='7.5' r='3.9' fill='black' stroke='none'/%3E%3Cpath d='M2 20.5c0-4 3-6.5 7-6.5s7 2.5 7 6.5z' fill='black' stroke='none'/%3E%3Cpath d='M16.2 8.5h6.2'/%3E%3C/g%3E%3C/svg%3E"); }
.ev-member-can-invite-guests-changed { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cg fill='none' stroke='black' stroke-width='2.3' stroke-linecap='round' stroke-linejoin='round'%3E%3Ccircle cx='17.5' cy='5.5' r='2.7' fill='black' stroke='none'/%3E%3Ccircle cx='6.5' cy='12' r='2.7' fill='black' stroke='none'/%3E%3Ccircle cx='17.5' cy='18.5' r='2.7' fill='black' stroke='none'/%3E%3Cpath d='M8.8 10.7l6.4-3.8M8.8 13.3l6.4 3.8'/%3E%3C/g%3E%3C/svg%3E"); }
.ev-guest-invited { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cg fill='none' stroke='black' stroke-width='2.3' stroke-linecap='round' stroke-linejoin='round'%3E%3Ccircle cx='9' cy='7.5' r='3.1'/%3E%3Cpath d='M2.6 20c0-3.5 2.7-5.7 6.4-5.7s6.4 2.2 6.4 5.7z'/%3E%3Cpath d='M19.3 5.4v6.2M16.2 8.5h6.2'/%3E%3C/g%3E%3C/svg%3E"); }
.ev-guest-joined { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cg fill='none' stroke='black' stroke-width='2.3' stroke-linecap='round' stroke-linejoin='round'%3E%3Ccircle cx='9' cy='7.5' r='3.1'/%3E%3Cpath d='M2.6 20c0-3.5 2.7-5.7 6.4-5.7s6.4 2.2 6.4 5.7z'/%3E%3Cpath d='M15.6 9l2.3 2.4 4.2-4.9'/%3E%3C/g%3E%3C/svg%3E"); }
.ev-guest-removed { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cg fill='none' stroke='black' stroke-width='2.3' stroke-linecap='round' stroke-linejoin='round'%3E%3Ccircle cx='9' cy='7.5' r='3.1'/%3E%3Cpath d='M2.6 20c0-3.5 2.7-5.7 6.4-5.7s6.4 2.2 6.4 5.7z'/%3E%3Cpath d='M16.2 8.5h6.2'/%3E%3C/g%3E%3C/svg%3E"); }
.ev-guest-invitation-cancelled { --icon: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cg fill='none' stroke='black' stroke-width='2.3' stroke-linecap='round' stroke-linejoin='round'%3E%3Crect x='3' y='5.5' width='18' height='13' rx='2'/%3E%3Cpath d='M9.2 9.2l5.6 5.6M14.8 9.2l-5.6 5.6'/%3E%3C/g%3E%3C/svg%3E"); }
.sub .ev-icon { width: 16px; height: 16px; margin-right: 5px; border-width: 1px; vertical-align: -3px; }
.sub .ev-icon::before { width: 10px; height: 10px; }
.type-filter { flex: 1 1 100%; display: flex; flex-wrap: wrap; gap: 6px; }
.type-chip { display: inline-flex; align-items: center; gap: 6px; padding: 2px 11px 2px 3px; }
.type-chip .ev-other, .type-chip .ev-unknown { margin: 5px; }
.tl-gap { margin: 0 0 0 var(--tl-date); padding: 6px 0 10px 22px; border-left: 2px dashed var(--line); color: var(--muted); font-size: 12px; font-style: italic; }

.page-footer { margin-top: 24px; padding-block: 28px 48px; background: var(--hero); color: color-mix(in srgb, var(--hero-text) 70%, transparent); box-shadow: 0 0 0 100vmax var(--hero); clip-path: inset(0 -100vmax); font-size: 12px; }
.page-footer p { max-width: 90ch; margin: 0 0 6px; }
.page-footer strong { color: var(--hero-muted); }

@media (max-width: 600px) {
  .grid { grid-template-columns: repeat(7, 1fr); }
  .month { flex: 1 1 100%; }
  .timeline { --tl-date: 0px; }
  .tl-day { grid-template-columns: 1fr; }
  .tl-date { text-align: left; padding: 8px 0 4px; }
  .tl-date .count { display: inline; }
}
"""

/**
 * The report's script: which view is shown, the filter of the lists, the filter of a list's events by day, type and
 * text, and showing and copying the members' codes. Nothing in it reads the address apart from which list to show.
 */
internal const val REPORT_SCRIPT = """
(function () {
  var overview = document.getElementById('overview');
  var views = document.querySelectorAll('.list-view');
  var listFilter = document.getElementById('list-filter');
  var stateFilter = 'all';
  var overviewScroll = 0;

  function each(root, selector, action) {
    Array.prototype.forEach.call(root.querySelectorAll(selector), action);
  }

  function route() {
    var prefix = '#/lists/';
    var listId = null;
    if (location.hash.indexOf(prefix) === 0) {
      try { listId = decodeURIComponent(location.hash.slice(prefix.length)); } catch (malformed) { listId = null; }
    }
    var found = false;
    views.forEach(function (view) {
      var show = view.getAttribute('data-list') === listId;
      view.hidden = !show;
      if (show) { found = true; }
    });
    if (found && !overview.hidden) { overviewScroll = window.scrollY; }
    overview.hidden = found;
    window.scrollTo(0, found ? 0 : overviewScroll);
  }

  function applyListFilter() {
    var query = listFilter ? listFilter.value.trim().toLowerCase() : '';
    // A phone number matches however it is spaced
    var digits = query.replace(/[^0-9]/g, '');
    var isNumber = digits.length > 2 && !/[^0-9+ ]/.test(query);
    var shown = 0;
    each(document, 'table.lists tbody tr', function (row) {
      var text = row.getAttribute('data-search');
      var rightState = stateFilter === 'all' ||
        (stateFilter === 'attention' ? row.getAttribute('data-attention') === '1' : row.getAttribute('data-state') === stateFilter);
      var rightText = !query || text.indexOf(query) !== -1 || (isNumber && text.indexOf(digits) !== -1);
      row.hidden = !(rightState && rightText);
      if (!row.hidden) { shown++; }
    });
    var table = document.querySelector('#lists .table-wrap');
    var noMatch = document.querySelector('.no-match');
    if (table) { table.hidden = shown === 0; }
    if (noMatch) { noMatch.hidden = shown > 0; }
  }

  function showLists(state, query) {
    stateFilter = state;
    each(document, '[data-state-filter]', function (button) {
      button.setAttribute('aria-pressed', button.getAttribute('data-state-filter') === state);
    });
    if (listFilter && query !== null) { listFilter.value = query; }
    applyListFilter();
  }

  // An event mentions a text when its title has it or it happened to the member with that phone number, which is
  // how a member's events include what happened to their guests. Phone numbers are found however they are spaced.
  function mentions(item, text) {
    var hay = (item.textContent + ' ' + (item.getAttribute('data-member') || '')).toLowerCase();
    var needle = text.toLowerCase();
    var squashed = needle.replace(/\s+/g, '');
    return hay.indexOf(needle) !== -1 || (squashed.length > 0 && hay.replace(/\s+/g, '').indexOf(squashed) !== -1);
  }

  function clearTypes(view) {
    each(view, '[data-type-filter]', function (chip) { chip.setAttribute('aria-pressed', 'false'); });
  }

  function applyEventFilter(view) {
    var input = view.querySelector('.event-filter');
    if (!input) { return; }
    var text = input.value.trim();
    var day = view.querySelector('.day.selected');
    var date = day ? day.getAttribute('data-date') : null;
    var types = [];
    var typeLabels = [];
    each(view, '[data-type-filter][aria-pressed="true"]', function (chip) {
      types.push(chip.getAttribute('data-type-filter'));
      typeLabels.push(chip.getAttribute('data-label'));
    });
    var shown = 0;
    each(view, '.tl-day', function (group) {
      var rightDay = !date || group.getAttribute('data-date') === date;
      var shownInGroup = 0;
      each(group, '.tl-events > li', function (item) {
        var rightType = !types.length || types.indexOf(item.getAttribute('data-type')) !== -1;
        var show = rightDay && rightType && (!text || mentions(item, text));
        item.hidden = !show;
        if (show) { shownInGroup++; }
      });
      group.hidden = shownInGroup === 0;
      shown += shownInGroup;
    });
    var filtered = !!(date || text || types.length);
    // Neither the gaps nor a day's number of events say anything true about a part of the events
    each(view, '.tl-gap, .tl-date .count', function (whole) { whole.hidden = filtered; });

    var label = view.querySelector('.filter-label');
    var parts = [];
    if (day) { parts.push(day.getAttribute('data-summary')); }
    if (types.length) { parts.push((text ? '' : shown + (shown === 1 ? ' event: ' : ' events: ')) + typeLabels.join(', ')); }
    if (text) { parts.push(shown + (shown === 1 ? ' event mentions “' : ' events mention “') + text + '”'); }
    label.textContent = parts.length ? parts.join(' · ') : label.getAttribute('data-all');
    view.querySelector('.clear-filter').hidden = !filtered;
    view.querySelector('.no-events').hidden = shown > 0;
  }

  function selectDay(view, day) {
    each(view, '.day.selected', function (selected) { selected.classList.remove('selected'); });
    if (day) { day.classList.add('selected'); }
    applyEventFilter(view);
  }

  // The clipboard isn't always there for a file opened from disk, so there is an older way to fall back on
  function copyText(text, copied) {
    function selectAndCopy() {
      var area = document.createElement('textarea');
      area.value = text;
      area.style.position = 'fixed';
      area.style.opacity = '0';
      document.body.appendChild(area);
      area.select();
      try { if (document.execCommand('copy')) { copied(); } } catch (refused) { }
      document.body.removeChild(area);
    }
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(copied, selectAndCopy);
    } else {
      selectAndCopy();
    }
  }

  function noImage(image) {
    var thumb = image.parentNode;
    if (!thumb || !thumb.classList.contains('thumb')) { return; }
    var none = document.createElement('span');
    none.className = 'thumb none';
    none.setAttribute('aria-hidden', 'true');
    thumb.parentNode.replaceChild(none, thumb);
  }

  document.addEventListener('click', function (event) {
    var target = event.target;
    var view = target.closest('.list-view');

    var day = target.closest('.day[data-date]');
    if (day) {
      selectDay(view, day.classList.contains('selected') ? null : day);
      return;
    }
    if (target.closest('.clear-filter')) {
      view.querySelector('.event-filter').value = '';
      clearTypes(view);
      selectDay(view, null);
      return;
    }
    var typeChip = target.closest('[data-type-filter]');
    if (typeChip) {
      typeChip.setAttribute('aria-pressed', typeChip.getAttribute('aria-pressed') !== 'true');
      applyEventFilter(view);
      return;
    }
    var eventsFor = target.closest('[data-events-for]');
    if (eventsFor) {
      var input = view.querySelector('.event-filter');
      if (input) {
        input.value = eventsFor.getAttribute('data-events-for');
        clearTypes(view);
        selectDay(view, null);
      }
      view.querySelector('.events').scrollIntoView({ behavior: 'smooth' });
      return;
    }
    var codes = target.closest('.toggle-codes');
    if (codes) {
      var show = codes.getAttribute('aria-pressed') !== 'true';
      codes.setAttribute('aria-pressed', show);
      codes.textContent = show ? 'Hide codes' : 'Show codes';
      each(view, '.code', function (code) {
        if (!code.hasAttribute('data-mask')) { code.setAttribute('data-mask', code.textContent); }
        code.textContent = code.getAttribute(show ? 'data-code' : 'data-mask');
      });
      each(view, '.copy-code', function (button) { button.hidden = !show; });
      return;
    }
    var copy = target.closest('.copy-code');
    if (copy) {
      copyText(copy.previousElementSibling.getAttribute('data-code'), function () {
        copy.classList.add('copied');
        copy.setAttribute('title', 'Copied');
        setTimeout(function () {
          copy.classList.remove('copied');
          copy.setAttribute('title', 'Copy the code');
        }, 1500);
      });
      return;
    }
    var state = target.closest('[data-state-filter]');
    if (state) {
      showLists(state.getAttribute('data-state-filter'), null);
      return;
    }
    var stateLink = target.closest('[data-state-link]');
    var assetLink = target.closest('[data-list-filter]');
    if (stateLink || assetLink) {
      event.preventDefault();
      if (stateLink) { showLists(stateLink.getAttribute('data-state-link'), ''); }
      if (assetLink) { showLists('all', assetLink.getAttribute('data-list-filter')); }
      document.getElementById('lists').scrollIntoView({ behavior: 'smooth' });
      return;
    }
    var row = target.closest('tr[data-href]');
    if (row && !target.closest('a')) {
      location.hash = row.getAttribute('data-href');
    }
  });

  document.addEventListener('input', function (event) {
    if (event.target === listFilter) {
      applyListFilter();
    } else if (event.target.classList.contains('event-filter')) {
      applyEventFilter(event.target.closest('.list-view'));
    }
  });

  // An image backend no longer has shouldn't leave a broken picture
  document.addEventListener('error', function (event) {
    if (event.target.tagName === 'IMG') { noImage(event.target); }
  }, true);
  each(document, '.thumb img', function (image) {
    if (image.complete && image.naturalWidth === 0) { noImage(image); }
  });

  window.addEventListener('hashchange', route);
  route();
})();
"""
