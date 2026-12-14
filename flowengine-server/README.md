# flowengine-server

FlowEngine 的**启动入口模块**（`pom.xml` description：`web 服务管理后台`）。主类是 `org.flowengine.DromaraApplication`，沿用若依（RuoYi）Plus 系的启动类命名。

它承担原 `ruoyi-admin` 的启动角色，但自身**不承载业务逻辑**——主类 Javadoc 写明职责边界：

> Only responsible for Spring Boot startup and platform-level configuration
> Does not carry business logic, not the orchestration center for specific business modules
> Business capabilities should be provided through API modules + AutoConfiguration + conditional configuration

并记录了演进方向：把当前的「显式模块聚合」逐步收敛为「内核启动器 + 模块自动插拔」。

## 规模

- 53 个 main Java 文件（51 class / 2 interface）
- 9 个 `@RestController`、9 个 `@Service`、12 个 `@Component`、6 个 `@Configuration`
- 资源：`application.yml` / `-dev` / `-prod` / `-modules`、`banner.txt`、`i18n/`（3 个 properties）、`ip2region_v4.xdb`、`logback-plus.xml`

## 顶层四个类

| 类 | 作用 |
|---|---|
| `DromaraApplication` | `@SpringBootApplication(scanBasePackages = "org.flowengine")` + `@EnableScheduling`，排除 `MybatisPlusAutoConfiguration`（`SqlSessionFactory` 由 `MybatisPlusConfig` 手工提供，配合 `@MapperScan(nameGenerator)` 解决跨模块同名 Mapper Bean 冲突） |
| `DromaraServletInitializer` | 支持 war 方式部署到 web 容器 |
| `SlowBeanProbe` | `BeanPostProcessor`：容器刷新阶段的初始化进度条 + 单个 Bean 初始化超阈值的慢点打点 |
| `StartupProgressListener` | Spring Boot 生命周期各大阶段的耗时进度输出 |

后两个是为了让 30~100 秒的启动过程不再是「静默空白」——一个管大阶段，一个管阶段内具体哪个 Bean 慢。

## 启动时的端口自清理

`DromaraApplication` 在**非 prod profile** 下会先检查并清理占用端口的进程，再启动容器。

端口解析优先级（从高到低）：

1. 命令行 `--server.port=xxx` 或 `--server.port xxx`
2. 系统属性 `-Dserver.port=xxx`
3. 环境变量 `SERVER_PORT`
4. `application.yml` 里的 `server.port`，支持 `${SERVER_PORT:8083}` 这类占位符
5. 兜底 `8083`

清理按平台分发：Windows 走 `netstat -ano` + `taskkill`，Linux（含容器）走 `/proc` 反查 + `kill`，其余平台按需求约定跳过。**prod profile 不做自清理**——避免应用进程终结同机其它服务。

## 依赖：几乎汇聚全部模块

这是全仓依赖面最宽的模块：

- 全部业务域的 `api` / `application` / `infrastructure`（im、workflow、community、form、oaproject、crm、partner、pm、hr、indicator、dataquery、studio、okr、answer、exam、reservation、super-form、note、notice、avue、carousel、filemanager、home、monitor、configuration、workai、teable 等）
- 21 个 `flowengine-common-*` 子模块
- `flowengine-system`、`flowengine-admin-api`、`flowengine-application`、`flowengine-domain`、`flowengine-infrastructure`、`flowengine-database`
- Flyway（`flyway-core` + `flyway-database-postgresql`）、`spring-boot-admin-starter-client`、APM 链路（`apm-toolkit-logback-1.x` / `apm-toolkit-trace`）、MySQL 与 PostgreSQL 驱动

打包用 `spring-boot-maven-plugin`（可执行 jar）+ `maven-jar-plugin` + `maven-war-plugin`。

## 需要知道的几件事

**很多业务域依赖是「显式声明保证反应堆顺序」加的**，不是重复依赖。`pom.xml` 里有多条这类注释（预约、超级表单、考试等）。删掉它们可能改变构建顺序。

**`logback-plus.xml` 的 `TraceIdConverter` 是按全限定名加载的**，此前只靠 `home-api` / `workflow-application` 传递引入，属隐式依赖——上游一旦调整传递范围，日志链路会在运行期静默失效，因此已显式声明。

**网关实现在 `flowengine-infrastructure`**（`DefaultServiceConfigGateway` 等），不引入该模块会在运行期报 `No qualifying bean of type 'ServiceConfigGateway'`。

**启动成功后打印 AGPL-3.0 版权与许可横幅**（`SPDX-License-Identifier: AGPL-3.0-only`，源码仓库 `https://gitcode.com/chen-weihua/oa-service`）。这是项目许可声明的一部分，改动时需按 AGPL-3.0 第 5 条保留声明。
