# REDMI K80 Pro MCA 适配

版本：3.0-beta3-k80.4（28045），应用 ID：cn.pikario422.acobattery。

## 已确认接口

本机小米 MCA 使用 `/sys/class/xm_power/charger/charge_interface/`。
写入格式为 `acol_k80 buck <value>`，使用普通投票，不使用 debug/override 客户端。

| 功能 | 节点 | 语义 |
| --- | --- | --- |
| 电池限流 | ichg_limit | mA；0 撤销本应用投票 |
| 输入限流 | iin_limit | mA；0 撤销本应用投票 |
| 普通充电开关 | charge_enable | 0 暂停、1 允许，仍受其他投票约束 |
| Qmax | /sys/class/xm_power/fg_master/qmax | 原生 mAh |
| 电量计截止电压 | /sys/class/xm_power/fg_master/cutoff_vol | 只读 mV，不参与 OPLUS 容量补偿 |
| 生产日期 | /sys/class/xm_power/fg_master/manufacturing_date | YYYYMMDD |

仅对 K80 Pro 且存在 MCA 的设备启用。新增限制目前仅在 SDP 协议开放，撤销和恢复不受协议限制。界面显示最终限流，不等于实际电流，也不声称代表本应用请求值。应用退出后投票可能保留，重启不自动重施；恢复默认和卸载清理只释放本应用的电流投票并将本应用充电开关投票恢复为允许。

写入异常或读回不符合限制时尝试释放该项限制，不恢复先前手动限值。重置会尝试全部三项，任何失败都会报告错误。没有持久化或后台自动重施。

## 未开放的接口

- quick_charge、charger_thermal、strategy_fg/update_period 存在，但未验证写入语义。
- input_suspend 未实测，可能中断 USB；不提供禁止输入或旁路功能。
- smart_fv 不能直接视为浮充电压。
- 软件关机电压、浮充电压调整、旁路、UFCS 开关没有确认的等价接口。
- 不绕过温控，不将 VOOC/PPS 的 OPLUS 节点机械映射到 MCA。

## 验证依据

在已连接 K80 Pro 的实际内核模块中确认语法和普通投票语义，再进行可撤销真机测试。MiCode 的 bsp-miro-v-oss 中 MCA 路径指向未包含的 proprietary 目录，不能据此宣称获得完整 MCA 源码。

真机：两项限流分别从系统 500 mA 降到 300 mA 并撤销；普通充电开关 1→0→1；非法参数拒绝；最终恢复系统限流。开关测试证明驱动读回，未用独立仪表验证电气断流。Qmax=5478 mAh，截止电压=3250 mV，生产日期=20250408。

`node tests/xiaomi-charging-test.cjs` 覆盖参数校验、协议禁用、撤销入口、忙碌和读取失败状态。后台集成及原有功能回归结果保存在本地 build/k80-mca-report.json、build/k80-feature-report.json。

## k80.5：原装充电器暂停适配

版本 3.0-beta3-k80.5（28046）。PD_PPS 时允许同时向 quick 与 buck 的 charge_enable 写入本应用投票：0 暂停、1 恢复允许。复位和卸载清理也恢复 quick 投票；发生异常会尝试恢复两个通道。实际是否恢复充电仍由系统决定，恢复允许不强迫快充重新握手。

在 98% 电量时真机短测：暂停前电池电流 -3256000 µA，暂停五秒后 0，恢复八秒后 -2714000 µA。输入由约 18.3 V 回落到约 9 V；不能保证恢复后立即回到之前的快充模式。

PPS 下普通 buck 电池/输入限值显示“不适用”。快充限流仍未开放：quick 的电流接口与 buck 不同，需要两个数值，而且不能假定 0 代表撤销。其他未验证能力仍保留禁用，不将本版本描述为全部适配。
