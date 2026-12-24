# ADR-001 能力码唯一性必须源码级校验，并消除同名 Bean 静默覆盖

- 状态：已决策并已落地
- 决策日期：2026-12-24
- 关联：v5.2 任务卡 W0-04；门禁 `scripts/ai-native/wave0_gate.py` 的 G1 / G2

## 背景

`CapabilityRegistry`（`flowengine-workai-infrastructure/.../capability/CapabilityRegistry.java:24-26`）
在构造时对重复能力码直接抛 `IllegalStateException`，看起来已经有唯一性保护。实测发现它**永远不会被触发**，
因为存在两条静默掩盖路径：

1. **同名 `@Bean` 被 Spring 覆盖**：`flowengine-server/src/main/resources/application.yml:177` 配置了
   `allow-bean-definition-overriding: true`。两个 `@Configuration` 类里同名的 `@Bean` 方法只会保留一个 bean 定义，
   另一个实现**根本不会被实例化**，注册表只看到一个 bean，自然不报重复。
2. **注解注册器静默丢弃**：`AiCapabilityAnnotationRegistrar.java:49-51` 在同名 bean 定义已存在时直接 `return`，
   重复的 `@AiCapability` 不会报错，只是不注册。

实测（2026-12-24，`scripts/ai-native/capability_inventory.py`）发现两处重复，且两处**能力码与 `@Bean` 方法名都相同**：

| 能力码 | 实现 A | 实现 B | 同名 @Bean |
| --- | --- | --- | --- |
| `task.create` | `OaBizCapabilities.java:67`（直写 `collab_task`） | `OaTaskOkrCapabilities.java:53`（走 `OaActionGateway`） | `taskCreate` |
| `form.template.list` | `OaFormOrgCapabilities.java:18`（查 `form_design`） | `OaFormProjectCapabilities.java:286`（查 `fe_form_template`） | `formTemplateList` |

两条实现语义完全不同（`task.create`：一条只 INSERT 一行、无事务无事件；另一条走领域服务、有事务、有成员/通知/事件/租户校验）。
运行时哪条生效取决于 Spring 配置类的注册顺序，**静态代码无法判定**。

## 决策

1. **唯一性门禁做在源码级**，不依赖运行期注册表：`wave0_gate.py` 的 G1（能力码唯一）与 G2（Spring bean 名唯一）
   直接扫描 Java 源码，覆盖三种注册形态：`new SimpleCapability(...)`、`@AiCapability` 注解、类实现 `WaCapabilityHandler`。
2. **`task.create` 保留走 `OaActionGateway` 的实现**（`OaTaskOkrCapabilities`），删除 `OaBizCapabilities` 中的直写实现。
   能力码不变，库内引用不受影响。
3. **`form.template.list` 拆成两个能力码**：
   - `org.form.template.list`（`OaFormOrgCapabilities`，查 `form_design`，bean 方法 `orgFormTemplateList`）
   - `project.form.template.list`（`OaFormProjectCapabilities`，查 `fe_form_template`，bean 方法 `projectFormTemplateList`）

## 数据库影响（实测）

AI 平台表以**能力码字符串**引用能力（无外键）：`fe_ai_acl_rule.tool_code`、`fe_ai_agent.tool_codes`、
`fe_ai_approval.tool_code`、`fe_ai_audit_log.tool_code`、`fe_ai_capability.code`。
2026-12-24 对本地库实测，引用 `task.create` 与 `form.template.list` 的行数**全部为 0**
（acl 0 / agent 0 / approval 0 / audit 0 / capability 0），因此**不需要数据迁移**。

另注：库里 `tool_code` 域中存在**非能力码的哨兵值** `workflow.confirm`（AI 工作流人工确认节点，
`AiApprovalAppService` 特判，不走能力执行）。任何引用面检查都必须把它白名单掉，否则会误报悬空引用。

## 后果

- 能力码与 bean 名唯一性从此可被 CI 阻断；新增能力若与既有码或 bean 名冲突，门禁直接红。
- `task.create` 的行为从此确定（走领域服务），不再取决于扫描顺序。
- 组织域与项目域的表单模板查询语义分离，模型不再可能拿到错误表的模板列表。
- 已删除的实现不可恢复（未提交 git），如需回退请从版本历史取回。

## 落地证据

- 代码改动：`OaBizCapabilities.java`（删除 `taskCreate`）、`OaFormOrgCapabilities.java`、`OaFormProjectCapabilities.java`（改名与改码）
- 编译验证：`mvn -o -pl flowengine-workai-infrastructure -am -DskipTests compile` → BUILD SUCCESS（2026-12-24 13:55）
- 门禁复跑：G1 / G2 由 RED 转 PASS；能力注册 123 处 / 123 个能力码
