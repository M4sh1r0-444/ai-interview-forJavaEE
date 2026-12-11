// Counts any attempted vector-client request, including startup checks.
const http = require('node:http')
let calls = 0
const paths = {}
http.createServer((req, res) => {
  res.setHeader('Content-Type', 'application/json')
  if (req.url === '/counts') {
    res.end(JSON.stringify({ calls, paths }))
  } else {
    calls += 1
    const path = req.url.split('?')[0]
    paths[path] = (paths[path] || 0) + 1
    req.resume()
    res.writeHead(503)
    res.end('{"error":"offline sentinel"}')
  }
}).listen(9090, '0.0.0.0')
