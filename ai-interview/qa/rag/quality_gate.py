#!/usr/bin/env python3
"""Compare frozen holdout results. Exit 0 only when every semantic quality gate passes."""
import argparse,hashlib,json,pathlib,sys
p=argparse.ArgumentParser();p.add_argument('--legacy',required=True);p.add_argument('--context',required=True);p.add_argument('--vector',required=True);p.add_argument('--manifest',default=str(pathlib.Path(__file__).with_name('dataset-manifest.json')));p.add_argument('--report',required=True);a=p.parse_args()
reports=[json.loads(pathlib.Path(f).read_text()) for f in (a.legacy,a.context,a.vector)]
m=json.loads(pathlib.Path(a.manifest).read_text());dataset=pathlib.Path(a.manifest).with_name('dataset.jsonl')
gates=[]
def check(name,ok,actual):gates.append({'gate':name,'passed':bool(ok),'actual':actual})
check('frozen dataset unchanged',hashlib.sha256(dataset.read_bytes()).hexdigest()==m['datasetSha256'],m['datasetSha256'])
for r,mode in zip(reports,['fulltext-legacy','fulltext-context','vector']):
 check(mode+' official holdout',r.get('mode')==mode and r.get('split')=='test' and r.get('executionPassed') is True and r.get('datasetSha256')==m['datasetSha256'],r.get('status'))
legacy,context,vector=reports
check('real embeddings',vector.get('semanticQualityVerified') is True and not vector.get('protocolOnly',True),vector.get('semanticQualityVerified'))
check('same configuration',all(r.get('config')==vector.get('config') for r in reports),[r.get('config') for r in reports])
v=vector.get('metrics',{}).get('overall',{});final=v.get('final',{})
check('final Recall@5 >= .85',final.get('recallAt5',-1)>=m['gates']['heldoutFinalRecallAt5'],final.get('recallAt5'))
check('negative final error <= .05',final.get('negativeErrorRate',1)<=m['gates']['negativeFinalErrorRate'] and final.get('negativeCount',0)>0,{'errors':final.get('negativeErrors'),'count':final.get('negativeCount'),'rate':final.get('negativeErrorRate')})
check('zero invalid sources',v.get('violations',-1)==0,v.get('violations'))
for category in ('synonym','spoken'):
 lv=legacy.get('metrics',{}).get('category',{}).get(category,{}).get('final',{}).get('hitAt5',-1)
 rv=vector.get('metrics',{}).get('category',{}).get(category,{}).get('rawVector',{}).get('hitAt5',-1)
 check(category+' raw Hit@5 >= .90',rv>=.90,rv)
 check(category+' improves legacy or preserves high baseline',rv>=lv if lv>=.90 else rv-lv>=.10-1e-12,{'legacy':lv,'rawVector':rv,'differencePercentagePoints':100*(rv-lv)})
rows=vector.get('samples',[])
correct=sum(bool(set(r.get('actualSources',[]))&set(r.get('expectedSources',[]))) for r in rows if not r.get('expectedEmpty'))
fallback_correct=sum(bool(set(r.get('actualSources',[]))&set(r.get('expectedSources',[]))) and r.get('retrievalType')=='FULLTEXT' for r in rows if not r.get('expectedEmpty'))
passed=all(g['passed'] for g in gates)
result={'kind':'SEMANTIC_QUALITY_GATE','passed':passed,'status':'PASS' if passed else 'FAIL','gates':gates,'datasetSha256':m['datasetSha256'],'correctFinalSamples':correct,'correctFromFulltextFallback':fallback_correct,'fulltextShareOfCorrectFinal':fallback_correct/correct if correct else None,'contextFulltextMetrics':context.get('metrics'),'rawAndFinalMetrics':vector.get('metrics'),'scope':'Semantic quality only. Latency, indexing freshness, offline, fault and real migration acceptance are separate gates.'}
pathlib.Path(a.report).write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n');print(a.report,result['status']);sys.exit(0 if passed else 1)
