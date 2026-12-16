# RainClass Pro 贡献指南

RainClass Pro 由 S-Hyakuri 独立开发和维护。项目方向、改动取舍和版本发布由作者决定。欢迎自愿参与，哪怕只提供一次问题复现步骤，也能帮助改进应用。

## 如何参与

- **反馈问题**。在 [Issues](https://github.com/S-Hyakuri/RainClass-Pro/issues) 中说明应用版本、设备、Android 版本、复现步骤和预期结果。截图和日志请先脱敏。
- **提出建议**。描述你在什么场景下遇到了什么困难。涉及较大功能或架构调整时，建议先和作者讨论，避免投入后才发现方向不合适。
- **修改文档或代码**。有仓库访问权限且可以提交 Pull Request（PR）时，可从最新的 `dev` 创建分支，向 `dev` 提交 PR。小修复可以直接提 PR，无需先认领 Issue。请说明改动原因、验证结果和未验证的部分。

项目目前为私有仓库，Issues 和 PR 的可用性取决于访问权限。外部贡献由作者审阅并决定是否合并。

说明文字默认使用简体中文，专业术语优先保留英文原文。提交摘要建议采用 `fix: 修复课件加载失败后无法重试的问题` 这样的格式。

## 分支与发布

- `dev` 用于日常开发。作者可直接提交，实验性改动可另开分支。开发中的功能可能尚未完成。
- `pre` 是预览期的默认分支。选取已通过构建和相关回归测试的 `dev` 提交合入，发布预览版时在对应提交上打标签并标记为 Pre-release。
- 首次正式发布时，从已验证的 `pre` 提交创建 `main`，用于维护正式版。

## 贡献许可

提交代码或文档时，请确认你有权将贡献按本项目的 [GPL-3.0-only](LICENSE) 许可提供。引入第三方内容时，请注明来源，保留原始版权与许可声明，并确认许可兼容性。

## 准备本地环境

安装 Git、JDK 21 和 Android SDK。在 Android Studio 的 SDK Manager 安装 Android SDK Platform 37 和 Platform-Tools，命令行的 `JAVA_HOME` 与 IDE 的 Gradle JDK 都指向 JDK 21。应用的最低运行版本为 API 26，目标版本为 API 36。首次构建需要联网下载 Gradle 和依赖。

以下示例在 Windows PowerShell 中执行。有仓库读取权限时可直接克隆，已有工作副本可跳过此步。

```powershell
git clone --branch dev https://github.com/S-Hyakuri/RainClass-Pro.git
Set-Location RainClass-Pro
```

用 Android Studio 打开包含 [settings.gradle.kts](settings.gradle.kts) 的根目录。在根目录的 `local.properties` 中确认 SDK 路径，例如 `sdk.dir=C:/Users/your-name/AppData/Local/Android/Sdk`，请替换为实际路径。此文件仅供本机使用。

在项目根目录使用仓库自带的 Gradle Wrapper。先核对 JVM，再运行测试和构建。

```powershell
.\gradlew.bat --version
.\gradlew.bat test
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease
```

检查各任务是否显示 `BUILD SUCCESSFUL`。APK 位于 `app/build/outputs/apk/debug/app-debug.apk` 和 `app/build/outputs/apk/release/app-release.apk`。当前 [Release 配置](app/build.gradle.kts) 使用调试签名，仅供开发验证。不同机器的调试签名可能不同，不能假定可覆盖安装。

按变更范围选择验证方法。

| 变更范围 | 建议验证 |
| --- | --- |
| 仅文档 | 检查链接、命令、Markdown 渲染和差异，无需构建 APK |
| 领域模型、网络、AI | 分别运行 `:core:model:test`、`:core:network:test`、`:core:ai:test` 等相关 Gradle 任务，补充失败场景 |
| 应用、设计系统、登录 | 在模拟器或测试机复现原问题并复测，记录 API 级别和操作步骤，界面变化附脱敏前后图 |
| 课堂连接、数据库 | 可用 Node.js 和 [仿真教室](tools/mock-classroom-server/README.md) 验证断线重连。数据库变更另测旧数据升级和账号切换 |

模块职责见 [README](README.md)。使用开发代理时遵循 [AGENTS.md](AGENTS.md)，修改应用代码、资源或配置后默认交付 Release APK，需要调试时另附 Debug APK。安装包不纳入 Git。

## AI 辅助与账号安全

- AI 可辅助分析、实现、写测试和文档。作者须逐项读懂差异，核实依赖、接口、来源与许可，亲自检查验证结果。禁止把推测写成实测。保留已有许可、版权和[第三方声明](THIRD_PARTY_NOTICES.md)。
- 使用本人获授权的测试账号，优先采用离线演示、仿真教室和虚构数据。不要共享账号、扫码登录凭据或验证码。未经授权，不把私有源码、课件或师生数据发送给外部 AI 服务。
- 检查提交、Issue、PR、截图、日志和 AI 提示词。移除姓名、学号、二维码、Cookie、Authorization、API Key 和带签名的下载链接。不要上传真实数据库、抓包、签名密钥或本机配置。即使文件已列入 [.gitignore](.gitignore)，也要检查暂存差异。
- 发现泄露立即停止传播，撤销会话或轮换凭据，私下通知维护者并说明影响范围。协调清理历史、附件和日志，不在公开 Issue 粘贴原值，仅删除当前文件无法撤销已泄露的凭据。
