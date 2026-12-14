// 仅供 Playwright 拦截请求时使用。所有姓名、文件、分数、证据和掩码均为合成样例。
export const positions = [
  {
    id: 1,
    code: 'JAVA',
    name: 'Java 后端开发',
    description:
      '设计可维护的服务接口，处理并发访问、数据库事务与缓存一致性问题。结合项目经验说明性能瓶颈的定位方法和优化依据。',
    defaultRounds: 6,
    skillCount: 3,
  },
  {
    id: 2,
    code: 'WEB',
    name: '前端开发',
    description: '使用 Vue 和 TypeScript 开发交互式应用，关注加载性能与无障碍体验。',
    defaultRounds: 5,
    skillCount: 0,
  },
]
export const skills = [
  {
    skillCode: 'JAVA',
    skillName: 'Java 基础',
    weight: 0.45,
    requiredLevel: 85,
    description: '集合、并发与异常处理',
  },
  {
    skillCode: 'SQL',
    skillName: '数据库',
    weight: 0.35,
    requiredLevel: 70,
    description: '索引设计与事务隔离',
  },
  {
    skillCode: 'CACHE',
    skillName: '缓存设计',
    weight: 0.2,
    requiredLevel: 60,
    description: '热点数据和失效策略',
  },
]
export const fileName = '项目实践与技能记录-' + 'DistributedService'.repeat(4) + '.md'
const createdAt = '2026-12-10T14:20:00'
export const records = Array.from({ length: 11 }, (_, i) => {
  const status = ['ANALYZED', 'ANALYZING', 'FAILED', 'PENDING'][i] ?? 'ANALYZED'
  return {
    id: i + 1,
    fileName: i === 0 ? fileName : '项目练习稿-' + (i + 1) + '.md',
    fileType: 'MD',
    positionName: positions[0].name,
    positionId: 1,
    createdAt,
    isActive: i === 0,
    status,
    overallScore: status === 'ANALYZED' ? 81 : undefined,
  }
})
export function detail(state) {
  const base = { ...records[0], fileSize: 32608, charCount: 1230 }
  delete base.overallScore
  if (state === 'parse' || state === 'ai')
    return {
      ...base,
      isActive: false,
      status: 'FAILED',
      failReason:
        state === 'parse'
          ? '[PARSE] 未检测到可分析文本，请检查文件内容。'
          : '[AI] 分析服务暂时不可用，请稍后重试。',
    }
  if (state === 'processing') return { ...base, isActive: false, status: 'ANALYZING' }
  return {
    ...base,
    digest: {
      skills: [{ name: 'Java', level: '熟悉' }, { name: 'Redis' }],
      projects: [
        {
          name: '图书预约服务',
          techStack: ['Spring Boot', 'MySQL'],
          highlights: ['设计并发预约测试'],
        },
      ],
    },
    analysis: {
      resumeId: 1,
      createdAt,
      provider: 'mock',
      overallScore: 81,
      summary: '项目职责清楚，给出了具体的测试结果。建议补充性能优化前后的对照条件。',
      dimensionScores: {
        basic: 90,
        education: 86,
        skill: 82,
        project: 78,
        experience: 58,
        expression: 74,
      },
      strengths: ['能说明图书预约场景下的并发问题和解决思路。', '列出了测试方法与具体结果。'],
      suggestions: [
        {
          riskLevel: 'HIGH',
          title: '补充压测条件与对照数据',
          dimension: 'project',
          issue: '缺少并发数和测试时长，读者难以判断响应时间的变化。',
          suggestion:
            '说明数据量、并发用户数与测试时长。用同一组请求分别测试优化前后的服务，记录第 95 百分位响应时间。\n可补充你负责的接口和验证步骤，例如 ' +
            'ReservationService'.repeat(4) +
            '。',
          evidence: '负责图书预约接口优化，平均响应时间减少了 30%。',
        },
        {
          riskLevel: 'MEDIUM',
          title: '说明个人职责',
          dimension: 'experience',
          issue: '团队分工不清楚。',
          suggestion: '列出你独立完成的任务。',
          evidence: '参与项目开发。',
        },
        {
          riskLevel: 'LOW',
          title: '保留技术选型依据',
          dimension: 'skill',
          issue: '技能与案例分散。',
          suggestion: '把技能名称和使用场景放在一起。',
        },
      ],
    },
  }
}
export const chat = {
  apiUrl: 'https://chat.example.test/compatible-mode/v1',
  model: 'chat-example',
  hasApiKey: true,
  apiKeyMasked: '••••••••',
}
export const vector = {
  ...chat,
  apiUrl: 'https://vector.example.test/v1/embeddings',
  model: 'embedding-example',
  dimensions: 1024,
  source: 'DATABASE',
}
