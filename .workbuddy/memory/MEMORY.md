# oa-service 项目长期约定

## 提交与推送的既定做法

- **docs/ 与 .workbuddy/ 都是纳入版本库的**（`.gitignore` 第 95 行起显式 `!docs/` `!*/docs/`，
  已在库 241 个 docs 文件 + 13 个 .workbuddy 文件）。**不要再按「docs 已被 gitignore」判断**，
  那是旧状态；判断某文件是否入库一律用 `git ls-files --error-unmatch <path>` 实测。
- 改动按性质分组提交，**不要把不同性质的文件塞进一个提交**：安全加固 / 功能修复 /
  重命名 / 工作日志各自独立，便于日后按需 revert 或 cherry-pick。
- 推送前必做两步核对：先 `git fetch origin`，再用 `git ls-remote origin refs/heads/main`
  取远程真值，然后 `git log origin/main..HEAD` 看待推列表 —— 确认下方没有别人的提交垫着再推。
- 推送后 `git show HEAD:<file>` 逐项核实入库内容（钩子可能在提交过程中改文件）。
- 根目录的一次性脚本（`.tag_patch.py` 之类）不入库，留在工作区即可。

## 存量测试失败的基线比对法

- `flowengine-workflow-application`（6 个类）与 `flowengine-workflow-infrastructure`
  （`FlowableEngineServiceCoreTest` / `FlowableEngineServiceWithdrawTest`，共 23 errors）
  **存量就是失败的**，原因是 Mockito 桩未命中（`createTaskQuery()` 返回 null）
  与 `UnnecessaryStubbingException`，与业务改动无关。
- 判断「是否我引入的」的标准做法：`git stash push -- <改动文件>` 取基线跑一遍，
  对比失败类集合与计数是否**完全一致**，一致即存量问题。不要改这些测试来"修绿"。

## 配置写法铁律（用户反复强调，2026-09-26 最终裁决）

- **所有配置项一律「保留默认值 + 支持环境变量覆盖」，即 `${ENV:默认值}` 冒号后的默认值绝不能删。**
  包括 JWT 签名密钥、加密主密钥这类敏感项 —— 用户明确裁决过一次，不要再去"优化"成无默认值。
- 用户理由：默认值只是方便，在意安全的人自己配环境变量即可；删除默认值会给部署方增加前置条件，不划算。
- 推论：这类敏感项的残留风险只能靠**部署规范**兜底（上线检查项强制校验已注入独立强值），不要试图在代码层 fail-fast。
  - 曾按「无默认值 + 启动 fail-fast」改过 JWT 四处 + `SaTokenConfig` 占位串校验，已全部 `git checkout` 回退。
- 可以改的是**算法与写法**，不是默认值：如 ECB → AES-GCM、CORS 通配 → 可配白名单（白名单本身有 localhost 默认值）。
- 改这类配置时注意**多处一致性**：`application.yml` / `application-dev.yml` / `application-prod.yml` / `common-satoken.yml`；
  只改一部分会留下「改了一半」的状态（例如 dev 仍用公开密钥但 Java 侧拒绝启动 → dev 起不来）。

## 代码修改要求

- 只改安全问题，不碰功能；确实会影响功能的要先说明再改。
- 每个文件要么全改要么不改，不留半成品。
- 注释说明「为什么这么写」，不写日期/作者标签。
- 改完用离线 mvn 编译校验：`mvn -o -pl <模块> compile`（全局 Maven 在 `D:\apache-maven-3.9.14`，本地仓 `D:/repositoryRuoYi`）。
  - 报「找不到符号」且符号明明在源码里 → 是本地仓 jar 过期，**先确认符号在源码中存在，再加 `-am`**，不要去改报错的文件（那些文件往往根本没动过）。
  - jar 过期是**逐暴露**的：修好 A 模块后 reactor 继续往下走，才暴露 B 模块也过期（实测 im-api →
    workflow-application → filemanager-application 连中三次）。`-am` 只是绕过、不是修复。
    彻底解法是 `mvn -o install -Dmaven.test.skip=true` 全量刷新本地仓（约 30 分钟），
    之后不带 `-am` 也能编译，对日常开发有长期价值。
  - 改了 `flowengine-common-core` 的公共类后，下游必须先 `install` -common-core，否则解析到旧 jar。
  - `flowengine-server` 单独编译会卡在 `netty-codec-native-quic:${os.detected.classifier}`；
    把 `-Dos.detected.classifier=windows-x86_64` 写进 `MAVEN_OPTS`（写进 mvn 命令行会被拆成非法 lifecycle phase）。
- yml 语法校验：`C:\Users\45113\.workbuddy\binaries\python\envs\default\Scripts\python.exe`（已装 pyyaml）。
- **Maven 输出是 GBK，grep `[ERROR]` 会出乱码**。要拿可读错误得用 Python 读日志解码：
  `open(log,'rb').read().decode('gbk', errors='replace')`。日志路径注意 Git Bash 的 `/tmp`
  在 Python 侧要写 `C:/Users/<user>/AppData/Local/Temp/xxx.log`。
- **「找不到符号」但符号确实在本地仓 jar 里 → 是该模块 `target/classes` 的陈旧增量状态**，
  用 `mvn -o -pl <模块> clean install` 解决。只 install 上游（`-am`）没用，
  因为问题模块自己的旧 class 没被清掉。2026-10-05 在 `flowengine-common-log` 上踩到：
  import 与类名完全对应、最新 jar 里有该类，仍报找不到符号，加 `clean` 即过。
- **bash 里 `mvn` 不在 PATH**，要 `export PATH="/d/apache-maven-3.9.14/bin:$PATH"`。

## 大类拆分的做法：写脚本机械迁移，不要手工复制

拆 2000+ 行的巨型类（`TaskApplicationService` 2863 行 / 76 方法 → 6 个协作类）时，
手工复制必错。写一次性 Python 脚本按大括号配平解析方法边界再机械搬运，
配一个「逐字比对」脚本做验证，比手工改可靠得多。已落地脚本与完整踩坑记录见
`docs/task-service-split-plan.md`。核心要点：

- **方法索引必须带重载序号**。只按 `(方法名, 修饰符)` 建索引，重载会互相覆盖，
  生成出签名完全相同的两份方法（丢参数）。
- **参数名提取按顶层逗号切分**，不能 `split(",")` —— `Map<String, Object> x` 会被切两半。
- **返回值判定要覆盖全限定名**（`java.util.Map<...>`），否则非 void 判定失效、委派方法缺 `return`。
- **常量自动搬运要排除 logger 字段**，它也符合 `private static final X Y = ...` 的正则。
- 拆完必做**逐字比对**（归一化修饰符 + 补跨类调用前缀后应完全相等）+ 编译 + `git show HEAD:<file>` 核实入库。
- `@Transactional` 是方法级的，随方法体一起搬；入口类上要保留一份，
  否则 Controller → 入口这条链的事务边界会丢。
- 拆完要顺手清两类机械迁移残留：① 整段复制的 import（6 个协作者曾各自带同一份
  53 条，md5 完全相同）——写脚本按各文件实际引用裁剪，比手挑可靠；
  ② 日志前缀写死的旧类名（按类名过滤日志会误导）。

## 批量化改造（N+1 → 批量）必须守的三条

2026-10-05 审计自己这次的 N+1 改造时总结出来的，三条都踩过：

1. **入口必须限长**。入参来自前端的逗号分隔串就是攻击面：
   5000 个 msgId × 50 已读人 = 25 万 key 的单次 MGET，能把 Redis 单线程卡住数秒，
   登录态即可触发。
2. **批量命令必须分批**。MGET / SMEMBERS pipeline / SQL IN 都要按批切，
   因为展开后的量级远大于入参个数。
3. **失败绝不能静默降级成「看起来正常的空数据」**。批量化把「逐条失败隔离」换成了
   「整批成功/失败」，此时若 catch 后返回空集合，上层会把「查不到」当成「没有」——
   真实数据还在 Redis 里，日志只有一行 warn。**宁可抛异常让调用方返回失败**。

另：pipeline 里发命令拿不到 template 的 key 编码逻辑，**必须显式用 `getKeySerializer()`**。
用 `getStringSerializer()` 当前能跑对纯属巧合（两者恰好都被设成 StringRedisSerializer），
换个带前缀的 keySerializer 就会静默查不到任何 key。

## 统一响应的既有事实（影响前端判成败，别按直觉写）

- **参数校验失败的实际响应是 HTTP 200 + body `{"code":500,"msg":"..."}`**，不是 4xx。
  `GlobalExceptionHandler.handleMethodArgumentNotValidException` 未标 `@ResponseStatus`，
  HTTP 码沿用默认 200；业务码取 `R.FAIL`，而 `R.FAIL = 500`。
- 推论：前端**不能只按 HTTP 状态码判成败**，否则校验失败会被当成功 → 用户感知为「点了没反应」。
  必须判断 body 的 `code`（200 成功 / 500 失败）。
- `msg` 是全部不合规字段文案用「, 」拼接的结果，不适合逐字段映射到表单项，整体提示。
- 改动任何「返回码」类行为前，先确认这里会不会让既有前端误判。

## 前后端契约核对纪律（2026-10-05 确立）

前端给 `any` 标类型、或新增/改动接口时，**不得照接口名猜返回结构**：

- 依次看 Controller 的 `R.ok(...)` 实参 → Service 方法返回 → 若返回 `Map`，
  必须看方法体里 `result.put(...)` / `Map.of(...)` 的**实际键名**。
  键名与字段名常不一致（如 `findMyShareList` 键是 `list/pageNo/pageSize`，**没有 `total`**）。
- 分页类接口不一定都有 `total`。缺 `total` 的要单独定义返回类型，
  复用带 `total` 的 `PageResult<T>` 会让调用方拿 `undefined` 当总数。
- 写操作返回 `boolean` 的有，但**不是全部**：`fileShareCreate` 返回分享码 `String`。
- 已知不一致的清单见 `oa-web/src/types/api/filemanager.ts` 的注释，那里写了每处口径来源。

## 派生字段的写入纪律（2026-10-05 确立）

`file_floor` / `file_parent_path` 这类**可由父链推导**的字段：

- 写入点**必须调用统一推导方法**（现为 `FileOperationHelper.resolvePlacement`），
  不允许任何 `parentId == null ? 0 : 1` 式的就地硬编码。
  本次就是因为 6 处各自硬编码，任意深度子节点都记成第 1 层，
  连带父目录权限递归在第 2 层失效。
- 改这类字段的**读取方**（排序、权限递归）时，先确认存量数据已回填，
  否则新旧逻辑对不上。回填脚本放 `db/migration/`，**必须先在事务里 ROLLBACK 干跑**。
- 递归 CTE 锚点只用 `NOT EXISTS (有效父节点)` 一个条件。
  **绝不能**再加「id NOT IN (SELECT file_parent_id ...)」这类看似严谨的冗余条件——
  根节点必然被子节点引用，加了会把整棵树排除掉（实测踩过）。
- 递归一律加深度上限兜底成环脏数据，否则环会栈溢出 500。


## 安全加固的决策口径（用户 2026-09-30 授权本人拍板后确立）

- 总原则：**默认不打断现有部署，收紧动作由配置显式开启，风险项在启动日志留痕，残留风险交部署规范兜底。**
- 跨系统契约（签名算法、前端计算的哈希、网关验签）**不能单方面切换**，必须「新增算法 + 开关 + 默认旧值 + 迁移 runbook」。
- 「自造 MAC」（`SHA1(a|b|secret)`、`SHA256(id:secret)`）统一改 HMAC-SHA256；比较改 `MessageDigest.isEqual`。
- 白名单类策略（CORS 等）**不做默认拒绝**——代码层没有安全的通用默认值，一律拒绝会让未登记的部署方整体不可用。
- **复用已有配置项做收紧前，必须先 grep 该配置在所有 profile/yml 里的实际取值**。
  实测踩过：`flowengine.cors.allowed-origins` 在 `application.yml` 里已写死 localhost 白名单，
  让全局 CORS 映射也读它 → 等价于把非本地部署的跨域一次性收紧，属未经评估的线上变更。
- 新增开关统一写成 `${ENV:default}` 并落到 `application.yml`，收紧动作与代码发布解耦。

## 功能级授权的既定口径（2026-09-30 确立，后续照此执行）

- 权限码形态 `{域}:{资源}:{动作}`（全仓 544 个存量码 100% 符合）；动作令牌收敛为
  `list/query/add/edit/remove` + 扩展 `export/download`；`sys_menu.perms` 是 varchar(100)。
- **显式 `@SaCheckPermission` 优先级高于机械派生码**，派生码只补缺口不覆盖——否则存量菜单数据一并失效。
- 豁免（SSO 登录、健康检查）用**编译期注解**声明，不写进配置文件：配置里的路径串会与代码漂移。
- 落地顺序 P0 off → P1 shadow → P2 `/admin/**` 写 → P3 `/admin/**` 全量 → P4 全站；
  开关 `flowengine.authz.derived-mode` 默认 `off`。**P2 是唯一必须人工确认的坎**（非超管角色会立刻 403）。
- 种子 SQL 只建 `sys_menu` 行与超管绑定，**业务角色授权必须逐角色人工确认，禁止脚本批量授予**。
- 生成器：`docs/_gen_authz_codes.py`（可重复执行），产出设计草案 + 种子 SQL。

## 技术事实

- JDK 25、Spring Boot 4；无 nashorn/graaljs 依赖，`JsEvaluator` 的 `getEngineByName("JavaScript")` 返回 null。
- 租户隔离由全局 `TenantLineInnerInterceptor`（flowengine-common-tenant）保证。
- 587 个 Controller 仅 181 个有 `@SaCheckPermission`，功能级授权缺失是历史系统性问题。
- 权限校验链路：`SaInterceptor`（`/**`，只 `checkLogin`）→ `@SaCheckPermission` → `StpUtil.hasPermission`
  → `SaPermissionImpl.getPermissionList` → Sa-Token Session（Redis 时 = 一次 Redis 读，**每次校验都发生**）。
  超管由 `SysPermissionServiceImpl` 直接发 `*:*:*`，所以任何收紧都不影响超管。

## 条件渲染分支的隐藏职责（2026-10-06 踩坑）

**删/改一个 `v-if` 分支前，先确认它除了「显示什么」是否还兼着「什么时候挂载」的职责。**

- 只要下游存在**依赖真实 DOM 尺寸的布局计算**（居中、缩放、fit、测量），挂载时机一变，
  计算输入就跟着变。这类问题**不报错、不进 lint、不进类型检查**，只表现为视觉抖动。
- 实例：删预览页「加载预览中…」时把 `v-if="loading"` 一起删了，画框因此从首帧就挂载；
  而画框尺寸按 `canvasAspect` 算，文档就绪前是默认 16:9、到位后是真实 1.6，画框被拉高，
  居中偏移要等 `loading=false` 才重算 —— 内容早就显示了，画布才整体下移。
  只看「删一行文案」完全看不出问题。
- 判据：改模板条件后，凡是用到了 `clientWidth/clientHeight/getBoundingClientRect` 的计算，
  都要重新走一遍它的取值时序。

## 前端性能排查：量化收益不能只做「假设它不存在」

- 用 `reach(blocked)` 做可达性差集，只回答「假设该模块不存在能省多少」，
  **不回答「能不能让它不存在」**。必须反向 BFS 找出**所有**指向该节点的边，
  否则会高估收益并按错误归因动手（2026-10-06：归因到 `CanvasDom→useCollabSync→auth`，
  改完依赖图纹丝不动，真正的必经路径是 `request → auth`）。
- 判断「是否引入新 ESLint error」：`git show HEAD:<f> | npx eslint --stdin --stdin-filename <f>`
  与当前文件对比 error 条数。注意参数是 **`--stdin-filename`**（写成 `--stdin-filepath`
  会静默不生效、返回 0，造成「零新增」的假象）。
