package org.flowengine.form.application.formdata;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.file.FileReferenceMarker;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 *
 * 职责：
 *   - 从流程实例（instId）反推 formKey + formVersion
 *   - 确保物理表存在
 *   - 同时写物理业务表（f_xxx 字段）和 FeDraft（草稿）
 *   - 仍写 Flowable 变量（兼容跳转条件）
 *
 * 数据流：
 *   前端 → saveDraft/saveFormData → upsert 物理业务表 + 写 Flowable 变量 + 写 FeDraft
 *
 */
@Service
public class FormDataSaveService {

    private static final Logger log = LoggerFactory.getLogger(FormDataSaveService.class);

    /**
     * 物理表调试日志开关
     *
     * 用途：在【暂存】/【提交】保存表单数据时，打印 formKey / 物理表名 / stepId / 命中行数，
     *       方便在多步骤 / 共享表单场景下核对数据落到了正确的表。
     *
     * 开启方式（任一即可）：
     *   1. JVM 启动参数：  -Dflowengine.formdata.debug=true
     *   2. application.yml: flowengine.formdata.debug: true
     *   3. 环境变量：      FLOWENGINE_FORMDATA_DEBUG=true
     *
     * 默认 false（生产关闭，避免日志噪音）。
     *
     * 性能：仅当开关打开时执行字符串拼接，对热路径零开销。
     */
    static final boolean DEBUG = isDebugOn();

    private static boolean isDebugOn() {
        // 优先级：system property > env
        String v = System.getProperty("flowengine.formdata.debug");
        if (v == null || v.isBlank()) v = System.getenv("FLOWENGINE_FORMDATA_DEBUG");
        if (v == null || v.isBlank()) return false;
        return "true".equalsIgnoreCase(v.trim())
            || "1".equals(v.trim())
            || "yes".equalsIgnoreCase(v.trim())
            || "on".equalsIgnoreCase(v.trim());
    }

    private final JdbcTemplate jdbcTemplate;
    private final FormTableManagerService tableManager;
    private final FormDataRepository dataRepository;
    private final FormDataMigrationService migrationService;
    private final FormSchemaParser schemaParser;
    private final ObjectMapper objectMapper;
    /**
     * 实例结束后的写入冻结钩子，实现由 workflow 模块提供。
     *
     * <p>用 {@code ObjectProvider} 可选注入：本模块不依赖 workflow，
     * 未部署 workflow 时 {@code getIfAvailable()} 返回 null，按原逻辑放行。</p>
     */
    private final org.springframework.beans.factory.ObjectProvider<FormDataWriteGuard> writeGuard;

    /**
     * 表单附件转正出口（20261202-chenweihua）。
     *
     * <p>统一上传入口落盘的附件初始为 temp=1，72h 后会被孤儿清理回收。表单保存成功后必须
     * 把 formData 里引用的 fileHref 转正，否则已提交表单的附件也会被一起清掉。用 ObjectProvider
     * 可选注入：本模块不依赖 filemanager，未部署时跳过，不影响保存主流程。</p>
     */
    private final org.springframework.beans.factory.ObjectProvider<FileReferenceMarker> fileReferenceMarker;

    /**
     * 把写入冻结委托给流程侧的钩子。
     *
     * <p>钩子不存在（未部署 workflow 模块）或抛出异常时<b>不吞</b>：
     * 吞掉等于冻结形同虚设，用户以为保存成功了其实一条指令都没进去。</p>
     */
    private void assertInstanceWritable(String instId) {
        if (instId == null || instId.isBlank()) {
            return;
        }
        FormDataWriteGuard guard = writeGuard.getIfAvailable();
        if (guard != null) {
            guard.assertWritable(instId);
        }
    }
    /** 行级子表物理化（子表 DDL + 子表数据读写） */
    private final FormSubTableManagerService subTableManager;
    private final FormSubTableDataService subTableDataService;
    /** 同名字段关联映射（读路径用它把值挂到新字段名下） */
    private final FrmFieldRenameMapService renameMapService;
    /**  收尾）：动态表 DDL 统一执行出口（执行 + 审计一处收口） */
    private final JdbcTemplateDdlExecutor ddlExecutor;

    @Autowired
    public FormDataSaveService(JdbcTemplate jdbcTemplate,
                               FormTableManagerService tableManager,
                               FormDataRepository dataRepository,
                               FormDataMigrationService migrationService,
                               FormSchemaParser schemaParser,
                               ObjectMapper objectMapper,
                               FormSubTableManagerService subTableManager,
                               FormSubTableDataService subTableDataService,
                               FrmFieldRenameMapService renameMapService,
                               JdbcTemplateDdlExecutor ddlExecutor,
                               org.springframework.beans.factory.ObjectProvider<FormDataWriteGuard> writeGuard,
                               org.springframework.beans.factory.ObjectProvider<FileReferenceMarker> fileReferenceMarker) {
        this.jdbcTemplate = jdbcTemplate;
        this.tableManager = tableManager;
        this.dataRepository = dataRepository;
        this.migrationService = migrationService;
        this.schemaParser = schemaParser;
        this.objectMapper = objectMapper;
        this.subTableManager = subTableManager;
        this.subTableDataService = subTableDataService;
        this.renameMapService = renameMapService;
        this.ddlExecutor = ddlExecutor;
        // 本类用手写构造器（不是 @RequiredArgsConstructor），
        // 新增依赖必须在这里显式赋值，否则字段恒为 null。
        this.writeGuard = writeGuard;
        this.fileReferenceMarker = fileReferenceMarker;
    }

    /**
     * 把表单数据里引用的统一入口附件转正（20261202-chenweihua）。
     *
     * <p>附件值形态随历史版本共存：字符串路径、{@code {name,url}} 对象、上述两者的数组、
     * 以及整段 JSON 字符串（子表内附件）。这里统一深挖一遍，只认带模块目录前缀的站内路径，
     * 外部链接 / 普通文本不会被误当成附件。转正失败只记日志、不回滚——
     * 附件清理是后台任务，漏一个只是多留一个文件到 72h，不该让它拖垮表单保存。</p>
     */
    private void markReferencedAttachments(Map<String, Object> formData) {
        if (formData == null || formData.isEmpty()) return;
        FileReferenceMarker marker = fileReferenceMarker.getIfAvailable();
        if (marker == null) return;
        Set<String> hrefs = new LinkedHashSet<>();
        collectFileHrefs(formData, hrefs, 0);
        for (String href : hrefs) {
            try {
                marker.markReferenced(href);
            } catch (Exception e) {
                log.warn("[FormDataSave] 附件转正失败 href={}: {}", href, e.getMessage());
            }
        }
        if (!hrefs.isEmpty() && log.isDebugEnabled()) {
            log.debug("[FormDataSave] 附件转正 {} 个", hrefs.size());
        }
    }

    /** 递归收集 fileHref：Map / Collection / 数组 / JSON 字符串都展开，深度上限防循环结构 */
    private void collectFileHrefs(Object value, Set<String> out, int depth) {
        if (value == null || depth > 8) return;
        if (value instanceof String str) {
            String s = str.trim();
            // 只认统一入口的站内相对路径（/im/、/form/、/workflow/ 等）；
            // 避免把标题、备注里的普通文本送进转正 SQL。
            if (s.length() > 2 && s.charAt(0) == '/' && s.indexOf('/', 1) > 0
                && !s.startsWith("//") && !s.contains(" ") && !s.startsWith("data:")) {
                out.add(s);
            } else if (s.startsWith("[") || s.startsWith("{")) {
                try {
                    collectFileHrefs(objectMapper.readValue(s, Object.class), out, depth + 1);
                } catch (Exception ignored) {
                    // 不是合法 JSON 就当普通文本，跳过
                }
            }
            return;
        }
        if (value instanceof Map<?, ?> map) {
            // 对象形式优先取 url / fileHref，避免把 name 当路径
            Object url = map.get("url");
            if (url == null) url = map.get("fileHref");
            if (url instanceof String u) {
                collectFileHrefs(u, out, depth + 1);
            }
            if (map.containsKey("fileHref") || map.containsKey("url")) {
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    if (!"url".equals(e.getKey()) && !"fileHref".equals(e.getKey())) {
                        collectFileHrefs(e.getValue(), out, depth + 1);
                    }
                }
            } else {
                for (Object v : map.values()) collectFileHrefs(v, out, depth + 1);
            }
            return;
        }
        if (value instanceof Iterable<?> iterable) {
            for (Object v : iterable) collectFileHrefs(v, out, depth + 1);
            return;
        }
        if (value.getClass().isArray()) {
            int len = java.lang.reflect.Array.getLength(value);
            for (int i = 0; i < len; i++) collectFileHrefs(java.lang.reflect.Array.get(value, i), out, depth + 1);
        }
    }

    /**
     * 保存表单数据，支持"独立步骤 / 共享步骤"双模式
     *
     * 数据隔离语义：
     *   - 同一表单（formId 相等）被多个步骤使用时，可能有两种配置：
     *     1) 每个步骤独立保存：A 步骤存 A 的草稿，B 步骤存 B 的草稿（互不覆盖）
     *     2) 多步骤共享数据：A 步骤存的数据，B 步骤读到（同一份）
     *
     * 实现：
     *   - 通过 (currentStepId, shareStepId) 两个参数控制
     *   - shareStepId 为空/空串 → 独立保存：effectiveStepId = currentStepId
     *   - shareStepId 非空 → 共享保存：effectiveStepId = shareStepId
     *     （所有"声明共享"的步骤都写到 shareStepId 那行）
     *
     * @param instId         流程实例 ID
     * @param procId         流程定义 ID
     * @param procKey        流程 KEY
     * @param taskId         当前 task ID（含 taskDefinitionKey 后缀）
     * @param currentStepId  当前步骤定义 ID（BPMN userTask key，如 Activity_1ml6pmh）
     * @param shareStepId    共享步骤 ID（可选）。空 = 独立；非空 = 共享到该步骤
     * @param formKey        表单 key（fd_<id>）
     * @param formVersion    表单版本
     * @param formData       表单数据
     * @param isDraft        是否草稿
     * @param operator       操作人
     * @return SaveResult — 含 tableName / effectiveStepId / success / 错误信息
     */
    @Transactional
    public SaveResult saveFormData(String instId, String procId, String procKey, String taskId,
                                    String currentStepId, String shareStepId,
                                    String formKey, Integer formVersion,
                                    Map<String, Object> formData, boolean isDraft, String operator) {
        // 已结束的流程实例不允许再改表单数据。
        // 产品第 7 条：结束后唯一能更新的是流程日志。
        // 放在最前面：避免为一个注定要失败的保存白跑一遍建表检查与 upsert。
        assertInstanceWritable(instId);

        // System.out.println 全量调试：便于追踪保存流程
        // 改走 log.debug。落 stdout 会绕过 logback 的级别与
        // appender 配置（生产按 warn 过滤时它照样刷屏），且不带 instId 上下文无法定位。
        if (log.isDebugEnabled()) {
            log.debug("[FormDataSave] ========== saveFormData 入参 ==========");
            log.debug("  instId         = {}", instId);
            log.debug("  procId         = {}", procId);
            log.debug("  procKey        = {}", procKey);
            log.debug("  taskId         = {}", taskId);
            log.debug("  currentStepId  = {}", currentStepId);
            log.debug("  shareStepId    = {}", shareStepId);
            log.debug("  formKey(入参)  = {}", formKey);
            log.debug("  formVersion    = {}", formVersion);
            log.debug("  isDraft        = {}", isDraft);
            log.debug("  operator       = {}", operator);
            log.debug("  formData.size  = {}", formData == null ? "null" : formData.size());
        }
        if (log.isDebugEnabled() && formData != null && !formData.isEmpty()) {
            int n = 0;
            for (Map.Entry<String, Object> e : formData.entrySet()) {
                if (n++ >= 5) break;
                Object v = e.getValue();
                String vs = v == null ? "null" : (v instanceof String ? "\"" + v + "\"" : v.toString());
                if (vs.length() > 100) vs = vs.substring(0, 100) + "...";
                log.debug("    [{}] = {}", e.getKey(), vs);
            }
        }
        SaveResult result = new SaveResult();
        result.instId = instId;
        result.isDraft = isDraft;

        // 表单绑定到具体步骤，currentStepId 必传。
        //   - shareStepId 非空 → 当前步骤是"共享指针"，数据写到 shareStepId 那行（共享源步骤）
        //   - shareStepId 空   → 当前步骤是"独立步骤"，数据写到 currentStepId 那行
        //   - currentStepId 都空 → 报错，不允许 fallback 到 'legacy'（之前 fallback 会让所有步骤写同一行，刷新后步骤间互相覆盖）
        String effectiveStepId;
        boolean isSharedMode;
        if (shareStepId != null && !shareStepId.isBlank()) {
            effectiveStepId = shareStepId.trim();
            isSharedMode = true;
        } else if (currentStepId != null && !currentStepId.isBlank()) {
            effectiveStepId = currentStepId.trim();
            isSharedMode = false;
        } else {
            result.error = "currentStepId 不能为空（表单绑定到具体步骤，必须传步骤 ID）";
            log.warn("[FormDataSave] {} formKey={}, instId={}", result.error, formKey, instId);
            return result;
        }
        result.effectiveStepId = effectiveStepId;
        result.sharedMode = isSharedMode;

        // instId 不再强制非空（方案 §10.1）
        //   原因：表单驱动的数据不必然有流程实例。独立填报、数据收集这类场景
        //   没有 instId，此前在这里直接返回失败 ⇒ 数据根本存不进物理表，
        //   用户需求「不管什么地方用这个表单新建的数据都保存到这个表中」无法实现。
        //   现在：无 instId 的写入走 upsertByBizKey，业务唯一性由 biz_key 承担。
        //   inst_id / step_id 降级为普通可空属性列；依赖 DB 侧 DROP NOT NULL
        //     （见 V20261013_21__frm_inst_id_nullable.sql）与 Agent A 的建表模板改造。

        // 表单绑定到具体步骤，formKey/formVersion 都是必须的
        //   - 都给：用入参值，不调 resolveFormKey（避免被错误覆盖）
        //   - 只有 formVersion 不给：用入参 formKey + po.getFormVersion() 兜底
        //   - 只有 formKey 不给（极少见）：用 resolveFormKey 推
        //   - 都没有：报错（之前会被 resolveFormKey 用 NULL 覆盖，导致原本有的 formKey 也丢了）
        if (formKey != null && formKey.isBlank()) formKey = null;
        if (formVersion == null && formKey != null) {
            // 优先用物理表元数据的版本（最准确）
            FrmPhysicalTablePO tp = migrationService.findActivePhysicalTable(formKey);
            if (tp != null) {
                formVersion = tp.getFormVersion();
                log.debug("[FormDataSave] formVersion 由 formKey {} 推导为 {}", formKey, formVersion);
            }
        }
        if (formKey == null || formVersion == null) {
            // 入参不完整才推：但推不出也不能破坏已有入参
            FormKeyResolution res = resolveFormKey(instId, procId);
            if (formKey == null) formKey = res.formKey;
            if (formVersion == null) formVersion = res.formVersion;
        }
        if (formKey == null) {
            result.error = "推不出 formKey（该流程无表单）";
            log.warn("[FormDataSave] {} instId={}, procId={}", result.error, instId, procId);
            return result;
        }
        result.formKey = formKey;
        result.formVersion = formVersion;

        // 2. 确保物理表存在（schema 解析 + 自动建表）
        String tableName;
        try {
            tableName = ensureTableForForm(formKey, formVersion);
        } catch (Exception e) {
            result.error = "确保物理表失败: " + e.getMessage();
            log.error("[FormDataSave] {}", result.error, e);
            return result;
        }
        result.tableName = tableName;

        // 即使 formData 为空（用户没填任何字段），也要保证
        // inst / form_key / status 这些系统列写进去（创建空草稿记录）
        // 不再静默返回 null，让前端误以为成功
        Map<String, Object> bizData = new LinkedHashMap<>();

        // 3. 准备业务数据
        // 解析一次 schema（供 physical 字段判定与子表级联；解析失败/无 schema → 旧行为完全不变）
        FormSchema schema = null;
        Set<String> physicalFieldNames = new HashSet<>();
        try {
            schema = resolveSchema(formKey, formVersion);
            if (schema != null) {
                for (FormSchema.FieldSchema f : FormSubTableManagerService.physicalFields(schema)) {
                    physicalFieldNames.add(f.getFieldName());
                }
            }
        } catch (Exception e) {
            log.warn("[FormDataSave] schema 解析失败（子表物理化跳过，按旧行为处理）: {}", e.getMessage());
        }

        // 业务字段（前端字段名 → 加 f_ 前缀）
        //   关键：过滤掉 null 值（Repository 内部也会过滤，但这里先过滤能更早报错）
        int validFieldCount = 0;
        // G2：physical 字段是否出现在提交里（无论值是空数组还是行数组，都代表"提交意图存在"，
        //     纯明细表单清空所有明细后仍应允许提交，以完成"清空"动作）
        boolean physicalPresent = false;
        if (formData != null) {
            for (Map.Entry<String, Object> e : formData.entrySet()) {
                String k = e.getKey();
                if (k == null) continue;
                if (k.startsWith("__")) continue;  // 元字段（__formKey 等）
                if (e.getValue() == null) continue;
                if (physicalFieldNames.contains(k)) {
                    physicalPresent = true;
                    continue;  // G2: physical 字段改走子表，不进主表 JSONB
                }
                bizData.put("f_" + k, e.getValue());
                validFieldCount++;
            }
        }
        // 系统列（始终填充，保证基础行存在）
        // form_key / form_version / inst_id 是 NOT NULL 必须有值
        bizData.put("inst_id", instId);
        bizData.put("proc_id", procId == null ? "" : procId);     // VARCHAR 接受 null 但 putIfAbsent 更稳
        bizData.put("proc_key", procKey);
        bizData.put("task_id", taskId);
        // step_id 写"有效步骤 ID"
        //   - 共享模式（shareStepId 非空）：所有共享步骤都写 shareStepId → 同一行
        //   - 独立模式（shareStepId 空）：写当前步骤 currentStepId → 各步骤各一行
        // step_id 是 UNIQUE 约束的组成列，必须用 effectiveStepId 而不是 currentStepId
        bizData.put("step_id", effectiveStepId);
        // step_key 仍用 taskId 解析的步骤 key（审计用，不参与唯一性）
        bizData.put("step_key", currentStepId);
        bizData.put("form_key", formKey);
        bizData.put("form_version", formVersion);
        bizData.put("data_status", isDraft ? "draft" : "submitted");
        bizData.put("create_by", operator == null ? "system" : operator);
        bizData.put("update_by", operator == null ? "system" : operator);
        // 写 form_id（之前没存，审计看不出"哪个 formId"）
        if (FormTableManagerService.extractFormIdFromFormKey(formKey) != null) {
            bizData.putIfAbsent("form_id", FormTableManagerService.extractFormIdFromFormKey(formKey));
        }
        // 写共享模式标记（审计 + 调试用）
        bizData.putIfAbsent("share_step_id", shareStepId == null || shareStepId.isBlank() ? "" : shareStepId);
        bizData.putIfAbsent("is_shared_form", isSharedMode ? "1" : "0");
        // submit_time 用 putIfAbsent：首次提交时设置，后续重新保存不覆盖（保留首次提交时间）
        if (!isDraft) {
            bizData.putIfAbsent("submit_time", java.time.LocalDateTime.now());
        }
        bizData.putIfAbsent("create_time", java.time.LocalDateTime.now());
        bizData.putIfAbsent("update_time", java.time.LocalDateTime.now());
        bizData.putIfAbsent("del_flag", (short) 0);
        // tenant_id 由硬编码 '000000' 改为真实租户号。
        // 动态数据表（fe_frm_<formKey>_v<n>）在 PlusTenantLineHandler#isFormDataTable 里被豁免，
        // 不经过 MP 租户拦截器，租户号只能在这里写；此前固定写 '000000' 等于
        // 所有租户的表单数据都归到默认租户，跨租户互相可见（CWE-284）。
        // 类型仍须是字符串：动态表 tenant_id 是 VARCHAR(20)，写数值会报
        // invalid input syntax for type bigint。
        // 单租户部署时 getTenantIdOrDefault() 返回 '000000'，与原行为完全一致。
        bizData.putIfAbsent("tenant_id", TenantHelper.getTenantIdOrDefault());

        // formData 为空 + isDraft=true：仅写系统列占位
        // formData 为空 + isDraft=false：直接拒绝（不能让"空提交"产生一条"submitted" 记录）；
        //   但纯明细表单（提交里带了 physical 子表字段，哪怕空数组）视为有效提交，清空明细不被误拒
        if (validFieldCount == 0 && !physicalPresent && !isDraft) {
            result.error = "提交数据为空，拒绝写入";
            log.warn("[FormDataSave] 拒绝空提交 formKey={}, instId={}", formKey, instId);
            return result;
        }

        // 4. UPSERT 物理业务表
        //    - 有流程上下文：按 inst_id + step_id 双键（共享模式写同一行，独立模式各写一行）
        //    - 无流程上下文：按 biz_key 走表单驱动的唯一键（方案 §10.1）
        //      这两条路径不能混：upsertByInstIdAndStepId 对空 instId 是直接抛异常的，
        //         若无条件调它，独立场景会以「写物理业务表失败」告终 ——
        //         看起来像 DB 问题，实际是路由没分对。
        boolean ok;
        boolean standaloneRoute = (instId == null || instId.isBlank());
        if (standaloneRoute) {
            // bizKey 优先取调用方显式传入的（续写既有数据必须显式传，重新生成会变成新行）；
            // 没传才生成一个 standalone 键
            Object explicitBizKey = bizData.get("biz_key");
            String bizKey = (explicitBizKey == null || explicitBizKey.toString().isBlank())
                ? BizKeyGenerator.standalone()
                : explicitBizKey.toString();
            bizData.put("biz_key", bizKey);
            result.bizKey = bizKey;
            // 无流程上下文 ⇒ 不设置 inst_id / step_id / proc_id，保持 NULL
            bizData.remove("inst_id");
            bizData.remove("step_id");
            bizData.remove("proc_id");
            bizData.remove("proc_key");
            bizData.remove("task_id");
        }
        try {
            ok = standaloneRoute
                ? dataRepository.upsertByBizKey(formKey, formVersion, result.bizKey, bizData)
                : dataRepository.upsertByInstIdAndStepId(formKey, formVersion, instId, effectiveStepId, bizData);
        } catch (Exception e) {
            result.error = "写物理业务表失败: " + e.getMessage();
            log.error("[FormDataSave] {}", result.error, e);
            // 写失败抛 RuntimeException 让 @Transactional 回滚（草稿表还没写所以无副作用）
            throw new RuntimeException(result.error, e);
        }
        result.success = ok;
        if (!ok) {
            result.error = "UPSERT 影响 0 行，可能是物理表不存在或字段白名单过滤掉了所有字段";
            log.error("[FormDataSave] 保存失败: formKey={}, version={}, table={}, instId={}, stepId={}, error={}",
                formKey, formVersion, tableName, instId, effectiveStepId, result.error);
        } else {
            log.info("[FormDataSave] 保存完成 formKey={}, version={}, table={}, instId={}, stepId={}, sharedMode={}, draft={}, ok={}, fields={}",
                formKey, formVersion, tableName, instId, effectiveStepId, isSharedMode, isDraft, ok, bizData.size());
            // 逐字段打印原为 System.out，与上一行 log.info 完全重复，
            // 且落 stdout 绕过日志级别配置。降级为 debug，只在排查写入内容时开。
            if (log.isDebugEnabled()) {
                int n = 0;
                for (Map.Entry<String, Object> e : bizData.entrySet()) {
                    if (!e.getKey().startsWith("f_")) continue;
                    if (n++ >= 5) break;
                    Object v = e.getValue();
                    String vs = v == null ? "null" : (v instanceof String ? "\"" + v + "\"" : v.toString());
                    if (vs.length() > 100) vs = vs.substring(0, 100) + "...";
                    log.debug("    [写入 {}] = {}", e.getKey(), vs);
                }
            }
        }
        // 物理表调试日志（多步骤 / 共享表单场景验证用）
        if (DEBUG) {
            log.info("[FormDataSave:DEBUG] ┌───────── 保存表单数据 ─────────");
            log.info("[FormDataSave:DEBUG] │ instId         = {}", instId);
            log.info("[FormDataSave:DEBUG] │ procId         = {}", procId);
            log.info("[FormDataSave:DEBUG] │ procKey        = {}", procKey);
            log.info("[FormDataSave:DEBUG] │ taskId         = {}", taskId);
            log.info("[FormDataSave:DEBUG] │ formKey        = {}", formKey);
            log.info("[FormDataSave:DEBUG] │ formVersion    = {}", formVersion);
            log.info("[FormDataSave:DEBUG] │ → physicalTbl  = {}", tableName);
            log.info("[FormDataSave:DEBUG] │ isDraft        = {}", isDraft);
            log.info("[FormDataSave:DEBUG] │ currentStepId  = {}", currentStepId);
            log.info("[FormDataSave:DEBUG] │ shareStepId    = {}", shareStepId);
            log.info("[FormDataSave:DEBUG] │ effectiveStepId= {} {}", effectiveStepId,
                isSharedMode ? "(SHARED → 写入源步骤行)" : "(INDEPENDENT → 写入当前步骤行)");
            log.info("[FormDataSave:DEBUG] │ shareMode      = {}", isSharedMode ? "SHARED" : "INDEPENDENT");
            log.info("[FormDataSave:DEBUG] │ validFieldCnt  = {}", validFieldCount);
            log.info("[FormDataSave:DEBUG] │ upsertRows     = {}", ok ? "1" : "0");
            log.info("[FormDataSave:DEBUG] └──────────────────────────────────");
        }

        // physical 子表级联保存（与主表同一事务）
        //   先保证子表存在（幂等建表/列同步），再全量替换行数据；
        //   失败抛 RuntimeException → @Transactional 整体回滚（主表 upsert 一并回滚）
        //
        //   独立场景跳过子表级联。
        //   子表以 (inst_id, step_id) 作为行定位键，而独立场景这两者都是 NULL ——
        //   强行级联会把所有独立场景的子表数据堆到同一行，且主表已经成功、
        //   只有子表报错，用户看到的是"表单存了但明细丢了"，比整体失败更难排查。
        //   子表按 biz_key 维度物理化属于独立需求，不在本批次范围内。
        if (schema != null && !physicalFieldNames.isEmpty() && !standaloneRoute) {
            try {
                subTableManager.ensureSubTables(schema, operator);
                subTableDataService.saveSubTables(schema, instId, effectiveStepId, formData, operator);
            } catch (Exception e) {
                result.error = "子表保存失败: " + e.getMessage();
                log.error("[FormDataSave] {}", result.error, e);
                throw new RuntimeException(result.error, e);
            }
        }

        // 5. 写 fe_wf_instance_draft（兼容旧逻辑）
        //    注意：写到草稿表如果失败不影响主流程（外层 try 隔离）
        //    独立场景不写草稿表 ——
        //      该表以 business_key(=instId) 定位行，独立场景 instId 为 NULL，
        //      写进去会产生一堆无法区分的空键行。
        if (!standaloneRoute) {
            saveDraftRow(formKey, instId, formData, isDraft, operator);
        }

        // 20261202-chenweihua：保存成功后转正表单引用的附件，避免已提交表单的附件
        // 在 72h 后随临时文件一起被回收。放在最后，写库失败时上面已抛异常回滚，不会走到这里。
        if (ok) {
            markReferencedAttachments(formData);
        }

        return result;
    }

    // =================================================================
    // 脱离流程的表单数据读写（方案 §10.1 / 批次 B4 F4.6）
    // =================================================================

    /**
     * 脱离流程的表单数据写入。
     *
     * <p>用户需求原文：「以后不管什么地方用这个表单新建的数据都保存到这个表中」。
     * 本方法是不依赖 FormEngine 上下文（无 instId / procId / taskId）的写入入口，
     * 供数据收集、独立填报、迁移导入等场景调用。</p>
     *
     * <p><b>与 {@link #saveFormData} 的关系</b>：本方法是薄封装，复用同一条
     * upsertByBizKey 写入路径，而不是复制一份保存逻辑。两份保存逻辑意味着
     * 「空提交防护」「tenant_id 占位」「字段白名单」这些规则将来会各改一处，
     * 漏改的那一处只表现为数据静默丢失或写入失败。</p>
     *
     * @param formKey  表单标识，如 fd_6
     * @param version  表单版本
     * @param formData 字段值 Map，key 为 field 名（如 Fabc123，不带 f_ 前缀）
     * @param isDraft  true=草稿；false=正式提交（空数据会被拒绝）
     * @param operator 操作人，可空
     * @return 保存结果；{@code result.bizKey} 必须回传给调用方，否则无法再定位这一行
     */
    @Transactional
    public SaveResult saveStandalone(String formKey, int version, Map<String, Object> formData,
                                     boolean isDraft, String operator) {
        return saveStandalone(formKey, version, formData, isDraft, operator, null);
    }

    /**
     * 脱离流程的表单数据写入（可指定业务键）。
     *
     * <p><b> 新增重载</b>：超级表单实例的主表表单数据需要用
     * <b>约定的固定 bizKey</b>（形如 {@code superform:{instanceId}}）落库——
     * 实例表只存这一个 bizKey，之后靠它回读与更新这一行。原 5 参版本内部自己生成
     * {@code standalone:{uuid}}，调用方拿不到"我要指定键"的能力。</p>
     *
     * <p>bizKey 为空时行为与原方法完全一致（生成 standalone 键），因此
     * 原方法只是本方法的薄封装，两条路径共用同一份写入逻辑。</p>
     *
     * @param specifiedBizKey 业务键；为空则自动生成
     */
    @Transactional
    public SaveResult saveStandalone(String formKey, int version, Map<String, Object> formData,
                                     boolean isDraft, String operator, String specifiedBizKey) {
        SaveResult result = new SaveResult();
        result.formKey = formKey;
        result.formVersion = version;
        result.instId = null;
        result.isDraft = isDraft;

        if (formKey == null || formKey.isBlank()) {
            result.error = "formKey 不能为空";
            return result;
        }
        String safeKey = FormTableManagerService.sanitizeFormKeyStatic(formKey);

        // ① 确保物理表存在（schema 解析 + 自动建表/加列）
        String tableName;
        try {
            tableName = ensureTableForForm(safeKey, version);
        } catch (Exception e) {
            result.error = "确保物理表失败: " + e.getMessage();
            log.error("[FormDataSaveStandalone] {}", result.error, e);
            return result;
        }
        result.tableName = tableName;

        // ② 业务字段：前端 field 名 → f_ 前缀列名；null 值跳过（不清空已有值）
        Map<String, Object> bizData = new LinkedHashMap<>();
        int validFieldCount = 0;
        if (formData != null) {
            for (Map.Entry<String, Object> e : formData.entrySet()) {
                String k = e.getKey();
                if (k == null || k.startsWith("__")) continue;
                if (e.getValue() == null) continue;
                bizData.put("f_" + k, e.getValue());
                validFieldCount++;
            }
        }

        // 空提交防护：与 saveFormData 同一语义。
        //   正式提交却没有有效字段 ⇒ 拒绝。否则每次点"提交"都会留下一条空行，
        //   用户清空表单重填，库里就攒下一串无意义记录。
        if (validFieldCount == 0 && !isDraft) {
            result.error = "提交数据为空，拒绝写入";
            log.warn("[FormDataSaveStandalone] 拒绝空提交 formKey={}, version={}", safeKey, version);
            return result;
        }

        // ③ 系统列：绝不设置 inst_id / step_id / proc_id / task_id —— 保持 NULL，
        //    这正是"数据可脱离流程实例存在"的体现，也与 F4.4 放宽 NOT NULL 配套。
        //    调用方指定 bizKey 时用它，为空才生成 standalone 键
        //    （超级表单实例靠约定的固定键回读这一行，见 saveStandalone 的重载说明）。
        String bizKey = specifiedBizKey == null || specifiedBizKey.isBlank()
                ? BizKeyGenerator.standalone()
                : specifiedBizKey.trim();
        bizData.put("biz_key", bizKey);
        bizData.put("form_key", safeKey);
        bizData.put("form_version", version);
        bizData.put("data_status", isDraft ? "draft" : "submitted");
        bizData.putIfAbsent("starter", operator);
        bizData.put("create_by", operator == null ? "system" : operator);
        bizData.put("update_by", operator == null ? "system" : operator);
        if (!isDraft) {
            bizData.putIfAbsent("submit_time", java.time.LocalDateTime.now());
        }
        bizData.putIfAbsent("create_time", java.time.LocalDateTime.now());
        bizData.putIfAbsent("update_time", java.time.LocalDateTime.now());
        bizData.putIfAbsent("del_flag", (short) 0);
        // 同上方，tenant_id 取真实租户号而非硬编码 '000000'。
        // 保持字符串：动态表该列是 VARCHAR(20)，写数值直接报错。
        bizData.putIfAbsent("tenant_id", TenantHelper.getTenantIdOrDefault());
        result.bizKey = bizKey;

        // ④ 按 biz_key upsert
        boolean ok;
        try {
            ok = dataRepository.upsertByBizKey(safeKey, version, bizKey, bizData);
        } catch (Exception e) {
            result.error = "写物理业务表失败: " + e.getMessage();
            log.error("[FormDataSaveStandalone] {}", result.error, e);
            throw new RuntimeException(result.error, e);
        }
        result.success = ok;
        if (!ok) {
            result.error = "UPSERT 影响 0 行，可能是物理表不存在或字段白名单过滤掉了所有字段";
            log.error("[FormDataSaveStandalone] 保存失败 formKey={}, version={}, table={}, bizKey={}",
                safeKey, version, tableName, bizKey);
        } else {
            log.info("[FormDataSaveStandalone] 保存完成 formKey={}, version={}, table={}, bizKey={}, draft={}",
                safeKey, version, tableName, bizKey, isDraft);
            // 20261202-chenweihua：与主流程同口径，保存成功后转正表单引用的附件。
            markReferencedAttachments(formData);
        }
        return result;
    }

    /**
     * 脱离流程的表单数据读取（按 biz_key）
     *
     * <p>独立场景没有 instId，唯一能定位到行的就是 biz_key
     * （由 {@link #saveStandalone} 在保存时返回给调用方）。</p>
     *
     * <p>读不到时返回空 map 而非抛异常：与 loadFormData 的既有语义一致 ——
     * 「取不到数据」对表单页就是「显示空白表单」，不是错误。</p>
     */
    public Map<String, Object> loadStandalone(String formKey, int version, String bizKey) {
        if (formKey == null || formKey.isBlank() || bizKey == null || bizKey.isBlank()) {
            return Collections.emptyMap();
        }
        String safeKey = FormTableManagerService.sanitizeFormKeyStatic(formKey);
        Map<String, Object> row = dataRepository.findByBizKey(safeKey, version, bizKey);
        if (row == null || row.isEmpty()) {
            return Collections.emptyMap();
        }
        // 去掉 f_ 前缀，得到 {field → value}
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : row.entrySet()) {
            String k = e.getKey();
            if (k.startsWith("f_")) {
                result.put(k.substring(2), e.getValue());
            }
        }
        return result;
    }

    /**
     * 保存结果（避免返回 null 误导调用方）
     */
    public static class SaveResult {
        public boolean success;
        public String tableName;
        public String formKey;
        public Integer formVersion;
        public String instId;
        public Boolean isDraft;
        public String error;
        /** 有效步骤 ID（独立模式=currentStepId，共享模式=shareStepId） */
        public String effectiveStepId;
        /** 是否共享模式（true=共享到 shareStepId 那行，false=独立） */
        public Boolean sharedMode;
        /**
         * 本次写入用的业务主键。
         *
         * <p>独立场景下调用方拿不到 biz_key 就无法后续读取/更新这一条数据
         * （独立场景没有 instId 可供定位），所以它必须回传给调用方。</p>
         */
        public String bizKey;
    }

    /**
     * 确保物理表存在（解析 schema + 建表 / 增量加列）
     *
     * 兼容场景：
     *   - 同 formKey 同 version：表已存在，直接返回
     *   - 同 formKey 不同 version：传 version 表可能不存在 → 走 ensurePhysicalTable 走 CREATE
     *   - 同 formKey 同 version 但 schema 变了（新字段）：syncAddColumnsIfNeeded 加列
     */
    String ensureTableForForm(String formKey, Integer formVersion) {
        String safeKey = FormTableManagerService.sanitizeFormKeyStatic(formKey);
        // 用 static 工具避免调用非 static 方法
        FrmPhysicalTablePO po = migrationService.findActivePhysicalTable(safeKey);
        if (po != null && po.getFormVersion().equals(formVersion)) {
            // 版本匹配，触发增量加列（即使已存在也要检查 schema）
            FormSchema schema = resolveSchema(formKey, formVersion);
            if (schema != null && schema.getFields() != null && !schema.getFields().isEmpty()) {
                tableManager.ensurePhysicalTable(schema);
            }
            // UNIQUE 约束升级（老表 UNIQUE(inst_id) → UNIQUE(inst_id, step_id)）
            //   - 老物理表 uk_frm_<hash>_inst 保留为兼容（不删除）
            //   - 新增 uk_frm_<hash>_inst_step 用于支持"步骤级独立/共享"
            //   - 幂等：检测到约束已存在时跳过
            try {
                upgradeUniqueConstraintIfNeeded(po.getTableName());
            } catch (Exception e) {
                log.warn("[FormDataSave] 升级 UNIQUE 约束失败（不影响主流程）: table={}, err={}",
                    po.getTableName(), e.getMessage());
            }
            return po.getTableName();
        }
        // 版本不同或不存在 → 解析 schema → ensure
        FormSchema schema = resolveSchema(formKey, formVersion);
        if (schema == null) {
            throw new IllegalStateException("找不到表单 schema: formKey=" + formKey + ", version=" + formVersion);
        }
        return tableManager.ensurePhysicalTable(schema);
    }

    /**
     * UNIQUE 约束升级（老物理表 UNIQUE(inst_id) → UNIQUE(inst_id, step_id)）
     *
     * 幂等实现：
     *   1. 查询 pg_constraint 看新约束名是否已存在
     *   2. 已存在 → 跳过
     *   3. 不存在 → 把"空 step_id"回填为 'legacy'（避免 NULL/空字符串冲突）→ ALTER TABLE
     *
     * 数据迁移策略（针对已存在的物理表）：
     *   - 老数据 step_id 列可能为空字符串或不正确（从未写入过）
     *   - 把"空 step_id"统一回填为 'legacy'（标识"老数据，无 step 归属"）
     *   - 新增约束后，老数据 (inst_id, 'legacy') 各占一行；新写入按 (inst_id, step_id) 多行/单行
     *
     * 性能：单次建表调用一次，PG pg_class 系统表小查询，开销可忽略。
     */
    void upgradeUniqueConstraintIfNeeded(String tableName) {
        String newConstraintName = FormTableManagerService.generateUniqueConstraintName(tableName);
        String quotedTable = FormTableManagerService.quoteIdent(tableName);
        String quotedConstraint = FormTableManagerService.quoteIdent(newConstraintName);

        // 1. 检查约束是否已存在
        String checkSql =
            "SELECT COUNT(*) FROM pg_constraint c " +
            " JOIN pg_class t ON c.conrelid = t.oid " +
            " WHERE t.relname = ? AND c.conname = ?";
        Integer existCount;
        try {
            existCount = jdbcTemplate.queryForObject(checkSql, Integer.class, tableName, newConstraintName);
        } catch (Exception e) {
            log.debug("[FormDataSave] 检查约束存在失败（视为不存在）: table={}, err={}", tableName, e.getMessage());
            existCount = 0;
        }
        if (existCount != null && existCount > 0) {
            log.debug("[FormDataSave] UNIQUE 约束已存在，跳过: table={}, constraint={}", tableName, newConstraintName);
            return;
        }

        // 2. 把老数据 step_id 为空的回填为 'legacy'（避免 ADD CONSTRAINT 时 NULL/空字符串冲突）
        try {
            int updated = jdbcTemplate.update(
                "UPDATE " + quotedTable + " SET step_id = 'legacy' " +
                " WHERE step_id IS NULL OR TRIM(step_id) = ''"
            );
            if (updated > 0) {
                log.info("[FormDataSave] 回填 step_id='legacy': table={}, rows={}", tableName, updated);
            }
        } catch (Exception e) {
            log.warn("[FormDataSave] 回填 step_id 失败（继续）: table={}, err={}", tableName, e.getMessage());
        }

        // 3. ADD CONSTRAINT
        String addSql = "ALTER TABLE " + quotedTable + " ADD CONSTRAINT " + quotedConstraint
            + " UNIQUE (inst_id, step_id)";
        // 收尾）：改走统一执行器。
        // 原实现裸 jdbcTemplate.execute 且不写审计 —— 这条 ALTER 在 fe_frm_ddl_log 里
        // 完全无记录，出问题时无法回答「约束是谁加的」；走执行器后审计自动补上。
        ddlExecutor.execute(addSql, tableName, JdbcTemplateDdlExecutor.TRIGGER_DESIGNER_SAVE);
        log.info("[FormDataSave] 升级 UNIQUE 约束: table={}, constraint={}", tableName, newConstraintName);
    }

    /**
     * 解析 schema（formKey → form_design / fe_wf_model）
     */
    FormSchema resolveSchema(String formKey, Integer formVersion) {
        // fd_<id> 形式 → form_design_content
        if (formKey.startsWith("fd_")) {
            try {
                Integer formId = Integer.parseInt(formKey.substring(3));
                return schemaParser.parseFromFormDesign(formId, formVersion);
            } catch (Exception e) {
                log.warn("[FormDataSave] 解析 form_design schema 失败: {}", e.getMessage());
            }
        }
        // m_<hash> 形式 → fe_wf_model
        // 注：当前没法直接从 formKey 反推 modelKey，只能从 fe_wf_model 反查
        try {
            List<Map<String, Object>> models = jdbcTemplate.queryForList(
                "SELECT model_key, version FROM fe_wf_model WHERE version = ? AND del_flag = 0 LIMIT 1",
                formVersion
            );
            if (!models.isEmpty()) {
                String modelKey = (String) models.get(0).get("model_key");
                return schemaParser.parseFromWfModel(modelKey, formVersion);
            }
        } catch (Exception e) {
            log.warn("[FormDataSave] 解析 fe_wf_model schema 失败: {}", e.getMessage());
        }
        return null;
    }

    /**
     * 写 fe_wf_instance_draft（兼容旧草稿逻辑）
     *
     * 并发安全：用 PostgreSQL 的 ON CONFLICT (definition_key, business_key) DO UPDATE 兜底
     * 取代 SELECT + UPDATE/INSERT 两步法。
     */
    void saveDraftRow(String formKey, String instId, Map<String, Object> formData, boolean isDraft, String operator) {
        if (!isDraft) return;  // 正式提交不写草稿表
        try {
            String json = objectMapper.writeValueAsString(formData);
            int rows = jdbcTemplate.update(
                "INSERT INTO fe_wf_instance_draft(definition_key, business_key, form_data, draft_data, create_user, create_by, create_time, update_by, update_time) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) "
                + "ON CONFLICT (definition_key, business_key) DO UPDATE SET "
                + "form_data = EXCLUDED.form_data, draft_data = EXCLUDED.draft_data, "
                + "update_by = EXCLUDED.update_by, update_time = EXCLUDED.update_time",
                formKey, instId, json, json, operator, operator,
                java.time.LocalDateTime.now(), operator, java.time.LocalDateTime.now()
            );
            // 原为 System.out —— 草稿表属兼容逻辑，
            // 成功走 debug 即可，失败已在 catch 里用 log.error 记录（含异常堆栈）。
            log.debug("[FormDataSave] fe_wf_instance_draft 写入/更新 {} 行 formKey={}, instId={}, jsonLen={}",
                rows, formKey, instId, json.length());
        } catch (Exception e) {
            // 草稿表是兼容旧逻辑（业务已切到物理表），失败不应阻塞主流程
            // 但要记录 ERROR 级别让运维能发现
            log.error("[FormDataSave] 写 fe_wf_instance_draft 失败（兼容逻辑）formKey={}, instId={}, err={}",
                formKey, instId, e.getMessage(), e);
        }
    }

    /**
     * 反推 formKey + formVersion
     */
    FormKeyResolution resolveFormKey(String instId, String procId) {
        try {
            List<Map<String, Object>> instInfo = jdbcTemplate.queryForList(
                "SELECT form_id, proc_id, frm_ver FROM fe_wf_inst_info WHERE inst_id = ?", instId
            );
            if (!instInfo.isEmpty()) {
                Map<String, Object> row = instInfo.get(0);
                String formId = (String) row.get("form_id");
                Object frmVer = row.get("frm_ver");
                Integer version = null;
                if (frmVer != null) {
                    try { version = Integer.parseInt(frmVer.toString()); } catch (Exception ignored) {}
                }
                if (formId != null && !formId.isBlank() && version != null) {
                    return new FormKeyResolution("fd_" + formId, version);
                }
                // form_id 为空 → 退回 proc_id → fe_wf_proc_info
                String pid = (String) row.get("proc_id");
                if (pid != null) {
                    List<Map<String, Object>> procInfo = jdbcTemplate.queryForList(
                        "SELECT formid, frmver FROM fe_wf_proc_info WHERE proc_id = ?", pid
                    );
                    if (!procInfo.isEmpty() && procInfo.get(0).get("formid") != null) {
                        Object fver = procInfo.get(0).get("frmver");
                        Integer fv = null;
                        if (fver != null) {
                            try { fv = Integer.parseInt(fver.toString()); } catch (Exception ignored) {}
                        }
                        if (fv != null) {
                            return new FormKeyResolution("fd_" + procInfo.get(0).get("formid"), fv);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[FormDataSave] resolveFormKey 失败: {}", e.getMessage());
        }
        return new FormKeyResolution(null, null);
    }

    /**
     * 兼容旧调用方（无 stepId）。新代码必须传 stepId。
     */
    @Deprecated
    public Map<String, Object> loadFormData(String formKey, Integer formVersion, String instId) {
        log.warn("[FormDataSave] loadFormData 旧入口被调用（无 stepId），强烈建议改用带 stepId 的重载 formKey={}, instId={}", formKey, instId);
        return loadFormData(formKey, formVersion, instId, null);
    }

    /**
     * 从物理业务表加载数据（按 inst_id + step_id）
     *
     * 共享/独立场景：
     *   - 独立模式：传 currentStepId → 读当前步骤的数据
     *   - 共享模式：传 shareStepId（源步骤 ID）→ 读源步骤的数据
     *
     * 找不到（返回 empty map）→ 前端显示空白表单（首次填写）。
     */
    /**
     * 表单绑定到具体步骤，加载时必须传 stepId。
     *   - stepId 为空 → 报错返回 empty（不 fallback 到 'legacy'，避免不同步骤读到同一行）
     */
    public Map<String, Object> loadFormData(String formKey, Integer formVersion, String instId, String stepId) {
        // 原为 System.out —— 读路径每次打开表单都会打，
        // 落 stdout 既绕过日志级别又无结构，落 log.debug 便于按 instId 定位。
        log.debug("[FormDataSave.loadFormData] formKey={} formVersion={} instId={} stepId={}",
            formKey, formVersion, instId, stepId);
        if (formKey == null) {
            log.warn("[FormDataSave.loadFormData] 拒绝: formKey 为空 instId={}, stepId={}", instId, stepId);
            return Collections.emptyMap();
        }
        if (instId == null || instId.isBlank()) {
            log.warn("[FormDataSave.loadFormData] 拒绝: instId 为空 formKey={}, stepId={}", formKey, stepId);
            return Collections.emptyMap();
        }
        if (stepId == null || stepId.isBlank()) {
            log.warn("[FormDataSave] loadFormData 拒绝: stepId 为空 formKey={}, instId={}", formKey, instId);
            return Collections.emptyMap();
        }
        FrmPhysicalTablePO po = migrationService.findActivePhysicalTable(formKey);
        if (po == null) {
            log.warn("[FormDataSave] 物理表不存在 formKey={}", formKey);
            return Collections.emptyMap();
        }
        int v = formVersion != null ? formVersion : po.getFormVersion();
        String tableName = po.getTableName();
        log.debug("[FormDataSave.loadFormData] 查物理表 {} (formKey={} v={} instId={} stepId={})",
            tableName, formKey, v, instId, stepId);
        Map<String, Object> row = dataRepository.findByInstIdAndStepId(formKey, v, instId, stepId);
        if (row == null || row.isEmpty()) {
            log.debug("[FormDataSave.loadFormData] 物理表无此行，返回空 map table={}", tableName);
            return Collections.emptyMap();
        }
        log.debug("[FormDataSave.loadFormData] 物理表返回 {} 列 table={}", row.size(), tableName);
        // 去掉 f_ 前缀、剥系统列、得到 {field → value}
        Map<String, Object> result = applyFieldRenameMapping(row, formKey);
        log.debug("[FormDataSave.loadFormData] 返回 {} 个业务字段: {}",
            result.size(), result.isEmpty() ? "(空)" : String.join(",", result.keySet()));

        // physical 子表回填
        //   语义：物理化后子表是唯一事实源——有记录回填数组（覆盖主表），无记录回填空数组
        //   （「清空明细」生效，主表历史 JSONB 残留不再"复活"）；loadSubTables 查询失败
        //   的字段不放 key，此处保留主表原值（安全兜底）。
        try {
            FormSchema schema = resolveSchema(formKey, v);
            if (schema != null && !FormSubTableManagerService.physicalFields(schema).isEmpty()) {
                Map<String, Object> sub = subTableDataService.loadSubTables(schema, instId, stepId);
                for (Map.Entry<String, Object> e : sub.entrySet()) {
                    result.put(e.getKey(), e.getValue() == null ? new ArrayList<>() : e.getValue());
                }
            }
        } catch (Exception e) {
            log.warn("[FormDataSave] 子表数据回填失败（忽略）: {}", e.getMessage());
        }
        return result;
    }

    /**
     * 把物理行按「同名字段关联映射」转成 {field → value}。
     *
     * <p><b>为什么必须有这一步</b>：用户删掉「备注」(Fabc) 又新建「备注」(Fxyz)，
     * 两者在库里是两列。没接线时新字段去找 {@code f_Fxyz} —— 该列不存在，
     * 于是历史值<b>静默变空</b>：不抛异常、不打 error，页面只表现为「数据没了」。
     * 关联后新组件读 {@code f_Fabc} 的列，历史值立即可见，无需数据迁移。</p>
     *
     * <p><b>为什么要反向映射</b>：本方法遍历的是「库里真实存在的列」，而映射表给的是
     * new_field → old_field（正向）。直接拿正向表去查列会全部落空，必须先反转成
     * old_field → new_field 才能逐列命中。</p>
     *
     * <p><b>为什么不能只看「新列是否存在」</b>：{@code ensurePhysicalTableAsync} 在保存内容时
     * 会为新组件自动 ADD COLUMN，因此物理行里新列（{@code f_Fxyz}）与实际存有历史值的旧列
     * （{@code f_Fabc}）<b>两列并存</b>，新列恒为 NULL。若按「新列存在就直读新列」处理，
     * 关联将永远不生效 —— 用户点了关联页面依旧空白，且没有任何报错（A9 端到端实测暴露，
     * 20261014）。正确判据是「新列<b>是否有值</b>」而非「是否存在」：
     * 新列有值以新列为准（关联后新写入的数据可见），新列为空才回退旧列历史值。</p>
     *
     * <p><b>降级方向</b>：映射表读不到就按「无映射」直读。多显示一个空字段，
     * 远好过整页表单报错；此时打 error 级日志，避免把「映射表挂了」伪装成「没有关联」。</p>
     *
     * @param row     物理表原始行，key 为真实列名（含 {@code f_} 前缀）
     * @param formKey 表单 key，用于查映射
     * @return {fieldName → value}，已剥掉 {@code f_} 前缀与系统列
     */
    private Map<String, Object> applyFieldRenameMapping(Map<String, Object> row, String formKey) {
        Map<String, String> renameMappings = Collections.emptyMap();
        try {
            Map<String, String> loaded = renameMapService.loadRenameMappings(formKey);
            if (loaded != null) {
                renameMappings = loaded;
            }
        } catch (Exception e) {
            log.error("[FormDataSave] 读取同名字段关联映射失败，降级为直读 formKey={}", formKey, e);
        }

        // 反转：old_field（真实列里存的 field 名）→ new_field（新组件当前用的 field 名）
        // 反转后遍历真实列时，历史列 f_Fabc 就能被识别为「它的值要交给 Fxyz 展示」。
        Map<String, String> oldColumnToNewField = new HashMap<>();
        for (Map.Entry<String, String> e : renameMappings.entrySet()) {
            if (e.getKey() != null && e.getValue() != null) {
                oldColumnToNewField.put(e.getValue(), e.getKey());
            }
        }

        // 被映射认领的「新字段」集合：这些 key 的值必须由映射统一裁决，不能在第一阶段直读落盘
        Set<String> mappedNewFields = new HashSet<>(oldColumnToNewField.values());

        // 第一阶段：先落盘「与映射无关」的列。
        // 必须与第二阶段拆开：row 是 LinkedHashMap，列序由 DDL 顺序决定，
        // 历史列 f_Fabc 与新列 f_Fxyz 谁先遍历到不确定。若在同一个循环里
        // 「历史列算出 Fxyz 的值」又「新列把 Fxyz 置空」，结果就依赖列序 ——
        // 新列排在后面时会把刚填好的历史值覆盖成 null（A9 单测实测捕获，20261014）。
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : row.entrySet()) {
            String k = e.getKey();
            if (k == null || !k.startsWith("f_")) {
                continue;
            }
            String fieldName = k.substring(2);
            // 历史字段的列：它的值要交给 newField 展示，留到第二阶段统一裁决
            if (oldColumnToNewField.containsKey(fieldName)) {
                continue;
            }
            // 新字段的列：同样留到第二阶段，由「新列是否有值」决定取谁
            if (mappedNewFields.contains(fieldName)) {
                continue;
            }
            // 无映射：列名剥掉 f_ 前缀即字段名，直读
            result.put(fieldName, e.getValue());
        }

        // 第二阶段：按映射表逐条裁决，每个 newField 只写一次 ⇒ 与 row 的列序无关。
        // 新列有值则以新列为准（关联后新填的数据不能被历史值盖掉）；
        // 新列为空（自动 ADD COLUMN 出来的空列）才回退历史值 ⇒ 历史值立即可见。
        for (Map.Entry<String, String> m : oldColumnToNewField.entrySet()) {
            String oldField = m.getKey();
            String newField = m.getValue();
            Object newColumnValue = row.get("f_" + newField);
            if (newColumnValue != null) {
                result.put(newField, newColumnValue);
            } else {
                result.put(newField, row.get("f_" + oldField));
            }
        }
        return result;
    }

    /**
     * 简单值对象
     */
    public static class FormKeyResolution {
        public String formKey;
        public Integer formVersion;
        public FormKeyResolution(String formKey, Integer formVersion) {
            this.formKey = formKey;
            this.formVersion = formVersion;
        }
    }
}