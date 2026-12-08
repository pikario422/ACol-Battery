# REDMI K80 Pro MCA 适配

当前版本：3.0-beta3-k80.6（28047），应用 ID：cn.pikario422.acobattery。
保留 mi 图标、自签名、隔离运行目录。温控不作修改。

## 已开放功能与证据

| 功能 | 小米接口 | 验证程度 |
| --- | --- | --- |
| 普通 USB 电池/输入限流 | charge_interface/ichg_limit、iin_limit，buck 通道 | SDP 下 500→300→500 mA 真机验证 |
| 暂停/恢复充电 | charge_interface/charge_enable，quick + buck | PPS 下电池电流 3.256 A→0→2.714 A；恢复后由系统重新选模式 |
| 停止/恢复输入 | charge_interface/input_suspend，quick + buck | PPS 下 USB 输入 0，电池从充电转为 235 mA 放电，恢复后重新充电 |
| 禁用/允许快充通道 | charge_interface/charge_enable，quick | 独立客户端投票 0→1 读回验证；不等于禁用 PD 或强制 5 V |
| 快充电流比例（实验） | quick_charge/current_ration | 50/75% 写入与撤销已验证；内核有按百分比下调目标的逻辑，高功率实效尚未测得 |
| PD 认证 | qcom-battery/pd_verifed | 原装充电器读回 1，协议 PD_PPS |
| Qmax、生产日期、截止电压 | xm_power/fg_master | 原生单位读取；截止电压只读，不参与 OPLUS 补偿 |

charge_interface 根目录为 `/sys/class/xm_power/charger/charge_interface/`。写入格式为 `<client> <channel> <value>`。本应用普通充电与暂停使用 `acol_k80`，输入控制使用 `acol_k80_input`，快充开关使用 `acol_k80_fast`。独立客户端保证恢复输入不会取消暂停。使用普通投票，不用 debug/override，也不覆盖其他温控投票。

buck 电流 0 撤销本应用投票。charge_enable 为 0 暂停、1 允许；input_suspend 为 1 停止、0 允许。恢复仍服从其他客户端和系统充电策略。关闭应用后投票可能保留，重启不自动重新施加；恢复默认和卸载清理释放本应用限制。

快充比例是共享标量，保存在带 boot ID 的恢复日志中。首次修改保存原值，后续设置不能超过原有限制。撤销时只在当前值仍匹配本应用请求时恢复原值；若外部已改动则保留外部值。先保存日志再写入，失败尝试回退。新一次开机丢弃旧日志，不跨重启重新施加。0 表示驱动策略，不是 0% 电流。

## 不可等价映射或尚不能开放

- **原生智能旁路**：本机 `/sys/firmware/devicetree/base/soc/smart_charge/smart_bypass_support` 为大端整数 **0**。驱动包含旁路相关代码不代表本机启用；不能把暂停充电改名为旁路。
- **固定 mA 的 PPS 限流**：quick 的 ichg_limit 格式为两个值 `%d#%d`，分别驱动 single/multi 聚合投票；与 buck 的非零启用、零撤销不同。回调中零会释放下游 if_ops 限制，但聚合投票本身仍保留，不能假定不会干扰同一接口其他客户端。本版不开放。
- **电量计采样间隔**：strategy_fg/update_period 从 -1 写到 1000 再恢复 -1 可读回，但尚未证实监控周期使用该值。驱动实际调度还有其他字段和策略，不能仅凭可读写就声称已适配。
- **关机/截止电压**：当前固件通过设备树、循环次数和放电深度等策略设置，没有确认的独立可恢复用户控制接口。
- **浮充电压与降压修正**：smart_fv 是共享降压策略的一部分，不能当作直接浮充电压；系统已有循环老化策略，未开放覆盖。
- **UFCS/VOOC**：当前未找到对应的小米可控 UFCS 接口，VOOC 不适用于小米。禁用 quick 通道不是 UFCS 专用开关。
- **PD20W**：不等于简单电流乘电压；没有经过验证的限功率接口，不能套用 OPLUS WIRED_ICL。
- **温控**：按用户要求不改。

## 容量说明

本机充至 100% 时，charge_counter / charge_full 为约 4831 mAh，Qmax 为 5478 mAh，设计容量 6000 mAh，SOH 为 81%。91.3% 只是 Qmax/设计容量，不是可用健康度。

设备树有循环老化降压参数（drop_fv_cycle=300、drop_fv_value=20）及 cc/dod 截止策略；当前电量计截止电压为 3250 mV，设备树基础 fw/sw 阈值为 3050/2900 mV。这些是策略存在的证据，不能单独推出约 647 mAh 的 Qmax/FCC 差值全由锁容造成，也不能把基础阈值当成当前实际生效阈值。未修改保护策略、健康度或容量数据。

## 验证与研究来源

MiCode bsp-miro-v-oss 的 MCA 路径指向未包含的 proprietary 目录；语义核查依赖本机实际模块的符号/反汇编和可撤销测试，不声称取得完整公开源码。研究模块仅存 ignored build/mca-research，不提交二进制。

- `tests/McaRatioTest.java`：原值恢复、进程重建、boot ID 变化、外部修改、边界拒绝、写入失败回退。
- `node tests/xiaomi-charging-test.cjs`：参数校验、协议限制、按钮动作、忙碌/读失败状态与 PPS 限值显示。
- 真机：新接口往返、非法参数拒绝、输入/暂停独立投票、比例恢复、UI 50% 和顶部恢复默认。
- 基础功能回归：采样、记录/曲线/导出、历史、日使用统计、设置保存/恢复、悬浮显示、游戏性能、诊断。
- 本地记录：build/k80-extra-controls-report.json、build/k80-feature-report.json、build/mca-research/capacity-audit.txt、device-policy.json。
