#!/usr/bin/env bash
# 向量 RAG 索引命令包装（向量RAG改造 阶段一 P1-06）。负责定位仓库、JDK 17 与构建产物，
# 使用者不需要自行拼 Java classpath。命令实现为后端的独立 Spring 上下文
#（com.example.interview.knowledge.cli.RagIndexCli，经 Spring Boot PropertiesLauncher 启动）。
#
# 用法（均从仓库根目录运行）：
#   bash ai-interview/qa/rag_index.sh build --collection knowledge_v1 --report /tmp/rag-p1-build.json
#   bash ai-interview/qa/rag_index.sh verify --collection knowledge_v1 --report /tmp/rag-p1-verify.json
#   bash ai-interview/qa/rag_index.sh alias-inspect --alias knowledge_active
#   bash ai-interview/qa/rag_index.sh build --collection knowledge_v1 --resume-job-id <jobId>   # 从失败 job 恢复
#
# 本脚本自有的包装选项（其余参数原样透传给命令）：
#   --build          强制重新打包（默认：jar 不存在或源码比 jar 新时自动重新打包）
#   --env-file <f>   加载含 RAG_EMBEDDING_API_KEY 等变量的环境文件（KEY=VALUE 每行一条；不回显任何取值）
#
# 环境变量（RAG_EMBEDDING_API_URL / RAG_EMBEDDING_API_KEY / QDRANT_URL 等）由当前 shell 或
# --env-file 注入，与 Compose 使用同一套变量名。配置向量端点示例见 ai-interview/.env.example。
# 退出码即命令退出码：0 全部通过；1 执行未通过（部分失败 / 缺配置 / 对账失败 / 别名未绑定）；2 用法错误。
# build 失败时报告里保留可恢复的 jobId。
# 兼容 macOS 自带 bash 3.2（不使用关联数组 / mapfile）。
set -euo pipefail

AI_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BACKEND_DIR="$AI_DIR/backend"
MAIN_CLASS="${RAG_CLI_MAIN_CLASS:-com.example.interview.knowledge.cli.RagIndexCli}"
LAUNCHER="org.springframework.boot.loader.launch.PropertiesLauncher"
FORCE_BUILD=0
ENV_FILE=""
CMD_ARGS=()

usage() {
    cat <<'USAGE'
用法：bash ai-interview/qa/rag_index.sh [--build] [--env-file <file>] <命令> [选项]
  build --collection <物理collection> [--report <json>] [--resume-job-id <id>]
  verify --collection <collection> [--report <json>]
  cleanup --collection <物理collection> [--dry-run | --apply] [--report <json>]
  alias-inspect --alias <alias> [--report <json>]
  activate|activation-check --job-id <id> (--expected-old <collection>|--first-activation)
    --maintenance-confirmed [--report <json>]
USAGE
}

while [ $# -gt 0 ]; do
    case "$1" in
        --build) FORCE_BUILD=1 ;;
        --env-file)
            [ $# -ge 2 ] || { echo "--env-file 缺少文件路径" >&2; exit 2; }
            ENV_FILE="$2"; shift ;;
        -h|--help) usage; exit 0 ;;
        *) CMD_ARGS+=("$1") ;;
    esac
    shift
done
[ ${#CMD_ARGS[@]} -gt 0 ] || { usage >&2; exit 2; }

# KEY=VALUE 环境文件：导出给 Java 进程继承。只检查文件是否存在，不输出任何取值。
if [ -n "$ENV_FILE" ]; then
    [ -f "$ENV_FILE" ] || { echo "环境文件不存在：$ENV_FILE" >&2; exit 2; }
    set -a
    # shellcheck disable=SC1090
    . "$ENV_FILE"
    set +a
fi

# ---- JDK 17：显式使用，避免 JDK 25 下的构建门禁与测试期兼容问题（同 FIX-17）----
find_java_home() {
    if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ] &&
       "$JAVA_HOME/bin/java" -version 2>&1 | head -n 1 | grep -q 'version "17[."]'; then
        echo "$JAVA_HOME"; return 0
    fi
    local candidate
    for candidate in "$HOME"/tools/jdk-17*/Contents/Home "$HOME"/tools/jdk-17* \
                     /usr/lib/jvm/java-17-* /opt/homebrew/opt/openjdk@17; do
        if [ -x "$candidate/bin/java" ]; then echo "$candidate"; return 0; fi
    done
    if [ -x /usr/libexec/java_home ]; then
        local home
        home="$(/usr/libexec/java_home -v 17 2>/dev/null || true)"
        if [ -n "$home" ] && [ -x "$home/bin/java" ]; then echo "$home"; return 0; fi
    fi
    return 1
}

if ! JAVA17="$(find_java_home)"; then
    echo "未找到 JDK 17：请安装 JDK 17 或设置 JAVA_HOME 指向 JDK 17（当前 JAVA_HOME=${JAVA_HOME:-空}）" >&2
    exit 2
fi
JAVA="$JAVA17/bin/java"

# ---- 构建产物：不存在或源码比 jar 新时重新打包（跳过测试；测试由 mvn test 单独执行）----
find_jar() {
    ls -1 "$BACKEND_DIR"/target/interview-*.jar 2>/dev/null | grep -v '\.original$' | head -n 1 || true
}
needs_build() {
    [ -n "$JAR" ] && [ -f "$JAR" ] || return 0
    [ "$FORCE_BUILD" -eq 1 ] && return 0
    [ -n "$(find "$BACKEND_DIR/src" "$BACKEND_DIR/pom.xml" -type f -newer "$JAR" 2>/dev/null | head -n 1)" ]
}
JAR="$(find_jar)"
if needs_build; then
    echo ">> 打包后端（JDK 17，跳过测试）…" >&2
    if ! ( cd "$BACKEND_DIR" && JAVA_HOME="$JAVA17" mvn -B -q -o package -DskipTests ) 2>&1 | tail -n 20; then
        ( cd "$BACKEND_DIR" && JAVA_HOME="$JAVA17" mvn -B -q package -DskipTests ) 2>&1 | tail -n 20
    fi
    JAR="$(find_jar)"
fi
[ -n "$JAR" ] && [ -f "$JAR" ] || { echo "未找到构建产物：$BACKEND_DIR/target/interview-*.jar" >&2; exit 2; }

echo ">> JDK: $("$JAVA" -version 2>&1 | head -n 1)" >&2
echo ">> jar: $JAR" >&2
exec "$JAVA" -cp "$JAR" -Dloader.main="$MAIN_CLASS" "$LAUNCHER" "${CMD_ARGS[@]}"
