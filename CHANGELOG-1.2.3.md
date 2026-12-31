## 1.2.3 后台保活与帧尺寸上报

- `RemoteKeepService` 新增 `WifiLock`（与原有 `WakeLock` 一起），被控端切到后台、锁屏或 AI 打开其他应用时保持 Wi-Fi 与 TCP 连接；
- `RemoteKeepService.onDestroy()` 不再调用 `DedicatedServer.stop()`：系统回收服务重建时不主动断开已经建立的远控会话，只有用户在界面点「停止被控」、对端主动断开或进程/网络物理中断才结束；
- `DedicatedServer.sendFrame` 的 `FR` 帧头改为上报被控端真实屏幕宽高，供 LX 终端 4.1.4 的 AI `remote_control` 换算归一化点击/滑动坐标；
- 配套 LX 终端 4.1.4 的持久远控会话（关闭远程面板/回 AI 对话不断连）与 `RemoteSessionService`；
- `versionCode 6` / `versionName 1.2.3`；包名与签名不变，可直接覆盖 1.2.2；无新增第三方依赖；上传源码已剥离全部注释。
