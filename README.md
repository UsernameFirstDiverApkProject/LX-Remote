# LX远程 专用端（LX Remote Dedicated Client）

LX 终端（[LX-Terminal](https://github.com/UsernameFirstDiverApkProject/LX-Terminal)）的配套远程**被控端**独立 App，包名 `com.qianshui.lxremote`，versionCode 1 / versionName 1.0.0，minSdk 24 / targetSdk 31。**桌面无图标、体积约 0.65MB、零第三方依赖**，安装后不会出现在桌面和应用列表的启动入口里，必须从「设置 → 无障碍 → 已下载的应用 → LX远程 专用端」开启。

## 它做什么
开启无障碍服务后，LX远程 会在局域网中通过 UDP 8555 应答发现广播（类型字段 `LXREMOTE` → LX 终端远程面板显示橙色「专用端」标签），并在 TCP 8554 等待连接。默认配对码 **2468**（保存在 `lxremote` 偏好的 `pin` 中，广播时自动发给控制端）。连接后可向 LX 终端远程面板提供：
- **实时画面**：Android 11+ 用无障碍 `takeScreenshot` 截屏（约 900ms 一帧，缩到 480 宽 JPEG 38），用于远程查看手机屏幕；
- **触摸**：接收归一化手势点列，用 `dispatchGesture` 执行点按 / 滑动；
- **导航**：`BACK` / `HOME` / `RECENTS`；
- **指令回执**：通过 `sh -c` 执行普通应用权限下的 shell 指令并回传退出码与输出（**不能提权、不能替代终端**）；
- **设备信息**：返回型号、分辨率等。

> 注意：Android 10 及以下没有无障碍截屏 API，此时仅手势、导航与指令回执可用，没有实时画面；被控设备需保持解锁亮屏。

## 使用步骤
1. 安装 `LX-Remote-1.0.0.apk`（不会出现桌面图标）。
2. 打开 **设置 → 无障碍 → 已下载的应用 → LX远程 专用端**，开启服务；也可从 LX 终端远程面板扫描到「专用端」后按提示前往开启。若要打开配置页，可发 `com.qianshui.lxremote.OPEN` 的显式 Intent 或从无障碍详情页的应用信息进入。
3. 在 LX 终端 3.6.0+ 的「远程 → 连接设备 → 扫描局域网」或「手动连接」（填被控手机 IP 与配对码 2468）。
4. 连接后在 LX 终端内查看实时画面、点按 / 拖动操控、执行指令与查看回执。

## 网络协议（与 LX 终端远程面板配套）
- UDP 8555：收到 `DISCOVER|v1` → 应答 `DEVICE|名称|型号|端口|状态|配对码|LXREMOTE`
- TCP 8554：`HELLO|控制端名|型号|版本|配对码` → `OK|1|...`；错误 `ERR|PIN` / `ERR|BUSY`
- 画面帧：`FR|w|h|rot|len|ts` + JPEG 字节；握手成功后客户端发 `CMD|SNAP|`
- 指令：`CMD|SH|<base64 指令>` → `SHOUT|<退出码>|<base64 输出>`
- 触摸：`CMD|TOUCH|<时长ms>:<点数>:<x,y;x,y;...>`（0~1 归一化坐标）
- 导航：`CMD|NAV|BACK|HOME|RECENTS`
- 其他：`CMD|INFO|`、`CMD|STOP|`、`PING` → `PONG`

## 工程结构
- `app/src/main/java/com/qianshui/lxremote/LxRemoteService.java`：无障碍服务（截屏 / 手势 / 导航），连接后启动服务端
- `app/src/main/java/com/qianshui/lxremote/DedicatedServer.java`：UDP 发现 + TCP 服务端（单例）
- `app/src/main/java/com/qianshui/lxremote/SetupActivity.java`：说明与开启无障碍入口页（无 LAUNCHER，桌面无图标）
- `app/src/main/res/xml/lxremote_service.xml`：无障碍能力声明（`canTakeScreenshot`、`canPerformGestures`，不读取窗口内容）

## 构建
需要 JDK 17、Android SDK（compileSdk 34、build-tools 34.0.0）：
```bash
./gradlew assembleRelease
zipalign -f -p 4 app/build/outputs/apk/release/app-release-unsigned.apk app-aligned.apk
apksigner sign --ks <你的签名>.jks --ks-key-alias lx --out LX-Remote-1.0.0.apk app-aligned.apk
```
官方发布包使用 LX 自有签名证书（SHA-256 `461728a80af58561435fd1e96ce69cf1c318d1245a306f563f85b4410f410474`，DN `CN=LX Terminal, OU=LX Terminal, O=LX, C=CN`），同一证书签名的后续版本可覆盖升级。

## 许可
GPL-3.0，见 LICENSE 与 THIRD_PARTY_NOTICES.md。
