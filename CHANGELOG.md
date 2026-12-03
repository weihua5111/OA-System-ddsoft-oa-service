# 变更日志

本项目遵循[语义化版本 2.0](https://semver.org/lang/zh-CN/)。格式基于
[Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)。

## [Unreleased]

### Added
- 质量门禁套件（2026-12-03）：stdout、Controller 鉴权、类大小、架构债务、测试有效性、prod 密钥默认值六项守卫，均带 `--self-test`。
- `docs/architecture/arch-debt.md` 与 `scripts/arch/arch-debt.json`：6 条被禁用架构规则的限时挂账登记，CI 到期自动失败。
- `scripts/quality/collect_metrics.py`：15 项质量指标时间序列采集，输出至 `docs/metrics/history.jsonl`。
- `.github/PULL_REQUEST_TEMPLATE.md`：AI 辅助代码准入清单。
- `CONTRIBUTING.md`：质量门禁、AI 代码准入、架构债务挂账三章。
- `THIRD_PARTY_NOTICES.md`：补齐 RuoYi-Vue-Plus（MIT, © 2024 xlsea）上游声明。
- `SysDeptServiceImplContractTest`：锁定"父部门不存在时不扫描全库"契约。

### Changed
- CI 修正既有 typo：`script/security/check_anonymous_endpoints.py` → `scripts/security/check_anonymous_endpoints.py`；从 git 历史恢复该门禁脚本（源码 53 项 = 清单 53 项，通过）。
- `duplicate-fqn-baseline.txt`：清理 43 条 stale 条目，仅保留当前真实重复的 3 组。
- 类大小门禁阈值：新增类 ≤800 行；存量 70 个超大类冻结在基线。

### Fixed
- **安全**：`SysDeptServiceImpl.insertDept` 父部门未找到时不再执行 `baseMapper.selectList(null)` 跨租户全库扫描并逐行打印部门 id/name/tenantId；改为 `log.warn` + 抛 `ServiceException`。
- **安全**：`OssClient` 上传时不再以 `System.out` 打印 key/endpoint/bucket，改为参数化 `log.debug`。
- **安全**：prod 配置移除三处随源码分发的公开密钥兜底值（JWT / preview token / OnlyOffice），缺失环境变量时 fail-fast。
- 清理 11 个文件中重复的 import 语句。

### Security
- prod 配置密钥零兜底：未注入环境变量时由 `SaTokenConfig` / `OfficeDownloadSigner` / `ProdSecretGuard` 三重 fail-fast 拦截。
- 保留 `PUBLIC_DEV_SECRET` 检测基准字面量——它用于识别已泄露的公开密钥，不是真实密钥；删除会破坏 fail-fast 检测链。

## 参考

- 完整审计与优化方案：`docs/20261203-外部代码质量评价核实与优化方案.md`
