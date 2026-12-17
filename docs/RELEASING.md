# 公开发布流程

公开 Android 版本只从公开仓库的 `vX.Y.Z` 标签构建，使用独立的公开签名密钥。
不要把私人版 keystore、密码、Token 或维护者机器路径放进仓库、Issue 或日志。

## 一次性签名配置

在维护者离线环境生成一次公开 release keystore，并永久备份：

```bash
keytool -genkeypair -v \
  -keystore xiaoying-public-release.jks \
  -alias xiaoying-public \
  -keyalg RSA -keysize 4096 -validity 10000
```

在 GitHub 仓库 Settings → Secrets and variables → Actions 添加：

- `XIAOYING_JOURNAL_KEYSTORE_BASE64`：keystore 文件的 Base64
- `XIAOYING_JOURNAL_KEYSTORE_PASSWORD`
- `XIAOYING_JOURNAL_KEY_ALIAS`
- `XIAOYING_JOURNAL_KEY_PASSWORD`

Linux/macOS 可用 `base64 < xiaoying-public-release.jks | tr -d '\n'` 生成
Base64。Windows PowerShell 可用
`[Convert]::ToBase64String([IO.File]::ReadAllBytes("xiaoying-public-release.jks"))`。

## 发布步骤

1. 更新 `build.gradle.kts` 的 `versionCode` / `versionName`。
2. 在 `CHANGELOG.md` 最上方添加同版本、带日期的章节。
3. 更新 `README.md` 中的当前版本。
4. 运行：

   ```bash
   node scripts/run-javascript-tests.mjs
   ./gradlew testDebugUnitTest lintDebug
   pwsh -File scripts/check-release-consistency.ps1
   ```

5. 提交后创建并推送标签，例如 `v0.1.0`。
6. `.github/workflows/release.yml` 会恢复临时 keystore、运行测试/Lint、构建签名
   APK、校验包名/版本/签名、生成 `SHA256SUMS.txt`，并创建一个**草稿 Release**。
7. 人工检查草稿中的 APK、校验和、许可证与发布说明，再手动发布。

工作流只使用公开仓库的 Secrets，不读取私人仓库或维护者电脑。创建 keystore 后
不要更换，否则已安装用户无法覆盖升级。
