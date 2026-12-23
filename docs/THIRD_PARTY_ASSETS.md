# 第三方素材与依赖清单

项目源代码使用根目录 `LICENSE` 中的 MIT License。以下资产保留各自许可证，
随源码或 APK 一起分发；公开 Release 不得移除这些声明。

| 资产 | 位置 | 许可证 / 要求 |
| --- | --- | --- |
| Noto Sans SC Regular/Bold | `src/main/assets/NotoSansSC-*.otf` | SIL OFL 1.1，`OFL.txt` |
| ZCOOL KuaiLe | `src/main/assets/ZCOOLKuaiLe-Regular.ttf` | SIL OFL 1.1，`docs/licenses/ZCOOLKuaiLe-OFL.txt` |
| lunar.js | `src/main/assets/lunar.js` | MIT，`lunar-LICENSE.txt` |
| Emoji library | `src/main/assets/emoji-library.js` | MIT，`emoji-library-LICENSE.txt` |
| WXLayout / WeChat 排版规则 | `journal-wechat-safe.js` 等 | MIT，`WXLAYOUT-LICENSE.txt`；上游 TanShilongMario/WXLayoutSkill |
| BAAI bge-small-zh-v1.5 ONNX | `src/main/assets/semantic/` | MIT；来源、文件大小与 SHA-256 见 `semantic/THIRD_PARTY_NOTICES.md` |
| ONNX Runtime Android | Gradle 依赖 | MIT，微软 ONNX Runtime |
| sherpa-onnx Android runtime | `libs/sherpa-onnx-static-link-onnxruntime-2.0.4.aar` | Apache-2.0，k2-fsa/sherpa-onnx；静态链接 ONNX Runtime |
| SenseVoice Small ONNX（可选） | 用户在手机设置中按需下载，不随 APK 分发 | FunAudioLLM/SenseVoice 上游 Apache-2.0；来源与校验值见 `JournalSpeechModelSpec.kt` 和 Hugging Face 模型卡 |
| Vosk Android | Gradle 依赖 `com.alphacephei:vosk-android` | Apache-2.0 |
| Vosk 中文 / 英文语音模型 | `vosk-model-cn.zip`、`vosk-model-en.zip` | Apache-2.0；Alpha Cephei 官方模型页标注；全文见 `src/main/assets/vosk-LICENSE.txt` |
| 本地词典释义 | `journal-dictionary.sqlite.gz` | chinese-xinhua（MIT）整理；来源说明见 `docs/DICTIONARY_DATA.md` |
| 词典读音 | `journal-dictionary.sqlite.gz` | CC-CEDICT，CC BY-SA 4.0；需保留署名和相同方式共享 |
| Sakura 模板、SVG 配件、片段与卡通人像 | `src/main/assets/`、`editor-v2/data/` | 本项目/项目定制素材，随项目 MIT 发布；不得含第三方未授权素材 |

Android Gradle 运行依赖的许可证由各自 Maven 元数据提供，包括 AndroidX
(Apache-2.0)、Google Play Services / ML Kit (Google API Terms)、OkHttp
(Apache-2.0)、PDFBox-Android (Apache-2.0)、jsoup (MIT)、Coroutines
(Apache-2.0) 和 ONNX Runtime (MIT)。发布 APK 前应复核最终依赖树没有引入
不兼容许可证。

`小樱mood花瓣标签v2`、`diary_snippets_v2`、`sakura_kit_v4`、欧式 SVG 批次、
融合模板与卡通四视图由项目方提供或委托制作；公开仓库只保留已脱敏的通用素材，
不包含私人署名、头像原图或私人文章。
