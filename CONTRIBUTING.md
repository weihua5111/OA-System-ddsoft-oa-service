# 参与开发

## 开发与提交约定

- 分支：功能开发从 `main` 切出，完成后通过 Pull Request 合并。
- 提交：一个提交只做一件事，提交信息用中文说明动机。
- 注释：解释「为什么」这样写，不复述代码；不写日期、作者名等流水标签。
- 测试：涉及权限、文件访问、签名验签、公式求值的改动必须补对应测试。
- 架构：业务模块按 `xxx-api / xxx-application / xxx-domain / xxx-infrastructure` 四件套组织；
  新增类前先确认同全限定名是否已存在，避免制造重复类。

## 本地验证

```bash
# 单元测试与架构门禁
./mvnw -B verify -Pci

# 重复全限定类名门禁；存量清理完成前可能失败，请先查看输出再决定是否阻断
./mvnw -B validate -Parch-guard
```

CI 会在 Pull Request 上自动执行构建、ArchUnit 门禁、密钥扫描与依赖漏洞扫描。

## 质量门禁（2026-12-03 起）

以下门禁在 CI 自动执行，均采用「存量冻结 + 新增拦截」策略：

| 门禁 | 规则 | 存量基线 |
| --- | --- | --- |
| stdout | 主代码禁止 `System.out/err.print` | 13 处（启动 banner / devtools） |
| Controller 鉴权 | 新增 `@RestController` 必须声明 `@SaCheck*` 或 `@SaIgnore` | 209 个存量 Controller |
| 类大小 | 新增类不得超过 800 行 | 70 个超大类 |
| 重复 FQN | 禁止新增同全限定名类 | 3 组（community） |
| 架构债务 | 被 `@Disabled` 的规则须登记且未到期 | 6 条，见 `docs/architecture/arch-debt.md` |
| 测试有效性 | 新增测试必须包含真实断言 | 36 个存量零断言测试 |
| 密钥默认值 | prod 配置禁止公开兜底密钥 | 零容忍 |

本地一键运行全部守卫：

```bash
python3 scripts/arch/check_duplicate_fqns.py
python3 scripts/arch/check_no_bare_redis_keys.py
python3 scripts/arch/check_no_stdout_in_main.py
python3 scripts/arch/check_controller_auth.py
python3 scripts/arch/check_class_size.py
python3 scripts/arch/check_arch_debt.py
python3 scripts/arch/check_test_quality.py
python3 scripts/security/check_prod_secret_defaults.py
python3 scripts/security/check_anonymous_endpoints.py
```

每个脚本都支持 `--self-test`，用于验证规则本身没有被改坏。新增门禁必须同时提供自检。

## AI 辅助代码准入

允许使用 AI 辅助编码，但提交者需对每一行负责。禁止以下行为：

- 提交自己无法逐行解释的代码；
- 不搜索已有实现就直接新增同类工具类/服务类；
- 一个 PR 同时引入新模块与完整实现（应拆为骨架与实现两步）；
- 注释复述代码在做什么（注释只解释「为什么」）；
- 把源文件中的排版缺陷（如两条语句挤一行）连同复制代码一并带入。

PR 模板中的自检清单为强制项。单个 PR 建议不超过 500 行变更。

## 架构债务挂账

被 `@Disabled` 的架构规则不是免责声明，而是限时欠账。每条须在
`scripts/arch/arch-debt.json` 登记实测违规数、解除条件、责任人与到期日。
到期未解除会让 CI 失败；延期必须显式更新到期日并在提交信息中说明理由。

严格禁止通过新增 `@Disabled` 让 CI 变绿——这会导致门禁失去意义。

## 许可

本项目采用 **GNU AGPL-3.0**（`SPDX-License-Identifier: AGPL-3.0-only`），全文见
[`LICENSE`](./LICENSE)。没有任何附加条件：不要求保留界面标识，不限制商用与对外服务。

需要注意的两条 AGPL 义务（影响的是分发与部署行为，不影响你写代码）：

- 分发修改版时，须随附完整对应源码并同样以 AGPL-3.0 授权；
- 修改后以网络服务形式对外提供时，须向远程用户提供修改版源码（第 13 条）。

需要闭源交付的，按 [`COMMERCIAL.md`](./COMMERCIAL.md) 取得商业许可。

贡献代码即表示同意按 [`CLA.md`](./CLA.md) 将贡献的著作财产权转让给著作权人。之所以要求
转让，是因为项目采用 AGPL-3.0 与商业许可双轨授权，需要权利人统一持有著作财产权。
提交前请阅读 `LICENSE` 与 `CLA.md`。

提交前请确认：

- 新增源文件带版权头（`scripts/copyright-header.py` 可批量补齐），保留原有版权声明；
- 不引入与本项目 AGPL-3.0 不兼容的第三方代码（GPL-2.0-only、专有许可等）；
- 不把 Apache-2.0 / MIT 等宽松许可代码改写成本项目自有许可，保留其原始声明。
