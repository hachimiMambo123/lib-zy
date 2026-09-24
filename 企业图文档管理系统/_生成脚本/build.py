# -*- coding: utf-8 -*-
"""构建《企业图文档管理系统_功能模块与开发进度表》xlsx

单表结构：仅一张工作表，表头在第 1 行，数据自第 2 行起。
不包含标题行、说明行、备注页与数据库表清单等附加内容。

重建时会把既有文件里手工填的进度列（状态 / 开始日期 / 完成日期 / 完成人员）按
「子功能内容」原文带回新表，见文件末尾的「保留既有进度」段。
"""
import os, sys, math, unicodedata
from openpyxl import Workbook, load_workbook
from openpyxl.styles import Font, PatternFill, Border, Side, Alignment
from openpyxl.comments import Comment
from openpyxl.worksheet.pagebreak import Break

# 依赖 ZCode 的 xlsx 技能模板（base.py 提供配色与样式常量）。
# 默认值是本机的插件缓存路径，换机器用环境变量 TWD_XLSX_SKILL 指到本地那份即可。
SKILL = os.environ.get(
    "TWD_XLSX_SKILL",
    r"C:\Users\22789\.zcode\cli\plugins\cache\zcode-plugins-official\spreadsheets\0.1.7\skills\xlsx")
sys.path.insert(0, SKILL)
sys.path.insert(0, os.path.join(SKILL, "templates"))
import base
from base import (PRIMARY, NEUTRAL_900, NEUTRAL_600, NEUTRAL_200,
                  NEUTRAL_100, NEUTRAL_0, ACCENT_NEGATIVE)

# 本地字体优先：Windows 已安装 微软雅黑（含 Bold 字重）
base.FONT_NAME = "微软雅黑"
base.HEADER_BOLD = True
FONT = base.FONT_NAME

from content import MODULES

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
    "企业图文档管理系统_功能模块与开发进度表.xlsx")

# ---------- 样式 ----------
def f(size=11, color=NEUTRAL_900, bold=False):
    return Font(name=FONT, size=size, bold=bold, color=color)

FILL_HEADER = PatternFill("solid", fgColor=PRIMARY)
FILL_LABEL = PatternFill("solid", fgColor=NEUTRAL_100)
def fill_block(i):
    return PatternFill("solid", fgColor=NEUTRAL_0 if i % 2 == 0 else NEUTRAL_100)

THIN = Side(style="thin", color=NEUTRAL_200)
STRONG_TOP = Side(style="thin", color=NEUTRAL_600)
GRID = Border(left=THIN, right=THIN, top=THIN, bottom=THIN)

AL_CENTER = Alignment(horizontal="center", vertical="center", wrap_text=True)
AL_LEFT = Alignment(horizontal="left", vertical="center", wrap_text=True)


def est_lines(text, width_units, font_pt):
    """按列宽与字号估算换行行数（CJK 全宽字符按 1，其余按 0.5 计）。"""
    if text is None or text == "":
        return 1
    unit_px = font_pt * 96.0 / 72.0
    cap = max(1.0, (width_units * 7.0) / unit_px) * 0.97
    lines = 0
    for seg in str(text).split("\n"):
        cnt = sum(1 if unicodedata.east_asian_width(c) in ("W", "F") else 0.5 for c in seg)
        lines += max(1, math.ceil(cnt / cap))
    return lines


def style_range(ws, r1, r2, c1, c2, fill=None, font=None, align=None):
    for r in range(r1, r2 + 1):
        for c in range(c1, c2 + 1):
            cell = ws.cell(row=r, column=c)
            if fill is not None:
                cell.fill = fill
            if font is not None:
                cell.font = font
            if align is not None:
                cell.alignment = align


def apply_merged_aware_borders(sheet, r1, r2, c1, c2):
    """合并区域内只画外框，避免 Excel/WPS 把内部单元格边框渲染成合并区里的一条横线。"""
    merge_map = {}
    for mr in sheet.merged_cells.ranges:
        if mr.min_row >= r1 and mr.max_row <= r2 and mr.min_col >= c1 and mr.max_col <= c2:
            for rr in range(mr.min_row, mr.max_row + 1):
                for cc in range(mr.min_col, mr.max_col + 1):
                    merge_map[(rr, cc)] = mr
    for rr in range(r1, r2 + 1):
        for cc in range(c1, c2 + 1):
            mr = merge_map.get((rr, cc))
            if mr is None:
                sheet.cell(row=rr, column=cc).border = Border(left=THIN, right=THIN, top=THIN, bottom=THIN)
            else:
                sheet.cell(row=rr, column=cc).border = Border(
                    left=THIN if cc == mr.min_col else None,
                    right=THIN if cc == mr.max_col else None,
                    top=THIN if rr == mr.min_row else None,
                    bottom=THIN if rr == mr.max_row else None)


wb = Workbook()
ws = wb.active
ws.title = "功能模块与开发进度表"
ws.sheet_view.showGridLines = False

# 列：A 功能模块名称 B 模块说明 C 子功能序号 D 子功能内容 E 优先级
#     F 状态 G 开始日期 H 完成日期 I 完成人员 J 备注
COLW = {"A": 22, "B": 30, "C": 7, "D": 66, "E": 7,
        "F": 9, "G": 11, "H": 11, "I": 16, "J": 30}
for col, w in COLW.items():
    ws.column_dimensions[col].width = w
LAST_COL = 10
HEADERS = ["功能模块名称", "模块说明", "子功能序号", "子功能内容", "优先级",
           "状态", "开始日期", "完成日期", "完成人员", "备注"]

# 表头（第 1 行）
for i, h in enumerate(HEADERS, start=1):
    c = ws.cell(row=1, column=i, value=h)
    c.fill = FILL_HEADER
    c.font = f(11, "FFFFFF", True)
    c.alignment = AL_CENTER
    c.border = Border(left=THIN, right=THIN, top=THIN, bottom=THIN)
ws.row_dimensions[1].height = 30
# 说明两行制（不占任何单元格内容，仅批注）
ws["I1"].comment = Comment("每个子功能分两行登记：第一行为前端任务，第二行为后端任务。", "Z.ai")
ws["I1"].comment.width = 250
ws["I1"].comment.height = 80

# 数据区：第 2 行起
r = 2
block = 0
mod_starts = []
for mname, mdesc, funcs in MODULES:
    mod_start = r
    mod_starts.append(r)
    for seq, (content, pri, remark) in enumerate(funcs, start=1):
        r1, r2 = r, r + 1
        blk_fill = fill_block(block)
        for col, val in ((3, seq), (4, content), (5, pri), (10, remark)):
            ws.cell(row=r1, column=col, value=val)
        for col in (3, 4, 5, 10):
            ws.merge_cells(start_row=r1, start_column=col, end_row=r2, end_column=col)
        for rr in (r1, r2):
            ws.cell(row=rr, column=7).number_format = "@"   # 开始日期（文本）
            ws.cell(row=rr, column=8).number_format = "@"   # 完成日期（文本）
        style_range(ws, r1, r2, 3, 10, fill=blk_fill, font=f(11), align=AL_LEFT)
        for rr in (r1, r2):
            for cc in (3, 5, 6, 7, 8, 9):
                ws.cell(row=rr, column=cc).alignment = AL_CENTER
            ws.cell(row=rr, column=10).font = f(9, NEUTRAL_600)
            ws.cell(row=rr, column=10).alignment = AL_LEFT
        ws.cell(row=r1, column=5).font = f(11, ACCENT_NEGATIVE, True) if pri == "高" else f(11)
        # 行高：按“子功能内容 / 备注”中较长者，均分到两行
        need = max(est_lines(content, COLW["D"], 11) * 15 + 7,
                   est_lines(remark, COLW["J"], 9) * 13 + 7)
        h = max(22, math.ceil(need / 2))
        ws.row_dimensions[r1].height = h
        ws.row_dimensions[r2].height = h
        block += 1
        r += 2
    ws.cell(row=mod_start, column=1, value=mname)
    ws.cell(row=mod_start, column=2, value=mdesc)
    ws.merge_cells(start_row=mod_start, start_column=1, end_row=r - 1, end_column=1)
    ws.merge_cells(start_row=mod_start, start_column=2, end_row=r - 1, end_column=2)
    style_range(ws, mod_start, r - 1, 1, 1, fill=FILL_LABEL, font=f(11, PRIMARY, True), align=AL_CENTER)
    style_range(ws, mod_start, r - 1, 2, 2, fill=FILL_LABEL, font=f(10, NEUTRAL_600), align=AL_LEFT)

LAST_DATA = r - 1
apply_merged_aware_borders(ws, 2, LAST_DATA, 1, LAST_COL)
# 模块起始行加一条较深的上边框，便于区分模块
for ms in mod_starts:
    for cc in range(1, LAST_COL + 1):
        cell = ws.cell(row=ms, column=cc)
        b = cell.border
        cell.border = Border(left=b.left, right=b.right, top=STRONG_TOP, bottom=b.bottom)

# 冻结表头与模块两列；打印设置
ws.freeze_panes = "C2"
for ms in mod_starts[1:]:
    ws.row_breaks.append(Break(id=ms - 1))
ws.page_setup.orientation = "landscape"
ws.page_setup.fitToWidth = 1
ws.page_setup.fitToHeight = 0
ws.sheet_properties.pageSetUpPr.fitToPage = True
ws.print_title_rows = "1:1"
ws.print_area = f"A1:J{LAST_DATA}"
from openpyxl.worksheet.page import PageMargins
ws.page_margins = PageMargins(left=0.3, right=0.3, top=0.4, bottom=0.4, header=0.2, footer=0.2)

wb.properties.creator = "Z.ai"
wb.properties.title = "企业图文档管理系统 · 功能模块与开发进度表"

# ---------- 保留既有进度 ----------
# 手工填写的四列（状态 / 开始日期 / 完成日期 / 完成人员）不在 content.py 里，
# 重建时按「子功能内容」原文从既有文件里带回来，避免一次范围调整把进度清零。
# 口径：内容被改写过（哪怕只是补了几个字）就视为新条目，不继承旧状态——宁缺勿错；
# 想彻底重来就直接把目标 xlsx 删掉再跑脚本。
PROGRESS_COLS = (6, 7, 8, 9)


def norm_text(text):
    return " ".join(str(text).split())


def load_existing_progress(path):
    if not os.path.exists(path):
        return {}
    try:
        old = load_workbook(path).active
    except Exception as ex:  # 文件被占用、损坏等：只提示，不阻断重建
        print("WARN 读取既有进度表失败，本次不保留进度：%s" % ex)
        return {}
    progress = {}
    for row in range(2, old.max_row + 1):
        content = old.cell(row=row, column=4).value
        if not content or old.cell(row=row, column=3).value is None:
            continue
        values = []
        for rr in (row, row + 1):                      # 一个子功能两行：前端行 + 后端行
            values.extend(old.cell(row=rr, column=c).value for c in PROGRESS_COLS)
        if any(v is not None for v in values):
            progress[norm_text(content)] = values
    return progress


existing_progress = load_existing_progress(OUT)
carried = 0
total_blocks = 0
for row in range(2, LAST_DATA + 1):
    content = ws.cell(row=row, column=4).value
    if not content:
        continue
    total_blocks += 1
    values = existing_progress.get(norm_text(content))
    if not values:
        continue
    for offset, rr in enumerate((row, row + 1)):
        for i, col in enumerate(PROGRESS_COLS):
            ws.cell(row=rr, column=col, value=values[offset * len(PROGRESS_COLS) + i])
    carried += 1
if existing_progress:
    print("CARRIED: %d/%d 个子功能保留了既有进度" % (carried, total_blocks))

os.makedirs(os.path.dirname(OUT), exist_ok=True)
wb.save(OUT)
print("SAVED:", OUT)
print("sheets=%s rows=%d merges=%d" % (wb.sheetnames, LAST_DATA, len(ws.merged_cells.ranges)))
