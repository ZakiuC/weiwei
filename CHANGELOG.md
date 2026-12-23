# Changelog

## 0.4-beta5-weiwei3 (versionCode 16)

预发布版本（Pre-release）。

- 定位增加随机抖动：每 2 秒一个 fix，在快照点周围按 `min(12m, 快照精度 × 0.5)` 半径生成均匀圆盘偏移，避免连续打卡经纬度逐位一致。
- 同一 fix 内腾讯定位 SDK、框架定位与企业微信转换层共用同一坐标，下一次 fix 重新随机。
- 上报精度在快照值的 90%–100% 之间小幅波动，不再固定为同一个数。
- 补充 JVM 测试对抖动半径与精度范围的断言。

## 0.4-beta5-weiwei2 (versionCode 15)

首个预发布版本（Prerelease）。

- 自动构建改为 **tag 触发的预发布流程**：推送 `v*` 标签后构建、测试、校验并创建 GitHub Pre-release。
- CI Actions 升级到 Node 24 版本；改用 Ubuntu 预装 Android SDK 34。
- 修复 CI 签名密钥：预发布 APK 使用与高德 Key 绑定的正式测试密钥（SHA1 `03:DB:44:EA:5F:8E:24:A4:AE:9E:75:10:0A:BE:5A:67:A9:60:01:0F`）。
- 构建、JVM 测试、APK 校验拆分为独立步骤。
- 包含 weiwei1 的全部适配：企业微信 5.0.10 定位 Hook、AMap 真实包名/签名修复、微微图标、移除捐赠与 TG 入口。

## 0.4-beta5-weiwei1 (versionCode 14)

- 目标应用从钉钉切换为企业微信 `com.tencent.wework`。
- 重写定位链路：腾讯定位 SDK、Framework Location、WiFi、基站，以及企业微信 `u14/d5u/ruz/i`。
- 增加 mock location / AppOps / Settings / 包列表检测对抗。
- 修复锤锤内置 `AMapContext` 伪造钉钉包名与签名导致自有高德 Key 鉴权失败的问题。
- App 名改为「微微」，替换图标。
- 移除顶栏「捐赠」「TG 群组」入口，删除赞赏码资源（代码保留、停用）。
