# LX远程 1.2.6 更新日志

- 包名：`com.qianshui.lxremote`
- 版本：`versionCode 9` / `versionName 1.2.6`
- 签名：沿用 LX 自有证书（SHA-256 `461728a80af58561435fd1e96ce69cf1c318d1245a306f563f85b4410f410474`，可覆盖 1.2.5 及更早版本）
- 配套：LX 终端 4.1.7（协议格式不变；建议两端一起升级）

## 修复录屏通道一直黑屏 / AI 远程截图截不到
- **根因**：`ScreenCapture` 原先把 `rowStride/pixelStride` 当作实际宽 `paddedW`，直接 `Bitmap.createBitmap(paddedW, capH)` + `copyPixelsFromBuffer(buf)`。多数机型 `ImageReader` 的 RGBA_8888 帧带行尾对齐 padding，最后一行没有 padding，`ByteBuffer` 容量小于 `paddedW * capH * 4`，`copyPixelsFromBuffer` 抛 `RuntimeException: Buffer not large enough`，被 catch 后只写入 `lastError`，录屏通道永远没有 `latest` JPEG，主控端无画面、AI 远程截图超时；旧逻辑要等 2 秒错误才回退，回退前一直空白。
- **修复**：逐行读取图像平面，按 `rowStride` 跳过行尾 padding，逐像素转 ARGB 后 `setPixels` 生成 `capW x capH` Bitmap，再压缩 JPEG（600 宽 / JPEG 55 / 95ms 一帧，约 10 帧/秒）；行跨度异常或处理失败会把具体原因写入错误日志。
- **录屏授权热切换**：被控服务被系统重建、或先以无录屏方式启动后，拿到新的系统录屏授权可热接入正在运行中的被控会话；`getMediaProjection` 放到主线程执行，兼容更多 ROM 和 Android 14+ 前台服务类型要求。
- 保留 1.2.5 的 Android 14+ 前台服务 `mediaProjection|dataSync` 类型、无障碍截图后台线程发送、失败自动回退 Root/无障碍截图、`SNAP` 强制重发静止画面与提升后的帧率逻辑。
- 手势引擎与 LX 终端 4.1.7 同步：纠正 `gesture_home`（回桌面）/ `gesture_recents`（切后台·最近任务）/ `recents`（划掉后台卡片）语义混淆，补全方向风格别名与按方向校准时长。

## 使用提示
- 升级后请在被控端 LX远程 界面点一次「关闭被控」再点「开启被控」，在系统录屏授权弹窗点「立即开始 / 允许」；如拒绝授权会回退到无障碍截图（约 2–3 帧/秒）。
- `versionCode 9` / `versionName 1.2.6`；包名与签名不变，可直接覆盖 1.2.5；无新增第三方依赖，源码已去注释，未做真机运行验证。
