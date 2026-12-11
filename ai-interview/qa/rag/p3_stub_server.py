#!/usr/bin/env python3
"""LOCAL STUB embeddings for P3 fault recovery E2E; never use these vectors for semantic evaluation."""
import argparse
import hashlib
import json
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--port', type=int, default=19093)
args = parser.parse_args()
state = {'fail': False}

class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers.get('Content-Length', 0))) or '{}')
        status = 200
        if self.path == '/control':
            state['fail'] = body.get('fail') is True
            result = {'fail': state['fail']}
        elif self.path == '/embeddings':
            inputs = body.get('input', [])
            if state['fail'] and any('E2E-P3' in text for text in inputs):
                status, result = 401, {'error': {'message': 'P3 injected AUTH failure'}}
            else:
                dims = int(body.get('dimensions', 8))
                data = []
                for i, text in enumerate(inputs):
                    vector = [0.0] * dims
                    vector[int.from_bytes(hashlib.sha256(text.encode()).digest()[:4], 'big') % dims] = 1.0
                    data.append({'index': i, 'embedding': vector})
                result = {'data': data, 'model': 'LOCAL_STUB_PROTOCOL_ONLY'}
        else:
            status, result = 404, {'error': 'unknown path'}
        encoded = json.dumps(result).encode()
        self.send_response(status)
        self.send_header('Content-Type', 'application/json')
        self.send_header('Content-Length', str(len(encoded)))
        self.end_headers()
        self.wfile.write(encoded)
    def log_message(self, *args):
        pass

print(f'LOCAL STUB ONLY: http://127.0.0.1:{args.port}/embeddings', flush=True)
ThreadingHTTPServer(('127.0.0.1', args.port), Handler).serve_forever()
