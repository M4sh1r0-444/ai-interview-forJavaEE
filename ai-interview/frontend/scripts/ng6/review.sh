#!/usr/bin/env bash
# 在副本中重新构建当前源码，复用前五阶段夹具，不覆盖历史截图。
set -euo pipefail
cd "$(dirname "$0")/../.."
root="$PWD"
stage="$(mktemp -d "${TMPDIR:-/tmp}/ng6-review.XXXXXXXX")"
trap 'rm -rf -- "$stage"' EXIT
cp -R src public scripts index.html package.json tsconfig*.json vite.config.ts "$stage/"
ln -s "$root/node_modules" "$stage/node_modules"
out="$root/docs/screenshots/organic/ng6"
logs="$root/docs/organic/evidence/ng6"
mkdir -p "$out" "$logs"
cd "$stage"
for n in ${*:-2 3 4 5 1}; do
  [[ "$n" =~ ^[1-5]$ ]]
  echo "NG$n"
  # NG1 早期夹具将站点图标置空，当前外壳也用它做品牌图。在副本中提供真实资源。
  if [[ "$n" == 1 ]]; then
    python3 - <<'PYTHON'
from pathlib import Path
p = Path('scripts/ng1/browser.mjs')
p.write_text(p.read_text().replace("if (name === 'favicon.svg') return route.fulfill({ status: 204 })",
    "if (name === 'favicon.svg') return route.fulfill({ contentType: 'image/svg+xml', body: readFileSync('public/favicon.svg') })"))
PYTHON
  fi
  log="$logs/ng$n.txt"
  date > "$log"
  node "scripts/ng$n/browser.mjs" >> "$log" 2>&1 || { tail -30 "$log"; exit 1; }
  if [[ "$n" == 5 ]]; then
    python3 scripts/ng5/print_check.py > "$logs/print.txt"
  fi
  date >> "$log"
  dir="docs/screenshots/organic/ng$n"
  cp "$dir/manifest.json" "$logs/ng$n.json"
  mkdir -p "$out/ng$n"
  cp "$dir/"*.png "$out/ng$n/"
  if [[ "$n" == 5 ]]; then cp "$dir/report-a4.pdf" "$out/ng5/"; fi
done
