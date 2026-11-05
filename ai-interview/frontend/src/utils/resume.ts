import type { EChartsCoreOption } from 'echarts/core'

import type {
  ResumeDimension,
  ResumeFailureKind,
  ResumeRiskLevel,
  ResumeStatus,
  ResumeSuggestionVO,
} from '@/types/resume'
import { CHART_COLORS } from '@/utils/score'

/**
 * 简历域共享常量与纯函数（简历前端计划 §5.5）。
 * 页面/组件只从这里取文案、分组与文件校验结果，避免多处漂移。
 */

export const RESUME_MAX_FILE_SIZE = 10 * 1024 * 1024
export const RESUME_ACCEPT_EXTENSIONS = ['.pdf', '.docx', '.md', '.txt'] as const
export const RESUME_ACCEPT = RESUME_ACCEPT_EXTENSIONS.join(',')

/** failReason 前缀由后端 ResumeService 固定写入，前端只做集中识别。 */
export const RESUME_FAIL_PREFIXES = {
  PARSE: '[PARSE] ',
  AI: '[AI] ',
} as const

/** 报告"简历自述 vs 本场实测"条目前缀（后端 ReportService#appendResumeComparison）。 */
export const RESUME_COMPARISON_PREFIXES = {
  strength: '简历中的 ',
  weakness: '简历中自述掌握 ',
} as const

export interface ResumeStatusMeta {
  label: string
  tagType: 'info' | 'warning' | 'success' | 'danger'
  hint: string
}

export const RESUME_STATUS_META: Record<ResumeStatus, ResumeStatusMeta> = {
  PENDING: { label: '排队中', tagType: 'info', hint: '等待分析任务开始' },
  ANALYZING: { label: '分析中', tagType: 'warning', hint: '正在解析并分析简历，通常几秒内完成' },
  ANALYZED: { label: '已分析', tagType: 'success', hint: '六维分析结果已就绪' },
  FAILED: { label: '失败', tagType: 'danger', hint: '解析或分析失败，可重新上传/重新分析' },
}

export function resumeStatusMeta(status?: string | null): ResumeStatusMeta {
  return (
    RESUME_STATUS_META[status as ResumeStatus] ?? {
      label: status || '未知状态',
      tagType: 'info',
      hint: '',
    }
  )
}

export const RESUME_DIMENSION_ORDER: ResumeDimension[] = [
  'basic',
  'education',
  'skill',
  'project',
  'experience',
  'expression',
]

export const RESUME_DIMENSION_LABELS: Record<ResumeDimension, string> = {
  basic: '基础信息',
  education: '教育背景',
  skill: '技能匹配',
  project: '项目经历',
  experience: '实践经验',
  expression: '表达排版',
}

/** 六维展示元数据（固定顺序 + 中文标签），RF3 雷达/维度条直接复用。 */
export const RESUME_DIMENSION_META: Record<ResumeDimension, { label: string; order: number }> = {
  basic: { label: RESUME_DIMENSION_LABELS.basic, order: 1 },
  education: { label: RESUME_DIMENSION_LABELS.education, order: 2 },
  skill: { label: RESUME_DIMENSION_LABELS.skill, order: 3 },
  project: { label: RESUME_DIMENSION_LABELS.project, order: 4 },
  experience: { label: RESUME_DIMENSION_LABELS.experience, order: 5 },
  expression: { label: RESUME_DIMENSION_LABELS.expression, order: 6 },
}

export const RISK_LEVEL_ORDER: ResumeRiskLevel[] = ['HIGH', 'MEDIUM', 'LOW']

export interface RiskLevelMeta {
  label: string
  tagType: 'danger' | 'warning' | 'success'
  hint: string
}

export const RISK_LEVEL_META: Record<ResumeRiskLevel, RiskLevelMeta> = {
  HIGH: { label: '高风险', tagType: 'danger', hint: '建议优先修改' },
  MEDIUM: { label: '中风险', tagType: 'warning', hint: '建议尽快优化' },
  LOW: { label: '低风险', tagType: 'success', hint: '保持并突出亮点' },
}

export type ResumeFileLike = Pick<File, 'name' | 'size'>

export type ResumeFileValidation = { ok: true } | { ok: false; message: string }

/**
 * 客户端预校验：只做扩展名/空文件/大小，MIME 以后端复核为准（计划 §10 风险 3）。
 * `.doc` 单独特判并引导另存为 `.docx`。
 */
export function validateResumeFile(file?: ResumeFileLike | null): ResumeFileValidation {
  if (!file || !file.name || !file.name.trim()) {
    return { ok: false, message: '请选择要上传的简历文件' }
  }
  const name = file.name.trim()
  const lower = name.toLowerCase()
  if (lower.endsWith('.doc')) {
    return { ok: false, message: '暂不支持 .doc 格式，请另存为 .docx 后上传' }
  }
  if (!RESUME_ACCEPT_EXTENSIONS.some((ext) => lower.endsWith(ext))) {
    return { ok: false, message: '仅支持 PDF、DOCX、MD、TXT 四种格式' }
  }
  if (!Number.isFinite(file.size) || file.size <= 0) {
    return { ok: false, message: '文件内容为空，请重新选择' }
  }
  if (file.size > RESUME_MAX_FILE_SIZE) {
    return { ok: false, message: '文件大小超过 10MB，请压缩后重试' }
  }
  return { ok: true }
}

/** 字节数 → 人类可读大小；未知/非法值显示 —。 */
export function formatFileSize(bytes?: number | null): string {
  if (bytes == null || !Number.isFinite(bytes) || bytes < 0) return '—'
  if (bytes < 1024) return `${Math.round(bytes)} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}

export function resumeFailureKind(reason?: string | null): ResumeFailureKind {
  const text = reason ?? ''
  if (text.startsWith('[PARSE]')) return 'PARSE'
  if (text.startsWith('[AI]')) return 'AI'
  return 'UNKNOWN'
}

/** 去掉 `[PARSE] `/`[AI] ` 前缀，供页面展示可读原因。 */
export function stripResumeFailPrefix(reason?: string | null): string {
  if (!reason) return ''
  return reason.replace(/^\[(?:PARSE|AI)\]\s*/, '').trim()
}

/** 解析/分析中的状态：列表轮询与按钮禁用共用。 */
export function isResumeProcessing(status?: ResumeStatus | null): boolean {
  return status === 'PENDING' || status === 'ANALYZING'
}

export function canSetActiveResume(status?: ResumeStatus | null): boolean {
  return status === 'ANALYZED'
}

export function canReanalyzeResume(status?: ResumeStatus | null): boolean {
  return status === 'ANALYZED' || status === 'FAILED'
}

export interface ResumeSuggestionGroup {
  riskLevel: ResumeRiskLevel
  label: string
  items: ResumeSuggestionVO[]
}

/**
 * 按 HIGH → MEDIUM → LOW 分组，组内保持后端顺序；空组不返回。
 * 未知 riskLevel（历史数据）忽略，不猜测分级。
 */
export function groupResumeSuggestions(
  suggestions?: ResumeSuggestionVO[] | null,
): ResumeSuggestionGroup[] {
  const buckets: Record<ResumeRiskLevel, ResumeSuggestionVO[]> = {
    HIGH: [],
    MEDIUM: [],
    LOW: [],
  }
  for (const item of suggestions ?? []) {
    const level = item?.riskLevel
    if (level === 'HIGH' || level === 'MEDIUM' || level === 'LOW') {
      buckets[level].push(item)
    }
  }
  return RISK_LEVEL_ORDER.filter((level) => buckets[level].length > 0).map((level) => ({
    riskLevel: level,
    label: RISK_LEVEL_META[level].label,
    items: buckets[level],
  }))
}

export function isResumeComparisonItem(text: string): boolean {
  return (
    text.startsWith(RESUME_COMPARISON_PREFIXES.strength) ||
    text.startsWith(RESUME_COMPARISON_PREFIXES.weakness)
  )
}

export interface ResumeComparisonSplit {
  resumeStrengths: string[]
  resumeWeaknesses: string[]
  otherStrengths: string[]
  otherWeaknesses: string[]
}

/**
 * 从既有 strengths/weaknesses 字符串数组中拆出简历对比条目，并保持原数组顺序；
 * 其余条目继续交给原亮点/不足卡片，避免同一条重复展示（计划 §4.5）。
 */
export function splitResumeComparisons(
  strengths?: string[] | null,
  weaknesses?: string[] | null,
): ResumeComparisonSplit {
  const resumeStrengths: string[] = []
  const otherStrengths: string[] = []
  for (const item of strengths ?? []) {
    if (item.startsWith(RESUME_COMPARISON_PREFIXES.strength)) resumeStrengths.push(item)
    else otherStrengths.push(item)
  }
  const resumeWeaknesses: string[] = []
  const otherWeaknesses: string[] = []
  for (const item of weaknesses ?? []) {
    if (item.startsWith(RESUME_COMPARISON_PREFIXES.weakness)) resumeWeaknesses.push(item)
    else otherWeaknesses.push(item)
  }
  return { resumeStrengths, resumeWeaknesses, otherStrengths, otherWeaknesses }
}

export interface ResumeDimensionEntry {
  key: ResumeDimension
  label: string
  /** clamp 到 0~100 的分数 */
  value: number
}

export interface ResumeDimensionRow {
  key: ResumeDimension
  label: string
  /** 缺失维度为 null：页面显示“—”，不补 0 分 */
  value: number | null
}

function clampDimensionValue(value?: number | null): number | null {
  if (typeof value !== 'number' || !Number.isFinite(value)) return null
  return Math.max(0, Math.min(100, value))
}

/** 固定顺序输出全部六维；缺失维度保留行并标记 null，供维度条显示“—”。 */
export function resumeDimensionRows(
  scores?: Partial<Record<ResumeDimension, number>> | null,
): ResumeDimensionRow[] {
  return RESUME_DIMENSION_ORDER.map((key) => ({
    key,
    label: RESUME_DIMENSION_LABELS[key],
    value: clampDimensionValue(scores?.[key]),
  }))
}

/** 固定顺序输出实际存在的维度；缺失维度不补 0（计划 §4.2.3）。 */
export function resumeDimensionEntries(
  scores?: Partial<Record<ResumeDimension, number>> | null,
): ResumeDimensionEntry[] {
  const entries: ResumeDimensionEntry[] = []
  for (const row of resumeDimensionRows(scores)) {
    if (row.value == null) continue
    entries.push({ key: row.key, label: row.label, value: row.value })
  }
  return entries
}

/**
 * Provider 只作来源说明：mock=本地规则引擎，qwen=真实大模型；其他值原样展示。
 * 前端不据此推断分数或降级链（计划 §2.5.3）。
 */
export function resumeProviderLabel(provider?: string | null): string {
  const value = (provider ?? '').trim()
  if (!value) return '未知来源'
  const normalized = value.toLowerCase()
  if (normalized === 'mock') return 'mock（本地规则引擎）'
  if (normalized === 'qwen') return 'qwen（真实大模型）'
  return value
}

/** 简历六维雷达 option；仅使用已有维度，颜色复用既有图表色板。 */
export function buildResumeRadarOption(
  scores?: Partial<Record<ResumeDimension, number>> | null,
): EChartsCoreOption {
  const entries = resumeDimensionEntries(scores)
  const color = CHART_COLORS[0]
  return {
    tooltip: {
      trigger: 'item',
      backgroundColor: '#ffffff',
      borderColor: '#e2e8f0',
      borderWidth: 1,
      textStyle: { color: '#0f172a', fontSize: 12 },
      extraCssText: 'box-shadow: 0 8px 24px rgba(15, 23, 42, 0.12);',
    },
    radar: {
      indicator: entries.map((entry) => ({ name: entry.label, max: 100 })),
      radius: '66%',
      center: ['50%', '52%'],
      splitNumber: 4,
      axisName: { color: '#475569', fontSize: 12 },
      splitLine: { lineStyle: { color: '#e2e8f0' } },
      splitArea: {
        areaStyle: {
          color: ['rgba(255, 255, 255, 0.34)', 'rgba(239, 246, 255, 0.22)'],
        },
      },
      axisLine: { lineStyle: { color: '#e2e8f0' } },
    },
    series: [
      {
        type: 'radar',
        symbol: 'circle',
        symbolSize: 6,
        lineStyle: { color, width: 2 },
        itemStyle: { color, borderColor: '#ffffff', borderWidth: 1 },
        areaStyle: { color: 'rgba(37, 99, 235, 0.18)' },
        data: [{ value: entries.map((entry) => entry.value), name: '六维得分' }],
      },
    ],
    animationDuration: 300,
  }
}
