import { describe, expect, it } from 'vitest'

import type { ResumeRiskLevel, ResumeSuggestionVO } from '@/types/resume'
import {
  RESUME_DIMENSION_LABELS,
  RESUME_MAX_FILE_SIZE,
  RESUME_STATUS_META,
  buildResumeRadarOption,
  canReanalyzeResume,
  canSetActiveResume,
  formatFileSize,
  groupResumeSuggestions,
  isResumeComparisonItem,
  isResumeProcessing,
  resumeDimensionEntries,
  resumeDimensionRows,
  resumeFailureKind,
  resumeProviderLabel,
  resumeStatusMeta,
  splitResumeComparisons,
  stripResumeFailPrefix,
  validateResumeFile,
} from '@/utils/resume'

function suggestion(riskLevel: ResumeRiskLevel, title: string): ResumeSuggestionVO {
  return {
    riskLevel,
    dimension: 'skill',
    title,
    issue: 'issue',
    suggestion: 'suggestion',
  }
}

describe('简历文件预校验', () => {
  it('接受四种白名单扩展名且大小写不敏感', () => {
    for (const name of ['resume.pdf', 'resume.DOCX', 'resume.md', 'resume.TXT']) {
      expect(validateResumeFile({ name, size: 1024 })).toEqual({ ok: true })
    }
  })

  it('.doc 单独特判并提示另存为 .docx', () => {
    const result = validateResumeFile({ name: 'resume.doc', size: 1024 })
    expect(result.ok).toBe(false)
    if (!result.ok) expect(result.message).toContain('另存为 .docx')
  })

  it('拒绝非白名单、空文件、缺失文件与超过 10MB', () => {
    expect(validateResumeFile(null)).toMatchObject({ ok: false })
    expect(validateResumeFile({ name: '', size: 1 })).toMatchObject({ ok: false })
    expect(validateResumeFile({ name: 'resume.exe', size: 1 })).toMatchObject({
      ok: false,
      message: expect.stringContaining('PDF、DOCX、MD、TXT'),
    })
    expect(validateResumeFile({ name: 'resume.md', size: 0 })).toMatchObject({
      ok: false,
      message: expect.stringContaining('文件内容为空'),
    })
    expect(validateResumeFile({ name: 'resume.md', size: RESUME_MAX_FILE_SIZE })).toEqual({
      ok: true,
    })
    expect(validateResumeFile({ name: 'resume.md', size: RESUME_MAX_FILE_SIZE + 1 })).toMatchObject(
      { ok: false, message: expect.stringContaining('10MB') },
    )
  })
})

describe('简历展示工具', () => {
  it('格式化文件大小并兜底未知值', () => {
    expect(formatFileSize(0)).toBe('0 B')
    expect(formatFileSize(512)).toBe('512 B')
    expect(formatFileSize(1536)).toBe('1.5 KB')
    expect(formatFileSize(2 * 1024 * 1024)).toBe('2.0 MB')
    expect(formatFileSize(null)).toBe('—')
    expect(formatFileSize(-1)).toBe('—')
    expect(formatFileSize(Number.NaN)).toBe('—')
  })

  it('识别并剥离失败原因前缀', () => {
    expect(resumeFailureKind('[PARSE] 文本过短')).toBe('PARSE')
    expect(resumeFailureKind('[AI] 分析超时')).toBe('AI')
    expect(resumeFailureKind('未知原因')).toBe('UNKNOWN')
    expect(resumeFailureKind(null)).toBe('UNKNOWN')

    expect(stripResumeFailPrefix('[PARSE] 文本过短')).toBe('文本过短')
    expect(stripResumeFailPrefix('[AI]   分析超时 ')).toBe('分析超时')
    expect(stripResumeFailPrefix(null)).toBe('')
  })

  it('状态元数据覆盖四种状态，未知状态兜底', () => {
    expect(Object.keys(RESUME_STATUS_META)).toEqual(['PENDING', 'ANALYZING', 'ANALYZED', 'FAILED'])
    expect(resumeStatusMeta('ANALYZING').label).toBe('分析中')
    expect(resumeStatusMeta('ANALYZING').tagType).toBe('warning')
    expect(resumeStatusMeta('FAILED').tagType).toBe('danger')
    expect(resumeStatusMeta('CUSTOM').label).toBe('CUSTOM')
    expect(resumeStatusMeta(null).label).toBe('未知状态')
  })

  it('处理中/可设默认/可重分析判定', () => {
    expect(isResumeProcessing('PENDING')).toBe(true)
    expect(isResumeProcessing('ANALYZING')).toBe(true)
    expect(isResumeProcessing('ANALYZED')).toBe(false)
    expect(canSetActiveResume('ANALYZED')).toBe(true)
    expect(canSetActiveResume('FAILED')).toBe(false)
    expect(canReanalyzeResume('ANALYZED')).toBe(true)
    expect(canReanalyzeResume('FAILED')).toBe(true)
    expect(canReanalyzeResume('ANALYZING')).toBe(false)
  })
})

describe('建议风险分组', () => {
  it('按 HIGH→MEDIUM→LOW 分组并保持组内后端顺序', () => {
    const groups = groupResumeSuggestions([
      suggestion('MEDIUM', 'M1'),
      suggestion('HIGH', 'H1'),
      suggestion('LOW', 'L1'),
      suggestion('MEDIUM', 'M2'),
      suggestion('HIGH', 'H2'),
    ])
    expect(groups.map((group) => group.riskLevel)).toEqual(['HIGH', 'MEDIUM', 'LOW'])
    expect(groups[0].items.map((item) => item.title)).toEqual(['H1', 'H2'])
    expect(groups[1].items.map((item) => item.title)).toEqual(['M1', 'M2'])
    expect(groups[2].items.map((item) => item.title)).toEqual(['L1'])
  })

  it('空数组/空值返回空分组，未知分级不猜测', () => {
    expect(groupResumeSuggestions([])).toEqual([])
    expect(groupResumeSuggestions(null)).toEqual([])
    const unknown = { ...suggestion('HIGH', 'X'), riskLevel: 'CRITICAL' as ResumeRiskLevel }
    expect(groupResumeSuggestions([unknown])).toEqual([])
  })
})

describe('报告简历对比拆分', () => {
  it('按前缀拆分并保持原数组顺序，普通条目不受影响', () => {
    const split = splitResumeComparisons(
      ['表达清晰', '简历中的 Redis 经受住了追问验证', '项目完整'],
      ['简历中自述掌握 MySQL，但相关题目表现偏弱', '深度不足'],
    )
    expect(split.resumeStrengths).toEqual(['简历中的 Redis 经受住了追问验证'])
    expect(split.otherStrengths).toEqual(['表达清晰', '项目完整'])
    expect(split.resumeWeaknesses).toEqual(['简历中自述掌握 MySQL，但相关题目表现偏弱'])
    expect(split.otherWeaknesses).toEqual(['深度不足'])
  })

  it('空值兜底且前缀识别覆盖强弱两类', () => {
    expect(splitResumeComparisons(null, undefined)).toEqual({
      resumeStrengths: [],
      resumeWeaknesses: [],
      otherStrengths: [],
      otherWeaknesses: [],
    })
    expect(isResumeComparisonItem('简历中的 Java 经受住了追问验证')).toBe(true)
    expect(isResumeComparisonItem('简历中自述掌握 Java，但相关题目表现偏弱')).toBe(true)
    expect(isResumeComparisonItem('普通亮点')).toBe(false)
  })
})

describe('简历六维雷达', () => {
  it('固定顺序输出已有维度，不补缺失维度', () => {
    const entries = resumeDimensionEntries({
      project: 48,
      basic: 72,
      skill: 105,
      expression: -5,
    })
    expect(entries.map((entry) => entry.key)).toEqual(['basic', 'skill', 'project', 'expression'])
    expect(entries.map((entry) => entry.value)).toEqual([72, 100, 48, 0])
    expect(entries.map((entry) => entry.label)).toEqual([
      RESUME_DIMENSION_LABELS.basic,
      RESUME_DIMENSION_LABELS.skill,
      RESUME_DIMENSION_LABELS.project,
      RESUME_DIMENSION_LABELS.expression,
    ])
  })

  it('雷达 option 只使用实际存在的维度', () => {
    interface RadarOptionShape {
      radar: { indicator: Array<{ name: string; max: number }> }
      series: Array<{ data: Array<{ value: number[] }> }>
    }
    const option = buildResumeRadarOption({
      education: 80,
      project: 60,
      experience: 70,
    }) as unknown as RadarOptionShape

    expect(option.radar.indicator).toEqual([
      { name: '教育背景', max: 100 },
      { name: '项目经历', max: 100 },
      { name: '实践经验', max: 100 },
    ])
    expect(option.series[0].data[0].value).toEqual([80, 60, 70])

    const empty = buildResumeRadarOption(null) as unknown as RadarOptionShape
    expect(empty.radar.indicator).toEqual([])
    expect(empty.series[0].data[0].value).toEqual([])
  })
})

describe('简历维度条与来源文案', () => {
  it('固定输出全部六维，缺失维度为 null 且分数 clamp 到 0~100', () => {
    const rows = resumeDimensionRows({ skill: 105, project: 64, expression: -5 })
    expect(rows.map((row) => row.key)).toEqual([
      'basic',
      'education',
      'skill',
      'project',
      'experience',
      'expression',
    ])
    expect(rows.map((row) => row.value)).toEqual([null, null, 100, 64, null, 0])
    expect(rows[0].label).toBe(RESUME_DIMENSION_LABELS.basic)
  })

  it('null/空对象仍返回六行，供页面显示“—”', () => {
    expect(resumeDimensionRows(null)).toHaveLength(6)
    expect(resumeDimensionRows({}).every((row) => row.value === null)).toBe(true)
  })

  it('Provider 来源文案区分 mock/qwen/未知并保留自定义值', () => {
    expect(resumeProviderLabel('mock')).toBe('mock（本地规则引擎）')
    expect(resumeProviderLabel(' MOCK ')).toBe('mock（本地规则引擎）')
    expect(resumeProviderLabel('qwen')).toBe('qwen（真实大模型）')
    expect(resumeProviderLabel('self-hosted')).toBe('self-hosted')
    expect(resumeProviderLabel(null)).toBe('未知来源')
    expect(resumeProviderLabel('')).toBe('未知来源')
  })
})
