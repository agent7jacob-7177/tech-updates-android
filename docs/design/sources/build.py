#!/usr/bin/env python3
"""Sources mockups -> main.html (8 phone screens, ?only=N shows one, 0-based).

Reuses the CSS and helpers of ../redesign/build.py. stories.json holds real headlines read from the public
feeds and the Hacker News front page on 25 Dec 2026.
"""
import contextlib
import importlib.util
import io
import json
import pathlib
from urllib.parse import urlparse

HERE = pathlib.Path(__file__).parent
REDESIGN = HERE.parent / "redesign"
DATA = json.loads((HERE / "stories.json").read_text())
SITE = {
    "The Verge": "theverge.com", "Lobsters": "lobste.rs", "LWN": "lwn.net", "EFF": "eff.org",
    "The Conversation": "theconversation.com", "NASA": "nasa.gov", "Ars Technica": "arstechnica.com",
}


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
m.ICON["globe"] = '<circle cx="12" cy="12" r="8.5"/><path d="M3.5 12h17M12 3.5c5 5 5 12 0 17c-5-5-5-12 0-17"/>'
m.ICON["plus"] = '<path d="M12 5v14M5 12h14"/>'
m.ICON["more"] = '<path d="M12 5.5v.01M12 12v.01M12 18.5v.01" stroke-width="3.2"/>'
m.ICON["hide"] = '<path d="M4 4l16 16M9.5 5.6A9.6 9.6 0 0 1 12 5.3c5 0 8.2 4 9 6.7a11 11 0 0 1-2.6 4M6.3 7.6A11.5 11.5 0 0 0 3 12c.8 2.7 4 6.7 9 6.7 1.6 0 3-.4 4.2-1"/>'
m.ICON["alert"] = '<circle cx="12" cy="12" r="8.5"/><path d="M12 7.5v5.5M12 16.3v.01"/>'
icon, e = m.icon, m.e


def age(at):
    hours = max(1, round((DATA["now"] - at) / 3600))
    return f"{hours}h" if hours < 24 else f"{hours // 24}d"


def fav(domain):
    return m.fav(domain.removeprefix("www."))


def feed_row(s, delay=0, topic=None):
    """A story from a site's feed: no rank, points or comments. The arrow says it opens on the site."""
    domain = SITE[s["source"]]
    author = s["author"].split(" via ")[-1].split(" by ")[-1].removeprefix("by ").split(",")[0]
    return f"""<div class="row" style="--d:{delay}ms"><div class="rin"><div class="rb">
<div class="src">{fav(domain)}<span>{e(s["source"])}</span>{m.tag(topic)}</div><div class="ti">{e(s["title"])}</div>
<div class="meta"><span>{age(s["at"])}</span><span class="site">{icon("open", 12)} opens on site</span><span class="by">{e(author)}</span>
<span class="bm">{icon("bookmark", 16)}</span></div></div></div></div>"""


def hn_row(s, delay=0, topic=None, more=False, cls=""):
    domain = urlparse(s["url"] or "https://news.ycombinator.com").netloc.removeprefix("www.")
    hot = " hot" if s["pts"] >= 300 else ""
    return f"""<div class="row{hot} {cls}" style="--d:{delay}ms"><div class="rin"><div class="rb">
<div class="src">{fav(domain)}<span>{e(domain)}</span>{m.tag(topic)}</div><div class="ti">{e(s["title"])}</div>
<div class="meta"><span class="pts">▲ {s["pts"]}</span><span>{icon("chat", 12)} {s["com"]}</span><span>{age(s["at"])}</span>
<span class="by">{e(s["author"])}</span><span class="bm">{icon("bookmark", 16)}</span></div></div></div></div>"""


def switch(on):
    return f'<i class="switch{"" if on else " off"}"></i>'


def source_row(name, sub, on=True, trailing=None, warn=False):
    domain = "news.ycombinator.com" if name == "Hacker News" else SITE[name]
    return f"""<div class="sw srow">{fav(domain)}<div class="gr"><div class="sl">{name}</div>
<div class="sd{" warn" if warn else ""}">{sub}</div></div>{trailing or ""}{switch(on)}</div>"""


def card(*rows):
    return '<div class="card">' + '<div class="line"></div>'.join(rows) + "</div>"


def head(title):
    return f'<div class="top"><span class="ib">{icon("back")}</span><span class="dom">{title}</span><div class="grow"></div></div>'


STARTER = [
    ("The Verge", "Consumer tech news"),
    ("Lobsters", "Links picked by programmers"),
    ("LWN", "Linux and open source"),
    ("EFF", "Privacy and digital rights"),
    ("The Conversation", "Technology, written by academics"),
    ("NASA", "Space news and missions"),
]
NOTE = '<div class="note">Stories from these sites open on the site itself. The app reads each site\'s public feed directly, so the site sees a request from your device.</div>'


def settings():
    body = f"""<div class="top"><div class="brand">Settings</div><div class="grow"></div><span class="link">Contact us</span></div>
<div class="set"><div class="sh">News</div>
<div class="card glow"><div class="sw"><div class="gr"><div class="sl">Sources <em class="new">new</em></div><div class="sd">Hacker News</div></div>{icon("chev", 16)}</div></div>
<div class="sh">Appearance</div>
<div class="card"><div class="sl">Theme</div>{m.seg(["System", "Light", "Dark"], 2)}
<div class="line"></div><div class="sw"><div><div class="sl">Dynamic color</div><div class="sd">Use colors from your wallpaper</div></div>{switch(False)}</div>
<div class="line"></div><div class="sl">Density</div>{m.seg(["Comfortable", "Compact"], 0)}</div>
<div class="sh">Images</div>
<div class="card"><div class="sw"><div><div class="sl">Show images</div><div class="sd">On article pages and in the Comfortable list</div></div>{switch(True)}</div>
<div class="line"></div><div class="sw"><div><div class="sl">Only on Wi-Fi</div><div class="sd">Don't load them on mobile data</div></div>{switch(True)}</div></div>
</div>{m.nav("settings")}"""
    return m.phone(body, "One new row at the top of Settings. The rest of the screen stays as it is.", "1 · Where it lives")


def sources(light=False):
    rows = [source_row(n, s, on=False) for n, s in STARTER]
    body = f"""{head("Sources")}<div class="set">
<div class="sh">Main source</div>{card(source_row("Hacker News", "Top, Latest, This week and discussions"))}
<div class="sh">More sites</div>{card(*rows)}
<div class="addb">{icon("plus", 18)}Add a website</div>{NOTE}</div>"""
    return m.phone(body, "How everyone starts: only Hacker News is on, so nothing changes until the user picks more.", "2 · Sources, first visit", light)


def field(text, cls=""):
    return f'<div class="field wide {cls}">{icon("globe", 16)}<span class="typed2">{text}</span><i class="caret"></i></div>'


def add_found():
    items = "".join(f'<div class="pv"><div>{e(s["title"])}</div><span>{age(s["at"])}</span></div>' for s in DATA["Ars Technica"][:3])
    body = f"""{head("Add a website")}<div class="set">
<div class="sl lab2">Website or feed address</div>{field("arstechnica.com")}
<div class="okl">{icon("check", 16)}Feed found</div>
<div class="card found"><div class="sw srow">{fav("arstechnica.com")}<div class="gr"><div class="sl">Ars Technica</div><div class="sd">arstechnica.com · 20 stories</div></div></div>
<div class="line"></div><div class="sd pvh">Latest stories</div>{items}</div>
<div class="cta">Add Ars Technica</div></div>"""
    return m.phone(body, "Type an address and the app looks for the site's feed. The preview shows what will arrive before anything is added.", "3 · Add a website")


def add_failed():
    body = f"""{head("Add a website")}<div class="set">
<div class="sl lab2">Website or feed address</div>{field("bloomberg.com", "bad")}
<div class="card fail"><div class="fi">{icon("alert", 22)}</div><div class="sl">No feed found on bloomberg.com</div>
<div class="sd">The app can only follow sites that publish a feed (RSS or Atom), and this one doesn't seem to offer one.</div>
<div class="line"></div><div class="sl">What you can try</div>
<div class="tip"><b>1</b><span>If you know the feed's address, paste it above.</span></div>
<div class="tip"><b>2</b><span>Search for the site in News. Its popular stories often show up on Hacker News.</span></div></div>
<div class="cta ghost">Try again</div></div>"""
    return m.phone(body, "Some big publishers have no usable feed. The app says so plainly and offers two ways forward.", "4 · When there is no feed")


def after():
    rows = [source_row(n, s, on=n in ("The Verge", "LWN", "NASA")) for n, s in STARTER]
    more = f'<span class="mr">{icon("more", 18)}</span>'
    body = f"""{head("Sources")}<div class="set scr">
<div class="sh">More sites</div>{card(*rows)}
<div class="sh">Your websites</div>{card(source_row("Ars Technica", "arstechnica.com", trailing=more))}
<div class="addb">{icon("plus", 18)}Add a website</div>
<div class="sh">Hidden on Hacker News</div>
<div class="card"><div class="sw srow">{fav("twitter.com")}<div class="gr"><div class="sl">twitter.com</div></div><span class="link">Show</span></div></div></div>"""
    return m.phone(body, "The same screen in use, scrolled down. Added sites get a menu to rename or remove them. Hidden sites can be brought back.", "5 · Sources, in use")


def mixed_rows():
    picks = [("LWN", 0, "sec"), ("Verge", 1, None), ("Ars", 0, None), ("HN", 8, None), ("LWN", 1, "prog"), ("NASA", 1, "space")]
    names = {"Verge": "The Verge", "Ars": "Ars Technica"}
    rows = [(DATA[names.get(k, k)][i], t) for k, i, t in picks]
    rows.sort(key=lambda r: -r[0]["at"])
    return rows


def all_sources(light=False):
    rows = "".join((hn_row if "pts" in s else feed_row)(s, 120 + i * 70, t) for i, (s, t) in enumerate(mixed_rows()))
    names = ["All", "Hacker News", "The Verge", "LWN", "NASA"]
    chips = '<div class="chips">' + "".join(f'<span class="chip{" on" if n == "All" else ""}">{n}</span>' for n in names) + "</div>"
    body = f"""{m.topbar()}{m.seg(["Top", "Latest", "This week", "My sites"], 3, "tabs four")}{chips}
<div class="list">{rows}</div>{m.nav("news")}"""
    n = "7" if light else "6"
    text = "The same list in the light theme." if light else "A fourth tab appears once another source is on: every source, newest first, with one chip per site. Feed stories have no points or comments, so the row leaves them out."
    return m.phone(body, text, f"{n} · My sites" + (", light" if light else ""), light)


def hide():
    hn = DATA["HN"]
    rows = "".join(hn_row(s, 0, t, cls="pk" if i == 1 else "") for i, (s, t) in enumerate([(hn[2], None), (hn[4], None), (hn[6], "sec"), (hn[7], "hw"), (hn[8], "sec")]))
    menu = f"""<div class="scrim"></div><div class="sheet"><i class="grab"></i>
<div class="shd">{fav("twitter.com")}<div class="ti">{e(hn[4]["title"])}</div></div>
<div class="act">{icon("bookmark", 20)}Read later</div><div class="act">{icon("share", 20)}Share</div>
<div class="act pick">{icon("hide", 20)}<div>Hide stories from twitter.com<small>Undo any time in Settings, Sources</small></div></div></div>"""
    body = f"""{m.topbar()}{m.seg(["Top", "Latest", "This week", "My sites"], 0, "tabs four")}{m.chips()}
<div class="list">{rows}</div>{menu}"""
    return m.phone(body, "Press and hold any story to hide its site from the Hacker News lists.", "8 · Hide a site")


CSS = m.CSS + r"""
.link{font:600 13px Inter;color:var(--br);padding-right:6px}.gr{flex:1;min-width:0}
.switch.off{background:var(--sf2);box-shadow:inset 0 0 0 1.5px var(--ft)}.switch.off:after{right:auto;left:5px;top:5px;width:16px;height:16px;background:var(--ft)}
.glow{border-color:var(--br)}.srow{gap:11px}.srow .fav{width:26px;height:26px;border-radius:7px;font-size:13px}
.set .card .line{margin:9px -14px}.set .card{padding:10px 14px}
.addb{display:flex;align-items:center;justify-content:center;gap:8px;height:46px;margin-top:12px;border:1.5px dashed var(--br);border-radius:14px;color:var(--br);font:600 14px Inter}
.note{font:400 12px/1.45 Inter;color:var(--mu);margin:12px 4px 0}
.field.wide{flex:none;height:46px;margin-top:8px;gap:9px;color:var(--mu)}.typed2{color:var(--tx);font:500 15px JBM;animation:none}.field.bad{border-color:var(--hot)}
.field .caret{margin-left:-7px}.lab2{margin-top:10px}
.okl{display:flex;align-items:center;gap:7px;font:600 13px Inter;color:var(--ok);margin:14px 2px 8px;animation:up .4s .5s both}
.found{animation-delay:.7s}.pvh{margin-bottom:2px}.pv{display:flex;gap:12px;padding:8px 0;font:500 13.5px/1.35 Inter}.pv div{flex:1}.pv span{font:500 11px JBM;color:var(--mu);padding-top:3px}
.cta{height:48px;border-radius:14px;background:var(--br);color:var(--onbr);display:grid;place-items:center;font:700 15px Inter;margin-top:16px;animation:up .4s 1s both}
.cta.ghost{background:transparent;color:var(--br);border:1px solid var(--ln)}
.set .card.fail{margin-top:16px;padding:16px}.set .card.fail .line{margin:14px -16px}.fail .sd{font-size:13px;line-height:1.5;margin-top:5px}.fi{color:var(--hot);margin-bottom:8px}
.tip{display:flex;gap:10px;font:400 13px/1.45 Inter;color:var(--mu);margin-top:9px}.tip b{font:600 12px JBM;color:var(--br);padding-top:1px}
.mr{color:var(--tx);width:28px;display:grid;place-items:center}.set.scr{padding-top:0}
.list{-webkit-mask-image:linear-gradient(#000 calc(100% - 120px),transparent calc(100% - 40px))}
.seg.four span{font-size:12.5px}.src .tag{margin-left:0}.site{display:inline-flex;gap:4px;align-items:center;white-space:nowrap}.site svg{vertical-align:0}
.meta .bm{color:var(--ft);line-height:0}.meta .by+.bm{margin-left:0}
.pk .rin{background:var(--sf2)}.scrim{position:absolute;inset:0;background:#0008;animation:fade .3s .4s both}@keyframes fade{from{opacity:0}}
.sheet{position:absolute;left:0;right:0;bottom:0;background:var(--sf);border-radius:22px 22px 0 0;border-top:1px solid var(--ln);padding:10px 16px 26px;animation:sheet .45s .5s cubic-bezier(.2,.8,.2,1) both}@keyframes sheet{from{transform:translateY(100%)}}
.grab{display:block;width:36px;height:4px;border-radius:2px;background:var(--ft);margin:0 auto 14px}.shd{display:flex;gap:10px;padding-bottom:12px;border-bottom:1px solid var(--ln);margin-bottom:6px}.shd .fav{width:22px;height:22px;border-radius:6px;font-size:12px}
.act{display:flex;align-items:center;gap:14px;min-height:50px;font:600 15px Inter}.act svg{color:var(--mu)}.act small{display:block;font:400 12px Inter;color:var(--mu);margin-top:2px}.act.pick{background:color-mix(in srgb,var(--br) 14%,transparent);margin:2px -8px 0;padding:8px;border-radius:12px}.act.pick svg{color:var(--br)}
"""

SCREENS = [settings(), sources(), add_found(), add_failed(), after(), all_sources(), all_sources(light=True), hide()]
(HERE / "main.html").write_text(
    f'<!doctype html><meta charset="utf-8"><title>Tech Updates sources</title><style>{CSS.replace("url(fonts/", "url(../redesign/fonts/")}</style>'
    '<h2 class="board">Code7 Tech Updates · Sources</h2><p class="sub">Choose sites, add your own, hide the ones you don\'t want. Real headlines from 25 Dec 2026.</p>'
    f'<div class="grid">{"".join(SCREENS)}</div><script>{m.JS}</script>'
)
print("ok", len(SCREENS))
