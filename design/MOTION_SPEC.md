# Style B（经典灰白掌机实感）Android 动态交互与微动效规格

## 设计原则
- **全部走合成层（GPU Compositor Only）**：所有过渡仅驱动 `translationX/Y`、`scaleX/Y`、`alpha`（`ViewPropertyAnimator` / `ObjectAnimator`），零每帧 `width`/`height`/`padding` 重排、零每帧实时模糊、零滑动列表掉帧。
- **尊重系统减弱动画设置**：读取 `Settings.Global.ANIMATOR_DURATION_SCALE`；当用户开启减弱动画或缩放为 `0` 时，自动将时长收缩至 `0ms` 直接落点。

## 关键组件与页面动效表

| 交互场景 | 关联对象 ID | 触发事件 | 动画属性与数值 | 时长 / 缓动 | 取消与中断策略 |
| --- | --- | --- | --- | --- | --- |
| 筛选胶囊切换（全部 / 收藏 / 最近） | `chipFilterAll`, `chipFilterFavorites`, `chipFilterRecent` | 点击切换 | 选中胶囊 `scale 0.96 -> 1.0` 轻弹反馈，背景切换实心炭黑 `#18181B` + 白色文字 | `140ms`, `DecelerateInterpolator(1.6f)` | 连续点击立即 `animate().cancel()` 并直接跳至最新态 |
| 游戏卡片点按反馈 | `cardContainer` (`gallery_item_adapter`) | `ACTION_DOWN` / `ACTION_UP` / `CANCEL` | 按下 `scaleX/Y 0.975`；抬起或滑动取消恢复 `1.0` + 原生涟漪 `selectableItemBackground` | 按下 `90ms` / 抬起 `150ms`, `DecelerateInterpolator` | 列表滚动触发 `ACTION_CANCEL` 立即回弹，不干扰滑动帧率 |
| 底部「扫描 ROM」浮钮显隐 | `menuItem_refreshRoms` | 网格滑动 / 静止 | 滑动时沿 `translationY` 顺滑下沉 `84dp` + `alpha 0`；静止恢复 `translationY 0` + `alpha 1` | `180ms`, `FastOutSlowInInterpolator` | 滑动状态频繁切换时调用 `animate().cancel()` 防止叠动画 |
| 导航抽屉 & 游戏侧边栏 | `drawerLayout`, `drawerNavigation`, `gameSidebar` | 顶栏 `≡` / 点击游戏卡片 | 原生 `DrawerLayout` 物理阻尼滑出（随手指跟手，支持中途折返取消） | 系统原生手势曲线 | 支持返回键 / 点击遮罩即时中断并还原焦点 |
| 弹窗（预设向导 / 存档槽位 / 更新 / 关于） | `AlertDialog` (`ThemeOverlay.Haoke.Light.Dialog.Alert`) | 菜单或侧边栏触发 | 轻量缩放淡入（`scale 0.96 -> 1.0`, `alpha 0 -> 1`） | `160ms` 进 / `120ms` 出 | 旋转或 Activity 销毁时安全 dismiss，绝不持有泄露上下文 |
| 游戏内悬浮快捷栏折叠/展开 | `quickHudContainer`, `quickHudActions` | 点击 `»` / `«` | `alpha` + 轻位移展开/收起，不遮挡 4:3 N64 核心画面 | `150ms`, `DecelerateInterpolator` | 保持深色高对比半透明胶囊，不受浅色主界面影响 |
