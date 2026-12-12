// 仅用于验收，不进入业务构建。复用 NG1 的只读合成样例，补充多岗位与不同面试状态。
import baseline from '../ng1/data.json' with { type: 'json' }

export function sampleData(state) {
  const { responses, student, admin } = structuredClone(baseline)
  student.username = 'ng2_student'
  admin.username = 'ng2_admin'
  const positions = responses['/api/positions']
  positions.push({
    id: 2,
    code: 'WEB',
    name: '前端开发',
    description: '浏览器原理、组件设计与性能优化',
    defaultRounds: 6,
  })
  if (state === 'long') {
    student.realName = '名字很长的同学' + 'W'.repeat(40)
    student.username = 'ng2_' + 'W'.repeat(46)
    positions[0].name = '长岗位名称' + 'Wide'.repeat(22)
    positions[0].code = 'W'.repeat(50)
  }
  const history = responses['/api/users/me/history']
  if (state !== 'empty') {
    const record = {
      ...responses['/api/interviews/7'],
      sessionId: 7,
      positionName: positions[0].name,
    }
    history.records = [
      record,
      { ...record, sessionId: 6, positionId: 2, positionName: positions[1].name, totalScore: 86 },
      { ...record, sessionId: 5, status: 'ABORTED', totalScore: null },
    ]
    history.total = history.records.length
    history.pages = 1
    responses['/api/users/me/recommendations'] = [
      {
        skillCode: 'sql',
        skillName: '数据库索引',
        weaknessReasons: ['上次回答提到了索引的作用。下次可以举例说明哪些查询能用到联合索引。'],
        resources: [{ id: 1, title: '从执行计划理解联合索引' }],
      },
    ]
  }
  responses['/api/admin/positions'] = { records: [], total: 0, size: 10, current: 1, pages: 0 }
  responses['/api/admin/dashboard'] = {
    userCount: 3,
    sessionCount: 3,
    questionCount: 12,
    avgScore: null,
    recent7Days: [],
  }
  const user = state === 'admin' ? admin : student
  responses['/api/users/me'] = user
  return { responses, user }
}
