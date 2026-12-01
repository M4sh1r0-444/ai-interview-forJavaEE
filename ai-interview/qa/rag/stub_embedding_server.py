#!/usr/bin/env python3
"""STUB Embedding 服务（向量 RAG 改造 阶段一 / qa/rag）。

用标准库模拟 OpenAI 兼容的 POST /embeddings：按文本哈希返回确定性的 one-hot 占位向量。
**不是真实语义向量**，只用于在没有真实 Key 时端到端验证索引命令的流程、状态与对账
（打包 → CLI 启动 → 扫描 → 写入 → 报告 → 退出码）。用它产出的报告属于 stub 协议报告，
不得当作真实语义效果证据。

用法：
    python3 ai-interview/qa/rag/stub_embedding_server.py [--port 18090] [--dims 8] [--fail-marker 标记]

配合索引命令（必须用 --spring.datasource.url 显式指向测试库，不要用 dev 库）：
    python3 ai-interview/qa/rag/stub_embedding_server.py --port 18090 &
    TEST_DB='jdbc:mysql://127.0.0.1:3306/ai_interview_test?createDatabaseIfNotExist=true&useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai'
    RAG_EMBEDDING_API_URL=http://127.0.0.1:18090/embeddings RAG_EMBEDDING_API_KEY=stub-key \\
    RAG_EMBEDDING_DIMENSIONS=8 QDRANT_URL=http://127.0.0.1:6333 \\
    bash ai-interview/qa/rag_index.sh build --collection rag_cli_e2e --report ai-interview/qa/rag/stub-build.json \\
        --spring.datasource.url="$TEST_DB"

注意：打包 jar 不含 application-test.yml，--spring.profiles.active=test 会让数据源静默回落到默认库；
CLI 会打印实际目标数据库并拒绝这种 profile。详见同目录 README。

--fail-marker：输入中包含该标记时返回 HTTP 500，用于演练"部分来源失败 → --resume-job-id 恢复"。
只打印请求条数与状态码，不打印请求正文或任何 Key。
"""
import argparse
import hashlib
import json
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


def build_handler(dims, fail_marker, counter):
    class Handler(BaseHTTPRequestHandler):
        def do_POST(self):
            if self.path.rstrip("/") != "/embeddings":
                self._send(404, {"error": {"message": "not found"}})
                return
            length = int(self.headers.get("Content-Length", "0"))
            try:
                body = json.loads(self.rfile.read(length).decode("utf-8"))
                inputs = [item if isinstance(item, str) else json.dumps(item) for item in body["input"]]
            except Exception as exc:  # 畸形请求：按服务端错误处理
                self._send(400, {"error": {"message": "bad request: %s" % exc}})
                return
            counter[0] += 1
            if fail_marker and any(fail_marker in text for text in inputs):
                self._send(500, {"error": {"message": "stub failure for marker"}})
                return
            data = []
            for index, text in enumerate(inputs):
                vector = [0.0] * dims
                vector[int.from_bytes(hashlib.sha256(text.encode("utf-8")).digest()[:4], "big") % dims] = 1.0
                data.append({"embedding": vector, "index": index})
            self._send(200, {"data": data, "model": "stub", "usage": {"prompt_tokens": 1, "total_tokens": 1}})

        def _send(self, status, payload):
            raw = json.dumps(payload).encode("utf-8")
            self.send_response(status)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(raw)))
            self.end_headers()
            self.wfile.write(raw)
            sys.stderr.write("[stub-embedding] request #%d -> HTTP %d\n" % (counter[0], status))
            sys.stderr.flush()

        def log_message(self, fmt, *args):  # 静默默认访问日志，避免刷屏
            return

    return Handler


def main():
    parser = argparse.ArgumentParser(description="STUB OpenAI 兼容 Embedding 服务（非真实语义向量）")
    parser.add_argument("--port", type=int, default=18090)
    parser.add_argument("--dims", type=int, default=8, help="占位向量维度（默认 8，仅用于流程验证）")
    parser.add_argument("--fail-marker", default="", help="输入含该标记时返回 HTTP 500")
    args = parser.parse_args()
    counter = [0]
    server = ThreadingHTTPServer(("127.0.0.1", args.port), build_handler(args.dims, args.fail_marker, counter))
    sys.stderr.write("[stub-embedding] listening on http://127.0.0.1:%d/embeddings dims=%d fail-marker=%r\n"
                     % (args.port, args.dims, args.fail_marker))
    sys.stderr.flush()
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
