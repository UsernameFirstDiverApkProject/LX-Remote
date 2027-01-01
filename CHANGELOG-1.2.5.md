# LX远程 1.2.5 更新日志

- 包名：`com.qianshui.lxremote`
- 版本：`versionCode 8` / `versionName 1.2.5`
- 签名：沿用 LX 自有证书（SHA-256 `461728a80af58561435fd1e96ce69cf1c318d1245a306f563f85b4410f410474`，可覆盖 1.2.3 及更早版本）
- 配套：LX 终端 4.1.6（协议格式不变；建议两端一起升级）

## 修复“连接正常但看不到画面 / AI 远程截图总失败”
- **根因**：无 Root 模式使用 `AccessibilityService.takeScreenshot(..., getMainExecutor(), ...)`，`onShot(Bitmap)` 在主线程回调；旧代码在回调里直接调用 `sendFrame()` 写 socket，触发 Android `NetworkOnMainThreadException`，又被 `catch (Throwable ignored)` 吞掉。结果被控端一帧都没有真正发出去，主控端空白、AI `remote_control screenshot` 等待超时。
- **修复**：无障碍截图改到独立后台线程 `lxr-shot` 执行回调；`onShot` 只把 Bitmap 交给后台 `frameLoop`，由 `frameLoop` 完成缩放、JPEG 压缩和 socket 发送；截图失败原因（如错误码 2/3/4、Android 11 以下不支持）通过 `LG` 消息回报主控端日志，且错误回报也不在主线程写网络。
- **全版本可用的画面来源**：主界面点击「开启被控」时请求系统录屏授权（MediaProjection），允许后使用新增的 `ScreenCapture`（VirtualDisplay + ImageReader）采集画面；Android 11 以下无 Root 也能出画面。拒绝授权或录屏创建失败时自动回退到无障碍截图（Android 11+）或 Root `screencap`，界面「本机地址」会显示当前画质来源。
- **Android 14+ 前台服务类型兼容**：清单声明 `mediaProjection|dataSync` 与 `FOREGROUND_SERVICE_MEDIA_PROJECTION` / `FOREGROUND_SERVICE_DATA_SYNC`；录屏授权启动时使用 `mediaProjection` 类型，重启/未授权回退时用 `dataSync`，并逐级降级避免启动失败。
- **保活不变**：仍为前台服务 + WakeLock + WifiLock，后台/锁屏不断开；重启后如无录屏授权会自动回退到无障碍/Root 模式，要恢复高帧率请重新点一次开启被控并允许录屏。

## 提升画面帧率与清晰度
- 新增 `ScreenCapture`：600 宽 JPEG 55、95ms 帧间隔（约 10 帧/秒），VirtualDisplay 直接按 600 宽采集，避免每帧对全分辨率大图缩放。
- `frameLoop` 不再 900ms 睡一帧：录屏帧 25ms 轮询并只发最新一帧；无障碍截图按其系统限流 ≥340ms 一次（约 2–3 帧/秒，已是系统上限）；Root screencap 完成后立即采下一帧。
- 连接建立后重置帧序号并 `SNAP` 推首帧；`SNAP` 在录屏画面静止时会强制重发当前帧，配合 LX 终端 4.1.6 主控端缓存首帧 + 超时自动重发，不再出现一直空白。
- 画面仍为 `FR|真实宽|真实高|0|len|ts` + JPEG，上报真实屏幕宽高；触摸 / 手势 / 导航 / shell 协议保持兼容，不新增界面按钮。

## 修复 1.2.4 引入的“远程点击/滑动/预设手势全部失效”
- **根因**：1.2.4 为预设手势增加“起始按住 holdMs”时，用 `first.continueStroke(...)` 生成后续笔画后，只把续接笔画 `cur` 加进 `GestureDescription.Builder`，漏掉了首段 `first`。系统把“没有前序笔画的续接手势”直接取消（`onCancelled`），并且 `dispatchTouch` 忽略 `dispatchGesture` 返回值、异常也被吞掉，主控端/AI 收不到任何失败提示，表现就是无障碍点击、滑动、手势全部“像报废一样”，而 shell 拉起应用仍然正常。
- **修复**：`buildGesture` 按顺序把首段按住笔画、移动续接笔画、末段停顿笔画全部加入 Builder；末段停顿改为 0.1px 的微位移路径，避免零长度 Path 被拒绝；`dispatchTouch` 在连续手势被系统拒绝时自动回退为单段手势并重新派发，保证点击/滑动至少能执行。
- **回执**：新增可选 `ACK|序号|OK/NO|原因` 回执（旧主控端不带序号时完全不发送，保持兼容）。被控端无障碍服务未开启、系统拒绝手势、未知预设、参数错误等都会把具体原因回给主控端与 AI，不再默默丢弃。
- 同步修复 LX 终端 4.1.6 被控端（本机无障碍本地手势与远程触控）的零长度末段路径与单段回退，并为 AI `remote_control` 的 tap/swipe/nav/gesture 增加执行回执提示。

## 兼容
- `versionCode 8` / `versionName 1.2.5`；完整保留 1.2.4 的 12 组手势档案与末段停顿、1.2.3 的后台保活与真实尺寸、1.2.2 的握手顺序修复、1.2.1 的配对认证与触摸驻留笔画。
- 未做真机运行验证（本环境仅能编译与静态校验）。
