# RainClass Pro 0.3.0 — 本地仿真教室服务端

零外部依赖（仅需本机已安装的 Node.js），用于在没有老师真实上课时，对 RainClass Pro **0.3.0** 的全套实时课堂链路进行真机高保真验证。

## 快速开始（3 步验证真机全链路）

1. **在电脑启动仿真教室**：
   ```powershell
   .\tools\mock-classroom-server\start-simulator.ps1
   ```
   （脚本会自动尝试执行 `adb reverse tcp:8787 tcp:8787`；如走局域网 Wi-Fi，手机填 `http://<电脑局域网IP>:8787/` 即可）

2. **在手机安装 Debug 版 RainClass Pro 并一键接入**：
   - 打开 App → 右上角进入「账号与设置中心」→ 找到 **「本地仿真教室测试台（仅 Debug）」** → 点击 **「连接本地仿真教室并同步」**。
   - 仿真模式使用独立隔离的沙箱账号（`simulator:999001`），**绝不会把你真实的长江雨课堂 Cookie 发送到本地或局域网**；测试完毕点「退出仿真并恢复真实账号」即可无缝切回。

3. **在电脑浏览器打开模拟老师控制台**：
   - 访问 [http://127.0.0.1:8787/teacher](http://127.0.0.1:8787/teacher)
   - 可一键演练：
     - **开课 / 翻页 / 下课**：验证 `on-lesson`、`checkin`、`Set-Auth`、`showpresentation` 跟随/自由浏览与 Room 课件自动入库。
     - **全 6 种题型推题与提交**：单选、多选、判断、2 空填空、主观题、匿名投票，底部表格实时核验手机端发来的 `/problem/answer` 与 `/problem/retry` JSON 载荷。
     - **竞态注入（勾选「注入竞态」）**：故意先推 `unlockproblem`、第一次 `presentation/fetch` 隐藏该题并人为延迟 → 完整验证 `pendingUnlocks` 重放队列不丢题。
     - **立即超时但不收题**：无需苦等 60 秒，1 秒切入超时状态 → 验证 `POST /api/v3/lesson/problem/retry` 补交链路。
     - **弱网掐断 WS**：服务端主动关闭 WebSocket (1011) → 验证 OkHttp 指数退避自动重连。
     - **锁屏保活压测**：手机切后台按电源键锁屏 10~30 分钟，在电脑点「向手机推送本题」→ 实测 `LessonMonitorService` 前台保活、高优先级锁屏横幅与自定义提示音。
