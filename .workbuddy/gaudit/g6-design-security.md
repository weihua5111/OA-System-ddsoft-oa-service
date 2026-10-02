# G6 design/安全修复/权限码审计发现

> 审计对象：`D:\dev\oa-service`（Maven 多模块），四维只读审计（bug / perf / minimal / enterprise），未修改任何文件。
> 范围：A) design meta 模式与软删权限（09-13~09-16 提交链）；B) Semgrep 安全修复链（09-26~09-30 九批）当前文件状态；C) 功能级授权权限码文档/脚本/SQL 一致性。
> 审计方式：全部结论基于实际读码（含关键路径重读定性）；重点验证了「修复是否真正堵住 + 是否被调用处绕过」。

---

## 一、总体结论（先看这里）

1. **B 区大部分 Semgrep 修复在主链路上是收口的**：`FeFileManagerController.downloadFile`（用 `resolveWithinRoot` 收口）、`OfficePreviewController.downloadConvertedFile`、`LocalOssUploadServiceImpl.upload/delete/exists`、`FileStorageUtils.getBasePath`（拒绝 `user.dir`）、`RepeatSubmitAspect`（MD5→SHA-256）、`StepSettingEtagCalculator`（HexFormat）、`WhitelistUtils`（Locale.ROOT 归一化）、`SearchHistoryMapper` / `GlobalSearchApplicationService`（全部参数化）均验证无绕过。**残余问题（P1/P2）集中在**：`MenuCompatController.verify` 恒真 + 全片无功能级权限码（P1）、`DesignMenuController.saveDesignPage` 越权覆盖（P1 在 A 区）、`OfficeFileDownloadController` token 死代码与未配置根时的残余读取面（P2）、分片上传链整体绕过校验（P2）。
2. **路径穿越面确认**：`FileSecurityValidator.containsDangerousChars` 检查 `..`、`\0`、`%2f` 等，但**不检查原始 `/` 与 `\`** → `FeFileManagerController.uploadFile`/分片链的扩展名（suffix）可含路径分隔符，形成"根内任意嵌套目录/文件落位"面（出不了根，P2）。
3. **C 区一致性核对通过**：127 条权限码 = 草案 127 个唯一码（`9701~9827` 连续无缺号、perms 无重复、双重 NOT EXISTS 守卫、超管 role_id=1 绑定），`_gen_authz_codes.py` 的硬编码章节边界（35/209/211/381）与缺口清单实测行号**精确一致**（写 171 = 38..209、只读 168 = 214..381，合计 339）。未发现统计口径漂移。
4. **授权改造尚未落地**：`DerivedPermissionResolver` / `DerivedPermissionInterceptor` / `@PublicEndpoint` 只存在于草案，3352 个无鉴权端点仍处"默认允许"状态（草案已显式声明默认 off，属进度风险而非缺陷）。

---

## 二、A) design meta 模式与软删权限

### G6-1 | P1 | bug
- **文件**：`flowengine-server/src/main/java/org/flowengine/web/controller/DesignMenuController.java:50-92`（关键行 62、74、88）
- **描述**：`saveDesignPage` 兼容接口（`@PostMapping("/saveDesignPage")`）**无归属校验**：`pageMapper.selectById(pageId)` 只要命中行就进 `updateById(page)` 分支（L88），而 L74 强制 `page.setUserId(LoginHelper.getUserId())`。攻击者拿到任意他人 pageId 即可**覆盖对方页面内容并同时把归属（userId）改写为自己**，形成"内容破坏 + 归属窃取"。对比同文件 `getDesignPage` L111 有 `userId.equals(page.getUserId())` 归属校验，此写路径明显漏配。
- **建议**：走 updateById 前先校验 `existPage.getUserId()` 等于当前登录用户（或管理员）；不满足直接返回失败，且不参与 userId 覆写。

### G6-2 | P2 | bug
- **文件**：`flowengine-server/src/main/java/org/flowengine/web/controller/DesignMenuController.java:122-167`（savePageVersion L124、getPageVersionList L149、deletePageVersion L165）
- **描述**：版本三接口均无页面归属校验：`savePageVersion` 可给任意 pageId 写入版本快照；`getPageVersionList`（L157 `selectList` 后 `BeanUtil.copyToList` 到 VO）会把他人页面版本 **payload（设计源数据）** 直接泄露；`deletePageVersion` 按 `remoteId` 无条件删除他人版本。三者构成"读越权 + 写污染 + 删越权"链路。
- **建议**：版本操作前先经 `sys_design_page.user_id` 断言归属（与 G6-1 同一校验封装复用）；VO 层面建议对 payload 做脱敏或仅管理员可见。

### G6-3 | P2 | bug
- **文件**：`flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/SysDesignPageServiceImpl.java:45-60`
- **描述**：system 模块实现 `save`（L45）/`getById`（L57）均无归属校验，仅 `deleteById`（L66）有 createBy 校验。即新链路中"保存更新他人页面、读取他人页面"均可完成，权限边界不一致。
- **建议**：`save` 分支区分 insert/update，update 前断言 `create_by == 当前用户`；`getById` 至少对非管理员断言归属后返回。

### G6-4 | P2 | bug
- **文件**：`flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/SysDesignWorkspaceServiceImpl.java:69-75`
- **描述**：`getByUserId(Long userId)` 接受任意 userId 查询工作区（`wrapper.eq(userId)`），Controller 层若未强制"仅查自己"即可横向越权查看他人工作区数据（含 workspace 级配置）。
- **建议**：确认调用方（Controller）是否传入 `LoginHelper.getUserId()`；若为通用查询，改为内部固定取当前用户，或对 userId ≠ 当前用户且非管理员直接拒绝。

### G6-5 | P3 | bug
- **文件**：`flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/helper/DesignPageDeleteAuth.java`（resolveCreatorId 为 null 分支）
- **描述**：`resolveCreatorId` 解析不到创建者（旧数据/脏数据）时返回 true，即**软删权限校验对归属未知的页面直接放行**。注释表明为兼容旧数据的有意行为，但"删除他人旧页面"的横向越权面仍在（仅影响历史数据）。
- **建议**：保持兼容的同时记录审计日志；配置开关（如 `design.delete-old-data-auth=deny`）供安全部署收紧。

### G6-6 | P3 | minimal
- **文件**：`flowengine-common/flowengine-common-core/src/main/java/org/flowengine/common/core/service/impl/SysDesignPageServiceImpl.java`（common-core 同名类）
- **描述**：common-core 下的同名 `SysDesignPageServiceImpl` 是**未注册 `@Service` 的编译存根**（方法返回 null/0/空），与 system 模块完整实现并存。后续维护者若按包名/接口名误注入此存根，会静默得到空实现。
- **建议**：删除存根文件，或改为 `@Deprecated` + 抛 `UnsupportedOperationException` 并加注释指向真实实现。

### A 区未发现问题（正面确认）
- `DesignSystemController`（959 行）：meta 模式（L103/122-138）、软删过滤（L112）、首包补 workspace templateIndex 顶层页 objects（L239-265）、full 模式并行加载（L142-146）、`saveDesignData` 软删双保险（L661-685）、UPDATE 保留 DB 侧 createBy/createTime/userId（L741-749）、`objectsLoaded=false` 不覆盖存量（L598/L750-762）——以上均为期望行为，与"软删 + meta 模式"语义一致，**未发现新问题**。

---

## 三、B) Semgrep 安全修复链（当前文件状态）

### G6-7 | P2 | bug
- **文件**：`flowengine-filemanager-api/src/main/java/org/flowengine/filemanager/web/filemanager/FeFileManagerController.java:233-236, 849-854` + `flowengine-common/flowengine-common-core/src/main/java/org/flowengine/common/core/security/FileSecurityValidator.java:712-730`
- **描述**：**修复链的封装漏口**。`FileSecurityValidator.validate` 的 `containsDangerousChars` 检查 `..`、`\0`、`%2e%2e`、`%2f`，但**不检查原始 `/` 与 `\`**。`extractSuffix`（L849-854）取 `lastIndexOf(".")+1` 后的子串，文件名如 `a.sh/b` 得到 suffix=`sh/b`（含 `/`），拼接 `savedName = UUID + "." + suffix`（L234）后 `transferTo(Paths.get(savePath))`（L236）会在上传根内**创建 `uuid.sh/` 子目录并把文件写入非预期位置**（Windows 下 `\` 同理）。`..` 被拦故出不了根，但 root 内任意嵌套目录 + 非预期落位成立，且与 `downloadFile` 的 `resolveWithinRoot` 收口不一致（save 未收口）。
- **建议**：在 validate 中把 `/`、`\` 加入危险字符集（或对 suffix 做 `Paths.get(suffix).getFileName()` 归一 + 拒绝含分隔符）；uploadFile 的 suffix 直接交由 `FileSecurityValidator` 的路径收口函数校验后再拼接。

### G6-8 | P2 | enterprise / minimal
- **文件**：`flowengine-common/flowengine-common-web/src/main/java/org/flowengine/common/web/config/ResourcesConfig.java:62-88` + `flowengine-server/src/main/java/org/flowengine/admin/web/config/CorsSecurityConfig.java:42-60` + `SecurityHeaderFilter.java`（flowengine-admin）
- **描述**：CORS 存在**两套独立实现**：`ResourcesConfig.corsFilter`（Servlet Filter，读环境变量 `CORS_ORIGINS` 优先、yml 兜底，默认 `http://localhost:5173,https://localhost:5173,http://127.0.0.1:5173`）与 `CorsSecurityConfig.addCorsMappings`（MVC 层，读 yml，默认空 → `allowedOriginPatterns("*")` + `allowCredentials(true)`）。yml `flowengine.cors.allowed-origins` 已配 5 个默认 origin，两套实现实际都走白名单（故原先"空白名单全开"不触发，降为配置一致性风险）；但**默认值不同、环境变量语义不同（CORS_ORIGINS 只被 Filter 读）、双实例叠加处理**，未来改一处漏一处的回归风险高；`SecurityHeaderFilter` 的"空名单=拒绝"语义还与 CorsSecurityConfig"空名单=全开"**相反**。
- **建议**：合并为单一配置源（推荐 Filter 层唯一化，MVC 层删除或委托同一 Properties）；统一空名单语义（安全默认=拒绝）；CORS 与安全头配置同文档、同默认值校验。

### G6-9 | P3 | bug
- **文件**：`flowengine-common/flowengine-common-core/src/main/java/org/flowengine/common/core/xss/WhitelistUtils.java:45-76`
- **描述**：`createRichTextPolicy`/`createNormalPolicy` 允许 `a[href]`、`img[src]`（L53-55、L73-74），但**从未调用 `allowUrlProtocols(...)`** → OWASP 默认策略只放行相对 URL，`http://`/`https://`/`javascript:` 等带 scheme 的 URL **全部被移除**：安全上挡住了 script 协议（好），但富文本**合法外链与图片全部失效**（功能回退，与"白名单"注释预期不符）。另：`style` 属性值不过滤（CSS 注入/钓鱼样式面，P3）；`createWhitelist` 中 `data-*` 被显式跳过（L36），想支持的数据属性实际不支持。
- **建议**：对 `a[href]`/`img[src]` 显式 `allowUrlProtocols("http","https","mailto")`；style 若无需保留建议从白名单移除或接入 CSS 消毒。

### G6-10 | P2 | bug
- **文件**：`flowengine-common/flowengine-common-encrypt/src/main/java/org/flowengine/common/encrypt/wrapper/DecryptRequestBodyWrapper.java`（isFinished / setReadListener 实现）
- **描述**：请求体解密包装器 `isFinished()` 恒返回 false、`setReadListener` 空实现，违反 `ServletInputStream` 契约：任何依赖异步读或 `isFinished` 判断的消费者（大 body、异步 servlet、部分框架）会卡死或行为异常；且 header 缺失/非法时在构造阶段抛异常 → 解密开启时可被构造 500（DoS 面）。`getContentType` 恒返回 `application/json` 覆盖原类型（编码/媒体类型失真，P3 附注）。该文件属 09-26~09-30 加密链补件，为**新引入**问题的候选。
- **建议**：正确实现 `isFinished`（基于内部 buffer 状态）与 `setReadListener`（桥接到阻塞读），或对超限/非法输入返回 4xx 而非构造异常；`getContentType` 透传原 header。

### G6-11 | P3 | enterprise
- **文件**：`flowengine-common/flowengine-common-encrypt/.../EncryptUtils.java`、`ApiEncrypt.java`
- **描述**：加密工具 RSA 未用 OAEP padding（PKCS#1 v1.5 存在 Bleichenbacher 面）、AES 无 KDF（密钥直接作为 AES key）；`@ApiEncrypt` 仅 `@Target(METHOD)` 不支持类级声明。属加密链健壮性弱项，非本轮修复引入，但位于修复链范围内。
- **建议**：RSA 换 `Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding")`；AES key 经 PBKDF2 派生；注解支持 TYPE。

### G6-12 | P3 | minimal / bug
- **文件**：`FeFileManagerController.java:851, 857`、`flowengine-filemanager-api/.../FileOperationController.java:86-88`
- **描述**：`extractSuffix` 与 `guessFileType` 的 `toLowerCase()` 无 `Locale.ROOT`（土耳其 locale 下扩展名匹配/白名单判定偏移，属 Semgrep 同类问题未清干净，与 `FileSecurityValidator` 已用 Locale.ROOT 不一致）。
- **建议**：统一加 `Locale.ROOT`。

### G6-13 | P2 | bug
- **文件**：`flowengine-filemanager-api/.../FeFileManagerController.java:126-128`（getFileDetail）
- **描述**：`getFileDetail` 按文件 ID/路径查询详情无归属校验，可枚举获取他人文件元信息（含 filePath、fileHref 等）。
- **建议**：查询时以 `(id, createBy=当前用户)` 为条件，或服务层校验归属。

### G6-14 | P3 | perf
- **文件**：`flowengine-filemanager-web/.../ChunkedUploadController.java:32-33`
- **描述**：`static ConcurrentHashMap<String, ...>` 记录分片上传进度**无过期清理**（Redis 有 24h TTL，但该 map 永不清除）→ 长驻内存持续增长。
- **建议**：改用 Caffeine 带 expireAfterWrite，或复用 Redis 作为唯一状态源。

### G6-15 | P2 | bug
- **文件**：`flowengine-filemanager-web/.../ChunkedUploadController.java:230-233`
- **描述**：先 `remove(key)` 再 `getOrDefault(key, 0L)` → **uploadTime 恒为 0**，导致基于 uploadTime 的合并/续传/限速判断全部失效（正确性错误，注册时间语义丢失）。
- **建议**：改为 `Map.Entry` 先取值再 remove，或先 get 后 remove。

### G6-16 | P2 | bug
- **文件**：`flowengine-filemanager-application/.../FeSliceUploadService.java:48, 162-222, 233-351`、`ChunkedUploadController.java`、`FeFileSliceUploadController.java`
- **描述**：分片上传链**整体绕过 FileSecurityValidator**：`mergeSlices`（L233-351）合并后仅用 `extName(fileName)` 取扩展名拼 `finalPath`（L264-278），无类型/内容/magic 校验 → 伪装扩展名与恶意内容可直接落地；L296-304 明确"不再计算真实 MD5，直接用前端 fileMd5"，仅检查 `contains("_")` → 完整性校验形同虚设；`uploadSlice`（L162-222）`sliceIndex` 无范围/权力校验，可写任意 `slice_N` 文件与无限追加（磁盘填充面，合并时 `size != totalSlices` 才拒绝）；`SLICE_UPLOAD_DIR`/`finalDir` 硬编码 `/tmp/flowengine/...`（L48/L264，Windows 下解析到当前盘符 `\tmp`，与统一上传根脱节）。
- **建议**：merge 后对最终文件执行一次 `FileSecurityValidator.validate`（路径经 resolveWithinRoot）；恢复服务端真实 MD5 校验（或至少校验分片哈希聚合）；sliceIndex 限制 `0<=i<totalSlices` 且每个 slice 大小上限；目录改由 `FileStorageUtils.getBasePath()` 派生。

### G6-17 | P3 | bug
- **文件**：`FeSliceUploadService.java:375-390`（cancelUpload）
- **描述**：`cancelUpload(uploadId)` 无归属校验 → 枚举 uploadId 即可取消/清理**他人**上传上下文与分片（可用性攻击面，Redis TTL 缓解有限）。
- **建议**：Redis 上下文记录 userId，cancel 时比对；或 uploadId 增加签名/随机熵增强。

### G6-18 | P2 | minimal
- **文件**：`flowengine-filemanager-api/.../FileOperationController.java`（全 287 行）vs `FeFileManagerController.java`
- **描述**：`FileOperationController` 与 `FeFileManagerController` **完全重复**实现（上传/回收/删除/下载逻辑双份）。后续安全修复必须双处同步，本轮已见不一致苗头（如 Locale.ROOT 一处修复一处未修），回归风险高。
- **建议**：收敛为单一 Controller + Service 复用，旧路径仅做转发/兼容。

### G6-19 | P2 | bug
- **文件**：`flowengine-filemanager-api/src/main/java/org/flowengine/filemanager/web/office/OfficeFileDownloadController.java:55`
- **描述**：**死代码导致 token 校验形同虚设**：`String token = onlyOfficeUtil.isTokenEnabled() ? null : null;` 两个分支返回值相同（恒 null），token 校验分支未实现。若部署方把 `isTokenEnabled()` 打开并依赖下载票据鉴权，则任何带/不带 token 的请求行为一致，票据校验完全未生效。
- **建议**：实现真实分支（从 Header 取 token 解析 + 与文件归属比对）；若该开关恒关闭，删除死代码并补 `@SaCheckLogin` 注解。

### G6-20 | P2 | bug
- **文件**：`flowengine-filemanager-api/src/main/java/org/flowengine/filemanager/web/office/OfficeFileDownloadController.java:142-164`（sanitizeFilePath，09-26 加固）
- **描述**：加固后**主穿越面已收口**（L154-158 拒绝绝对路径、含 `..`、含 `\`、以 `/` 开头；配置根时走 `resolveWithinRoot` 归一化）。但残余两点：① **未配置 `fileBasePath` 时放行"CWD 直接子文件"**（单层相对文件名，如 `application.yml`、某密钥文件恰在进程 CWD 下即可被读）；② Windows 语义下 **drive-relative 路径 `C:foo` 的 `Paths.get().isAbsolute()` 返回 false**（不是绝对路径），可绕过 L154 的绝对路径拒绝，按盘符当前目录解析——典型 Windows 绕过面未封堵。download/info（L46/99）无 `@SaCheckLogin` 注解（不在已知 `security.excludes` 中，默认受全局 SaInterceptor 登录保护，但无功能级授权）。
- **建议**：`fileBasePath` 启动时必填校验（缺失即 fail-fast）；相对路径统一走 `resolveWithinRoot`（无论是否配置根）；对文件名声明树的 `\`/`/`/drive-letter 前缀整体拒绝。

### G6-21 | P2 | bug
- **文件**：`flowengine-filemanager-application/.../office/OfficeConversionService.java:393-430, 435-459`
- **描述**：`callConversionApi`（L403-406）把用户可控 `fileUrl` **原样** POST 给 OnlyOffice 服务器 → 可通过 OnlyOffice 探测内网/云元数据（SSRF 代理面，执行点在 OnlyOffice 侧的下载行为）；`callThumbnailApi`（L442-444）把 `fileUrl` **不做 URL 编码**直接拼入 query（注入额外参数/破坏 URL 语义）且同样构成 SSRF 传递面。配合 `OfficePreviewController.convert/generateThumbnail` 的 fileUrl 直接来自请求参数（调用处无校验），面真实存在。
- **建议**：fileUrl 仅允许站内 `/fe/...download` 白名单前缀（相对路径），限制协议为 http/https、拒绝内网/环回网段（SSRF 黑名单+白名单双保险）；query 拼接受 `URLEncoder.encode`。

### G6-22 | P3 | bug
- **文件**：`OfficeConversionService.java:276-288`
- **描述**：`downloadConvertedFile` 用 `restTemplate.getForObject(convertedFileUrl)` 拉取 OnlyOffice 返回的 URL 并透传字节流——该 URL 来自外部响应（Redis 缓存），若 OnlyOffice 被攻破或返回内网 URL，本服务成为拉取端。
- **建议**：对 convertedFileUrl 做与 G6-21 相同的协议/网段限制；或改为 OnlyOffice 落盘本地后按本地文件读取。

### G6-23 | P3 | bug
- **文件**：`flowengine-common/.../idempotent/aspectj/RepeatSubmitAspect.java`（L~60-90 序列化区）
- **描述**：重复提交指纹基于 JSON 序列化（SHA-256 已修 ✓），但**字段顺序/空格差异可绕过**（同一请求体 `{"a":1,"b":2}` vs `{"b":2,"a":1}` 指纹不同），规范请求下不触发但可被刻意构造双写。
- **建议**：签名前对 key 排序 + 精简空白（或基于规范化 map 序列化）。

### G6-24 | P2 | perf / enterprise
- **文件**：`flowengine-common/.../sse/core/SseEmitterManager.java`（USER_TOKEN_EMITTERS 区，maskToken ✓）
- **描述**：`USER_TOKEN_EMITTERS` 以 token 为 key 无**连接数上限**与每用户配额：登录态可被复用的场景下可无限建立 SSE 连接（内存/线程耗尽面）。
- **建议**：每用户连接配额 + 全局上限；重连前先 close 旧 emitter。

### G6-25 | P3 | enterprise
- **文件**：`flowengine-admin/.../SecurityHeaderFilter.java`（L~40-80）
- **描述**：安全响应头（X-Frame-Options/CSP/Referrer-Policy 等）**仅对 ws/sse 路径设置**，普通 HTTP API/页面响应无任何安全头。
- **建议**：默认对全路径设头，ws/sse 额外放宽 connect-src。

### G6-26 | P1 | bug
- **文件**：`flowengine-admin/flowengine-admin-api/.../MenuCompatController.java:1264-1277`
- **描述**：`verify/pwd` 校验逻辑**恒返回 `verified=true`**（未实现真实校验，仅按链路返回成功）→ 菜单密码/二次确认形同虚设，任何人"通过"验证后进入受保护操作。
- **建议**：实现与服务端存储值（或配置）的真实比对；移除恒真分支并补单测。

### G6-27 | P1 | enterprise
- **文件**：`flowengine-admin/flowengine-admin-api/.../MenuCompatController.java`（1903 行，全部接口）
- **描述**：该兼容控制器全部接口仅 `@SaCheckLogin`、**无任何功能级权限码**（`@SaCheckPermission` 缺失），属草案"3352 无鉴权"端点集合的一部分（默认允许模型）；其中 `/fe/admin/sys/menu/...` 覆盖面大（菜单/权限数据结构），一旦被低权角色访问即越权。
- **建议**：按 C 区草案排期优先为写操作补权限码（`system:menuCompat:*`），或至少对接口按"仅超管"收紧。

### G6-28 | P2 | bug
- **文件**：`MenuCompatController.java`（copyAddMenuType 区、escapeSql 使用区）
- **描述**：`copyAddMenuType` 相关 SQL 拼接中 `escapeSql` 使用**不一致**（部分参数转义、部分未转义），`is_frame` 等 DB 值（来自已有菜单数据）未过 `escapeSql` → 拼入动态 SQL 时存在注入/语义污染风险（需结合该处 SQL 组装方式的真实可达路径确认，风险定级 P2/P3 区间，此处按 P2 记录并要求复核）。
- **建议**：统一走参数化；确需拼接的常量改用白名单映射。

### G6-29 | P3 | enterprise
- **文件**：`flowengine-admin/.../SysIconController.java:110-133`（getIconImage）
- **描述**：`getIconImage` 无 `@SaCheckPermission`（仅登录），横向信息面小（图标文件），但路径已收口 ✓（不构成穿越）。
- **建议**：按草案归入只读端点权限码或保持豁免并注释理由。

### G6-30 | P2 | enterprise
- **文件**：`flowengine-admin/.../OssAccessUrlServiceImpl.java`（DEFAULT_SECRET 区、buildTemporaryUrl 区）
- **描述**：OSS 访问签名存在**硬编码默认密钥**（`flowengine-default-oss-secret`，代码内打告警但仍可用）；`buildTemporaryUrl` 的 `exp` 参数未做空格/URL 编码（签名参数字符集不稳定）；启用 `legacy-sha1` 默认（跨系统契约，注释说明网关未升级前不能切，属受约束的契约权衡而非缺陷，但仍是弱算法默认）。`ThreadLocal<Mac>` 复用 ✓（修复本身正确）。
- **建议**：默认密钥改为空白名（缺失即拒签并显式报错）；exp 统一 URL-encode；制定 hmac-sha256 切换时间表。

### G6-31 | P3 | bug
- **文件**：`flowengine-common/.../database/SqlValidator.java`（434 行）
- **描述**：黑名单类校验存在**漏检/误杀**：`\u0000` 截断符未处理；部分危险函数（如 `information_schema` 探测、`LOAD_FILE`、DDL 变体）未覆盖；另一方面部分合法 SQL 被误拒。黑名单模型本身属弱防护，无法保证完备。
- **建议**：SQL 白名单（仅允许 SELECT 形态）+ 参数化为主；黑名单仅作纵深防御并审计日志。

### G6-32 | P3 | bug
- **文件**：`flowengine-common/.../database/WhitelistChecker.java:265 附近`
- **描述**：`FROM\s+([\w.]+)(?:\s|,)` 的**行尾表名**匹配不到（`FROM tbl` 后面无空白/逗号 → 捕获失败）→ 合法单表查询被拒绝或漏检，与 SqlValidator 语义不一致。
- **建议**：正则改为 `(?:\s|,|$)` 并加多行测试。

### G6-33 | P3 | minimal
- **文件**：`flowengine-workflow-application/.../workflow/service/impl/WorkflowLogServiceImpl.java`（@Value logPath 区）
- **描述**：`@Value` 注入的 `logPath` 字段**从未使用**（实际走 `System.getProperty`/`LOG_PATH` 的 `getLogDirectory`）→ 死配置字段，运维按 yml 配 logPath 会"不生效"。
- **建议**：删除死字段，或让 `getLogDirectory` 真正消费该配置并统一来源。

### G6-34 | P3 | enterprise / perf
- **文件**：`WorkflowLogServiceImpl.java`（getLogStatus/getLogConfig/readLogFileAsync 区）
- **描述**：`getLogStatus`/`getLogConfig` 等接口响应**包含服务器绝对路径**（信息面）；`readLogFileAsync` 对 >5MB 日志走**公共 ForkJoinPool**（与全局异步任务争抢线程，大日志并发可拖慢整个应用）。
- **建议**：对外响应剥离绝对路径；超大日志改专用有界线程池 + 截断读取。

### G6-35 | P2 | bug
- **文件**：`flowengine-workflow-application/.../StepFormDataSourceService.java:161-178`（queryApiData）
- **描述**：`queryApiData` 直接 `HttpUtil.get(apiUrl, params, 5000)`——`apiUrl` 来自 **DB（sourceValue 配置）**，无 SSRF 防护（协议不限、内网/环回/元数据网段不限），5s 超时仅是缓解。配置该数据源的用户可借此探测内网。
- **建议**：apiUrl 仅允许 http/https + 拒绝环回/私网/元数据网段 + 可选域名白名单；响应体大小上限。

### G6-36 | P3 | enterprise
- **文件**：`flowengine-workflow-application/.../stepsetting/StepSettingEtagCalculator.java:20` + `docs/step-setting-v3-ddl.sql:18`
- **描述**：注释宣称"**DB 触发器更新 update_time**"，实际 DDL 仅 `update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP`（无触发器/无 `ON UPDATE`）→ **etag 正确性完全依赖 service 层 update 时显式 set updateTime**，若某条更新路径未赋值，etag 不随内容变化（缓存/并发失效判断永真永假）。HexFormat 修复本身 ✓。
- **建议**：DDL 增加触发器或 `ON UPDATE CURRENT_TIMESTAMP`；或 service 层统一 `MetaObjectHandler` 填充并补测试。

### G6-37 | P3 | perf / minimal
- **文件**：`flowengine-workflow-*.../OpinionFrontendConverter.java`（userProfileCache 区、@Deprecated 区）
- **描述**：`userProfileCache` 为**无界 HashMap 且 key 含 opinionId**（每条意见一个缓存项）→ 几乎不命中（同 opinionId 只查一次）但内存随意见量线性膨胀；另有 `@Deprecated` 静态方法（死代码）。
- **建议**：移除该缓存或在 service 层按 userId 缓存并限制容量/TTL；清理死代码。

### G6-38 | P3 | bug
- **文件**：`flowengine-filemanager-*.../FileExcelController.java`（UPLOAD_DIR/TEMP_ROOT/downloadExcel 区）
- **描述**：`UPLOAD_DIR="/tmp/flowengine/file/"` 与 `TEMP_ROOT` **硬编码 /tmp**（Windows 解析到当前盘符、与统一上传根不一致）；`downloadExcel` 仅允许 `UPLOAD_DIR` 根下读取，而 `exportExcel` 产物路径另算 → **导出的文件下载 404**（路径口径不一致）。
- **建议**：路径统一由 `FileStorageUtils.getBasePath()` 派生；download/export 共用同一路径辅助函数。

### G6-39 | P2 | enterprise
- **文件**：`flowengine-server/src/main/resources/application.yml`（api-decrypt 区）
- **描述**：`api-decrypt.enabled` **默认 true**，且内置**硬编码演示 RSA 密钥对**（注释仅警告"生产替换"）→ 默认部署即启用加密但密钥人人可知（网关可解密任何流量），加密形同虚设且给运维"已加密"错觉。`springdoc.api-docs.enabled` 默认 true（API 文档面）、`websocket.allowedOrigins: '*'`、`flowengine.im.websocket.allowed-origin-patterns: "*"` 为同批默认宽配置。
- **建议**：`api-decrypt.enabled` 默认 false 或要求密钥从环境变量注入（缺失即启动失败）；API 文档默认关或绑定内网；WebSocket origin 白名单化。

### G6-40 | P2 | enterprise
- **文件**：`application.yml`（security.excludes 区）
- **描述**：`security.excludes` 将 `/im/**`、`/form/**`、`/cms/**`、`/note/**`、`/attendance/**`、`/home/**`、`/report/**`、`/library/**` 等**整业务前缀免登录**；`xss.excludeUrls` 大量豁免（`/formdesign/**`、`/workflow/step/*opinion*` 等）。免登录范围与 C 区草案"3352 无鉴权"统计互相对得上（属同一模型），但对公众化部署属高风险默认。
- **建议**：免登录清单按最小必须收敛（保留登录/健康/静态资源）；xss 豁免路径逐个复核必要性并留痕。

### G6-41 | P2 | enterprise
- **文件**：`application.yml`（oss.access-secret / Redis 密码 / sa-token jwt-secret-key 区）
- **描述**：`oss.access-secret` 默认 `flowengine-default-oss-secret`、Redis 密码默认 `1258zaq`、sa-token JWT 默认 32+ 字符开发密钥——均为**可预测默认凭据**（sa-token 支持环境变量注入，较优；OSS/Redis 仅 yml 默认）。Semgrep 链对"密钥管理"维度完成度不足。
- **建议**：三个默认值改空白 + 启动强制校验（缺失即 fail-fast），配合部署文档注入环境变量。

### G6-42 | P2 | enterprise
- **文件**：`flowengine-server/src/main/java/org/flowengine/admin/web/config/CorsSecurityConfig.java:32, 69-72` + `FileStorageUtils.java:78, 104-106`
- **描述**：静态资源根分裂：`/files/**` 映射到 `localRoot`（默认 `/data/oss`，yml 未配置 `flowengine.oss.local.root`），而上传文件根为 `D:/flowengine/uploads/`（或 `/opt/flowengine/uploads/`）→ **上传文件无法经 `/files/**` 静态访问**（除非部署方手工对齐两配置）。yml `static-prefix: /uploads/` 亦无对应 ResourceHandler。
- **建议**：统一为单一文件根（`file.upload.path` / `FLOWENGINE_FILE_ROOT`）并让 `/files/**`（或 `/uploads/**`）映射到同一根；启动时校验两配置一致性。

### B 区已验证修复（未发现问题，无需整改）
- `FileSecurityValidator` 路径收口体系、`CorsOriginUtils`、`FlowEngineFileUploadUtils.resolveWithinRoot`、`SecurityPathUtils`、`CryptoFilter`/`EncryptResponseBodyWrapper`/`ApiDecryptAutoConfiguration`（敏感信息脱敏与开关 ✓，G6-10/11 之外无问题）、`FeExcelService`、`FeFilePreviewService`、`LocalOssUploadServiceImpl`、`GlobalSearchApplicationService`（jdbcTemplate 全参数化）、`SearchHistoryMapper`、`StepSettingEtagCalculator`（HexFormat）、`OssAccessUrlServiceImpl`（mac 复用、告警），以及 `OfficePreviewController.downloadConvertedFile` 收口 —— 均未发现调用处绕过。

---

## 四、C) 功能级授权权限码（文档/脚本/SQL 一致性）

### G6-43 | P3 | enterprise
- **文件**：`docs/20260930-功能级授权权限码种子.sql`（角色绑定区，L~1922 后为脚本生成的 sys_role_menu 段）
- **描述**：`sys_role_menu` 绑定仅以 `WHERE EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9701...)` 为条件——**不校验该 menu_id 行是否本次新插入的权限行**。若目标库 `9701~9827` 区间已被业务菜单占用（草案已警告"执行前核对"），绑定会指向**无关业务菜单**并给超管授予无关菜单；且绑定失败（如超管 role_id 非 1）时 SQL 静默跳过不报错。
- **建议**：绑定条件加 `menu_type='F' AND remark='功能级授权权限码（自动生成）'` 双校验；脚本开头查询并拒绝"区间被占用"；role_id 从库中按超管角色动态获取。

### G6-44 | P3 | minimal
- **文件**：`docs/_gen_authz_codes.py:142-143, 126-134` + `docs/_gen_authz_gap.py`（章节边界硬编码）
- **描述**：`parse_rows(lines, 35, 209)` / `(lines, 211, 381)` **硬编码缺口清单的行号边界**，且与 `_gen_authz_gap.py` 的生成结构通过行号隐式耦合。本次实测边界与清单完全一致（写 171 行=38..209、只读 168 行=214..381、合计 339 ✓），但上游清单任何增删行都会**静默错位**（少收/多收端点）而无校验。两脚本的写/读判定逻辑还是两套独立实现（gap 用 `WRITE_KEYWORDS` 正则，codes 用 `ACTION_RULES` 前缀表），语义漂移风险高。
- **建议**：改为按章节标题定位（遇 `## ` 即结束）；或 gap 直接输出 JSON 中间产物供 codes 消费；两脚本共享同一动作词表。

### G6-45 | P3 | bug
- **文件**：`docs/_gen_authz_gap.py:22-25`
- **描述**：类级 `@SaCheck*` 检测只扫描**类头 80 行**（`src[:80]`）——若某 Controller 的类级注解位于第 80 行之后（如超长 license 头），该类的全部端点会被误判为"无鉴权"缺口（统计虚高、种子码重叠）。当前 4775 端点统计基于此逻辑。
- **建议**：改为正则在整个类声明块（`public class` 之前 20 行内）匹配注解，并增加抽检断言（结果里抽查 N 个已知带注解类）。

### G6-46 | P2 | enterprise
- **文件**：`docs/20260930-功能级授权权限码设计草案.md`（十~十二节）与代码现状
- **描述**：授权改造**停留在设计与种子数据阶段**：草案承诺的 `@PublicEndpoint`、`DerivedPermissionResolver`、`DerivedPermissionInterceptor`、`flowengine.authz.derived-mode` 配置在代码库中**均未实现**（仅 `security.excludes` 与存量注解），3352 个无鉴权端点仍默认允许。草案明确"默认 off 与今天一致"（设计自洽非缺陷），但对企业级治理是**未完成状态**。
- **建议**：按草案 P1（shadow 影子计数）先落地可观测层，再逐模块 enforce；补 `flowengine.authz.derived-mode` 配置骨架与影子指标。

### C 区一致性核对结论（正向）
- 种子 SQL 127 条 = 草案 12 节"127 条（106 新建 + 21 已存在 NOT EXISTS 跳过）"；`menu_id 9701~9827` 连续无缺号、无重复；perms 127 个唯一、与草案"权限码清单 + 写/读映射表"一一对应（抽查多域一致）；超管 role_id=1 绑定循环与草案说明一致；文档/脚本/SQL 三方的统计口径（339 端点 / 127 唯一码 / 106+21）**未发现不一致**。

---

## 五、统计汇总

全部发现共 **46 条**：**P0=0，P1=3**（G6-1/26/27）、P2=22、P3=21。按首要维度：bug 24、enterprise 14、minimal 5、perf 3。

| 严重级 | 条数 | 条目 |
| --- | --- | --- |
| P0 阻断 | 0 | — |
| P1 高 | 3 | G6-1（saveDesignPage 越权）、G6-26（verify 恒真）、G6-27（MenuCompat 全片无权限码） |
| P2 中 | 22 | G6-2/3/4/7/8/10/13/15/16/18/19/20/21/24/28/30/35/39/40/41/42/46 |
| P3 低 | 21 | G6-5/6/9/11/12/14/17/22/23/25/29/31/32/33/34/36/37/38/43/44/45 |

注：G6-26 兼具 bug/enterprise 归 bug 计数；G6-28 按 bug 计。

---

## 六、Top 发现优先级建议
1. `MenuCompatController` `/verify/pwd` 恒真 + 全片无功能级权限码（G6-26/27，P1，认证/授权双缺失）。
2. `DesignMenuController.saveDesignPage` 越权覆盖并窃取页面归属（G6-1，P1，设计模块横向越权）。
3. 分片上传链整体绕过 FileSecurityValidator + MD5 假校验（G6-16，P2，伪装文件落地与磁盘填充）。
4. `StepFormDataSourceService` / `OfficeConversionService` 两处 SSRF 传递面（G6-35/21，P2，内网探测）。
5. `OfficeFileDownloadController` token 校验死代码 + 未配置根时的残余读取面（G6-19/20，P2，下载端鉴权与路径残余面）。
