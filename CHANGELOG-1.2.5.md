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
- 画面仍为 `FR|真实宽|真实高|0|len|ts` + JPEG，上报真实屏幕宽高；触摸 / 手势 / 导航 / shell 协议不变，不新增界面按钮。

## 兼容
- `versionCode 8` / `versionName 1.2.5`；完整保留 1.2.4 的 12 组手势档案与末段停顿、1.2.3 的后台保活与真实尺寸、1.2.2 的握手顺序修复、1.2.1 的配对认证与触摸驻留笔画。
- 未做真机运行验证（本环境仅能编译与静态校验）。
