# REDMI K80 Pro 适配

当前源码的后续构建标识：`cn.pikario422.acobattery`，`3.0-beta3-k80.3`（`28044`），显示名 `ACol电池 K80`。后台目录、开机入口、IPC 地址、通知 authority 和前端命令路径已同步隔离。下文自签名补丁包为此前已生成的旧包名版本。

## 当前完整安装包与功能验证

2026-12-08 已通过 `tools/build.py` 从源码重新编译应用、后台及 ARM64 原生库，安装 `dist/ACol-Battery-v3.0-beta3-k80.3.apk`，并保留同名 SHA-256 文件。图标右下角加入橙色 mi 标识，继续使用原本地签名密钥。APK SHA-256：`9d0f92042444438650bde4456b9996957da88b235e43bb75b6a141a1a56f2884`。

- 签名、ZIP 对齐与原生库 16 KiB 段对齐检查通过；新包名独立安装与同签名覆盖升级通过。
- Root 初始化、独立目录及开机入口建立成功，`recorderReady=true`，后台版本号来自当前安装包，机型描述为 `REDMI K80 Pro / 1S`。
- 真机验证实时读数、电池详情、记录列表、详情/曲线/导出数据、历史查询与当日使用统计；首页及电池信息页显示正常。
- 设置采样间隔后读回正确并恢复；性能监视器启停无错误；游戏模式采集到 7 条性能样本，关闭后恢复原模式。所有临时设置恢复到测试前值。
- 后台诊断为空；六组前端回归测试通过。PD20W 在本机明确返回 `available=false`，OPLUS 参数节点显示接口缺失。
- 未验证实际拔线放电、满充尾充、PD/PPS/小米私有快充和长时间游戏负载；未在真机执行清库、恢复备份或充电参数写入。

后续开发、安装与调试固定使用 `cn.pikario422.acobattery`；上游更新单独按需合并。具体构建命令见 `tools/README.md`。

2026-12-08 已将设备上旧签名的数据目录归档为 `/data/adb/aco_battery_app.backup-20261208-signature`，并保存本地备份 `build/acol-signature-backup-20261208.tar.gz`。当前已安装的自签名应用重新初始化成功，后台返回 `recorderReady=true`，签名冲突已消除。备份保留原记录及 WAL；当前运行目录为新建的空记录库。

验证设备：REDMI K80 Pro，型号 `24122RKC7C`，设备代号 `miro`，厂商 `Xiaomi`。本次连接设备运行 Android 17 / API 37。

## 数据来源

| 项目 | 来源与处理 |
| --- | --- |
| 电芯 | 标准接口无法识别时，K80 Pro 按单电芯处理；已有有效检测结果优先 |
| 电流 | 本机 BatteryManager 与 `battery/current_now` 均为充电负、放电正；转换为应用所用的充电正口径 |
| 剩余容量 | 优先原有电量计及 BatteryManager；新增 `battery/charge_counter` 回退，µAh 转 mAh |
| 满充容量 | OPLUS 节点不可用时读取 `battery/charge_full`，µAh 转 mAh |
| 设计容量 | 原有标准路径 `battery/charge_full_design` |
| 健康度 | `/sys/class/qcom-battery/soh`，仅接收 1–100 |
| 循环次数 | 原有 `battery/cycle_count` |
| 电池型号 | OPLUS 节点不可用时读取 `battery/model_name` |
| USB 协议 | OPLUS 日志不可用时读取 `/sys/class/qcom-battery/usb_real_type` |

机型特例仅作用于 Xiaomi 的 `miro` / `24122RKC7C`，不推广到其他小米设备。电流方向不根据插电状态猜测，因此插电但实际耗电时仍能保留真实方向。

OPLUS 调压、旁路充电、充电加速等写入功能不在本次适配范围内。未把小米充电节点映射为 OPLUS 控制节点，也不把容量比例伪装成厂商健康度或补偿后原始容量。USB SDP 连接验证不代表已验证 PD、PPS 或小米私有快充。

## 验证入口

`tests/K80BatteryTest.java` 覆盖机型隔离、充放电符号、零电流、无效容量；加 `--device` 在真机运行时进一步验证单电芯、实时采样、无 Context 的剩余容量回退及电池详情。

使用 Android 16 以上类库编译 `daemon/src`、`common/src` 及测试，再用 D8 转 dex。生产代码目标 Java 8，已有采样测试需要 Java 11 API。本次使用 JDK 17 运行 ECJ 3.40 编译生产代码，以读取 Android 16 Robolectric 类库的 Java 21 格式；测试由 javac 以 Java 11 目标编译，D8 8.9.35 以 min-api 33 转换。将包含 `classes.dex` 的测试 JAR 放入设备独立临时目录后执行：

```sh
su -c 'CLASSPATH=/data/local/tmp/acol-k80-test/tests.jar app_process /system/bin cn.astriafr.acobattery.daemon.K80BatteryTest --device'
```

同一测试 JAR 也可运行 `cn.astriafr.acobattery.daemon.CoreRulesTest` 与 `cn.astriafr.acobattery.daemon.SamplingTest`。测试不替换正在运行的服务、不修改已有记录或充电控制节点。

## 2026-12-08 验证结果

- 完整后台 Java 代码编译及 D8 转换通过。
- `K80BatteryTest --device`、`CoreRulesTest`、`SamplingTest` 均在连接设备上通过。
- 前端 `battery-test.cjs`、`charts-test.cjs` 通过。
- 真机快照：单电芯、设计容量 6000 mAh、满充容量 4889 mAh、健康度 81%、循环 672 次、电池型号 `O11U_6000mah_120w`、USB SDP。
- 同次快照充电电流 +139 mA、电压 4155 mV、功率 +0.578 W，剩余容量 3260 mAh；无 Context 的 `charge_counter` 回退也读出 3260 mAh。
- 未实测拔线放电及其他快充协议，放电方向仅由规则测试覆盖。

## 自签名适配包

已生成 `dist/ACol-Battery-v3.0-beta3-K80Pro-selfsigned.apk` 并传到设备 `/sdcard/Download/`，未覆盖安装原版。

本包以设备上的同版本 `3.0-beta3` APK 为基底。核对前端资源（忽略换行差异）与运行脚本和仓库一致后，替换为本次从源码编译的后台 dex，并更新 payload 校验值；沿用原版应用 dex、资源及 ARM64 原生库。它是后台适配补丁包，不是完整 SDK/NDK 源码重建包。

- APK 签名校验通过；未压缩条目的 4 字节对齐通过；包内不包含测试类。
- 从最终 APK 提取的后台在真机 `--probe` 验证通过，`cellCount=1`、`nativeCapabilities=31`、`fallbackDiagnostics=[]`。
- 电脑与手机下载目录中的 APK SHA-256 一致：`3de18d7e3b4375ec6d9d4a4f36f6ee61206164aae1608f240e91819b5c241c87`。
- 本地证书 SHA-256：`d55d895d9bf2e8e28b6360a9450bad246599a08235d301e26632829beb0de618`。

签名密钥保存在本地忽略目录 `signing/acol-local.p12`，密码文件为 `signing/password-local.txt`，别名 `aco`。二者均不入库；后续完整源码构建可将这两个路径传给 `tools/build.py` 的 `--keystore` 和 `--password-file`。请自行安全备份，以便后续版本覆盖升级。

该证书与原作者证书不同，不能直接覆盖当前原版。迁移前需先导出原版数据；本次仅传输安装包，未卸载原版或清除数据。
