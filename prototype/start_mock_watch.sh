#!/usr/bin/env bash
# 模拟手表启动脚本（Git Bash / Linux / macOS）
# 用法：./start_mock_watch.sh [2|3|4]   默认 3 块
# 停止：pkill -f mock_watch.py

set -u
DIR="$(cd "$(dirname "$0")" && pwd)"
COUNT="${1:-3}"
PY="${PY:-python}"

command -v "$PY" >/dev/null 2>&1 || { echo "[错误] 找不到 Python，设置 PY=python3 再试"; exit 1; }

echo "启动 $COUNT 块模拟手表，目录: $DIR"

# A：UDP 发现应答
"$PY" "$DIR/mock_watch.py" --name Watch-A --port 9527 >"$DIR/.mock_a.log" 2>&1 &
sleep 1

if [ "$COUNT" -ge 2 ]; then
  "$PY" "$DIR/mock_watch.py" --name Watch-B --port 9528 \
    --peer 127.0.0.1:9527 --no-udp >"$DIR/.mock_b.log" 2>&1 &
  sleep 1
fi
if [ "$COUNT" -ge 3 ]; then
  "$PY" "$DIR/mock_watch.py" --name Watch-C --port 9529 \
    --peer 127.0.0.1:9527 --peer 127.0.0.1:9528 --no-udp >"$DIR/.mock_c.log" 2>&1 &
  sleep 1
fi
if [ "$COUNT" -ge 4 ]; then
  "$PY" "$DIR/mock_watch.py" --name Watch-D --port 9530 \
    --peer 127.0.0.1:9527 --peer 127.0.0.1:9528 --peer 127.0.0.1:9529 --no-udp >"$DIR/.mock_d.log" 2>&1 &
  sleep 1
fi

echo "完成。日志: $DIR/.mock_[abcd].log"
echo "停止: pkill -f mock_watch.py"
echo "端口: 9527~$((9526 + COUNT))"
wait
