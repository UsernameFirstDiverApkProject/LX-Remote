# LX远程 专用端（LX Remote）

LX 终端（[LX-Terminal](https://github.com/UsernameFirstDiverApkProject/LX-Terminal)）的配套远程**被控端**独立 App，包名 `com.qianshui.lxremote`，当前版本 1.2.10（versionCode 13），minSdk 24 / targetSdk 31，体积约 0.7MB，零第三方依赖，GPL-3.0 开源。

## 1.2.10 改进：连接稳固与断线自动续连（被控端）
- 2.5 秒双向心跳回应与 30 秒读超时，新增 28 秒链路看门狗（无读无写即关旧 socket，避免半开连接占用写锁）；新增 `HELLO3`/`OK|3` 持久续连协议，配对成功后保存 `resumeKey = HMAC-SHA256(sessionKey, "LXREMOTE3-RESUMEKEY")`（不保存会话密钥），主控端断线自动用 HMAC 挑战续连、无需重输配对码，被控端可接管半开的旧连接；手动停止时尽量发 `BYE|STOPPED` 让主控端停止重连，收到 `CMD|STOP` 清掉续连凭据；通知文案更新为掉线自动续连；兼容旧版主控端。配套 LX 终端 4.1.11 及以上（当前公开最新为 LX 终端 4.2.1）。

## 1.2.9 改进：Android 11 以下全部走旧机安全触摸链
- `isLegacyDevice()` 新增 `SDK < 30` 自动判定（Android 10 及以下直接走最好版 → 必兜底版），配合 1.2.8 的路径净化与三档降级；完整保留 1.2.7 人类滑迹 raw 执行与 1.2.6 录屏黑屏修复；配套 LX 终端 4.1.10。

## 1.2.8 修复：旧机（鸿蒙 2.0 / 安卓 9 华为、vivo iQOO 初代安卓 11）远程滑动失效
- `LxRemoteService.dispatchTouch` 重写为三档滑动链并自动兜底：新机型「功能最全版 → 最好版 → 必兜底版」，华为/荣耀与旧 vivo/iQOO 直接「最好版 → 必兜底版」；路径统一净化（降采样、剔除 <1.2px 重复点、微位移 1.2px），每档等系统 `onCompleted` 才算成功，取消/超时自动降级，单点触摸也构造合法路径。
- 完整保留 1.2.7 的等待完成回执、raw 人类滑迹原样执行与 1.2.6 的录屏黑屏修复；不新增界面按钮；配套 LX 终端 4.1.9。

## 1.2.7 修复：远程滑动被提前打断 / 人类滑迹原样执行
- `LxRemoteService.dispatchTouch` 改为等待系统 `onCompleted` 才返回成功，被取消时自动回退单段完整路径手势；`DedicatedServer.handleTouch` 识别 `CMD|TOUCH` 末尾 `:-1` raw 标记时跳过 `tuneDuration` 二次改写，严格保留 AI 模仿人类滑迹时的原始时长、曲线与末段停顿（旧版主控端不带该标记时行为不变）。
- 同步 `GestureEngine.tuneDuration` 修复：只有底边（y≥84%）起手的上滑才按“切后台/最近任务”时长校准，普通内容上滑不再被误拉长到 1449ms。
- 保留 1.2.6 的录屏像素逐行跳过 padding、录屏授权热切换与全部手势档案；不新增界面按钮；配套 LX 终端 4.1.8。

## 1.2.6 修复：录屏通道一直黑屏 / AI 远程截图截不到
- **根因**：`ScreenCapture` 直接把 `rowStride/pixelStride` 当实际宽创建 Bitmap 再 `copyPixelsFromBuffer`；多数机型 RGBA_8888 帧有行尾 padding 且最后一行没有，buffer 容量小于 `paddedW * capH * 4` 会抛 `RuntimeException: Buffer not large enough`，录屏通道永远产不出 JPEG，主控端空白、AI 远程截图超时。
- **修复**：逐行按 `rowStride` 跳过行尾 padding，转 ARGB 后 `setPixels` 生成 `capW x capH` Bitmap 压缩 JPEG（600 宽 / JPEG 55 / 95ms 一帧）；录屏授权可在被控运行中热接入，`getMediaProjection` 在主线程调用，兼容更多 ROM 与 Android 14+ 前台服务类型要求。
- 手势引擎同步 LX 终端 4.1.7 的方向映射纠正；保留 1.2.5 后台线程发帧、自动回退、`SNAP` 重发、`ACK` 回执与全部手势档案；不新增界面按钮。
- 升级后请在界面点一次「关闭被控」再点「开启被控」并允许系统录屏授权；配套 LX 终端 4.1.7。

## 1.2.5 修复：连接后没有画面 / AI 远程截图总失败 + 帧率提升
- **根因**：无 Root 模式下 `AccessibilityService.takeScreenshot(..., getMainExecutor(), ...)` 的 `onShot` 回调在主线程执行，旧代码在回调里直接调用 `sendFrame()` 写 socket，触发 `NetworkOnMainThreadException` 又被 `catch (Throwable ignored)` 吞掉，导致从未发出一帧画面，主控端空白、AI `remote_control screenshot` 总是超时。
- **修复**：截图回调改到独立后台线程 `lxr-shot`；`onShot` 只把 Bitmap 交给后台 `frameLoop` 统一缩放、压缩 JPEG 并发送，错误回报也不在主线程写网络；失败原因（错误码 / 系统不支持）通过 `LG` 回报主控端日志。
- **录屏授权主通道**：点击「开启被控」时请求系统录屏授权（MediaProjection），允许后用新增的 `ScreenCapture`（VirtualDisplay + ImageReader）采集，**Android 7+ 全版本可出画面**；拒绝或录屏创建失败自动回退无障碍截图（Android 11+，约 2–3 帧/秒）或 Root `screencap`，主界面显示当前画面来源。Android 14+ 兼容 `mediaProjection|dataSync` 前台服务类型并逐级降级。
- **帧率**：`ScreenCapture` 600 宽 JPEG 55 / 95ms 一帧（约 10 帧/秒），取代原来 900ms 一帧 + 480 宽 JPEG 38；`frameLoop` 25ms 轮询只发最新帧，连接时 `SNAP` 推首帧，画面静止时 `SNAP` 强制重发当前帧；Root screencap 完成即采下一帧。
- 协议保持兼容（`FR|真实宽|真实高|0|len|ts` + JPEG，触摸/手势/导航可选带序号并新增 `ACK` 回执），不新增界面按钮；配套 LX 终端 4.1.6。版本 `versionCode 8` / `versionName 1.2.5`，签名不变，可覆盖 1.2.4。
- **紧急修复远程点击/滑动/预设手势失效**：1.2.4 加入起始按压 holdMs 后，`buildGesture` 只把 `continueStroke()` 续接笔画加入 Builder、漏掉首段按住 Stroke，系统会取消“没有前序笔画的续接手势”；现已按顺序加入首段、移动续接段、末段停顿笔画，并把零长度末段改为 0.1px 微位移；连续手势被系统拒绝时回退单段手势。新增可选 `ACK` 回执，无障碍未开启/系统拒绝会如实回报主控端与 AI，不再静默失败。

## 1.2.4 更新
- **手势引擎同步 LX 终端 4.1.5**：新增 5 组实测滑迹 `clear_app`（后台上滑清理应用，83ms）、`swipe_left`（向左滑动，200ms）、`swipe_right`（向右滑动，116ms）、`status_bar`（右下拉打开状态栏，183ms）、`info_panel`（左下拉打开信息栏，166ms）；新增系统手势推演 `gesture_back` / `gesture_back_left` / `gesture_back_right`（侧边内滑返回）、`gesture_home`（底边上滑回桌面/切后台，兼容 `gesture_background`）、`gesture_recents`（底边上滑后末段停顿约 190ms 进最近任务）。
- **末段停顿手势执行**：`LxRemoteService.dispatchTouch(..., endHoldMs)` / `buildGesture` 支持起步驻留 + 连续滑动 + 末端静止保持再抬指；`DedicatedServer.handleGesture` 传入 `plan.endHoldMs`，Root 模式 `input swipe` 使用滑动时长 + 末段停顿总时长。
- `CMD|GEST|<preset>` 协议不变，旧档案与旧别名全部保留；新预设需搭配 LX 终端 4.1.5；不新增任何界面按钮。
- 版本：`versionCode 7` / `versionName 1.2.4`，签名不变，可直接覆盖 1.2.3。完整保留 1.2.3 后台保活、真实帧尺寸上报及 1.2.2 之前全部功能。

## 1.2.3 修复
- **后台保活加固**：`RemoteKeepService` 新增 `WifiLock`（与 `WakeLock` 并行），并在 `onDestroy()` 不再停止 `DedicatedServer` 已建立的连接；切后台、锁屏或打开其他应用不会主动断开被控会话，只有界面点「停止被控」、对端断开或物理网络中断才结束。
- **上报真实屏幕尺寸**：`FR` 画面帧头现在携带被控端真实宽高，供 LX 终端 4.1.4 的 AI `remote_control` 换算 0~1 归一化点击/滑动坐标。
- **配套 LX 终端 4.1.4**：主控端新增持久远控会话 `RemoteSession` + `RemoteSessionService`，关闭远程面板/回 AI 对话/切后台连接仍在；AI 新增 `remote_control` 工具；AI 本机与远控截图均在内存直接发给模型，不保存本地。
- 版本：`versionCode 6` / `versionName 1.2.3`，签名不变，可直接覆盖 1.2.2。完整保留 1.2.2 及之前全部功能。

## 1.2.2 修复
- **修复被控端握手 `OK` 与画面帧的写入顺序竞态**：确认连接通过后原来先置 `connected = true` 再写 `OK|1|...`，画面帧循环可能抢先把 `A2|0|...` 发出去，主控端把帧当成握手回复而报“协议不匹配”断开、一次性配对码随之刷新。现在在 `outLock` 内先写完 `OK` 再置 `connected = true`。
- **配套 LX 终端 4.1.3**：主控端点击“允许”后闪退的根因在主控端 `RemoteLink.sendRaw` 于 UI 线程直接写 socket 触发 `NetworkOnMainThreadException`，已在 LX 终端 4.1.3 改为后台单线程发送队列修复；建议两端一起升级。
- 版本：`versionCode 5` / `versionName 1.2.2`，签名不变，可直接覆盖 1.2.1。完整保留 1.2.1 的配对认证、深色确认弹窗、实测滑迹手势预设、`CMD|GEST` 与触摸驻留笔画。

## 1.2 版新增（1.2.1）
- **实测滑迹手势预设**：内置与 LX 终端 4.1.1 相同的 `GestureEngine`（4 组真实触摸档案：短视频上滑 183ms、后台划掉应用卡片 149ms、桌面翻页 149ms、通讯录慢滑 599ms，含 49/49/49/82ms 起步驻留与实测轨迹曲线）；仅供协议与 AI / 自动化按需调用，不新增任何界面按钮。
- **远程预设手势 `CMD|GEST|<preset>`**：支持 `short_video_up` / `short_video_down` / `recents`（或 `kill_app`，划掉后台卡片）/ `desktop_left` / `desktop_right` / `scroll_up` / `scroll_down`；仅接受内置预设名，不接受任意脚本或坐标。
- **触摸执行优化**：`CMD|TOUCH` 轻扫时长按位移阈值自动校准为实测 149/183ms；支持可选第 4 段 `holdMs`（`时长:点数:点列[:holdMs]`，兼容旧 3 段格式）；Root 模式用 `input swipe` 起终点 + 实测时长；无 Root 模式在 Android 8+ 以「按压驻留 + 连续滑动」两段无障碍笔画还原起步驻留，低版本自动回退单段手势。
- 完整保留 1.1.x 的桌面图标、首开引导、被控开关、Root 强保活、一次性配对码、连接确认、黑名单与失败限流。
- **远程握手与确认弹窗修复（静默修复）**：`DedicatedServer.readLine` 改为按 UTF-8 整行解码，避免中文设备名在 HMAC 校验时乱码而误报配对码错误；加密帧序号与 `seq == inSeq + 1` 校验统一从 0 开始；连接确认弹窗改为自绘深色卡片 `LxConfirmDialog`（圆角描边 + 强调色按钮），不再使用系统默认 AlertDialog。已排查共享存储权限问题：LX远程 不读写共享存储，无同类存储只读缺陷。

## 1.1 版功能
- **桌面正常显示图标**：安装后出现在桌面与应用列表，打开即可进入被控端主界面，不会自动在后台异常运行。
- **首次使用引导**：主界面按顺序检查并显示状态——
  - 无障碍服务（远程点击 / 滑动 / 导航 / 画面截图，无 root 模式必需）；
  - 通知权限（常驻保活通知与连接确认）；
  - 电池优化白名单（防止后台被系统清理）；
  - 后台保活（前台服务，开启被控后自动运行）。
  每一项都带按钮，点击直接调起对应的系统设置界面；全部完成后显示「状态完整 ✓」。
- **被控开关**：状态完整后点击「开启被控」，同一 Wi-Fi / 热点下的另一台设备打开 LX 终端 → 远程 → 扫描局域网即可发现本机并连接控制；切到后台、锁屏或划掉界面也不会掉线。
- **Root 自动强保活**：检测到 root 时自动切换为 Root 模式（无需逐项手动配置），开启被控后自动使用 su 权限 + 前台服务 + WakeLock + 电池优化白名单 + `oom_score_adj=-1000` + 待机桶 active，并每 60 秒强化一次。
- **一次性配对码**：每台设备开启被控后随机生成 6 位一次性配对码，只显示在本机屏幕，不随局域网发现广播发送；控制端连接时必须手动输入，连接成功后立即失效，断开后自动刷新，也可手动点「刷新配对码」。
- **连接确认**：控制端输入正确配对码后，本机会弹窗（或通知）显示「来自 X（IP、型号）的远程连接请求，是否允许」，30 秒未操作自动拒绝；被拒绝的地址会记入黑名单（可在主界面清空）。
- **远程能力**：
  - 实时画面：1.2.5 起优先用系统录屏授权（MediaProjection，约 10 帧/秒、600 宽 JPEG 55）；拒绝录屏时无 root 在 Android 11+ 回退无障碍 `takeScreenshot`（约 2–3 帧/秒），Root 模式回退 `screencap`；
  - 触摸：归一化手势点列，点按 / 滑动（Root 模式用 `input tap/swipe`，无 root 用 `dispatchGesture`）；
  - 导航：`BACK` / `HOME` / `RECENTS`；
  - 指令回执：Root 模式 `su -c`，无 root 模式 `sh -c` 普通应用权限执行，并回传退出码与输出；每条指令都会在设备通知栏留下记录；
  - 设备信息：型号、屏幕分辨率、运行模式、无障碍状态。
- **不读取界面内容**：无障碍声明 `canRetrieveWindowContent=false`、`canGetWindowContent=false`，只使用截屏、手势与导航能力。

> 本 App 不是终端，不能当终端使用。

## 1.1.1 优化与修复
- **无 root 模式文案修复**：修复未检测到 root 时状态栏一直停留在「正在检测 root…」的问题，现在会明确显示当前使用无 root 模式及保活方式。
- **界面刷新更省电**：移除 1.2 秒定时轮询，改为监听被控服务状态变化并按需刷新；界面静止时不再持续占用主线程。
- **启动失败可见**：端口被占用或无法监听时会在主界面显示「启动失败」原因并自动停止保活服务，不再出现显示已开启却无法连接的假在线状态。
- **关闭被控更稳**：停止保活服务改为直接 `stopService`，避免 Android 8+ 后台启动服务受限导致关不掉。
- **画面采集看门狗**：截屏回调异常丢失超过 5 秒时自动解除占用并恢复采集，避免远程画面卡死后不恢复。
- **连接确认时序修复**：超时计时器提前绑定，避免极端情况下超时后仍弹出确认框。
- 缓存本机地址查询结果，减少重复枚举网卡；状态栏 / 导航栏配色与页面背景统一；缺失项提示文本去除多余空格。

## 使用步骤
1. 安装 `LX-Remote-1.2.10.apk`，打开桌面的「LX远程」。
2. 按主界面引导完成配置（有 root 会自动识别并显示 Root 模式已就绪；无 root 依次开启无障碍、通知权限、加入电池优化白名单），直到显示「状态完整 ✓」。
3. 点击「开启被控」，在弹出的系统录屏授权框点「立即开始 / 允许」（高帧率画面必需，Android 7+ 全版本可用；拒绝会回退到无障碍截图，较慢），随后屏幕显示本机地址与 6 位一次性配对码；此时可切后台或锁屏，前台服务会保持被控在线。若界面显示的画面来源不是「录屏授权」，请关闭被控再重新开启并允许录屏。
4. 在另一台设备的 LX 终端（3.6.2+ 即可连接与基础控制；AI / 协议手势预设需 4.1.1+）打开 远程 → 扫描局域网 → 选择「LX远程」设备 → 输入屏幕上的配对码；本机弹窗点击「允许」后即可开始远程查看与操控。

## 网络协议（与 LX 终端 3.6.2+ 远程面板配套）
- UDP 8555 发现：收到 `DISCOVER|v1` → 应答 `DEVICE|名称|型号|端口|状态|LXREMOTE`（不含配对码）
- TCP 8554 握手：服务端发 `CHAL|2|<nonce>` → 控制端发 `HELLO2|名称|型号|版本|客户端nonce|HMAC` → 校验通过后服务端发 `WAIT|CONFIRM` 并等待本机用户确认 → 允许后发 `OK|1|...`；失败返回 `ERR|AUTH/BUSY/DENIED/BLOCKED/PROTO`
- 认证失败限流：同一 IP 每分钟 5 次失败后锁定 10 分钟；用户拒绝的连接 IP 会加入黑名单
- 会话数据：`A1/A2|<序号>|<HMAC>|<消息>` 封装，画面帧 `FR|w|h|rot|len|ts` + JPEG 字节并带 HMAC 校验
- 指令：`CMD|SH|<base64>` → `SHOUT|<退出码>|<base64 输出>`；`CMD|SNAP|`、`CMD|TOUCH|<时长>:<点数>:<点列>[:holdMs]`、`CMD|GEST|<preset>`（实测滑迹预设）、`CMD|NAV|BACK/HOME/RECENTS`、`CMD|INFO|`、`CMD|STOP|`、`PING` → `PONG`

## 工程结构
- `SetupActivity.java`：主界面（LAUNCHER），首开引导、状态检测、被控开关、一次性配对码展示
- `RemoteKeepService.java`：前台保活服务（通知、WakeLock、Root 强保活循环）
- `DedicatedServer.java`：UDP 发现 + TCP 被控服务端（单例），含 `CMD|GEST` 手势预设与触摸时长校准
- `GestureEngine.java`：实测滑迹档案引擎（归一化轨迹、起步驻留、时长与速度特征）
- `RemoteConfirm.java` / `ConfirmReceiver.java`：连接确认弹窗 / 通知
- `ScreenCapture.java`：MediaProjection 录屏采集（VirtualDisplay + ImageReader → 600 宽 JPEG，约 10 帧/秒）
- `LxRemoteService.java`：无障碍服务（截屏回退 / 手势 / 导航）
- `app/src/main/res/xml/lxremote_service.xml`：无障碍能力声明

## 构建
需要 JDK 17、Android SDK（compileSdk 34、build-tools 34.0.0）：
```bash
./gradlew assembleRelease
zipalign -f -p 4 app/build/outputs/apk/release/app-release-unsigned.apk app-aligned.apk
apksigner sign --ks <你的签名>.jks --ks-key-alias lx --out LX-Remote-1.2.10.apk app-aligned.apk
```
官方发布包使用 LX 自有签名证书（SHA-256 `461728a80af58561435fd1e96ce69cf1c318d1245a306f563f85b4410f410474`，DN `CN=LX Terminal, OU=LX Terminal, O=LX, C=CN`），同一证书签名可覆盖升级。

## 许可
GPL-3.0，见 LICENSE 与 THIRD_PARTY_NOTICES.md。
