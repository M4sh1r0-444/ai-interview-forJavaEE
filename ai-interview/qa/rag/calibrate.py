#!/usr/bin/env python3
"""Inspect dev-only candidate score distributions. Proposals require actual reruns before freezing."""
import argparse,json,pathlib,sys
p=argparse.ArgumentParser();p.add_argument('--dev-report',required=True);p.add_argument('--report',required=True);a=p.parse_args()
r=json.loads(pathlib.Path(a.dev_report).read_text())
if r.get('split')!='dev' or r.get('mode')!='vector' or r.get('semanticQualityVerified') is not True or r.get('config',{}).get('minScore')!=-1:
 sys.exit('需要真实 vector/dev/minScore=-1 分数报告；禁止读取留出集或 Stub 进行标定。')
positive=[];negative=[]
for row in r['samples']:
 for c in row['candidates']:
  (positive if c['chunkId'] in row['expectedSources'] else negative).append(c['score'])
def dist(values):
 values=sorted(values)
 return {'count':len(values),'min':values[0] if values else None,'median':values[len(values)//2] if values else None,'max':values[-1] if values else None}
sweeps=[]
for threshold in [i/100 for i in range(0,101,5)]:
 pos=hit=neg=wrong=0
 for row in r['samples']:
  ids=list(dict.fromkeys(c['chunkId'] for c in row['candidates'] if c['score']>=threshold))[:5]
  if row['expectedEmpty']:neg+=1;wrong+=bool(ids)
  else:pos+=1;hit+=bool(set(ids)&set(row['expectedSources']))
 sweeps.append({'minScore':threshold,'rawHitAt5':hit/pos,'rawNegativeErrorRate':wrong/neg,'negativeErrors':wrong,'negativeCount':neg})
result={'kind':'DEV_SCORE_DISTRIBUTIONS','datasetSha256':r['datasetSha256'],'relevantScores':dist(positive),'irrelevantScores':dist(negative),'candidateThresholds':sweeps,'selectedMinScore':None,'requiresRealRerun':True,'note':'分布与扫分仅提供开发参考。阈值选择还须真实重跑包含 FULLTEXT 回退的最终链路；不使用 test split。'}
pathlib.Path(a.report).write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n');print(a.report)
