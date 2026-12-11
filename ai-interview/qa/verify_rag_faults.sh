#!/usr/bin/env bash
set -euo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKEND="$(cd "$HERE/../backend" && pwd)"
RUN_ID="$(date +%Y%m%d-%H%M%S)-$$"
REPORT_DIR="$HERE/rag/reports"
while [ $# -gt 0 ]; do
  case "$1" in
    --help|-h) echo '用法：verify_rag_faults.sh [--report-dir <dir>]；显式运行真实 MySQL/Qdrant + 可控本地 Stub 的故障、恢复、切换/回滚检查，不修改宿主机网络。退出 0=无失败无必测跳过，1=失败。需要 JDK17、测试库 ai_interview_test、localhost 3306/6380/6333。';exit 0 ;;
    --report-dir) REPORT_DIR="$2";shift ;;
    *) echo "未知参数：$1" >&2;exit 2 ;;
  esac;shift
done
mkdir -p "$REPORT_DIR";REPORT_DIR="$(cd "$REPORT_DIR" && pwd)"
export JAVA_HOME="${JAVA_HOME:-$HOME/tools/jdk-17.0.20.1+1/Contents/Home}"
export RAG_QDRANT_IT=true RAG_P4_REPORT="$REPORT_DIR/$RUN_ID-fault-recovery.json"
TESTS=EmbeddingProviderTest,QdrantVectorStoreTest,KnowledgeRetrievalFallbackTest,VectorKnowledgeSearchTest,RetrievalCancellationTest,RagSqlDeadlineIT,KnowledgeIndexRetryTest,KnowledgeIndexLifecycleIT,KnowledgeIndexQdrantIT,TurnKnowledgeInjectionIT,P4FaultRecoveryIT,RagActivationTest
RESULT=0
(cd "$BACKEND" && mvn -B -o "-Dtest=$TESTS" test) > "$REPORT_DIR/$RUN_ID-faults.log" 2>&1 || RESULT=$?
python3 "$HERE/rag/summarize_faults.py" --surefire "$BACKEND/target/surefire-reports" --classes "$TESTS" --run-id "$RUN_ID" --exit-code "$RESULT" --detail "$RAG_P4_REPORT" --report "$REPORT_DIR/$RUN_ID-faults.json"
