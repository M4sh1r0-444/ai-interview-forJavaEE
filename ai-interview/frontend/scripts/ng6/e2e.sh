#!/usr/bin/env bash
# 从 frontend 执行 bash scripts/ng6/e2e.sh。只用本机已有镜像，不访问开发库和缓存。
set -euo pipefail
cd "$(dirname "$0")/../.."
root="$PWD"
mkdir -p "$root/docs/organic/evidence/ng6"
suite="${1:-admin}"
case "$suite" in admin|verify|rag) ;; *) echo '用法：bash scripts/ng6/e2e.sh admin|verify|rag'; exit 2;; esac
logs="$root/docs/organic/evidence/ng6"
log="$logs/$suite.txt"
exec > >(tee "$log") 2>&1
date '+%F %T %Z'
jar="$root/../backend/target/interview-0.0.1-SNAPSHOT.jar"
java="${NG6_JAVA_HOME:-$HOME/tools/jdk-17.0.20.1+1/Contents/Home}/bin/java"
if [[ ! -x "$java" ]]; then java="$(command -v java)"; fi
if [[ ! -f "$jar" || -n "$(find ../backend/src/main -type f -newer "$jar" -print -quit)" ]]; then
  echo '请先在 backend 用 JDK 17 执行 mvn -DskipTests package 更新后端包。' >&2
  exit 1
fi
docker image inspect mysql:8.0 redis:7-alpine >/dev/null
for port in 5173 18089 19093; do
  if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null; then
    echo "端口 $port 正在使用，拒绝复用未知服务。" >&2
    exit 1
  fi
done
stage="$(mktemp -d "${TMPDIR:-/tmp}/ng6-e2e.XXXXXXXX")"
mysql_id='' redis_id='' backend_pid='' stub_pid='' vector_id=''
cleanup() {
  status=$?
  trap - EXIT
  if [[ "${completed:-0}" != 1 && "$status" == 0 ]]; then status=1; fi
  set +e
  if [[ -n "$backend_pid" ]]; then
    kill "$backend_pid" 2>/dev/null
    wait "$backend_pid" 2>/dev/null
  fi
  if [[ -n "$stub_pid" ]]; then
    kill "$stub_pid" 2>/dev/null
    wait "$stub_pid" 2>/dev/null
  fi
  for id in "$vector_id" "$redis_id" "$mysql_id"; do
    if [[ -n "$id" ]]; then
      docker rm -f -v "$id" >/dev/null || status=1
    fi
  done
  cd "$root"
  rm -rf -- "$stage" || status=1
  echo "本轮临时资源收尾，退出码 $status"
  date '+%F %T %Z'
  exit "$status"
}
trap cleanup EXIT
trap 'exit 130' INT TERM
echo 'NG6 独立 MySQL 8.0 / Redis 7，全新 Flyway 种子，AI_PROVIDER=mock'
# 独立目录保留原项目的登录态、截图与 Playwright 报告。
mkdir -p "$stage/frontend/e2e"
cp -R src public scripts index.html package.json tsconfig*.json vite.config.ts playwright.config.ts eslint.config.* .env.development "$stage/frontend/"
mkdir -p "$stage/qa/samples"
cp ../qa/samples/resume_demo.md ../qa/samples/resume_short.txt "$stage/qa/samples/"
cp e2e/*.ts "$stage/frontend/e2e/"
ln -s "$root/node_modules" "$stage/frontend/node_modules"
export MYSQL_ROOT_PASSWORD="$(openssl rand -hex 20)"
mysql_id="$(docker run -d --pull=never -p 127.0.0.1::3306 -e MYSQL_ROOT_PASSWORD -e MYSQL_DATABASE=ai_interview_ng6 -e MYSQL_ROOT_HOST=% mysql:8.0 --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci --ngram-token-size=2)"
redis_id="$(docker run -d --pull=never -p 127.0.0.1::6379 redis:7-alpine)"
mysql_port="$(docker port "$mysql_id" 3306/tcp | sed -n 's/^127\.0\.0\.1://p')"
redis_port="$(docker port "$redis_id" 6379/tcp | sed -n 's/^127\.0\.0\.1://p')"
[[ "$mysql_port" =~ ^[0-9]+$ && "$redis_port" =~ ^[0-9]+$ ]]
echo "独立容器 ${mysql_id:0:12} / ${redis_id:0:12}，本地端口 $mysql_port / $redis_port"
query() {
  docker exec "$mysql_id" sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql --default-character-set=utf8mb4 -N -h127.0.0.1 -uroot ai_interview_ng6 -e "$1"' sh "$1"
}
for _ in {1..90}; do
  if query 'SELECT 1' >/dev/null 2>&1; then break; fi
  sleep 1
done
[[ "$(query 'SELECT 1')" == 1 ]]
export E2E_BACKEND_URL=http://127.0.0.1:18089 E2E_BASE_URL=http://127.0.0.1:5173
export VITE_PROXY_TARGET="$E2E_BACKEND_URL" VITE_API_BASE_URL='' VITE_WS_BASE_URL=''
echo "E2E_BACKEND_URL=$E2E_BACKEND_URL E2E_BASE_URL=$E2E_BASE_URL VITE_PROXY_TARGET=$VITE_PROXY_TARGET"
unset E2E_RAG_CHECKS E2E_RAG_STUB_CONTROL_URL
export RAG_INDEX_WORKER_ENABLED=false
if [[ "$suite" == rag ]]; then
  vector_id="$(docker run -d --pull=never -p 127.0.0.1::6333 qdrant/qdrant:v1.20.2)"
  vector_port="$(docker port "$vector_id" 6333/tcp | sed -n 's/^127\.0\.0\.1://p')"
  [[ "$vector_port" =~ ^[0-9]+$ ]]
  python3 ../qa/rag/p3_stub_server.py --port 19093 >"$stage/stub.log" 2>&1 &
  stub_pid=$!
  export RAG_INDEX_WORKER_ENABLED=true RAG_INDEX_POLL_INTERVAL_MS=1000
  export RAG_EMBEDDING_API_URL=http://127.0.0.1:19093/embeddings RAG_EMBEDDING_API_KEY=stub-key
  export RAG_EMBEDDING_MODEL=p3-local-stub RAG_EMBEDDING_DIMENSIONS=8
  export RAG_QDRANT_URL="http://127.0.0.1:$vector_port" QDRANT_URL="http://127.0.0.1:$vector_port"
  export RAG_WRITE_COLLECTION=ng6_qa_write RAG_READ_ALIAS=ng6_qa_alias RAG_INDEX_VERSION=ng6-qa
  export E2E_RAG_CHECKS=true E2E_RAG_STUB_CONTROL_URL=http://127.0.0.1:19093/control
  echo "独立 Qdrant ${vector_id:0:12}, ${vector_port}，8 维 Stub，E2E_RAG_CHECKS=true E2E_RAG_STUB_CONTROL_URL=$E2E_RAG_STUB_CONTROL_URL"
  sleep 2
  kill -0 "$stub_pid"
  curl -fsS "$RAG_QDRANT_URL/collections"
fi
cd "$stage"
SPRING_DATASOURCE_PASSWORD="$MYSQL_ROOT_PASSWORD" AI_PROVIDER=mock RAG_MODE=fulltext APP_SECURITY_LOGIN_RATE_LIMIT_PER_MINUTE=1000 \
  UPLOAD_DIR="$stage/uploads" \
  "$java" -jar "$jar" --server.address=127.0.0.1 --server.port=18089 --spring.profiles.active=dev \
  "--spring.datasource.url=jdbc:mysql://127.0.0.1:$mysql_port/ai_interview_ng6?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true" \
  --spring.datasource.username=root --spring.data.redis.host=127.0.0.1 \
  --spring.data.redis.port="$redis_port" --spring.data.redis.database=0 >server.log 2>&1 &
backend_pid=$!
unset MYSQL_ROOT_PASSWORD
for _ in {1..90}; do
  if ! kill -0 "$backend_pid" 2>/dev/null; then
    echo '后端启动失败，以下仅提取异常类和错误编号'
    grep -Eo '[a-zA-Z0-9_.]+(Exception|Error)|SQL State +: [A-Z0-9]+|Error Code +: [0-9]+' server.log | sort -u || true
    exit 1
  fi
  if curl -fsS --max-time 2 "$E2E_BACKEND_URL/actuator/health" 2>/dev/null | grep -q '"UP"'; then break; fi
  sleep 1
done
curl -fsS --max-time 3 "$E2E_BACKEND_URL/actuator/health" | grep '"UP"'
echo
migration="$(query 'SELECT version FROM flyway_schema_history WHERE success = 1 ORDER BY installed_rank DESC LIMIT 1')"
echo "ai_interview_ng6，Flyway V$migration"
[[ "$migration" == 11 ]]
cd "$stage/frontend"
export PLAYWRIGHT_HTML_OPEN=never
unset E2E_ADMIN_USERNAME E2E_ADMIN_PASSWORD
export CI=1
"$java" -version
echo "CI=$CI, node $(node -v), npm $(npm -v)"
result=0
case "$suite" in
  admin) npm run test:e2e -- e2e/admin.spec.ts --workers=1 >"$stage/run.txt" 2>&1 || result=$? ;;
  verify) npm run verify >"$stage/run.txt" 2>&1 || result=$?
    if [[ -f coverage/coverage-summary.json ]]; then cp coverage/coverage-summary.json "$logs/"; fi ;;
  rag) npm run test:e2e -- e2e/knowledge-vector.spec.ts --workers=1 >"$stage/run.txt" 2>&1 || result=$?
    query 'SELECT id,status,target_collection FROM knowledge_index_job'
    curl -fsS "$RAG_QDRANT_URL/collections"
    echo ;;
esac
# 保留测试名和结果。排除失败堆栈、浏览器登录态和业务响应。
sed '/^  [0-9][0-9]*) \[chromium\]/,$d' "$stage/run.txt" | sed -E $'s/\x1b\[[0-9;]*m//g'
echo "npm exit=$result"
if [[ "$result" != 0 ]]; then
  grep -E 'Error:|Timeout|failed|did not run' "$stage/run.txt" | head -20 || true
fi
echo '学生与会话标识'
query "SELECT u.username,s.id,s.mode,s.status FROM sys_user u LEFT JOIN interview_session s ON u.id=s.user_id WHERE u.username LIKE 'e2e%' OR u.username='demo01' ORDER BY s.id"
query "SELECT id,title FROM knowledge_chunk WHERE title LIKE 'E2E%'"
completed=1
exit "$result"
