// 仅供浏览器验收，全部为合成记录。
import { positions, skills } from '../ng3/samples.mjs'

const names = ['Java 基础', '数据库', '缓存设计', '系统设计', '网络协议', '测试方法', '并发编程']
const scores = { technical: 88.5, depth: 69.5, logic: 80, match: 84, communication: 92, voice: 59 }
const day = (n) => '2026-12-' + String(n).padStart(2, '0') + 'T10:05:00'
export function growth(single) {
  return names.slice(0, single ? 1 : 7).map((name, i) => ({
    skillCode: 'S' + i,
    skillName: name,
    records: (single ? [8] : [1, 4, 11, 13, 20]).map((n, j) => ({
      evaluatedAt: day(n),
      score: single ? 81.5 : 28 + i * 9 + [0, 6, -2, 4, 9][j] + (j % 2 ? i % 3 : 0),
    })),
  }))
}
export const recommendations = skills.map((skill, i) => ({
  ...skill,
  priority: [19.5, 12.4, 9][i],
  weaknessReasons: [
    [
      '回答中提到了锁，但没有说明多个线程竞争同一把锁时如何保证可见性。',
      '未说明如何从执行计划判断慢查询是否使用索引。',
      '没有区分缓存穿透与缓存击穿的触发条件。',
    ][i],
  ],
  resources: [
    {
      id: i + 1,
      title: [
        '从并发读写到内存可见性：用实例理解 Java 线程安全与 ConcurrentHashMap 的实现原理和版本差异',
        '查询计划与联合索引',
        '缓存失效策略',
      ][i],
      contentUrl: 'https://example.test/guide',
      resourceType: 'ARTICLE',
      difficulty: 3,
    },
  ],
  practices: [
    {
      id: i + 11,
      title: '用三组对照实验记录平均耗时与峰值负载',
      contentUrl: 'data:text/plain,invalid',
      resourceType: 'PROJECT',
      difficulty: 2,
    },
  ],
  retryQuestions: [
    {
      questionId: i + 1,
      questionContent: '如何定位高峰时段服务响应变慢的原因？',
      missingPoints: ['缺少基线数据与优化后的对照。'],
    },
  ],
  nextInterviewSuggested: '建议下一场：Java 后端开发 · 难度 3 · 重点覆盖并发与数据库索引',
}))
export const history = Array.from({ length: 11 }, (_, i) => ({
  sessionId: 31 - i,
  positionId: (i % 2) + 1,
  positionName: positions[i % 2].name,
  startedAt: day(20 - i),
  status: ['FINISHED', 'WAITING_USER', 'TIMEOUT', 'ABORTED', 'FINISHED'][i % 5],
  totalScore: [81.25, null, 62.5, null, 91.1, 55, null, 68, null, 86, 73][i],
  mode: i % 3 ? 'TEXT' : 'AUDIO',
  difficulty: 3,
  plannedRounds: 6,
  currentRound: 4,
}))
export const dashboard = {
  userCount: 35,
  sessionCount: 48,
  questionCount: 90,
  avgScore: 77.33,
  recent7Days: [72, 75, null, 82, 79, 81, 75].map((avgScore, i) => ({
    date: day(i + 14).slice(0, 10),
    avgScore,
    sessionCount: [4, 9, 2, 7, 5, 8, 3][i],
  })),
}
const questions = [
  '热点数据过期时，如何防止大量请求直接访问数据库？',
  '如何为订单列表设计联合索引？',
  '缓存更新和事务提交应如何安排？',
  '如何定位慢查询？',
  '高并发写入时，如何避免库存超卖？',
  '如何验证这次改动的效果？',
]
export function interview(state) {
  const audio = state === 'audio' || state === 'pending'
  const sparse = state === 'sparse'
  const info = {
    id: 7,
    sessionId: 7,
    reportId: 4,
    mode: audio ? 'AUDIO' : 'TEXT',
    status: 'FINISHED',
    positionId: 1,
    positionName: positions[0].name,
    personalized: audio,
    resumeFileName: '后端项目实践与技能记录.md',
    plannedRounds: 6,
    currentRound: 6,
    difficulty: 3,
    startedAt: day(20),
    finishedAt: '2026-12-20T10:17:40',
    totalScore: sparse ? null : 81.25,
  }
  const questionEvidence = questions.map((questionContent, roundNo) => ({
    roundNo,
    questionId: roundNo + 1,
    questionContent,
    answerExcerpt:
      [
        '我会先统计热点键的访问量。缓存失效后只允许一个请求回源，其他请求短暂等待，再从缓存读取。',
        '我会按等值条件、范围条件和排序要求排列字段，用执行计划验证实际扫描行数。',
        '提交后删除缓存，删除失败时通过消息队列重试。',
        '检查慢查询日志，比较执行计划中的预估行数与实际行数。',
        '使用带库存条件的更新语句，并检查受影响行数。',
        '固定数据量和并发数，记录延迟分布、吞吐量和数据库连接数。',
      ][roundNo] +
      (roundNo === 2
        ? '\n' +
          Array.from(
            { length: 24 },
            (_, i) =>
              '验证步骤 ' +
              (i + 1) +
              '：记录并发请求到达时间、事务提交顺序和重试结果，核对数据库与缓存中的版本号。',
          ).join('\n')
        : ''),
    difficulty: 3,
    targetSkills: ['SQL', 'CACHE'],
    scores,
    contentScore: 76 + roundNo,
    coveredPoints: ['能说明关键操作的执行顺序', '给出了可验证的技术方案'],
    missingPoints: ['需要补充异常情况下的恢复策略'],
    evidence: [
      [
        '只允许一个请求回源',
        '用执行计划验证实际扫描行数',
        '删除失败时通过消息队列重试',
        '比较预估行数与实际行数',
        '检查受影响行数',
        '固定数据量和并发数',
      ][roundNo],
    ],
    reason:
      '第 ' +
      (roundNo + 1) +
      ' 题评语：主要步骤清晰。补充失败时的处理方式，并说明如何验证恢复结果。',
  }))
  return {
    ...info,
    dimensionScores: sparse ? { depth: 72, logic: 84 } : scores,
    summary: sparse
      ? null
      : '能把数据库和缓存的工作原理放回订单案例中解释，也能说明方案的取舍。下次可重点练习异常恢复与并发测试。',
    questionEvidence: sparse ? [] : questionEvidence,
    strengths: [
      '能结合项目分析问题。',
      ...(audio ? ['简历中的 Redis 经受住了追问验证（相关题目平均 86 分）。'] : []),
    ],
    weaknesses: [
      '并发场景下的验证步骤不够具体。',
      ...(audio ? ['简历中自述掌握 MySQL，但对联合索引的解释不够完整。'] : []),
    ],
    improvementPlan: [
      '对比两组索引的查询计划，记录扫描行数。',
      '复现热点键集中失效，观察回源请求数量。',
    ],
  }
}
