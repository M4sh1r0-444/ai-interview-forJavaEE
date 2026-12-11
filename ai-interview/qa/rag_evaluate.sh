#!/usr/bin/env bash
set -euo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
if [ "${1:-}" = --help ] || [ "${1:-}" = -h ]; then
    echo '用法：rag_evaluate.sh [--build] [--env-file <file>] --dataset <jsonl> --split dev|test --mode fulltext-legacy|fulltext-context|vector --report <json>'
    echo '可选：--warmup N --repetitions N --scenario cold|stable|fault|indexing --frozen-config <json> --protocol-only；Spring 参数用 --key=value。退出码：0 执行完成（不代表质量门禁）；1 未验证/失败；2 参数或数据错误。'
    exit 0
fi
export RAG_CLI_MAIN_CLASS=com.example.interview.knowledge.cli.RagEvaluateCli
exec bash "$HERE/rag_index.sh" "$@"
