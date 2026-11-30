// AI 模拟面试与能力提升平台 —— 第二次汇报材料（Word）
const fs = require("fs");
const path = require("path");
const {
  Document, Packer, Paragraph, TextRun, HeadingLevel, AlignmentType, PageBreak,
  Table, TableRow, TableCell, WidthType, ShadingType, BorderStyle, ImageRun,
  Header, Footer, PageNumber, LevelFormat, VerticalAlign, TableOfContents,
} = require("docx");

const FONT = "Hiragino Sans GB";
const PRIMARY = "163A5F", ACCENT = "C25A17", MUTED = "6B7280", INK = "111827";
const GREEN = "2E7D32", AMBER = "B45309", LIGHT = "EEF3FA", BORDER = "B9C6D6";
const USABLE = 9072; // A4 - 2*2.5cm

const R = (text, o = {}) => new TextRun({ text, font: FONT, size: o.size || 21, bold: o.bold, color: o.color || INK, italics: o.italics });
const P = (text, o = {}) => new Paragraph({
  children: Array.isArray(text) ? text : [R(text, o)],
  spacing: { after: o.after ?? 120, before: o.before ?? 0, line: o.line ?? 300 },
  alignment: o.align, indent: o.indent,
});
const H1 = (t) => new Paragraph({ keepNext: true, heading: HeadingLevel.HEADING_1, children: [R(t, { size: 30, bold: true, color: PRIMARY })], spacing: { before: 320, after: 180 } });
const H2 = (t) => new Paragraph({ keepNext: true, heading: HeadingLevel.HEADING_2, children: [R(t, { size: 25, bold: true, color: PRIMARY })], spacing: { before: 240, after: 120 } });
const H3 = (t) => new Paragraph({ keepNext: true, heading: HeadingLevel.HEADING_3, children: [R(t, { size: 22, bold: true, color: INK })], spacing: { before: 180, after: 100 } });
const BULLET = (t) => new Paragraph({ numbering: { reference: "bullets", level: 0 }, children: [R(t)], spacing: { after: 80, line: 300 } });
const NOTE = (t) => P(t, { size: 18, color: MUTED, after: 160 });
const PB = () => new Paragraph({ children: [new PageBreak()] });

function cell(text, w, o = {}) {
  const lines = String(text).split("\n");
  return new TableCell({
    width: { size: w, type: WidthType.DXA },
    shading: { type: ShadingType.CLEAR, fill: o.fill || "FFFFFF" },
    verticalAlign: VerticalAlign.CENTER,
    margins: { top: 50, bottom: 50, left: 90, right: 90 },
    children: lines.map(ln => new Paragraph({
      keepNext: o.keepNext || false,
      children: [R(ln, { size: o.size || 18, bold: o.bold, color: o.color || INK })],
      spacing: { after: 0, line: 260 }, alignment: o.align,
    })),
  });
}
function T(headers, rows, widths, o = {}) {
  const sum = widths.reduce((a, b) => a + b, 0);
  const ws = widths.map(w => Math.round(w / sum * USABLE));
  const trs = [new TableRow({
    cantSplit: true,
    tableHeader: true,
    children: headers.map((h, j) => cell(h, ws[j], { fill: PRIMARY, color: "FFFFFF", bold: true, size: 18 })),
  })];
  rows.forEach((row, i) => {
    trs.push(new TableRow({
      cantSplit: true,
      children: row.map((c, j) => {
        const co = (o.colColors && o.colColors[j]) || {};
        const color = co[String(c)] || INK;
        return cell(c, ws[j], { fill: i % 2 ? LIGHT : "FFFFFF", size: o.size || 18, color, bold: co.bold && co.bold.includes(String(c)), keepNext: o.keep && i < rows.length - 1 });
      }),
    }));
  });
  return new Table({
    width: { size: USABLE, type: WidthType.DXA }, columnWidths: ws, rows: trs,
    borders: {
      top: { style: BorderStyle.SINGLE, size: 4, color: BORDER }, bottom: { style: BorderStyle.SINGLE, size: 4, color: BORDER },
      left: { style: BorderStyle.SINGLE, size: 4, color: BORDER }, right: { style: BorderStyle.SINGLE, size: 4, color: BORDER },
      insideHorizontal: { style: BorderStyle.SINGLE, size: 2, color: BORDER }, insideVertical: { style: BorderStyle.SINGLE, size: 2, color: BORDER },
    },
  });
}
function IMG(file, w, h, caption) {
  const out = [new Paragraph({
    alignment: AlignmentType.CENTER, spacing: { before: 120, after: 60 },
    children: [new ImageRun({ type: "png", data: fs.readFileSync(path.join(__dirname, file)), transformation: { width: w, height: h } })],
  })];
  if (caption) out.push(new Paragraph({ alignment: AlignmentType.CENTER, children: [R(caption, { size: 18, color: MUTED })], spacing: { after: 160 } }));
  return out;
}
const SPACER = () => P("", { after: 60 });

// ---------------- 数据 ----------------
const feedbackRows = [
  ["功能范围偏大，建议优先保证主业务闭环", "将简历分析、个性化面试、用户级 AI 配置明确为增量功能，在主流程稳定后（第 5 周起）排期；六周计划先交付面试—报告主链路", "已按此执行：M1~M3 主流程先行完成，增量功能未提前占用主流程工期"],
  ["AI 评分需要可解释、可复核，不能是黑盒分数", "逐题评分附证据句、得分点覆盖与评分理由；证据以快照落库（V7 迁移增加 question_evidence_json 列），报告查看不再实时调用 AI", "已实现：报告页逐题证据可展开，历史报告打开零 AI 调用"],
  ["现场演示依赖外网与 API Key，风险高", "AiProvider 接口双实现：Mock 规则实现默认启用，离线可完整演示；真实模型三级容错；断网离线演练纳入 M6 验收项", "Mock 全链路已贯通（面试→报告→历史）；离线演练排在第 6 周"],
  ["难度动态调整可能造成\u201c答题中途换题\u201d，考核基准不稳定", "主问题序列在 start 组卷时一次性落库锁定，回答期间不漂移；难度升降只作用于追问难度与提示强度", "已实现：组卷事务内预写主问题，集成测试覆盖重复 start 与并发提交"],
  ["验收指标要可量化、可检查", "后端行覆盖率门禁 ≥60% 固化进构建；AI 质量抽测 40 条、目标 80% 样本人工分差 ≤15；E2E 用例清单写入开发计划", "覆盖率门禁已生效（当前 84.2%）；AI 抽测与全量 E2E 排在 M6"],
];

const moduleRows = [
  ["auth", "认证、用户、JWT、Spring Security 接入", "已完成"],
  ["position", "岗位与能力模型（技能权重、评分权重）", "已完成"],
  ["question", "题库实体与组卷算法", "已完成"],
  ["interview", "会话状态机、TurnEngine 编排、追问规则、WebSocket、定时器、音频存储", "已完成（语音部分联调中）"],
  ["ai", "AiProvider 双实现（Mock / OpenAI 兼容）、PromptBuilder、JSON 容错解析", "已完成（真实 Provider 容错联调中）"],
  ["knowledge", "知识片段、FULLTEXT 检索、关键词词典", "已完成"],
  ["assessment", "逐题评分、六维聚合、语音指标、报告生成", "已完成"],
  ["admin", "管理端接口：题库、岗位权重、知识片段（资源/用户/看板待补全）", "部分完成"],
  ["growth", "掌握度更新、成长曲线、个性化推荐、历史", "历史已完成；曲线/推荐第 5 周"],
  ["resume", "简历上传解析、PII 脱敏、六维分析、个性化面试集成", "未开始（第 5~6 周）"],
  ["aiconfig", "用户级 AI 服务配置（Key 密文存储、按用户路由）", "未开始（第 6 周）"],
  ["common", "统一响应、全局异常、配置、工具、日志", "已完成"],
];

const tableListRows = [
  ["sys_user", "用户与角色", "username 唯一；role 索引；BCrypt 密码散列", "已建（V1）"],
  ["position", "岗位与能力模型", "code 唯一；competency_model_json（技能权重 + 评分权重）", "已建（V1）"],
  ["question", "题库", "(position_id,type,difficulty,status) 组合索引；version 乐观锁；逻辑删", "已建（V1）"],
  ["interview_session", "面试会话", "(user_id,status)、(position_id) 索引；V7 增 planned_duration_minutes", "已建（V1+V7）"],
  ["interview_message", "面试消息", "(session_id,round_no,speaker) 索引；音频路径 + 转写文本", "已建（V1）"],
  ["knowledge_chunk", "知识片段（RAG）", "FULLTEXT ngram(content,keywords)；(position_id,status) 索引", "已建（V1）"],
  ["evaluation_report", "评估报告", "session_id 唯一（一会话一报告）；V7 增 question_evidence_json", "已建（V1+V7）"],
  ["ability_record", "能力掌握度", "(user_id,position_id,skill_code,evaluated_at) 索引；V7 增 (source_session_id,skill_code) 唯一", "已建（V1+V7）"],
  ["learning_resource", "学习资源", "(position_id,skill_code,enabled) 索引；下架非物理删", "已建（V1）"],
  ["resume", "简历主表", "(user_id,deleted)、(position_id) 索引；状态机；逻辑删", "规划（V8）"],
  ["resume_analysis", "简历分析结果", "resume_id 唯一；六维分数 + 分级建议 JSON", "规划（V8）"],
  ["user_ai_config", "用户级 AI 配置", "user_id 唯一；api_key_cipher AES-256-GCM 密文", "规划（V9）"],
];

const sessionFields = [
  ["id", "BIGINT PK 自增", "会话主键"],
  ["user_id / position_id", "BIGINT FK", "归属用户 / 目标岗位"],
  ["mode", "VARCHAR", "TEXT / AUDIO"],
  ["status", "VARCHAR", "CREATED / RUNNING / WAITING_USER / PROCESSING_AI / FINISHED / ABORTED / TIMEOUT"],
  ["planned_rounds / current_round", "INT", "计划轮次 5~8 / 当前轮次（0 起，追问不递增）"],
  ["planned_duration_minutes", "INT（V7）", "用户选择时长 15~60，持久化防刷新丢失"],
  ["difficulty / total_score", "TINYINT / DECIMAL(5,2)", "目标难度 1~5 / 结束回填总分"],
  ["resume_id", "BIGINT NULL（V8 规划）", "个性化面试来源简历，空 = 普通面试"],
];
const messageFields = [
  ["id", "BIGINT PK 自增", "消息主键（前端对账去重依据）"],
  ["session_id", "BIGINT FK", "所属会话"],
  ["round_no / speaker", "INT / VARCHAR", "轮次（0 起）/ AI / USER / SYSTEM"],
  ["input_type", "VARCHAR", "TEXT / AUDIO（仅 USER）"],
  ["content_text / asr_text", "TEXT", "文字内容 / 语音转写文本"],
  ["audio_path / audio_duration_ms", "VARCHAR / BIGINT", "受保护音频落盘路径 / 时长"],
  ["question_id / keywords_json", "BIGINT / JSON", "关联题目（逻辑）/ 关键词提取结果"],
];
const reportFields = [
  ["id", "BIGINT PK 自增", "报告主键"],
  ["session_id", "BIGINT FK + UNIQUE", "一会话一报告"],
  ["total_score", "DECIMAL(5,2)", "总分（内容 50% + 表达 30% + 应变 10% + 匹配 10%）"],
  ["dimension_scores_json", "JSON", "六维分数（语音场含 voice）"],
  ["question_evidence_json", "JSON（V7）", "逐题证据快照：证据句 / 得分点覆盖 / 评分理由"],
  ["strengths_json / weaknesses_json / improvement_plan_json", "JSON", "亮点 / 不足 / 改进建议"],
];
const questionFields = [
  ["id", "BIGINT PK 自增", "题目主键"],
  ["position_id", "BIGINT FK", "所属岗位"],
  ["type / difficulty", "VARCHAR / TINYINT", "TECHNICAL / PROJECT / SCENARIO / BEHAVIORAL；难度 1~5"],
  ["content", "VARCHAR(1000)", "题干"],
  ["skill_tags_json", "JSON", "技能标签（对齐能力模型）"],
  ["key_points_json / deduction_points_json", "JSON", "得分点 / 失分点（评分基准）"],
  ["followup_templates_json", "JSON", "AI 兜底追问模板"],
  ["version / status", "INT / VARCHAR", "乐观锁版本 / ENABLED / DISABLED 逻辑删"],
];

const errRows = [
  ["0", "200", "成功"],
  ["10001 / 10002 / 10003", "200", "用户名已存在 / 用户名或密码错误（不区分）/ 账号已禁用"],
  ["10004", "200", "报告尚未生成（前端轮询；finish 可幂等重试）"],
  ["10005", "200", "面试状态冲突（非法状态转换，如重复 start）"],
  ["10006~10011", "200", "简历与 AI 配置域错误码（随增量功能启用：分析中 / 分析失败 / 解析失败 / 未分析 / 超限 / 缺 Key）"],
  ["40001 / 40002", "400", "参数校验失败 / 参数超出范围（rounds、难度、时长越界等）"],
  ["40003", "200", "乐观锁版本冲突（管理端刷新重试）"],
  ["40101 / 40301", "401 / 403", "未登录或 Token 无效 / 角色不足"],
  ["40400 / 40401", "404 / 200", "未知路径 / 资源不存在或不属于当前用户（归属隐藏，不暴露存在性）"],
  ["40501 / 41501", "405 / 415", "方法不支持 / Content-Type 不支持"],
  ["42901", "429", "请求过于频繁（登录按 IP 限流）"],
  ["50001", "500", "服务器内部错误（返回 traceId 便于排查）"],
];

const apiAuth = [
  ["POST", "/api/auth/register", "username / password 等", "UserVO（不返回 token）", "已实现"],
  ["POST", "/api/auth/login", "username / password；按 IP 限流", "token / expiresAt / user", "已实现"],
  ["POST", "/api/auth/logout", "JWT", "jti 进 Redis 黑名单", "已实现"],
  ["GET", "/api/users/me", "—", "当前用户信息", "已实现"],
  ["PUT", "/api/users/me", "realName / major", "修改后的用户", "已实现"],
];
const apiPosition = [
  ["GET", "/api/positions", "—", "启用岗位列表", "已实现"],
  ["GET", "/api/positions/{id}", "id", "岗位详情（含技能数）", "已实现"],
  ["GET", "/api/positions/{id}/skills", "id", "技能 / 权重 / 要求等级", "已实现"],
];
const apiInterview = [
  ["POST", "/api/interviews", "positionId / mode / difficulty(1~5) / rounds(5~8) / durationMinutes(15~60)；resumeId 可选（增量）", "会话详情（CREATED）", "已实现"],
  ["POST", "/api/interviews/{id}/start", "本人会话", "首题 MessageVO；WS 同推 QUESTION；重复 start→10005", "已实现"],
  ["POST", "/api/interviews/{id}/messages/text", "roundNo / content", "异步受理 {accepted, roundNo}；AI 产出走 WS", "已实现"],
  ["POST", "/api/interviews/{id}/messages/audio", "multipart：file + roundNo + asrText + durationMs", "异步受理；白名单 + 魔数校验", "已实现"],
  ["GET", "/api/interviews/{id}/messages/{messageId}/audio", "本人 / ADMIN", "受保护音频回放（binary）", "已实现"],
  ["POST", "/api/interviews/{id}/finish", "本人会话", "异步 {accepted, status, reportId}；兼报告重试入口（幂等）", "已实现"],
  ["POST", "/api/interviews/{id}/abort", "本人会话", "会话详情（ABORTED）", "已实现"],
  ["GET", "/api/interviews/{id}", "本人 / ADMIN", "详情（含 remainSeconds）", "已实现"],
  ["GET", "/api/interviews/{id}/messages", "?roundNo=；本人 / ADMIN", "消息列表；隐藏未问到的主问题（防偷题）", "已实现"],
  ["GET", "/api/interviews/{id}/report", "本人 / ADMIN", "报告；未生成→10004", "已实现"],
];
const apiGrowth = [
  ["GET", "/api/users/me/history", "page / size / status", "分页历史（含进行中 / 中止 / 超时）", "已实现"],
  ["GET", "/api/users/me/growth", "positionId 可选", "每技能成长曲线（records 升序 + current）", "第 5 周"],
  ["GET", "/api/users/me/recommendations", "positionId", "短板 Top3 + 资源 / 错题重练 / 下场建议（Redis 缓存）", "第 5 周"],
];
const apiAdmin = [
  ["GET / POST", "/api/admin/questions", "筛选分页 / 核心字段必填", "题库列表 / 新增", "已实现"],
  ["PUT / DELETE", "/api/admin/questions/{id}", "必带 version / 逻辑删", "编辑（冲突→40003）/ 下架", "已实现"],
  ["POST", "/api/admin/knowledge", "content / keywords / skillTags", "新增片段并刷新词典", "已实现"],
  ["POST", "/api/admin/knowledge/rebuild", "—", "重建 FULLTEXT 索引", "已实现"],
  ["GET", "/api/admin/positions", "分页", "含停用岗位与完整能力模型", "已实现"],
  ["GET / POST", "/api/admin/positions/{id} 等", "skills / scoreWeights", "岗位详情 / 新增（技能权重和=1）", "已实现"],
  ["PUT", "/api/admin/positions/{id}", "部分更新", "code 不可改；无删除", "已实现"],
  ["PUT", "/api/admin/positions/{id}/weights", "scoreWeights 三组", "组内和=1±0.01 校验", "已实现"],
  ["GET", "/api/admin/dashboard", "—", "用户数 / 场次 / 题量 / 均分 / 近 7 日趋势", "第 5 周"],
  ["GET / POST", "/api/admin/resources", "筛选分页 / skillCode 对齐校验", "资源列表 / 新增", "第 5 周"],
  ["PUT / DELETE", "/api/admin/resources/{id}", "全量替换 / 下架", "编辑 / enabled=0", "第 5 周"],
  ["GET", "/api/admin/users", "?keyword= 分页", "模糊匹配 username / realName", "第 5 周"],
  ["PUT", "/api/admin/users/{id}/status", "{status:0|1}", "启停；禁止禁用自己（40001）", "第 5 周"],
];
const apiResume = [
  ["R-01", "POST /api/resumes", "multipart：file（pdf/docx/md/txt，≤10MB）+ positionId?", "校验 + 落盘 + 抽取；ANALYZING 或 FAILED[PARSE]"],
  ["R-02", "GET /api/resumes", "page / size（≤50）", "分页列表（含总分 / 默认标记）"],
  ["R-03", "GET /api/resumes/{id}", "—", "详情 + 脱敏摘要（轮询端点）"],
  ["R-04", "GET /api/resumes/{id}/analysis", "—", "六维 / 总分 / 分级建议 / 证据句"],
  ["R-05", "POST /api/resumes/{id}/reanalyze", "—", "重分析（覆盖旧结果）"],
  ["R-06", "PUT /api/resumes/{id}/active", "—", "设默认（每用户至多 1 份）"],
  ["R-07", "DELETE /api/resumes/{id}", "—", "逻辑删除，释放配额"],
  ["R-08", "GET /api/resumes/{id}/focus-skills", "?positionId=", "matched / gaps / hitRatio（纯规则）"],
];
const apiAiConfig = [
  ["GET", "/api/users/me/ai-config", "—", "apiUrl / model / apiKeyMasked（掩码）"],
  ["PUT", "/api/users/me/ai-config", "apiUrl / apiKey / model", "保存即时生效；Key 密文落库"],
  ["DELETE", "/api/users/me/ai-config", "—", "删除并回退平台默认"],
  ["POST", "/api/users/me/ai-config/test", "同 PUT", "连通性测试（极小请求，8s 超时）"],
];

const featureRows = [
  ["认证 / 个人资料", "已完成", "前端 /login · /profile"],
  ["岗位浏览 / 面试设置", "已完成", "前端 /positions · 设置页"],
  ["文字面试（追问 / 倒计时 / WS）", "已完成", "前端面试房间"],
  ["六维报告 / 逐题证据", "已完成", "前端报告页"],
  ["历史记录分页", "部分完成", "前端 /history（分页联调中）"],
  ["语音回答链路", "部分完成", "API api.http（前端第 5 周）"],
  ["知识库检索注入", "已完成", "API + DEBUG 日志"],
  ["管理端：题库 / 岗位 / 权重 / 知识", "已完成（API）", "api.http（前端第 6 周）"],
  ["成长曲线 / 个性化推荐", "未开始", "第 5 周（M5）"],
  ["管理端：资源 / 用户 / 看板", "未开始", "第 5 周（M5）"],
  ["简历分析与个性化面试", "未开始", "第 5~6 周（R1~R4）"],
  ["用户级 AI 配置", "未开始", "第 6 周（V9）"],
];

const caseRows = [
  ["TC-01", "错误密码登录 / 连续 6 次登录", "10002 不区分用户名密码；第 6 次 42901 限流", "通过"],
  ["TC-02", "重复 start / 双击提交回答", "10005 状态冲突；条件更新拒绝重复受理", "通过"],
  ["TC-03", "rounds=9 / difficulty=6 建会话", "40002 参数越界", "通过"],
  ["TC-04", "学生访问他人会话 / 报告 / 音频", "40401，不暴露资源存在性", "通过"],
  ["TC-05", "报告未生成时查询 + finish 重试", "10004 轮询；finish 幂等重建报告", "通过"],
  ["TC-06", "模糊回答 / 同题追问 ≥3", "触发举例追问 / 强制换题", "通过"],
  ["TC-07", "管理端编辑题目版本冲突", "40003，提示刷新重试", "通过"],
  ["TC-08", "STUDENT 访问 /api/admin/**", "40301 角色不足", "通过"],
  ["TC-09", "伪造扩展名音频上传（.exe→.webm）", "魔数校验拒绝 40001", "通过"],
  ["TC-10", "管理端新增知识片段后学生回答", "新片段即被检索并注入 Prompt（DEBUG 可观测）", "通过"],
];

const fixRows = [
  ["P1", "报告证据每次查看实时调 AI，慢且不稳定", "V7 增 question_evidence_json 快照列，查看零 AI 调用；旧报告读取回退重算并回填", "已修复"],
  ["P2", "并发 finish 导致掌握度重复写入", "V7 增 (source_session_id,skill_code) 唯一键 + 幂等折算", "已修复"],
  ["P3", "面试时长刷新后丢失", "V7 增 planned_duration_minutes 持久化列", "已修复"],
  ["P4", "真实模型 JSON 输出偶发 markdown 代码围栏", "容错解析器完善中（剥离围栏 + 重试 1 次 + Mock 降级）", "进行中"],
];

const memberRows = [
  ["李明泽", "总体方案与需求整理、数据库设计；后端基础工程、认证安全、管理端接口；文档与进度管理", "M1 / 管理端 API / V1~V7 迁移 / 汇报材料"],
  ["刘宏硕", "面试流程与 AI 编排：状态机、组卷、追问规则、AiProvider、评分报告；知识库 RAG", "M2 / M3 / M4（进行中）/ 评分与检索链路"],
  ["林振荣", "前端全部页面（Vue3）、语音交互方案；测试计划与 E2E；部署编排", "F1 / F2 / F3（进行中）/ E2E 6 条 / Compose 编排"],
];

const ganttRows = [
  ["M1 基础工程 + 认证 + 岗位题库", "第 1 周（10.28~11.03）", "第 1 周", "按期完成"],
  ["M2 文字面试闭环", "第 2 周（11.04~11.10）", "第 2 周", "按期完成"],
  ["M3 评分 + 报告 + 历史", "第 3 周（11.11~11.17）", "第 3 周", "按期完成"],
  ["M4 语音 + 知识库 RAG + 真实 Provider", "第 4 周（11.18~11.24）", "第 4 周", "进行中（约 60%）"],
  ["M5 个性化成长 + 管理端补全", "第 5 周（11.25~12.01）", "—", "未开始"],
  ["M6 全量测试 + Docker 部署 + 验收", "第 6 周（12.02~12.08）", "—", "未开始"],
  ["R1~R2 简历上传与分析", "第 5 周", "—", "未开始（增量）"],
  ["R3~R4 个性化面试 + V9 用户 AI 配置", "第 6 周", "—", "未开始（增量）"],
  ["RF 简历功能前端", "缓冲周（12.09 起）", "—", "未开始（增量）"],
  ["F1~F2 前端基座 + 面试主流程", "第 2~3 周（并行）", "第 2~3 周", "按期完成"],
  ["F3 前端报告与历史", "第 4 周（并行）", "第 4 周", "进行中（约 70%）"],
  ["F4~F6 语音成长 / 管理端 / 质量收口", "第 5~7 周（并行）", "—", "未开始"],
  ["部署 + 离线演练 + 文档 + 答辩排练", "第 6~7 周", "—", "未开始"],
];

const compareRows = [
  ["主流程 M1~M3", "第 1~3 周完成", "第 1~3 周完成", "无偏差"],
  ["M4 语音 + RAG", "第 4 周完成", "第 4 周进行中（约 60%）", "计划窗口内"],
  ["前端页面", "随业务链路并行", "F1~F2 完成，F3 约 70%", "无偏差"],
  ["增量功能（简历 / 个性化 / AI 配置）", "主流程稳定后排期（未定周次）", "明确为第 5~6 周 + 缓冲周", "本次细化排期"],
  ["测试与部署", "第 6 周集中执行", "单测 / 集成随开发持续；全量验收第 6 周", "无偏差"],
];

const riskRows = [
  ["真实大模型 API Key 未到位", "中", "协议级验证（本地 stub 校验 Bearer 与 JSON 契约）+ Mock 兜底；答辩前申请 key 实测", "刘宏硕"],
  ["增量功能排期压缩（第 5~6 周 + 缓冲周）", "中", "复用状态机 / Provider / 异步编排既有模式；简历前端收敛为核心页面；每周检查点", "李明泽"],
  ["Web Speech 浏览器兼容差异", "低", "手工转写 / 纯文字降级链路已设计，语音不可用不阻塞面试", "林振荣"],
  ["E2E 并行登录触发限流", "低", "测试环境放宽登录限流参数（已验证）", "林振荣"],
];

const nextRows = [
  ["功能", "M5 掌握度 / 成长曲线 / 推荐 + 管理端资源 / 用户 / 看板", "第 5 周", "推荐 Top3 可解释；权重校验生效"],
  ["功能", "R1~R2 简历上传解析 + 六维分析（PII 脱敏）", "第 5 周", "四格式上传；脱敏后送模型；分级建议 3~8 条"],
  ["功能", "M6 质量收口 + R3~R4 个性化面试 + V9 用户 AI 配置", "第 6 周", "改写保持评分基准；Key 密文存储"],
  ["功能", "前端 F4~F6 + RF 简历前端", "第 5~7 周", "语音 / 成长 / 管理端页面；简历核心页"],
  ["测试", "mvn verify 全量 + 覆盖率门禁；AI 抽测 40 条；E2E 全链路", "第 6~7 周", "全绿；80% 样本分差 ≤15；学生 / 管理员主路径通过"],
  ["部署", "五服务 Docker Compose + Nginx + 断网离线演练", "第 6~7 周", "一键启动；80 端口真实页面；离线全流程可走通"],
  ["文档", "验收报告 + 演示脚本 + 终版汇报材料", "缓冲周", "演示脚本逐条可复跑"],
];

// ---------------- 文档 ----------------
const children = [];

// 封面
children.push(
  P("", { after: 2400 }),
  P("JavaEE 课程设计", { size: 28, color: MUTED, align: AlignmentType.CENTER, after: 300 }),
  P("AI 模拟面试与能力提升平台", { size: 44, bold: true, color: PRIMARY, align: AlignmentType.CENTER, after: 200 }),
  P("第二次汇报材料", { size: 32, bold: true, color: ACCENT, align: AlignmentType.CENTER, after: 500 }),
  P("中期进展：主流程闭环已贯通，语音与知识库联调中", { size: 22, color: MUTED, align: AlignmentType.CENTER, after: 1800 }),
  P("汇报小组：李明泽 · 刘宏硕 · 林振荣", { size: 22, align: AlignmentType.CENTER, after: 160 }),
  P("汇报日期：2026 年 11 月 19 日", { size: 22, align: AlignmentType.CENTER, after: 160 }),
  P("第一次汇报：2026 年 10 月 27 日（规划方案）", { size: 20, color: MUTED, align: AlignmentType.CENTER, after: 160 }),
  P("开发周期：2026-10-28 起，六周计划 + 缓冲周；当前处于第 4 周，总体进度约 55%", { size: 20, color: MUTED, align: AlignmentType.CENTER }),
  PB(),
);

// 目录（静态）
children.push(H1("目录"));
[
  "1  概述与第一次反馈修改说明",
  "2  系统总体设计",
  "3  数据库设计",
  "4  接口与交互设计",
  "5  核心业务实现说明",
  "6  已完成功能清单与演示说明",
  "7  测试与初步运行情况",
  "8  项目组织与进度",
].forEach(t => children.push(P(t, { size: 22, after: 140 })));
children.push(PB());

// 1
children.push(H1("1  概述与第一次反馈修改说明"));
children.push(H2("1.1  题目、业务背景与目标用户"));
children.push(P("题目：AI 模拟面试与能力提升平台。"));
children.push(P("业务背景：计算机相关专业学生在求职训练中普遍面临四个痛点——练习机会有限、反馈缺少依据（练完只知道\u201c感觉不好\u201d）、通用题库缺少岗位针对性、练习与个人经历脱节。本平台让学生选择目标岗位后，系统自动组卷并驱动大模型进行多轮模拟面试（支持动态追问），面试结束后产出带证据的六维评估报告，并基于能力短板给出学习资源推荐与成长曲线，形成\u201c练习 → 复盘 → 提升\u201d的可重复闭环。"));
children.push(P("目标用户：① 学生——练习（岗位 / 面试 / 简历）、复盘（报告 / 历史）、提升（成长 / 推荐）；② 管理员——内容维护（岗位 / 题库 / 知识库）、评价配置（能力模型 / 评分权重）、运营维护（学习资源 / 用户状态）。初期聚焦 Java 后端与 Web 前端两个岗位。"));
children.push(P("范围边界：简历支持 PDF / DOCX / MD / TXT 四种文本格式；扫描件 OCR、在线编辑、招聘投递不纳入范围。简历为可选输入：不传简历走通用岗位面试，流程完全成立；传简历则作为个性化输入参与组卷与追问（增量功能，第 5~6 周交付）。"));
children.push(H2("1.2  第一次汇报回顾"));
children.push(P("第一次汇报（2026-10-27）提交了规划方案：需求与角色范围、四层总体架构、12 张表数据模型与 51 个 REST 接口协议、多轮面试与动态追问机制、轻量 RAG 与 Provider 双实现、多维评分与成长推荐、简历增量方案、测试验收目标，以及六周开发计划与小组分工。汇报口径为\u201c计划 / 拟 / 目标\u201d，未包含实测结果。"));
children.push(H2("1.3  根据第一次反馈所做的调整"));
children.push(P("第一次汇报后，小组按老师意见对方案与执行做了五项调整，均已落实到设计或代码："));
children.push(T(["第一次汇报意见", "调整措施", "落实情况"], feedbackRows, [24, 44, 32], { keep: true }));
children.push(SPACER());
children.push(NOTE("注：以上调整对应开发方案中的决策记录（主问题锁定、证据快照、Mock 双实现等）与 Flyway V7 迁移，可在代码与迁移脚本中逐条核对。"));
children.push(PB());

// 2
children.push(H1("2  系统总体设计"));
children.push(H2("2.1  系统架构图"));
children.push(...IMG("fig_arch.png", 604, 259, "图 2-1  系统总体架构（* 为第 5~6 周交付的规划能力）"));
children.push(H2("2.2  前后端分层说明"));
children.push(T(["层", "组成", "职责"], [
  ["前端层", "Vue 3 + TypeScript + Element Plus；Pinia + Vue Router；ECharts；Web Speech / MediaRecorder", "页面与交互；面试状态唯一事实源（store）；路由守卫；图表；浏览器侧录音与转写"],
  ["接入层", "Nginx；Spring Security 过滤器链；JWT；Redis 限流", "静态资源、/api 反向代理、/ws 协议升级；认证、角色授权、登录限流、Token 黑名单"],
  ["应用层", "Controller → Service → Mapper 三层", "Controller 负责参数校验与统一响应；Service 负责业务编排与事务边界；Mapper（MyBatis-Plus）负责数据访问"],
  ["数据与 AI 层", "MySQL 8（utf8mb4 + FULLTEXT ngram）；Redis 7；AiProvider（Mock / OpenAI 兼容）；受保护文件存储", "业务数据与知识检索；缓存 / 限流 / 推荐预生成；AI 能力统一封装与降级；音频 / 简历落盘"],
], [14, 40, 46]));
children.push(SPACER());
children.push(P("后端为 Spring Boot 3.3 单体（Java 17），按业务域划分 12 个包 + common 公共包。AI 调用全部收敛在 AiProvider 接口之后：出题、评估、报告、简历分析、题干改写五类能力统一封装，真实模型与 Mock 可切换，保证断网、无 API Key 也能完整演示。"));
children.push(H2("2.3  模块划分"));
children.push(T(["模块（包）", "职责", "当前状态"], moduleRows, [16, 56, 28], { colColors: { 2: { "已完成": GREEN, "部分完成": AMBER, "未开始（第 5~6 周）": MUTED, "未开始（第 6 周）": MUTED } } }));
children.push(SPACER());
children.push(H2("2.4  关键业务模块之间的关系"));
children.push(P("业务闭环：选择岗位 → 题库组卷 → AI 多轮面试 + 动态追问 → 多维评估报告 → 学习推荐* → 能力成长记录*（* 为第 5 周交付）。模块协作关系如下："));
children.push(BULLET("面试引擎是编排中枢：依赖题库（question）与岗位能力模型（position）组卷；调用知识检索（knowledge）注入 Prompt；经 AiProvider 完成评分与追问决策；产出消息（interview_message）作为评分输入。"));
children.push(BULLET("评分报告（assessment）消费面试消息，逐题评分后聚合为六维报告落库；报告落库事件驱动掌握度更新（growth，第 5 周），进而驱动成长曲线与个性化推荐。"));
children.push(BULLET("知识库 RAG 被面试引擎与评分双向调用；片段由管理端维护，新增即被检索（FULLTEXT 索引 + 词典刷新）。"));
children.push(BULLET("认证与安全（auth + common）横切所有模块：JWT 过滤器认证、角色授权、数据归属校验、登录限流、统一异常与错误码。"));
children.push(BULLET("管理端（admin）写题库与岗位权重，直接影响组卷分布与评分基准；题目编辑带乐观锁，防止并发覆盖。"));
children.push(BULLET("简历增量（resume，第 5~6 周）复用 AiProvider 与面试引擎：resumeId 可选注入建会话请求，参与偏好组卷、题干改写、追问深挖与报告对比，不改变基本流程。"));
children.push(PB());

// 3
children.push(H1("3  数据库设计"));
children.push(H2("3.1  ER 图"));
children.push(...IMG("fig_er.png", 604, 272, "图 3-1  实体关系图（实线 = 外键；灰虚线 = 逻辑关联或规划表）"));
children.push(P("主线关系：用户（sys_user）1:N 面试会话（interview_session）；会话 1:N 消息（interview_message）；会话 1:1 报告（evaluation_report，session_id 唯一）；岗位（position）1:N 题目（question）与会话；用户 1:N 能力记录（ability_record）。知识片段（knowledge_chunk）与学习资源（learning_resource）按 position_id 逻辑关联岗位（无外键，便于跨岗复用与独立维护）。规划中的简历（resume）经可空 resume_id 关联会话，分析结果（resume_analysis）与简历 1:1，用户 AI 配置（user_ai_config）与用户 1:1。"));
children.push(H2("3.2  表清单（数据字典摘要）"));
children.push(T(["表名", "用途", "关键约束 / 索引", "状态"], tableListRows, [20, 16, 48, 16], { size: 17 }));
children.push(SPACER());
children.push(NOTE("通用约定：主键统一 BIGINT 自增；InnoDB + utf8mb4_unicode_ci；时间戳 created_at / updated_at；逻辑删优于物理删（题目 status、资源 enabled、简历 deleted）。"));
children.push(H2("3.3  核心表结构说明"));
children.push(H3("3.3.1  interview_session（面试会话）"));
children.push(T(["字段", "类型", "说明"], sessionFields, [30, 24, 46], { keep: true }, { size: 17 }));
children.push(SPACER());
children.push(H3("3.3.2  interview_message（面试消息）"));
children.push(T(["字段", "类型", "说明"], messageFields, [30, 24, 46], { keep: true }, { size: 17 }));
children.push(SPACER());
children.push(H3("3.3.3  evaluation_report（评估报告）"));
children.push(T(["字段", "类型", "说明"], reportFields, [30, 24, 46], { keep: true }, { size: 17 }));
children.push(SPACER());
children.push(H3("3.3.4  question（题目）"));
children.push(T(["字段", "类型", "说明"], questionFields, [30, 24, 46], { keep: true }, { size: 17 }));
children.push(SPACER());
children.push(H2("3.4  索引与约束设计要点"));
children.push(BULLET("组卷查询走 (position_id,type,difficulty,status) 组合索引，一次索引范围扫描完成按题型 / 难度带抽题。"));
children.push(BULLET("消息对账走 (session_id,round_no,speaker) 组合索引，支撑断线恢复与\u201c防偷题\u201d过滤（隐藏 roundNo > currentRound 的主问题）。"));
children.push(BULLET("知识检索用 FULLTEXT ngram(content,keywords) 中文全文索引；keywords 特意用 VARCHAR 而非 JSON 以纳入全文索引。"));
children.push(BULLET("幂等约束：报告 session_id 唯一（一会话一报告）；掌握度 (source_session_id,skill_code) 唯一（V7，同一场只计入一次）。"));
children.push(BULLET("并发控制：题目 version 乐观锁（管理端编辑冲突返回 40003）；会话状态条件更新（UPDATE ... WHERE status=期望态）防双击重复提交。"));
children.push(H2("3.5  迁移管理"));
children.push(P("Flyway 管理版本：V1 建表（9 张基线表）+ V2~V6 种子数据（2 岗位能力模型、各 30 题、知识片段 42 条、学习资源 28 条、管理员与演示学生账号）+ V7 验收修复（证据快照列、时长列、掌握度唯一键）。V1~V7 均已应用；V8（简历两表 + 会话 resume_id 列）、V9（用户 AI 配置表）随增量功能在第 5~6 周交付。"));
children.push(PB());

// 4
children.push(H1("4  接口与交互设计"));
children.push(H2("4.1  统一返回格式"));
children.push(P("所有 REST 接口统一响应结构：{\"code\":0, \"message\":\"success\", \"data\":{...}, \"traceId\":\"...\"}。业务失败使用 HTTP 200 + code≠0 区分（便于前端统一处理）；协议级错误使用真实 HTTP 状态码（401/403/400/429/500）。空字段按 NON_NULL 序列化可能缺席；分页为 MyBatis-Plus Page（records/total/size/current/pages），page 从 1 起；multipart 单文件 ≤10MB。"));
children.push(H3("错误码表（节选）"));
children.push(T(["code", "HTTP", "含义"], errRows, [24, 14, 62], { size: 17 }));
children.push(SPACER());
children.push(H2("4.2  REST API 清单（51 个 + WebSocket 1 个）"));
children.push(P("接口协议在第一次汇报已冻结，本次按域列出全量清单与实现状态：已实现 30 个，其余 21 个随 M5 与增量功能交付。全部接口以 /api 为前缀。"));
children.push(H3("4.2.1  认证与用户（5 个，已实现）"));
children.push(T(["方法", "路径", "关键参数", "返回要点", "状态"], apiAuth, [10, 26, 26, 28, 10], { size: 16 }));
children.push(SPACER());
children.push(H3("4.2.2  岗位（3 个，已实现）"));
children.push(T(["方法", "路径", "关键参数", "返回要点", "状态"], apiPosition, [10, 26, 26, 28, 10], { size: 16 }));
children.push(SPACER());
children.push(H3("4.2.3  面试（10 个，已实现）"));
children.push(T(["方法", "路径", "关键参数", "返回要点", "状态"], apiInterview, [10, 26, 26, 28, 10], { size: 16 }));
children.push(SPACER());
children.push(H3("4.2.4  成长域（3 个）"));
children.push(T(["方法", "路径", "关键参数", "返回要点", "状态"], apiGrowth, [10, 26, 26, 28, 10], { size: 16 }));
children.push(SPACER());
children.push(H3("4.2.5  管理端（18 个，全部 ROLE_ADMIN）"));
children.push(T(["方法", "路径", "关键参数", "返回要点", "状态"], apiAdmin, [12, 26, 24, 28, 10], { size: 16 }));
children.push(SPACER());
children.push(H3("4.2.6  简历（8 个，R-01~R-08，第 5~6 周交付）"));
children.push(T(["编号", "方法与路径", "关键参数", "返回要点"], apiResume, [10, 32, 28, 30], { size: 16 }));
children.push(SPACER());
children.push(H3("4.2.7  用户级 AI 配置（4 个，第 6 周交付）"));
children.push(T(["方法", "路径", "关键参数", "返回要点"], apiAiConfig, [10, 32, 28, 30], { size: 16 }));
children.push(SPACER());
children.push(H2("4.3  权限控制说明"));
children.push(BULLET("认证：BCrypt 密码散列；JWT 无状态认证（jjwt），登出将 jti 写入 Redis 黑名单至过期；登录按 IP 限流（超限 42901，前端 60s 倒计时）。"));
children.push(BULLET("授权：STUDENT / ADMIN 两角色；管理端 18 个接口全量 ROLE_ADMIN；学生端接口按本人数据归属校验。"));
children.push(BULLET("归属隐藏：访问他人资源统一返回 40401（HTTP 200），不暴露资源存在性；音频回放同样做归属校验。"));
children.push(BULLET("敏感信息：简历 PII 先脱敏再入库送模型（增量）；用户 API Key AES-256-GCM 密文存储，接口只返回掩码（增量）。"));
children.push(BULLET("审计：管理员操作经切面写 audit.log（不建操作日志表）。"));
children.push(H2("4.4  WebSocket 实时推送"));
children.push(P("端点：ws(s)://<host>/ws/interviews/{sessionId}?token=<jwt>。token 走 query 参数，验签 + Redis 黑名单 + 会话归属校验，失败 close 4401；Origin 白名单；下行-only；服务端 30s PING、60s 无 PONG 关闭 4408；同会话允许多连接。消息结构 {type, payload, ts}，下行 7 类："));
children.push(T(["type", "payload 要点", "触发时机"], [
  ["QUESTION", "roundNo / content / difficulty / targetSkills", "start 后 / 推进下一题"],
  ["FOLLOW_UP", "roundNo / followupCount(1..3) / content", "AI 追问落库后"],
  ["TRANSCRIPT", "messageId / asrText", "音频回答受理后"],
  ["TIMER", "remainSeconds", "每 30s；最后 60s 每 10s；到期推 0"],
  ["PROGRESS", "status / currentRound / plannedRounds", "推进下一题 / finish / abort / TIMEOUT"],
  ["REPORT_READY", "reportId", "报告落库后"],
  ["ERROR", "code / message", "AI 编排异常 / 报告失败（code=10004）"],
], [20, 44, 36], { size: 17 , keep: true }));
children.push(SPACER());
children.push(H2("4.5  关键页面 / 接口交互说明"));
children.push(P("面试房间是核心交互页，采用\u201c异步受理 + WS 通知 + REST 对账\u201d契约："));
children.push(BULLET("① 提交回答：POST messages/text → 状态校验 + 条件更新（乐观锁）→ 立即返回 {accepted, roundNo}；双击重复提交天然被拒。"));
children.push(BULLET("② 异步编排：TurnEngine 异步线程做关键词提取 → FULLTEXT 检索 Top5 → 构建评分 / 追问 Prompt → AiProvider 调用（JSON 校验，失败重试 1 次 → Mock 降级）。"));
children.push(BULLET("③ 落库推送：追问 / 下一题落库后经 WS 推 FOLLOW_UP / QUESTION；主问题序列 start 时已锁定，消息接口隐藏未问到的题（防偷题）。"));
children.push(BULLET("④ 断线恢复：前端 WS 指数退避重连（4401 跳登录）；REST 对账 GET detail + GET messages，按消息 ID 去重；不能用新消息数量推断轮次。"));
children.push(BULLET("⑤ 结束收卷：finish 幂等（兼报告失败重试入口）→ 报告异步生成：前端 10004 轮询（1s→2s→3s，60s 上限）+ REPORT_READY 通知；轮次用尽 / 超时自动收卷。"));
children.push(BULLET("⑥ 倒计时：TIMER 消息校准本地倒计时；刷新后从详情 remainSeconds 恢复（V7 时长持久化）。"));
children.push(PB());

// 5
children.push(H1("5  核心业务实现说明"));
children.push(P("选取三个核心业务闭环说明实现思路。闭环①②已完成并可演示，闭环③本周收口。"));
children.push(H2("5.1  闭环①：用户发起面试 → 组卷 → 多轮作答 → 动态追问 → 收卷（已完成）"));
children.push(H3("实现思路"));
children.push(P("状态机：CREATED → RUNNING → WAITING_USER ⇄ PROCESSING_AI → FINISHED / ABORTED / TIMEOUT。数据库状态为唯一事实源，所有流转用条件更新（UPDATE ... WHERE status=期望态）实现乐观锁，并发双击 / 重复 start 天然被拒（10005）。"));
children.push(P("组卷：按题型比例（技术 50% / 项目 20% / 场景 20% / 行为 10%）+ 难度带 + 技能覆盖贪心抽样；主问题序列在 start 事务内一次性落库（0 起编号，追问不递增），回答期间不换题——这是第一次反馈后明确的决策，保证考核基准稳定。"));
children.push(P("追问规则引擎（7 条）：缺失要点补问；模糊回答要求举例；失分点验证边界；覆盖充分升难度；连续低分降难度；连续高分深挖；同题追问 ≥3 强制换题。难度升降只作用于追问难度与提示强度（difficultyDelta 进入追问指令），主问题难度不漂移。M3 起接入逐题评分作为规则输入。"));
children.push(P("收卷：finish 主动收卷、轮次用尽自动收卷、@Scheduled 定时器到期 TIMEOUT 收卷，三条路径汇聚到同一评估入口；回答异步受理（先落库再调 AI），WS 推送产出，断线 REST 对账。"));
children.push(H3("Spring 技术点"));
children.push(BULLET("Spring Boot 3.3 自动装配 + @ConfigurationProperties（AI / 安全 / 上传参数外部化）。"));
children.push(BULLET("Spring MVC + Bean Validation：rounds 5~8、difficulty 1~5、durationMinutes 15~60 越界返回 40002。"));
children.push(BULLET("@Transactional：start 组卷预写、状态流转与消息落库的事务边界。"));
children.push(BULLET("@Scheduled 定时任务：超时扫描收卷 + WS TIMER 心跳推送。"));
children.push(BULLET("Spring WebSocket：/ws/interviews/{id} 下行推送，query token 鉴权 + 心跳。"));
children.push(BULLET("全局异常处理（@RestControllerAdvice）→ 统一错误码；拦截器做音频 / 会话归属校验。"));
children.push(H2("5.2  闭环②：作答评分 → 六维聚合 → 证据报告 → 历史复盘（已完成）"));
children.push(H3("实现思路"));
children.push(P("逐题评分：关键得分点覆盖率规则引擎 + AI 评估双通道，产出分数、证据句、得分点覆盖与评分理由。难度加权聚合为六维（technical / depth / logic / match / communication / voice，语音场含 voice）；总分 = 内容 × 0.5 + 表达 × 0.3 + 应变 × 0.1 + 匹配 × 0.1，权重按岗位可配置（管理端三组权重，组内和 = 1 校验）。应变分取追问后回升幅度。"));
children.push(P("证据快照：逐题证据以 JSON 快照落库（V7 question_evidence_json），报告查看不再调 AI，分数可复核；旧报告 NULL 时读取回退重算并回填。报告失败可经 finish 幂等重试，重启后报告可确定性重建。"));
children.push(P("成长衔接（第 5 周）：报告落库同事务更新能力掌握度——首次直取本次得分，此后 旧 × 0.7 + 本次 × 0.3，(来源会话, 技能) 唯一键保证同会话幂等；掌握度驱动成长曲线与短板推荐（优先级 = (100 − 掌握度) × 岗位技能权重，Top3）。"));
children.push(H3("Spring 技术点"));
children.push(BULLET("@Transactional：报告落库 + 掌握度更新同事务；幂等条件更新。"));
children.push(BULLET("异步编排（线程池）：评分 / 报告生成异步执行，finish 立即受理。"));
children.push(BULLET("MyBatis-Plus JacksonTypeHandler：JSON 列（六维 / 证据 / 建议）透明映射。"));
children.push(BULLET("统一错误码 10004 + 前端轮询契约：报告未生成与生成中的可恢复语义。"));
children.push(H2("5.3  闭环③：语音回答 → 转写受理 → 知识检索注入 → 评估（进行中，本周收口）"));
children.push(H3("实现思路"));
children.push(P("语音链路：MediaRecorder 录音（webm/opus，600s / 10MB 上限）→ Web Speech API 浏览器侧转写（可校对，不可用时手工转写 / 纯文字降级）→ multipart 受理（webm/wav/mp3 白名单 + 魔数校验 + UUID 落盘）→ 转写文本与文字回答走同一分析链路；语速 / 停顿 / 语气词换算 voice 维度（只用可解释信号，不做情绪识别）；音频回放受归属校验保护。"));
children.push(P("轻量 RAG：不引入向量数据库。回答经词典法关键词提取（能力模型 + 知识库 keywords 聚合、最长匹配）→ MySQL ngram FULLTEXT 检索 Top5 知识片段（岗位过滤）→ 与参考答案、学生回答一起注入评分 / 出题 Prompt；管理端新增片段即被检索（词典刷新 + 索引重建接口）。"));
children.push(P("真实 Provider：OpenAI 兼容 Chat API（如 qwen-plus），Spring WebClient 调用（30s 超时、API Key 日志脱敏）；三级容错——JSON 容错解析 → 失败重试 1 次 → Mock 降级 → 连续 3 次失败会话锁定 mock，面试流程不中断。当前状态：语音受理与检索注入已联调通过，真实 Provider 容错联调中（本周完成）。"));
children.push(H3("Spring 技术点"));
children.push(BULLET("Spring WebClient：响应式 HTTP 调用大模型，超时与错误映射。"));
children.push(BULLET("Multipart 文件校验：白名单 + 魔数 + 大小限制（40001）。"));
children.push(BULLET("拦截器：音频回放归属校验；异步线程池编排检索与 AI 调用。"));
children.push(H2("5.4  Spring 技术点汇总"));
children.push(T(["技术点", "应用位置"], [
  ["Spring Boot 3.3 / Java 17", "单体后端基座；配置外部化；enforcer 构建门禁"],
  ["Spring MVC + Bean Validation", "51 个 REST 接口参数校验；统一响应包装"],
  ["Spring Security 6 + JWT", "无状态认证；角色授权；Redis 黑名单；登录限流"],
  ["MyBatis-Plus 3.5.7", "数据访问；JSON TypeHandler；分页；乐观锁插件"],
  ["事务管理 @Transactional", "组卷预写 / 状态流转 / 报告 + 掌握度同事务"],
  ["全局异常 @RestControllerAdvice", "业务错误码与协议级错误分流；traceId"],
  ["拦截器 / 过滤器", "JWT 过滤器；音频 / 会话归属拦截器；管理端审计切面"],
  ["@Scheduled 定时任务", "超时收卷；WS TIMER 推送"],
  ["Spring WebSocket", "面试过程 7 类下行消息；心跳"],
  ["Spring WebClient", "大模型调用；超时与三级容错"],
  ["Flyway", "V1~V7 已应用；V8/V9 随增量交付"],
], [34, 66], { size: 17 }));
children.push(SPACER());
children.push(PB());

// 6
children.push(H1("6  已完成功能清单与演示说明"));
children.push(H2("6.1  功能模块完成状态"));
children.push(T(["功能模块", "完成状态", "演示入口"], featureRows, [44, 20, 36], { colColors: { 1: { "已完成": GREEN, "已完成（API）": GREEN, "部分完成": AMBER, "未开始": MUTED } } }));
children.push(SPACER());
children.push(H2("6.2  本次现场演示的两个核心闭环"));
children.push(H3("演示闭环 A：学生文字面试全流程（前端页面）"));
children.push(P("测试账号：demo01 / 123456（学生）。入口：http://127.0.0.1:5173（开发栈）。"));
children.push(BULLET("登录 → 首页选择 Java 后端岗位 → 面试设置（难度 3 / 6 轮 / 15 分钟 / 文字模式）→ 创建并开始。"));
children.push(BULLET("回答 2~3 题：演示动态追问（模糊回答触发举例追问）、倒计时与轮次推进、WS 实时推送。"));
children.push(BULLET("finish 收卷 → 六维报告（总分环 / 雷达图 / 逐题证据展开）→ 历史列表查看本场记录。"));
children.push(BULLET("异常演示（可选）：重复点击提交被拒；刷新页面倒计时与进度恢复。"));
children.push(H3("演示闭环 B：管理端内容维护 + 知识检索注入（API）"));
children.push(P("测试账号：admin / Admin@123456（管理员）。入口：IDEA HTTP Client 调试脚本 backend/api.http。"));
children.push(BULLET("admin 登录 → 新增 / 编辑题目（演示 version 乐观锁冲突 40003）→ 注册知识片段。"));
children.push(BULLET("切换 demo01 发起面试并回答 → DEBUG 日志展示关键词提取与 FULLTEXT 命中片段注入 Prompt。"));
children.push(BULLET("查看逐题评分证据，说明\u201c管理端维护内容 → 即时影响面试与评分\u201d的闭环。"));
children.push(H2("6.3  演示环境启动"));
children.push(P("前置：JDK 17、Maven 3.9、Docker、Node 22。默认 ai.provider=mock，离线可完整演示。", { size: 19 }));
children.push(T(["步骤", "命令"], [
  ["1 起开发依赖", "cd ai-interview && docker compose -f docker-compose.dev.yml up -d（MySQL 3306 + Redis 6380）"],
  ["2 启动后端", "cd backend && mvn spring-boot:run（Flyway 自动建表 + 种子；健康检查 /actuator/health）"],
  ["3 启动前端", "cd frontend && npm ci && npm run dev（http://127.0.0.1:5173，/api 与 /ws 代理到 8080）"],
], [22, 78], { size: 17 }));
children.push(SPACER());
children.push(NOTE("正式五服务 Docker 编排（mysql/redis/backend/frontend/nginx）在第 6 周 M6 交付并演练；本次演示使用开发栈。"));
children.push(PB());

// 7
children.push(H1("7  测试与初步运行情况"));
children.push(H2("7.1  测试计划"));
children.push(T(["级别", "覆盖范围", "执行时机"], [
  ["单元测试", "评分公式 / 组卷 / 状态机 / 追问规则 / JSON 容错 / 关键词词典 / 脱敏规则（增量）", "随开发持续（M1 起）"],
  ["集成测试", "鉴权 / 归属 / 事务 / 并发 / 各域接口契约（独立测试库 ai_interview_test）", "每个里程碑收口"],
  ["端到端测试", "学生与管理员主路径（Playwright）；断线恢复 / 报告重试", "前端里程碑收口；全量在缓冲周"],
  ["AI 质量抽测", "每岗 20 条人工标注问答，目标 ≥80% 样本与人工基准分差 ≤15", "M6（第 6 周）"],
], [16, 56, 28], { size: 17 }));
children.push(SPACER());
children.push(H2("7.2  已执行的测试与初步运行指标"));
children.push(BULLET("后端：mvn test 196 / 196 全绿（41 个测试类，其中 22 个集成测试类），覆盖状态机、组卷、追问七规则、JSON 容错、评分公式、关键词词典、认证 / 岗位 / 管理 / 安全边界 / 历史等。"));
children.push(BULLET("覆盖率：JaCoCo 核心包行覆盖 84.2%，≥60% 门禁已固化进 pom（mvn verify 强制检查）。"));
children.push(BULLET("前端：单测 118 / 118（认证 / 面试房间 / WS 编排 / 报告轮询），Playwright E2E 6 / 6（登录、面试主流程、断线轮询、跨标签页结束等）。"));
children.push(BULLET("初步运行：开发栈连续运行稳定；Mock 模式下面试 → 报告 → 历史全链路可重复走通；报告异步生成 P95 < 3s（Mock）；WS 断线重连与 REST 对账验证通过。"));
children.push(H2("7.3  典型测试用例"));
children.push(T(["编号", "用例", "预期", "结果"], caseRows, [10, 34, 44, 12], { size: 17, keep: true, colColors: { 3: { "通过": GREEN } } }));
children.push(SPACER());
children.push(H2("7.4  主要问题与修复情况"));
children.push(T(["编号", "问题", "修复 / 对策", "状态"], fixRows, [8, 30, 48, 14], { size: 17, keep: true, colColors: { 3: { "已修复": GREEN, "进行中": AMBER } } }));
children.push(SPACER());
children.push(NOTE("P1~P3 对应 Flyway V7 迁移与验收修复记录，修复后均补充了集成测试防回归；P4 在本周 M4 收口时完成并补测。"));
children.push(PB());

// 8
children.push(H1("8  项目组织与进度"));
children.push(H2("8.1  小组成员分工"));
children.push(T(["成员", "职责", "已交付 / 负责里程碑"], memberRows, [12, 52, 36], { size: 17 , keep: true }));
children.push(SPACER());
children.push(H2("8.2  任务拆解与更新后的甘特图"));
children.push(P("开发自 2026-10-28 启动，按六周推进 + 缓冲周（第三次答辩预计 12 月中旬）。当前处于第 4 周（11.18~11.24），总体进度约 55%。"));
children.push(...IMG("fig_gantt.png", 604, 229, "图 8-1  更新后的甘特图（深色 = 实际进度，浅色 = 计划；条内百分比为进行中任务完成度）"));
children.push(T(["任务", "计划", "实际", "状态"], ganttRows, [40, 24, 16, 20], { size: 16, colColors: { 3: { "按期完成": GREEN, "进行中（约 60%）": AMBER, "进行中（约 70%）": AMBER, "未开始": MUTED } } }));
children.push(SPACER());
children.push(H2("8.3  当前进度与第一次计划对比"));
children.push(T(["项", "第一次计划（10-27）", "当前实际（11-19）", "偏差"], compareRows, [24, 28, 30, 18], { size: 17 , keep: true }));
children.push(SPACER());
children.push(P("结论：主流程按第一次计划按期推进，无关键路径延误；增量功能由\u201c待定排期\u201d细化为第 5~6 周 + 缓冲周，是本次计划的主要更新。"));
children.push(H2("8.4  风险与问题"));
children.push(T(["风险 / 问题", "等级", "对策", "责任人"], riskRows, [30, 8, 48, 14], { size: 17 , keep: true }));
children.push(SPACER());
children.push(H2("8.5  下一阶段计划（第三次答辩前）"));
children.push(T(["类别", "任务", "时间", "验收标准"], nextRows, [10, 44, 14, 32], { size: 17 , keep: true }));
children.push(SPACER());
children.push(P("第三次答辩前，项目将完成全部规划功能（含简历增量）、全量测试与覆盖率门禁、AI 质量抽测、五服务部署与断网离线演练，并提交验收报告、可复跑的演示脚本与终版汇报材料。"));

const doc = new Document({
  creator: "李明泽 刘宏硕 林振荣",
  title: "AI 模拟面试与能力提升平台 第二次汇报材料",
  styles: {
    default: { document: { run: { font: FONT, size: 21, color: INK } } },
    paragraphStyles: [
      { id: "Heading1", name: "Heading 1", basedOn: "Normal", next: "Normal", run: { font: FONT, size: 30, bold: true, color: PRIMARY }, paragraph: { outlineLevel: 0 } },
      { id: "Heading2", name: "Heading 2", basedOn: "Normal", next: "Normal", run: { font: FONT, size: 25, bold: true, color: PRIMARY }, paragraph: { outlineLevel: 1 } },
      { id: "Heading3", name: "Heading 3", basedOn: "Normal", next: "Normal", run: { font: FONT, size: 22, bold: true, color: INK }, paragraph: { outlineLevel: 2 } },
    ],
  },
  numbering: {
    config: [{
      reference: "bullets",
      levels: [{ level: 0, format: LevelFormat.BULLET, text: "•", alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: 420, hanging: 240 } } } }],
    }],
  },
  sections: [{
    properties: {
      page: {
        size: { width: 11906, height: 16838 },
        margin: { top: 1440, bottom: 1440, left: 1417, right: 1417 },
      },
    },
    headers: {
      default: new Header({ children: [new Paragraph({ alignment: AlignmentType.RIGHT, children: [R("AI 模拟面试与能力提升平台 · 第二次汇报材料", { size: 16, color: MUTED })] })] }),
    },
    footers: {
      default: new Footer({
        children: [new Paragraph({
          alignment: AlignmentType.CENTER,
          children: [
            R("第 ", { size: 16, color: MUTED }),
            new TextRun({ children: [PageNumber.CURRENT], font: FONT, size: 16, color: MUTED }),
            R(" 页 / 共 ", { size: 16, color: MUTED }),
            new TextRun({ children: [PageNumber.TOTAL_PAGES], font: FONT, size: 16, color: MUTED }),
            R(" 页", { size: 16, color: MUTED }),
          ],
        })],
      }),
    },
    children,
  }],
});

Packer.toBuffer(doc).then(buf => {
  const out = path.join(__dirname, "第二次汇报材料.docx");
  fs.writeFileSync(out, buf);
  console.log("saved", out, buf.length, "bytes");
});