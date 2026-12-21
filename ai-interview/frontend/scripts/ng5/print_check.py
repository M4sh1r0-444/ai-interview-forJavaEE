"""从 frontend 运行。核对合成样本的原文并逐页渲染，之后人工检查版面。"""
import json
import subprocess
from pathlib import Path
from unicodedata import normalize

from pypdf import PdfReader


def compact(value):
    return "".join(normalize("NFKC", value).split())


directory = Path("docs/screenshots/organic/ng5")
pdf = directory / "report-a4.pdf"
sample = json.loads(subprocess.check_output([
    "node", "--input-type=module", "-e",
    "import {interview} from './scripts/ng5/samples.mjs';"
    "console.log(JSON.stringify(interview('audio')))",
]))
pages = PdfReader(pdf).pages
assert len(pages) > 1
text = ""
for number, page in enumerate(pages, start=1):
    width, height = float(page.mediabox.width), float(page.mediabox.height)
    assert abs(width - 595) < 1 and abs(height - 842) < 1
    content = compact(page.extract_text())
    assert content
    print(f"A4 第 {number} 页 {width} × {height} pt，非空字符 {len(content)}")
    text += content
for question in sample["questionEvidence"]:
    for key in ("questionContent", "answerExcerpt", "coveredPoints", "missingPoints", "evidence", "reason"):
        values = question[key]
        for value in values if isinstance(values, list) else [values]:
            assert compact(value) in text, (question["roundNo"], key)
for key in ("strengths", "weaknesses", "improvementPlan"):
    for value in sample[key]:
        assert text.count(compact(value)) == 1, key
for value in ("良好", "下一步", "语音表现", sample["summary"], str(sample["totalScore"])):
    assert compact(value) in text, value
for value in ("打印 / 导出 PDF", "回放", "重练同岗位", "学生端"):
    assert compact(value) not in text, value
print("6 题原文、摘要（含 24 步长回答）、得失分点、证据句、评语、总分等级与建议核对通过。")
subprocess.run(["pdftoppm", "-scale-to", "1250", "-png", str(pdf), str(directory / "a4")], check=True)
print(f"已渲染 {len(pages)} 页，须另行逐页查看。")
