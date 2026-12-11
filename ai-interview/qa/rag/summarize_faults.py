#!/usr/bin/env python3
"""Turn the current, explicitly selected JUnit suites into reproducible fault evidence."""
import argparse, datetime, json, pathlib, sys, xml.etree.ElementTree as ET
p=argparse.ArgumentParser();p.add_argument('--surefire',required=True);p.add_argument('--classes',required=True);p.add_argument('--run-id',required=True);p.add_argument('--exit-code',type=int,required=True);p.add_argument('--detail',required=True);p.add_argument('--report',required=True);a=p.parse_args()
cases=[];missing=[]
for cls in a.classes.split(','):
 files=list(pathlib.Path(a.surefire).glob('TEST-*.'+cls+'.xml'))
 if len(files)!=1:missing.append(cls);continue
 root=ET.parse(files[0]).getroot()
 # Reject stale success artifacts from an earlier run after a build/launch failure.
 for t in root.findall('testcase'):
  status='FAIL' if t.find('failure') is not None or t.find('error') is not None else 'SKIPPED' if t.find('skipped') is not None else 'PASS'
  cases.append({'suite':cls,'name':t.get('name'),'elapsedMs':float(t.get('time','0'))*1000,'status':status,'expected':'JUnit assertions: bounded fallback / fencing / state recovery / permissions','evidence':'TEST-'+root.get('name')+'.xml'})
try: detail=json.loads(pathlib.Path(a.detail).read_text())
except (ValueError,OSError):detail={};missing.append('fresh P4 fault recovery/migration detail')
passed=a.exit_code==0 and not missing and bool(cases) and all(c['status']=='PASS' for c in cases) and len(detail.get('cases',[]))==12
result={'runId':a.run_id,'recordedAt':datetime.datetime.now().isoformat(),'kind':'FAULTS','passed':passed,'status':'PASS' if passed else 'FAIL','embedding':'LOCAL_STUB_PROTOCOL_ONLY','semanticQualityVerified':False,'processExitCode':a.exit_code,'missing':missing,'cases':cases,'recoveryAndMigration':detail,'limitations':['Worker crash points use persisted unacknowledged tasks and controlled lease expiry, not a forced JVM kill.','The injected faults use synthetic traffic; production-provider latency and recovery remain unverified.']}
pathlib.Path(a.report).write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n');print(a.report, result['status'],len(cases),'checks');sys.exit(0 if passed else 1)
