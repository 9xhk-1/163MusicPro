# -*- coding: utf-8 -*-
"""
模拟手表集群启动器（2026-11-28）

用 Python 的 subprocess 参数列表启动多个 mock_watch.py 实例，彻底绕开
Windows bat 里 `cmd /k "cd /d "%DIR%" && ..."` 的引号转义问题
（DIR 末尾的 \\ 会把引号转义，导致 python 根本没启动 → 浏览器"拒绝连接"）。

用法：
    python launch_mock.py            # 默认 3 块（9527/9528/9529）
    python launch_mock.py 2          # 2 块
    python launch_mock.py 4 --no-browser

停止：本窗口按 Ctrl+C，会一并结束所有子手表进程。
"""

import argparse
import socket
import subprocess
import sys
import time
import webbrowser
from pathlib import Path

HERE = Path(__file__).resolve().parent
SCRIPT = HERE / "mock_watch.py"

BASE_PORT = 9527
NAMES = ["Watch-A", "Watch-B", "Watch-C", "Watch-D"]


def wait_port(port, timeout=15):
    deadline = time.time() + timeout
    while time.time() < deadline:
        try:
            with socket.create_connection(("127.0.0.1", port), timeout=0.4):
                return True
        except OSError:
            time.sleep(0.3)
    return False


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("count", nargs="?", type=int, default=3, help="手表数量，默认 3")
    ap.add_argument("--no-browser", action="store_true", help="不自动开浏览器")
    args = ap.parse_args()
    count = max(1, min(4, args.count))

    if not SCRIPT.exists():
        print(f"[错误] 找不到 {SCRIPT}")
        sys.exit(1)

    procs = []
    ports = []
    try:
        for i in range(count):
            port = BASE_PORT + i
            cmd = [sys.executable, str(SCRIPT), "--name", NAMES[i], "--port", str(port)]
            # A 开 UDP 应答；其余用静态 peer 指向前面所有表，且不开 UDP（45871 只能一个进程绑）
            if i == 0:
                pass  # 默认开 UDP
            else:
                cmd.append("--no-udp")
                for j in range(i):
                    cmd += ["--peer", f"127.0.0.1:{BASE_PORT + j}"]
            p = subprocess.Popen(cmd, cwd=str(HERE))
            procs.append(p)
            ports.append(port)
            print(f"启动 {NAMES[i]}  port={port}  pid={p.pid}", flush=True)
            # 等这个端口就绪再启下一个，避免浏览器抢跑
            if not wait_port(port):
                print(f"[警告] {port} 在 15 秒内未就绪，检查上面是否有报错", flush=True)

        print("\n全部就绪。" + ("打开浏览器…" if not args.no_browser else ""), flush=True)
        if not args.no_browser:
            for port in ports:
                webbrowser.open(f"http://127.0.0.1:{port}/")
                time.sleep(0.3)

        print("\n按 Ctrl+C 停止全部手表。", flush=True)
        while True:
            time.sleep(1)
            # 若有子进程意外退出，提示
            for p, port in zip(procs, ports):
                if p.poll() is not None and p.returncode != 0:
                    print(f"[警告] {port} 的进程已退出（code={p.returncode}）", flush=True)
    except KeyboardInterrupt:
        print("\n正在停止全部手表…", flush=True)
    finally:
        for p in procs:
            if p.poll() is None:
                p.terminate()
        for p in procs:
            try:
                p.wait(timeout=3)
            except subprocess.TimeoutExpired:
                p.kill()
        print("已全部停止。", flush=True)


if __name__ == "__main__":
    main()
