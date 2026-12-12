// 仅核算公共 token 的实色配对。实际样式、层叠和焦点还需 browser.mjs 检查。
import { readFileSync } from 'node:fs'

export function contrast(foreground, background) {
  function luminance(rgb) {
    const [r, g, b] = rgb.map((channel) => {
      const s = channel / 255
      return s <= 0.04045 ? s / 12.92 : ((s + 0.055) / 1.055) ** 2.4
    })
    return r * 0.2126 + g * 0.7152 + b * 0.0722
  }
  const a = luminance(foreground)
  const b = luminance(background)
  return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05)
}

const tokens = new Map(
  [...readFileSync('src/styles/tokens.css', 'utf8').matchAll(/--([\w-]+):\s*([^;]+);/g)].map(
    ([, name, value]) => [name, value],
  ),
)

function resolve(key) {
  const value = tokens.get(key)
  const alias = value?.match(/^var\(--([\w-]+)\)$/)
  if (alias) return resolve(alias[1])
  if (!/^#[\da-f]{6}$/i.test(value)) throw Error('需要实色 token ' + key)
  return value
    .slice(1)
    .match(/../g)
    .map((v) => parseInt(v, 16))
}

const surfaces = [
  'cream',
  'linen',
  'paper',
  'primary-light',
  'primary-soft',
  'disabled-bg',
  'success-light',
  'warning-light',
  'danger-light',
  'info-light',
]
const text = [
  'text',
  'primary-hover',
  'text-secondary',
  'text-tertiary',
  'success',
  'warning',
  'danger',
  'info',
].map((name) => 'color-' + name)
text.push('score-danger', 'score-warning', 'score-primary', 'score-success')
const graphics = [
  'color-border-strong',
  'color-focus',
  ...Array.from({ length: 7 }, (_, i) => 'chart-' + (i + 1)),
]
console.log(['foreground', ...surfaces].join('\t'))
for (const key of [...text, ...graphics]) {
  const ratios = surfaces.map((surface) => contrast(resolve(key), resolve('color-' + surface)))
  if (Math.min(...ratios) < (text.includes(key) ? 4.5 : 3)) throw Error('对比度不足 ' + key)
  console.log([key, ...ratios.map((v) => v.toFixed(2))].join('\t'))
}
