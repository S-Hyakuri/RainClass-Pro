# RainClass Pro 动画与视觉系统设计规范

> 长期规范 · 生效中 · 全局视觉与动效 · [工程规范](standards/ENGINEERING.md) · 2026-12-16 整理

> 本文档与根目录 `AGENTS.md` 中的长期规则同步生效，是 RainClass Pro 延续 Apple Scheme A（ClearBlueTheme）设计语言的统一 Motion、Shape 与卡片分组工程规范。

---

## 1. 核心理念：元素演变而非状态拼接

好的动效不是附着在功能上的装饰，而是帮助用户建立空间心智模型的功能本身：
- **同一视觉元素的自然演变**：当控件存在明确的来源与去向关系时（例如思考深度入口的紧凑胶囊 → 展开卡片内的滑块档位、历史会话删除的垃圾桶 → 待确认的红色叉号、底部导航胶囊的跟手滑移），优先通过连续坐标插值、轮廓形变或矢量线条重组表达变化，而非简单交叉淡入淡出。
- **单一事实源驱动位置**：任何既支持点击又支持手势拖动的控件，必须将拖动偏移、动画进度与选中态统一收敛到同一个 `Animatable` 状态源中，彻底杜绝松手瞬移与状态回写竞争。

---

## 2. 统一动画参数体系（`RainMotion`）

全部公共动画参数集中定义在 [`core/designsystem/src/main/kotlin/com/rainclass/pro/core/designsystem/motion/RainMotion.kt`](../core/designsystem/src/main/kotlin/com/rainclass/pro/core/designsystem/motion/RainMotion.kt)，新增界面与交互应直接复用，不得在页面中散落硬编码不协调的时长与曲线。

### 2.1 时长梯度

| 常量 | 数值 | 适用场景 |
|---|---:|---|
| `TapResponseMs` | `95 ms` | 按下即时响应（缩放/透明度反馈） |
| `QuickFadeMs` | `150 ms` | 微状态切换、触发器显示/隐藏淡入淡出 |
| `PopupContentFadeMs` | `170 ms` | 展开浮层内标题、档位文字及辅助说明渐显 |
| `ChevronRotateMs` | `210 ms` | 箭头（`˅` / `˄`）旋转与方向切换 |
| `PopupCardCollapseMs` | `220 ms` | 浮层与弹出卡片收起（干脆收束） |
| `DeleteItemExitMs` | `240 ms` | 删除确认后列表条目淡出与收缩补位 |
| `MorphCollapseMs` | `250 ms` | 思考深度滑块回缩为紧凑胶囊 |
| `IconMorphMs` | `260 ms` | 矢量图标形变（垃圾桶 ↔ 红色叉号） |
| `PopupCardExpandMs` | `280 ms` | 卡片背景展开、加号菜单展开 |
| `MorphExpandMs` | `320 ms` | 思考深度胶囊位置、尺寸、圆角与间距连续形变 |

### 2.2 缓动曲线与弹簧参数

| 常量 / 函数 | 定义 | 适用场景 |
|---|---|---|
| `EmphasizedDecelerate` | `CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)` | 入场、页面滑入、内容显现 |
| `EmphasizedAccelerate` | `CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)` | 退场、浮层收起 |
| `FlClashEaseOut` | `CubicBezierEasing(0.18f, 0.96f, 0.32f, 1.0f)` | 箭头旋转、滑块回缩、敏捷过渡 |
| `AppleStandard` | `CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)` | 对称状态切换与标准色值过渡 |
| `MorphEaseOut` | `CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)` | 连续形变、胶囊放大、卡片平滑扩展、图标形变 |
| `dragSnapSpring(reducedMotion)` | `spring(dampingRatio = 0.88f, stiffness = 460f)`（关闭动画时为 `tween(1)`） | 思考深度滑块与底部导航栏松手吸附、点击滑移 |
| `morphExpandSpec(reducedMotion)` | `tween(320, MorphEaseOut)` | 紧凑胶囊 → 展开滑块空间形变 |
| `morphCollapseSpec(reducedMotion)` | `tween(250, FlClashEaseOut)` | 展开滑块 → 紧凑胶囊逆向形变 |
| `popupExpandSpec(reducedMotion)` | `tween(280, MorphEaseOut)` | 思考深度卡片 / 加号菜单展开 |
| `popupCollapseSpec(reducedMotion)` | `tween(220, EmphasizedAccelerate)` | 思考深度卡片 / 加号菜单收起 |
| `iconMorphSpec(reducedMotion)` | `tween(260, MorphEaseOut)` | 垃圾桶 ↔ 红色叉号线条形变 |
| `chevronRotateSpec(reducedMotion)` | `tween(210, FlClashEaseOut)` | 思考深度箭头与折叠箭头旋转 |

---

## 3. 共享拖动与中点吸附规范（`RainDragSnapController`）

源码位于 [`RainDragSnapController.kt`](../core/designsystem/src/main/kotlin/com/rainclass/pro/core/designsystem/motion/RainDragSnapController.kt)，统一驱动 **思考深度滑块** 与 **底部导航栏选中胶囊**。

### 3.1 交互状态机
1. **单一视觉位置**：UI 绘制只读取 `controller.position`（单一 `Animatable<Float>`），绝不拆分“拖动临时值 + 外部状态动画值”。
2. **跟手与可中断**：手指按下立即取消在途吸附动画，从当前屏幕视觉位置接管；拖动中同步调用 `dragToNow(...)` 1:1 跟手。
3. **严格中点判定**（`resolveMidpointSnapIndex`）：
   - 设松手位置位于相邻档位 `floor`（0%）与 `floor + 1`（100%）之间，小数部分 `frac = pos - floor`：
   - `frac < 0.5f`（如 20%、45%）→ 平滑吸附至前一个档位 `floor`；
   - `frac > 0.5f`（如 55%、80%）→ 平滑吸附至后一个档位 `floor + 1`；
   - `|frac - 0.5f| <= 1e-4f`（恰在中点 50%）→ 依据最后一次非零拖动方向 `lastDragDirection` 决定（向右进位，向左回退）。
4. **状态回写防竞争**：松手后先记录 `pendingTargetIndex = target` 并立即从当前视觉位置启动吸附动画，同时回调业务层更新选中态；在外部状态尚未跟上期间 `syncExternalSelection` 忽略旧值，彻底消除回跳与二次动画。
5. **手势取消恢复**：若系统取消手势（如边缘手势接管），通过 `cancelDrag()` 从当前视觉位置平滑滑回拖动起始档位。

---

## 4. 思考深度形变过渡规范（`ThinkingDepthMorphOverlay`）

源码位于 [`CodexReasoningEffortSlider.kt`](../app/src/main/kotlin/com/rainclass/pro/ui/components/CodexReasoningEffortSlider.kt) 与 [`AiCompanionScreen.kt`](../app/src/main/kotlin/com/rainclass/pro/ui/screens/AiCompanionScreen.kt)。

### 4.1 统一进度交叠编排（`progress: 0f → 1f`）
通过真实测量获取入口紧凑胶囊（`miniCapsuleBoundsInRoot`）、展开卡片（`expandedPanelBoundsInRoot`）与滑块轨道（`expandedTrackBoundsInRoot`）在共同根坐标系下的位置与尺寸：
- **第一阶段（点击响应与启程，`progress 0.00–0.25`）**：入口原生胶囊立即隐藏（避免双份重影），统一形变层接管 `N` 个连续曲率胶囊开始向上抬升、放大并拉开间距，当前选中胶囊与激活态始终保持明确辨识；入口小箭头同步在 `210 ms` 内旋转 180°。
- **第二阶段（形态转换与背景扩展，`progress 0.08–0.85`）**：展开卡片背景以连续曲率轮廓从关联锚点自然扩展，`continuousSoftShadow` 随尺寸与进度同步形成（无 HWUI 灰底/矩形阴影）；胶囊宽度、高度、间距、圆角连续过渡到展开滑块对应各档位槽位，并在末尾平滑汇合为完整可拖动滑块。
- **第三阶段（内容呈现，`progress 0.35–1.00`）**：标题「思考深度」、当前档位标签与各档位文字伴随轻微上移与渐显（`170 ms`）自然出现；展开完成瞬间（`progress >= 0.995f`）无缝切回可交互滑块，支持立刻拖动或点选。
- **收起与中断**：点击触发器、点选档位、点击外部遮罩或切换至加号菜单时，直接从当前 `thinkingMorphProgress.value` 反向动画至 `0f`，绝不产生残留图层或菜单重叠。

### 4.2 动态模型能力与箭头紧跟布局
- 输入框、顶部模型菜单、配置、保存与请求均使用 `AiReasoningCapabilities.forChat`。接口明确否定时隐藏，固定档只读。接口信息缺失时先识别模型族，仍未知时提供标明兼容模式的手动入口，默认 Auto 不发参数。
- 仅按实际可用的 Low、Medium、High、xHigh、Max 逐档绘制强度条。缺档不补位，重复项不重复计数。Off 熄灭全部强度条，只在展开轨道占一档。Auto 另用圆环胶囊，独立于强度条。展开形变按档位身份映射位置。
- 当前模型内按最长档名预留宽度，切档时不移动箭头。模型切换时允许胶囊组随实际数量平滑改变宽度。
- 顶部模型菜单从实测标题栏下缘向下展开。标题箭头同步旋转，返回、再次点击和选中模型均收起。供应商拖动期间临时折叠所有模型，松手或取消恢复手动折叠状态。

---

## 5. 按钮按压反馈体系（`RainPressStyle`）

禁止在应用内无差别套用 Material 灰色圆角矩形按压框。`Modifier.elasticClickable(pressStyle = ...)` 依据控件类型提供 5 种语义反馈：

| `RainPressStyle` | 视觉表现 | 适用控件 |
|---|---|---|
| `SCALE_ALPHA` | 轻微缩放（`0.95–0.98`）+ 轻柔透明度变化（`0.78–0.86`），无灰色矩形 | 独立图标按钮、AI `+` 按钮、纯文字操作、缩略图、全屏辅助按钮 |
| `NONE` | 无额外按压遮罩，直接交由专属展开/形变动画表达响应 | 思考深度入口（自身具有胶囊形变展开动画）、导航胶囊 |
| `SUBTLE_TINT` | 极克制的中性背景高亮（浅色 `alpha 0.055f` / 深色 `alpha 0.085f`），严格按行轮廓裁切 | 分组卡片列表项、设置选项行、历史会话行、加号菜单项 |
| `CONTOUR_RIPPLE` | 与控件自身 `ContinuousRoundedCornerShape` 完全一致的柔和按压反馈 + 弹性缩放 | 主要操作按钮（`RainPrimaryButton` / `RainTonalButton` / `RainOutlinedButton`） |
| `DESTRUCTIVE` | 危险态缩放 + 柔和危险色高亮，配合图标颜色/形变反馈 | 历史会话删除按钮、危险确认操作 |

所有控件均须保留至少 `44–48.dp` 触控热区、明确的无障碍语义（`Role` / `contentDescription`）与键盘焦点可达性。

---

## 6. 历史会话删除按钮与二次确认形变（`HistorySessionDeleteButton`）

源码位于 [`HistorySessionDeleteButton.kt`](../app/src/main/kotlin/com/rainclass/pro/ui/components/HistorySessionDeleteButton.kt)：
1. **默认态**：简洁圆角线性垃圾桶图标（`1.75.dp` 描边、`StrokeCap.Round`、`StrokeJoin.Round`、视觉尺寸 `20.dp`、触控区 `44.dp`），采用次级柔和中性色，无笨重实心填充。
2. **首次点击（待确认态，不删除）**：通过 `Canvas` 矢量路径级 `morphProgress: 0f → 1f`（`280 ms`），桶盖淡出上收、桶身轮廓向中心收缩、两条内部竖纹旋转伸展为对称的红色 `×`，颜色平滑过渡至危险红，并伴随轻柔脉冲缩放与淡红光环；TalkBack 明确朗读「再次点击确认删除」。
3. **二次点击（确认删除）**：执行删除；条目通过 `LazyColumn` `animateItem()` 自然淡出并收缩，后续条目平滑上移补位；若数据库删除失败则恢复状态并弹出错误提示。
4. **取消待确认**：点击列表外任意区域、点击另一条会话的删除按钮（全局任意时刻最多 1 条待确认）、离开历史会话面板、或超过 `4.0 s` 未操作时，红色 `×` 沿逆向动画平滑恢复为垃圾桶。

---

## 7. 全局连续曲率圆角与柔影规范

### 7.1 `ContinuousRoundedCornerShape`
源码位于 [`ContinuousRoundedCornerShape.kt`](../core/designsystem/src/main/kotlin/com/rainclass/pro/core/designsystem/shape/ContinuousRoundedCornerShape.kt)：
- 采用 Apple G2 连续曲率三段三次贝塞尔角算法（默认平滑度 `smoothing = 0.6f`，平滑延伸系数 `p = min((1 + smoothing) * r, halfSide)`），实现直线边与转角之间的平滑曲率渐变，避免普通圆弧交界处的曲率折点。
- 实现为 `CornerBasedShape`，支持统一半径、四角独立半径、零半径与动态形变；内部复用 `buildContinuousRoundedRectPath` 并按尺寸+半径+平滑度缓存 `Outline`，确保动画帧中零额外 GC 抖动。
- `RainClassTheme` 的 `Shapes`（`extraSmall` 至 `extraLarge`）及全部公共组件默认采用 `ContinuousRoundedCornerShape`。
- **例外边界**：标准正圆（`CircleShape`，如头像、状态圆点、滑块圆钮）及全半圆端部胶囊（`999.dp` / `tokens.pillRadius`，如状态标签徽章、极细进度条）保持原生圆形/胶囊形态。

### 7.2 弹出层与浮层阴影（`continuousSoftShadow`）
- 浮层与弹出卡片在透明度/缩放动画过程中，**禁止**将 Material `Surface(shadowElevation > 0.dp)` 与 `graphicsLayer(alpha < 1f)` 叠加使用（Android HWUI 会把半透明投影错误绘制到卡片内部，产生灰块/矩形边与起止帧闪跳）。
- 弹出菜单与浮层统一设置 `shadowElevation = 0.dp`，改用 `Modifier.continuousSoftShadow(shape, elevation, ambientAlpha, spotAlpha, yOffset)`（基于 `clipOutPath` 排除卡片内部 + 双层高斯 `BlurMaskFilter` 贴合连续曲率轮廓），阴影随动画进度平滑淡入淡出、无灰底、无重影。

---

## 8. 全局分组卡片与分隔线规范

- 二级页面（设置总览与全部设置子页、课程详情、课件目录、AI 模型管理与多选弹窗、历史会话侧栏与弹窗、账号中心）统一以主页分组卡片为视觉基准：
  - 同组内多个条目共享一个 `ContinuousRoundedCornerShape(tokens.cardRadius)` 外轮廓容器；
  - 条目之间使用横向贯穿至左右边缘的细实线 `HorizontalDivider(thickness = tokens.border.dividerThickness, color = dividerColor)`，严禁添加左缩进或把每行拆成带独立圆角与间距的小卡片；
  - 不同功能分组之间保留纵向留白（`tokens.spacing.sectionGap`）；
  - 深色与浅色模式统一走 `LocalRainTokens.current` 的 `cardSurface`、`subtleSurface`、`dividerColor`、`cardColor`。

---

## 9. 验收与无障碍检查清单

每次涉及 UI 变更或动效调整时，交付前应逐项自检：
1. **逐帧检查**：拖动滑块/导航栏松手前后、浮层展开/收起首尾帧、形变过渡中段帧，确认无瞬移、无重影、无异常灰影/矩形阴影。
2. **中断与压测**：动画中途反向点击、快速在多个浮层或页面之间来回切换，确认无图层残留、无状态错乱、无卡死。
3. **关闭系统动画**：`adb shell settings put global animator_duration_scale 0` 下验证所有页面切换、滑块、浮层展开收起、二次删除确认均功能完备（验证后务必恢复为 `1`）。
4. **Release 流畅度**：在 Release 包上检查渲染帧耗（`dumpsys gfxinfo`），关注掉帧与过度重组。
