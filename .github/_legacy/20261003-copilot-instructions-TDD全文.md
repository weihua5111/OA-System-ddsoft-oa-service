<!--
同步来源（single source of truth）：D:\dev\.ai-rules\tdd-standard.md
说明：GitHub Copilot 不支持跨文件 @ 引用，本文件是唯一的 Copilot 内嵌副本。
修改规范请只改主文件，改完后再将第 1–12 节内容同步到本文件。
-->

# TDD 开发执行规范（Vue3 + SpringBoot）

> 用途：直接放进项目 Wiki / 开发手册、CR 评审标准，团队执行用；支持复制即用。
> 适用场景：新功能开发、缺陷修复、代码重构；目标：降低回归 Bug，落实测试先行。
> 文档结构：第 1–10 节为强制执行规范，第 11 节为开发最佳实践（推荐但纳入 CR 参考），第 12 节为复制即用代码模板。

## 1 基础信息

- 技能名称：TDD 测试驱动开发规范
- 适用项目：Vue3 + SpringBoot 前后端分离项目
- 适用人员：前后端开发
- 核心准则：**红 → 绿 → 重构**，优先写测试，再实现业务代码；无测试不重构；Bug 修复必须附带可复现的测试用例
- 例外：简单静态文案、纯页面样式调整，可向技术负责人申请豁免单元测试（见第 8 节）

## 2 术语定义

1. **TDD**：测试驱动开发，**测试先行**，不是写完业务代码再补写测试
2. **红**：编写完测试，业务代码尚未实现，测试执行失败（必须确认是断言失败，而非编译错误）
3. **绿**：编写最小业务代码，使全部测试用例执行通过
4. **重构**：不修改对外业务行为，仅优化代码结构、命名、抽离逻辑
5. **回归风险**：修改一处代码，无意中破坏已有老功能，导致旧 Bug 复现

## 3 分场景强制流程（核心执行步骤）

### 3.1 缺陷修复（Bug，最高优先级强制 TDD，不可随意豁免）

1. 复现 Bug，明确入参、异常场景、预期正确结果
2. 新增单元测试用例，复现该 Bug；运行测试，确认【红色失败】
3. 编写最小业务代码修复问题，不引入额外无关逻辑
4. 执行测试，确认【绿色通过】
5. 按需重构代码（保持测试通过）
6. 提交 MR/PR：业务代码 + 新增测试用例一起提交

> CR 检查点：是否存在可复现该 Bug 的测试用例。

### 3.2 新功能开发

1. 梳理需求，提取核心业务规则、边界场景、异常分支
2. 优先编写单元测试，覆盖正常场景、边界值、异常抛出场景，执行测试【红】
3. 编写最小业务代码，满足测试预期，测试变绿
4. 在测试持续通过前提下，重构优化代码结构
5. 提交代码，业务代码与测试代码在同一个 MR

> 后端强制范围：Service 业务逻辑必须写单元测试；Controller 接口测试可选。
> 前端强制范围：公共工具函数、业务 hooks、复杂计算 / 表单校验逻辑，必须写 Vitest 单元测试；纯静态展示页面可酌情简化。

### 3.3 代码重构（只改结构，不改功能）

1. 重构前执行相关所有测试，确认全部【绿色通过】，**没有测试兜底禁止重构**
2. 小步修改代码，每少量修改后立刻运行测试
3. 全程保证业务行为不变，测试持续保持绿色
4. 重构完成后提交

## 4 技术栈约定

- 后端 SpringBoot：`JUnit5` + `Mockito`；接口 / Web 层测试使用 `MockMvc` 或 `WebTestClient`
- 前端 Vue3：`Vitest` + `Vue Test Utils` / `Testing Library`；端到端可选 `Playwright`
- 覆盖率工具：后端 `JaCoCo`，前端 `Vitest --coverage`（基于 V8 或 Istanbul）
- 门禁：本地 `husky` pre-commit + CI 流水线检查（见第 5 节）；覆盖率报告作为合并门槛的参考指标

## 5 自动化门禁约束（工程强制，减少人为监督）

1. 本地 pre-commit（husky）：提交代码前自动执行单元测试；测试失败，阻断 git commit
2. CI 流水线：MR/PR 合并阶段自动执行单元测试；测试失败，禁止合并
3. 可选门禁：核心模块配置测试最低覆盖率阈值（建议分支覆盖 ≥ 60%），不达标禁止合并
4. CR 评审要求：评审必须同时审阅业务代码 + 配套测试用例；缺少对应测试，直接打回

## 6 编码 & 测试编写规范

1. 测试代码与业务代码同仓、同 MR 提交，不单独提交测试代码
2. 禁止编写无效断言（例如 `expect(true).toBe(true)` 这类恒成立、无区分度的假测试）
3. 测试用例命名清晰：推荐 `should<预期>When<条件>` 或 `方法名_场景_预期结果`
   - 示例：`shouldReturnAdultWhenAgeIs18`、`calculateDiscount_vipUser_returns10PercentDiscount()`、`calcTotal_emptyCart_returnZero()`
4. 单元测试只测逻辑，尽量 mock 外部依赖（数据库、第三方接口、时间 / 随机数源），不依赖真实环境数据
5. 禁止随意注释、删除已有测试；如确实需要修改 / 删除测试，需要 CR 评审说明理由

## 7 禁止行为清单

- ❌ 先写业务代码，写完再补测试（豁免除外）
- ❌ 为了让测试通过，写多余业务逻辑
- ❌ 无测试兜底，大规模重构代码
- ❌ 注释、删除测试绕过门禁，不做评审说明
- ❌ 只测正常流程，忽略边界、异常场景
- ❌ 用 `@Disabled` / 跳过手段积压失败测试，掩盖问题

## 8 豁免申请流程

1. 开发判断当前变更属于简单静态文案、纯 CSS 样式调整，不需要单元测试
2. 在 MR 描述里写明豁免理由，提交给技术负责人审批
3. 审批通过后方可合并；未审批，视为不符合规范

## 9 落地推进策略

1. 第一阶段（起步）：**Bug 修复强制 TDD**；新功能只要求核心业务逻辑写单元测试，不强制全量覆盖
2. 第二阶段（稳定）：新功能全面 TDD，接入覆盖率门禁
3. 第三阶段：所有重构必须依赖测试，无测试不能重构

## 10 CR 检查清单（复制到 MR 模板）

- Bug 修复：是否新增可复现 Bug 的单元测试，测试可复现问题
- 新功能：核心逻辑是否有单元测试覆盖正常、边界、异常场景
- 重构：重构前原有测试全部通过
- CI 单元测试全部绿色，无失败用例
- 不存在无效假测试，断言有效
- 如豁免单元测试，是否有负责人审批记录
- TDD 流程：测试是否遵循红 → 绿 → 重构，而非写完代码后补写
- 用例质量：命名可读且符合业务语义；采用 AAA 结构；一个测试重点验证一件事
- 隔离性：Mock 外部依赖，单元测试稳定不依赖第三方服务 / 真实数据库；用例之间无状态污染
- 范围合理：没有为拉高覆盖率编写无意义测试；不过度使用快照测试

---

## 11 开发最佳实践（推荐，纳入 CR 参考）

> 以下条目不是「强制红线」，但应在 CR 中作为质量参考；长期目标是让这些实践成为团队默认习惯。

### 11.1 TDD 核心循环：小步红 → 绿 → 重构

- **只写刚好失败的最小测试（Red）**：一次只增加一条失败断言；测试精准描述需求 / 行为，优先测行为而非私有方法；必须先看到测试变红再写业务代码
- **只写刚好让测试通过的最小代码（Green）**：禁止一次性写大量业务代码；TDD 允许临时硬编码返回值先过测试；绿阶段不做重构
- **重构只在全部测试为绿色时进行（Refactor）**：消除重复、优化命名、简化分支；不改变对外行为；小步重构；重构阶段不新增测试

> 一句话口诀：**小步循环、一次一断言；绿了再重构，重构不加功能。**

### 11.2 测试用例编写：FIRST + AAA + 边界 / 异常

- **FIRST**：Fast / Isolated / Repeatable / Self-Validating / Timely
- **命名**：`被测方法_场景_预期结果` 或 `should<预期>When<条件>`，读测试即懂业务
- **AAA**：Arrange-Act-Assert，一个测试优先只验证一件事
- **边界**：空值、null、0、极限值、非法参数、重复数据、并发、权限拦截
- **异常**：必须写用例断言预期异常 / 错误码 / 错误提示

### 11.3 后端 SpringBoot 专项

- Service 层是 TDD 主战场；Controller 侧重入参校验
- 单测不连真实数据库，用 Mockito mock Repository / DAO
- 单测不写事务 / 数据回滚（属集成测试）
- 不测私有细节，只断言对外返回
- 测试类与业务类同目录，命名 `XxxServiceTest`

### 11.4 前端 Vue3 + Vitest 专项

- TDD 优先：工具函数、hooks、状态计算、表单校验
- 组件测试 mock api 请求
- 测行为而非 DOM 结构：用语义化查询（文本 / role），不绑 class / id 选择器
- 避免过度快照测试
- Pinia 状态逻辑适合 TDD

### 11.5 可测性设计前置

- 依赖注入，禁止类内 `new` 具体实现
- 业务逻辑剥离框架代码（Service 纯逻辑，Controller / 组件只编排）
- 时间 / 随机数 / UUID 抽象为可注入源
- 优先纯函数

### 11.6 Mock 与隔离

- 只 mock 直接邻居，不 mock 值对象 / DTO / 枚举
- 显式约定 mock 行为，避免「假绿」
- 集成测试才碰真实依赖（测试库 + 回滚 / Testcontainers）

### 11.7 测试金字塔

- 单元 70–80% / 集成 15–20% / E2E 5–10%
- E2E 慢且不稳定，不作 TDD 主力；警惕倒金字塔

### 11.8 覆盖率度量

- 手段不是目标；核心业务分支、Bug 点必须覆盖
- 关注分支覆盖与关键路径（金额、状态机、权限）
- 门禁建议分支 ≥ 60%，不为数字写假断言

### 11.9 失败与 Flaky 处理

- 红阶段确认是真实断言失败而非假红
- 禁止 `@Disabled` / 跳过积压失败测试
- Flaky 零容忍；CI / 本地变红优先修复

### 11.10 前后端契约协同

- OpenAPI / 约定文档先定契约
- 共享类型与常量
- 后端改契约同步通知前端

### 11.11 测试代码也是生产代码

- 同样需 CR、重可读性
- 存量策略：改哪补哪，不强行全补
- 持续精简过期测试；用例之间无状态污染

### 11.12 提交与评审协作

- 小步提交，红绿重构频繁交替
- 测试与实现必须同 MR
- 测试即活文档

### 11.13 常见坑与避坑

- 一次性写大量测试再写代码 → 小循环一次一个用例
- 单测依赖真实服务 → Mock 外部依赖
- 测私有方法 / 内部变量 → 测对外行为
- 测试过于复杂 → 保持简洁只验证业务规则
- 修 Bug 只改代码不写复现测试 → 必须新增复现用例
- 重构顺手加功能 → 重构只优化结构

---

## 12 复制即用模板

### 12.1 后端：JUnit5 + Mockito（Service 单测骨架）

```java
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderService orderService;

    @Test
    void shouldThrowWhenOrderNotFound() {
        when(orderRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(OrderNotFoundException.class, () -> orderService.confirm(1L));
    }

    @Test
    void shouldConfirmWhenOrderExists() {
        Order order = new Order(1L, OrderStatus.PENDING);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        orderService.confirm(1L);
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        verify(orderRepository).save(order);
    }
}
```

### 12.2 前端：Vitest（业务 hook 单测骨架）

```ts
import { describe, it, expect, vi } from 'vitest'
import { useTaskList } from './useTaskList'

describe('useTaskList', () => {
  it('应过滤掉已完成的任务，只保留待办', () => {
    const tasks = [
      { id: 1, title: '写文档', done: false },
      { id: 2, title: '修 Bug', done: true },
    ]
    const { pending } = useTaskList(tasks)
    expect(pending.value).toHaveLength(1)
    expect(pending.value[0].id).toBe(1)
  })

  it('在加载失败时返回空列表并暴露错误', async () => {
    const fetchTasks = vi.fn().mockRejectedValue(new Error('network'))
    const { list, error, load } = useTaskList(fetchTasks)
    await load()
    expect(list.value).toEqual([])
    expect(error.value).toBeInstanceOf(Error)
  })
})
```

### 12.3 门禁配置思路（husky + CI）

```bash
# .husky/pre-commit
npm run test:unit -- --run
```

```yaml
# .github/workflows/ci.yml（节选）
- name: Run unit tests with coverage
  run: npm run test:unit -- --run --coverage
- name: Enforce branch coverage
  run: node scripts/check-coverage.js --branch 60
```

> 后端 Maven 项目可借助 `jacoco-maven-plugin` + `maven-surefire-plugin`，在 `verify` 阶段绑定覆盖率校验；CI 中执行 `mvn verify` 即可触发。
