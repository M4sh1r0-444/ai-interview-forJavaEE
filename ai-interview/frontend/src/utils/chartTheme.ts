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

/** 按需合入 option。坐标轴、数据维度、缺值处理和初始化仍由调用方决定。 */
export const chartTheme = {
  color: [...CHART_COLORS],
  backgroundColor: '#faf6f1',
  textStyle,
  legend: { textStyle },
  tooltip: {
    backgroundColor: '#fffcf7',
    borderColor: '#897566',
    textStyle,
  },
  axis: {
    axisLabel: { color: '#6e5a4e', fontSize: 13 },
    axisLine: { lineStyle: { color: '#897566' } },
    splitLine: { lineStyle: { color: '#d6cabb' } },
  },
  bar: { itemStyle: { borderRadius: [6, 6, 0, 0] } },
  radar: { axisName: textStyle },
  radarSeries: { areaStyle: { opacity: 0.12 } },
}

const symbols = ['circle', 'rect', 'triangle', 'diamond', 'roundRect', 'pin', 'arrow']
const lineTypes = ['solid', 'dashed', 'dotted'] as const

/** 同时轮换标记和线型，在灰度打印时也能辨认多条曲线。 */
export function lineSeriesStyle(index: number) {
  const color = chartColor(index)
  return {
    symbol: symbols[index % symbols.length],
    symbolSize: 8,
    itemStyle: { color },
    lineStyle: { color, width: 2, type: lineTypes[index % lineTypes.length] },
  }
}
