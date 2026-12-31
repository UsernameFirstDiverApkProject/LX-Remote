## 1.2.4 同步 LX 终端 4.1.5 手势引擎

- `GestureEngine` 与 LX 终端 4.1.5 同步，新增 5 组实测滑迹：`clear_app`（后台上滑清理应用，83ms）、`swipe_left`（向左滑动，200ms）、`swipe_right`（向右滑动，116ms）、`status_bar`（右下拉打开状态栏，183ms）、`info_panel`（左下拉打开信息栏，166ms）；以及系统手势推演预设 `gesture_back` / `gesture_back_left` / `gesture_back_right`、`gesture_home`（别名 `gesture_background`）、`gesture_recents`（上滑后末段停顿约 190ms）。
- `LxRemoteService.dispatchTouch` 与手势构建新增末段停顿参数 `endHoldMs`（4.1.5 无 Root 模式用连续笔画实现起步驻留 + 连续滑动 + 末端停顿再抬指）；`DedicatedServer.handleGesture` 将 `plan.endHoldMs` 传入，Root 模式 `input swipe` 使用滑动时长 + 末段停顿作为总时长。
- `CMD|GEST|<preset>` 协议格式不变，仅接受内置预设名；原 4 组滑迹档案及旧别名（`kill_app`、`desktop_left/right`、`scroll_up/down`、`short_video_up/down` 等）全部保留，新增预设需配套 LX 终端 4.1.5。
- 不新增任何界面按钮；无 Root 模式所有新预设同样只在 AI / 远控协议按需调用。
- `versionCode 7` / `versionName 1.2.4`；包名与签名不变，可直接覆盖 1.2.3；无新增第三方依赖；上传源码已剥离全部注释。
