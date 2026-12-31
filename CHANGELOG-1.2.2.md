## 1.2.2 修复：握手 OK 与画面帧顺序竞态

- 修复 `DedicatedServer` 在连接确认通过后的写入顺序：改为在 `outLock` 内先写入并刷新 `OK|1|...` 握手回复，之后才置 `connected = true` 并启动画面/指令发送。此前先置 `connected` 再写 `OK`，帧循环可能抢先发出 `A2|0|...` 画面帧，主控端把帧误当握手回复，报“协议不匹配”并断开，被控端随即刷新一次性配对码。
- 配套 LX 终端 4.1.3：主控端闪退根因是主控端 `RemoteLink.sendRaw` 在 UI 线程写 socket 触发 `NetworkOnMainThreadException`（已在 LX 终端 4.1.3 改为后台发送队列修复）；本端同步消除被控端握手帧序竞态。
- `versionCode 5` / `versionName 1.2.2`；包名与签名不变，可直接覆盖安装 1.2.1；完整保留 1.2.1 的配对认证、确认弹窗、实测滑迹预设、`CMD|GEST` 与触摸驻留笔画；无新增第三方依赖；上传源码已剥离全部注释。
