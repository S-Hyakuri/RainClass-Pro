# RainClass Pro

面向 **长江雨课堂（`changjiang.yuketang.cn`）** 的纯原生 Android 学习增强客户端（**Kotlin + Jetpack Compose + Material 3 Expressive**）。

[下载应用](https://github.com/S-Hyakuri/RainClass-Pro/releases) · [开发规范](docs/00-START-HERE.md)

## 核心特点

- **纯原生 UI，彻底脱离雨课堂原网页**：基于 Jetpack Compose 从零重绘首页、实时上课一体台、课后课件中心（含原生高清双指缩放阅读器）、统一 AI 伴学工作台与账号/设置中心。
- **一次性登录 + 多账号硬件级加密隔离**：首次登录或添加账号时仅唤起一次性授权 WebView（兼容微信扫码 / 手机号 / 高校 SSO），自动校验并提取 `Cookie` / `Authorization` 写入 `EncryptedSharedPreferences` 后立即销毁网页；支持多账号一键切换与离线演示模式自由切换。
- **长江雨课堂真实数据通车**：直连 `changjiang.yuketang.cn` 首页动态 Feed、我的课程、正在上课检测（含 `/mooc-api` 回退）、服务端 HTTP `Date` 时钟偏移校准，以及班级上传课件（`type=2`）纯 JSON 高清浏览（Coil 3 内存 + 256MB 磁盘缓存 + 双指缩放/网格总览/横屏全屏）。
- **清晰蓝**沿用 `LocalRainTokens`，支持跟随系统、浅色和深色。原五套主题与动态取色偏好保留兼容读取，设置页已移除相应入口。
- **纯净零遥测**：本机直连雨课堂与用户自配 OpenAI 兼容 AI 端点，不依赖任何第三方代理或统计服务器。

## 模块结构

- `core/model/`：纯 Kotlin 领域模型、多账号与加密凭据契约（`AccountAuthStore`）、服务端时钟校准工具（`ProblemTiming`）、5 主题枚举与插件扩展契约。
- `core/designsystem/`：`RainClassTheme`、`RainClassTokens`（含全部 5 套主题 Token 预设）与通用 Expressive 组件库。
- `core/database/`：Room 离线数据库（账号 / 课程 / 动态 / 课件 / 单页幻灯片）与基于 `EncryptedSharedPreferences` 的硬件加密凭据库（`EncryptedAccountVault`）。
- `core/network/`：OkHttp 4 + Retrofit + Kotlinx Serialization 长江雨课堂协议栈、多账号隔离 `PersistentCookieJar`、HTTP `Date` 服务端时钟同步器、原生 `RainWebSocketClient`、`LessonSessionManager`（含 `pendingUnlocks` 竞态重放）与本地脱敏协议日志（附 `MockWebServer` 单元测试）。
- `core/service/`：`LessonMonitorService` 原生前台保活服务、高优先级锁屏推题通知与纯 Kotlin 合成自定义提示音引擎。
- `core/ai/`：OpenAI 兼容真流式 SSE 客户端（两段式超时、思考链拆分、`tool_calls` 组装）、端点路径自适应与 Kotlin 版 **Answer Engine V2**（附 `MockWebServer` 单测）。
- `core/pdf/`：基于 Android 原生 `PdfDocument` 的横屏零白边流式导出引擎、并发 5 路下载、去 CDN Token 磁盘断点续传缓存、O(1) 8×8 感知哈希去重、`MediaStore` 写入 `Download/RainClassPro/` 与系统分享助手（附 `MockWebServer` 单测）。
- `feature/auth/`：一次性登录 WebView（自动提取凭据后彻底清理并销毁）与多账号管理中心组件。
- `app/`：主应用壳、Coil 3 全局共享会话缓存、`RainClassRepository`、4 大核心页面（含全 6 题型实时答题与超时补交）、原生高清课件阅读器（`CoursewareReaderScreen`）与设置中心（Debug 版含隔离沙箱仿真教室接入）。
- `tools/mock-classroom-server/`：零依赖本地雨课堂协议仿真服务端与网页模拟老师控制台（支持翻页、全 6 题型推题、竞态注入、时钟偏移、弱网断连与超时补交验证）。

## 本地构建与测试

需要 **JDK 21** 与 Android SDK（通过 `local.properties` 配置 `sdk.dir`）：

```powershell
# 运行 JVM 单元测试（:core:model 与 :core:designsystem）
.\gradlew.bat test

# 构建 Debug APK
.\gradlew.bat :app:assembleDebug
```

## 开源许可与致谢

Copyright (c) 2026 RainClass Pro Contributors

RainClass Pro 采用 [GNU General Public License 第 3 版](LICENSE)（`GPL-3.0-only`），不含后续版本。你可以依照该许可使用、修改和再分发本项目。分发 APK 时，请按照许可要求向接收者提供对应源码。本项目不提供任何担保，具体条款见许可原文。

[v0.6.5](https://github.com/S-Hyakuri/RainClass-Pro/blob/v0.6.5/LICENSE) 保留发布时的 MIT License。第三方代码的原始版权和许可声明继续保留。

协议分析与答题引擎设计参考并致谢：
- [RayMorTwinkle/YuketangStudio](https://github.com/RayMorTwinkle/YuketangStudio)
- [ZaytsevZY/yuketang-helper-auto](https://github.com/ZaytsevZY/yuketang-helper-auto)

上游版权声明及许可原文见 [第三方声明](THIRD_PARTY_NOTICES.md)。

## 参与项目

RainClass Pro 由 S-Hyakuri 独立开发和维护。欢迎自愿反馈问题、分享建议、改进文档或提交代码。参与方式和本地构建步骤见[贡献指南](CONTRIBUTING.md)。
