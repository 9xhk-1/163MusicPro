<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="163MusicPlus" width="120" height="120">
</p>

<h1 align="center">163MusicPlus</h1>

<p align="center">
  <strong>为小天才 / 儿童智能手表深度定制的网易云音乐播放器</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/version-v20261207%20%28v47%29-brightgreen?style=flat-square" alt="Version">
  <img src="https://img.shields.io/badge/platform-Android%207.1%2B-brightgreen?style=flat-square" alt="Platform">
  <img src="https://img.shields.io/badge/minSdk-23-blue?style=flat-square" alt="minSdk">
  <img src="https://img.shields.io/badge/package-com.qinghe.music163pro-blue?style=flat-square" alt="Package">
</p>

<p align="center">
  直接调用网易云音乐 API，无需第三方中间服务器。<br>
  针对 320×360 方屏与圆形屏幕做了专门适配，全界面支持手势与表冠操作。<br>
  官网：<a href="https://163.imoow.com">https://163.imoow.com</a>
</p>

---

> **仓库说明**：本仓库是 [HMZ137/163MusicPlus](https://github.com/HMZ137/163MusicPlus) 的持续维护分支，
> 基于上游 `9xhk-1/163MusicPro` 二次开发。所有新功能、修复与发版都在本仓库进行；
> 上游原版仓库只作参考，**请勿向 `origin`（9xhk-1）推送**。

---

## ✨ 功能特性

### 🎵 音乐播放
- 在线搜索网易云全曲库，分页加载，支持联想与搜索历史
- 播放 / 暂停 / 上下曲 / 进度拖动，列表循环 / 单曲循环 / 随机
- 在线 LRC 歌词逐行高亮滚动，支持字体、滚动模式与偏移校准
- 倍速播放 0.1x–5.0x（可选音调不变）、定时关闭、音量叠加层
- 表冠调音量（总开关 / 灵敏度 / 上限可配）、防误触模式（未连蓝牙耳机时拦截播放）
- 前台服务 + WakeLock 保活，锁屏与后台不被杀死

### 📚 曲库与收藏
- 收藏管理：云端收藏、歌单、专辑，长按批量操作
- 本地音乐库：扫描 / 排序 / 字母索引，正在播放高亮，封面占位
- 本地歌单可加入在线歌曲，混排播放自动走网络
- 离线下载：下载歌曲到本地，支持离线播放
- 每日推荐 + 本地历史日推（回看最近 10 天）
- 私人漫游 / 排行榜 / 播放历史（最近 200 首）

### 🎧 特色功能
- **听歌识曲**：网易 AFP 音频指纹（4/8/12s 递进识别，本地 WASM 常驻复用），
  支持手动 / 自动模式，自动模式命中即停
- **听 bilibili**：B 站视频解析播放，8 个页面统一卡片语言，分集收藏、历史记录
- **铃声设置**：截取歌曲片段设为手表铃声
- **局域网传歌**：网页端上传，支持自定义背景与真高斯模糊，监控面板含内存 / CPU 占用
- **更多页**：三列磁贴 / M3E 列表两种样式可切换，显隐与排序共用一套配置
- **多登录方式**：扫码登录 / Cookie 登录，Cookie 备份到公共存储，重装自动恢复

### 🎨 视觉与适配
- Material 3 Expressive 视觉：主题色 HCT 派生、16dp 卡片圆角、胶囊控件
- 圆形屏适配：内容收进内接正方形，固定控件在安全区内，列表满宽可滚动
- 自定义主题 / 字体 / 背景，暗色为默认
- 多选动作栏：图标 + 小字按钮直接铺排，点按即触发，滚动时自动收起
- 通知中心（popup / drag 两种模式）、Windows 风格 toast、胶囊消息

---

## 📦 安装

### 从 Release 安装（推荐）

1. 前往 [Releases](https://github.com/HMZ137/163MusicPlus/releases/latest) 下载最新 APK
2. 将 APK 传输到手表（ADB 或文件管理）
3. 在手表上安装并打开

应用内 **设置 → 检测更新** 可直接拉取最新版本清单并跳转更新页。

### 从源码构建

**环境要求**：JDK 8+、Android SDK 34、Gradle

```bash
git clone https://github.com/HMZ137/163MusicPlus.git
cd 163MusicPlus

# 调试版
./gradlew assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk

# 发布版（需配置签名环境变量）
./gradlew assembleRelease
# → app/build/outputs/apk/release/app-release.apk
```

Windows 环境可用隔离构建脚本（位于仓库上一层的 `tools/build-163musicpro.sh`），
无需在本机安装 JDK / Android SDK。

> 签名发布需配置环境变量：`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`（或 `KEYSTORE_BASE64`）。

---

## 🚀 快速开始

1. 打开应用进入播放器主界面
2. **左滑** 查看歌词，**右滑** 关闭歌词 / 返回
3. 点击右上角 **☰** 进入功能菜单，选择搜索、识曲、更多等入口
4. 输入歌曲名即可播放；如需播放 VIP 歌曲，先完成登录：
   - **扫码登录**：用网易云音乐 App 扫码
   - **Cookie 登录**：手动粘贴 Cookie（可从备份恢复）
5. **每日推荐**右上角历史图标可回看最近 10 天的日推；**音乐云盘**右上角图标可直接刷新

---

## 🏗 项目结构

```
app/src/main/
├── java/com/qinghe/music163pro/
│   ├── activity/     # 75+ 个界面（播放、搜索、识曲、B站、设置等）
│   ├── api/          # 网易云 API 调用与加解密（MusicApiHelper、NeteaseApiCrypto）
│   ├── fragment/     # 收藏、本地音乐等分页片段
│   ├── manager/      # 数据管理（收藏、下载、历史、歌单）
│   ├── model/        # 数据模型（Song、CloudItem 等）
│   ├── player/       # 播放器核心（MusicPlayerManager）
│   ├── service/      # 后台服务（MusicPlaybackService）
│   ├── util/         # 工具类（音频指纹、主题、缓存、UI 组件）
│   └── widget/       # 自定义控件
├── assets/           # 听歌识曲 WASM 运行时（afp.js / afp.wasm.js）
└── res/              # 布局、drawable、主题 token
```

---

## ⚙️ 技术规格

| 项目 | 值 |
|------|------|
| 包名 | `com.qinghe.music163pro` |
| 最低 SDK | Android 6.0 (API 23) |
| 目标 SDK | Android 8.1 (API 27) |
| 编译 SDK | Android 14 (API 34) |
| 屏幕适配 | 320×360 方屏 + 圆形屏（内接正方形安全区） |
| API 加密 | WeAPI (AES-128-CBC + RSA)、EAPI |
| 音频指纹 | 网易 AFP（WASM，16k→8k sinc 抗混叠降采样） |
| 主要依赖 | AndroidX AppCompat / Material / ViewPager2 / ExoPlayer |

---

## 🔄 更新机制

应用检查更新时按顺序尝试以下清单（先成功者生效）：

```
https://cdn.jsdelivr.net/gh/HMZ137/163MusicPlus@main/updates/manifest.json
https://raw.githubusercontent.com/HMZ137/163MusicPlus/main/updates/manifest.json
https://cdn.jsdelivr.net/gh/HMZ137/163MusicPlus@main/update.json
https://raw.githubusercontent.com/HMZ137/163MusicPlus/main/update.json
```

发版时更新 `update.json` 与 `updates/manifest.json`，并把 APK 传到对应 tag 的 Release。
版本判定使用 `versionName` 的 8 位日期码（如 `20261207`），避免与构建序号 `versionCode` 量纲混淆。

---

## 🤝 贡献

欢迎提交 Issue 和 Pull Request。

1. Fork 本仓库
2. 创建功能分支（`git checkout -b feature/xxx`）
3. 提交更改（`git commit -m 'feat: xxx'`）
4. 推送到分支（`git push plus feature/xxx`）
5. 打开 Pull Request

> 注意：推送目标为 `plus` 远程（`HMZ137/163MusicPlus`），**不是 `origin`**。

---

## 📄 License

本项目自身代码采用 [MIT License](LICENSE) 开源。网易云音乐相关 API、音频指纹算法与内容版权归网易公司所有；B 站相关接口归哔哩哔哩所有。本项目仅作个人学习与设备适配用途。

## ℹ️ 说明

本项目使用 vibe coding 辅助编写。
