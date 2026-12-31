## 1.2.1 新增与改进

### 实测滑迹手势预设
- 新增 `GestureEngine`，内置 4 组真实触摸报告档案：短视频上滑（183ms / 驻留 49ms）、后台划掉应用卡片（149ms / 驻留 49ms）、桌面翻页（149ms / 驻留 49ms）、通讯录慢滑（599ms / 驻留 82ms）；支持反向镜像与 11 点归一化轨迹映射。

### 远程手势与触摸
- `DedicatedServer` 新增 `CMD|GEST|<preset>`，支持 `short_video_up/down`、`recents`/`kill_app`、`desktop_left/right`、`scroll_up/down`；只接受内置预设名，拒绝任意输入。
- `CMD|TOUCH` 轻扫自动按位移阈值套用实测 149/183ms 时长；支持可选第 4 段 `holdMs`（`时长:点数:点列[:holdMs]`，兼容旧 3 段格式），无 Root 模式按驻留时长执行两段笔画。
- 不新增任何界面按钮：手势档案仅作为协议与 AI / 自动化按需调用的能力。
- Root 模式：`input swipe` 起终点 + 实测时长；无 Root 模式：`LxRemoteService.dispatchTouch(dur, points, holdMs)` 在 Android 8+ 用「按压驻留 + 连续滑动」两段无障碍笔画还原起步驻留，失败或低版本回退单段。
- 完整保留一次性配对码、连接确认、黑名单、挑战-应答/会话 HMAC、失败限流与指令留痕等安全机制。

### 版本同步
- `versionCode 4` / `versionName 1.2.1`；无新增第三方依赖；上传源码已剥离全部注释。
