"""在 frontend 运行，检查 Git 工作区（含未跟踪源码），按来源区分历史材料和实际渲染代码。"""
from collections import Counter
from pathlib import Path
import json
import re
import subprocess

root = Path(subprocess.check_output(['git', 'rev-parse', '--show-toplevel'], text=True).strip())
paths = subprocess.check_output(['git', 'ls-files', '-co', '--exclude-standard', '-z'], cwd=root).decode().split('\0')
patterns = {
    'color': r'#[0-9a-f]{3,8}\b|(?:rgb|hsl|hwb|oklch|lab)a?\(|(?<![\w-])(?:blue|cyan|violet|white|black)(?![\w-])',
    'material': r'gradient\(|backdrop-filter|sheen|blur\(|glass-tint|glass-highlight',
    'motion': r'transform\s*:|translate[XYZ]?\(|scale\(',
    'border': r'(?<![\w-])(?:border(?:-(?:top|bottom|left|right|inline|block|color|inline-start|inline-end))?|outline)\s*:',
    'shadow': r'box-shadow\s*:|text-shadow\s*:|drop-shadow\(',
    'tiny': r'font-size\s*:\s*(?:[0-9]|1[012])px|fontSize\s*:\s*(?:[0-9]|1[012])\b',
    'legacy': r'(?:37,\s*99,\s*235|148,\s*163,\s*184|255,\s*255,\s*255|#2563eb|#eef4ff|#7c3aed|#0284c7|#0ea5e9)',
}
patterns = {k: re.compile(v, re.I) for k,v in patterns.items()}
groups = Counter()
hits = {}
for name in sorted(paths):
    path = root / name
    if not path.is_file() or path.is_symlink():
        continue
    if name.startswith('ai-interview/frontend/docs/organic/evidence/ng6/'):
        continue
    if path.suffix.lower() not in {'.vue','.css','.scss','.sass','.less','.svg','.html','.jsx','.tsx','.ts','.js','.mjs','.java','.py','.md','.json','.xml','.yml','.yaml','.sql','.sh'}:
        groups['binary-or-other'] += 1
        continue
    group = 'other'
    if name.startswith('ai-interview/frontend/'):
        rel = name.split('frontend/',1)[1]
        if '__tests__' in rel or rel.startswith(('src/test/','scripts/','e2e/')):
            group = 'test'
        elif rel.startswith(('src/','public/')) or rel == 'index.html':
            group = 'runtime'
        elif rel.startswith('docs/'):
            group = 'docs'
    groups[group] += 1
    for number, line in enumerate(path.read_text(errors='replace').splitlines(),1):
        kinds = [k for k,v in patterns.items() if v.search(line)]
        if not kinds:
            continue
        # 仅记录正式 UI 命中行的代码，外部材料只列位置，避免抄录业务内容。
        entry = [number, kinds]
        if group == 'runtime':
            entry.append(line.strip()[:180])
        hits.setdefault(group,{}).setdefault(name,[]).append(entry)
report = {'files': groups,'rules':{k:v.pattern for k,v in patterns.items()},'hits':hits}
output = Path('docs/organic/evidence/ng6/audit.json')
output.parent.mkdir(parents=True, exist_ok=True)
output.write_text(json.dumps(report,ensure_ascii=False,indent=1)+'\n')
print(groups)
for group, files in hits.items():
    print(group,len(files),Counter(k for rows in files.values() for _,keys,*_ in rows for k in keys))
for name, rows in hits['runtime'].items():
    print(name, len(rows))
    for number, keys, line in rows:
        if 'tiny' in keys or 'legacy' in keys or 'material' in keys or 'motion' in keys or ('color' in keys and not name.endswith(('tokens.css','chartTheme.ts','print.scss','element-overrides.scss'))):
            print(number,line)
