/** Canvas 无法解析 CSS 变量。与 styles/tokens.css 中的图表和评分色保持一致。 */
export const CHART_COLORS = [
  '#526447',
  '#80552f',
  '#934e45',
  '#48685e',
  '#756248',
  '#6e5a4e',
  '#7b7e4d',
] as const

export const SCORE_COLORS = {
  danger: '#934e45',
  warning: '#80552f',
  primary: '#48685e',
  success: '#526447',
} as const

export function chartColor(index: number): string {
  return CHART_COLORS[index % CHART_COLORS.length]
}

const textStyle = {
  color: '#5c4033',
  fontFamily: 'Inter, "PingFang SC", "Microsoft YaHei", system-ui, sans-serif',
  fontSize: 13,
}

const paper = '#faf6f1'
const ink = '#6e5a4e'
const rule = { lineStyle: { color: '#d6cabb' } }
const axisText = { ...textStyle, color: ink }
const emphasis = { focus: 'series', lineStyle: { width: 3 } }

export const chartTheme = {
  base: {
    color: [...CHART_COLORS],
    backgroundColor: paper,
    textStyle,
    animationDuration: 300,
    animationDurationUpdate: 250,
  },
  legend: {
    textStyle,
    itemWidth: 24,
    itemHeight: 12,
    itemGap: 16,
    inactiveColor: '#897566',
    pageTextStyle: axisText,
    pageIconColor: textStyle.color,
    pageIconInactiveColor: '#d6cabb',
  },
  tooltip: {
    confine: true,
    backgroundColor: '#fffcf7',
    borderColor: '#897566',
    borderWidth: 1,
    padding: [8, 12],
    textStyle,
    axisPointer: { lineStyle: { color: ink, type: 'dashed' } },
    extraCssText: 'box-shadow: 0 8px 24px rgba(92,64,51,.12); border-radius: 12px;',
  },
  axis: {
    axisLabel: axisText,
    nameTextStyle: axisText,
    axisLine: { lineStyle: { color: '#897566' } },
    axisTick: { show: false },
    splitLine: rule,
  },
  bar: {
    itemStyle: { borderRadius: [6, 6, 0, 0], color: chartColor(0) },
    emphasis: { itemStyle: { color: chartColor(3) } },
  },
  radar: {
    axisName: textStyle,
    axisNameGap: 8,
    splitLine: rule,
    axisLine: rule,
    splitArea: { areaStyle: { color: [paper, '#f2ede6'] } },
  },
  radarSeries: {
    symbol: 'circle',
    symbolSize: 7,
    lineStyle: { color: chartColor(0), width: 2 },
    itemStyle: { color: chartColor(0), borderColor: paper, borderWidth: 1 },
    areaStyle: { color: chartColor(0), opacity: 0.12 },
    emphasis,
  },
}

// 按图表实际宽度给中文轴名留出空间，侧栏收放和打印也适用。
export const radarMedia = [
  { query: { maxWidth: 269 }, option: { radar: { radius: '44%' } } },
  { query: { minWidth: 270, maxWidth: 349 }, option: { radar: { radius: '54%' } } },
  { option: { radar: { radius: '66%' } } },
]

const symbols = ['circle', 'rect', 'triangle', 'diamond', 'roundRect', 'pin', 'arrow']
const lineTypes = ['solid', 'dashed', 'dotted'] as const

/** 同时轮换标记和线型，在灰度打印时也能辨认多条曲线。 */
export function lineSeriesStyle(index: number) {
  const color = chartColor(index)
  return {
    symbol: symbols[index % symbols.length],
    symbolSize: 8,
    itemStyle: { color, borderColor: paper, borderWidth: 1 },
    lineStyle: { color, width: 2, type: lineTypes[index % lineTypes.length] },
    emphasis,
  }
}
