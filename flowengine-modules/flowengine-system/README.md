# flowengine-system

FlowEngine 的**系统管理模块**，由若依（RuoYi）官方 `ruoyi-system` 改名而来，包名 `org.flowengine.system.*`。

提供用户、角色、部门、岗位、字典、菜单、租户、客户端、参数配置、OSS、社交登录、通知、操作日志、登录日志等后台基础管理能力。

## 形态：单模块 + 分层包（不是四件套）

这个模块**不是** `api / domain / application / infrastructure` 四件套结构，而是**一个 Maven 模块内按包分层**：

```
org.flowengine.system
├── controller.system    20 个 @RestController —— 系统管理接口
├── controller.monitor    5 个 @RestController —— 监控类接口
├── menu                  菜单域（controller / service / mapper / domain）
├── service              23 个文件 —— 服务接口
├── service.impl         26 个文件 —— 服务实现
├── mapper               24 个文件 —— MyBatis Mapper
├── domain               28 个文件 —— 实体（@TableName）
├── domain.bo            32 个文件 —— 入参对象
├── domain.vo            37 个文件 —— 出参对象
├── config / listener / runner
```

因为不是四件套形态，它**不在** `flowengine-archtest` 的 M1 / M3 四件套域清单内（那两份清单按 `flowengine-<域>-application` 目录名推导归属）。

## 规模

- 216 个 main Java 文件（157 class / 56 interface）
- 26 个 `@RestController`
- 28 个 `@TableName` 实体，对应 28 张 `sys_*` 表
- 28 个 `@Service`
- 24 个资源文件，其中 23 个 MyBatis mapper XML（`src/main/resources/mapper/`）

### 覆盖的表

`sys_user` / `sys_role` / `sys_role_menu` / `sys_role_dept` / `sys_user_role` / `sys_user_post` / `sys_dept` / `sys_post` / `sys_menu` / `sys_menu_extend` / `sys_menu_type` / `sys_menu_type_config` / `sys_dict_type` / `sys_dict_data` / `sys_config` / `sys_client` / `sys_tenant` / `sys_tenant_package` / `sys_notice` / `sys_oss` / `sys_oss_config` / `sys_social` / `sys_logininfor` / `sys_oper_log` / `sys_service_page_config` / `sys_websocket_config` / `sys_wecom_services_config`

## 依赖

依赖 **19 个** `flowengine-common-*` 子模块（core / result / mybatis / translation / oss / log / excel / sms / tenant / security / web / idempotent / sensitive / websocket / sse / satoken / redis），外加测试用的 `spring-boot-starter-test` 与 `mockito-junit-jupiter`。

**不依赖任何业务域模块**——它是业务域的下游。

## 需要知道的几件事

**菜单域的实现是从 `flowengine-admin-api` 迁进来的。** 2026-11-17 起，`sys_menu` / `sys_menu_type` / `sys_menu_extend` / `sys_menu_type_config` 的实现位于本模块的 `org.flowengine.system.menu` 包；`admin-api` 侧只保留 Controller 与业务引用，对外路径不变。

**`@Mapper` 在这个模块里是两种东西，别混。** 10 个带 `@Mapper` 的文件里，3 个是 MapStruct 对象转换器（`domain.bo.SysWebsocketConfigBoToSysWebsocketConfigMapper` 这类），7 个才是 MyBatis Mapper（`mapper\` 与 `menu\mapper\` 下）。`mapper` 包里其余的 Mapper 接口**没有** `@Mapper` 注解，靠 `MapperScannerRegistrar` 注册，继承 `BaseMapperPlus<实体, VO>`。

**测试是为锁定契约加的。** `pom.xml` 里有一条 2026-12-03 的注释：测试依赖用于锁定 `insertDept` 父部门校验契约，防止全表扫描回归。
