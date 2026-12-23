#!/usr/bin/env python3
"""Hero image mockups -> main.html (8 phone screens, ?only=N shows one).

Reuses the CSS and helpers of ../redesign/build.py. stories.json holds real Hacker News stories
(22 Dec 2026). The publishers' pictures are not committed: `python build.py fetch` downloads them to img/.
"""
import contextlib
import importlib.util
import io
import json
import pathlib
import subprocess
import sys
import urllib.request

HERE = pathlib.Path(__file__).parent
REDESIGN = HERE.parent / "redesign"
STORIES = {s["i"]: s for s in json.loads((HERE / "stories.json").read_text())}
FEED = [0, 6, 38, 58, 18, 42]
COMPACT = [0, 6, 38, 58, 18, 42, 14, 10, 8]
ARTICLE = 6
TOPIC = {0: "space", 38: "sec"}


def load_redesign():
    """The redesign module writes its main.html on import; keep that file unchanged."""
    target = REDESIGN / "main.html"
    before = target.read_bytes()
    spec = importlib.util.spec_from_file_location("redesign", REDESIGN / "build.py")
    module = importlib.util.module_from_spec(spec)
    with contextlib.redirect_stdout(io.StringIO()):
        spec.loader.exec_module(module)
    target.write_bytes(before)
    return module


m = load_redesign()


def fetch():
    (HERE / "img").mkdir(exist_ok=True)
    for i in sorted(set(FEED + COMPACT)):
        if not STORIES[i]["img"]:
            continue
        request = urllib.request.Request(STORIES[i]["img"], headers={"User-Agent": "Mozilla/5.0"})
        raw = HERE / "img" / f"{i}.raw"
        raw.write_bytes(urllib.request.urlopen(request, timeout=20).read())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", raw, "-frames:v", "1", "-vf", "scale=1080:-2", HERE / "img" / f"{i}.jpg"], check=True)
        raw.unlink()


def story(i):
    s = STORIES[i]
    return (s["title"], s["domain"], s["by"], s["pts"], s["com"], s["age"], TOPIC.get(i))


def today_row(n, i, cls=""):
    return m.row(n, story(i), delay=0, extra_cls=cls)


def new_row(n, i, saved=False):
    """Comfortable row: thumbnail top right, bookmark on the metadata line of every row."""
    title, domain, author, pts, com, age, topic = story(i)
    has = STORIES[i]["img"] is not None
    thumb = f'<div class="th"><img src="img/{i}.jpg" alt=""></div>' if has else ""
    heat = min(100, round(pts / max(STORIES[k]["pts"] for k in FEED) * 100))
    return f'''<div class="row nr{" hot" if pts >= 300 else ""}" style="--d:0ms"><div class="rin">
<div class="rank"><b>{n:02d}</b><i style="--h:{heat}%"></i></div>
<div class="rb"><div class="tw"><div class="tx"><div class="src">{m.fav(domain)}<span>{m.e(domain)}</span>{m.tag(topic)}</div>
<div class="ti">{m.e(title)}</div></div>{thumb}</div>
<div class="meta"><span class="pts">▲ {pts}</span><span>{m.icon("chat", 12)} {com}</span><span>{age}</span><span class="by">{m.e(author)}</span>
<span class="bm{" on" if saved else ""}">{m.icon("bookmark", 18)}</span></div></div></div></div>'''


def feed(rows, caption, title, light=False):
    tabs = m.seg(["Top", "Latest", "This week"], 0, "tabs")
    return m.phone(f'{m.topbar()}{tabs}{m.chips()}<div class="list">{rows}</div>{m.nav("news")}', caption, title, light)


def reader(caption, title, hero, light=False):
    s = STORIES[ARTICLE]
    picture = f'<div class="hero"><img src="img/{ARTICLE}.jpg" alt=""></div>' if hero else ""
    body = f'''<div class="top"><span class="ib">{m.icon("back")}</span>{m.fav(s["domain"])}<span class="dom">{s["domain"]}</span><div class="grow"></div><span class="ib">{m.icon("share")}</span></div>
<div class="prog"><i style="width:0"></i></div>
<article class="read hr">{picture}
<h1>{m.e(s["title"])}</h1>
<div class="byline"><span class="pts">▲ {s["pts"]}</span><span>{s["by"]}</span><span>{s["age"]}</span><span>2 min read</span></div>
<p>New York’s <a>Stealth Crawler Protection Act</a>, a bill that would have made it impossible for automated tools to gather information from the public web without disclosing the identity and purpose of the people behind the tools, has been vetoed by Governor Kathy Hochul. We applaud this decision and what it means for the open web.</p>
<p>As EFF and 17 other civil rights organizations wrote in a <a>letter</a> to Governor Hochul, this bill “threatens digital privacy, compromises the foundational architecture of the internet, and will ultimately stifle the very independent journalism it seeks to protect.” The bill targets automated tools that gather publicly available information from the internet called “stealth crawlers.”</p>
</article>
<div class="dock"><span class="dk">{m.icon("bookmark", 18)}Save</span><span class="dk">{m.icon("chat", 18)}{s["com"]}</span><span class="dk main">{m.icon("open", 18)}{s["domain"]}</span></div>'''
    return m.phone(body, caption, title, light)


def switch_row(label, detail, on=True):
    return f'<div class="sw"><div><div class="sl">{label}</div><div class="sd">{detail}</div></div><i class="switch{"" if on else " off"}"></i></div>'


def settings():
    body = f'''<div class="top"><div class="brand">Settings</div><div class="grow"></div></div>
<div class="set"><div class="sh">Appearance</div>
<div class="card"><div class="sl">Theme</div>{m.seg(["System", "Light", "Dark"], 0)}
<div class="line"></div><div class="sl">Density</div>{m.seg(["Comfortable", "Compact"], 0, "dens")}</div>
<div class="sh">Images <em class="new">new</em></div>
<div class="card">{switch_row("Show images", "On article pages and in the Comfortable list")}<div class="line"></div>
{switch_row("Only on Wi-Fi", "Don't load them on mobile data")}
<div class="line"></div><div class="sd">Images come straight from each story's website, so that site sees a request from your phone.</div></div>
<div class="sh">Downloads</div>
<div class="card">{switch_row("Background download", "Save top stories for reading offline")}</div></div>{m.nav("settings")}'''
    return m.phone(body, "A new Images card with two switches. Wi-Fi only starts on, because some sites publish pictures of 1 MB or more.", "8 · Settings")


CSS = """
.tw{display:flex;gap:12px}.tx{flex:1;min-width:0}
.th{width:76px;height:54px;flex:none;border-radius:9px;overflow:hidden;background:var(--sf2);box-shadow:0 0 0 1px var(--ln)}
.th img{transform:scale(1.3)}
.th img,.hero img{width:100%;height:100%;object-fit:cover;display:block}
.nr .rin{padding-right:16px}.nr .ti{-webkit-line-clamp:3}.nr .tag{margin-left:0}
.nr .bm{color:var(--ft);line-height:0;margin:-3px 0}.nr .bm.on{color:var(--br)}.nr .bm.on svg{fill:currentColor}
.cmp .rin{padding-top:7px;padding-bottom:7px}.cmp .ti{-webkit-line-clamp:1}
.hero{height:188px;margin:-18px -20px 16px;background:var(--sf2)}
.read a{color:var(--br);text-decoration:underline}
.switch.off{background:var(--ln)}.sh .new{letter-spacing:0}
"""


def build():
    css = (m.CSS + CSS).replace("url(fonts/", "url(../redesign/fonts/")
    today = "".join(today_row(n, i) for n, i in enumerate(FEED, 1))
    new = "".join(new_row(n, i, saved=n == 2) for n, i in enumerate(FEED, 1))
    compact = "".join(today_row(n, i, "cmp") for n, i in enumerate(COMPACT, 1))
    screens = [
        feed(today, "The list as it is now, for comparison.", "1 · Today"),
        feed(new, "A small picture at the right of each story that has one. The bookmark moves down to the numbers line on every row, so it stays in one place.", "2 · New list"),
        feed(new, "The same list in the light theme. Story 3 has no picture, so its title uses the full width.", "3 · New list, light", light=True),
        feed(compact, "Compact stays as it is today: no pictures, most stories on screen.", "4 · Compact"),
        reader("The picture runs edge to edge above the title and scrolls away with the article.", "5 · Article page", hero=True),
        reader("The same page in the light theme.", "6 · Article page, light", hero=True, light=True),
        reader("No usable picture: the page looks exactly as it does now, with no grey box.", "7 · Article without a picture", hero=False),
        settings(),
    ]
    (HERE / "main.html").write_text(
        f'<!doctype html><meta charset="utf-8"><title>Hero images</title><style>{css}</style>'
        f'<h2 class="board">Code7 Tech Updates · hero images</h2><p class="sub">Real Hacker News stories and their own preview pictures, 22 Dec 2026.</p>'
        f'<div class="grid">{"".join(screens)}</div><script>{m.JS}</script>'
    )
    print("ok", len(screens))


if __name__ == "__main__":
    if sys.argv[1:] == ["fetch"]:
        fetch()
    build()
