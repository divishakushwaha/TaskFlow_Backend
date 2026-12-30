#!/usr/bin/env python3
"""Serves the dashboard and forwards API calls, so the backend needs no CORS changes."""
import sys, json, urllib.request, urllib.error
from http.server import ThreadingHTTPServer, BaseHTTPRequestHandler
from pathlib import Path

TARGET = (sys.argv[1] if len(sys.argv) > 1 else "https://taskflow-backend-0d1e.onrender.com").rstrip("/")
PAGE = Path(__file__).with_name("index.html")

class Handler(BaseHTTPRequestHandler):
    def reply(self, status, body, ctype):
        self.send_response(status)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def handle_any(self):
        if self.path == "/__target":
            return self.reply(200, json.dumps({"url": TARGET}).encode(), "application/json")
        if self.path == "/__health":
            path = "/"
        elif self.path.startswith("/api/"):
            path = self.path
        else:
            return self.reply(200, PAGE.read_bytes(), "text/html; charset=utf-8")
        length = int(self.headers.get("Content-Length") or 0)
        headers = {k: self.headers[k] for k in ("Authorization", "Content-Type") if self.headers[k]}
        request = urllib.request.Request(TARGET + path, data=self.rfile.read(length) or None,
                                         headers=headers, method=self.command)
        try:
            with urllib.request.urlopen(request, timeout=120) as r:
                status, body, ctype = r.status, r.read(), r.headers.get("Content-Type", "text/plain")
        except urllib.error.HTTPError as e:
            status, body, ctype = e.code, e.read(), e.headers.get("Content-Type", "text/plain")
        except Exception as e:
            status, ctype = 502, "application/json"
            body = json.dumps({"detail": f"Cannot reach {TARGET}: {e}"}).encode()
        self.reply(status, body, ctype)

    do_GET = do_POST = do_PUT = do_PATCH = do_DELETE = handle_any

print(f"Dashboard: http://localhost:5173   ->   API: {TARGET}")
ThreadingHTTPServer(("127.0.0.1", 5173), Handler).serve_forever()
