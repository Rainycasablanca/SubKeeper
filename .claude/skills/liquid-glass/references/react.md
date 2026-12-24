# React 项目：直接装 Liquid Glass UI

22 个组件，WebGL2 绘制，MIT。不是 npm 包：命令把源码拷进你的项目。版本 4.0.3，2026-12-24 查看；命令和用法出自官方文档，这里没有实际安装验证过。

需要 React 19、Tailwind CSS v4、`@/` 指向源码目录。Vue、Svelte、Solid、Angular 还没有。

```bash
npx shadcn@4.24.1 add https://liquidglass.onemorethink.dev/r/tab-bar.json
```

把最后一段换成组件名：`button` `action-button` `tabs` `tab-bar` `badge` `slide-to-confirm` `card` `slider` `switch` `checkbox` `select` `button-group` `dropdown-menu` `popover` `menu` `search` `input` `dialog` `accordion` `toast` `date-reel` `sweep`，全要就用 `liquid-glass`。装完在 `components/liquid-glass/`。这条命令会往项目里加代码和依赖，先告诉用户再运行。

## 从哪里引入

- `@/components/liquid-glass`：GlassButton、GlassActionButton、GlassButtonGroup、GlassTabs、GlassBadge、GlassCard、GlassSlideToConfirm
- `@/components/liquid-glass/glass-tab-bar`，以及同样写法的 `glass-select` `glass-dropdown-menu` `glass-popover` `glass-menu` `glass-search` `glass-input` `glass-dialog` `glass-accordion` `glass-toast` `glass-date-reel` `glass-sweep`
- `@/components/liquid-glass/controls/RangeSlider`、`Switch`、`Checkbox`

```tsx
<GlassTabBar aria-label="主要板块" value={tab} onValueChange={setTab} className="fixed bottom-6 left-1/2 -translate-x-1/2"
  items={[{ value: 'home', label: '首页', icon: <HomeIcon /> }, { value: 'saved', label: '收藏', icon: <HeartIcon /> }]}>
  <GlassTabBarPanel value="home">…</GlassTabBarPanel>
  <GlassTabBarPanel value="saved">…</GlassTabBarPanel>
</GlassTabBar>

<GlassActionButton material="tinted" className="bg-neutral-900 text-white" pendingLabel="正在发布" successLabel="已发布" errorLabel="没发出去，再按一次" onAction={publish}>
  发布
</GlassActionButton>

<GlassMenu>
  <GlassMenuTrigger aria-label="更多" className="w-12 px-0"><MoreIcon /></GlassMenuTrigger>
  <GlassMenuContent align="end">
    <GlassMenuItem onSelect={share}>分享</GlassMenuItem>
    <GlassMenuSeparator />
    <GlassMenuItem destructive onSelect={remove}>删除</GlassMenuItem>
  </GlassMenuContent>
</GlassMenu>
```

`onAction`、`onConfirm` 要把 Promise 返回出去，按钮才知道什么时候算完成。`GlassToaster` 在根部放一次，之后到处可以 `toast('已保存')`。

## 规矩

- **不要改 `components/liquid-glass/` 里的文件，也不要照着重写。** 效果靠着色器和弹簧里的精确常数。只用属性和类名定制。
- 材质用 `<GlassSurfaceProvider surface="hybrid | frosted | liquid">` 在外层统一设。给组件写了 `tint`、`blur`、`optics`，它就会变成 `liquid`。
- 高度用 `size`（`sm` 32、`md` 40、`lg` 48、`xl` 64），不要写 `h-*`、`scale-*`。选择器和搜索框固定 48，和它们同一行的按钮用 `lg`。
- 颜色写 `material="tinted"` 加 `bg-*`；圆角写 `rounded-*`，玻璃会跟着走；禁用用 `disabled`，不要用透明度。
- 路由链接用 `<GlassButton asChild><Link …/></GlassButton>`。单独的图标给 `aria-label`，宽度 `w-10 !px-0`（`md`）。
- 整页提速：`setGlassTempo('quick')`。

## 容易踩的坑

- `@ui-sdk/core` 和 `@ui-sdk/react` 还在测试版，要用命令锁定的 `0.1.0-beta.13`，不要升到最新。
- 文档有几处说滑块、开关、复选框需要 `three`。4.0.3 的源码里没有引用它，不用装。
- 玻璃看不到阴影、`::before` / `::after`、锥形渐变、旋转和 CSS 滤镜；跨域图片要有 CORS 头，否则会从玻璃里消失。
- 背后的内容自己在动（轮播、视频）才开 `live`，它会逐帧重画。
- 没有 WebGL2 时退回普通 CSS 样式，不会变成空白。
- 示例里的文案、数据、链接都是占位，换成自己的。
