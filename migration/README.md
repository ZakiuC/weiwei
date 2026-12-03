# 微微构建说明

本目录是二进制迁移工程：从固定版本的锤锤 APK 出发，解码后应用带断言的 smali/资源修改，编译 `src/` 下的 libxposed API 102 代码，重新打包并签名。

## 依赖

- Python 3.10+
- JDK 17（`JAVA_HOME` 可覆盖）
- Android SDK Platform 34（`ANDROID_JAR` 可覆盖，默认 `/home/zakiu/Android/Sdk/platforms/android-34/android.jar`，缺失时回退到 `tools/migration/android.jar`）
- Pillow（图标生成）

## 命令

```bash
python3 tools/prepare_build.py     # 首次：原始 APK、Apktool、libxposed 依赖
python3 migration/build.py         # 构建 output/weiwei-api102-test1.apk
python3 migration/test.py          # JVM 契约测试
python3 migration/verify_apk.py    # 二进制清单 / DEX / 资源 / 签名校验
```

高德 Key 通过 `migration/signing/amap-key.txt` 或 `AMAP_API_KEY` 提供，仅用于模块「创建快照」的高德定位鉴权。

## build.py 的修改步骤

1. 校验原始 APK 的 SHA-256。
2. Apktool 解码到 `migration/build/<timestamp>/decoded`。
3. 资源：App 名「微微」、高德 Key、图标（mdpi–xxxhdpi + 圆形）、删除赞赏码、移除顶栏捐赠/TG 入口。
4. 字节码：捐赠弹窗置空、`AMapContext` 恢复真实包名/签名、注册 libxposed 入口与 scope。
5. 编译 `src/`、D8 生成 `classes2.dex`、打包、ZIP 对齐、v1/v2/v3 签名。

所有修改均带断言；原始 APK 每次重新解码，不使用上一次的修改结果。

## 测试覆盖

- 快照解析、SSID/BSSID 去引号、TencentLocation 动态代理字段（含 `fakeReason/fakeProbability/isMockGps` 归零）。
- 应用侧类加载隔离：不依赖框架模块 API。

JVM 测试不覆盖 ART Hook、Binder、Parcel 与真实打卡提交，这些需要在设备上验证。