# ADR-004：D1-03 遗留 Controller 写入债务清单与截止日期

- 状态：accepted
- 关联任务：D1-03-03
- 决策：核心写操作 100% 经 Action Mesh（ActionGatewayController + 既有 14 个核心 Controller）；其余历史写 Controller 冻结于 `spec/security/bypass-baseline.json`，列为明确债务，禁止新增未入网写接口。

## 现状
- `bypass_scan.py` 对全部写 Controller 扫描：核心清单必须 100% 委派 `*ActionPort` / `*ActionGateway` / `*ActionService` 且带 `@SaCheckPermission`。
- `ActionGatewayController.java` 已加入核心清单，所有 `/action/**` 写入统一经 `ActionGatewayActionPort`。
- 历史基线中的 `accepted_legacy_debt` 条目逐波迁移，迁移一个即从基线移除一个，不得反向新增。

## 债务分批与截止日期
| 批次 | 范围 | 目标版本 | 截止日期 |
|---|---|---|---|
| Wave 0 | 核心治理 Controller（组织/租户/配置/公告/文件/运维/客户端/搜索/开放接口/本体/上下文/事件/策略/Agent OS/Action Gateway） | v5.0 | 已完成 |
| Wave 1 | 各业务模块 P0 单据写接口（审批/合同/采购/报销/资产领用） | v5.1 | 2027-03-31 |
| Wave 2 | 其余业务模块普通写接口 | v5.2 | 2027-06-30 |
| Wave 3 | 兼容适配与运维类写接口 | v5.3 | 2027-09-30 |

## 阻断策略
- CI `bypass_scan.py`：出现未登记写 Controller 或核心 Controller 缺权限注解即失败。
- `half_done_scan.py`：禁止 TODO / mockData / 临时实现进入契约与脚本。
- 新增写 Action 必须先在 `spec/actions/` 注册 Manifest 并通过 `spec-lint`，再实现执行器；禁止在 Controller 内直写 Repository/SQL 绕过网关。
