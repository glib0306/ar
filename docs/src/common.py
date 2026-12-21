"""Shared helpers for the AARIS documents: HTML assembly, figures, tables, charts and PDF output.

Pages are written as HTML and printed by Microsoft Edge (headless). The table of contents gets its
page numbers in a second pass: the first PDF is searched with PyMuPDF for a hidden marker at each
heading, and the HTML is printed again with the numbers filled in.
"""
import html
import os
import re
import subprocess
import sys

import fitz  # PyMuPDF

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.dirname(HERE)
EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"


def esc(s):
    return html.escape(s, quote=False)


class Doc:
    """Collects headings (for the contents list), figures and tables, numbering them as they come."""

    def __init__(self, numbered=True, fig_word="Figure", tab_word="Table", per_chapter=True):
        self.parts = []
        self.toc = []          # (level, number, title, key)
        self.counters = [0, 0, 0]
        self.fig = 0
        self.tab = 0
        self.eq = 0
        self.numbered = numbered
        self.fig_word = fig_word
        self.tab_word = tab_word
        self.per_chapter = per_chapter
        self.chapter_prefix = ""
        self.figs = []   # (number, caption, key)
        self.tabs = []

    def add(self, s):
        self.parts.append(s)

    def p(self, *paras):
        for t in paras:
            self.parts.append("<p>%s</p>" % t)

    def next_fig(self, k=1):
        return "%s.%d" % (self.chapter_prefix, self.fig_in_ch + k) if (self.per_chapter and self.chapter_prefix) else str(self.fig + k)

    def next_tab(self, k=1):
        return "%s.%d" % (self.chapter_prefix, self.tab_in_ch + k) if (self.per_chapter and self.chapter_prefix) else str(self.tab + k)

    def h(self, level, title, numbered=None, new_page=False, toc=True, prefix=None):
        numbered = self.numbered if numbered is None else numbered
        if prefix is not None and level == 1:
            self.chapter_prefix = prefix
            self.fig_in_ch = self.tab_in_ch = self.eq_in_ch = 0
        num = ""
        if numbered:
            self.counters[level - 1] += 1
            for i in range(level, 3):
                self.counters[i] = 0
            num = ".".join(str(c) for c in self.counters[:level])
            if level == 1:
                self.chapter_prefix = num
                self.fig_in_ch = 0
                self.tab_in_ch = 0
                self.eq_in_ch = 0
        key = "h%d" % len(self.toc)
        if toc:
            self.toc.append((level, num, title, key))
        cls = ' class="newpage"' if new_page else ""
        marker = '<span class="mk">@@%s@@</span>' % key if toc else ""
        label = ('<span class="num">%s</span> ' % num) if num else ""
        self.parts.append('<h%d id="%s"%s>%s%s%s</h%d>' % (level, key, cls, marker, label, title, level))

    def _fig_no(self):
        self.fig += 1
        if self.per_chapter and self.chapter_prefix:
            self.fig_in_ch += 1
            return "%s.%d" % (self.chapter_prefix, self.fig_in_ch)
        return str(self.fig)

    def _tab_no(self):
        self.tab += 1
        if self.per_chapter and self.chapter_prefix:
            self.tab_in_ch += 1
            return "%s.%d" % (self.chapter_prefix, self.tab_in_ch)
        return str(self.tab)

    def eqn(self, body):
        """Display equation (HTML) with a right-aligned number. Returns the number."""
        self.eq += 1
        n = "%s.%d" % (self.chapter_prefix, self.eq_in_ch + 1) if (self.per_chapter and self.chapter_prefix) else str(self.eq)
        if self.per_chapter and self.chapter_prefix:
            self.eq_in_ch += 1
        self.parts.append('<div class="eq"><span class="eqb">%s</span><span class="eqn">(%s)</span></div>' % (body, n))
        return n

    def figure(self, inner, caption, cls=""):
        n = self._fig_no()
        key = "f%d" % self.fig
        self.figs.append((n, caption, key))
        self.parts.append('<figure class="%s">%s<figcaption><span class="mk">@@%s@@</span><b>%s %s.</b> %s</figcaption></figure>' % (cls, inner, key, self.fig_word, n, caption))
        return n

    def shots(self, items, caption, width=150):
        """A row of phone screenshots: items = [(file, label)]."""
        cells = "".join('<div class="shot"><img src="img/%s.jpg" style="width:%dpx"><div class="sl">%s</div></div>' % (f, width, l) for f, l in items)
        return self.figure('<div class="shots">%s</div>' % cells, caption)

    def table(self, head, rows, caption, widths=None, cls="", note=None):
        n = self._tab_no()
        key = "t%d" % self.tab
        self.tabs.append((n, caption, key))
        cols = ""
        if widths:
            cols = "<colgroup>%s</colgroup>" % "".join('<col style="width:%s">' % w for w in widths)
        th = "".join("<th>%s</th>" % c for c in head)
        body = "".join("<tr>%s</tr>" % "".join("<td>%s</td>" % c for c in r) for r in rows)
        foot = '<div class="tnote">%s</div>' % note if note else ""
        self.parts.append('<div class="tablewrap %s"><div class="tcap"><span class="mk">@@%s@@</span><b>%s %s.</b> %s</div><table>%s<thead><tr>%s</tr></thead><tbody>%s</tbody></table>%s</div>'
                          % (cls, key, self.tab_word, n, caption, cols, th, body, foot))
        return n

    def toc_html(self, pages=None, depth=2, title="Contents"):
        rows = []
        for level, num, t, key in self.toc:
            if level > depth:
                continue
            pg = pages.get(key, "") if pages else "00"
            rows.append('<div class="toc%d"><span class="tn">%s</span><span class="tt">%s</span><span class="dots"></span><span class="tp">%s</span></div>'
                        % (level, num, re.sub("<[^>]+>", "", t), pg))
        return '<div class="toc"><h1 class="nonum">%s</h1>%s</div>' % (title, "".join(rows))


def list_html(entries, pages, title, word):
    rows = []
    for n, cap, key in entries:
        first = re.sub("<[^>]+>", "", cap).split(". ")[0].rstrip(".")
        pg = pages.get(key, "") if pages else "00"
        rows.append('<div class="toc2" style="margin-left:0"><span class="tn" style="min-width:52px">%s</span><span class="tt">%s</span><span class="dots"></span><span class="tp">%s</span></div>' % (n, first, pg))
    return '<div class="toc"><h1 class="nonum">%s</h1>%s</div>' % (title, "".join(rows))


def bar_chart(data, width=620, bar_h=13, gap=4, label_w=250, max_v=1.0, fmt="{:.1%}", color="#2e7d32", low=None, low_color="#c62828", axis_ticks=(0, 0.25, 0.5, 0.75, 1.0)):
    """Horizontal bar chart as inline SVG. data = [(label, value)]."""
    plot_w = width - label_w - 60
    h = len(data) * (bar_h + gap) + 30
    out = ['<svg class="chart" width="%d" height="%d" viewBox="0 0 %d %d" xmlns="http://www.w3.org/2000/svg" font-family="Calibri, Arial" font-size="10">' % (width, h, width, h)]
    for t in axis_ticks:
        x = label_w + plot_w * t / max_v
        out.append('<line x1="%.1f" y1="0" x2="%.1f" y2="%d" stroke="#ddd" stroke-width="0.6"/>' % (x, x, h - 22))
        out.append('<text x="%.1f" y="%d" text-anchor="middle" fill="#555">%s</text>' % (x, h - 8, fmt.format(t) if isinstance(t, float) else t))
    for i, (lab, v) in enumerate(data):
        y = i * (bar_h + gap) + 2
        c = low_color if (low is not None and v < low) else color
        out.append('<text x="%d" y="%.1f" text-anchor="end" fill="#222">%s</text>' % (label_w - 6, y + bar_h - 3, esc(lab)))
        out.append('<rect x="%d" y="%d" width="%.1f" height="%d" fill="%s"/>' % (label_w, y, plot_w * v / max_v, bar_h, c))
        out.append('<text x="%.1f" y="%.1f" fill="#222">%s</text>' % (label_w + plot_w * v / max_v + 4, y + bar_h - 3, fmt.format(v)))
    out.append("</svg>")
    return "".join(out)


def page(title, css, body, lang="en"):
    return """<!DOCTYPE html><html lang="%s"><head><meta charset="utf-8"><title>%s</title><style>%s</style></head><body>%s</body></html>""" % (lang, esc(title), css, body)


def print_pdf(html_path, pdf_path):
    if os.path.exists(pdf_path):
        os.remove(pdf_path)
    cmd = [EDGE, "--headless=new", "--disable-gpu", "--no-pdf-header-footer", "--run-all-compositor-stages-before-draw",
           "--virtual-time-budget=5000", "--print-to-pdf=" + pdf_path, "file:///" + html_path.replace("\\", "/")]
    subprocess.run(cmd, check=True, capture_output=True, timeout=300)
    if not os.path.exists(pdf_path):
        raise SystemExit("Edge did not write " + pdf_path)


def find_markers(pdf_path):
    pages = {}
    with fitz.open(pdf_path) as d:
        for i, pg in enumerate(d):
            for m in re.findall(r"@@([hft]\d+)@@", pg.get_text()):
                pages.setdefault(m, i + 1)
    return pages


def build(name, title, css, make_body, offset=0):
    """make_body(pages) returns the HTML body; pages maps heading keys to page numbers (None on pass 1).
    offset is subtracted from physical page numbers (for unnumbered front pages)."""
    html_path = os.path.join(HERE, name + ".html")
    pdf_path = os.path.join(OUT, name + ".pdf")
    tmp_pdf = os.path.join(HERE, name + ".pass1.pdf")
    body = make_body(None)
    open(html_path, "w", encoding="utf-8").write(page(title, css, body))
    print_pdf(html_path, tmp_pdf)
    found = find_markers(tmp_pdf)
    pages = {k: str(v - offset) for k, v in found.items()}
    body = make_body(pages)
    open(html_path, "w", encoding="utf-8").write(page(title, css, body))
    print_pdf(html_path, tmp_pdf)
    again = find_markers(tmp_pdf)
    if again != found:   # the filled-in numbers moved a heading: one more pass
        pages = {k: str(v - offset) for k, v in again.items()}
        body = make_body(pages)
        open(html_path, "w", encoding="utf-8").write(page(title, css, body))
    # final print with the markers hidden from text extraction (removed)
    final_html = re.sub(r'<span class="mk">@@[hft]\d+@@</span>', "", open(html_path, encoding="utf-8").read())
    open(html_path, "w", encoding="utf-8").write(final_html)
    print_pdf(html_path, pdf_path)
    os.remove(tmp_pdf)
    with fitz.open(pdf_path) as d:
        d.set_metadata({"title": title, "author": "", "subject": "AARIS", "creator": "AARIS documentation build", "producer": ""})
        d.saveIncr()
        n = d.page_count
    print(name, n, "pages ->", pdf_path)
    return pdf_path


BASE_CSS = """
.mk{font-size:1px;color:#fff;}
img{max-width:100%;}
figure{margin:10px 0 14px;text-align:center;break-inside:avoid;}
figcaption{font-size:9pt;color:#333;margin-top:5px;text-align:left;line-height:1.35;}
.shots{display:flex;justify-content:center;gap:10px;flex-wrap:wrap;}
.shot{text-align:center;}
.shot img{border:1px solid #9aa;border-radius:6px;}
.sl{font-size:8pt;color:#444;margin-top:2px;}
.tablewrap{margin:10px 0 14px;break-inside:avoid;}
.tablewrap.long{break-inside:auto;}
.tcap{font-size:9pt;margin-bottom:4px;}
table{border-collapse:collapse;width:100%;font-size:8.8pt;line-height:1.3;}
th{background:#e8f0e8;text-align:left;border-top:1.2px solid #333;border-bottom:0.8px solid #333;padding:3px 5px;}
td{padding:2.5px 5px;border-bottom:0.5px solid #ccc;vertical-align:top;}
tbody tr:last-child td{border-bottom:1.2px solid #333;}
.tnote{font-size:8pt;color:#444;margin-top:3px;}
.eq{display:flex;align-items:center;margin:8px 0;break-inside:avoid;}
.eqb{flex:1;text-align:center;font-family:'Cambria Math',Cambria,serif;font-size:11pt;}
.eqn{width:50px;text-align:right;}
code,.mono{font-family:Consolas,monospace;font-size:0.88em;}
pre{font-family:Consolas,monospace;font-size:8pt;background:#f5f7f5;border:0.5px solid #cdd;padding:6px 8px;white-space:pre-wrap;break-inside:avoid;}
.toc .toc1,.toc .toc2,.toc .toc3{display:flex;align-items:baseline;}
.toc .toc1{font-weight:bold;margin-top:6px;}
.toc .toc2{margin-left:22px;}
.toc .toc3{margin-left:44px;font-size:0.95em;}
.toc .tn{min-width:34px;}
.toc .dots{flex:1;border-bottom:1px dotted #888;margin:0 4px;transform:translateY(-3px);}
.newpage{break-before:page;}
.box{border:0.8px solid #7a9;background:#f3f8f3;padding:6px 10px;margin:10px 0;break-inside:avoid;}
.warn{border:0.8px solid #c90;background:#fff8e6;padding:6px 10px;margin:10px 0;break-inside:avoid;}
"""
