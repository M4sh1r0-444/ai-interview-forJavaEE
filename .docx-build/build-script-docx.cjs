// 从 markdown 讲稿生成 docx（copywriting/演讲稿场景：无封面目录、单节、行距 400、微软雅黑正文）
const fs = require("fs");
const path = require("path");
const {
  Document, Packer, Paragraph, TextRun, Table, TableRow, TableCell,
  PageBreak, Header, Footer, PageNumber, AlignmentType, HeadingLevel,
  WidthType, BorderStyle, ShadingType, PageOrientation,
} = require("docx");

const ROOT = path.resolve(__dirname, "..");
const MD = path.join(ROOT, "交付文件", "AI模拟面试与能力提升平台_汇报讲稿_10分钟.md");
const OUT = process.argv[2] || path.join(ROOT, "交付文件", "AI模拟面试与能力提升平台_汇报讲稿_10分钟.docx");

const P = {
  primary: "1A1A1A", body: "333333", secondary: "666666", muted: "999999",
  accent: "E85D3A", surface: "FFF8F5", rule: "DDDDDD", tableHead: "F1F5F9",
};
const F_BODY = { ascii: "Calibri", hAnsi: "Calibri", eastAsia: "Microsoft YaHei" };
const F_HEAD = { ascii: "Calibri", hAnsi: "Calibri", eastAsia: "SimHei" };
const LINE = 400;

// 关键句高亮（与 md 正文逐字一致；只做加粗 + 强调色）
const HIGHLIGHTS = [
  "知道本次问题在哪里，以及下一次该练什么", "不承诺就业率、提分幅度",
  "Java 后端和 Web 前端两个岗位", "PDF、DOCX、MD、TXT", "不纳入范围",
  "六个环节", "简历是可选输入",
  "前后端分离的 Spring Boot 单体架构", "Java 17、Spring MVC、Spring Security 和 MyBatis-Plus", "真实模型与 Mock 可切换",
  "12 张业务表", "51 个 REST 接口", "1 个 WebSocket 端点",
  "5 到 8 道主问题", "技术 50%、项目 20%、场景 20%、行为 10%", "主问题在开始时一次性锁定", "最多追问 3 次", "先落库再调 AI",
  "MySQL 全文检索加岗位技能标签过滤", "3 到 5 条知识片段", "AiProvider", "Mock 规则实现兜底", "模型只做生成和评估，不越权",
  "内容 50%、表达 30%、应变 10%、岗位匹配 10%", "文字报告 5 维", "第 6 维语音表现", "旧值乘 0.7 加本次乘 0.3", "100 减掌握度、再乘岗位技能权重",
  "技能匹配和项目经历各 25%，表达规范 20%，基础信息、教育背景、实践经历各 10%", "3 到 8 条带原文证据的建议",
  "低于 40 为高风险，40 到 69 为中，70 以上为低", "保留原题 ID、考查点和评分基准",
  "MediaRecorder 录音，Web Speech API 转写", "不做情绪识别",
  "五个服务", "AES-256-GCM", "模型调用重试后降级 Mock",
  "每岗至少 20 题、覆盖 4 类题型", "至少 80% 的样本与人工基准分差不超过 15 分", "不低于 60%", "70%、分支 60%", "计划目标，不是实测结果",
  "李明泽", "刘宏硕", "林振荣", "六周",
  "后端分层、权限控制、数据建模、实时通信和 AI 服务集成",
];
const esc = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
const HL_RE = new RegExp("(" + [...HIGHLIGHTS].sort((a, b) => b.length - a.length).map(esc).join("|") + ")", "g");
const hlSet = new Set(HIGHLIGHTS);
const hit = new Set();

// ---------- 解析 markdown ----------
const raw = fs.readFileSync(MD, "utf8").replace(/\r\n/g, "\n");
let title = "";
const notes = [];
const sections = [];
let cur = null;
for (const ln of raw.split("\n")) {
  if (!title && ln.startsWith("# ")) { title = ln.slice(2).trim(); continue; }
  if (ln.startsWith("## ")) { cur = { heading: ln.slice(3).trim(), lines: [] }; sections.push(cur); continue; }
  if (!cur) { if (ln.startsWith("> ")) notes.push(ln.slice(2).trim()); continue; }
  if (ln.trim() === "---") continue;
  cur.lines.push(ln);
}
function blocksOf(sec) {
  const blocks = [];
  let buf = [];
  const flush = () => { if (buf.length) { blocks.push(buf.join("")); buf = []; } };
  for (const ln of sec.lines) {
    if (ln.trim() === "") { flush(); continue; }
    if (ln.trim().startsWith("|")) { flush(); blocks.push({ tableRow: ln.trim() }); continue; }
    buf.push(ln.trim());
  }
  flush();
  return blocks;
}

// ---------- 组件 ----------
const run = (text, o = {}) => new TextRun({ text, font: F_BODY, size: 24, color: P.body, ...o });

function bodyRuns(text) {
  return text.split(HL_RE).filter((s) => s !== "").map((seg) => {
    if (hlSet.has(seg)) { hit.add(seg); return run(seg, { bold: true, color: P.accent }); }
    return run(seg);
  });
}
function bodyPara(text, extra = [], keepNext = false) {
  return new Paragraph({
    alignment: AlignmentType.LEFT,
    keepNext,
    spacing: { before: 200, after: 200, line: LINE },
    children: [...bodyRuns(text), ...extra],
  });
}
function cuePara(text) {
  return new Paragraph({
    alignment: AlignmentType.RIGHT,
    spacing: { before: 40, after: 160, line: LINE },
    children: [run(text, { size: 20, color: P.muted })],
  });
}
function slideHeading(heading) {
  const m = heading.match(/^(第\s*\d+\s*页)\s*[·•]\s*(.+?)（(约\s*\d+\s*秒)）$/);
  const children = m
    ? [
        new TextRun({ text: m[1], bold: true, size: 28, color: P.accent, font: F_HEAD }),
        new TextRun({ text: "\u3000" + m[2], bold: true, size: 28, color: P.primary, font: F_HEAD }),
        new TextRun({ text: "\u3000" + m[3], size: 21, color: P.secondary, font: F_BODY }),
      ]
    : [new TextRun({ text: heading, bold: true, size: 28, color: P.primary, font: F_HEAD })];
  return new Paragraph({
    heading: HeadingLevel.HEADING_1,
    keepNext: true,
    spacing: { before: 480, after: 200, line: LINE },
    border: { bottom: { style: BorderStyle.SINGLE, size: 6, color: P.rule, space: 4 } },
    children,
  });
}

function notesBox(items) {
  const cellChildren = [
    new Paragraph({
      spacing: { before: 0, after: 80, line: LINE },
      children: [run("讲稿说明", { bold: true, size: 21, color: P.accent })],
    }),
    ...items.map((t, i) => new Paragraph({
      spacing: { before: 40, after: i === items.length - 1 ? 0 : 40, line: LINE },
      children: [run(t, { size: 20, color: P.secondary })],
    })),
  ];
  const none = { style: BorderStyle.NONE, size: 0, color: "FFFFFF" };
  return new Table({
    width: { size: 100, type: WidthType.PERCENTAGE },
    borders: {
      top: none, bottom: none, right: none, insideHorizontal: none, insideVertical: none,
      left: { style: BorderStyle.SINGLE, size: 24, color: P.accent },
    },
    rows: [new TableRow({
      cantSplit: true,
      children: [new TableCell({
        width: { size: 100, type: WidthType.PERCENTAGE },
        shading: { type: ShadingType.CLEAR, fill: P.surface },
        margins: { top: 140, bottom: 140, left: 240, right: 200 },
        children: cellChildren,
      })],
    })],
  });
}

function timeTable(rows) {
  const cells = rows.map((r) => r.replace(/^\||\|$/g, "").split("|").map((c) => c.trim()));
  const data = cells.filter((c) => !c.every((x) => /^:?-{2,}:?$/.test(x)));
  const header = data[0];
  const body = data.slice(1);
  const widths = [15, 60, 25];
  const aligns = [AlignmentType.CENTER, AlignmentType.LEFT, AlignmentType.CENTER];
  const mkCell = (text, i, { head = false, bold = false, fill } = {}) => new TableCell({
    width: { size: widths[i], type: WidthType.PERCENTAGE },
    margins: { top: 70, bottom: 70, left: 140, right: 140 },
    ...(fill ? { shading: { type: ShadingType.CLEAR, fill } } : {}),
    children: [new Paragraph({
      alignment: aligns[i],
      spacing: { before: 0, after: 0, line: LINE },
      children: [run(text || "\u2014", { size: 21, bold: head || bold, color: head ? P.primary : P.body })],
    })],
  });
  const line = (color, size = 4) => ({ style: BorderStyle.SINGLE, size, color });
  return new Table({
    width: { size: 100, type: WidthType.PERCENTAGE },
    borders: {
      top: line("9AA6B2", 8), bottom: line("9AA6B2", 8),
      left: { style: BorderStyle.NONE, size: 0, color: "FFFFFF" }, right: { style: BorderStyle.NONE, size: 0, color: "FFFFFF" },
      insideHorizontal: line("D9DEE4"), insideVertical: { style: BorderStyle.NONE, size: 0, color: "FFFFFF" },
    },
    rows: [
      new TableRow({ tableHeader: true, cantSplit: true, children: header.map((t, i) => mkCell(t, i, { head: true, fill: P.tableHead })) }),
      ...body.map((r) => {
        const isTotal = r.some((x) => x.includes("**"));
        const clean = r.map((x) => x.replace(/\*\*/g, ""));
        return new TableRow({ cantSplit: true, children: clean.map((t, i) => mkCell(t, i, { bold: isTotal, fill: isTotal ? "FAFAFA" : undefined })) });
      }),
    ],
  });
}

// ---------- 组装 ----------
const children = [];

// 标题区
children.push(new Paragraph({
  alignment: AlignmentType.CENTER,
  spacing: { before: 200, after: 60, line: LINE },
  children: [new TextRun({ text: "AI 模拟面试与能力提升平台", bold: true, size: 36, color: P.primary, font: F_HEAD })],
}));
children.push(new Paragraph({
  alignment: AlignmentType.CENTER,
  spacing: { before: 0, after: 100, line: LINE },
  children: [
    new TextRun({ text: "规划方案汇报讲稿", bold: true, size: 30, color: P.primary, font: F_HEAD }),
    new TextRun({ text: "\u3000约 10 分钟", size: 24, color: P.secondary, font: F_BODY }),
  ],
}));
children.push(new Paragraph({
  alignment: AlignmentType.CENTER,
  spacing: { before: 0, after: 280, line: LINE },
  border: { bottom: { style: BorderStyle.SINGLE, size: 8, color: P.accent, space: 10 } },
  children: [run("JavaEE 课程设计\u3000｜\u3000小组成员：李明泽\u3000刘宏硕\u3000林振荣", { size: 20, color: P.secondary })],
}));

// 讲稿说明
children.push(notesBox(notes));
children.push(new Paragraph({ spacing: { before: 0, after: 120, line: LINE }, children: [run("", { size: 8 })] }));

// 正文各页 + 附表
const slideSecs = sections.filter((s) => !s.heading.startsWith("附"));
const appendixSecs = sections.filter((s) => s.heading.startsWith("附"));

slideSecs.forEach((sec, si) => {
  children.push(slideHeading(sec.heading));
  const blocks = blocksOf(sec).filter((b) => typeof b === "string");
  const isLastSlide = si === slideSecs.length - 1;
  blocks.forEach((text, bi) => {
    const isLastBlock = bi === blocks.length - 1;
    if (text === "【翻页】") { children.push(cuePara(text)); return; }
    // 最后一页最后一段后分页，附表另起一页
    const extra = isLastSlide && isLastBlock && appendixSecs.length ? [new PageBreak()] : [];
    // 紧跟【翻页】提示的段落与提示同页，避免提示被孤立到下一页顶部
    const beforeCue = blocks[bi + 1] === "【翻页】";
    children.push(bodyPara(text, extra, beforeCue));
  });
});

appendixSecs.forEach((sec) => {
  children.push(new Paragraph({
    heading: HeadingLevel.HEADING_1,
    keepNext: true,
    spacing: { before: 120, after: 200, line: LINE },
    border: { bottom: { style: BorderStyle.SINGLE, size: 6, color: P.rule, space: 4 } },
    children: [new TextRun({ text: sec.heading, bold: true, size: 28, color: P.primary, font: F_HEAD })],
  }));
  const rows = blocksOf(sec).filter((b) => b && b.tableRow).map((b) => b.tableRow);
  if (rows.length) children.push(timeTable(rows));
  children.push(new Paragraph({
    spacing: { before: 160, after: 0, line: LINE },
    children: [run("建议用时按每分钟 270 字左右估算，合计 10:00；现场可根据老师提问节奏压缩第 11、12 页，优先保证第 7 至 10 页核心设计讲透。", { size: 20, color: P.secondary })],
  }));
});

const doc = new Document({
  creator: "课程设计小组",
  title: "AI 模拟面试与能力提升平台 规划方案汇报讲稿",
  styles: {
    default: {
      document: { run: { font: F_BODY, size: 24, color: P.body }, paragraph: { spacing: { line: LINE } } },
      heading1: {
        run: { font: F_HEAD, size: 28, bold: true, color: P.primary },
        paragraph: { spacing: { before: 480, after: 200, line: LINE }, outlineLevel: 0 },
      },
    },
  },
  sections: [{
    properties: {
      page: {
        size: { width: 11906, height: 16838, orientation: PageOrientation.PORTRAIT },
        margin: { top: 1440, bottom: 1440, left: 1701, right: 1417 },
      },
    },
    headers: {
      default: new Header({ children: [new Paragraph({
        alignment: AlignmentType.RIGHT,
        spacing: { line: LINE },
        children: [run("AI 模拟面试与能力提升平台 · 规划方案汇报讲稿", { size: 18, color: P.muted })],
      })] }),
    },
    footers: {
      default: new Footer({ children: [new Paragraph({
        alignment: AlignmentType.CENTER,
        spacing: { line: LINE },
        children: [new TextRun({ children: [PageNumber.CURRENT], size: 18, color: P.muted, font: F_BODY })],
      })] }),
    },
    children,
  }],
});

Packer.toBuffer(doc).then((buf) => {
  fs.writeFileSync(OUT, buf);
  const missed = HIGHLIGHTS.filter((h) => !hit.has(h));
  console.log("written:", OUT, `(${buf.length} bytes)`);
  console.log("sections:", sections.length, "| notes:", notes.length, "| highlights hit:", hit.size, "/", HIGHLIGHTS.length);
  if (missed.length) console.log("UNMATCHED highlights:", missed);
});
