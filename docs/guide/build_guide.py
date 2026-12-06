"""Builds the BMS Companion user guide PDF from docs/guide/chapters/*.md.

    python docs/guide/build_guide.py [--out <file.pdf>]

Needs Python 3.10+ with reportlab and pymupdf (pip install reportlab pymupdf) and the Windows fonts Calibri,
Consolas and Segoe UI Symbol. The version and the Falcon BMS version are read from AppVersion.kt, so the title page,
the running footer and the file name follow each release. See README.md beside this file.

Chapter markup (a small subset of Markdown):
  # Title {#anchor}          chapter (numbered)       ## / ###   section / subsection (### unnumbered)
  [[Label]]                  an on-screen label, drawn as a chip
  `path`                     a file, folder or typed value
  **bold**  *italic*
  > TIP: / NOTE: / CAUTION: / WRITES:   a coloured box (green, blue, amber, red)
  ![Caption](images/x.jpg)   a picture with its caption (skipped with a warning when the file is missing)
  1. step   - bullet          | table | rows |   ``` code ```
  {{ref:anchor}} -> "section 3.4" (a link)   {{chap:anchor}} -> "3"   {{version}}  {{bms}}
"""
import argparse
import glob
import os
import re
import sys

from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER, TA_LEFT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import mm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import (BaseDocTemplate, CondPageBreak, Flowable, Frame, Image, KeepTogether,
                                NextPageTemplate, PageBreak, PageTemplate, Paragraph, Preformatted, Spacer, Table,
                                TableStyle)
from reportlab.platypus.tableofcontents import TableOfContents

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, "..", ".."))
FONTS = os.environ.get("WINDIR", "C:/Windows") + "/Fonts/"

# ---------------------------------------------------------------- version
def read_version():
    src = open(os.path.join(REPO, "app/src/main/java/com/bmscompanion/app/AppVersion.kt"), encoding="utf-8").read()
    name = re.search(r'const val NAME = "([^"]+)"', src).group(1)
    bms = re.search(r'const val BMS = "([^"]+)"', src).group(1)
    return name, bms

VERSION, BMS = read_version()

# ---------------------------------------------------------------- look
pdfmetrics.registerFont(TTFont("Body", FONTS + "calibri.ttf"))
pdfmetrics.registerFont(TTFont("Body-B", FONTS + "calibrib.ttf"))
pdfmetrics.registerFont(TTFont("Body-I", FONTS + "calibrii.ttf"))
pdfmetrics.registerFont(TTFont("Body-BI", FONTS + "calibriz.ttf"))
pdfmetrics.registerFont(TTFont("Mono", FONTS + "consola.ttf"))
pdfmetrics.registerFont(TTFont("Mono-B", FONTS + "consolab.ttf"))
pdfmetrics.registerFont(TTFont("Sym", FONTS + "seguisym.ttf"))
pdfmetrics.registerFontFamily("Body", normal="Body", bold="Body-B", italic="Body-I", boldItalic="Body-BI")
pdfmetrics.registerFontFamily("Mono", normal="Mono", bold="Mono-B", italic="Mono", boldItalic="Mono-B")
SYMBOL_CHARS = "\u22ef\u2630\u2713\u26f6"  # glyphs Calibri lacks

INK = colors.HexColor("#1E2A36")
ACCENT = colors.HexColor("#1F5C99")
ACCENT_DARK = colors.HexColor("#143D66")
AMBER = colors.HexColor("#C77700")
RULE = colors.HexColor("#C9D3DD")
TABLE_HEAD = colors.HexColor("#E3EBF3")
TABLE_ALT = colors.HexColor("#F6F8FA")
CHIP_BG = "#E6EEF8"
CHIP_INK = "#14467A"
CODE_INK = "#5A3E1B"

BOXES = {  # kind: (label, background, border, ink)
    "TIP": ("Tip", "#E9F6EC", "#2E8B47", "#1D5E30"),
    "NOTE": ("Note", "#E8F1FB", "#2F6FB3", "#1C4877"),
    "CAUTION": ("Caution", "#FFF4E0", "#D98A00", "#7A4D00"),
    "WRITES": ("Important: writes to BMS files", "#FDECEC", "#C62828", "#8A1C1C"),
}

PAGE_W, PAGE_H = A4
MARGIN_L = MARGIN_R = 20 * mm
MARGIN_T = 24 * mm
MARGIN_B = 20 * mm
FRAME_W = PAGE_W - MARGIN_L - MARGIN_R

def style(name, **kw):
    base = dict(fontName="Body", fontSize=10.5, leading=14.2, textColor=INK, spaceAfter=5)
    base.update(kw)
    return ParagraphStyle(name, **base)

S = {
    "body": style("body"),
    "cell": style("cell", fontSize=9.3, leading=12, spaceAfter=0),
    "cellhead": style("cellhead", fontName="Body-B", fontSize=9.3, leading=12, spaceAfter=0, textColor=ACCENT_DARK),
    "h1": style("h1", fontName="Body-B", fontSize=24, leading=29, textColor=ACCENT_DARK, spaceAfter=10, spaceBefore=0),
    "h2": style("h2", fontName="Body-B", fontSize=15, leading=19, textColor=ACCENT, spaceBefore=12, spaceAfter=6),
    "h3": style("h3", fontName="Body-B", fontSize=12, leading=15.5, textColor=INK, spaceBefore=9, spaceAfter=4),
    "caption": style("caption", fontName="Body-I", fontSize=9, leading=11.5, textColor=colors.HexColor("#56606B"),
                     alignment=TA_CENTER, spaceBefore=3, spaceAfter=10),
    "box": style("box", fontSize=10, leading=13.5, spaceAfter=0),
    "list": style("list", spaceAfter=3),
    "code": style("code", fontName="Mono", fontSize=9, leading=12, textColor=colors.HexColor("#2B2B2B")),
    "toc0": style("toc0", fontName="Body-B", fontSize=11.5, leading=14.5, spaceBefore=4, spaceAfter=0),
    "toc1": style("toc1", fontSize=9.8, leading=12, leftIndent=16, spaceAfter=0),
    "index": style("index", fontSize=9.5, leading=12.4, spaceAfter=0, leftIndent=10, firstLineIndent=-10),
    "indexletter": style("indexletter", fontName="Body-B", fontSize=12, leading=15, textColor=ACCENT, spaceBefore=6,
                         spaceAfter=2),
}

# ---------------------------------------------------------------- inline markup
def esc(t):
    return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

def symbols(t):
    return re.sub("([%s])" % SYMBOL_CHARS, r'<font name="Sym">\1</font>', t)

def chip(label):
    if len(label) <= 26:  # short labels never break across lines
        label = label.replace(" ", "&#160;")
    return ('<font name="Mono-B" size="8.6" color="%s" backColor="%s">&#160;%s&#160;</font>'
            % (CHIP_INK, CHIP_BG, label))

class Refs:
    sections = {}   # anchor -> (number string, key)
    chapters = {}   # anchor -> chapter number

def inline(text):
    t = text.replace("{{version}}", VERSION).replace("{{bms}}", BMS)
    t = esc(t)
    codes, chips = [], []
    t = re.sub(r"`([^`]+)`", lambda m: codes.append(m.group(1)) or "\x00C%d\x00" % (len(codes) - 1), t)
    t = re.sub(r"\[\[(.+?)\]\]", lambda m: chips.append(m.group(1)) or "\x00K%d\x00" % (len(chips) - 1), t)
    t = re.sub(r"\*\*(.+?)\*\*", r"<b>\1</b>", t)
    t = re.sub(r"(?<![\w*])\*(?!\s)(.+?)(?<!\s)\*(?![\w*])", r"<i>\1</i>", t)

    def ref(m):
        a = m.group(1)
        if a not in Refs.sections:
            print("warning: unknown ref", a); return "?"
        num, key = Refs.sections[a]
        return '<a href="#%s" color="#1F5C99">section %s</a>' % (key, num)
    t = re.sub(r"\{\{ref:([\w-]+)\}\}", ref, t)
    t = re.sub(r"\{\{chap:([\w-]+)\}\}", lambda m: str(Refs.chapters.get(m.group(1), "?")), t)
    t = re.sub(r"\x00C(\d+)\x00", lambda m: '<font name="Mono" size="9" color="%s">%s</font>'
               % (CODE_INK, codes[int(m.group(1))]), t)
    t = re.sub(r"\x00K(\d+)\x00", lambda m: chip(chips[int(m.group(1))]), t)
    return symbols(t)

# ---------------------------------------------------------------- flowables
class Heading(Paragraph):
    def __init__(self, text, level, number, key, plain):
        self.level, self.number, self.key, self.plain = level, number, key, plain
        st = {0: S["h1"], 1: S["h2"], 2: S["h3"]}[level]
        shown = ("%s&#160;&#160;%s" % (number, text)) if number else text
        if level == 0 and number:
            shown = '<font color="#7FA3C8" size="15">Chapter %s</font><br/>%s' % (number, text)
        Paragraph.__init__(self, shown, st)

class ChapterRule(Flowable):
    def wrap(self, w, h):
        self.w = w; return w, 8
    def draw(self):
        self.canv.setStrokeColor(AMBER); self.canv.setLineWidth(2.2)
        self.canv.line(0, 5, 46 * mm, 5)

def callout(kind, text):
    label, bg, border, ink = BOXES[kind]
    p = Paragraph('<font name="Body-B" color="%s">%s.</font> %s' % (ink, label, inline(text)), S["box"])
    t = Table([[p]], colWidths=[FRAME_W])
    t.setStyle(TableStyle([
        ("BACKGROUND", (0, 0), (-1, -1), colors.HexColor(bg)),
        ("LINEBEFORE", (0, 0), (0, -1), 3.2, colors.HexColor(border)),
        ("BOX", (0, 0), (-1, -1), 0.4, colors.HexColor(border)),
        ("LEFTPADDING", (0, 0), (-1, -1), 9), ("RIGHTPADDING", (0, 0), (-1, -1), 8),
        ("TOPPADDING", (0, 0), (-1, -1), 6), ("BOTTOMPADDING", (0, 0), (-1, -1), 7),
    ]))
    return [Spacer(1, 3), t, Spacer(1, 7)]

def picture(path, caption, missing):
    full = os.path.join(HERE, path)
    if not os.path.exists(full):
        missing.append(path); return []
    img = Image(full)
    iw, ih = img.imageWidth, img.imageHeight
    max_w, max_h = FRAME_W, 118 * mm
    if iw < ih:  # a phone or a tall page: narrower
        max_w = min(FRAME_W, 70 * mm); max_h = 125 * mm
    scale = min(max_w / iw, max_h / ih)
    img.drawWidth, img.drawHeight = iw * scale, ih * scale
    frame = Table([[img]], colWidths=[img.drawWidth + 2])
    frame.setStyle(TableStyle([("BOX", (0, 0), (-1, -1), 0.6, RULE),
                               ("LEFTPADDING", (0, 0), (-1, -1), 1), ("RIGHTPADDING", (0, 0), (-1, -1), 1),
                               ("TOPPADDING", (0, 0), (-1, -1), 1), ("BOTTOMPADDING", (0, 0), (-1, -1), 1)]))
    return [KeepTogether([Spacer(1, 4), frame, Paragraph(inline(caption), S["caption"])])]

def table(rows):
    cells = [[c.strip() for c in r.strip().strip("|").split("|")] for r in rows]
    cells = [r for r in cells if not all(re.fullmatch(r":?-{2,}:?", c) for c in r)]
    n = max(len(r) for r in cells)
    cells = [r + [""] * (n - len(r)) for r in cells]
    # column widths from the longest words and the text lengths, the first column kept compact
    plain = [[re.sub(r"\[\[|\]\]|\*\*|`", "", c) for c in r] for r in cells]
    lens = [max(len(r[i]) for r in plain) for i in range(n)]
    words = [max((len(w) for r in plain for w in r[i].split()), default=4) for i in range(n)]
    want = [max(min(l, 60), w * 1.15, 6) for l, w in zip(lens, words)]
    total = sum(want)
    widths = [FRAME_W * w / total for w in want]
    floor = 22 * mm
    for i in range(n):
        if widths[i] < floor and lens[i] > 8:
            widths[i] = floor
    widths = [w * FRAME_W / sum(widths) for w in widths]
    data = [[Paragraph(inline(c), S["cellhead"] if ri == 0 else S["cell"]) for c in r] for ri, r in enumerate(cells)]
    t = Table(data, colWidths=widths, repeatRows=1, hAlign="LEFT")
    st = [("BACKGROUND", (0, 0), (-1, 0), TABLE_HEAD),
          ("LINEBELOW", (0, 0), (-1, 0), 0.9, ACCENT),
          ("LINEBELOW", (0, 1), (-1, -1), 0.35, RULE),
          ("VALIGN", (0, 0), (-1, -1), "TOP"),
          ("LEFTPADDING", (0, 0), (-1, -1), 5), ("RIGHTPADDING", (0, 0), (-1, -1), 5),
          ("TOPPADDING", (0, 0), (-1, -1), 3.5), ("BOTTOMPADDING", (0, 0), (-1, -1), 4)]
    for i in range(2, len(data), 2):
        st.append(("BACKGROUND", (0, i), (-1, i), TABLE_ALT))
    t.setStyle(TableStyle(st))
    return [Spacer(1, 2), t, Spacer(1, 9)]

def list_item(text, mark, numbered):
    st = ParagraphStyle("li", parent=S["list"], leftIndent=18 if numbered else 14, bulletIndent=2,
                        bulletFontName="Body-B" if numbered else "Body", bulletColor=ACCENT if numbered else INK)
    return Paragraph(inline(text), st, bulletText=mark)

# ---------------------------------------------------------------- reading the chapters
def chapter_files():
    return sorted(glob.glob(os.path.join(HERE, "chapters", "*.md")))

HEAD_RE = re.compile(r"^(#{1,3})\s+(.*?)\s*(\{#([\w-]+)\})?\s*$")

def number_headings(lines):
    """First pass: the numbers of chapters and sections and their anchors."""
    c = s = 0
    for line in lines:
        m = HEAD_RE.match(line)
        if not m:
            continue
        lvl = len(m.group(1)); anchor = m.group(4)
        if lvl == 1:
            c += 1; s = 0; num = str(c)
            if anchor: Refs.chapters[anchor] = c
        elif lvl == 2:
            s += 1; num = "%d.%d" % (c, s)
        else:
            num = "%d.%d" % (c, s) if s else str(c)  # a subsection is referred to by its section
        if anchor:
            Refs.sections[anchor] = (num, "h_" + anchor)

def parse(lines, missing):
    story = []
    c = s = sub = 0
    i = 0
    para = []

    def flush():
        if para:
            story.append(Paragraph(inline(" ".join(para)), S["body"])); para.clear()

    while i < len(lines):
        line = lines[i].rstrip("\n")
        m = HEAD_RE.match(line)
        if m:
            flush()
            lvl = len(m.group(1)); text = m.group(2); anchor = m.group(4)
            if lvl == 1:
                c += 1; s = 0
                if c > 1:
                    story.append(PageBreak())
                num, key = str(c), "h_" + (anchor or "c%d" % c)
                story.append(Heading(inline(text), 0, num, key, text))
                story.append(ChapterRule())
                story.append(Spacer(1, 6))
            elif lvl == 2:
                s += 1; sub += 1
                num, key = "%d.%d" % (c, s), "h_" + (anchor or "s%d_%d" % (c, s))
                story.append(CondPageBreak(38 * mm))
                story.append(Heading(inline(text), 1, num, key, text))
            else:
                sub += 1
                key = "h_" + (anchor or "x%d" % sub)
                story.append(CondPageBreak(28 * mm))
                story.append(Heading(inline(text), 2, None, key, text))
            i += 1; continue
        if line.startswith("```"):
            flush(); code = []; i += 1
            while i < len(lines) and not lines[i].startswith("```"):
                code.append(lines[i].rstrip("\n")); i += 1
            i += 1
            pre = Preformatted("\n".join(code), S["code"])
            t = Table([[pre]], colWidths=[FRAME_W])
            t.setStyle(TableStyle([("BACKGROUND", (0, 0), (-1, -1), colors.HexColor("#F2F4F6")),
                                   ("BOX", (0, 0), (-1, -1), 0.4, RULE), ("LEFTPADDING", (0, 0), (-1, -1), 8),
                                   ("TOPPADDING", (0, 0), (-1, -1), 5), ("BOTTOMPADDING", (0, 0), (-1, -1), 6)]))
            story += [t, Spacer(1, 8)]
            continue
        if line.startswith(">"):
            flush(); block = []
            while i < len(lines) and lines[i].startswith(">"):
                block.append(lines[i][1:].strip()); i += 1
            text = " ".join(block)
            km = re.match(r"(TIP|NOTE|CAUTION|WRITES):\s*(.*)", text)
            kind, body = (km.group(1), km.group(2)) if km else ("NOTE", text)
            story += callout(kind, body)
            continue
        im = re.match(r"^!\[(.*?)\]\((.*?)\)\s*$", line)
        if im:
            flush(); story += picture(im.group(2), im.group(1), missing); i += 1; continue
        if line.startswith("|"):
            flush(); rows = []
            while i < len(lines) and lines[i].startswith("|"):
                rows.append(lines[i]); i += 1
            story += table(rows); continue
        lm = re.match(r"^(\s*)(\d+)\.\s+(.*)", line)
        bm = re.match(r"^(\s*)[-*]\s+(.*)", line)
        if lm or bm:
            flush()
            numbered = bool(lm)
            indent = len((lm or bm).group(1))
            text = lm.group(3) if lm else bm.group(2)
            i += 1
            # continuation lines (indented, not a new item)
            while i < len(lines) and lines[i].startswith("   ") and not re.match(r"^\s*(\d+\.|[-*])\s", lines[i]):
                text += " " + lines[i].strip(); i += 1
            item = list_item(text, (lm.group(2) + ".") if lm else "\u2022", numbered)
            if indent:
                item.style = ParagraphStyle("li2", parent=item.style, leftIndent=item.style.leftIndent + 18,
                                            bulletIndent=item.style.bulletIndent + 18)
            story.append(item)
            # a sub-list right after keeps the gap small
            if i < len(lines) and not lines[i].strip():
                story.append(Spacer(1, 3))
            continue
        if not line.strip():
            flush(); i += 1; continue
        para.append(line.strip()); i += 1
    flush()
    return story

# ---------------------------------------------------------------- the document
class GuideDoc(BaseDocTemplate):
    def __init__(self, filename, **kw):
        BaseDocTemplate.__init__(self, filename, pagesize=A4, leftMargin=MARGIN_L, rightMargin=MARGIN_R,
                                 topMargin=MARGIN_T, bottomMargin=MARGIN_B,
                                 title="BMS Companion User Guide %s" % VERSION, author="BMS Companion",
                                 subject="User guide for BMS Companion %s (Falcon BMS %s)" % (VERSION, BMS), **kw)
        frame = Frame(MARGIN_L, MARGIN_B, FRAME_W, PAGE_H - MARGIN_T - MARGIN_B, id="f", leftPadding=0,
                      rightPadding=0, topPadding=0, bottomPadding=0)
        col = (FRAME_W - 8 * mm) / 2
        cols = [Frame(MARGIN_L + k * (col + 8 * mm), MARGIN_B, col, PAGE_H - MARGIN_T - MARGIN_B, id="c%d" % k,
                      leftPadding=0, rightPadding=0, topPadding=0, bottomPadding=0) for k in range(2)]
        self.addPageTemplates([
            PageTemplate("title", [frame], onPage=self.title_page),
            PageTemplate("body", [frame], onPage=self.page_begin, onPageEnd=self.page_end),
            PageTemplate("index", cols, onPage=self.page_begin, onPageEnd=self.page_end),
        ])
        self.chapter = ""
        self.front = True

    def title_page(self, canv, doc):
        canv.saveState()
        canv.bookmarkPage("page1")
        canv.setFillColor(colors.HexColor("#14263A")); canv.rect(0, PAGE_H * 0.42, PAGE_W, PAGE_H * 0.58, stroke=0, fill=1)
        canv.setFillColor(AMBER); canv.rect(0, PAGE_H * 0.42 - 5, PAGE_W, 5, stroke=0, fill=1)
        canv.setFillColor(colors.HexColor("#7FA3C8")); canv.setFont("Body-B", 13)
        canv.drawString(MARGIN_L, PAGE_H - 62 * mm, "USER GUIDE")
        canv.setFillColor(colors.white); canv.setFont("Body-B", 40)
        canv.drawString(MARGIN_L, PAGE_H - 80 * mm, "BMS Companion")
        canv.setFont("Body", 15); canv.setFillColor(colors.HexColor("#D7E3F0"))
        canv.drawString(MARGIN_L, PAGE_H - 92 * mm, "for Falcon BMS %s" % BMS)
        canv.setFont("Body", 12); canv.setFillColor(colors.HexColor("#B9CCE0"))
        y = PAGE_H - 112 * mm
        for line in ["The live mission, a mission planner, a campaign editor, ground charts, weather,",
                     "VR kneeboards and an offline reference, on Windows, Android and any browser."]:
            canv.drawString(MARGIN_L, y, line); y -= 16
        canv.setFillColor(INK); canv.setFont("Body-B", 14)
        canv.drawString(MARGIN_L, PAGE_H * 0.42 - 26 * mm, "Version %s" % VERSION)
        canv.setFont("Body", 11.5); canv.setFillColor(colors.HexColor("#46525E"))
        yy = PAGE_H * 0.42 - 34 * mm
        for line in ["Falcon BMS %s" % BMS,
                     "BMS Companion for Windows  \u00b7  BMS Companion for Android  \u00b7  the browser version"]:
            canv.drawString(MARGIN_L, yy, line); yy -= 15
        canv.setFont("Body", 9); canv.setFillColor(colors.HexColor("#6B7682"))
        for k, line in enumerate([
                "An unofficial fan project, not affiliated with Benchmark Sims. The Planner is a port of Weapon Delivery",
                "Planner by Falcas. github.com/Scorpion-41/Falcon-BMS-Companion"]):
            canv.drawString(MARGIN_L, 26 * mm - k * 12, line)
        canv.restoreState()

    def page_begin(self, canv, doc):
        canv.bookmarkPage("page%d" % doc.page)

    def page_end(self, canv, doc):
        canv.saveState()
        canv.setStrokeColor(RULE); canv.setLineWidth(0.6)
        top = PAGE_H - MARGIN_T + 9 * mm
        canv.line(MARGIN_L, top - 3, PAGE_W - MARGIN_R, top - 3)
        canv.setFont("Body", 8.5); canv.setFillColor(colors.HexColor("#6B7682"))
        canv.drawString(MARGIN_L, top, self.chapter)
        canv.drawRightString(PAGE_W - MARGIN_R, top, "BMS Companion %s User Guide" % VERSION)
        canv.line(MARGIN_L, MARGIN_B - 7 * mm, PAGE_W - MARGIN_R, MARGIN_B - 7 * mm)
        canv.setFont("Body-B", 9); canv.setFillColor(ACCENT_DARK)
        canv.drawCentredString(PAGE_W / 2, MARGIN_B - 12 * mm, str(doc.page))
        canv.setFont("Body", 8); canv.setFillColor(colors.HexColor("#8A949E"))
        canv.drawString(MARGIN_L, MARGIN_B - 12 * mm, "Falcon BMS %s" % BMS)
        canv.restoreState()

    def afterFlowable(self, f):
        if isinstance(f, Heading):
            c = self.canv
            c.bookmarkPage(f.key)
            title = ("%s  %s" % (f.number, f.plain)) if f.number else f.plain
            title = re.sub(r"\[\[|\]\]|`|\*\*", "", title)
            c.addOutlineEntry(title, f.key, level=f.level, closed=f.level == 0)
            if f.level == 0:
                self.chapter = title if f.number else f.plain
            if f.level <= 1 and f.number is not None or getattr(f, "toc", False):
                self.notify("TOCEntry", (f.level, title, self.page, f.key))
        if getattr(f, "_chapter_name", None):
            self.chapter = f._chapter_name

def front_matter():
    story = [NextPageTemplate("body"), PageBreak()]
    h = Heading("Contents", 0, None, "h_contents", "Contents")
    h._chapter_name = "Contents"
    story += [h, ChapterRule(), Spacer(1, 4)]
    toc = TableOfContents()
    toc.levelStyles = [S["toc0"], S["toc1"]]
    toc.dotsMinLevel = 0
    story.append(toc)
    story.append(PageBreak())
    return story

def index_story(entries):
    h = Heading("Index", 0, None, "h_index", "Index")
    h.toc = True
    story = [NextPageTemplate("index"), PageBreak(), h, ChapterRule(), Spacer(1, 4)]
    if not entries:
        story.append(Paragraph("(The index is filled in by the second pass.)", S["body"]))
        return story
    rows, letter = [], None
    for term, pages in entries:
        first = term[0].upper()
        if first != letter:
            letter = first
            rows.append(Paragraph(letter if letter.isalpha() else "#", S["indexletter"]))
        links = ", ".join('<a href="#page%d" color="#1F5C99">%d</a>' % (p, p) for p in pages)
        rows.append(Paragraph("%s&#160;&#160;%s" % (inline(term), links), S["index"]))
    story += rows  # the index template has two columns
    return story

def build(out, entries, missing):
    lines = []
    for f in chapter_files():
        lines += open(f, encoding="utf-8").read().splitlines()
        lines.append("")
    Refs.sections.clear(); Refs.chapters.clear()
    number_headings(lines)
    story = front_matter() + parse(lines, missing) + index_story(entries)
    doc = GuideDoc(out)
    doc.multiBuild(story)
    return doc

# ---------------------------------------------------------------- the index, from the built pages
def read_terms():
    terms = []
    for line in open(os.path.join(HERE, "index-terms.txt"), encoding="utf-8"):
        line = line.rstrip("\n")
        if not line.strip() or line.startswith("#"):
            continue
        nocase = line.startswith("~")
        line = line.lstrip("~")
        if "|" in line:
            name, rest = line.split("|", 1)
            phrases = [p.strip() for p in rest.split(";") if p.strip()]
        else:
            name, phrases = line, [line]
        phrases = [re.sub(r"\[\[|\]\]", "", p) for p in phrases]
        terms.append((name.strip(), phrases, nocase))
    return terms

def find_pages(pdf, first_body, index_from):
    import fitz
    doc = fitz.open(pdf)
    texts = {}
    for n in range(first_body, index_from):
        texts[n] = " ".join(doc[n - 1].get_text().split())
    out = []
    for name, phrases, nocase in read_terms():
        counts = {}
        for n, t in texts.items():
            hay = t.lower() if nocase else t
            k = sum(hay.count(p.lower() if nocase else p) for p in phrases)
            if k:
                counts[n] = k
        if not counts:
            print("index: no page for", name); continue
        best = sorted(counts, key=lambda n: (-counts[n], n))[:8]
        out.append((name, sorted(best)))
    out.sort(key=lambda e: e[0].lower())
    return out

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=os.path.join(REPO, "dist", "BMS-Companion-User-Guide-%s.pdf" % VERSION))
    a = ap.parse_args()
    os.makedirs(os.path.dirname(a.out), exist_ok=True)
    missing = []
    tmp = a.out + ".pass1.pdf"
    build(tmp, [], missing)
    import fitz
    d = fitz.open(tmp)
    toc = d.get_toc()
    index_page = next(p for lvl, t, p in toc if t == "Index")
    contents_page = next(p for lvl, t, p in toc if t == "Contents")
    first_body = next(p for lvl, t, p in toc if lvl == 1 and p > contents_page)
    d.close()
    entries = find_pages(tmp, first_body, index_page)
    os.remove(tmp)
    build(a.out, entries, [])
    d = fitz.open(a.out)
    pages = d.page_count; d.close()
    for m in sorted(set(missing)):
        print("missing picture:", m)
    print("wrote %s: %d pages, %.1f MB" % (a.out, pages, os.path.getsize(a.out) / 1e6))

if __name__ == "__main__":
    main()
