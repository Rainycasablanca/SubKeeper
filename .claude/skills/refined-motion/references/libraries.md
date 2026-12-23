# 六个动效资源的特长与取舍

2026-12-23 读取。组件数量和价格会变，用之前看官网。这里只归纳定位和选用建议，不含它们的代码。

| 资源 | 定位 | 最值得用的 | 许可证要点 |
|---|---|---|---|
| **React Bits** | 最全的视觉特效：文字、背景、画廊、微交互，另有在线背景和纹理工具 | 安静的背景类（silk、grainient、threads、topography），渐进模糊边缘，计数器，微交互类的小控件 | MIT 加 Commons Clause：可用于产品（含商用），不得单独出售、打包或移植后再分发组件 |
| **Aceternity UI** | 落地页首屏与营销区块 | 卡片聚焦、可展开卡片、苹果式卡片轮播、对比滑块、追踪光束 | 免费组件可用于项目；部分区块和模板收费，用前看其 licence 页 |
| **Motion Primitives** | 少而精的动效原语，气质最克制 | 变形弹窗与弹层、滑动数字、渐进模糊、过渡面板、滑动背景高亮、进入视口 | 以仓库说明为准 |
| **Cult UI** | shadcn 的扩展，偏质感与精致细节 | 动态岛、家庭式抽屉、变形表面、可展开工具条、质感按钮与卡片、边缘模糊、设备外框 | MIT |
| **Animate UI** | 给 Radix、Base UI、React Aria 的基础控件加上统一动效，无障碍做得最完整 | 开关、标签页、手风琴、菜单、对话框等日常控件；它的参数体系值得照着学 | MIT 加 Commons Clause，限制同 React Bits |
| **Libraries.dev** | 面向 AI 界面的九个效果包，另有端侧模型 | 边框光、思考标记、图片生成占位；边框光和思考标记另有 SwiftUI 与 React Native 版本 | 九个效果库 MIT；端侧模型商用需付费 |

## 按需求找

| 需求 | 先看 |
|---|---|
| 日常控件要统一、耐用 | Animate UI |
| 一个精致的变形或过渡 | Motion Primitives，其次 Cult UI |
| 首屏需要气氛 | React Bits 的背景类，其次 Aceternity |
| 产品截图、设备外框 | Cult UI |
| AI 的等待与生成状态 | Libraries.dev |
| 数字、金额变化 | Motion Primitives 或 Animate UI 的滑动数字 |

## 不是网页怎么办

这些库几乎都只支持 React。原生应用里不要硬搬，用系统自带的手段实现同样的道理：

| 网页效果 | SwiftUI | Compose |
|---|---|---|
| 滑动高亮（共享元素） | `matchedGeometryEffect` | `Animatable` 驱动偏移，或 `sharedElement` |
| 滑动数字 | `.contentTransition(.numericText())` | `AnimatedContent` 逐位切换 |
| 变形弹窗 | `navigationTransition(.zoom)`、`matchedTransitionSource` | `SharedTransitionLayout` |
| 渐进模糊边缘 | 滚动边缘效果 | `RenderEffect` 加渐变遮罩 |
| 按压反馈 | `ButtonStyle` 里读 `isPressed` | `InteractionSource` 加 `graphicsLayer` |
| 进入视口 | `scrollTransition` | 根据 `LazyListState` 计算 |

## 出处

- https://reactbits.dev/ （许可证：GitHub DavidHDev/react-bits）
- https://ui.aceternity.com/
- https://motion-primitives.com/
- https://www.cult-ui.com/ （其仓库里的动画性能准则也作了参考）
- https://animate-ui.com/ （动效规则、参数、感觉词对照，GitHub imskyleen/animate-ui）
- https://libraries.dev/ （按等待时长选效果的规则）
