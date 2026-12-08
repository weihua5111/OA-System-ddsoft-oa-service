# FlowEngine 测试指南

> 本文档为 FlowEngine 项目提供完整的测试运行指南，涵盖前端单元测试、前端 E2E 测试和后端 Java 单元测试三大测试体系。

---

## 一、测试体系概览

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                          FlowEngine 测试金字塔                               │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│                                 ▲ E2E 测试                                    │
│                          ┌─────────────────────────┐                        │
│                         │  端到端验收测试 (Playwright)  │                        │
│                         │  覆盖完整用户操作链路        │                        │
│                         └─────────────────────────┘                        │
│                                                                              │
│                                 ▲ 集成测试                                    │
│                          ┌─────────────────────────┐                        │
│                         │  Service层集成测试         │                        │
│                         │  (Mockito + JUnit 5)      │                        │
│                         └─────────────────────────┘                        │
│                                                                              │
│                                 ▲ 单元测试                                    │
│                          ┌─────────────────────────┐                        │
│                         │  方法级单元测试            │                        │
│                         │  (Vitest / JUnit 5)      │                        │
│                         └─────────────────────────┘                        │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 测试矩阵

| 层级 | 测试类型 | 框架 | 范围 | 目标覆盖率 |
|------|---------|------|------|-----------|
| 前端单元 | 组件/API 测试 | Vitest + @vue/test-utils | views、components、api | ≥ 60% |
| 前端 E2E | 端到端测试 | Playwright | 全业务流程 | 关键路径全覆盖 |
| 后端单元 | Service 测试 | JUnit 5 + Mockito | Application、Domain 层 | ≥ 70% |
| 后端集成 | Mapper 测试 | Spring Boot Test | Infrastructure 层 | ≥ 50% |

---

## 二、前端测试

### 2.1 项目信息

```
目录：d:\20250122\oa\flowengine-reborn\ruoyi-plus-soybean-master
包管理：pnpm ≥ 10.5.0
Node：≥ 20.19.0
```

### 2.2 测试命令一览

```bash
# 进入前端项目目录
cd d:\20250122\oa\flowengine-reborn\ruoyi-plus-soybean-master

# ========== 单元测试 (Vitest) ==========

# 运行所有单元测试
pnpm test

# 运行单元测试（静默模式，无 UI）
pnpm test:run

# 监听模式（文件变更自动重跑）
pnpm test:watch

# 带 UI 界面运行（浏览器内查看）
pnpm test:ui

# 生成覆盖率报告
pnpm test:coverage

# ========== E2E 测试 (Playwright) ==========

# 运行所有 E2E 测试（推荐先启动 dev 服务）
pnpm test:e2e

# 带 Playwright UI 运行（交互式）
pnpm test:e2e:ui

# Debug 模式（断点调试）
pnpm test:e2e:debug

# 运行指定测试文件
pnpm playwright test tests/e2e/login.spec.ts
pnpm playwright test tests/e2e/workflow.spec.ts

# 运行带 grep 过滤的测试用例
pnpm playwright test --grep "登录"

# ========== 全部测试 ==========

# 运行单元测试 + E2E 测试
pnpm test:all
```

### 2.3 E2E 测试前提条件

E2E 测试需要先启动前端开发服务器：

```bash
# 终端 1：启动开发服务器
cd d:\20250122\oa\flowengine-reborn\ruoyi-plus-soybean-master
pnpm dev

# 终端 2：运行 E2E 测试
pnpm test:e2e
```

或使用已部署的测试环境地址：

```bash
# 设置环境变量指定测试地址
export TEST_BASE_URL=http://localhost:23333
pnpm test:e2e
```

### 2.4 Playwright 配置

Playwright 配置文件位于 `playwright.config.ts`：

```typescript
// playwright.config.ts 核心配置
export default defineConfig({
  testDir: './tests/e2e',           // 测试文件目录
  fullyParallel: true,              // 并行运行
  forbidOnly: !!process.env.CI,      // CI 环境禁止 only
  retries: process.env.CI ? 2 : 0, // CI 重试次数
  workers: process.env.CI ? 1 : 4,  // 并行 workers
  reporter: [['html'], ['list']],  // 报告格式
  use: {
    baseURL: 'http://localhost:23333',
    trace: 'on-first-retry',        // 首次失败时保留 trace
    screenshot: 'only-on-failure',  // 失败时截图
  },
  projects: [
    { name: 'chromium', use: { browserName: 'chromium' } },
    // { name: 'firefox', use: { browserName: 'firefox' } },
    // { name: 'webkit', use: { browserName: 'webkit' } },
  ],
});
```

### 2.5 测试文件结构

```
tests/
├── e2e/                              # E2E 测试（Playwright）
│   ├── login.spec.ts                 # 登录功能测试
│   ├── workflow.spec.ts               # 工作流测试
│   ├── contract.spec.ts              # 合同管理测试
│   ├── form-designer.spec.ts         # 表单设计器测试
│   ├── meeting.spec.ts               # 会议管理测试
│   ├── personnel.spec.ts             # 人员管理测试
│   ├── project.spec.ts               # 项目管理测试
│   ├── service.spec.ts               # 客服管理测试
│   ├── recruit.spec.ts               # 招聘管理测试
│   ├── price.spec.ts                 # 价格管理测试
│   ├── product.spec.ts               # 产品管理测试
│   ├── wiki.spec.ts                  # 知识库测试
│   ├── library.spec.ts                # 图书馆测试
│   ├── bi-dashboard.spec.ts          # BI 看板测试
│   ├── system-management.spec.ts     # 系统管理测试
│   ├── monitor.spec.ts               # 监控测试
│   └── utils/
│       ├── test-helpers.ts           # 登录/登出辅助函数
│       ├── wait-helpers.ts           # 等待辅助函数
│       └── data-helpers.ts           # 测试数据生成
│
└── unit/                             # 单元测试（Vitest）
    ├── views/                         # 视图组件测试
    ├── components/                    # 组件测试
    └── api/                          # API 测试
```

### 2.6 常用测试工具函数

```typescript
// tests/e2e/utils/test-helpers.ts
import { TEST_USERS, ensureLoggedIn, login, logout } from './test-helpers';

// tests/e2e/utils/wait-helpers.ts
import { waitForLoadingSpinner, waitForNotification, waitForModalOpen, waitForModalClose } from './wait-helpers';

// 使用示例
test('示例测试', async ({ page }) => {
  await ensureLoggedIn(page, TEST_USERS.admin);
  await page.goto('/workflow/task');
  await waitForLoadingSpinner(page);
  
  const table = page.locator('.n-data-table');
  await expect(table).toBeVisible();
});
```

### 2.7 调试技巧

```bash
# 单步调试 E2E 测试
pnpm test:e2e:debug

# 只运行一个测试用例
pnpm playwright test tests/e2e/login.spec.ts -g "成功登录"

# 生成 HTML 报告（需先安装）
pnpm playwright show-report
```

---

## 三、后端测试

### 3.1 项目信息

```
根目录：d:\20250122\oa\flowengine-reborn\RuoYi-Vue-Plus-5.X
构建工具：Maven
JDK：25 LTS
测试框架：JUnit 5 + Mockito + AssertJ
```

### 3.2 Maven 测试命令一览

```bash
# 进入后端根目录
cd d:\20250122\oa\flowengine-reborn\RuoYi-Vue-Plus-5.X

# ========== 运行所有模块测试 ==========

# 运行全部模块的测试
mvn test

# 运行全部模块测试（跳过单元测试，只跑集成测试）
mvn verify

# ========== 运行指定模块测试 ==========

# 工作流 API 模块
mvn test -pl flowengine-workflow-api

# 应用服务模块
mvn test -pl flowengine-application

# OA 项目模块
mvn test -pl flowengine-oaproject

# OA 任务模块
mvn test -pl flowengine-oatask

# 管理模块
mvn test -pl ruoyi-admin

# 公共模块
mvn test -pl ruoyi-common

# ========== 运行指定测试类 ==========

# 运行单个测试类
mvn test -pl flowengine-workflow-api -Dtest=ProcessInstanceManagementApplicationServiceTest

# 运行单个测试类的指定方法
mvn test -pl flowengine-workflow-api -Dtest=ProcessInstanceManagementApplicationServiceTest#getRunningInstances_正常场景_返回分页数据

# 运行多个测试类
mvn test -pl flowengine-workflow-api -Dtest="ProcessInstanceManagementApplicationServiceTest,NextStepUserServiceTest"

# 运行匹配模式的测试
mvn test -pl flowengine-workflow-api -Dtest="*ServiceTest"
mvn test -pl flowengine-workflow-api -Dtest="Process*Test"

# ========== 覆盖率报告 ==========

# 生成 JaCoCo 覆盖率报告
mvn test -pl flowengine-application,flowengine-workflow-api -Djacoco.destFile=target/jacoco.exec
mvn jacoco:report

# 查看覆盖率报告（HTML）
# 报告位于：target/site/jacoco/index.html

# ========== 跳过测试 ==========

# 跳过测试编译
mvn test -DskipTests

# 跳过所有检查
mvn test -DskipTests -Dmaven.test.skip=true
```

### 3.3 测试文件结构

```
RuoYi-Vue-Plus-5.X/
├── flowengine-workflow-api/
│   └── src/test/java/org/flowengine/workflow/
│       ├── application/
│       │   ├── startup/StepSettingWarmUpServiceTest.java
│       │   ├── step/ExpressionApplicationServiceTest.java
│       │   └── workflow/
│       │       └── service/
│       │           ├── ProcessInstanceManagementApplicationServiceTest.java
│       │           └── NextStepUserServiceTest.java
│       └── domain/service/
│           └── ProcessInstanceStatisticsDomainServiceTest.java
│
├── flowengine-application/
│   └── src/test/java/org/flowengine/application/
│       ├── business/service/
│       │   ├── BusinessConfigAppServiceTest.java
│       │   ├── BusinessAuditAppServiceTest.java
│       │   ├── BusinessSpecialAppServiceTest.java
│       │   └── BusinessPortfolioAppServiceTest.java
│       ├── community/service/impl/
│       │   ├── QuestionAppServiceImplTest.java
│       │   ├── AnswerAppServiceImplTest.java
│       │   ├── QuestionnaireAppServiceImplTest.java
│       │   ├── MicroblogAppServiceImplTest.java
│       │   └── CollectedWorksAppServiceImplTest.java
│       ├── formmarket/service/impl/
│       │   ├── OnlineFormAppServiceImplTest.java
│       │   ├── FormTemplateAppServiceImplTest.java
│       │   └── FormMarketAppServiceImplTest.java
│       └── monitor/service/
│           ├── MonitorConnectionPoolAppServiceTest.java
│           ├── MonitorWebSocketAppServiceTest.java
│           ├── MonitorAlertAppServiceTest.java
│           ├── MonitorDashboardAppServiceTest.java
│           └── MonitorLogAppServiceTest.java
│
├── flowengine-oaproject/
│   └── flowengine-oaproject-domain/src/test/
│       └── oaproject/domain/service/
│           └── ProjectDomainServiceTest.java
│
├── flowengine-oatask/
│   └── flowengine-oaproject-task-domain/src/test/
│       └── domain/service/oatask/
│           └── TaskDomainServiceTest.java
│
├── flowengine-common-idempotent/
│   └── src/test/java/org/flowengine/common/idempotent/
│       └── IdempotentServiceImplTest.java
│
├── ruoyi-admin/
│   └── src/test/java/org/flowengine/web/service/
│       ├── SysLoginServiceTest.java
│       └── SysRegisterServiceTest.java
│
└── ruoyi-common/ruoyi-common-core/src/test/
    └── org/dromara/common/core/service/
        ├── UserServiceTest.java
        └── TaskAssigneeServiceTest.java
```

### 3.4 测试命名规范

```java
// 测试类命名：被测类名 + Test
class ProcessInstanceManagementApplicationServiceTest { }

// 测试方法命名：方法名 _ 场景 _ 预期结果
@Test
@DisplayName("getRunningInstances_正常场景_返回分页数据")
void getRunningInstances_normalScenario_returnsPaginatedData() { }

@Test
@DisplayName("getRunningInstances_用户未登录_抛出未授权异常")
void getRunningInstances_userNotLoggedIn_throwsUnauthorizedException() { }
```

### 3.5 测试模板

```java
package org.flowengine.xxx;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class XxxServiceTest {

    @Mock
    private SomeRepository someRepository;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @InjectMocks
    private XxxService xxxService;

    @BeforeEach
    void setUp() {
        SecurityContext.setUser(createMockUser());
    }

    @AfterEach
    void tearDown() {
        SecurityContext.clear();
    }

    @Nested
    @DisplayName("方法名测试集")
    class MethodNameTests {

        @Test
        @DisplayName("方法名_正常场景_预期结果")
        void methodName_normalScenario_expectedResult() {
            // given
            when(someRepository.findById(1L)).thenReturn(createTestEntity());

            // when
            var result = xxxService.method(1L);

            // then
            assertThat(result).isNotNull();
            assertThat(result.getName()).isEqualTo("test");
            verify(someRepository).findById(1L);
        }

        @Test
        @DisplayName("方法名_资源不存在_抛出业务异常")
        void methodName_resourceNotFound_throwsBusinessException() {
            // given
            when(someRepository.findById(999L)).thenReturn(null);

            // when & then
            assertThatThrownBy(() -> xxxService.method(999L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("资源不存在");
        }
    }
}
```

### 3.6 运行测试并生成报告

```bash
# 完整测试 + 覆盖率（推荐）
cd d:\20250122\oa\flowengine-reborn\RuoYi-Vue-Plus-5.X

mvn clean test
# 报告位于：target/surefire-reports/

# 生成 Jacoco 覆盖率 HTML 报告
mvn clean test jacoco:report
# 报告位于：各模块 target/site/jacoco/index.html

# 仅测试核心模块
mvn test -pl flowengine-workflow-api,flowengine-application -DfailIfNoTests=false

# 带详细日志运行
mvn test -pl flowengine-application -Dtest=OnlineFormAppServiceImplTest -Dsurefire.useFile=false
```

---

## 四、CI/CD 集成

### 4.1 前端 CI 配置

```yaml
# .github/workflows/test.yml（GitHub Actions 示例）
name: Frontend Tests

on: [push, pull_request]

jobs:
  unit-test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: pnpm/action-setup@v4
        with:
          version: 10
      - uses: actions/setup-node@v4
        with:
          node-version: '20'
          cache: 'pnpm'
      - run: pnpm install
      - run: pnpm test:run
      - run: pnpm test:coverage

  e2e-test:
    runs-on: ubuntu-latest
    needs: unit-test
    steps:
      - uses: actions/checkout@v4
      - uses: pnpm/action-setup@v4
        with:
          version: 10
      - uses: actions/setup-node@v4
        with:
          node-version: '20'
          cache: 'pnpm'
      - run: pnpm install
      - run: pnpm dev &
      - run: npx playwright install --with-deps
      - run: pnpm test:e2e
```

### 4.2 后端 CI 配置

```yaml
# .github/workflows/backend-test.yml
name: Backend Tests

on: [push, pull_request]

jobs:
  test:
    runs-on: ubuntu-latest
    services:
      postgres:
        image: postgres:15
        env:
          POSTGRES_PASSWORD: ${{ secrets.POSTGRES_PASSWORD }}
        options: >-
          --health-cmd pg_isready
          --health-interval 10s
          --health-timeout 5s
          --health-retries 5
        ports:
          - 5432:5432
      redis:
        image: redis:7
        ports:
          - 6379:6379

    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: 'zulu'
          java-version: '25'
      - name: Cache Maven
        uses: actions/cache@v4
        with:
          path: ~/.m2/repository
          key: ${{ runner.os }}-maven-${{ hashFiles('**/pom.xml') }}
      - name: Run tests
        env:
          SPRING_PROFILES_ACTIVE: test
          DB_HOST: localhost
          DB_PASSWORD: ${{ secrets.DB_PASSWORD }}
        run: mvn test
      - name: Upload reports
        uses: actions/upload-artifact@v4
        with:
          name: surefire-reports
          path: '**/target/surefire-reports/*.xml'
```

---

## 五、常见问题排查

### 5.1 前端问题

| 问题 | 原因 | 解决方案 |
|------|------|---------|
| `pnpm: command not found` | 未安装 pnpm | `npm i -g pnpm` |
| `Node version not satisfied` | Node 版本过低 | 升级到 ≥ 20.19.0 |
| E2E 测试超时 | 开发服务器未启动 | 先 `pnpm dev` 再运行 E2E |
| Playwright 找不到元素 | 选择器不准确 | 使用 `npx playwright codegen` 生成选择器 |
| 测试通过但实际失败 | 异步等待不足 | 增加 `waitForLoadingSpinner` 等待 |

### 5.2 后端问题

| 问题 | 原因 | 解决方案 |
|------|------|---------|
| `JDK version mismatch` | JDK 版本过低 | 升级到 JDK 25 LTS |
| 数据库连接失败 | PostgreSQL 未启动 | 启动 PostgreSQL 服务 |
| Mockito 注入失败 | 构造函数依赖未 Mock | 检查 `@Mock` 注解是否覆盖所有依赖 |
| SecurityContext 为空 | 未设置模拟用户 | 在 `@BeforeEach` 中设置 `SecurityContext.setUser()` |
| 覆盖率报告为空 | JaCoCo agent 未加载 | 确保 `jacoco-maven-plugin` 配置正确 |

### 5.3 调试技巧

```bash
# 后端：显示详细测试输出
mvn test -Dtest=XxxTest -Dsurefire.useFile=false

# 后端：调试模式（挂起等待 debugger）
mvn test -Dtest=XxxTest -Dmaven.surefire.debug

# 前端：监听模式 + UI
pnpm test:watch --ui

# 前端：运行单个测试文件并显示输出
pnpm vitest run tests/unit/api/example.test.ts --reporter=verbose
```

---

## 六、测试覆盖率目标

### 6.1 后端覆盖率目标

| 层级 | 行覆盖率 | 方法覆盖率 | 分支覆盖率 |
|------|---------|-----------|-----------|
| Domain 层 | ≥ 80% | ≥ 90% | ≥ 70% |
| Application 层 | ≥ 70% | ≥ 80% | ≥ 60% |
| Infrastructure 层 | ≥ 60% | ≥ 70% | ≥ 50% |

### 6.2 前端覆盖率目标

| 类型 | 分支覆盖率 | 函数覆盖率 |
|------|-----------|-----------|
| 组件测试 | ≥ 60% | ≥ 70% |
| API 测试 | ≥ 70% | ≥ 80% |
| E2E 关键路径 | 100% | - |

---

## 七、联系方式

如有问题，请联系 FlowEngine 开发团队或在 GitLab/Gitea 提交 Issue。

> **文档版本**: v1.0  
> **最后更新**: 2026-04-08
