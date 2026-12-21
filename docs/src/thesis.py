"""AARIS PhD thesis (PDF). Needs data/eval_tflite.json. Run: python thesis.py"""
from common import Doc, build, BASE_CSS, list_html
from refs import Cite
import thesis_a
import thesis_b
import thesis_c

CSS = BASE_CSS + """
@page{size:A4;margin:25mm 25mm 25mm 30mm;
  @bottom-center{content:counter(page);font-family:Cambria,'Times New Roman',serif;font-size:10pt;}}
@page:first{@bottom-center{content:none;}}
body{font-family:Cambria,'Times New Roman','Microsoft YaHei',serif;font-size:11.5pt;line-height:1.55;color:#111;text-align:justify;hyphens:auto;}
h1{font-size:19pt;margin:0 0 16px;font-weight:bold;break-after:avoid;}
h1.newpage{break-before:page;}
h1 .num{margin-right:10px;}
h2{font-size:13.5pt;margin:18px 0 6px;break-after:avoid;}
h3{font-size:12pt;margin:12px 0 4px;font-style:italic;break-after:avoid;}
p{margin:0 0 9px;orphans:3;widows:3;}
ol,ul{margin:4px 0 10px 20px;padding-left:12px;}
li{margin-bottom:4px;}
ol.rq{list-style:none;margin-left:0;padding-left:0;}
figcaption,.tcap{font-family:Cambria,serif;}
table{font-family:Calibri,Arial,sans-serif;}
.title{height:240mm;display:flex;flex-direction:column;align-items:center;text-align:center;justify-content:space-between;padding-top:18mm;}
.title .tt1{font-size:21pt;font-weight:bold;line-height:1.3;}
.title .tt2{font-size:15pt;font-style:italic;}
.title .tt3,.title .tt4,.title .tt5,.title .tt6,.title .tt7{font-size:12pt;}
.toc{font-size:10.5pt;line-height:1.5;text-align:left;}
.ref{margin:0 0 6px;padding-left:24px;text-indent:-24px;text-align:left;font-size:10.5pt;line-height:1.4;}
"""


def body(pages):
    d = Doc()
    c = Cite("ay")
    ev = thesis_b.load_eval()
    thesis_a.front(d, c, pages)
    thesis_a  # chapters 1-5 are written inside front()
    thesis_b.chapters(d, c, ev)
    thesis_b.discussion(d, c, ev)
    d.h(1, "References", numbered=False, new_page=True)
    d.add(c.list_html())
    thesis_b.appendices(d, c)
    thesis_c.appendix_extra(d, c)
    html = "".join(d.parts)
    html = html.replace("%%TOP1%%", "%.1f %%" % (100 * ev["top1"]))
    html = html.replace("%%TOC%%", d.toc_html(pages, depth=2))
    html = html.replace("%%LOF%%", list_html(d.figs, pages, "List of figures", "Figure"))
    html = html.replace("%%LOT%%", list_html(d.tabs, pages, "List of tables", "Table"))
    return html


if __name__ == "__main__":
    build("AARIS_PhD_Thesis", "Design and Evaluation of an Offline Mobile Platform Combining AR, On-Device Deep Learning and GIS for Farm Decision Support", CSS, body)
