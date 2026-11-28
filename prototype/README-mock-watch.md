# 模拟手表 · 局域网多设备传输测试

用电脑起多个「模拟手表」实例，替代真手表测试多设备发现、发送、接收、状态监控。
接口完全对齐 app 内的 `LanTransferServer` + `LanDiscovery`，可与真实网页端 `lan_upload.html`、真手表互通。

## 文件

- `launch_mock.py` —— 集群启动器（Python subprocess 启动多实例，无 CMD 引号问题）
- `mock_watch.py` —— 单实例服务（HTTP + UDP 发现 + 静态 peer）
- `mock_watch.html` —— 模拟手表界面（发送 / 接收 / 状态监控），由服务自动 serve

## 一键启动（推荐）

**Windows**：双击 `start_mock_watch.bat`，或在命令行：
```
start_mock_watch.bat        :: 默认起 3 块手表（9527/9528/9529）
start_mock_watch.bat 2      :: 只起 2 块
```
脚本会给每块手表开一个独立窗口，并自动用浏览器打开对应地址。关掉某个窗口就停掉那块表。

> **关于「拒绝连接」**：旧版 bat 用 `cmd /k "cd /d "%DIR%" && ..."` 启动，
> `DIR` 末尾的反斜杠会把引号转义、导致 Python 根本没启动（浏览器却照常打开 → 拒绝连接）。
> 现已改成 bat 只调 `launch_mock.py`，由 Python 用参数列表启动各实例，
> 且等每个端口真正就绪后才开浏览器。双击后**在那个黑窗口按 Ctrl+C** 可一次停掉全部手表。
>
> 如果仍拒绝连接：
> 1. 看黑窗口里各表的启动日志（`启动 Watch-A port=9527 pid=…`）和有无报错；
> 2. 旧实例没关干净 → 任务管理器结束 `python.exe`，或 `taskkill /F /IM python.exe` 后重跑；
> 3. 手动确认：浏览器访问 `http://127.0.0.1:9527/`，能开就正常。

**Git Bash / Linux / macOS**：
```
./start_mock_watch.sh 3     # 起 3 块，日志写到 .mock_a.log 等
pkill -f mock_watch.py      # 停止全部
```

## 手动启动（不用脚本）

在本目录开多个终端，每个实例是一块手表：

```bash
# 手表 A：9527，开启 UDP 发现应答
python mock_watch.py --name 手表A --port 9527

# 手表 B：9528，静态指定 A（UDP 广播不稳时用它兜底）
python mock_watch.py --name 手表B --port 9528 --peer 127.0.0.1:9527 --no-udp

# 手表 C：9529，静态指定 A 和 B
python mock_watch.py --name 手表C --port 9529 --peer 127.0.0.1:9527 --peer 127.0.0.1:9528 --no-udp
```

浏览器分别打开：

- http://127.0.0.1:9527/  （A）
- http://127.0.0.1:9528/  （B）
- http://127.0.0.1:9529/  （C）

多机测试时把 `--peer` / 地址里的 `127.0.0.1` 换成对方实际局域网 IP（如 `192.168.1.50:9527`）。

## 参数

| 参数 | 说明 |
|---|---|
| `--name` | 显示名，出现在设备列表里 |
| `--port` | HTTP 端口，默认 9527（多开需不同端口） |
| `--peer ip:port` | 静态对端，可重复；`/api/devices` 会把它和 UDP 扫描结果合并 |
| `--no-udp` | 不启 UDP 应答/扫描，只用静态 peer（Windows 45871 端口被占用时用） |
| `--dir` | 收件保存目录，默认 `./mock_watch_files/<name>` |

## 测什么

- **设备发现**：发送页点「重新扫描」，应看到其它实例；`--peer` 的静态对端也会列出
- **多设备发送**：勾选多个目标设备 + 多个文件，点「发送到已选设备」，逐个 POST 到各表的 `/upload`
- **接收**：目标表切到「接收」，收件箱应出现文件，可点「下载」
- **状态监控**：切到「状态监控」，选一块表，每秒刷新一次（与真网页端一致）
- **与真网页端互通**：真手表 serve 的 `lan_upload.html` 打开后，其设备扫描（UDP）能发现开了 UDP 应答的模拟手表，可直接给模拟手表发文件

## 接口对齐

实现的服务端接口与真 `LanTransferServer` 一致：
`GET /`、`POST /upload?name=…`、`GET /api/status`、`GET /api/devices`、
`GET /api/inbox`、`GET /api/files`、`GET /api/file?name=…`、
`GET /api/download/{name}`、`DELETE /api/inbox/{id}`、`GET /api/events`、`OPTIONS`。

UDP：`45871` 端口收 `163MUSICPLUS_LAN/1 DISCOVER`，回 `{"name":…,"port":…,"rx":true}`。
