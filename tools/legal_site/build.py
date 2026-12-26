#!/usr/bin/env python3
"""Страницы сайта из docs/legal/*.md. Запуск: python3 tools/legal_site/build.py <каталог simaklaw.github.io>"""
import html, pathlib, re, sys

SITE = "https://simaklaw.github.io"
SLUG = "detskaya-ploshchadka"
PAGES = [  # файл, раздел сайта, заголовок, индексировать
    ("PRIVACY_POLICY.md", "privacy", "Политика конфиденциальности", True),
    ("LICENSE_AGREEMENT.md", "terms", "Лицензионное соглашение", True),
    ("OFFER.md", "offer", "Публичная оферта", False),
    ("PAYMENT_AND_REFUND.md", "payment", "Оплата и возврат", False),
]


def inline(t):
    t = html.escape(t, quote=False)
    t = re.sub(r"\[([^\]]+)\]\((https://[^)]+)\)", r'<a href="\2" rel="noopener noreferrer">\1</a>', t)
    t = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", t)
    return re.sub(r"`(.+?)`", r"<code>\1</code>", t)


def body(md):
    out, para, items, rows = [], [], [], []

    def flush():
        if para:
            out.append("<p>%s</p>" % inline(" ".join(para)))
        if items:
            out.append("<ul>%s</ul>" % "".join("<li>%s</li>" % inline(i) for i in items))
        if rows:
            cells = [[c.strip() for c in r.strip("|").split("|")] for r in rows]
            head = "".join('<th scope="col">%s</th>' % inline(c) for c in cells[0])
            rest = "".join("<tr>%s</tr>" % "".join("<td>%s</td>" % inline(c) for c in r) for r in cells[2:])
            out.append('<div class="table-wrap"><table><thead><tr>%s</tr></thead><tbody>%s</tbody></table></div>' % (head, rest))
        para.clear(), items.clear(), rows.clear()

    for line in md.splitlines():
        line = line.strip()
        if not line:
            flush()
        elif line.startswith("#"):
            flush()
            level = len(line) - len(line.lstrip("#"))
            out.append("<h%d>%s</h%d>" % (level, inline(line[level:].strip()), level))
        elif line.startswith("|"):
            if para or items:
                flush()
            rows.append(line)
        elif line.startswith("- "):
            if para or rows:
                flush()
            items.append(line[2:])
        else:
            if items or rows:
                flush()
            para.append(line)
    flush()
    return "\n".join(out)


def page(md, section, title, index):
    lines = md.splitlines()[1:]  # заголовок задаётся здесь
    text = "\n".join(lines).strip()
    meta = re.match(r"(Редакция от [^\n]*?г\.)\s*(.*)", text)
    date, lead = meta.group(1), ""
    first, _, rest = text[meta.end(1):].lstrip().partition("\n\n")
    lead, text = first.strip(), rest
    full = "%s — Детская площадка" % title
    robots = "index,follow" if index else "noindex"
    return f"""<!DOCTYPE html>
<html lang="ru">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'self' 'sha256-qOhFsq0QMV2REqNwk5hGH5bZE9SkX6gt6yeyKdYPv+U='; style-src 'self'; style-src-attr 'unsafe-inline'; img-src 'self' data:; font-src 'self'; manifest-src 'self'; connect-src 'none'; form-action 'none'; base-uri 'none'">
<meta name="referrer" content="strict-origin-when-cross-origin">
<meta name="robots" content="{robots}">
<title>{full}</title>
<meta name="description" content="{title} приложения «Детская площадка» для Android.">
<link rel="canonical" href="{SITE}/{section}/{SLUG}/">
<link rel="icon" href="/assets/img/favicon.svg" type="image/svg+xml">
<link rel="stylesheet" href="/assets/css/style.css?v=20261226a">
<script>document.documentElement.classList.add("js")</script>
<meta name="theme-color" content="#FFF9F2">
</head>
<body>
<a class="skip" href="#main">Перейти к содержимому</a>
<header class="header"><div class="pill"><a class="brand" href="/">Simaklaw studio</a><button class="menu-btn" type="button" aria-expanded="false" aria-controls="site-menu" aria-label="Открыть меню"><span></span><span></span></button><nav aria-label="Основная навигация"><ul class="nav-panel" id="site-menu"><li><a href="/#apps">Приложения</a></li><li><a href="/privacy/{SLUG}/">Политика</a></li><li><a href="/terms/{SLUG}/">Соглашение</a></li><li><a href="/#contacts">Контакты</a></li></ul></nav></div></header>
<main id="main">
<article class="doc wrap">
<header class="doc__head">
<h1>{title} «Детская площадка»</h1>
<p class="doc__meta">{date}</p>
<p class="doc__lead">{inline(lead)}</p>
</header>
{body(text)}
</article>
</main>
<footer class="footer wrap"><p>© 2026 Simaklaw studio. Самозанятый, Симаков Владислав Юрьевич, ИНН 253202682567</p></footer>
<script src="/assets/js/site.js?v=20261210a" defer></script>
</body>
</html>
"""


def main():
    root = pathlib.Path(__file__).resolve().parents[2] / "docs" / "legal"
    site = pathlib.Path(sys.argv[1])
    for name, section, title, index in PAGES:
        target = site / section / SLUG / "index.html"
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(page((root / name).read_text(encoding="utf-8"), section, title, index), encoding="utf-8")
        print(target)


main()
