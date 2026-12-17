# 通用功能与手机兼容性

公开版的目标是“完整通用功能，只去掉私人信息”，不是精简功能版。公开候选版与
完整运行时基线的资产逐项核对后，以下内容均保留：

- `326` 个内置 SVG 装饰与配件；
- 人像、巡航卡通配件及其矢量数据；
- 内联片段、HTML 结构片段和配套 CSS；
- Sakura Fusion、Hermes 长日记、游记、Note Canvas 和 WeChat 模板；
- 本地词典、语音模型、语义索引、字体、编辑器、模板和配件选择界面；
- 本地备份/恢复、导入导出、天气、可选 AI、MCP 和自托管同步。

公开快照没有带入私人头像原图、作者署名、个人计划/发布脚本、私人 worker 和
维护者配置。公开头像替换为中性樱花图标；通用 SVG、模板和配件没有因为开源而
删除。

## Android 覆盖范围

- 最低 Android 8（API 26），最高按 Android 15（API 35）构建与校验；
- 普通直板手机、长屏比例、折叠屏内外屏、横屏和平板宽度；
- 手势导航、三键导航、刘海/挖孔安全区，以及 `1.3x` 系统字体；
- 系统图片选择器和文件选择器；旧系统回退到标准相册/文档选择器；
- 系统分享面板、标准 `FileProvider` 和 SAF/MediaStore，不要求特定品牌服务。

## 国内主流系统

| 系统 | 运行方式 | 后台任务建议 |
| --- | --- | --- |
| 小米 HyperOS / MIUI | 正常安装 Android APK | 允许自启动；电池策略设为“无限制”，或在最近任务中锁定 |
| OPPO ColorOS / 一加 / realme UI | 正常安装 Android APK | 允许自动启动和后台活动；关闭“智能耗电保护”的严格限制 |
| 华为 HarmonyOS 2/3/4（Android 兼容） | Android APK 可安装 | 应用启动管理改为手动，允许自启动和后台活动 |
| 华为 HarmonyOS NEXT | 不直接运行 Android APK | 需要单独的 HarmonyOS 原生版本，不在当前 APK 范围内 |
| 荣耀 MagicOS、vivo OriginOS/FuntouchOS | 正常安装 Android APK | 允许自启动和后台活动；关闭对定时任务的严格省电限制 |
| Samsung One UI | 正常安装 Android APK | 电池设为“不受限制” |

后台限制只影响依赖系统调度的自托管同步、Telegram 和定时 Ying 任务。日记、
媒体、SVG、模板、搜索和备份始终是手机本地功能，不因后台被限制而不可用。

设置 → `Device compatibility` 会显示当前手机系统家族、WebView 提供方与版本、
后台任务策略，并提供：

- `Battery settings`：打开系统电池优化列表；
- `App settings`：打开本应用详情页，继续设置自启动/后台活动。

不同厂商的系统页面名称可能略有差异。应用不依赖不稳定的厂商私有 Intent，优先
使用 Android 标准设置页，无法打开时回退到应用详情页。

## WebView 兼容

应用不内置浏览器内核，使用系统当前 WebView。推荐 Android System WebView /
华为 WebView / Mi WebView 等为 Chromium `111` 或更新版本。

为兼顾未及时更新 WebView 的手机：

- 不再依赖 `:has()` 选择器，页面模板与 Ying 状态行改由稳定语义类控制；
- `journal-compat.js` 会在缺少 `color-mix()` 的旧 WebView 中，根据当前主题和
  强调色计算兼容的 `rgb/rgba` 值，并在切换明暗/主题颜色时重新计算；
- `IntersectionObserver` 与 `ResizeObserver` 均保留功能降级路径；
- 模板与配件继续使用浏览器原生 SVG，不转成位图，也不减少内容。

旧 WebView 可能仍有极少数字体或模糊效果差异；设置页会显示“建议更新”，但不会
阻止本地使用。更新路径为系统软件更新、系统应用商店或对应厂商的 WebView 组件
更新。

## 验证清单

公开版发布前，除折叠屏基线外，还应至少在以下组合做真机或等效模拟器检查：

1. 小米 HyperOS：360–430px 竖屏、切后台恢复、图片/视频选择、SVG 插入、同步；
2. OPPO ColorOS：系统大字体、手势栏、后台活动限制、分享到其他应用；
3. 华为 HarmonyOS 4：Huawei WebView、系统图片选择器、后台启动与 WebView 更新提示；
4. 折叠屏：外屏打开、展开后重排、内外屏切换不丢草稿和输入光标；
5. 平板/横屏：编辑面板、MA Tools、图片查看器和键盘不遮挡；
6. 旧 WebView：`color-mix` 回退后，主题、卡片边框、心情图和模板配色仍可读。
