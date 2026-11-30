# -*- coding: utf-8 -*-
"""
AI 模拟面试与能力提升平台 —— 第二次进度汇报 PPT
Visual fingerprint:
  palette: 深墨蓝 primary #163A5F / 浅蓝 secondary #CADCFC / 橙 accent #E8722A
           muted #6B7280 / bg #F7F8FA / on_bg #111827 / green #2E7D32 / amber #B45309
  image_style: 无照片，diagram-led 学术汇报（架构图/ER图/甘特图/表格驱动）
  cover silhouette: 深底大字标题 + 进度摘要条
  content silhouettes: 编号章节页眉 + 图表/表格/卡片交替
  motif: 方形章节编号块 + 大写 kicker
  forbid: 圆角卡片滥用、标题下装饰线、阴影、渐变、照片填充
"""
import sys, os
SKILL = "/Users/Admin/Library/Application Support/QwenWorkCN/Cache/agent-runtime/native-skill-scopes/v1/a4502c2b144ffac2682b1c86f77145c284434df7ffe725b3f12abbe6664181ee/skills/pptx"
sys.path.insert(0, SKILL)

from pptx import Presentation
from pptx.util import Inches, Pt, Emu
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE, MSO_CONNECTOR
from pptx.enum.text import PP_ALIGN, MSO_ANCHOR
from pptx.oxml.ns import qn
from helpers import Palette, FontPair, Style, set_text, no_shadow, fill_solid, no_border, set_border, add_paragraph
from components import add_flow_matrix, add_gantt, add_metric_card

PAL = Palette(
    primary=RGBColor(0x16, 0x3A, 0x5F),
    secondary=RGBColor(0xCA, 0xDC, 0xFC),
    accent=RGBColor(0xE8, 0x72, 0x2A),
    muted=RGBColor(0x6B, 0x72, 0x80),
    bg=RGBColor(0xF7, 0xF8, 0xFA),
    on_bg=RGBColor(0x11, 0x18, 0x27),
)
GREEN = RGBColor(0x2E, 0x7D, 0x32)
AMBER = RGBColor(0xB4, 0x53, 0x09)
ACCENT_DARK = RGBColor(0xC2, 0x5A, 0x17)
WHITE = RGBColor(0xFF, 0xFF, 0xFF)
LIGHT = RGBColor(0xEE, 0xF3, 0xFA)
LINEC = RGBColor(0xB9, 0xC6, 0xD6)
FONTS = FontPair(header="Hiragino Sans GB", body="Hiragino Sans GB")
STYLE = Style(palette=PAL, fonts=FONTS)

prs = Presentation()
prs.slide_width = Inches(13.333)
prs.slide_height = Inches(7.5)
BLANK = prs.slide_layouts[6]
SW, SH = 13.333, 7.5

def new_slide(bg=None):
    s = prs.slides.add_slide(BLANK)
    r = s.shapes.add_shape(MSO_SHAPE.RECTANGLE, 0, 0, prs.slide_width, prs.slide_height)
    fill_solid(r, bg or PAL.bg); no_border(r); no_shadow(r)
    r._element.addprevious(r._element)  # keep at back (it's first anyway)
    return s

def box(s, x, y, w, h, fill=None, line=None, line_w=0.75):
    r = s.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(x), Inches(y), Inches(w), Inches(h))
    if fill is None:
        r.fill.background()
    else:
        fill_solid(r, fill)
    if line is None:
        no_border(r)
    else:
        set_border(r, line, line_w)
    no_shadow(r)
    return r

def txt(s, x, y, w, h, text, size=14, bold=False, color=None, align=PP_ALIGN.LEFT,
        anchor=MSO_ANCHOR.TOP, wrap=True, line_spacing=1.0):
    tb = s.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = tb.text_frame
    tf.word_wrap = wrap
    tf.vertical_anchor = anchor
    tf.margin_left = 0; tf.margin_right = 0; tf.margin_top = 0; tf.margin_bottom = 0
    lines = text.split("\n")
    for i, ln in enumerate(lines):
        p = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
        p.alignment = align
        if line_spacing != 1.0:
            p.line_spacing = line_spacing
        r = p.add_run(); r.text = ln
        r.font.size = Pt(size); r.font.bold = bold
        r.font.name = FONTS.body
        r.font.color.rgb = color or PAL.on_bg
        r._r.get_or_add_rPr().append(r._r.get_or_add_rPr().makeelement(qn('a:ea'), {'typeface': FONTS.body}))
    return tb

PAGE_NO = [0]
def header(s, num, kicker, title, sub=None):
    PAGE_NO[0] += 1
    box(s, 0.6, 0.52, 0.52, 0.52, fill=PAL.primary)
    txt(s, 0.6, 0.52, 0.52, 0.52, num, size=20, bold=True, color=WHITE,
        align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    txt(s, 1.3, 0.44, 10.5, 0.3, kicker, size=11, bold=True, color=ACCENT_DARK, wrap=False)
    txt(s, 1.3, 0.72, 11.4, 0.55, title, size=26, bold=True, color=PAL.primary, wrap=False)
    if sub:
        txt(s, 1.3, 1.28, 11.4, 0.35, sub, size=12.5, color=PAL.muted)
    # footer
    txt(s, 0.6, 7.12, 8, 0.3, "AI 模拟面试与能力提升平台 · 第二次进度汇报 · 2026-11-19",
        size=9, color=PAL.muted, wrap=False)
    txt(s, 12.3, 7.12, 0.45, 0.3, str(PAGE_NO[0]), size=9, color=PAL.muted,
        align=PP_ALIGN.RIGHT, wrap=False)

def text_w(t, size):
    """CJK-aware width estimate in inches."""
    w = 0.0
    for ch in t:
        w += (size / 72.0) * (1.0 if ord(ch) > 0x2E7F else 0.55)
    return w

def chip(s, x, y, w, text, fill=LIGHT, color=None, size=11.5, h=0.34, bold=False):
    box(s, x, y, w, h, fill=fill)
    txt(s, x + 0.08, y, w - 0.16, h, text, size=size, bold=bold,
        color=color or PAL.primary, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, wrap=False)

def chip_row(s, x0, y, items, size=11, h=0.42, gap=0.16, fill=LIGHT, color=None, max_w=12.1):
    x = x0
    for t in items:
        w = text_w(t, size) + 0.34
        if x + w > x0 + max_w:
            break
        chip(s, x, y, w, t, fill=fill, color=color, size=size, h=h)
        x += w + gap
    return x

def _lum(rgb):
    def f(c):
        c = c / 255.0
        return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    r, g, b = rgb[0], rgb[1], rgb[2]
    return 0.2126 * f(r) + 0.7152 * f(g) + 0.0722 * f(b)

def fix_contrast(shapes):
    """Flip text color to white/dark when component band contrast is low."""
    for sh in shapes:
        if not sh.has_text_frame:
            continue
        try:
            if sh.fill.type is None or sh.fill.fore_color.type is None:
                continue
            bg = sh.fill.fore_color.rgb
        except Exception:
            continue
        lb = _lum(bg)
        for p in sh.text_frame.paragraphs:
            for r in p.runs:
                try:
                    tc = r.font.color.rgb
                except Exception:
                    continue
                if tc is None:
                    continue
                lt = _lum(tc)
                ratio = (max(lb, lt) + 0.05) / (min(lb, lt) + 0.05)
                if ratio < 4.5:
                    white_ratio = 1.05 / (lb + 0.05)
                    dark_ratio = (lb + 0.05) / (_lum(PAL.on_bg) + 0.05)
                    if white_ratio >= 4.5:
                        r.font.color.rgb = WHITE
                    elif dark_ratio >= 4.5:
                        r.font.color.rgb = PAL.on_bg
                    else:
                        # mid-tone band: lighten fill so dark text passes
                        nr = int(bg[0] + (255 - bg[0]) * 0.55)
                        ng = int(bg[1] + (255 - bg[1]) * 0.55)
                        nb = int(bg[2] + (255 - bg[2]) * 0.55)
                        sh.fill.fore_color.rgb = RGBColor(nr, ng, nb)
                        r.font.color.rgb = PAL.on_bg

def table(s, x, y, w, rows, col_w, row_h=0.4, header_h=0.42, font=12, header_font=12.5,
          aligns=None, col_colors=None):
    """rows[0] = header. col_w fractions sum to 1."""
    n_r, n_c = len(rows), len(rows[0])
    gt = s.shapes.add_table(n_r, n_c, Inches(x), Inches(y), Inches(w),
                            Inches(header_h + row_h * (n_r - 1))).table
    for j, cw in enumerate(col_w):
        gt.columns[j].width = Emu(int(Inches(w) * cw))
    gt.rows[0].height = Inches(header_h)
    for i in range(1, n_r):
        gt.rows[i].height = Inches(row_h)
    # disable banding style, set plain
    tbl = gt._tbl
    tblPr = tbl.find(qn('a:tblPr'))
    if tblPr is not None:
        tblPr.set('firstRow', '0'); tblPr.set('bandRow', '0')
    for i, row in enumerate(rows):
        for j, val in enumerate(row):
            cell = gt.cell(i, j)
            cell.margin_left = Inches(0.08); cell.margin_right = Inches(0.06)
            cell.margin_top = Inches(0.03); cell.margin_bottom = Inches(0.03)
            cell.vertical_anchor = MSO_ANCHOR.MIDDLE
            cell.fill.solid()
            if i == 0:
                cell.fill.fore_color.rgb = PAL.primary
            else:
                cell.fill.fore_color.rgb = WHITE if i % 2 == 1 else LIGHT
            tf = cell.text_frame; tf.word_wrap = True
            lines = str(val).split("\n")
            for k, ln in enumerate(lines):
                p = tf.paragraphs[0] if k == 0 else tf.add_paragraph()
                p.alignment = (aligns[j] if aligns else PP_ALIGN.LEFT)
                r = p.add_run(); r.text = ln
                r.font.size = Pt(header_font if i == 0 else font)
                r.font.bold = (i == 0)
                r.font.name = FONTS.body
                if i == 0:
                    r.font.color.rgb = WHITE
                elif col_colors and j in col_colors:
                    r.font.color.rgb = col_colors[j].get(ln, PAL.on_bg)
                else:
                    r.font.color.rgb = PAL.on_bg
                r._r.get_or_add_rPr().append(r._r.get_or_add_rPr().makeelement(qn('a:ea'), {'typeface': FONTS.body}))
    return gt

def connector(s, x1, y1, x2, y2, color=None, w=1.2, dash=None):
    c = s.shapes.add_connector(MSO_CONNECTOR.STRAIGHT, Inches(x1), Inches(y1), Inches(x2), Inches(y2))
    c.line.color.rgb = color or PAL.primary
    c.line.width = Pt(w)
    no_shadow(c)
    if dash:
        ln = c.line._get_or_add_ln()
        d = ln.makeelement(qn('a:prstDash'), {'val': dash}); ln.append(d)
    return c

def arrow_head(c):
    ln = c.line._get_or_add_ln()
    e = ln.makeelement(qn('a:tailEnd'), {'type': 'triangle', 'w': 'med', 'len': 'med'})
    ln.append(e)

# ============================================================ S1 封面
s = new_slide(bg=PAL.primary)
box(s, 0, 6.9, SW, 0.6, fill=RGBColor(0x0F, 0x2A, 0x45))
txt(s, 0.9, 1.05, 11.5, 0.4, "JAVAEE 课程设计 · 第二次进度汇报", size=15, bold=True,
    color=RGBColor(0x9F, 0xBE, 0xE0), wrap=False)
txt(s, 0.9, 1.75, 11.6, 1.9, "AI 模拟面试与\n能力提升平台", size=48, bold=True, color=WHITE, line_spacing=1.05)
txt(s, 0.9, 3.85, 11.5, 0.5, "中期进展：主流程闭环已贯通，语音与知识库联调中", size=19,
    color=RGBColor(0xCA, 0xDC, 0xFC), wrap=False)
# 进度摘要条
labels = [("总体进度", "约 55%"), ("后端里程碑", "M1~M3 完成"), ("REST 接口", "30 / 51"), ("后端测试", "196 全绿")]
for i, (k, v) in enumerate(labels):
    x = 0.9 + i * 3.0
    box(s, x, 4.75, 2.75, 1.15, fill=RGBColor(0x1E, 0x4A, 0x75))
    txt(s, x + 0.2, 4.92, 2.35, 0.3, k, size=11.5, color=RGBColor(0x9F, 0xBE, 0xE0), wrap=False)
    txt(s, x + 0.2, 5.25, 2.35, 0.5, v, size=21, bold=True, color=WHITE, wrap=False)
txt(s, 0.9, 6.15, 11.5, 0.4, "汇报小组：李明泽 · 刘宏硕 · 林振荣", size=14, color=WHITE, wrap=False)
txt(s, 0.9, 7.0, 11.5, 0.35, "汇报日期 2026-11-19 ｜ 第一次汇报 2026-10-27 ｜ 开发周期 2026-10-28 起（六周计划 + 缓冲周）",
    size=11, color=RGBColor(0x9F, 0xBE, 0xE0), wrap=False)

# ============================================================ S2 框架与总览
s = new_slide()
header(s, "00", "AGENDA & STATUS", "汇报框架与进度总览")
agenda = ["概述与第一次反馈修改", "系统总体设计", "数据库设计", "接口与交互设计",
          "核心业务实现说明", "已完成功能与演示", "测试与初步运行", "项目组织与进度"]
for i, a in enumerate(agenda):
    x = 0.6 + (i % 4) * 3.1; y = 1.75 + (i // 4) * 0.78
    box(s, x, y, 2.9, 0.62, fill=WHITE, line=LINEC)
    txt(s, x + 0.14, y, 0.4, 0.62, f"{i+1}", size=16, bold=True, color=PAL.accent,
        anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    txt(s, x + 0.52, y, 2.3, 0.62, a, size=12.5, bold=True, color=PAL.on_bg,
        anchor=MSO_ANCHOR.MIDDLE)
txt(s, 0.6, 3.62, 12.1, 0.35, "当前状态（第 4 周，2026-11-18 ~ 11-24）", size=14, bold=True, color=PAL.primary, wrap=False)
cards = [
    {"kicker": "总体进度", "value": "≈55%", "desc": "第 4 周 / 共 6 周 + 缓冲周"},
    {"kicker": "后端里程碑", "value": "3.5 / 6", "desc": "M1~M3 完成，M4 约 60%"},
    {"kicker": "REST 接口", "value": "30 / 51", "desc": "另有 WebSocket 1 个已通"},
    {"kicker": "后端测试", "value": "196 全绿", "desc": "行覆盖 84.2%（门禁 ≥60%）"},
]
for i, c in enumerate(cards):
    add_metric_card(s, origin=(Inches(0.6 + i * 3.1), Inches(4.05)), size=(Inches(2.9), Inches(1.7)),
                    content=c, style=STYLE, variant="primary" if i == 0 else "tech")
box(s, 0.6, 6.05, 12.1, 0.72, fill=LIGHT)
txt(s, 0.8, 6.16, 11.7, 0.55,
    "本次现场演示：① 学生文字面试 → 动态追问 → 六维报告 → 历史（前端页面）；② 管理端题库维护 + 知识片段检索注入（API）。",
    size=13, color=PAL.on_bg)

# ============================================================ S3 概述与反馈
s = new_slide()
header(s, "01", "OVERVIEW & FEEDBACK", "概述与第一次反馈修改说明")
txt(s, 0.6, 1.62, 12.1, 0.62,
    "题目：AI 模拟面试与能力提升平台。面向计算机相关专业学生的求职训练：按岗位组卷 → AI 多轮面试与动态追问 → 带证据的六维评估报告 → 短板推荐与成长记录。目标用户为学生（练习/复盘/提升）与管理员（内容/评价/运营维护）。",
    size=13, color=PAL.on_bg, line_spacing=1.1)
rows = [
    ["第一次汇报意见（10-27）", "调整措施", "落实情况"],
    ["功能范围偏大，优先保证主业务闭环", "简历分析、个性化面试、用户 AI 配置明确为增量功能，主流程稳定后（第 5 周起）排期", "已按此执行，M1~M3 主流程先行"],
    ["AI 评分需要可解释、可复核", "逐题证据快照落库，报告查看不再实时调 AI", "已实现（V7 证据列）"],
    ["现场演示依赖外网与 API Key，风险高", "AiProvider 双实现：Mock 默认离线可演示；断网演练纳入 M6 验收", "Mock 全链路已贯通"],
    ["难度动态调整可能造成答题中途换题", "主问题在 start 组卷时一次锁定，难度调整只作用于追问", "已实现（组卷序列落库）"],
    ["验收指标要可量化、可检查", "覆盖率门禁、AI 抽测分差 ≤15、E2E 用例清单写入开发计划", "门禁已固化，抽测排在 M6"],
]
table(s, 0.6, 2.45, 12.1, rows, [0.30, 0.44, 0.26], row_h=0.78, header_h=0.44, font=12)

# ============================================================ S4 架构
s = new_slide()
header(s, "02", "ARCHITECTURE", "系统总体架构", "前后端分离的 Spring Boot 单体；后端内部 Controller（参数校验）→ Service（业务编排 + 事务）→ Mapper（MyBatis-Plus）三层")
rows = [
    {"leftLabel": "前端层", "nodes": [
        {"title": "Vue 3 + TS", "desc": "Element Plus 页面组件"},
        {"title": "Pinia + Router", "desc": "状态唯一事实源 · 路由守卫"},
        {"title": "ECharts + Web Speech", "desc": "图表 · 录音转写"}]},
    {"leftLabel": "接入与安全", "nodes": [
        {"title": "Nginx", "desc": "静态资源 · /api 反代 · /ws 升级"},
        {"title": "Security + JWT", "desc": "认证 · 角色 · 数据归属校验"},
        {"title": "Redis 限流", "desc": "登录限流 · Token 黑名单"}]},
    {"leftLabel": "业务模块", "nodes": [
        {"title": "面试引擎", "desc": "状态机 · 组卷 · 追问"},
        {"title": "评分报告", "desc": "六维聚合 · 证据快照"},
        {"title": "知识库 RAG", "desc": "FULLTEXT 检索注入"},
        {"title": "成长推荐 *", "desc": "掌握度 · 短板识别"},
        {"title": "管理端", "desc": "题库 · 岗位 · 权重"}]},
    {"leftLabel": "数据与 AI", "nodes": [
        {"title": "MySQL 8", "desc": "业务数据 · ngram 全文索引"},
        {"title": "Redis 7", "desc": "缓存 · 推荐预生成 *"},
        {"title": "AiProvider", "desc": "Mock / OpenAI 兼容双实现"},
        {"title": "文件存储", "desc": "音频 · 简历 *（受保护）"}]},
]
fm_shapes = add_flow_matrix(s, origin=(Inches(0.6), Inches(1.78)), size=(Inches(12.1), Inches(4.62)),
                rows=rows, style=STYLE,
                platform={"label": "Spring Boot 3.3 · Java 17 · Spring MVC · MyBatis-Plus · Flyway · Docker Compose",
                          "desc": "统一响应 {code, message, data, traceId} · 全局异常处理"})
fix_contrast(fm_shapes)
txt(s, 0.6, 6.55, 12.1, 0.4, "* 为规划中能力（第 5~6 周交付）：成长推荐、学习资源、简历分析与个性化面试、用户级 AI 配置。AI 调用全部收敛在 AiProvider 接口后，真实模型与 Mock 可切换。",
    size=11.5, color=PAL.muted)

# ============================================================ S5 模块关系
s = new_slide()
header(s, "02", "MODULES & RELATIONS", "模块划分与关键业务关系")
steps = ["选择岗位", "题库组卷", "多轮面试 + 追问", "评估报告", "学习推荐 *", "成长记录 *"]
x = 0.6
widths = [1.55, 1.55, 2.35, 1.55, 1.75, 1.75]
for i, (st, w) in enumerate(zip(steps, widths)):
    shp = s.shapes.add_shape(MSO_SHAPE.CHEVRON, Inches(x), Inches(1.72), Inches(w), Inches(0.56))
    fill_solid(shp, PAL.primary if i < 4 else PAL.secondary); no_border(shp); no_shadow(shp)
    tf = shp.text_frame; tf.word_wrap = False
    tf.margin_left = Inches(0.12); tf.margin_right = Inches(0.02)
    p = tf.paragraphs[0]; p.alignment = PP_ALIGN.CENTER
    r = p.add_run(); r.text = st; r.font.size = Pt(12.5); r.font.bold = True
    r.font.name = FONTS.body
    r.font.color.rgb = WHITE if i < 4 else PAL.primary
    x += w + 0.12
txt(s, 0.6, 2.42, 12.1, 0.32, "简历为可选输入：不传简历走通用面试；传简历则参与组卷与追问（增量 *，第 5~6 周）。闭环各环节由下列模块协作完成：",
    size=12, color=PAL.muted)
rows = [
    ["模块", "职责", "与其他模块的关系"],
    ["面试引擎", "会话状态机 · 组卷 · 追问编排 · 超时收卷", "依赖题库与 AiProvider；调用知识检索；产出消息与评分输入"],
    ["评分报告", "逐题评分 → 六维聚合 → 证据快照落库", "消费面试消息；报告落库后驱动掌握度更新 *"],
    ["知识库 RAG", "关键词提取 → FULLTEXT Top5 → 注入 Prompt", "被面试引擎与评分调用；片段由管理端维护"],
    ["认证与安全", "JWT · 角色授权 · 归属校验 · 登录限流", "横切所有模块（过滤器 + 拦截器）"],
    ["管理端", "题库 / 岗位 / 权重 / 知识片段维护", "写题库与岗位，直接影响组卷与评分基准"],
    ["简历增量 *", "上传解析 → 六维分析 → 个性化面试", "复用 AiProvider 与面试引擎，resumeId 可选注入"],
]
table(s, 0.6, 2.9, 12.1, rows, [0.16, 0.38, 0.46], row_h=0.6, header_h=0.42, font=12)

# ============================================================ S6 ER 图
s = new_slide()
header(s, "03", "ENTITY-RELATIONSHIP", "数据库设计：ER 图", "已建 9 张核心表（Flyway V1~V7）；虚线为逻辑关联或规划表（V8/V9 随增量功能交付）")

def entity(x, y, w, name, fields, planned=False, h=1.06, name_size=12.5, field_size=10.5):
    fill = WHITE if not planned else PAL.bg
    line = PAL.primary if not planned else PAL.muted
    b = box(s, x, y, w, h, fill=fill, line=line, line_w=1.4)
    if planned:
        ln = b.line._get_or_add_ln()
        d = ln.makeelement(qn('a:prstDash'), {'val': 'dash'}); ln.append(d)
    hb = box(s, x, y, w, 0.34, fill=PAL.primary if not planned else PAL.muted)
    txt(s, x, y, w, 0.34, name, size=name_size, bold=True, color=WHITE,
        align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    txt(s, x + 0.1, y + 0.4, w - 0.2, h - 0.44, fields, size=field_size, color=PAL.on_bg, line_spacing=1.05)
    return (x, y, w, h)

U = entity(0.6, 1.85, 2.7, "sys_user 用户", "id PK · username UK\nrole · status · password_hash")
P = entity(10.0, 1.85, 2.7, "position 岗位", "id PK · code UK\ncompetency_model_json")
S = entity(5.15, 1.85, 3.0, "interview_session 会话", "id PK · user_id FK · position_id FK\nstatus · mode · planned_rounds", h=1.16)
A = entity(0.6, 3.9, 2.7, "ability_record 能力", "id PK · user_id FK\nskill_code · score · 来源唯一键")
Q = entity(10.0, 3.9, 2.4, "question 题目", "id PK · position_id FK\ntype · difficulty · version", field_size=10)
M = entity(0.6, 5.55, 2.3, "interview_message", "id PK · session_id FK\nround_no · speaker", name_size=11, field_size=9.5)
E = entity(3.05, 5.55, 2.3, "evaluation_report", "id PK · session_id UK\ntotal_score · 证据 JSON", name_size=11, field_size=9.5)
R = entity(5.5, 5.55, 2.3, "resume 等 3 表 *", "V8/V9 规划：简历 · 分析\n用户 AI 配置（Key 密文）", planned=True, name_size=11, field_size=9.5)
K = entity(7.95, 5.55, 2.3, "knowledge_chunk", "id PK · position_id 逻辑\nFULLTEXT ngram", name_size=11, field_size=9.5)
L = entity(10.4, 5.55, 2.3, "learning_resource", "id PK · position_id 逻辑\nskill_code · enabled", name_size=11, field_size=9.5)

def rel(x1, y1, x2, y2, label, lx, ly, dash=None, color=None):
    c = connector(s, x1, y1, x2, y2, color=color or PAL.primary, w=1.3, dash=dash)
    txt(s, lx, ly, 0.62, 0.26, label, size=10, bold=True, color=color or PAL.primary,
        align=PP_ALIGN.CENTER, wrap=False)

rel(3.3, 2.35, 5.15, 2.35, "1:N", 3.95, 2.08)            # user -> session
rel(10.0, 2.35, 8.15, 2.35, "1:N", 8.8, 2.08)            # position -> session
rel(1.95, 2.91, 1.95, 3.9, "1:N", 2.1, 3.3)              # user -> ability
rel(11.2, 2.91, 11.2, 3.9, "1:N", 11.35, 3.3)            # position -> question
rel(5.7, 3.01, 1.75, 5.55, "1:N", 4.4, 3.3)              # session -> message
rel(6.1, 3.01, 4.2, 5.55, "1:1", 4.0, 4.4)               # session -> report
rel(6.65, 5.55, 6.65, 3.01, "0..1", 6.8, 4.2, dash="dash", color=PAL.muted)  # resume -> session
rel(10.1, 2.91, 9.1, 5.55, "1:N", 8.75, 4.55, dash="dash", color=PAL.muted)  # position -> chunk
rel(12.6, 2.91, 12.6, 5.55, "1:N", 12.0, 5.1, dash="dash", color=PAL.muted)  # position -> resource
txt(s, 0.6, 6.78, 12.1, 0.28, "* 规划表：resume / resume_analysis（V8）、user_ai_config（V9）。实线=外键，灰虚线=逻辑关联或规划；一会话一报告，掌握度按来源会话+技能唯一。",
    size=10.5, color=PAL.muted, wrap=False)

# ============================================================ S7 表清单
s = new_slide()
header(s, "03", "DATA DICTIONARY", "数据库设计：表清单与关键约束")
rows = [
    ["表名", "用途", "关键约束 / 索引", "状态"],
    ["sys_user", "用户与角色", "username 唯一；role 索引；BCrypt 密码", "已建"],
    ["position", "岗位与能力模型", "code 唯一；能力模型 + 评分权重 JSON 列", "已建"],
    ["question", "题库", "(position_id,type,difficulty,status) 组合索引；version 乐观锁", "已建"],
    ["interview_session", "面试会话", "(user_id,status) 索引；V7 增面试时长列", "已建"],
    ["interview_message", "面试消息", "(session_id,round_no,speaker) 索引；音频路径 + 转写", "已建"],
    ["knowledge_chunk", "知识片段", "FULLTEXT ngram(content,keywords)；岗位索引", "已建"],
    ["evaluation_report", "评估报告", "session_id 唯一；V7 增逐题证据快照 JSON", "已建"],
    ["ability_record", "能力掌握度", "V7 增 (source_session_id,skill_code) 唯一（幂等）", "已建"],
    ["learning_resource", "学习资源", "(position_id,skill_code,enabled) 索引；下架非物理删", "已建"],
    ["resume", "简历主表", "(user_id,deleted) 索引；逻辑删；状态机", "规划 V8"],
    ["resume_analysis", "简历分析结果", "resume_id 唯一；六维 + 分级建议 JSON", "规划 V8"],
    ["user_ai_config", "用户 AI 配置", "user_id 唯一；API Key AES-256-GCM 密文", "规划 V9"],
]
stat_colors = {"已建": GREEN, "规划 V8": AMBER, "规划 V9": AMBER}
table(s, 0.6, 1.72, 12.1, rows, [0.19, 0.15, 0.55, 0.11], row_h=0.385, header_h=0.4,
      font=11.5, header_font=12, col_colors={3: stat_colors})
txt(s, 0.6, 6.72, 12.1, 0.35, "迁移管理：Flyway V1 建表 + V2~V6 种子数据 + V7 验收修复，均已应用；V8/V9 随简历与 AI 配置增量交付。种子数据：2 岗位 × 30 题、知识片段 42 条。",
    size=11.5, color=PAL.muted)

# ============================================================ S8 接口
s = new_slide()
header(s, "04", "REST API & CONTRACT", "接口设计：清单总览与统一契约")
rows = [
    ["接口域", "数量", "状态"],
    ["认证与用户", "5", "已实现"],
    ["岗位", "3", "已实现"],
    ["面试（含音频）", "10", "已实现"],
    ["成长域", "3", "历史已实现；曲线/推荐第 5 周"],
    ["管理端", "18", "题库/岗位/知识 11 个已实现；其余第 5 周"],
    ["简历 R-01~08", "8", "第 5~6 周（增量）"],
    ["用户 AI 配置", "4", "第 6 周（增量）"],
    ["WebSocket", "1", "已实现（7 类下行消息）"],
]
table(s, 0.6, 1.72, 6.0, rows, [0.30, 0.12, 0.58], row_h=0.44, header_h=0.42, font=11.5)
txt(s, 0.6, 5.9, 6.0, 0.9,
    "代表接口：POST /api/interviews（建会话）\nPOST /api/interviews/{id}/messages/text（异步受理）\nGET /api/interviews/{id}/report（10004 轮询）",
    size=11.5, color=PAL.on_bg, line_spacing=1.15)
# 右侧契约
box(s, 6.95, 1.72, 5.75, 1.35, fill=RGBColor(0x10, 0x2A, 0x44))
txt(s, 7.15, 1.86, 5.4, 1.1,
    '统一响应（业务失败 HTTP 200 + code 区分）\n{"code":0, "message":"success",\n "data":{...}, "traceId":"..."}',
    size=12, color=WHITE, line_spacing=1.15)
txt(s, 6.95, 3.3, 5.75, 0.32, "权限控制", size=14, bold=True, color=PAL.primary, wrap=False)
txt(s, 6.95, 3.66, 5.75, 1.3,
    "· JWT 无状态认证，登出 jti 进 Redis 黑名单\n· STUDENT / ADMIN 角色授权，管理端全量 ROLE_ADMIN\n· 数据归属校验：他人资源统一 40401，不暴露存在性\n· 登录按 IP 限流，超限 42901（前端 60s 倒计时）",
    size=12, color=PAL.on_bg, line_spacing=1.2)
txt(s, 6.95, 5.15, 5.75, 0.32, "关键错误码", size=14, bold=True, color=PAL.primary, wrap=False)
codes = [("10004", "报告未生成"), ("10005", "状态冲突"), ("40003", "乐观锁冲突"),
         ("40401", "归属隐藏"), ("42901", "登录限流"), ("40002", "参数越界")]
for i, (c, d) in enumerate(codes):
    x = 6.95 + (i % 3) * 1.95; y = 5.52 + (i // 3) * 0.62
    box(s, x, y, 1.8, 0.5, fill=WHITE, line=LINEC)
    txt(s, x + 0.1, y + 0.04, 1.6, 0.24, c, size=11.5, bold=True, color=PAL.accent, wrap=False)
    txt(s, x + 0.1, y + 0.26, 1.6, 0.22, d, size=10, color=PAL.muted, wrap=False)

# ============================================================ S9 交互
s = new_slide()
header(s, "04", "KEY INTERACTION", "关键交互：异步受理 + WebSocket 推送", "回答与 finish 均为异步受理：先落库立即返回，AI 产出经 WS 通知，断线用 REST 对账恢复")
steps = [
    ("1", "提交回答", "POST messages/text → 状态校验 + 条件更新（乐观锁，双击重复提交天然被拒）→ 立即返回 {accepted, roundNo}"),
    ("2", "异步编排", "TurnEngine 异步线程：关键词提取 → FULLTEXT 检索 Top5 知识片段 → 构建评分 / 追问 Prompt"),
    ("3", "AI 调用", "AiProvider 评分 + 追问决策；JSON 结构化校验，失败重试 1 次 → Mock 降级，面试不中断"),
    ("4", "落库推送", "追问 / 下一题落库 → WS 推 FOLLOW_UP / QUESTION；主问题序列 start 时已锁定，防偷题"),
    ("5", "断线恢复", "前端 WS 指数退避重连；REST 对账 GET detail + messages，按消息 ID 去重，不用消息数推断轮次"),
    ("6", "结束收卷", "finish 幂等（兼报告重试入口）→ 报告异步生成：10004 轮询 + REPORT_READY 通知；超时自动收卷"),
]
for i, (n, t, d) in enumerate(steps):
    x = 0.6 + (i % 2) * 6.2; y = 1.95 + (i // 2) * 1.42
    box(s, x, y, 5.9, 1.24, fill=WHITE, line=LINEC)
    box(s, x, y, 0.5, 1.24, fill=PAL.primary)
    txt(s, x, y, 0.5, 1.24, n, size=20, bold=True, color=WHITE,
        align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    txt(s, x + 0.68, y + 0.12, 5.0, 0.3, t, size=13.5, bold=True, color=PAL.primary, wrap=False)
    txt(s, x + 0.68, y + 0.44, 5.05, 0.72, d, size=11, color=PAL.on_bg, line_spacing=1.08)
txt(s, 0.6, 6.42, 2.2, 0.35, "WS 下行消息（7 类）：", size=12.5, bold=True, color=PAL.primary, wrap=False)
msgs = ["QUESTION", "FOLLOW_UP", "TRANSCRIPT", "TIMER", "PROGRESS", "REPORT_READY", "ERROR"]
x = 2.85
for m in msgs:
    w = 0.32 + len(m) * 0.093
    chip(s, x, 6.42, w, m, fill=PAL.secondary, size=10.5, h=0.36)
    x += w + 0.14

# ============================================================ S10 闭环1
s = new_slide()
header(s, "05", "CORE LOOP 1", "核心闭环 ①：文字面试全流程（已完成）")
# 状态机条
states = ["CREATED", "RUNNING", "WAITING_USER ⇄ PROCESSING_AI", "FINISHED / ABORTED / TIMEOUT"]
x = 0.6
ws = [1.7, 1.7, 4.35, 3.55]
for i, (st, w) in enumerate(zip(states, ws)):
    box(s, x, 1.72, w, 0.52, fill=PAL.primary if i < 3 else RGBColor(0x0F, 0x2A, 0x45))
    txt(s, x, 1.72, w, 0.52, st, size=12, bold=True, color=WHITE,
        align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    if i < 3:
        txt(s, x + w, 1.72, 0.35, 0.52, "→", size=16, bold=True, color=PAL.accent,
            align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    x += w + 0.35
txt(s, 0.6, 2.38, 12.1, 0.32, "数据库状态为唯一事实源；条件更新乐观锁防并发；定时器到期自动 TIMEOUT 收卷。", size=12, color=PAL.muted)
cards = [
    ("组卷算法", "题型比例 技术 50% / 项目 20% / 场景 20% / 行为 10% + 难度带 + 技能覆盖贪心抽样；主问题序列 start 事务内一次落库，回答期间不换题。"),
    ("追问规则引擎", "7 条规则：缺失要点补问 · 模糊回答要求举例 · 失分点验证边界 · 覆盖充分升难度 · 连续低分降难度 · 连续高分深挖 · 同题追问 ≥3 强制换题。难度调整只作用于追问。"),
    ("并发与恢复", "状态条件更新防双击重复提交；轮次用尽 / finish / 超时三种收卷路径；WS 断线后 REST 对账恢复，消息按 ID 去重。"),
]
for i, (t, d) in enumerate(cards):
    x = 0.6 + i * 4.13
    box(s, x, 2.9, 3.85, 2.5, fill=WHITE, line=LINEC)
    box(s, x, 2.9, 3.85, 0.5, fill=PAL.secondary)
    txt(s, x + 0.16, 2.9, 3.5, 0.5, t, size=14, bold=True, color=PAL.primary,
        anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    txt(s, x + 0.16, 3.56, 3.53, 1.7, d, size=11.5, color=PAL.on_bg, line_spacing=1.15)
txt(s, 0.6, 5.72, 12.1, 0.32, "Spring 技术点", size=14, bold=True, color=PAL.primary, wrap=False)
techs = ["@Transactional 状态流转", "Bean Validation 参数校验", "全局异常 → 统一错误码",
         "@Scheduled 超时收卷", "Spring WebSocket 推送"]
chip_row(s, 0.6, 6.12, techs, size=11, h=0.42)

# ============================================================ S11 闭环2
s = new_slide()
header(s, "05", "CORE LOOP 2", "核心闭环 ②：评分报告与证据（已完成）")
flow = ["逐题评分\n得分点覆盖率", "难度加权\n六维聚合", "总分合成\n岗位可调权重", "证据快照落库\n查看不调 AI", "历史查询\n分页筛选"]
x = 0.6
for i, f in enumerate(flow):
    box(s, x, 1.78, 2.2, 0.95, fill=PAL.primary if i != 3 else ACCENT_DARK)
    txt(s, x + 0.08, 1.78, 2.04, 0.95, f, size=11.5, bold=True, color=WHITE,
        align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
    if i < 4:
        txt(s, x + 2.2, 1.78, 0.28, 0.95, "→", size=15, bold=True, color=PAL.accent,
            align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    x += 2.48
txt(s, 0.6, 2.92, 12.1, 0.35, "总分 = 内容 × 0.5 + 表达 × 0.3 + 应变 × 0.1 + 匹配 × 0.1（权重按岗位可配置）；六维：technical / depth / logic / match / communication / voice（语音场）。",
    size=12, color=PAL.muted)
cards = [
    ("可解释", "每题附证据句、得分点覆盖与评分理由；证据以快照落库（V7），之后查看不再调 AI，分数可复核。"),
    ("幂等与重试", "finish 幂等，兼作报告失败重试入口；报告异步生成，前端 10004 轮询 + REPORT_READY；重启后报告可确定性重建。"),
    ("并发安全", "报告落库与掌握度更新同事务；掌握度按 (来源会话, 技能) 唯一键幂等（V7），同一场只计入一次。"),
]
for i, (t, d) in enumerate(cards):
    x = 0.6 + i * 4.13
    box(s, x, 3.5, 3.85, 2.0, fill=WHITE, line=LINEC)
    txt(s, x + 0.16, 3.66, 3.5, 0.35, t, size=14, bold=True, color=PAL.primary, wrap=False)
    txt(s, x + 0.16, 4.08, 3.53, 1.3, d, size=11.5, color=PAL.on_bg, line_spacing=1.15)
txt(s, 0.6, 5.82, 12.1, 0.32, "Spring 技术点", size=14, bold=True, color=PAL.primary, wrap=False)
techs = ["@Transactional 报告 + 掌握度", "异步编排（线程池）", "MyBatis-Plus JSON TypeHandler",
         "幂等条件更新", "统一错误码 10004"]
chip_row(s, 0.6, 6.2, techs, size=11, h=0.42)

# ============================================================ S12 闭环3
s = new_slide()
header(s, "05", "CORE LOOP 3", "核心闭环 ③：语音回答 + 知识库 RAG（进行中）", "本周（第 4 周）交付：语音受理与检索注入已联调通过，真实 Provider 三级容错联调中")
txt(s, 0.6, 1.95, 6.0, 0.35, "语音链路（浏览器侧转写，服务端可解释指标）", size=14, bold=True, color=PAL.primary, wrap=False)
vsteps = [("录音", "MediaRecorder webm/opus，600s / 10MB 上限"),
          ("转写", "Web Speech API，可校对；不可用时手工转写降级"),
          ("受理", "multipart 白名单 + 魔数校验，UUID 落盘，异步受理"),
          ("分析", "语速 / 停顿 / 语气词 → voice 维度；音频受保护回放")]
for i, (t, d) in enumerate(vsteps):
    y = 2.4 + i * 0.95
    box(s, 0.6, y, 0.95, 0.78, fill=PAL.primary)
    txt(s, 0.6, y, 0.95, 0.78, t, size=13, bold=True, color=WHITE,
        align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    box(s, 1.7, y, 4.9, 0.78, fill=WHITE, line=LINEC)
    txt(s, 1.86, y, 4.6, 0.78, d, size=11.5, color=PAL.on_bg, anchor=MSO_ANCHOR.MIDDLE)
txt(s, 6.95, 1.95, 5.75, 0.35, "轻量 RAG（不引入向量数据库）", size=14, bold=True, color=PAL.primary, wrap=False)
rsteps = [("关键词提取", "词典法：能力模型 + 知识库 keywords 聚合，最长匹配"),
          ("全文检索", "MySQL ngram FULLTEXT，岗位过滤，Top5 知识片段"),
          ("注入 Prompt", "与参考答案、学生回答一起送评分 / 出题；管理端新增片段即被检索")]
for i, (t, d) in enumerate(rsteps):
    y = 2.4 + i * 0.95
    box(s, 6.95, y, 1.55, 0.78, fill=ACCENT_DARK)
    txt(s, 6.95, y, 1.55, 0.78, t, size=12, bold=True, color=WHITE,
        align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
    box(s, 8.65, y, 4.05, 0.78, fill=WHITE, line=LINEC)
    txt(s, 8.81, y, 3.75, 0.78, d, size=11, color=PAL.on_bg, anchor=MSO_ANCHOR.MIDDLE)
box(s, 6.95, 5.35, 5.75, 1.0, fill=LIGHT)
txt(s, 7.15, 5.48, 5.4, 0.78,
    "真实 Provider（OpenAI 兼容）：WebClient 30s 超时；三级容错 JSON 容错解析 → 重试 1 次 → Mock 降级 → 连续 3 次失败会话锁定。",
    size=11.5, color=PAL.on_bg, line_spacing=1.12)
txt(s, 0.6, 6.55, 12.1, 0.35, "Spring 技术点：Spring WebClient · Multipart 文件校验 · 拦截器音频归属校验 · 异步线程池编排",
    size=12, color=PAL.muted, wrap=False)

# ============================================================ S13 功能清单
s = new_slide()
header(s, "06", "FEATURES & DEMO", "已完成功能清单与演示说明")
rows = [
    ["功能模块", "完成状态", "演示入口"],
    ["认证 / 个人资料", "已完成", "前端 /login · /profile"],
    ["岗位浏览 / 面试设置", "已完成", "前端 /positions"],
    ["文字面试（追问 / 倒计时 / WS）", "已完成", "前端面试房间"],
    ["六维报告 / 逐题证据", "已完成", "前端报告页"],
    ["历史记录分页", "部分完成", "前端 /history（联调中）"],
    ["语音回答链路", "部分完成", "API api.http（前端第 5 周）"],
    ["知识库检索注入", "已完成", "API + DEBUG 日志"],
    ["管理端：题库 / 岗位 / 权重 / 知识", "已完成（API）", "api.http（前端第 6 周）"],
    ["成长曲线 / 推荐 / 资源 / 用户 / 看板", "未开始", "第 5 周（M5）"],
    ["简历分析与个性化面试 / AI 配置", "未开始", "第 5~6 周（增量）"],
]
stat_colors = {"已完成": GREEN, "已完成（API）": GREEN, "部分完成": AMBER, "未开始": PAL.muted}
table(s, 0.6, 1.72, 12.1, rows, [0.40, 0.15, 0.45], row_h=0.375, header_h=0.4,
      font=11.5, header_font=12, col_colors={1: stat_colors})
box(s, 0.6, 6.0, 5.95, 0.95, fill=PAL.primary)
txt(s, 0.8, 6.1, 5.6, 0.78,
    "演示闭环 A（前端页面）：demo01 / 123456\n登录 → 选岗位 → 面试 → 追问 → 报告 → 历史\nhttp://127.0.0.1:5173",
    size=11.5, color=WHITE, line_spacing=1.1)
box(s, 6.75, 6.0, 5.95, 0.95, fill=RGBColor(0x0F, 0x2A, 0x45))
txt(s, 6.95, 6.1, 5.6, 0.78,
    "演示闭环 B（API）：admin / Admin@123456\n题库新增 / 编辑（乐观锁）→ 知识片段注册 → 回答触发检索注入\nIDEA HTTP Client：backend/api.http",
    size=11.5, color=WHITE, line_spacing=1.1)

# ============================================================ S14 测试
s = new_slide()
header(s, "07", "TESTING", "测试与初步运行情况")
cards = [
    {"kicker": "后端单元 + 集成", "value": "196 / 196", "desc": "41 个测试类（22 个集成）"},
    {"kicker": "JaCoCo 行覆盖", "value": "84.2%", "desc": "核心包门禁 ≥60% 已固化"},
    {"kicker": "前端单测 / E2E", "value": "118 · 6/6", "desc": "Playwright 主流程用例"},
]
for i, c in enumerate(cards):
    add_metric_card(s, origin=(Inches(0.6 + i * 4.13), Inches(1.72)), size=(Inches(3.85), Inches(1.45)),
                    content=c, style=STYLE)
rows = [
    ["典型用例", "预期", "结果"],
    ["TC-02 重复 start / 双击提交回答", "10005 状态冲突，条件更新拒绝", "通过"],
    ["TC-04 学生访问他人会话 / 报告", "40401，不暴露资源存在性", "通过"],
    ["TC-05 报告未生成时查询 + finish 重试", "10004 轮询，finish 幂等重建", "通过"],
    ["TC-06 模糊回答 / 同题追问 ≥3", "触发举例追问 / 强制换题", "通过"],
    ["TC-07 管理端编辑题目版本冲突", "40003，提示刷新重试", "通过"],
    ["TC-09 伪造扩展名音频上传", "魔数校验拒绝 40001", "通过"],
]
table(s, 0.6, 3.4, 7.3, rows, [0.44, 0.42, 0.14], row_h=0.42, header_h=0.4, font=11,
      col_colors={2: {"通过": GREEN}})
txt(s, 8.2, 3.4, 4.5, 0.32, "主要问题与修复", size=14, bold=True, color=PAL.primary, wrap=False)
fixes = [
    ("已修复", "报告证据每次查看实时调 AI，慢且不稳定 → V7 证据快照列，查看零 AI 调用"),
    ("已修复", "并发 finish 掌握度重复写入 → V7 (来源会话,技能) 唯一键 + 幂等"),
    ("已修复", "面试时长刷新后丢失 → V7 时长持久化列"),
    ("进行中", "真实模型 JSON 偶发 markdown 代码围栏 → 容错解析器完善中（本周）"),
]
for i, (st, d) in enumerate(fixes):
    y = 3.8 + i * 0.78
    chip(s, 8.2, y, 0.95, st, fill=GREEN if st == "已修复" else AMBER, color=WHITE, size=10.5, h=0.32)
    txt(s, 9.3, y - 0.04, 3.4, 0.74, d, size=10.5, color=PAL.on_bg, line_spacing=1.05)
txt(s, 0.6, 6.55, 12.1, 0.4, "测试计划：单元（评分/组卷/状态机/脱敏）→ 集成（鉴权/归属/事务）→ E2E（学生/管理员主路径）→ AI 质量抽测（40 条，80% 分差 ≤15，M6 执行）。",
    size=11.5, color=PAL.muted)

# ============================================================ S15 甘特
s = new_slide()
header(s, "08", "ORGANIZATION & SCHEDULE", "项目分工与更新后的甘特图")
members = [("李明泽", "总体方案 · 数据库 · 认证安全 · 管理端接口 · 文档进度"),
           ("刘宏硕", "面试引擎 · 追问规则 · AI Provider · 评分报告 · 知识 RAG"),
           ("林振荣", "前端全部页面 · 语音交互 · 测试计划与 E2E · 部署编排")]
for i, (n, r) in enumerate(members):
    x = 0.6 + i * 4.13
    box(s, x, 1.62, 3.85, 0.62, fill=WHITE, line=LINEC)
    txt(s, x + 0.12, 1.62, 0.95, 0.62, n, size=13, bold=True, color=PAL.primary,
        anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    txt(s, x + 1.1, 1.62, 2.68, 0.62, r, size=9.5, color=PAL.on_bg, anchor=MSO_ANCHOR.MIDDLE)
# 手绘甘特：左列任务名 + 周列条形（组件行高不足以容纳标签+双条，改用原语）
G_TASKS = [
    # (group, label, ps, pe, ast, aen, value)
    ("后端", "M1 认证题库", 1, 1, 1, 1, None),
    ("后端", "M2 文字面试", 2, 2, 2, 2, None),
    ("后端", "M3 评分报告", 3, 3, 3, 3, None),
    ("后端", "M4 语音+RAG", 4, 4, 4, 4, "60%"),
    ("后端", "M5 成长+管理", 5, 5, None, None, None),
    ("后端", "M6 测试部署", 6, 6, None, None, None),
    ("增量", "R1~R2 简历上传分析", 5, 5, None, None, None),
    ("增量", "R3~R4+V9 个性化·配置", 6, 6, None, None, None),
    ("增量", "RF 简历前端", 7, 7, None, None, None),
    ("前端", "F1~F2 基座+面试", 2, 3, 2, 3, None),
    ("前端", "F3 报告历史", 4, 4, 4, 4, "70%"),
    ("前端", "F4~F6 语音·管理·收口", 5, 7, None, None, None),
    ("质量", "部署·演练·文档", 6, 7, None, None, None),
]
G_COLS = ["W1 10.28", "W2 11.04", "W3 11.11", "W4 11.18", "W5 11.25", "W6 12.02", "缓冲 12.09"]
gx0, gy0 = 0.6, 2.42          # 区域左上
rail_w, lbl_w = 0.42, 2.05
chart_x = gx0 + rail_w + lbl_w
chart_w = 12.73 - chart_x
col_w = chart_w / 7
head_h = 0.34
row_h = 0.27
body_y = gy0 + head_h + 0.06
PLAN_C = RGBColor(0xB9, 0xCC, 0xE0)
# 列头
for i, c in enumerate(G_COLS):
    cx = chart_x + i * col_w
    box(s, cx + 0.06, gy0, col_w - 0.12, head_h, fill=LIGHT)
    txt(s, cx + 0.06, gy0, col_w - 0.12, head_h, c, size=10, bold=True, color=PAL.primary,
        align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE, wrap=False)
# 网格竖线
for i in range(8):
    connector(s, chart_x + i * col_w, body_y, chart_x + i * col_w, body_y + 13 * row_h,
              color=LINEC, w=0.5)
# 组rail
gidx = {}
for i, t in enumerate(G_TASKS):
    gidx.setdefault(t[0], [i, i])[1] = i
G_TONE = {"后端": PAL.primary, "增量": PAL.accent, "前端": RGBColor(0x2E, 0x6B, 0x5E), "质量": PAL.muted}
for g, (a, b) in gidx.items():
    gy = body_y + a * row_h
    gh = (b - a + 1) * row_h
    rb = box(s, gx0, gy + 0.02, rail_w - 0.06, gh - 0.04, fill=G_TONE[g])
    tf = rb.text_frame; tf.word_wrap = False
    tf.vertical_anchor = MSO_ANCHOR.MIDDLE
    tf.margin_left = 0; tf.margin_right = 0; tf.margin_top = 0; tf.margin_bottom = 0
    bodyPr = tf._txBody.find(qn('a:bodyPr')); bodyPr.set('vert', 'eaVert')
    p = tf.paragraphs[0]; p.alignment = PP_ALIGN.CENTER
    r = p.add_run(); r.text = g; r.font.size = Pt(11); r.font.bold = True
    r.font.name = FONTS.body
    r.font.color.rgb = PAL.on_bg if g == "增量" else WHITE
# 行
for i, (g, label, ps, pe, ast, aen, val) in enumerate(G_TASKS):
    ry = body_y + i * row_h
    txt(s, gx0 + rail_w + 0.08, ry, lbl_w - 0.12, row_h, label, size=10, color=PAL.on_bg,
        anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    bh = 0.155
    by = ry + (row_h - bh) / 2
    if ps is not None:
        box(s, chart_x + (ps - 1) * col_w + 0.03, by, (pe - ps + 1) * col_w - 0.06, bh, fill=PLAN_C)
    if ast is not None:
        ab = box(s, chart_x + (ast - 1) * col_w + 0.03, by, (aen - ast + 1) * col_w - 0.06, bh,
                 fill=PAL.primary)
        if val:
            txt(s, chart_x + (ast - 1) * col_w + 0.12, by, (aen - ast + 1) * col_w - 0.2, bh,
                val, size=9, bold=True, color=WHITE, anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    connector(s, gx0, ry + row_h, 12.73, ry + row_h, color=LIGHT, w=0.5)
# 图例
ly = body_y + 13 * row_h + 0.1
box(s, chart_x, ly + 0.03, 0.16, 0.16, fill=PAL.primary)
txt(s, chart_x + 0.24, ly, 1.2, 0.24, "实际进度", size=10, color=PAL.muted, wrap=False)
box(s, chart_x + 1.5, ly + 0.03, 0.16, 0.16, fill=PLAN_C)
txt(s, chart_x + 1.74, ly, 1.2, 0.24, "计划", size=10, color=PAL.muted, wrap=False)
txt(s, chart_x + 3.0, ly, 6.5, 0.24, "深色条内百分比 = 本周进行中任务的完成度", size=10, color=PAL.muted, wrap=False)
txt(s, 0.6, 6.88, 12.1, 0.3, "第三次答辩预计 12 月中旬，缓冲周用于增量收口、全链路测试与答辩排练。",
    size=10.5, color=PAL.muted, wrap=False)

# ============================================================ S16 对比风险计划
s = new_slide()
header(s, "08", "PROGRESS & RISK & NEXT", "进度对比 · 风险 · 下一阶段计划")
cols = [
    ("与第一次计划对比", PAL.primary, [
        "主流程 M1~M3 按期完成，无关键路径延误",
        "M4 本周进行中，处于计划窗口内",
        "增量功能由\u201c待定排期\u201d明确为第 5~6 周 + 缓冲周",
        "前端随业务链路并行，F1~F2 已交付",
        "总体进度约 55%，与六周计划基本一致",
    ]),
    ("风险与对策", AMBER, [
        "真实大模型 API Key 未到位 → 本地 stub 协议级验证 + Mock 兜底，答辩前申请 key 实测",
        "增量排期压缩 → 复用状态机 / Provider / 异步编排模式；简历前端收敛为核心页面",
        "Web Speech 浏览器兼容 → 手工转写 / 纯文字降级",
        "E2E 与登录限流冲突 → 测试环境放宽限流参数",
    ]),
    ("第三次答辩前完成", GREEN, [
        "功能：M5 / M6 + 简历 R1~R4 + 用户 AI 配置 + 前端 F4~F6 / RF",
        "测试：mvn verify 全量 + 覆盖率门禁 + AI 抽测 40 条 + E2E 全链路",
        "部署：五服务 Docker Compose + Nginx + 断网离线演练",
        "文档：验收报告 + 演示脚本 + 终版汇报材料",
    ]),
]
for i, (t, c, items) in enumerate(cols):
    x = 0.6 + i * 4.13
    box(s, x, 1.78, 3.85, 4.9, fill=WHITE, line=LINEC)
    box(s, x, 1.78, 3.85, 0.52, fill=c)
    txt(s, x + 0.16, 1.78, 3.5, 0.52, t, size=14.5, bold=True, color=WHITE,
        anchor=MSO_ANCHOR.MIDDLE, wrap=False)
    yy = 2.5
    for it in items:
        tb = txt(s, x + 0.16, yy, 3.53, 1.0, "· " + it, size=11.5, color=PAL.on_bg, line_spacing=1.1)
        # estimate height by chars per line (~19 CJK chars per line at 11.5pt in 3.53in)
        import math
        n_lines = max(1, math.ceil(len(it) / 18))
        yy += 0.24 * n_lines + 0.18
txt(s, 0.6, 6.85, 12.1, 0.3, "结论：主闭环已可演示，进度可控；剩余工作集中在个性化成长、增量功能与质量收口，均有明确排期与降级预案。",
    size=12, bold=True, color=PAL.primary, wrap=False)

# ============================================================ S17 结束
s = new_slide(bg=PAL.primary)
txt(s, 0.9, 1.5, 11.5, 0.4, "SUMMARY", size=14, bold=True, color=RGBColor(0x9F, 0xBE, 0xE0), wrap=False)
txt(s, 0.9, 2.0, 11.5, 1.0, "主闭环已贯通，增量有排期", size=38, bold=True, color=WHITE, wrap=False)
lines = [
    "文字面试 → 动态追问 → 六维报告 → 历史，全链路可现场演示（Mock 离线不依赖外网）",
    "语音与知识库 RAG 本周收口；成长推荐、简历个性化按第 5~6 周计划推进",
    "测试与覆盖率门禁随开发持续执行，第三次答辩前完成全量验收与部署演练",
]
for i, ln in enumerate(lines):
    box(s, 0.9, 3.35 + i * 0.78, 0.14, 0.14, fill=PAL.accent)
    txt(s, 1.25, 3.26 + i * 0.78, 11.2, 0.6, ln, size=15, color=RGBColor(0xCA, 0xDC, 0xFC))
txt(s, 0.9, 6.0, 11.5, 0.5, "汇报完毕，请老师批评指正", size=22, bold=True, color=WHITE, wrap=False)
txt(s, 0.9, 6.7, 11.5, 0.35, "李明泽 · 刘宏硕 · 林振荣 ｜ 2026-11-19", size=12,
    color=RGBColor(0x9F, 0xBE, 0xE0), wrap=False)

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "第二次汇报.pptx")
prs.save(OUT)
print("saved", OUT, "slides:", len(prs.slides.__iter__.__self__._sldIdLst))