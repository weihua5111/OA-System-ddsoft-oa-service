# flowengine-admin-api

FlowEngine 的**管理后台接口模块**，由若依（RuoYi）官方 `ruoyi-admin` 改名而来，包名 `org.flowengine.admin.*`。

`pom.xml` 的 description 记录了来源：`FlowEngine admin module API 20260329-chenweihua-migrated from jeespring-framework`。

## 形态：单模块内的分层包（不是四件套）

**一个 Maven 模块里塞了 7 个顶层包**，`web / application / domain / infrastructure / facade / config / security` 都在同一个 jar 里：

```
org.flowengine.admin
├── web              接口层（112 个 @RestController）
├── application      应用服务 + DTO / VO
├── domain           领域模型、实体、仓储接口
├── infrastructure   MyBatis Mapper、持久化适配器
├── facade           对外门面 DTO
├── config           自动配置、属性绑定、全局异常处理
└── security         设备准入等安全组件
```

这与业务域的 `api / domain / application / infrastructure` 四件套**不是一回事**——四件套是四个独立 Maven 模块，这里是一个模块内的包分层。所以它**不在** `flowengine-archtest` 的 M1 / M3 四件套域清单内。

## 规模

- 815 个 main Java 文件（591 class / 224 interface）
- 112 个 `@RestController`
- 135 个 `@TableName` 实体
- 131 个 `@Mapper`
- 85 个 `@Service`、29 个 `@Component`、3 个 `@Repository`
- 41 个资源文件（业务 / community / meeting 等 mapper XML、`application-example.yml`、`db/recruit.sql`）

### 控制器分布

| 包 | 控制器数 |
|---|---|
| `web.business` | 60 |
| `web.admin` | 21 |
| `web.home` | 9 |
| `web.oa` | 8 |
| `web.recruit` | 4 |
| `web.community` | 3 |
| `web.meeting` | 2 |
| `web.personnel` | 2 |
| `web.portal` / `web.controller` / `web.cqrs` / `config` | 各 1 |

## 依赖：会打穿到多个业务域的 infrastructure

这是本模块最需要注意的一点。它除了依赖 `flowengine-system` 与 6 个 `flowengine-common-*`，还直接依赖：

- `flowengine-application`
- `flowengine-domain`
- `flowengine-infrastructure`
- `flowengine-community-domain` / `flowengine-community-infrastructure`
- `flowengine-workflow-infrastructure`
- `flowengine-cqrs`

即**管理后台的接口层直接引用了多个业务域的持久层**。`flowengine-archtest` 的 M2（跨域围栏）把本模块作为「上帝模块」单独登记守护——它不是四件套域，但同样向别域 infrastructure 打穿。

## 需要知道的几件事

**菜单域的实现已经迁出。** 2026-11-17 起，`sys_menu` / `sys_menu_type` / `sys_menu_extend` / `sys_menu_type_config` 的实现迁到了 `flowengine-system` 的 `org.flowengine.system.menu` 包，本模块只保留 Controller 与业务引用，对外路径不变——`pom.xml` 里为此显式声明了 `flowengine-system` 依赖。

**`fe_app` 一张表被两套领域模型读写。**

- `flowengine-form-api` 的 `AppController`（`/sys/form/app`，11 个端点）是**前端实际在用的主链路**，走 form 域的 `App` 聚合 / `AppPO` / `AppMapper.xml`。
- `web.business.AppController`（`/sys/app`，26 个端点）走本模块的 `AppEntity` + MyBatis-Plus `AppMapper`。前端源码里 `/sys/app/*` 只出现在 `src/config/api-mapping.ts` 的 `APP_API` 常量中，而该常量无人引用；其中 `findSubscriptAppList` / `initApp` / `recentlyUsed` 三个端点是空壳（丢弃入参、只打日志、返回空列表），真实实现在 `/sys/form/app/*`。注意：14 天访问日志中该前缀零请求，但它是该命名空间唯一实现且对外暴露，是否删除需另行确认。

改 `fe_app` 的列需要同时同步四处：`admin.domain.model.business.entity.AppEntity`、`form.domain.model.aggregate.App`、`infrastructure.form.persistence.AppPO`、form 的 `AppMapper.xml`（`Base_Column_List`）。

**本包曾有的两个死代码控制器已于 2026-12-10 删除**：`web.admin.AppController`（类级 `/fe/sys/app` + 方法级 `/sys/app/*` 拼出的实际全路径是 `/fe/sys/app/sys/app/*`，路径写错、前后端零引用）与 `web.admin.AppQuicklyController`（`/sys/appQuickly`，三个端点均为空壳，前端实际用 `/sys/form/appQuickly/*`）。删除依据：`access.2026-11-26` ~ `12-10` 共 14 个访问日志中这两个前缀零请求，而对照组 `/sys/form/app` 同期命中 552 次。删除时已同步收紧两处基线——`scripts/arch/duplicate-simple-name-baseline.txt` 的 `AppQuicklyController` 条目、`scripts/security/auth-baseline.json` 的 8 条条目（total 1650 → 1642）。

**同名 DTO 多数不是副本。** `EmployeeDTO` / `WageDTO`（`web.personnel` vs `facade.dto`）与 `PanelItemDTO`（`application.oa.project.dto` vs `application.home.dto`）两两**零字段重叠**，是同名不同职责（保存包装 vs 扁平读模型、项目面板项 vs 栅格布局项），改字段不会互相影响。唯一真正重叠的是 `EmployeeQueryDTO`：两边共有 `keyword` / `departmentId` / `onJobStatus` / `userType`，但分页字段名与默认值不同（`pageNum` / `pageSize` 默认 10 vs `pageNo` / `pageSize` 默认 20）。

**仍保留 `spring-boot-starter-security` 依赖**，与 `common-satoken` 并存，属混合鉴权状态。
