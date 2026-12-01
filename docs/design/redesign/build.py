#!/usr/bin/env python3
"""Tech Updates redesign mockups -> main.html (8 phone screens, ?only=N for one full-bleed screen)."""
import html
import pathlib

OUT = pathlib.Path(__file__).parent / "main.html"

# Real Hacker News front page (Algolia, 2026-11-30) so the copy is authentic.
STORIES = [
    ("Nvdriver is a clean-room, open-source Rust Linux kernel driver for Nvidia GPUs", "github.com", "rreyes1979", 828, 415, "15h", "hw"),
    ("Cryptanalytic result from Anthropic: paper title leaked", "twitter.com", "aklein", 534, 720, "12h", "sec"),
    ("I built an LLM where Gemini 4 wrote the initial weights as code", "weights-as-code.pages.dev", "umjunsik132", 491, 164, "14h", "ai"),
    ("Roc version 0.1.0, eight years in the making", "rtfeldman.com", "DrDeadCrash", 449, 119, "15h", "prog"),
    ("Uncovering Hidden TCP Throttling in the Linux Kernel", "cdn77.com", "josefinaspidlen", 331, 37, "14h", "prog"),
    ("Best Buy will officially sell physical media in stores again", "media4k.pages.dev", "kartik147", 227, 154, "4h", None),
    ("A Visual Guide to Agent Harnesses", "newsletter.maartengrootendorst.com", "mariuz", 201, 34, "11h", "ai"),
]
TOPICS = {"ai": "AI", "ml": "ML", "sec": "Security", "prog": "Programming", "hw": "Hardware", "space": "Space", "biz": "Startups"}

ICON = {
    "search": '<circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/>',
    "bookmark": '<path d="M6 4h12v17l-6-4-6 4z"/>',
    "news": '<path d="M4 5h13v14H6a2 2 0 0 1-2-2z"/><path d="M17 9h3v8a2 2 0 0 1-2 2"/><path d="M8 9h5M8 13h5"/>',
    "spark": '<path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z"/><path d="M19 16l.7 2 2 .7-2 .7-.7 2-.7-2-2-.7 2-.7z"/>',
    "library": '<path d="M5 4v16M10 4v16"/><path d="m14.5 5.5 4.5 14"/>',
    "settings": '<circle cx="12" cy="12" r="3"/><path d="M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M5.6 18.4l2.1-2.1M16.3 7.7l2.1-2.1"/>',
    "back": '<path d="M15 5l-7 7 7 7"/>',
    "share": '<circle cx="18" cy="5" r="2.5"/><circle cx="6" cy="12" r="2.5"/><circle cx="18" cy="19" r="2.5"/><path d="m8.2 10.8 7.6-4.5M8.2 13.2l7.6 4.5"/>',
    "chat": '<path d="M4 5h16v11H9l-5 4z"/>',
    "open": '<path d="M14 5h5v5M19 5l-8 8"/><path d="M18 14v5H5V6h5"/>',
    "check": '<path d="m5 12 5 5 9-10"/>',
    "close": '<path d="M6 6l12 12M18 6 6 18"/>',
    "chev": '<path d="m9 6 6 6-6 6"/>',
    "trash": '<path d="M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13"/>',
}


def icon(name, size=20, cls=""):
    return f'<svg class="ic {cls}" width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">{ICON[name]}</svg>'


def e(text):
    return html.escape(text)


def fav(domain):
    hue = sum(map(ord, domain)) * 37 % 360
    return f'<span class="fav" style="background:hsl({hue} 55% 46%)">{domain[0].upper()}</span>'


def tag(key):
    return f'<span class="tag t-{key}">{TOPICS[key]}</span>' if key else ""


def row(i, story, *, rank=True, saved=False, why=None, delay=0, extra_cls="", inner_cls=""):
    title, domain, author, pts, com, age, topic = story
    hot = " hot" if pts >= 300 else ""
    heat = min(100, round(pts / 828 * 100))
    rank_html = f'<div class="rank"><b>{i:02d}</b><i style="--h:{heat}%"></i></div>' if rank else ""
    why_html = f'<div class="why">↳ you read about <b>{why}</b></div>' if why else ""
    return f'''<div class="row{hot} {extra_cls}" style="--d:{delay}ms"><div class="rin {inner_cls}">{rank_html}
<div class="rb"><div class="src">{fav(domain)}<span>{e(domain)}</span>{tag(topic)}</div>
<div class="ti">{e(title)}</div>{why_html}
<div class="meta"><span class="pts">▲ {pts}</span><span>{icon("chat", 12)} {com}</span><span>{age}</span><span class="by">{e(author)}</span></div></div>
<div class="sv{' on' if saved else ''}">{icon("bookmark", 18)}</div></div></div>'''


def status():
    return '<div class="status"><span>9:41</span><span class="sr"><svg width="16" height="11" viewBox="0 0 16 11"><path d="M1 8h2v3H1zM5 6h2v5H5zM9 3h2v8H9zM13 0h2v11h-2z" fill="currentColor"/></svg><svg width="24" height="11" viewBox="0 0 24 11"><rect x=".5" y=".5" width="20" height="10" rx="3" fill="none" stroke="currentColor" opacity=".5"/><rect x="2" y="2" width="14" height="7" rx="1.5" fill="currentColor"/><rect x="22" y="3.5" width="2" height="4" rx="1" fill="currentColor" opacity=".5"/></svg></span></div>'


def nav(active):
    items = [("news", "News"), ("spark", "For you"), ("library", "Library"), ("settings", "Settings")]
    cells = "".join(
        f'<div class="ni{" on" if key == active else ""}"><span class="pill">{icon(key, 20)}</span>{label}</div>' for key, label in items
    )
    return f'<div class="nav">{cells}</div>'


def chips(active="All"):
    names = [("All", None), ("AI", "ai"), ("ML", "ml"), ("Security", "sec"), ("Programming", "prog"), ("Hardware", "hw")]
    return '<div class="chips">' + "".join(
        f'<span class="chip{" on" if n == active else ""}">{f"<i class=\'dot t-{k}\'></i>" if k else ""}{n}</span>' for n, k in names
    ) + "</div>"


def seg(items, active, cls=""):
    return f'<div class="seg {cls}" style="--n:{len(items)};--a:{active}"><i class="thumb"></i>' + "".join(
        f'<span class="{"on" if i == active else ""}">{t}</span>' for i, t in enumerate(items)
    ) + "</div>"


def topbar():
    return f'<div class="top"><div class="brand">code7<span>/updates</span></div><div class="grow"></div><span class="ib">{icon("search")}</span></div>'


def phone(body, caption, title, light=False):
    return f'''<section class="cell"><div class="phone{' light' if light else ''}">{status()}{body}</div>
<div class="cap"><b>{title}</b>{caption}</div></section>'''


def feed():
    rows = "".join(row(i + 1, s, delay=120 + i * 70, saved=(i == 4)) for i, s in enumerate(STORIES[:6]))
    body = f'''{topbar()}{seg(["Top", "Latest", "This week"], 0, "tabs")}{chips()}
<div class="list">{rows}</div>{nav("news")}'''
    return phone(body, "Rank and a heat bar scale with points; orange means 300+. Metadata is monospace so numbers line up down the list.", "1 · Feed")


def search():
    q = "linux"
    hits = [STORIES[0], STORIES[4]]
    rows = ""
    for i, s in enumerate(hits):
        r = row(i + 1, s, delay=700 + i * 90)
        rows += r.replace("Linux", "<mark>Linux</mark>")
    keys = "".join(
        '<div class="kr">' + pre + "".join(f"<i>{c}</i>" for c in line) + post + "</div>"
        for line, pre, post in (("qwertyuiop", "", ""), ("asdfghjkl", "", ""), ("zxcvbnm", '<i class="w2">⇧</i>', '<i class="w2">⌫</i>'))
    )
    body = f'''<div class="top"><span class="ib">{icon("back")}</span><div class="field"><span class="slash">/</span><span class="typed">{q}</span><i class="caret"></i><span class="clr">{icon("close", 14)}</span></div></div>
{chips("All")}
<div class="count"><b>2</b> results · last 7 days · sorted by points</div>
<div class="list">{rows}<div class="hintbar">Chips still apply: add <b>Security</b> to narrow <b>/linux</b>.</div></div>
<div class="kb">{keys}<div class="kr"><i class="w">?123</i><i class="sp"></i><i class="w go">Search</i></div></div>'''
    return phone(body, "Search replaces the title bar and keeps the same story row. Matches are highlighted, and one line says exactly what the query does.", "2 · Search")


def swipe():
    rows = row(1, STORIES[0], delay=0)
    rows += f'''<div class="swipe"><div class="under save">{icon("bookmark", 20)}<span>Read later</span></div>{row(2, STORIES[1], delay=0, inner_cls="slide-r")}</div>'''
    rows += row(3, STORIES[2], delay=0)
    rows += f'''<div class="swipe"><div class="under done"><span>Mark read</span>{icon("check", 20)}</div>{row(4, STORIES[3], delay=0, inner_cls="slide-l")}</div>'''
    rows += row(5, STORIES[4], delay=0, saved=True)
    body = f'''{topbar()}{seg(["Top", "Latest", "This week"], 0, "tabs")}{chips()}
<div class="list nofade">{rows}</div><div class="toast">{icon("bookmark", 16)}<span>Saved to Read later</span><b>Undo</b></div>{nav("news")}'''
    return phone(body, "Swipe right to save, left to mark read, with Undo. The library already works this way; the feed gets the same gestures.", "3 · Swipe actions")


def reader():
    body = f'''<div class="top"><span class="ib">{icon("back")}</span>{fav("cdn77.com")}<span class="dom">cdn77.com</span><div class="grow"></div><span class="ib">{icon("share")}</span></div>
<div class="prog"><i></i></div>
<article class="read">
<h1>Uncovering Hidden TCP Throttling in the Linux Kernel</h1>
<div class="byline"><span class="pts">▲ 331</span><span>josefinaspidlen</span><span>14h</span><span>12 min read</span></div>
<p>One day, a customer was complaining about slow download speeds from one of our edge servers. Since the internet is full of unpredictability, complaints like that occasionally happen, but this time, there were no error codes.</p>
<p>Maybe one of the kernel's TCP settings was misconfigured, the well-known <code>tcp_rmem</code>, <code>tcp_wmem</code>, or <code>tcp_mem</code>. Or perhaps something in the nginx configuration, like proxy buffering.</p>
<p>At this point, we had a pretty strange combination of symptoms. The problem was:</p>
<ul><li>Dynamic,</li><li>Self-healing,</li><li>Affected only nginx processes,</li><li>Appeared on cache-miss connections.</li></ul>
<h3>Going further down the rabbit hole</h3>
<p>Since only nginx seemed to be affected, we were suspicious of userspace. Maybe nginx was delaying its read syscalls. Maybe it wasn't reading enough bytes per call.</p>
</article>
<div class="dock"><span class="dk">{icon("bookmark", 18)}Save</span><span class="dk">{icon("chat", 18)}37</span><span class="dk main">{icon("open", 18)}cdn77.com</span></div>'''
    return phone(body, "A thin bar tracks how far you have read. Article headings are capped at one size, inline code gets a chip, and the three actions sit in one dock within thumb reach.", "4 · Reader")


def comment(depth, author, age, text, *, op=False, delay=0, cls="", collapsed=None):
    rails = "".join(f'<i class="rail r{d}"></i>' for d in range(1, depth + 1))
    badge = '<em class="op">OP</em>' if op else ""
    fold = f'<div class="fold">{icon("chev", 12)}{collapsed} replies hidden</div>' if collapsed else ""
    return f'''<div class="cm {cls}" style="--d:{delay}ms">{rails}<div class="cb"><div class="ch"><b class="c{depth}">{author}</b>{badge}<span>{age}</span></div><p>{text}</p>{fold}</div></div>'''


def comments():
    thread = [
        comment(1, "freedomben", "13h", "More of a meta comment, but I'm always grateful for these sort of network-related debugging blog posts.", delay=150),
        comment(2, "waschl", "12h", "Same here. Is there any good printed/printable resource on all of the state of the art protocol configurations?", delay=220),
        comment(3, "whilenot-dev", "11h", "Brendan Gregg's <a>Systems Performance</a> gives a nice overview on available diagnostic tools in linux (like <code>kprobe</code> mentioned in TFA).", delay=290),
        comment(1, "jeffbee", "13h", "One of the wrongest default parameters in Linux is the dirty page ratio. By default, if I recall correctly, it permits up to 20% of pages to be dirty.", delay=360, collapsed=4, cls="folding"),
        comment(1, "montjoy", "9h", "Lots of little gems in this article. Thank you for sharing.", delay=430),
    ]
    body = f'''<div class="top"><span class="ib">{icon("back")}</span><span class="dom">Discussion</span><div class="grow"></div><span class="ib">{icon("share")}</span></div>
<div class="chead"><div class="src">{fav("cdn77.com")}<span>cdn77.com</span>{tag("prog")}</div>
<div class="ti">Uncovering Hidden TCP Throttling in the Linux Kernel</div>
<div class="meta"><span class="pts">▲ 331</span><span>{icon("chat", 12)} 37</span><span>14h</span><span class="by">josefinaspidlen</span></div></div>
<div class="count"><b>37</b> comments · tap one to fold its replies</div>
<div class="thread">{"".join(thread)}</div>'''
    return phone(body, "Each nesting level has its own rail colour and the author name matches it. Tap to fold a branch; the count of hidden replies stays visible.", "5 · Discussion")


def foryou():
    picks = [
        (STORIES[4], "linux, kernel"),
        (STORIES[0], "rust, github.com"),
        (STORIES[3], "roc, languages"),
        (STORIES[6], "agents"),
    ]
    rows = "".join(row(i + 1, s, why=w, delay=500 + i * 80) for i, (s, w) in enumerate(picks))
    interests = "".join(f'<span class="chip sm">{t}</span>' for t in ["linux", "kernel", "rust", "nginx"])
    body = f'''{topbar()}
<div class="sig"><div class="ring"><svg viewBox="0 0 44 44"><circle cx="22" cy="22" r="18"/><circle class="arc" cx="22" cy="22" r="18"/></svg>{icon("check", 18)}</div>
<div class="sg"><div class="st">Ranking is on</div><div class="ss">Learned from <b>27</b> stories, on this phone only.</div></div><span class="reset">Reset</span>
<div class="ints">{interests}</div></div>
<div class="count"><b>12</b> picks ranked for you · updated 2m ago</div>
<div class="list">{rows}</div>{nav("spark")}'''
    return phone(body, "For you becomes its own tab. One compact panel shows what the on-device model has learned, and every pick says why it was chosen.", "6 · For you")


def library():
    rows = "".join(row(i + 1, s, rank=False, saved=True, delay=150 + i * 70) for i, s in enumerate([STORIES[4], STORIES[3], STORIES[0], STORIES[6], STORIES[2]]))
    body = f'''<div class="top"><div class="brand">Library</div><div class="grow"></div></div>
<div class="seg tabs" style="--n:2;--a:0"><i class="thumb"></i><span class="on">Read later <em>5</em></span><span>Read <em>12</em></span></div>
<div class="list">{rows}<div class="hintbar">Swipe right to mark read · left to remove</div></div>{nav("library")}'''
    return phone(body, "Light theme. The same row, without the rank, with counts on both tabs and the swipe gestures spelled out once.", "7 · Library", light=True)


def settings():
    body = f'''<div class="top"><div class="brand">Settings</div><div class="grow"></div></div>
<div class="set">
<div class="sh">Appearance</div>
<div class="card"><div class="sl">Theme</div>{seg(["System", "Light", "Dark"], 1)}
<div class="line"></div>
<div class="sw"><div><div class="sl">Dynamic colour</div><div class="sd">Use the wallpaper's colours</div></div><i class="switch"></i></div>
<div class="line"></div>
<div class="sl">Density <em class="new">new</em></div>{seg(["Comfortable", "Compact"], 1, "dens")}
<div class="mini"><div><b>01</b><span></span><span class="s"></span></div><div><b>02</b><span></span><span class="s"></span></div><div><b>03</b><span></span><span class="s"></span></div></div></div>
<div class="sh">For you</div>
<div class="card"><div class="sw"><div><div class="sl">Reset learning</div><div class="sd">Forget what For you has learned</div></div>{icon("chev", 16)}</div></div>
<div class="sh">About</div>
<div class="card"><div class="sw"><div class="sl">Source code</div>{icon("open", 16)}</div><div class="line"></div>
<div class="sw"><div class="sl">Privacy policy</div>{icon("open", 16)}</div></div>
<div class="ver">code7/updates · v1.0.0</div>
</div>{nav("settings")}'''
    return phone(body, "Grouped cards instead of a flat list. Density is a new setting: Compact fits about two more stories on screen.", "8 · Settings", light=True)


CSS = r'''
@font-face{font-family:Inter;src:url(fonts/inter.woff2);font-weight:100 900}
@font-face{font-family:JBM;src:url(fonts/jbmono.woff2);font-weight:100 800}
*{box-sizing:border-box;margin:0;padding:0}
body{background:#05060a;color:#cfd3dd;font-family:Inter,system-ui,sans-serif;padding:36px 28px}
h2.board{font:700 26px Inter;color:#fff;margin:0 0 4px 8px}
p.sub{color:#8b93a7;margin:0 0 28px 8px;font-size:14px}
.grid{display:grid;grid-template-columns:repeat(4,360px);gap:44px 60px;justify-content:center}
.cap{width:360px;margin-top:14px;font-size:13px;line-height:1.45;color:#8b93a7}.cap b{display:block;color:#fff;font-size:14px;margin-bottom:3px}
.phone{--bg:#0b0d12;--sf:#12151c;--sf2:#191d27;--ln:#232836;--tx:#e8eaf0;--mu:#9ba3b7;--ft:#737b91;--br:#8b85ff;--brc:#1e1a6b;--onbr:#020617;--hot:#fb923c;--ok:#2dd4bf;
 --r1:#818cf8;--r2:#2dd4bf;--r3:#fbbf24;--r4:#fb7185;--r5:#38bdf8;--r6:#a3e635;
 width:360px;height:760px;border-radius:34px;background:var(--bg);color:var(--tx);position:relative;overflow:hidden;box-shadow:0 0 0 1px #2a2f3d,0 30px 70px #000a;display:flex;flex-direction:column}
.phone.light{--bg:#f8fafc;--sf:#fff;--sf2:#f1f5f9;--ln:#e2e8f0;--tx:#0f172a;--mu:#55627a;--ft:#7a879c;--br:#4f46e5;--brc:#e0e7ff;--onbr:#f8fafc;--hot:#c2410c;--ok:#0d9488;
 --r1:#6366f1;--r2:#0d9488;--r3:#d97706;--r4:#e11d48;--r5:#0284c7;--r6:#65a30d;box-shadow:0 0 0 1px #cbd5e1,0 30px 70px #000a}
.ic{flex:none;vertical-align:-3px}
.status{height:30px;display:flex;justify-content:space-between;align-items:center;padding:6px 22px 0;font:600 12px Inter;flex:none}
.sr{display:flex;gap:6px;align-items:center}
.top{height:52px;display:flex;align-items:center;gap:8px;padding:0 10px 0 16px;flex:none}
.brand{font:800 20px Inter;letter-spacing:-.4px}.brand span{font:500 14px JBM;color:var(--br);margin-left:1px}
.grow{flex:1}.ib{width:36px;height:36px;display:grid;place-items:center;border-radius:12px;color:var(--mu)}
.dom{font:600 14px Inter}
.seg{position:relative;display:grid;grid-template-columns:repeat(var(--n),1fr);background:var(--sf2);border-radius:12px;padding:3px;margin:2px 16px 0;flex:none}
.seg span{position:relative;text-align:center;font:600 13px Inter;padding:8px 0;color:var(--mu);z-index:1}.seg span.on{color:var(--tx)}
.seg em{font:600 11px JBM;font-style:normal;color:var(--br);margin-left:4px}
.seg .thumb{position:absolute;top:3px;bottom:3px;left:3px;width:calc((100% - 6px)/var(--n));border-radius:9px;background:var(--sf);box-shadow:0 1px 3px #0004,0 0 0 1px var(--ln);transform:translateX(calc(var(--a)*100%));animation:thumb .7s .25s cubic-bezier(.3,1.3,.5,1) both}
@keyframes thumb{from{transform:translateX(calc((var(--n) - 1)*100%))}}
.chips{display:flex;gap:7px;padding:12px 16px 10px;overflow:hidden;flex:none;-webkit-mask-image:linear-gradient(90deg,#000 82%,transparent)}
.chip{display:inline-flex;align-items:center;gap:6px;white-space:nowrap;font:600 12px Inter;padding:6px 11px;border-radius:9px;border:1px solid var(--ln);color:var(--mu)}
.chip.on{background:var(--tx);color:var(--bg);border-color:var(--tx)}.chip.sm{font:500 11px JBM;padding:4px 8px;border-radius:7px;color:var(--tx);background:var(--sf2);border-color:transparent}
.dot{width:7px;height:7px;border-radius:50%;background:currentColor}
.t-ai{color:var(--r1)}.t-ml{color:var(--r5)}.t-sec{color:var(--r4)}.t-prog{color:var(--r2)}.t-hw{color:var(--r3)}.t-space{color:var(--r6)}.t-biz{color:var(--hot)}
.list{flex:1;overflow:hidden;border-top:1px solid var(--ln);-webkit-mask-image:linear-gradient(#000 calc(100% - 46px),transparent)}.list.nofade{-webkit-mask-image:none}
.row{border-bottom:1px solid var(--ln);background:var(--bg);animation:up .5s var(--d) cubic-bezier(.2,.8,.2,1) both}
.rin{display:flex;gap:10px;padding:11px 10px 11px 16px;background:var(--bg)}
@keyframes up{from{opacity:0;transform:translateY(14px)}}
.rank{width:22px;flex:none;display:flex;flex-direction:column;align-items:center;gap:6px;padding-top:2px}
.rank b{font:600 12px JBM;color:var(--ft)}.rank i{width:3px;height:34px;flex:none;border-radius:2px;background:var(--ln);position:relative;overflow:hidden}
.rank i:after{content:"";position:absolute;left:0;right:0;bottom:0;height:var(--h);background:var(--br);border-radius:2px;animation:grow .8s calc(var(--d) + .2s) both;transform-origin:bottom}
.hot .rank i:after{background:var(--hot)}.hot .rank b{color:var(--tx)}
@keyframes grow{from{transform:scaleY(0)}}
.rb{flex:1;min-width:0}
.src{display:flex;align-items:center;gap:6px;font:500 11px JBM;color:var(--mu);margin-bottom:4px}
.src>span:nth-child(2){overflow:hidden;text-overflow:ellipsis;white-space:nowrap;min-width:0}
.fav{width:15px;height:15px;border-radius:4px;display:inline-grid;place-items:center;font:700 9px Inter;color:#fff;flex:none}
.tag{font:600 10px JBM;padding:1px 6px;border-radius:5px;border:1px solid currentColor;margin-left:auto;flex:none;opacity:.95}
.ti{font:600 15px/1.32 Inter;letter-spacing:-.15px;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.ti mark{background:color-mix(in srgb,var(--br) 48%,transparent);color:inherit;border-radius:3px}
.meta{display:flex;gap:12px;align-items:center;font:500 11px JBM;color:var(--mu);margin-top:6px}
.pts{color:var(--tx);font-weight:600}.hot .pts,.chead .pts,.byline .pts{color:var(--hot)}
.by{margin-left:auto;color:var(--ft);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;min-width:0}
.sv{width:28px;flex:none;display:grid;place-items:start center;padding-top:2px;color:var(--ft)}.sv.on{color:var(--br)}.sv.on svg{fill:currentColor}
.why{font:500 11px JBM;color:var(--mu);margin-top:5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.why b{color:var(--br);font-weight:600}
.nav{height:66px;flex:none;display:grid;grid-template-columns:repeat(4,1fr);border-top:1px solid var(--ln);background:var(--sf);padding:7px 6px 0}
.ni{display:flex;flex-direction:column;align-items:center;gap:3px;font:600 10.5px Inter;color:var(--mu)}
.ni .pill{width:52px;height:28px;border-radius:14px;display:grid;place-items:center}
.ni{position:relative}.ni.on{color:var(--tx)}.ni.on .pill{color:var(--br)}.ni.on:before{content:"";position:absolute;top:-8px;left:50%;width:28px;height:3px;margin-left:-14px;border-radius:0 0 3px 3px;background:var(--br)}
.field{flex:1;height:38px;border-radius:11px;background:var(--sf2);border:1px solid var(--br);display:flex;align-items:center;padding:0 12px;font:500 15px JBM}
.slash{color:var(--br);margin-right:6px}.typed{overflow:hidden;white-space:nowrap;width:5ch;animation:type 1s .3s steps(5) both}
@keyframes type{from{width:0}}
.caret{width:2px;height:18px;background:var(--br);margin-left:1px;animation:blink 1s steps(2) infinite}@keyframes blink{50%{opacity:0}}
.count{font:500 11px JBM;color:var(--mu);padding:0 16px 10px;flex:none}.count b{color:var(--tx)}
.hintbar{font:500 12px Inter;color:var(--mu);padding:12px 16px;animation:up .5s 1s both}.hintbar b{font:600 11px JBM;color:var(--tx)}
.swipe{position:relative;overflow:hidden;border-bottom:1px solid var(--ln)}.swipe .row{border:0;animation:none}
.under{position:absolute;inset:0;display:flex;align-items:center;gap:8px;padding:0 20px;font:700 13px Inter;color:#fff}
.under.save{background:#4f46e5}.under.done{background:#0f766e;justify-content:flex-end}
.slide-r{animation:sr 1.1s 1s cubic-bezier(.2,.8,.2,1) both}.slide-l{animation:sl 1.1s 2.2s cubic-bezier(.2,.8,.2,1) both}
@keyframes sr{to{transform:translateX(132px)}}@keyframes sl{to{transform:translateX(-128px)}}
.toast{position:absolute;left:16px;right:16px;bottom:80px;background:var(--sf2);border:1px solid var(--ln);color:var(--tx);border-radius:14px;padding:12px 14px;font:500 13px Inter;display:flex;align-items:center;gap:9px;animation:up .5s 2.4s both;box-shadow:0 12px 30px #000a}.toast svg{color:var(--br);fill:currentColor}.toast b{margin-left:auto;color:var(--br);font:700 13px Inter}
.prog{height:3px;background:var(--ln);flex:none}.prog i{display:block;height:100%;width:14%;background:var(--br);animation:pw 1.6s .4s cubic-bezier(.2,.8,.2,1) both}@keyframes pw{from{width:0}}
.read{flex:1;overflow:hidden;padding:18px 20px 0;animation:up .6s .15s both;-webkit-mask-image:linear-gradient(#000 calc(100% - 128px),transparent calc(100% - 74px))}
.read h1{font:800 24px/1.18 Inter;letter-spacing:-.5px;margin-bottom:10px;text-wrap:balance}
.byline{display:flex;gap:12px;font:500 11px JBM;color:var(--mu);padding-bottom:14px;border-bottom:1px solid var(--ln);margin-bottom:14px}
.read p{font:400 15.5px/1.62 Inter;margin-bottom:12px;color:color-mix(in srgb,var(--tx) 90%,var(--bg))}
.read code,.cm code{font:500 12.5px JBM;background:var(--sf2);border:1px solid var(--ln);padding:0 4px;border-radius:5px;color:var(--r2)}
.read ul{list-style:none;margin:0 0 14px}.read li{font:400 15px/1.5 Inter;padding-left:18px;position:relative;margin-bottom:3px}
.read li:before{content:"";position:absolute;left:3px;top:9px;width:6px;height:6px;border-radius:2px;background:var(--br)}
.read h3{font:700 17px Inter;letter-spacing:-.2px;margin:18px 0 8px}
.dock{position:absolute;left:16px;right:16px;bottom:18px;height:52px;border-radius:18px;background:color-mix(in srgb,var(--sf2) 92%,transparent);border:1px solid var(--ln);display:flex;align-items:center;gap:6px;padding:6px;box-shadow:0 12px 30px #000a;backdrop-filter:blur(10px);animation:up .6s .7s both}
.dk{display:flex;align-items:center;gap:6px;font:600 13px Inter;padding:0 12px;height:40px;border-radius:13px;color:var(--tx)}
.dk.main{margin-left:auto;background:var(--br);color:var(--onbr)}
.chead{padding:4px 18px 14px;flex:none}.chead .ti{font-size:17px;-webkit-line-clamp:3}
.thread{flex:1;overflow:hidden;border-top:1px solid var(--ln);padding:6px 16px 0 12px;-webkit-mask-image:linear-gradient(#000 calc(100% - 60px),transparent)}
.cm{display:flex;gap:0;animation:up .5s var(--d) both}
.rail{width:14px;flex:none;position:relative}.rail:before{content:"";position:absolute;left:5px;top:0;bottom:0;width:2px;border-radius:1px;background:currentColor;opacity:.55}
.r1{color:var(--r1)}.r2{color:var(--r2)}.r3{color:var(--r3)}.r4{color:var(--r4)}
.cb{flex:1;padding:9px 0 9px 4px;min-width:0}
.ch{display:flex;align-items:center;gap:8px;font:500 11px JBM;color:var(--ft);margin-bottom:4px}
.ch b{font-weight:600}.c1{color:var(--r1)}.c2{color:var(--r2)}.c3{color:var(--r3)}
.op{font:700 9px JBM;font-style:normal;background:var(--br);color:var(--onbr);padding:1px 5px;border-radius:4px}
.cb p{font:400 13.5px/1.5 Inter;color:color-mix(in srgb,var(--tx) 88%,var(--bg))}.cb a{color:var(--br);text-decoration:underline}
.cb q{display:block;quotes:none;background:var(--sf2);border-radius:8px;padding:7px 10px;margin:6px 0;color:var(--mu)}
.fold{display:inline-flex;align-items:center;gap:5px;font:600 11px JBM;color:var(--r1);background:color-mix(in srgb,var(--r1) 14%,transparent);border-radius:7px;padding:4px 9px;margin-top:7px;animation:pop .5s 1.6s cubic-bezier(.3,1.5,.5,1) both}
@keyframes pop{from{opacity:0;transform:scale(.7)}}
.sig{margin:4px 16px 12px;border:1px solid var(--ln);border-radius:16px;background:linear-gradient(140deg,color-mix(in srgb,var(--br) 16%,var(--sf)),var(--sf) 60%);padding:14px;display:grid;grid-template-columns:auto 1fr auto;gap:12px;align-items:center;flex:none;animation:up .5s .1s both}
.ring{position:relative;width:48px;height:48px;display:grid;place-items:center}.ring svg{position:absolute;inset:0;transform:rotate(-90deg)}
.ring circle{fill:none;stroke:var(--ln);stroke-width:4}.ring .arc{stroke:var(--br);stroke-linecap:round;stroke-dasharray:113;stroke-dashoffset:0;animation:arc 1.2s .4s cubic-bezier(.2,.8,.2,1) both}
@keyframes arc{from{stroke-dashoffset:113}}.ring .ic{color:var(--br);position:relative}
.st{font:700 15px Inter}.ss{font:400 12px/1.4 Inter;color:var(--mu);margin-top:2px}.ss b{font:600 12px JBM;color:var(--tx)}
.reset{font:600 12px Inter;color:var(--br);align-self:start}
.ints{grid-column:1/-1;display:flex;flex-wrap:nowrap;overflow:hidden;gap:6px;align-items:center;padding-top:10px;border-top:1px solid var(--ln)}
.lab{font:600 10px JBM;text-transform:uppercase;letter-spacing:.8px;color:var(--ft);width:100%;margin-bottom:2px}
.set{flex:1;overflow:hidden;padding:0 16px}
.sh{font:600 10.5px JBM;text-transform:uppercase;letter-spacing:1px;color:var(--mu);margin:12px 2px 6px}
.card{background:var(--sf);border:1px solid var(--ln);border-radius:16px;padding:11px 14px;animation:up .5s .15s both}
.card .seg{margin:8px 0 2px}.sl{font:600 14px Inter}.sd{font:400 12px Inter;color:var(--mu);margin-top:1px}
.line{height:1px;background:var(--ln);margin:11px -14px}
.sw{display:flex;justify-content:space-between;align-items:center;color:var(--mu)}.sw .sl{color:var(--tx)}
.switch{width:44px;height:26px;border-radius:13px;background:var(--br);position:relative;flex:none}.switch:after{content:"";position:absolute;top:3px;right:3px;width:20px;height:20px;border-radius:50%;background:#fff}
.new{font:700 9px JBM;font-style:normal;text-transform:uppercase;background:var(--brc);color:var(--br);padding:2px 6px;border-radius:5px;margin-left:6px;vertical-align:1px}
.mini{margin-top:9px;border:1px solid var(--ln);border-radius:10px;overflow:hidden}
.mini div{display:grid;grid-template-columns:22px 1fr;gap:3px 8px;padding:6px 10px;border-bottom:1px solid var(--ln);animation:tight .8s 1s both}.mini div:last-child{border:0}
@keyframes tight{from{padding:12px 10px}}
.mini b{font:600 10px JBM;color:var(--mu);grid-row:span 2}.mini span{height:6px;border-radius:3px;background:var(--mu);opacity:.6}.mini .s{width:55%;height:4px}
.ver{font:500 11px JBM;color:var(--ft);text-align:center;margin-top:12px}
.clr{margin-left:auto;width:22px;height:22px;border-radius:50%;background:var(--ln);display:grid;place-items:center;color:var(--mu)}
.kb{flex:none;background:var(--sf);border-top:1px solid var(--ln);padding:8px 5px 14px;display:flex;flex-direction:column;gap:7px;animation:up .45s .1s both}
.kr{display:flex;justify-content:center;gap:5px}.kr i{font:500 15px Inter;font-style:normal;width:30px;height:38px;border-radius:7px;background:var(--sf2);display:grid;place-items:center;color:var(--tx)}
.kr .w2{width:42px;color:var(--mu)}.kr .w{width:62px;font:600 12px Inter;color:var(--mu)}.kr .sp{flex:1;max-width:190px}.kr .go{background:var(--br);color:var(--onbr);width:74px}
body.only{padding:0;background:#000;zoom:2}body.only h2,body.only p.sub,body.only .cap{display:none}
body.only .grid{display:block}body.only .cell{display:none}body.only .cell.show{display:block}body.only .phone{border-radius:0;box-shadow:none}
'''

JS = '''const p=new URLSearchParams(location.search).get("only");
if(p!==null){document.body.classList.add("only");document.querySelectorAll(".cell")[+p].classList.add("show")}'''

SCREENS = [feed(), search(), swipe(), reader(), comments(), foryou(), library(), settings()]
OUT.write_text(
    f'<!doctype html><meta charset="utf-8"><title>Tech Updates redesign</title><style>{CSS}</style>'
    f'<h2 class="board">Code7 Tech Updates · redesign</h2><p class="sub">Dark-first, monospace metadata, one story row used everywhere. Real Hacker News front page, 30 Nov 2026.</p>'
    f'<div class="grid">{"".join(SCREENS)}</div><script>{JS}</script>'
)
print("ok", len(SCREENS))
