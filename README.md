# 小樱随记 / Xiaoying Journal

小樱随记是一个手机优先、离线优先的 Android 随记应用。帖子、图片、视频、语音、
心情记录、草稿和 Ying 工作区数据默认保存在应用私有目录；应用不要求 Windows、
云服务或 AI 服务在线才能启动、阅读、编辑、搜索和恢复。

当前公开候选版本：`0.1.0 (1)`。

这是通用公开版：

- 不包含维护者的帖子、媒体、记忆、头像、密钥或默认服务器；
- 只去掉私人头像、署名和部署配置；通用 SVG、配件、模板、词典和本地模型完整保留；
- 不默认连接任何私人 Windows、Telegram Bot、云模型或同步地址；
- 天气默认关闭；用户在 Settings → Weather 填写地点名称、纬度和经度后才请求
  Open-Meteo；
- 公开版使用独立包名 `com.xiaoying.journal`，不会覆盖维护者的私人版。

公开版与私人版的长期边界见 [docs/EDITIONS.md](docs/EDITIONS.md)，安全问题见
[SECURITY.md](SECURITY.md)，使用说明见 [docs/USER-GUIDE.md](docs/USER-GUIDE.md)，
数据流向见 [docs/PRIVACY.md](docs/PRIVACY.md)，近期变更见
[CHANGELOG.md](CHANGELOG.md)，手机系统与 WebView 兼容说明见
[docs/COMPATIBILITY.md](docs/COMPATIBILITY.md)，公开发布流程见
[docs/RELEASING.md](docs/RELEASING.md)。

## 核心功能

- 手机本地日记、草稿、版本记录、回收站与搜索；
- 图片、视频、语音、相册、拍摄和媒体懒加载；
- 富文本/Markdown 编辑、模板、样式、片段、SVG 配件与导出；
- 国内主流 Android 系统（HyperOS、ColorOS、HarmonyOS 兼容版等）的 WebView 与
  后台限制兼容检查；
- 心情时间坐标图与本地心情记录；
- 可选天气：用户自行填写地点名称、纬度和经度，未保存位置时不发送天气请求；
- 首次启动隐私引导，以及跟随系统、简体中文和 English 语言设置；
- Ying 助手与本地工作区，可选配置 AI、MCP、Telegram 或自托管同步；
- 本地备份、便携导入导出、升级检查点与恢复校验。

## 数据原则

- 手机本地 SQLite、JSON 和媒体是默认事实源；
- 同步、网络或 Windows 不可用不得清空手机现有内容；
- 外部 AI、搜索、抓取、Telegram、MCP 和同步都是可选能力；
- 公开版不内嵌个人 Token、API Key、设备地址或固定位置；
- 新同步实现必须保留合并保护、冲突策略和失败回滚。

## 构建

环境要求：

- JDK 17
- Android SDK Platform 35
- Android Build Tools 与 AGP 8.7.3 兼容
- Node.js 22

复制 `local.properties.example` 为 `local.properties`，将 `sdk.dir` 指向本机
Android SDK，然后执行：

```bash
npm ci --prefix editor-v2
node scripts/run-javascript-tests.mjs
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Debug APK 输出到 `build/outputs/apk/debug/`。

## 目录

- `src/main/java/`：Android 应用逻辑
- `src/main/assets/`：随记页面、编辑器、主题、离线模型与通用字体
- `src/main/res/`：Android 资源和快捷方式
- `src/test/`：Android 单元测试与 JavaScript 规则测试
- `editor-v2/`：富文本编辑器源码、测试与通用素材
- `docs/`：版本边界、无障碍与词典数据说明
- `docs/USER-GUIDE.md`：安装、日常使用、备份、天气与可选连接说明
- `docs/PRIVACY.md`：本地数据与可选联网行为说明
- `scripts/`：本地测试与公开发布审计

## 公开发布审计

发布前必须对公开快照和 APK 运行审计：

```powershell
.\scripts\audit-public-release.ps1 `
  -RepositoryRoot . `
  -Apk .\build\outputs\apk\release\XiaoyingJournal-release.apk
```

仓库默认审计会检查用户数据文件、数据库、签名材料、密钥和高风险本地路径。
维护者可以额外提供仓库外的私人关键词清单，但该清单不能提交到公开仓库。

## 许可证

项目代码使用 MIT License；字体、离线模型、词典和其他第三方资产保留各自
许可证，详见 [docs/THIRD_PARTY_ASSETS.md](docs/THIRD_PARTY_ASSETS.md)、
`docs/licenses/` 和 `src/main/assets/` 中的第三方声明。
