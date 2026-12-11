#!/usr/bin/env bash
set -euo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
AI_DIR="$(cd "$HERE/.." && pwd)"
RUN_ID="$(date +%Y%m%d-%H%M%S)-$$"
PROJECT="rag-offline-$RUN_ID"
PORT=18086
REPORT_DIR="$HERE/rag/reports"
while [ $# -gt 0 ]; do
  case "$1" in
    --help|-h) echo '用法：verify_rag_offline.sh [--port 18086] [--report-dir <dir>]；独立 Compose 项目/卷，trap 停止本次服务，保留数据卷。退出 0=全部通过，1=失败，2=参数错误。先准备最终后端 jar 和前端 dist；不启动/停止 dev 或主栈。'; exit 0 ;;
    --port) PORT="$2"; shift ;;
    --report-dir) REPORT_DIR="$2"; shift ;;
    *) echo "未知参数：$1" >&2; exit 2 ;;
  esac; shift
done
mkdir -p "$REPORT_DIR"
REPORT_DIR="$(cd "$REPORT_DIR" && pwd)"
export RAG_QA_JAR="$AI_DIR/backend/target/interview-0.0.1-SNAPSHOT.jar"
export RAG_QA_DIST="$AI_DIR/frontend/dist"
export RAG_QA_COUNTER="$HERE/rag/offline-counter.cjs"
[ -f "$RAG_QA_JAR" ] && [ -f "$RAG_QA_DIST/index.html" ] || { echo '请先构建 backend jar / frontend dist' >&2; exit 2; }
export MYSQL_PASSWORD=rag-offline-test-only
export JWT_SECRET=rag-offline-isolated-secret-at-least-32-bytes
export HTTP_BIND=127.0.0.1 HTTP_PORT="$PORT"
COMPOSE=(docker compose --project-directory "$AI_DIR" --project-name "$PROJECT" -f "$AI_DIR/docker-compose.yml" -f "$AI_DIR/docker-compose.offline.yml" -f "$HERE/rag/docker-compose.offline-qa.yml")
ENV_REPORT="$REPORT_DIR/$RUN_ID-offline-environment.json"
BUSINESS_REPORT="$REPORT_DIR/$RUN_ID-offline-business.json"
FINAL_REPORT="$REPORT_DIR/$RUN_ID-offline.json"
STARTED=0
finish() {
  original=$?
  trap - EXIT
  if [ "$STARTED" = 1 ]; then
    "${COMPOSE[@]}" logs --no-color backend > "$REPORT_DIR/$RUN_ID-offline-backend.log" 2>&1 || true
    "${COMPOSE[@]}" stop >/dev/null 2>&1 || original=1
  fi
  python3 - "$FINAL_REPORT" "$ENV_REPORT" "$BUSINESS_REPORT" "$PROJECT" "$original" <<'PY'
import sys,json,pathlib,datetime
final,env,business,project,code=sys.argv[1:]
def read(p):
 try:return json.loads(pathlib.Path(p).read_text())
 except (OSError,ValueError):return {'status':'NOT_RUN'}
e,b=read(env),read(business)
passed=code=='0' and b.get('ok') is True and e.get('vectorClientCalls')==0
pathlib.Path(final).write_text(json.dumps({'runId':datetime.datetime.now().isoformat(),'kind':'OFFLINE','project':project,'passed':passed,'status':'PASS' if passed else 'FAIL','environment':e,'businessReport':business,'businessPassed':b.get('ok',False),'servicesStopped':code=='0','volumesRetained':True,'semanticQualityVerified':False},ensure_ascii=False,indent=2)+'\n')
print(final)
PY
  exit "$original"
}
trap finish EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
"${COMPOSE[@]}" config --quiet
# Bind probe fails before creating any test services when the host port is occupied.
python3 - "$PORT" <<'PY'
import socket,sys
with socket.socket() as s:s.bind(('127.0.0.1',int(sys.argv[1])))
PY
STARTED=1
"${COMPOSE[@]}" up -d --no-build --pull never
BASE="http://127.0.0.1:$PORT"
ready=0
for ((i=0;i<90;i++)); do
  if "${COMPOSE[@]}" exec -T nginx wget -T 3 -q -O /dev/null http://backend:8080/actuator/health > /dev/null 2>&1; then ready=1;break;fi
  sleep 2
done
[ "$ready" = 1 ] || { echo '隔离栈未就绪' >&2;exit 1; }
"${COMPOSE[@]}" config --format json > /tmp/"$PROJECT"-config.json
"${COMPOSE[@]}" ps --format json > "$REPORT_DIR/$RUN_ID-offline-services.jsonl"
# Capture actual mounts without environment values or secrets.
"${COMPOSE[@]}" ps -q | xargs docker inspect --format '{{json .Mounts}}' > "$REPORT_DIR/$RUN_ID-offline-mounts.jsonl"
"${COMPOSE[@]}" exec -T rag-counter node -e "fetch('http://localhost:9090/counts').then(r=>r.text()).then(console.log)" > "$REPORT_DIR/$RUN_ID-offline-startup-counts.json"
python3 - /tmp/"$PROJECT"-config.json "$REPORT_DIR/$RUN_ID-offline-startup-counts.json" "$ENV_REPORT" "$PROJECT" "$PORT" <<'PY'
import json,sys,pathlib
config,counter,dest,project,port=sys.argv[1:];c=json.load(open(config));counts=json.load(open(counter))
assert c['name']==project and c['networks']['svc']['internal']
for service in ['mysql','redis','qdrant','backend','frontend','rag-counter']:assert set(c['services'][service]['networks'])=={'svc'}
e=c['services']['backend']['environment']
assert e['RAG_MODE']=='fulltext' and str(e['RAG_INDEX_WORKER_ENABLED']).lower()=='false' and e['AI_PROVIDER']=='mock'
assert counts['calls']==0
for name,v in c['volumes'].items():assert v['name'].startswith(project+'_') and not v.get('external',False)
pathlib.Path(dest).write_text(json.dumps({'project':project,'port':int(port),'internalNetwork':True,'coreServices':['mysql','redis','qdrant','backend','frontend','rag-counter'],'volumes':{k:v['name'] for k,v in c['volumes'].items()},'startupVectorClientCalls':counts['calls'],'mode':'fulltext','worker':False,'aiProvider':'mock'},indent=2)+'\n')
pathlib.Path(config).unlink() # Expanded config contains test-only secrets; never commit it.
PY
"${COMPOSE[@]}" stop qdrant
"${COMPOSE[@]}" exec -T nginx wget -T 5 -q -O /dev/null http://backend:8080/actuator/health
OFFLINE_DRILL_STRICT=1 OFFLINE_DRILL_ENV="$ENV_REPORT" OFFLINE_DRILL_RESULT="$BUSINESS_REPORT" python3 "$HERE/m6_offline_drill.py" "$BASE"
"${COMPOSE[@]}" exec -T rag-counter node -e "fetch('http://localhost:9090/counts').then(r=>r.text()).then(console.log)" > "$REPORT_DIR/$RUN_ID-offline-final-counts.json"
python3 - "$ENV_REPORT" "$REPORT_DIR/$RUN_ID-offline-final-counts.json" <<'PY'
import json,sys,pathlib
e=json.load(open(sys.argv[1]));counts=json.load(open(sys.argv[2]));assert counts['calls']==0,counts
e.update(vectorClientCalls=counts['calls'],qdrantStoppedDuringBusiness=True,healthWhileQdrantDown=True)
pathlib.Path(sys.argv[1]).write_text(json.dumps(e,indent=2)+'\n')
PY
printf '离线闭环通过；本次项目 %s 将停止，数据卷保留。\n' "$PROJECT"
