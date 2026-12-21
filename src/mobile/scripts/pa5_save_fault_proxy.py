"""Loopback-only fault proxy for the Pixel 7 PA5 transaction retry regression."""

from http.client import HTTPConnection
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import socket
from threading import Lock
from urllib.parse import urlsplit


class Proxy(BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    attempts = {}
    lock = Lock()

    def log_message(self, *args):
        pass

    def forward(self):
        self.close_connection = True
        body = self.rfile.read(int(self.headers.get('Content-Length', 0)))
        attempt = 0
        if self.command == 'POST' and urlsplit(self.path).path == '/api/v1/transactions':
            payload = json.loads(body)
            if payload.get('note', '').startswith('PA5 save interruption '):
                with self.lock:
                    key = payload.get('requestId')
                    attempt = self.attempts[key] = self.attempts.get(key, 0) + 1
                if attempt == 1:
                    print('Attempt 1: disconnected before forwarding', flush=True)
                    self.connection.shutdown(socket.SHUT_RDWR)
                    return

        excluded = {'host', 'connection', 'transfer-encoding', 'content-length', 'server', 'date'}
        headers = {k: v for k, v in self.headers.items() if k.lower() not in excluded}
        upstream = HTTPConnection('127.0.0.1', 18086, timeout=15)
        try:
            upstream.request(self.command, self.path, body or None, headers)
            response = upstream.getresponse()
            data = response.read()
            if attempt:
                print(f'Attempt {attempt}: backend HTTP {response.status}', flush=True)
            if attempt == 2:
                assert response.status in (200, 201), response.status
                print('Attempt 2: disconnected after upstream commit', flush=True)
                self.connection.shutdown(socket.SHUT_RDWR)
                return
            self.send_response(response.status)
            self.send_header('Connection', 'close')
            for key, value in response.getheaders():
                if key.lower() not in excluded:
                    self.send_header(key, value)
            self.send_header('Content-Length', str(len(data)))
            self.end_headers()
            self.wfile.write(data)
        finally:
            upstream.close()

    do_GET = do_POST = do_PATCH = do_DELETE = forward


if __name__ == '__main__':
    print('PA5 QA fault proxy port 18096', flush=True)
    ThreadingHTTPServer(('127.0.0.1', 18096), Proxy).serve_forever()
