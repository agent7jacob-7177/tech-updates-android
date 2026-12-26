#!/usr/bin/env python3
"""Sources v2 mockups -> main.html (8 phone screens, ?only=N shows one, 0-based).

Changes to ../sources: no My sites tab, stories of added sites open in the reader, every site can be removed, and
adding a site says whether its stories load in the app. Headlines are real (../sources/stories.json, techcrunch.json).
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
m, D, icon, e = s.m, s.DATA, s.icon, s.e
TC = json.loads((HERE / "techcrunch.json").read_text())
s.SITE.update({"TechCrunch": "techcrunch.com", "Simon Willison": "simonwillison.net"})
m.ICON["down"] = '<path d="m6 9 6 6 6-6"/>'


def feed_row(st, delay=0, topic=None, on_site=False, why=None):
    """Same row as a Hacker News story, without points and comments. Only sites that open outside get the arrow."""
    author = st["author"].split(" via ")[-1].split(" by ")[-1].removeprefix("by ").split(",")[0]
    site = f'<span class="site">{icon("open", 12)} opens on site</span>' if on_site else ""
    why = f'<div class="why">↳ you read about <b>{why}</b></div>' if why else ""
    return f"""<div class="row" style="--d:{delay}ms"><div class="rin"><div class="rb">
<div class="src">{s.fav(s.SITE[st["source"]])}<span>{e(st["source"])}</span>{m.tag(topic)}</div><div class="ti">{e(st["title"])}</div>{why}
<div class="meta"><span>{s.age(st["at"])}</span>{site}<span class="by">{e(author)}</span><span class="bm">{icon("bookmark", 16)}</span></div></div></div></div>"""


def hn_row(st, delay=0, topic=None, why=None):
    row = s.hn_row(st, delay, topic)
    return row.replace('<div class="meta">', f'<div class="why">↳ you read about <b>{why}</b></div><div class="meta">') if why else row


def chips(active="Sites"):
    first = f'<span class="chip pickr">{active} {icon("down", 13)}</span>'
    return m.chips().replace('<div class="chips">', '<div class="chips">' + first, 1)


def tabs(i):
    return m.seg(["Top", "Latest", "This week"], i, "tabs")


def news_top():
    rows = [
        hn_row(D["HN"][4], 120, "ai"), feed_row(D["LWN"][1], 190, "prog"), feed_row(D["The Verge"][1], 260, on_site=True),
        hn_row(D["HN"][6], 330, "sec"), feed_row(D["NASA"][1], 400, "space"), feed_row(D["Ars Technica"][0], 470),
    ]
    body = f"""{m.topbar()}{tabs(0)}{chips()}<div class="list">{"".join(rows)}</div>{m.nav("news")}"""
    return m.phone(body, "Three tabs, filled from the sites you follow. Top mixes them evenly, so no site takes over. “Sites” narrows the list to one.", "1 · Top, with your sites")


def news_latest():
    pool = [("LWN", 0, "sec"), ("Simon Willison", 0, None), ("Ars Technica", 0, None), ("NASA", 0, "space"), ("LWN", 1, "prog"), ("EFF", 0, None)]
    rows = sorted(((D[k][i], t) for k, i, t in pool), key=lambda x: -x[0]["at"])
    body = f"""{m.topbar()}{tabs(1)}{chips()}<div class="list">{"".join(feed_row(a, 120 + i * 70, t) for i, (a, t) in enumerate(rows))}</div>{m.nav("news")}"""
    return m.phone(body, "The same app with Hacker News removed: only your own sites are left, newest first.", "2 · Latest, without Hacker News", True)


def reader():
    st = D["EFF"][0]
    body = f"""<div class="top"><span class="ib">{icon("back")}</span>{s.fav("eff.org")}<span class="dom">EFF</span><div class="grow"></div><span class="ib">{icon("share")}</span></div>
<div class="prog"><i></i></div><article class="read"><h1>{e(st["title"])}</h1>
<div class="byline"><span>{e(st["author"])}</span><span>{s.age(st["at"])}</span></div>
<p>Intellectual property is supposed to incentivize creativity and innovation by allowing artists and inventors to make money off a limited-time exclusive right to their work. Today, copyright especially is used to limit expression rather than promote it.</p>
<p>Copyright has become a quick, easy, and effective mechanism for censorship. And, more and more, it is used to discover the identity and personal information of critics.</p>
<h3>Wielding Copyright to Silence Your Voice</h3>
<p>First, when someone, or a company, files a claim under the Digital Millennium Copyright Act (DMCA) and gets posted work removed, the target of the claim can file a counternotice saying that the claim was invalid.</p>
</article><div class="dock"><span class="dk">{icon("bookmark", 18)}Save</span><span class="dk main">{icon("open", 18)}eff.org</span></div>"""
    return m.phone(body, "Stories of added sites open in the same reader as Top and Latest, with pictures and offline reading. There is no comment button, because these sites have no discussion here.", "3 · Reading an added site’s story")


def site_row(name, sub, on=True, warn=False):
    return s.source_row(name, sub, on, trailing=f'<span class="mr">{icon("more", 18)}</span>', warn=warn)


def suggest(name, sub):
    return f"""<div class="sw srow">{s.fav(s.SITE[name])}<div class="gr"><div class="sl">{name}</div><div class="sd">{sub}</div></div><span class="link">Add</span></div>"""


OPENS = f'{icon("open", 11)} Opens on its own site'


def sources():
    mine = [site_row("Hacker News", "Stories with points and comments"), site_row("LWN", "lwn.net"), site_row("NASA", "nasa.gov"),
            site_row("Ars Technica", "arstechnica.com"), site_row("The Verge", OPENS, on=False)]
    body = f"""{s.head("Sources")}<div class="set scr"><div class="sh">Your sites</div>{s.card(*mine)}
<div class="addb">{icon("plus", 18)}Add a website</div>
<div class="sh">Suggested sites</div>{s.card(suggest("Lobsters", "Links picked by programmers"), suggest("EFF", "Privacy and digital rights"), suggest("The Conversation", "Technology, written by academics"))}</div>"""
    return m.phone(body, "One list for everything you follow, Hacker News included. The switch pauses a site; the menu removes it.", "4 · Sources")


def remove():
    body = sources().split('</div>\n<div class="cap">')[0].split('<div class="top">', 1)[1]
    body = f"""<div class="top">{body}<div class="scrim"></div><div class="dlg"><div class="st">Remove Hacker News?</div>
<div class="sd">Its stories and discussions leave Top, Latest, This week and For you. Saved stories stay in your Library. You can add it again from Suggested sites.</div>
<div class="dbt"><span>Cancel</span><b>Remove</b></div></div>"""
    return m.phone(body, "Every site can be removed, also the ones that come with the app. It then moves to Suggested sites, ready to add again.", "5 · Removing a site")


def add(name, domain, items, now, good):
    pv = "".join(f'<div class="pv"><div>{e(x["title"])}</div><span>{max(1, round((now - x["at"]) / 3600))}h</span></div>' for x in items)
    if good:
        verdict = f"""<div class="vd ok">{icon("check", 20)}<div><div class="sl">Stories open in the app</div><div class="sd">With pictures and offline reading.</div></div></div>"""
    else:
        verdict = f"""<div class="vd no">{icon("alert", 20)}<div><div class="sl">Stories can’t be read in the app</div><div class="sd">{name} refused when the app tried to load its articles. You will see its headlines, and each story opens on {domain}.</div></div></div>"""
    body = f"""{s.head("Add a website")}<div class="set"><div class="sl lab2">Website or feed address</div>{s.field(domain)}
<div class="okl">{icon("check", 16)}Feed found</div>
<div class="card found"><div class="sw srow">{s.fav(domain)}<div class="gr"><div class="sl">{name}</div><div class="sd">{domain}</div></div></div>
<div class="line"></div><div class="sd pvh">Latest stories</div>{pv}</div>{verdict}
<div class="cta">{"Add " + name if good else "Add anyway"}</div></div>"""
    return m.phone(body, "The app opens one of the site’s latest stories to check, and says what to expect." if good
                   else "The same check when a site refuses. You know before you add it, and you can still follow its headlines.",
                   "6 · Adding a site that works" if good else "7 · Adding a site that blocks apps")


def foryou():
    rows = [feed_row(D["LWN"][1], 500, "prog", why="rust, lwn.net"), hn_row(D["HN"][6], 580, "sec", why="linux, security"),
            feed_row(D["Simon Willison"][0], 660, why="datasette, python"), feed_row(D["NASA"][4], 740, "space", why="nasa, space")]
    ints = "".join(f'<span class="chip sm">{t}</span>' for t in ["rust", "linux", "nasa", "lwn.net"])
    body = f"""{m.topbar()}<div class="sig"><div class="ring"><svg viewBox="0 0 44 44"><circle cx="22" cy="22" r="18"/><circle class="arc" cx="22" cy="22" r="18"/></svg>{icon("check", 18)}</div>
<div class="sg"><div class="st">Ranking is on</div><div class="ss">Learned from <b>27</b> stories, on this phone only.</div></div><span class="reset">Reset</span><div class="ints">{ints}</div></div>
<div class="count"><b>30</b> picks ranked for you · updated 2m ago</div><div class="list">{"".join(rows)}</div>{m.nav("spark")}"""
    return m.phone(body, "For you learns from every site you follow and gives each one a fair share, instead of ranking by Hacker News points.", "8 · For you")


CSS = s.CSS + r"""
.chip.pickr{color:var(--br);border-color:var(--br);gap:3px}.chips{padding-left:16px}
.vd{display:flex;gap:11px;border-radius:14px;padding:12px 14px;margin-top:12px;animation:up .4s .85s both}.vd .sd{font-size:12.5px;line-height:1.45;margin-top:2px}
.vd.ok{background:color-mix(in srgb,var(--ok) 13%,transparent);color:var(--ok)}.vd.no{background:color-mix(in srgb,var(--hot) 13%,transparent);color:var(--hot)}
.vd .sl{color:var(--tx)}.vd .ic{margin-top:1px}
.dlg{position:absolute;left:24px;right:24px;top:250px;background:var(--sf);border:1px solid var(--ln);border-radius:22px;padding:20px;animation:up .4s .5s both}
.dlg .st{font-size:17px;margin-bottom:8px}.dlg .sd{font-size:13.5px;line-height:1.5}.dbt{display:flex;justify-content:flex-end;gap:24px;margin-top:18px;font:600 14px Inter;color:var(--mu)}.dbt b{color:var(--hot)}
.sd .ic{vertical-align:-1px}
"""

SCREENS = [news_top(), news_latest(), reader(), sources(), remove(), add("Ars Technica", "arstechnica.com", D["Ars Technica"][:3], D["now"], True),
           add("TechCrunch", "techcrunch.com", TC["items"], TC["now"], False), foryou()]
(HERE / "main.html").write_text(
    f'<!doctype html><meta charset="utf-8"><title>Tech Updates sources v2</title><style>{CSS.replace("url(fonts/", "url(../redesign/fonts/")}</style>'
    '<h2 class="board">Code7 Tech Updates · Your sites, everywhere</h2><p class="sub">No My sites tab. Top, Latest, This week and For you come from the sites you follow. Real headlines from 25 Dec 2026.</p>'
    f'<div class="grid">{"".join(SCREENS)}</div><script>{m.JS}</script>'
)
print("ok", len(SCREENS))
