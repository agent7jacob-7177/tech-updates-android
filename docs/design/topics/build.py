#!/usr/bin/env python3
"""Editable topics mockups -> main.html (8 phone-size screens, ?only=N shows one, 0-based).

Reuses ../sources. stories.json: real Hacker News results of 31 Dec 2026 for the two example topics (last 7 days,
more than 2 points, whole keyword in the title).
"""
import contextlib
import importlib.util
import io
import json
import pathlib

HERE = pathlib.Path(__file__).parent
OLD = HERE.parent / "sources"


def load_old():
    """../sources/build.py writes its main.html on import; keep that file unchanged."""
    before = (OLD / "main.html").read_bytes()
    spec = importlib.util.spec_from_file_location("sources_v1", OLD / "build.py")
    module = importlib.util.module_from_spec(spec)
    with contextlib.redirect_stdout(io.StringIO()):
        spec.loader.exec_module(module)
    (OLD / "main.html").write_bytes(before)
    return module


s = load_old()
m, icon, e = s.m, s.icon, s.e
LIVE = json.loads((HERE / "stories.json").read_text())
s.DATA["now"] = LIVE["now"]
COUNT = LIVE["counts"]
m.TOPICS.update({"linux": "Linux", "robots": "Robotics"})
m.ICON["down"] = '<path d="m6 9 6 6 6-6"/>'
m.ICON["up"] = '<path d="m6 15 6-6 6 6"/>'
m.ICON["edit"] = '<path d="M4 20l1-4L16.5 4.5l3 3L8 19z"/>'
m.ICON["grip"] = '<path d="M5 9h14M5 15h14"/>'

KEYWORDS = {"linux": "linux, ubuntu, kernel", "robots": "robot, robotics, humanoid"}
NAMES = {**m.TOPICS, "ml": "Machine Learning"}
ORDER = ["linux", "ai", "sec", "prog", "robots", "hw", "space", "ml", "biz"]


def dot(key):
    return f'<i class="dot t-{key}"></i>'


def chips(keys, active, edit=True, cls=""):
    cells = "".join(f'<span class="chip{" on" if k == active else ""}">{dot(k)}{m.TOPICS[k]}</span>' for k in keys)
    return f'<div class="chips {cls}">{cells}{f"<span class=chip-edit>{icon("edit", 13)} Edit</span>" if edit else ""}</div>'


def start_chips():
    first = f'<span class="chip pickr">Sites {icon("down", 13)}</span><span class="chip">All</span>'
    return chips(["linux", "ai", "sec", "prog"], "linux", edit=False).replace('<div class="chips ">', '<div class="chips">' + first)


def news(light=False):
    rows = "".join(s.hn_row(st, 120 + i * 70, "linux") for i, st in enumerate(LIVE["Linux"][:6]))
    body = f"""{m.topbar()}{m.seg(["Top", "Latest", "This week"], 0, "tabs")}{chips(["prog", "robots", "hw", "space"], "", cls="end") if light else start_chips()}
<div class="list">{rows}</div>{m.nav("news")}"""
    text = ("The same list in the light theme, with the topic row scrolled to its end. Edit opens the Topics screen." if light else
            "“Linux” is a topic the user added and moved to the front. It works like the built-in ones, tag included.")
    return m.phone(body, text, "8 · Edit, at the end of the topics" if light else "1 · News, with your own topic", light)


def topic_row(key, on=True, cls=""):
    sub = f'<div class="sd">{KEYWORDS[key]}</div>' if key in KEYWORDS else ""
    return f"""<div class="sw srow trow {cls}{"" if on else " offr"}"><span class="grip">{icon("grip", 18)}</span>{dot(key)}<div class="gr"><div class="sl">{NAMES[key]}</div>{sub}</div>
<span class="mr">{icon("more", 18)}</span>{s.switch(on)}</div>"""


def topics_body(lifted=None, order=ORDER):
    rows = [topic_row(k, on=k not in ("ml", "biz"), cls="lift" if k == lifted else "") for k in order]
    reset = '<span class="link">Reset</span>'
    head = s.head("Topics").replace('<div class="grow"></div>', f'<div class="grow"></div>{reset}')
    return f"""{head}<div class="set scr"><div class="sh">Your topics</div>{s.card(*rows)}
<div class="addb">{icon("plus", 18)}Add a topic</div></div>"""


def topics():
    return m.phone(topics_body(), "One list. The switch shows or hides a topic, the handle moves it, and the order is the order in News. “All” always stays first, so it isn't listed.", "2 · Topics")


def menu():
    items = [("edit", "Edit"), ("up", "Move up"), ("down", "Move down"), ("trash", "Delete")]
    pop = "".join(f'<div class="{"del" if n == "Delete" else "dis" if n == "Move up" else ""}">{icon(i, 18)}{n}</div>' for i, n in items)
    return m.phone(topics_body() + f'<div class="pop">{pop}</div>', "The menu of a topic you added. Built-in topics have only Move up and Move down, because they can be hidden but not deleted.", "3 · Changing a topic")


def words(items):
    return '<div class="kwf">' + "".join(f'<span class="kw">{w}{icon("close", 11)}</span>' for w in items) + '<i class="caret"></i></div>'


def add(name, items, stories, count, good):
    rows = "".join(f'<div class="pv"><div>{e(x["title"])}</div><span>▲ {x["pts"]}</span></div>' for x in stories)
    head = f"{count} stories this week" if count != 1 else "1 story this week"
    note = "" if good else f"""<div class="vd no">{icon("alert", 20)}<div><div class="sl">This topic will often be empty</div>
<div class="sd">Add more keywords to find more, or keep it for the days something turns up.</div></div></div>"""
    verdict = f'<div class="okl{"" if good else " few"}">{icon("check" if good else "alert", 16)}{head} on Hacker News</div>'
    body = f"""{s.head("Add a topic")}<div class="set"><div class="sl lab2">Name</div><div class="field wide nm">{name}</div>
<div class="sl lab2 k2">Keywords</div>{words(items)}<div class="sd hint">Matches headlines with any of these words.</div>
{verdict}<div class="card found"><div class="sd pvh">Most popular</div>{rows}</div>{note}<div class="cta">{"Add " + name if good else "Add anyway"}</div></div>"""
    return m.phone(body, "While you type, the app counts this week's stories and shows the most popular ones, so you see what the topic will bring." if good
                   else "The same screen for a narrow topic. It says so before you add it.",
                   "4 · Adding a topic" if good else "5 · When a topic finds little")


def settings():
    def link(title, sub, cls=""):
        return f'<div class="sw"><div class="gr"><div class="sl">{title}</div><div class="sd">{sub}</div></div>{icon("chev", 16)}</div>'

    body = f"""<div class="top"><div class="brand">Settings</div><div class="grow"></div></div><div class="set"><div class="sh">News</div>
{s.card(link("Sources", "Hacker News, LWN, NASA"), link("Topics", "Linux, AI, Security, Programming and 3 more"))}
<div class="sh">Appearance</div><div class="card"><div class="sl">Theme</div>{m.seg(["System", "Light", "Dark"], 2)}
<div class="line"></div><div class="sw"><div><div class="sl">Dynamic color</div><div class="sd">Use colors from your wallpaper</div></div>{s.switch(False)}</div>
<div class="line"></div><div class="sl">Density</div>{m.seg(["Comfortable", "Compact"], 0)}</div>
<div class="sh">Images</div><div class="card"><div class="sw"><div><div class="sl">Show images</div><div class="sd">On article pages and in the Comfortable list</div></div>{s.switch(True)}</div></div></div>{m.nav("settings")}"""
    return m.phone(body, "Topics gets a row under Sources, for people who look here first.", "6 · Settings")


def sidebar():
    def item(label, key=None, on=False, ic=None):
        lead = dot(key) if key else (icon(ic, 18) if ic else "")
        return f'<div class="sbi{" on" if on else ""}"><span class="sl0">{lead}</span>{label}</div>'

    rows = "".join(item(NAMES[k], k, on=k == "linux") for k in ORDER if k not in ("ml", "biz"))
    body = f"""<div class="sb"><div class="brand">code7<span>/updates</span></div>{item("News", ic="news", on=True)}{item("For you", ic="spark")}{item("Library", ic="library")}{item("Settings", ic="settings")}
<div class="sbh"><span>Topics</span><span class="link">Edit</span></div>{item("All")}{rows}</div><div class="sbr"></div>"""
    return m.phone(body, "On tablets and iPad the topics are in the sidebar (shown without the Feeds and Library groups). Edit sits beside the heading.", "7 · Tablet sidebar")


CSS = s.CSS + r"""
.phone{--o1:#c084fc;--o2:#f472b6}.phone.light{--o1:#9333ea;--o2:#be185d}
.t-linux{color:var(--o1)}.t-robots{color:var(--o2)}
.chip.pickr{color:var(--br);border-color:var(--br);gap:3px}.list{-webkit-mask-image:linear-gradient(#000 calc(100% - 26px),transparent)}
.chips.end{justify-content:flex-end;-webkit-mask-image:linear-gradient(270deg,#000 82%,transparent)}
.chip-edit{display:inline-flex;align-items:center;gap:4px;white-space:nowrap;font:600 12px Inter;padding:6px 10px;border-radius:9px;border:1px dashed var(--br);color:var(--br)}
.trow{min-height:38px;color:var(--mu)}.trow .dot{width:9px;height:9px;flex:none}.grip{color:var(--ft);line-height:0;margin-left:-4px}.offr .sl{color:var(--mu)}.offr .dot{opacity:.45}
.pop{position:absolute;right:24px;top:166px;width:172px;background:var(--sf2);border:1px solid var(--ln);border-radius:14px;padding:6px;box-shadow:0 16px 40px #000c;animation:pop .35s .5s both;transform-origin:top right}
.pop div{display:flex;align-items:center;gap:12px;height:44px;padding:0 12px;font:500 14px Inter}.pop svg{color:var(--mu)}.pop .dis{opacity:.4}.pop .del,.pop .del svg{color:var(--r4)}
.field.nm{color:var(--tx);font:500 15px Inter;border-color:var(--ln)}.k2{margin-top:14px}
.kwf{display:flex;flex-wrap:wrap;align-items:center;gap:7px;min-height:46px;margin-top:8px;padding:7px 9px;border-radius:11px;background:var(--sf2);border:1px solid var(--br)}
.kw{display:inline-flex;align-items:center;gap:6px;font:500 13px JBM;background:var(--bg);border:1px solid var(--ln);border-radius:8px;padding:6px 9px}.kw svg{color:var(--mu)}
.hint{margin:7px 2px 0}.okl.few{color:var(--hot)}
.vd{display:flex;gap:11px;border-radius:14px;padding:12px 14px;margin-top:12px;animation:up .4s .85s both}.vd .sd{font-size:12.5px;line-height:1.45;margin-top:2px}
.vd.no{background:color-mix(in srgb,var(--hot) 13%,transparent);color:var(--hot)}.vd .sl{color:var(--tx)}
.sb{position:absolute;left:0;top:30px;bottom:0;width:280px;background:var(--sf);border-right:1px solid var(--ln);padding:14px 12px}.sb .brand{padding:0 10px 12px}
.sbi{display:flex;align-items:center;gap:12px;height:44px;padding:0 10px;border-radius:10px;font:500 14px Inter;color:var(--mu)}.sbi.on{background:var(--brc);color:var(--tx);font-weight:600}.sl0{width:22px;display:grid;place-items:center}.sbi .dot{width:8px;height:8px}
.sbh{display:flex;justify-content:space-between;align-items:center;margin:14px 10px 4px}.sbh span:first-child{font:600 10.5px JBM;text-transform:uppercase;letter-spacing:1px;color:var(--mu)}
"""

SCREENS = [news(), topics(), menu(), add("Linux", ["linux", "ubuntu", "kernel"], LIVE["Linux"][:3], COUNT["Linux"], True),
           add("Kubernetes", ["kubernetes", "k8s"], LIVE["Kubernetes"][:3], COUNT["Kubernetes"], False), settings(), sidebar(), news(True)]
(HERE / "main.html").write_text(
    f'<!doctype html><meta charset="utf-8"><title>Tech Updates topics</title><style>{CSS.replace("url(fonts/", "url(../redesign/fonts/")}</style>'
    '<h2 class="board">Code7 Tech Updates · Your topics</h2><p class="sub">Show, hide and reorder topics, and add your own. Real Hacker News results from 31 Dec 2026.</p>'
    f'<div class="grid">{"".join(SCREENS)}</div><script>{m.JS}</script>'
)
print("ok", len(SCREENS))
