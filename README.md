# 微微（weiwei）· 企业微信定位调试模块

基于社区项目 **锤锤 Smartisan 0.4-beta5（libxposed API 102 迁移版）** 改造的企业微信定位调试模块。作用域为 `com.tencent.wework`，已在企业微信 5.0.10.79131 / Android 17 / LSPosed 2.2.2（API 102）上完成真机验证。

> 仅用于自有设备、自有账号的开发调试。请遵守所在企业与服务条款。

## 功能

- **定位替换**：Hook 腾讯定位 SDK 的 `TencentLocationManager`（请求、回调、`getLastKnownLocation`），以及企业微信 5.0.10 的 `u14` 监听器、`d5u` 模型转换。
- **场景还原**：`WifiManager`、`TelephonyManager`、企业微信 `ruz`/`i.I()` 返回快照中的 SSID、BSSID、网关 MAC、基站列表。
- **系统定位**：`LocationManager` 的 `getLastKnownLocation` 与 `LocationListener` 回调替换为快照坐标，避免 SDK 与遥测拿到真实 GPS。
- **检测对抗**：`Location.isFromMockProvider/isMock`、`Settings.Secure/Global.mock_location`、`AppOpsManager.OP_MOCK_LOCATION`、包列表过滤；腾讯 SDK 的 `fakeReason/fakeProbability/isMockGps` 固定为 0。
- **快照采集**：沿用锤锤的「实时环境」快照，在目标地点采集坐标、WiFi、基站，再由模块写入框架 Remote Preferences。

## 环境要求

| 项 | 版本 |
| --- | --- |
| 设备 | Android 8.0+，已安装支持 **libxposed API 102** 的框架（本机为 LSPosed 2.2.2） |
| 目标应用 | 企业微信 `com.tencent.wework` 5.0.10.79131（其他版本会跳过混淆类 Hook，SDK/Framework 层仍生效） |
| 构建 | Linux / macOS，Python 3.10+，JDK 17，Android SDK Platform 34 |
| Python | `Pillow>=10`（生成图标） |

## 快速开始

```bash
python3 -m pip install -r requirements.txt
python3 tools/prepare_build.py          # 下载并校验原始 APK、Apktool、libxposed 依赖

# 高德 Key 只用于模块自己创建快照，与包名 + 签名绑定
mkdir -p migration/signing
printf '%s' '<你的32位高德Key>' > migration/signing/amap-key.txt

make build test verify                  # 构建 + JVM 测试 + APK 静态校验
adb install -r output/weiwei-api102-test1.apk
```

构建产物：`output/weiwei-api102-test1.apk`
签名 SHA-1：`03:DB:44:EA:5F:8E:24:A4:AE:9E:75:10:0A:BE:5A:67:A9:60:01:0F`
包名：`com.fuck.android.rimet`（保持不变以兼容已有快照与 LSPosed 作用域）

### 高德 Key 绑定

- 包名：`com.fuck.android.rimet`
- 发布版 SHA1：`03:DB:44:EA:5F:8E:24:A4:AE:9E:75:10:0A:BE:5A:67:A9:60:01:0F`
- 企业微信本身不使用高德 SDK；Key 只影响模块内「创建快照」的定位鉴权。

## 设备侧使用

1. 在 LSPosed 中启用「微微」，作用域勾选 **企业微信**。
2. 打开微微，在目标打卡地点创建/选择快照。
3. 强行停止企业微信后重新打开。
4. 进入打卡页确认地址与围栏。

日志：

```bash
adb logcat -s WeWorkLoc
```

正常加载会看到 `API 102 module loaded`、`WeCom hooks ready`、`Snapshot active`、`Fake framework location`；钩子数量可用 `adb logcat -d | grep -c "Hook installed"` 检查。

## 项目结构

```text
migration/
  src/                     libxposed API 102 模块代码
    .../ModernModule.java   入口、Hook 注册
    .../LocationHooks.java  腾讯 SDK / Framework / u14 / d5u
    .../FrameworkHooks.java WiFi / 基站 / mock location
    .../WeComHooks.java     企业微信 5.0.10 混淆类
    .../SnapshotData.java   快照解析
    .../FakeLocation.java   腾讯定位对象 / framework Location 构造
  tests/                   JVM 契约测试
  build.py                 APK 解码、资源/字节码修改、编译、签名
  verify_apk.py            二进制清单、DEX、资源、签名校验
  SignApk.java             v1/v2/v3 签名
tools/
  prepare_build.py         原始 APK + Apktool + Maven 依赖
  device_test.sh           设备侧安装/日志脚本
migration/assets/          图标与构建输入
output/                    使用说明、构建结果、静态校验
```

## 构建细节

- 原始 APK：仓库根目录 `app-general-release.apk`，SHA-256 固定为 `90c6bfaa674fe39e6eebf2fb929f4ca3833882b0db51486c8701cbe6d27eb854`。
- 每次构建都从原始 APK 重新解码，不做增量修改；构建目录按时间戳隔离。
- `tools/migration/dependencies.json` 记录 libxposed API/service/interface 102.0.0、D8、apksig 的来源与哈希。
- APK 使用 v1/v2/v3 签名，签名私钥保存在 `migration/signing/`（已 gitignore）。

## 预发布流程

- 推送 `v*` 标签（或手动触发 `Pre-release` workflow 并填写标签）会执行：构建 → JVM 测试 → APK 校验 → 创建 **GitHub Pre-release**。
- Release 附件：`weiwei-<tag>.apk`、`使用说明.md`、`SHA256SUMS.txt`，正文取自 `CHANGELOG.md` 对应版本段落。
- 需要的仓库 Secrets：`AMAP_API_KEY`、`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`。
- 预发布使用与高德 Key 绑定的正式测试签名（SHA1 `03:DB:44:…:01:0F`），不会使用临时密钥。
- 版本号：本地 `make build` 默认 `0.4-beta5-weiwei3` / versionCode 16；CI 预发布从标签取 versionName，versionCode 使用 `1000 + run_number` 自动递增。

## 已验证与限制

- 已验证：编译、D8、签名、静态校验、JVM 测试；真机主进程/子进程 Hook 加载、快照同步、打卡页定位与围栏。
- 版本绑定：`u14/d5u/ruz` 为企业微信 5.0.10.79131 的混淆名，升级后自动跳过；腾讯 SDK 与 Framework Hook 不受影响。
- 服务端风控：已归一 `simulateReason/simulateProbability/cheatingType`，但最终打卡提交的判定取决于企业配置，需在允许的时间窗口实测。

## 上游与致谢

- 原始模块：[锤锤 Smartisan](https://github.com/Xposed-Modules-Repo/com.fuck.android.rimet)（作者及贡献者）
- API 102 迁移参考：[lilu0826/Smartisan-Modern](https://github.com/lilu0826/Smartisan-Modern)
- [libxposed](https://github.com/libxposed/api)、[Apktool](https://github.com/iBotPeaches/Apktool)、[JADX](https://github.com/skylot/jadx)

详细安装、日志与实测记录见 [output/使用说明.md](output/使用说明.md)。
