/**
 * 简历功能契约（简历前端计划附录 A）。
 * 后端 DTO 使用 @JsonInclude(NON_NULL)，可空字段一律 `?: T | null`；
 * 页面只消费后端返回值，不推断状态、不自行补分。
 */

export type ResumeStatus = 'PENDING' | 'ANALYZING' | 'ANALYZED' | 'FAILED'
export type ResumeFileType = 'PDF' | 'DOCX' | 'MD' | 'TXT'
export type ResumeRiskLevel = 'HIGH' | 'MEDIUM' | 'LOW'
export type ResumeDimension =
  'basic' | 'education' | 'skill' | 'project' | 'experience' | 'expression'

/** failReason 前缀分类：解析失败 / AI 分析失败 / 无前缀（历史数据或未知）。 */
export type ResumeFailureKind = 'PARSE' | 'AI' | 'UNKNOWN'

export interface ResumeSuggestionVO {
  riskLevel: ResumeRiskLevel
  dimension: ResumeDimension
  title: string
  issue: string
  suggestion: string
  /** 脱敏后的简历原文证据句；LOW 级亮点项可能缺席 */
  evidence?: string | null
}

export interface ResumeAnalysisVO {
  resumeId: number
  /** mock / qwen（实际产出结果的 Provider） */
  provider?: string | null
  overallScore: number
  /** 六维分；真实 Provider 缺维时后端已补 40，前端不再补分 */
  dimensionScores: Partial<Record<ResumeDimension, number>>
  strengths: string[]
  suggestions: ResumeSuggestionVO[]
  summary?: string | null
  createdAt?: string | null
}

export interface ResumeDigestSkillVO {
  name: string
  category?: string | null
  level?: string | null
}

export interface ResumeDigestProjectVO {
  name?: string | null
  techStack?: string[]
  highlights?: string[]
}

export interface ResumeDigestExperienceVO {
  org?: string | null
  role?: string | null
  months?: number | null
}

export interface ResumeDigestEducationVO {
  degree?: string | null
  major?: string | null
}

/** 个性化摘要（digest_json）：仅脱敏后的技能/项目/经历/教育。 */
export interface ResumeDigestVO {
  skills?: ResumeDigestSkillVO[]
  projects?: ResumeDigestProjectVO[]
  experiences?: ResumeDigestExperienceVO[]
  education?: ResumeDigestEducationVO | null
}

export interface ResumeProfileSkillVO {
  name: string
  level?: string | null
}

export interface ResumeProfileProjectVO {
  name?: string | null
  techStack?: string[]
  highlights?: string[]
}

export interface ResumeProfileEducationVO {
  degree?: string | null
  major?: string | null
  school?: string | null
}

/** 结构化抽取（profile_json）：不含任何联系方式字段。 */
export interface ResumeProfileVO {
  basicInfo?: Record<string, string>
  education?: ResumeProfileEducationVO | null
  skills?: ResumeProfileSkillVO[]
  projects?: ResumeProfileProjectVO[]
  experiences?: ResumeDigestExperienceVO[]
  honors?: string[]
}

/** R-02 列表项：overallScore 仅 ANALYZED 时存在。 */
export interface ResumeItemVO {
  id: number
  fileName: string
  fileType: ResumeFileType
  positionId?: number | null
  positionName?: string | null
  status: ResumeStatus
  overallScore?: number | null
  isActive: boolean
  createdAt?: string | null
}

/** R-01 / R-05 响应：解析失败时仍为 code=0 + status=FAILED。 */
export interface UploadResumeVO {
  id: number
  fileName: string
  fileType: ResumeFileType
  fileSize: number
  positionId?: number | null
  status: ResumeStatus
  failReason?: string | null
  charCount?: number | null
  createdAt?: string | null
}

/** R-03 详情：analysis/profile/digest 仅在 ANALYZED 时就绪。 */
export interface ResumeDetailVO {
  id: number
  fileName: string
  fileType: ResumeFileType
  fileSize: number
  positionId?: number | null
  positionName?: string | null
  status: ResumeStatus
  failReason?: string | null
  charCount?: number | null
  isActive?: boolean | null
  createdAt?: string | null
  updatedAt?: string | null
  profile?: ResumeProfileVO | null
  digest?: ResumeDigestVO | null
  analysis?: ResumeAnalysisVO | null
}

export interface MatchedSkillVO {
  skillCode: string
  skillName: string
  weight?: number | null
  matchedTerms?: string[]
}

export interface GapSkillVO {
  skillCode: string
  skillName: string
}

/** R-08 重点考察预览；hitRatio 为 0~1 小数。 */
export interface FocusSkillsVO {
  resumeId: number
  positionId?: number | null
  positionName?: string | null
  matched: MatchedSkillVO[]
  gaps: GapSkillVO[]
  hitRatio: number
}
