# 构建说明

这个工程不用 Gradle，`build.sh` 直接调 SDK 里的命令行工具，几十秒出包。

## 环境

| 需要 | 版本 | 用途 |
| --- | --- | --- |
| JDK | 17 | javac / keytool |
| Android build-tools | 34.0.0 | aapt2 / d8 / zipalign / apksigner |
| Android platform | android-34 | `android.jar` 作为 classpath |
| zip | 任意 | 把 classes.dex 塞进 APK |

## 跑起来

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_SDK_ROOT=/path/to/android-sdk
bash build.sh
```

脚本按这个顺序执行：

1. `aapt2 compile` 把 `app/res` 编成 `res.zip`
2. `aapt2 link` 出基础 APK，顺手生成 `R.java`
3. `javac -source 8 -target 8` 编译源码（`android.jar` 作 bootclasspath）
4. `d8` 把 class 转成 `classes.dex`
5. 把 dex 塞进基础 APK
6. `zipalign -p 4` 对齐 + `apksigner` 签名
7. `apksigner verify`，成功打印 `SIGN_OK`

产物：`out/apihub.apk`。

## 签名

`build.sh` 读三个环境变量，默认值只适合本地调试：

```bash
export KEYSTORE=/path/to/your.jks
export KS_PASS=yourpass
export KS_ALIAS=youralias
```

正式发布必须用自己固定保管的 keystore：换 keystore 会导致签名不一致，用户无法覆盖安装（只能先卸载，数据会丢）。keystore 已在 `.gitignore` 里，不要提交。

## 改版本号

版本号写在 `build.sh` 的 `aapt2 link` 参数里（`--version-code` / `--version-name`），不改 `AndroidManifest.xml`。发新版时记得同步改 `CHANGELOG.md`。

## 图标

`python3 make_icon.py` 用 Pillow 生成 `mipmap-*` 各尺寸 PNG；不跑也能编译（仓库里已有生成的图）。
