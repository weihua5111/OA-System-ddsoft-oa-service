<!--
单一来源（single source of truth）：
  1) D:\dev\oa-web\docs\20261006-项目编码规范-定制版.md              —— 代码规范 / 架构 / 性能
  2) D:\dev\oa-web\docs\20261107-AI开发执行规范-问题报告与实现取舍.md  —— 流程 / 报告 / 取舍 / 证据
说明：GitHub Copilot 不支持跨文件 @ 引用，本文件是内嵌摘要。**摘要与主文件冲突时以主文件为准。**
20261003 的 TDD 全文版已归档至 .github/_legacy/，不再生效（强制 TDD 已于 20261013 取消）。
-->

# oa-service 后端开发规则（Copilot 内嵌摘要）

## 一、四条总纲

| 总纲 | 含义 |
| --- | --- |
| **只管增量** | 只约束本次新增 / 修改的代码；存量违规不追溯、不整改、不顺手改 |
| **问题必报** | 发现 bug / 隐患 / 不一致 / 安全问题，**无论是否在本次改动范围内都报告**；改不改由人决定 |
| **证据大于自评** | 「我觉得没问题」不算数，要命令输出、测试结果、实测数据 |
| **没有判定方式的规则不是规则** | 规则必须可被机器或人明确判定 |

## 二、分层与依赖红线

分层靠 **Maven 模块边界**判定，不靠包名。业务模块标准四件套：

```
flowengine-{name}/                聚合 POM（packaging=pom，无 src）
├── flowengine-{name}-domain          聚合根 / 值对象 / 仓储接口 / 领域服务（纯 Java，零框架）
├── flowengine-{name}-infrastructure  PO / Mapper / 仓储实现 / 缓存
├── flowengine-{name}-application     应用服务 / DTO / 用例编排（事务边界）
└── flowengine-{name}-api             Controller + 对外 DTO + 常量 / 异常
```

依赖方向：`domain ← infrastructure ← application ← api`，单向不可逆。

| 规则 | 内容 | 状态 |
| --- | --- | --- |
| R1 / R2 | 领域层不得存在 `Mapper` / `PO` 结尾类型 | 生效 |
| R3 | 领域层禁依赖 `com.baomidou..`（MyBatis-Plus） | 生效 |
| R4 | application 层不得依赖 infrastructure 层 | 生效（分批开灯，见 `...In` / `...InExcept`） |
| R5 | 接口层不得依赖 infrastructure 层 | 生效 |
| R6 | CQRS 查询服务（`@CQRSQueryService`）可依赖 infrastructure | **已定义，测试中被注释，未生效** |

- 规则是否生效，**以测试类里有无调用为准**，不看 `RulesCatalog` 里有无方法；代码是唯一权威：`flowengine-archtest\src\test\java\org\flowengine\arch\RulesCatalog.java`
- 白名单 **17 域**：home / configuration / newscollect / note / notice / formanalysis / oaproject / reservation / okr / crm / carousel / report / vote / workflow / filemanager / community / market
- 扫描前缀写错会扫到空集、规则**假绿**；改白名单必须跑 `ArchScanTargetIntegrityTests`
- 模块结构、标准模板、新模块准入清单：`docs\20260825-模块架构说明书.md`；分层归属例外：`docs\20260725-非标准模块分层归属说明.md`

## 三、后端代码规范

- Controller 只做参数接收 → 转发 → 组装返回，**不写业务规则**
- 应用层编排领域动作、**不含核心业务规则**；只注入 Repository 接口，**出现 `*Mapper` 字段即违规**
- 领域层放业务规则与校验；基础设施层做仓储与外部调用
- 入参校验：手写 `if` + `ServiceException`（存量无 jakarta validation，**不擅自引入 `@Valid`**）
- 事务：`@Transactional(rollbackFor = Exception.class)` **只放应用层 public 方法**，接口 / 领域 / 仓储不写
- 仓储：接口在 domain、实现在 infrastructure；`BaseMapper<T>` + `LambdaQueryWrapper` 方法引用，**零裸 SQL 拼接**；主键雪花 ID
- 新增领域实体禁 `@TableName` / `@TableId` / `@TableField`；Repository 接口禁 `IPage`
- 常量：`private static final` 就地定义，不建常量类；**禁魔法值**，阈值须注释写推导依据
- 异常统一 `ServiceException`；禁裸抛底层异常（捕获后包装再抛）；禁 `System.out.println`，用 `@Slf4j` 的 `log.error(...)`
- 注释格式 `YYYYMMDD-chenweihua`；注释只写「**为什么**」，禁复述代码、禁「AI 生成 / 优化后」
- 新增模块注册 4 处：`flowengine-studio/pom.xml` `<modules>`（用 `../`）、根 pom `<dependencyManagement>`（api→domain→infrastructure→application）、`flowengine-ui/pom.xml`、`flowengine-server/pom.xml`（只引 api + application）
- 数据访问：禁 N+1、禁无 `limit` 全量查询、禁 `SELECT *`、事务内禁远程调用与大循环；新增查询条件必须有索引

## 四、问题报告与解决彻底性

- **报告格式**（五要素）：位置 `文件:行` + 现象 + 根因 + 影响面 + 建议。根因未确认的写「未确认，需进一步排查」，不许糊一个猜测
- **本次改动引入的问题** → 必须彻底解决；**存量既有问题** → 只报告，等确认
- **彻底的判据**：把这段修复删掉，问题是否复现？复现＝只藏了症状
- **禁止的手段**：中转层掩盖不一致、`catch` 吞异常、开关遮罩、mock 掉真实逻辑、`any` 压类型、放宽阈值、改断言迁就实现、只留 `TODO`、「先这样也能跑」
- 无法彻底解决时：明确写「不解决」+ 原因 + 代价，不许塞半成品

## 五、实现取舍

- **极简**：能少写不多写；无明确收益不抽象、不封装工具类、不预留扩展点
- **职责单一**：一个函数一句话说清，且不含「和 / 顺便」；含即拆
- **耦合**：能不耦合就不耦合；必须耦合时收在单一明确接口上；禁隐式全局状态、跨层直连、深层回调互引

## 六、交付证据与自检

- 完成 = **命令 + 真实输出**；必须含统计行（`Tests run: N, Failures: N, Errors: N`）；编译错误不算测试通过
- 禁用措辞：应该、理论上、大概、基本没问题、已修复（无输出支撑时）

每轮末尾原样输出并打勾：

```
□ 只改了任务点名的文件 / 代码段，没碰无关存量
□ 已报告发现的范围外问题（没有则写「无」）
□ 本次引入的问题已彻底解决，并做了反删验证
□ 没有用中转层 / 临时兜底 / 吞异常 / 开关遮罩 / mock 真实逻辑绕过
□ 无法彻底解决的部分已写明「不解决」+ 原因 + 代价
□ 新增代码满足极简、职责单一、耦合合理
□ 编译与自测的真实输出已贴出（含统计行）
□ 不确定处已主动询问，没有用「大概 / 应该」继续写
```

## 七、编译排障（Windows）

1. javac 报错乱码成 `????` → 先 `chcp 65001`，再设 `$env:MAVEN_OPTS = "--enable-native-access=ALL-UNNAMED -Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8"`。**只设 `user.language=en` 无效**（中文报错会被按 ASCII 替换成 `?`）；日志要按 UTF-8 读
2. `mvn -q` 会吞掉 `[ERROR] <文件>:<行>` 明细，排错别加 `-q`
3. 增量编译失败会清空 `target/classes` 只部分重建 → 假报「找不到符号」，看 `.class` 是否生成
4. `-sourcepath` 单文件校验时隐式加载的源文件不过 Lombok → 假报 `variable xxx not initialized`；要让 Lombok 生效须把源文件显式列在命令行
5. 多 AI 并行改同一模块：先看报错文件 mtime，几秒内＝对端正在编辑，等其收敛
