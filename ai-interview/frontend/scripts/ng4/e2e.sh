#!/usr/bin/env bash
# 从 frontend 执行 bash scripts/ng4/e2e.sh。只用本机已有镜像，不访问开发库和缓存。
set -euo pipefail
cd "$(dirname "$0")/../.."
root="$PWD"
mkdir -p "$root/docs/organic/evidence/ng4"
log="$root/docs/organic/evidence/ng4/isolated.txt"
exec > >(tee "$log") 2>&1
date '+%F %T %Z'
jar="$root/../backend/target/interview-0.0.1-SNAPSHOT.jar"
java="${JAVA_HOME:-$HOME/tools/jdk-17.0.20.1+1/Contents/Home}/bin/java"
if [[ ! -x "$java" ]]; then java="$(command -v java)"; fi
if [[ ! -f "$jar" || -n "$(find ../backend/src/main -type f -newer "$jar" -print -quit)" ]]; then
  echo '请先在 backend 用 JDK 17 执行 mvn -DskipTests package 更新后端包。' >&2
  exit 1
fi
docker image inspect mysql:8.0 redis:7-alpine >/dev/null
for port in 5173 18089; do
  if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null; then
    echo "端口 $port 正在使用，拒绝复用未知服务。" >&2
    exit 1
  fi
done
stage="$(mktemp -d "${TMPDIR:-/tmp}/ng4-e2e.XXXXXXXX")"
mysql_id='' redis_id='' backend_pid=''
cleanup() {
  status=$?
  trap - EXIT
  set +e
  if [[ -n "$backend_pid" ]]; then
    kill "$backend_pid" 2>/dev/null
    wait "$backend_pid" 2>/dev/null
  fi
  for id in "$redis_id" "$mysql_id"; do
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
echo 'NG4 独立 MySQL 8.0 / Redis 7，全新 Flyway 种子，AI_PROVIDER=mock'
# 独立目录保留原项目的登录态、截图与 Playwright 报告。
mkdir -p "$stage/frontend/e2e"
cp -R src public index.html package.json tsconfig*.json vite.config.ts playwright.config.ts .env.development "$stage/frontend/"
mkdir -p "$stage/qa/samples"
cp ../qa/samples/resume_demo.md ../qa/samples/resume_short.txt "$stage/qa/samples/"
cp e2e/*.ts "$stage/frontend/e2e/"
ln -s "$root/node_modules" "$stage/frontend/node_modules"
export MYSQL_ROOT_PASSWORD="$(openssl rand -hex 20)"
mysql_id="$(docker run -d --pull=never -p 127.0.0.1::3306 -e MYSQL_ROOT_PASSWORD -e MYSQL_DATABASE=ai_interview_ng4 -e MYSQL_ROOT_HOST=% mysql:8.0 --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci --ngram-token-size=2)"
redis_id="$(docker run -d --pull=never -p 127.0.0.1::6379 redis:7-alpine)"
mysql_port="$(docker port "$mysql_id" 3306/tcp | sed -n 's/^127\.0\.0\.1://p')"
redis_port="$(docker port "$redis_id" 6379/tcp | sed -n 's/^127\.0\.0\.1://p')"
[[ "$mysql_port" =~ ^[0-9]+$ && "$redis_port" =~ ^[0-9]+$ ]]
echo "独立容器 ${mysql_id:0:12} / ${redis_id:0:12}，本地端口 $mysql_port / $redis_port"
query() {
  docker exec "$mysql_id" sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -N -h127.0.0.1 -uroot ai_interview_ng4 -e "$1"' sh "$1"
}
for _ in {1..90}; do
  if query 'SELECT 1' >/dev/null 2>&1; then break; fi
  sleep 1
done
[[ "$(query 'SELECT 1')" == 1 ]]
export E2E_BACKEND_URL=http://127.0.0.1:18089 E2E_BASE_URL=http://127.0.0.1:5173
export VITE_PROXY_TARGET="$E2E_BACKEND_URL" VITE_API_BASE_URL='' VITE_WS_BASE_URL=''
echo "E2E_BACKEND_URL=$E2E_BACKEND_URL E2E_BASE_URL=$E2E_BASE_URL VITE_PROXY_TARGET=$VITE_PROXY_TARGET"
cd "$stage"
SPRING_DATASOURCE_PASSWORD="$MYSQL_ROOT_PASSWORD" AI_PROVIDER=mock RAG_MODE=fulltext APP_SECURITY_LOGIN_RATE_LIMIT_PER_MINUTE=1000 \
  RAG_INDEX_WORKER_ENABLED=false UPLOAD_DIR="$stage/uploads" \
  "$java" -jar "$jar" --server.address=127.0.0.1 --server.port=18089 --spring.profiles.active=dev \
  "--spring.datasource.url=jdbc:mysql://127.0.0.1:$mysql_port/ai_interview_ng4?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true" \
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
echo "ai_interview_ng4，Flyway V$migration"
[[ "$migration" == 11 ]]
cd "$stage/frontend"
export PLAYWRIGHT_HTML_OPEN=never
unset E2E_ADMIN_USERNAME E2E_ADMIN_PASSWORD
result=0
# 只保留用例结果，失败堆栈可能包含表单输入，不能写入证据。
run_suite() {
  date '+%F %T %Z'
  echo "npm run test:e2e -- $*"
  npm run test:e2e -- "$@" 2>&1 | grep -E '^(Running |  [✓✘-]|  [0-9]+ (passed|failed|skipped|did not run)|  [0-9]+\) \[chromium\])' || result=1
}
run_suite e2e/f2-text-interview.spec.ts --workers=1
run_suite e2e/audio-flow.spec.ts --grep '语音面试|ASR 断网降级' --workers=1
run_suite e2e/resume.spec.ts --grep '个性化设置' --workers=1
echo '本轮学生、会话标识、模式与状态'
query "SELECT u.username,s.id,s.mode,s.status FROM sys_user u JOIN interview_session s ON u.id=s.user_id WHERE u.username REGEXP '^e2e_[0-9]+' OR u.username='demo01' ORDER BY s.id"
echo '简历 id / 删除标志'
query 'SELECT id,deleted FROM resume'
exit "$result"
