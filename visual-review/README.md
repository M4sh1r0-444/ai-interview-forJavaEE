# 视觉设计评审材料

本目录是 2026-11-05 对 `ai-interview/frontend` 的前端视觉走查与改版预览。

## 先看什么

- **`视觉设计评审报告.html`**：完整评审（评分、问题清单、改动明细、验证结果）。
- **`compare-*.png`**：四组改版前 / 改版后对比图，推荐先看这四张。
- **`after/`**：改版后 22 张实测截图（17 张桌面 1440×900 + 5 张移动 390×844）。
- **`before/`**：同一批页面的改版前基线截图，用于逐页对照。

## 本轮修改范围

只改前端（样式、布局、图表配置与少量提示文案），未改后端接口、业务数据与路由契约：

- `src/styles/tokens.css`：语义色与玻璃材质不透明度
- `src/styles/element-overrides.scss`：按钮禁用态、表头层级
- `src/styles/global.scss`：标题断行、分数等宽数字
- `src/components/common/AppBackdrop.vue`：背景光斑与网格降噪
- `src/utils/growth.ts`：成长曲线时间轴与稀疏数据表达
- `src/views/student/HomeView.vue`：桌面次近记录、移动端首屏压缩
- `src/views/growth/GrowthView.vue`：移动端工具栏与图例
- `src/views/student/PositionDetailView.vue`：技能条语义与准备建议
- `src/views/admin/DashboardView.vue`：稀疏趋势说明
- `src/views/auth/LoginView.vue`：登录提示文案

## 验证

- `npm run lint`：0 warning / 0 error
- `npm run type-check`：通过
- `npm run test:unit`：333 passed
- `npm run build`：通过
- 聚焦 Playwright 回归（首页 → 岗位 → 岗位详情 → 面试设置）：1 passed
