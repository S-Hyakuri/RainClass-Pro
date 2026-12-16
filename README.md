<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="96" height="96" alt="RainClass Pro 蓝色书本图标">
  <h1>RainClass Pro</h1>
  <p><strong>为长江雨课堂打造的原生 Android 客户端</strong></p>
  <p>上课时跟随老师翻页，课后把课件导出为 PDF，或带着某一页向 AI 提问。</p>
  <p>
    <img alt="Android 8.0 及以上" src="https://img.shields.io/badge/Android-8.0%2B-1976D2?logo=android&amp;logoColor=white">
    <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-6C52C7?logo=kotlin&amp;logoColor=white">
    <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack_Compose-236A88?logo=jetpackcompose&amp;logoColor=white">
    <a href="LICENSE"><img alt="GPL-3.0-only" src="https://img.shields.io/badge/License-GPL--3.0--only-475569"></a>
  </p>
  <p>
    <a href="https://github.com/S-Hyakuri/RainClass-Pro/releases"><strong>下载 APK</strong></a>
    &nbsp; · &nbsp; <a href="#快速开始">快速开始</a>
    &nbsp; · &nbsp; <a href="https://github.com/S-Hyakuri/RainClass-Pro/issues">反馈问题</a>
    &nbsp; · &nbsp; <a href="CONTRIBUTING.md">贡献指南</a>
  </p>
</div>

## 课堂与复习

| 场景 | 你可以做什么 |
| :--- | :--- |
| **课前 · 课程动态** | 查看课程和最新动态，从首页进入正在进行的课堂。 |
| **课中 · 实时课堂** | 跟随老师翻页，回看前面的内容后再回到当前页。收到推题通知时，直接在应用内作答。 |
| **课后 · 课件阅读** | 用网格总览定位某一页，双指放大图表，横屏阅读，或将整份课件导出为 PDF。 |
| **复习 · AI 伴学** | 把看不懂的课件页带入对话，切换模型继续追问，之后从历史会话接着学。 |

## 快速开始

1. 在 [GitHub Releases](https://github.com/S-Hyakuri/RainClass-Pro/releases) 选择版本，展开 **Assets**，下载并安装 `app-release.apk`。
2. 使用[长江雨课堂](https://changjiang.yuketang.cn/)账号登录。想先体验界面，可以选择**离线演示**，无需登录。
3. 从首页进入课程，或在「课件」中查找资料。需要 AI 伴学时，再到设置中配置兼容 OpenAI API 的服务和模型。

> [!NOTE]
> 登录凭据加密保存在设备上。使用 AI 时，提问和随消息附带的课件内容会发送到你配置的服务。发送前请确认内容可以分享。

## 本地开发

准备 **JDK 21** 和 **Android SDK Platform 37**，在 `local.properties` 中设置 `sdk.dir`。在项目根目录运行以下 PowerShell 命令。

```powershell
.\gradlew.bat test
.\gradlew.bat :app:assembleDebug
```

生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。

<details>
<summary><strong>查看模块结构与测试工具</strong></summary>

| 模块 | 职责 |
| --- | --- |
| [app](app) · [feature/auth](feature/auth) | 页面导航、状态管理、登录与多账号切换 |
| [core/model](core/model) · [core/database](core/database) | 领域模型、Room 数据库与凭据存储 |
| [core/network](core/network) · [core/service](core/service) | 雨课堂接口、WebSocket 连接与课堂通知 |
| [core/designsystem](core/designsystem) | Jetpack Compose 组件、主题、圆角与动效 |
| [core/ai](core/ai) · [core/pdf](core/pdf) | AI 流式对话、课件下载与 PDF 导出 |
| [仿真教室](tools/mock-classroom-server/README.md) | 在本地模拟翻页、推题、弱网与断线重连 |

</details>

RainClass Pro 由 [S-Hyakuri](https://github.com/S-Hyakuri) 独立开发和维护。欢迎反馈问题、改进文档或提交代码。参与前可查阅[贡献指南](CONTRIBUTING.md)和[开发规范](docs/00-START-HERE.md)。

## 许可与致谢

本项目采用 [GNU GPL v3.0](LICENSE)（`GPL-3.0-only`）。分发 APK 时，请按许可要求向接收者提供对应源码。[v0.6.5](https://github.com/S-Hyakuri/RainClass-Pro/blob/v0.6.5/LICENSE) 保留发布时的 MIT License。

感谢 [YuketangStudio](https://github.com/RayMorTwinkle/YuketangStudio) 和 [yuketang-helper-auto](https://github.com/ZaytsevZY/yuketang-helper-auto) 对协议分析与答题引擎设计的帮助。详见[第三方声明](THIRD_PARTY_NOTICES.md)。

Copyright (c) 2026 RainClass Pro Contributors
