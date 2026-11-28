# -*- coding: utf-8 -*-
"""
模拟手表 —— 局域网多设备传输测试服务（2026-11-28）

用途
====
手表真机不方便同时开多台时，用本脚本在电脑上起多个实例，每个实例模拟一块手表：
接口完全对齐 app 里的 LanTransferServer + LanDiscovery，所以能跟真实的
lan_upload.html 网页端、真手表、以及其它模拟手表互通（发现 / 发送 / 接收 / 监控）。

用法
====
    python mock_watch.py --name 手表A --port 9527
    python mock_watch.py --name 手表B --port 9528 --peer 127.0.0.1:9527
    python mock_watch.py --name 手表C --port 9529 --peer 127.0.0.1:9527 --peer 127.0.0.1:9528

参数：
  --name    本表显示名（出现在设备列表里）
  --port    HTTP 端口（默认 9527，与真手表一致；多开会冲突就换端口）
  --peer    静态对端 ip:port，可重复。UDP 广播不可靠时用它手动组网，
            /api/devices 会把静态对端和 UDP 扫描结果合并返回。
  --no-udp  不启 UDP 发现应答（只用静态 peer，避免 Windows 上 45871 端口被占用）
  --dir     收件文件保存目录（默认 ./mock_watch_files/<name>）

打开浏览器访问 http://127.0.0.1:<port>/ 即可操作这块模拟手表。
多开几个实例、在页面里互相勾选目标设备发送，即可测试多设备传输。
"""

import argparse
import json
import os
import socket
import threading
import time
import urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

HERE = Path(__file__).resolve().parent
HTML_FILE = HERE / "mock_watch.html"
# 真实传歌网页（App 内置资源）。用 --page 指定时改为 serve 它，
# 方便在电脑上直接调真实网页的深/浅主题与多设备传输。
REAL_UPLOAD_PAGE = HERE.parent / "app" / "src" / "main" / "assets" / "lan_upload.html"

UDP_PORT = 45871
MAGIC = "163MUSICPLUS_LAN/1"
DISCOVER = MAGIC + " DISCOVER"

# 全局运行配置（单实例内共享）
CFG = {
    "name": "模拟手表",
    "port": 9527,
    "peers": [],          # [(ip, port)]
    "udp": True,
    "save_dir": None,
    "inbox": [],          # [{id,name,size,time,from,path}]
    "rx_seq": 0,
    "page": HTML_FILE,
    "lock": threading.Lock(),
}


def log(msg):
    print(f"[{time.strftime('%H:%M:%S')}] [{CFG['name']}] {msg}", flush=True)


def local_ip():
    """获取本机局域网 IP（用于 UDP 应答里的信息，不严格）"""
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("8.8.8.8", 80))
        ip = s.getsockname()[0]
        s.close()
        return ip
    except Exception:
        return "127.0.0.1"


# ---------------- UDP 发现：应答 + 扫描 ----------------

def udp_responder():
    if not CFG["udp"]:
        return
    try:
        sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        sock.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
        sock.bind(("", UDP_PORT))
        sock.settimeout(1.0)
        log(f"UDP 发现应答已启动 :{UDP_PORT}")
    except Exception as e:
        log(f"UDP 应答启动失败（可用 --no-udp 跳过）: {e}")
        return
    while True:
        try:
            data, addr = sock.recvfrom(512)
            text = data.decode("utf-8", "ignore").strip()
            if text != DISCOVER:
                continue
            reply = json.dumps({
                "name": CFG["name"], "port": CFG["port"], "rx": True
            }).encode("utf-8")
            sock.sendto(reply, addr)
        except socket.timeout:
            continue
        except Exception:
            continue


def udp_scan():
    """广播一次 DISCOVER，收集 1.2 秒内的应答；返回 [(name, ip, port)]"""
    found = {}
    if not CFG["udp"]:
        return []
    try:
        sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        sock.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
        sock.settimeout(0.3)
        probe = DISCOVER.encode("utf-8")
        for target in ("255.255.255.255",):
            try:
                sock.sendto(probe, (target, UDP_PORT))
            except Exception:
                pass
        deadline = time.time() + 1.2
        while time.time() < deadline:
            try:
                data, addr = sock.recvfrom(512)
            except socket.timeout:
                continue
            text = data.decode("utf-8", "ignore").strip()
            if not text.startswith("{"):
                continue
            try:
                j = json.loads(text)
                port = int(j.get("port", 0))
                if port <= 0:
                    continue
                ip = addr[0]
                if ip == "127.0.0.1" and port == CFG["port"]:
                    continue  # 自己
                found[f"{ip}:{port}"] = (j.get("name") or ip, ip, port)
            except Exception:
                continue
        sock.close()
    except Exception:
        pass
    return list(found.values())


# ---------------- HTTP 服务 ----------------

class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        pass  # 静默访问日志，只打自己的 log()

    # ---- 工具 ----
    def _send(self, code, body=b"", ctype="application/json; charset=utf-8", extra=None):
        if isinstance(body, str):
            body = body.encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Cache-Control", "no-store, no-cache")
        for k, v in (extra or {}).items():
            self.send_header(k, v)
        self.end_headers()
        try:
            self.wfile.write(body)
        except Exception:
            pass

    def _json(self, obj, code=200):
        self._send(code, json.dumps(obj, ensure_ascii=False))

    def _read_body(self, length):
        n = int(length or 0)
        if n > 0:
            return self.rfile.read(n)
        # chunked：读到结束（简化实现：按块读直到 0 块）
        if self.headers.get("Transfer-Encoding", "").lower() == "chunked":
            out = bytearray()
            while True:
                line = self.rfile.readline().strip()
                if not line:
                    break
                try:
                    size = int(line.split(b";")[0], 16)
                except Exception:
                    break
                if size == 0:
                    self.rfile.readline()
                    break
                out += self.rfile.read(size)
                self.rfile.readline()
            return bytes(out)
        return b""

    # ---- GET ----
    def do_GET(self):
        u = urllib.parse.urlparse(self.path)
        path = u.path
        q = urllib.parse.parse_qs(u.query)

        if path in ("/", "/index.html"):
            try:
                html = CFG["page"].read_text(encoding="utf-8")
            except Exception as e:
                html = f"<h1>找不到页面文件</h1><p>{e}</p>"
            self._send(200, html, "text/html; charset=utf-8")

        elif path == "/api/status":
            self._json(self.build_status())

        elif path == "/api/devices":
            self._json(self.build_devices())

        elif path == "/api/inbox":
            with CFG["lock"]:
                items = list(CFG["inbox"])
            self._json({"ok": True, "files": items, "received": items})

        elif path == "/api/files":
            # 列出保存目录里的文件（对应真服务的 /api/files）
            d = CFG["save_dir"]
            files = []
            if d.exists():
                for f in sorted(d.iterdir(), key=lambda x: x.stat().st_mtime, reverse=True):
                    if f.is_file() and not f.name.startswith("."):
                        files.append({"name": f.name, "size": f.stat().st_size,
                                      "time": int(f.stat().st_mtime * 1000)})
            self._json({"ok": True, "dir": d.name, "files": files})

        elif path == "/api/file":
            name = (q.get("name") or [""])[0]
            f = safe_child(CFG["save_dir"], name)
            if f is None or not f.is_file():
                self._json({"ok": False, "error": "not found"}, 404)
                return
            self.stream_file(f)

        elif path.startswith("/api/download/"):
            name = urllib.parse.unquote(path[len("/api/download/"):])
            f = safe_child(CFG["save_dir"], name)
            if f is None or not f.is_file():
                self._json({"ok": False, "error": "not found"}, 404)
                return
            self.stream_file(f)

        elif path == "/api/events":
            # SSE 占位：真服务有，这里直接保持连接不发数据，前端用轮询即可
            self.send_response(200)
            self.send_header("Content-Type", "text/event-stream")
            self.send_header("Access-Control-Allow-Origin", "*")
            self.send_header("Cache-Control", "no-cache")
            self.end_headers()
            try:
                for _ in range(30):
                    self.wfile.write(b": keepalive\n\n")
                    self.wfile.flush()
                    time.sleep(1)
            except Exception:
                pass

        else:
            self._json({"ok": False, "error": "not found"}, 404)

    def do_OPTIONS(self):
        self._send(204, b"", "text/plain; charset=utf-8")

    def do_DELETE(self):
        u = urllib.parse.urlparse(self.path)
        if u.path.startswith("/api/inbox/"):
            rid = urllib.parse.unquote(u.path[len("/api/inbox/"):])
            with CFG["lock"]:
                before = len(CFG["inbox"])
                CFG["inbox"] = [x for x in CFG["inbox"] if x["id"] != rid]
                removed = before - len(CFG["inbox"])
            self._json({"ok": True, "removed": removed})
        else:
            self._json({"ok": False, "error": "not found"}, 404)

    def do_POST(self):
        u = urllib.parse.urlparse(self.path)
        if u.path != "/upload":
            self._json({"ok": False, "error": "not found"}, 404)
            return
        q = urllib.parse.parse_qs(u.query)
        name = (q.get("name") or ["unnamed"])[0]
        safe = sanitize(name)
        data = self._read_body(self.headers.get("Content-Length"))
        d = CFG["save_dir"]
        d.mkdir(parents=True, exist_ok=True)
        target = unique_child(d, safe)
        try:
            target.write_bytes(data)
        except Exception as e:
            self._json({"ok": False, "error": f"写入失败: {e}"}, 500)
            return
        with CFG["lock"]:
            CFG["rx_seq"] += 1
            CFG["inbox"].insert(0, {
                "id": f"rx{CFG['rx_seq']}",
                "name": target.name,
                "size": len(data),
                "time": int(time.time() * 1000),
                "from": self.client_address[0] if self.client_address else "未知设备",
                "path": str(target),
            })
        log(f"收到文件 {target.name} ({len(data)} 字节) 来自 {self.client_address[0]}")
        self._json({"ok": True, "name": target.name, "size": len(data)})

    # ---- 状态 JSON（字段对齐真 LanTransferServer）----
    def build_status(self):
        with CFG["lock"]:
            received = len(CFG["inbox"])
        return {
            "playing": False, "song": "", "artist": "",
            "positionMs": 0, "durationMs": 0, "playMode": "列表循环",
            "volume": 60, "battery": 88, "charging": True,
            "network": "WiFi", "networkDetail": "mock",
            "sleepTimerActive": False, "sleepTimerRemainingMs": 0, "sleepTimerMode": "",
            "downloading": 0, "downloadName": "", "downloadPercent": -1,
            "memUsedMb": 42, "memTotalMb": 128, "memMaxMb": 256, "cpuPercent": 3,
            "ts": int(time.time() * 1000),
            "name": CFG["name"], "rx": CFG["udp"] or bool(CFG["peers"]),
            "received": received,
        }

    def build_devices(self):
        devices = []
        seen = set()
        # UDP 扫描
        for name, ip, port in udp_scan():
            key = f"{ip}:{port}"
            if key in seen:
                continue
            seen.add(key)
            devices.append({"name": name, "ip": ip, "port": port})
        # 静态 peer（手动组网，UDP 不可靠时兜底）
        for ip, port in CFG["peers"]:
            key = f"{ip}:{port}"
            if key in seen or (ip == "127.0.0.1" and port == CFG["port"]):
                continue
            seen.add(key)
            devices.append({"name": f"模拟手表 {port}", "ip": ip, "port": port})
        # 给前端一个稳定 key/base
        for d in devices:
            d["key"] = f"{d['ip']}:{d['port']}"
            d["base"] = f"http://{d['ip']}:{d['port']}"
        return {
            "ok": True,
            "self": {"name": CFG["name"], "ip": local_ip(),
                     "port": CFG["port"], "rx": True},
            "devices": devices,
        }

    def stream_file(self, f):
        import mimetypes
        ctype = mimetypes.guess_type(f.name)[0] or "application/octet-stream"
        size = f.stat().st_size
        self.send_response(200)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(size))
        self.send_header("Content-Disposition",
                         'attachment; filename="' + urllib.parse.quote(f.name) + '"')
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()
        try:
            with f.open("rb") as fp:
                while True:
                    chunk = fp.read(64 * 1024)
                    if not chunk:
                        break
                    self.wfile.write(chunk)
        except Exception:
            pass


def sanitize(name):
    name = (name or "").strip().replace("/", "_").replace("\\", "_")
    name = name.replace("..", "_").strip()
    return name[:120] or "unnamed"


def safe_child(directory, name):
    safe = sanitize(name)
    f = (directory / safe).resolve()
    try:
        f.relative_to(directory.resolve())
    except ValueError:
        return None
    return f


def unique_child(directory, name):
    f = safe_child(directory, name)
    if f is None or not f.exists():
        return f if f else directory / sanitize(name)
    stem, ext = os.path.splitext(f.name)
    i = 1
    while True:
        cand = directory / f"{stem}({i}){ext}"
        if not cand.exists():
            return cand
        i += 1


def main():
    ap = argparse.ArgumentParser(description="模拟手表 · 局域网多设备传输测试")
    ap.add_argument("--name", default="模拟手表")
    ap.add_argument("--port", type=int, default=9527)
    ap.add_argument("--peer", action="append", default=[], help="静态对端 ip:port，可重复")
    ap.add_argument("--no-udp", action="store_true", help="不启 UDP 发现应答")
    ap.add_argument("--dir", default=None, help="收件保存目录")
    ap.add_argument("--page", default=None,
                    help="要 serve 的网页文件路径；默认 mock_watch.html。"
                         "传 'real' 则 serve App 内置的真实传歌网页 lan_upload.html")
    args = ap.parse_args()

    page = HTML_FILE
    if args.page:
        if args.page.lower() == "real":
            page = REAL_UPLOAD_PAGE
        else:
            page = Path(args.page).resolve()
        if not page.exists():
            print(f"[错误] 页面文件不存在: {page}")
            sys.exit(1)
    CFG["page"] = page

    CFG["name"] = args.name
    CFG["port"] = args.port
    CFG["udp"] = not args.no_udp
    CFG["save_dir"] = Path(args.dir).resolve() if args.dir else (HERE / "mock_watch_files" / sanitize(args.name))
    for p in args.peer:
        if ":" in p:
            ip, port = p.rsplit(":", 1)
            try:
                CFG["peers"].append((ip.strip(), int(port)))
            except ValueError:
                pass

    CFG["save_dir"].mkdir(parents=True, exist_ok=True)
    log(f"HTTP 服务 http://0.0.0.0:{args.port}/  收件目录 {CFG['save_dir']}")
    log(f"页面: {CFG['page']}")
    if CFG["peers"]:
        log("静态对端: " + ", ".join(f"{ip}:{p}" for ip, p in CFG["peers"]))

    if CFG["udp"]:
        threading.Thread(target=udp_responder, daemon=True).start()

    server = ThreadingHTTPServer(("0.0.0.0", args.port), Handler)
    server.daemon_threads = True
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        log("已停止")
        server.shutdown()


if __name__ == "__main__":
    main()
