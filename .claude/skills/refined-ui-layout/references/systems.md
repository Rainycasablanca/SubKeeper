# 六套系统的数值与侧重

2026-12-23 读取。以下是归纳，不是原文；要精确引用请打开出处。

## 间距尺度对照（px / pt / dp）

| 系统 | 基准 | 尺度 |
|---|---|---|
| Fluent 2 | 4 | 0 2 4 6 8 10 12 16 20 24 28 32 36 40 48 52 56（2、6、10 用来把图标校正到网格） |
| Atlassian | 8 | 0 2 4 6 8 12 16 20 24 32 40 48 64 80，另有 −2 到 −32 的负值，用于突破容器内边距 |
| Carbon | 2/4/8 的倍数 | 2 4 8 12 16 24 32 40 48 64 80 96 160 |
| Ant Design | 8 | 8 的倍数，尽量用偶数 |

Atlassian 的用途划分：0–8 紧凑部件内部，12–24 较大部件和卡片内容之间，32–80 页面级布局。

## 栅格与断点

- Fluent 2：常用 12 列；槽宽取基准单位的倍数。断点 320 / 480 / 640 / 1024 / 1366 / 1920。
- Ant Design：24 栅格，1440 画板的内容区 1168；槽宽固定，列宽伸缩。左右布局固定导航、伸缩工作区；上下布局给两侧留白设最小值。
- Carbon：横向优先用 12 列的 2x Grid，间距尺度与它配套；间距不随屏幕自动变，在断点处换一档。
- Apple：用 size class（compact / regular）判断，不按设备和方向；遵守 safe area 和 layout guide。
- Material 3：按 compact / medium / expanded 断点切换；三种标准布局为 feed、list-detail、supporting pane（主区约三分之二）；也可以把面板浮在内容之上，让人专注一件事。

## 触控目标

Fluent 2 给出的数：iOS 与 Web 44×44，Android 48×48。

## 各家最值得带走的一点

- **Apple**：把控件和内容分开。支持的平台用 Liquid Glass 承载控件，用滚动边缘效果代替实色底；内容要延伸到栏的下面。
- **Material 3**：间距有性格。紧凑显得严肃专注，疏朗显得平静开放；最重要的内容给最大的留白和最亮的表面。区分显式分组（描边、分隔线、阴影）和隐式分组（靠近与留白）。
- **Fluent 2**：周围更空的元素更受注意；挤在一起的元素会被当成一团而忽略单个。间距器是为了一致的节奏，不是盲目用同一个数。
- **Atlassian**：四步法，按相似分组、按邻近分组、建立层级、引入节奏，最后做视觉校正。
- **Carbon**：局部可以密，整页不能挤。间距交给父级 Stack，组件自身不带外边距。
- **Ant Design**：“秩序之美”。尺度是启发而不是限制，套用排列组合不等于设计得好。

## 出处

- Apple HIG, Layout: https://developer.apple.com/design/human-interface-guidelines/layout
- Material 3, Canonical layout examples: https://m3.material.io/foundations/layout/canonical-examples/overview
- Material 3, Spacing（补充阅读）: https://m3.material.io/foundations/layout/grids-spacing/spacing
- Fluent 2, Layout: https://fluent2.microsoft.design/layout
- Atlassian, Spacing: https://atlassian.design/foundations/spacing/
- Carbon, Spacing: https://carbondesignsystem.com/building-blocks/foundations/spacing/overview
- Ant Design, Layout: https://ant.design/docs/spec/layout/
