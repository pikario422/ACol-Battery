# 构建与资源工具

发布源码时将本目录作为项目的 `tools/` 目录使用。本地开发用的另一份工具独立维护。

## APK 构建

需要 Python 3、JDK 17、Android SDK 和 NDK。默认使用 Android 37 平台、Build Tools 37.0.0、NDK 29.0.14206865，可通过参数指定其他已安装版本。构建目标为 Android 13 及以上的 ARM64 设备。

构建脚本使用 Python 标准库及本目录的 `font_checks.py`，无需安装字体处理依赖。脚本读取清单中已有的版本号，不自动递增编号，也不改写源码中的版本信息。

| 配置 | 环境变量 | 命令参数 |
| --- | --- | --- |
| JDK 根目录 | `JAVA_HOME`，未设置时尝试 PATH 中的 javac | `--java-home` |
| SDK 根目录 | `ANDROID_SDK_ROOT` 或 `ANDROID_HOME` | `--sdk` |
| NDK 根目录 | `ANDROID_NDK_HOME` 或 `ANDROID_NDK_ROOT`，默认使用 SDK 下的 `ndk/29.0.14206865` | `--ndk` |
| SDK 平台目录名 | 默认 `android-37`，兼容已安装的 `android-37.0` | `--platform` |
| Build Tools 版本 | 默认 `37.0.0` | `--build-tools` |
| 签名密钥库 | `ACO_KEYSTORE` | `--keystore` |
| 密钥库密码文件 | `ACO_KEYSTORE_PASSWORD_FILE` | `--password-file` |
| 密钥别名 | `ACO_KEY_ALIAS`，默认 `aco` | `--key-alias` |

签名材料由构建者自行提供，密码文件为 UTF-8 文本。覆盖安装已有应用需要相同签名；签名材料不随源码分发。

设置上述环境变量后，在项目根目录运行：

```sh
python tools/build.py --check
python tools/build.py
```

`--check` 只验证配置与项目资源，不执行构建。配置及必要文件会在清理构建目录前检查。完整参数见 `python tools/build.py --help`。

脚本按运行系统选择 Windows、Linux 或 macOS 的工具文件名及 NDK 主机目录。Windows 是项目已有的实际构建环境，其他主机环境需自行验证。

APK 与 SHA-256 校验文件输出到 `dist/`，不自动安装或上传。

### K80 分支标识

后续构建使用包名 `cn.pikario422.acobattery`，当前版本 `3.0-beta3-k80.3` / `28044`。发布新版本时同时更新清单中的 `versionName`、递增 `versionCode`，并继续使用同一本地签名密钥。

Java 类仍使用原来的 `cn.astriafr.acobattery` 命名空间，因此清单组件采用完整类名，aapt2 使用 `--custom-package` 将 R 类生成到原命名空间。不要仅把清单中的完整组件名改成点号简写。

独立后台目录为 `/data/adb/acol_battery_k80`，开机入口为 `/data/adb/service.d/acol_battery_k80.sh`。此次还修改了原生启动器的目录常量，下一次打包必须重新编译应用和原生库，不能继续沿用上一版 APK 的启动器或应用 dex。数据备份格式标识保持原有值，以保留导出文件兼容性。

本机已用以下工具链完整构建并安装 K80 分支：JDK 17、SDK Platform 36、Build Tools 37、NDK r27c。工具与密钥保存在 Git 忽略目录中，复用命令如下（不会重新生成密钥）：

```sh
python tools/build.py --java-home build/k80-tools/jdk-17.0.17+10 --sdk build/k80-tools/sdk --ndk build/k80-tools/android-ndk-r27c --platform android-36 --build-tools android-37.0 --keystore signing/acol-local.p12 --password-file signing/password-local.txt
```

安装后使用 `adb shell am start -n cn.pikario422.acobattery/cn.astriafr.acobattery.MainActivity` 启动。后续更新和调试固定使用此包名；上游更新另行按需合并。

## 可选字体处理

仓库包含构建所需的字标字体资源。修改这些字体时，额外安装：

```sh
python -m pip install -r tools/requirements-fonts.txt
```

- `subset-brand-font.py`：输入 Nunito 原始字体，生成字标字体子集。
- `subset-cjk-font.py`：输入源泉圆体原始粗体，生成中文标题字体子集。

这些工具按脚本所在位置定位项目，不要求从项目上级目录执行。例如：

```sh
python tools/subset-brand-font.py /path/to/Nunito.ttf
python tools/subset-cjk-font.py /path/to/GenSenRounded-Bold.otf
```

重新生成资源时保留原字体版权及 OFL 许可文件，相关来源见项目的 `THIRD_PARTY_NOTICES.md`。
