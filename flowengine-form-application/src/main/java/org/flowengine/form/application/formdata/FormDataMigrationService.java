package org.flowengine.form.application.formdata;

import org.flowengine.form.infrastructure.persistence.po.FrmMigrationLogPO;
import org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.form.infrastructure.mapper.FrmMigrationLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 20260723-数据迁移服务
 *
 * 启动时跑（ApplicationReadyEvent），把历史数据从两个地方迁到物理业务表：
 *   1. fe_wf_instance_draft（草稿）
 *   2. act_ru_variable + act_hi_varinst（已提交）
 *
 * 设计要点：
 *   - 幂等（按 inst_id UNIQUE + ON CONFLICT DO NOTHING）
 *   - 异步，不阻塞应用启动
 *   - 失败隔离（一行失败不影响整体）
 *   - 写 fe_frm_migration_log
 *
 * @author 陈伟华
 */
@Service
public class FormDataMigrationService {

    private static final Logger log = LoggerFactory.getLogger(FormDataMigrationService.class);

    /**
     * 启动迁移用线程池（避免裸 Thread 资源不可控）
     * - 核心 1（迁移是单线程序列做）
     * - 最大 2（允许系统启动并发）
     * - CallerRunsPolicy：万一队列满，让 EventListener 线程直接跑（阻塞启动但保证不丢任务）
     * - JVM shutdown 时 graceful shutdown
     */
    private static final java.util.concurrent.ExecutorService MIGRATION_EXECUTOR =
        new java.util.concurrent.ThreadPoolExecutor(
            1, 2,
            60L, java.util.concurrent.TimeUnit.SECONDS,
            new java.util.concurrent.LinkedBlockingQueue<>(4),
            r -> {
                Thread t = new Thread(r, "form-migration-" + System.currentTimeMillis());
                t.setDaemon(true);
                return t;
            },
            new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy()
        );

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("[FormDataMigration] JVM 关闭，等待迁移任务结束...");
            MIGRATION_EXECUTOR.shutdown();
            try {
                if (!MIGRATION_EXECUTOR.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS)) {
                    log.warn("[FormDataMigration] 迁移任务 30s 未完成，强制关闭");
                    MIGRATION_EXECUTOR.shutdownNow();
                }
            } catch (InterruptedException e) {
                MIGRATION_EXECUTOR.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }, "form-migration-shutdown"));
    }

    private final JdbcTemplate jdbcTemplate;
    private final FormTableManagerService tableManager;
    private final FormSchemaParser schemaParser;
    private final FormDataRepository dataRepository;
    private final FrmMigrationLogMapper migrationLogMapper;
    /**
     * self-injection 用于跨方法调 @Transactional（同类内调用不经过 Spring AOP 代理）
     * 通过 ApplicationContext 拿到自己的代理对象
     */
    private FormDataMigrationService self;

    /**
     * 启动时是否自动跑一遍历史数据迁移（20261117-chenweihua 新增开关）。
     *
     * 【为什么需要】这项迁移挂在 ApplicationReadyEvent 上，一启动就在后台
     * ensureAllPhysicalTables() / 迁移草稿与流程变量 —— 会写库，并且和后端刚就绪时
     * 的用户请求抢数据库连接与 CPU，是「启动完头两分钟很慢」的一部分。
     * 本机开发每次重启都跑一遍没有意义（数据早已迁完），因此 dev 关掉。
     *
     * 【默认值】缺省 true = 保持线上既有行为不变，只有显式配置 false 才跳过；
     * 需要补迁历史数据时把它改回 true 或注入同名环境变量即可。
     */
    @Value("${flowengine.form.migration-on-startup:true}")
    private boolean migrationOnStartup = true;

    @Autowired
    public FormDataMigrationService(JdbcTemplate jdbcTemplate,
                                    FormTableManagerService tableManager,
                                    FormSchemaParser schemaParser,
                                    FormDataRepository dataRepository,
                                    FrmMigrationLogMapper migrationLogMapper,
                                    org.springframework.context.ApplicationContext applicationContext) {
        this.jdbcTemplate = jdbcTemplate;
        this.tableManager = tableManager;
        this.schemaParser = schemaParser;
        this.dataRepository = dataRepository;
        this.migrationLogMapper = migrationLogMapper;
        // self 注入（拿代理对象，使 @Transactional 生效）
        try {
            this.self = applicationContext.getBean(FormDataMigrationService.class);
        } catch (Exception e) {
            this.self = this;
        }
    }

    /**
     * 启动时自动跑迁移（不阻塞）
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onAppReady() {
        // 本机开发默认关闭（dev 配置 flowengine.form.migration-on-startup=false）：
        // 迁移早已完成，每次重启再跑一遍只会写库、并与刚就绪的用户请求抢资源。
        if (!migrationOnStartup) {
            log.info("[FormDataMigration] 已关闭启动迁移（flowengine.form.migration-on-startup=false），本次跳过");
            return;
        }
        MIGRATION_EXECUTOR.submit(() -> {
            try {
                log.info("[FormDataMigration] 启动迁移任务...");
                tableManager.refreshCache();
                ensureAllPhysicalTables();
                migrateDrafts();
                migrateFlowableVariables();
                log.info("[FormDataMigration] 启动迁移完成");
            } catch (Exception e) {
                log.error("[FormDataMigration] 启动迁移失败", e);
            }
        });
    }

    /**
     * 给每个 form_design/form_design_content / fe_wf_model 确保物理表
     */
    public void ensureAllPhysicalTables() {
        // 1. form_design_content → formKey = fd_<formId>，version = form_version
        List<Map<String, Object>> formDesigns;
        try {
            formDesigns = jdbcTemplate.queryForList(
                "SELECT DISTINCT form_id, MAX(form_version) AS max_ver FROM form_design_content " +
                "WHERE del_flag = 0 GROUP BY form_id"
            );
        } catch (Exception e) {
            log.warn("[FormDataMigration] 读 form_design_content 失败: {}", e.getMessage());
            formDesigns = Collections.emptyList();
        }
        int count = 0;
        for (Map<String, Object> row : formDesigns) {
            try {
                Integer formId = (Integer) row.get("form_id");
                Integer maxVer = (Integer) row.get("max_ver");
                if (formId == null || maxVer == null) continue;
                FormSchema schema = schemaParser.parseFromFormDesign(formId, maxVer);
                // 确保每个版本都有表
                List<Integer> versions = jdbcTemplate.queryForList(
                    "SELECT DISTINCT form_version FROM form_design_content WHERE form_id = ? AND del_flag = 0",
                    Integer.class, formId
                );
                for (Integer v : versions) {
                    FormSchema s = schemaParser.parseFromFormDesign(formId, v);
                    tableManager.ensurePhysicalTable(s);
                    count++;
                }
            } catch (Exception e) {
                log.warn("[FormDataMigration] formDesign 建表失败: formId={}, err={}", row.get("form_id"), e.getMessage());
            }
        }

        // 2. fe_wf_model.form_json（流程内置表单）
        try {
            List<Map<String, Object>> models = jdbcTemplate.queryForList(
                "SELECT model_key, version, form_json, model_name FROM fe_wf_model " +
                "WHERE del_flag = 0 AND form_json IS NOT NULL AND form_json != ''"
            );
            for (Map<String, Object> m : models) {
                String modelKey = (String) m.get("model_key");
                Integer ver = (Integer) m.get("version");
                try {
                    FormSchema schema = schemaParser.parseFromWfModel(modelKey, ver);
                    if (schema.getFields() != null && !schema.getFields().isEmpty()) {
                        tableManager.ensurePhysicalTable(schema);
                        count++;
                    }
                } catch (Exception e) {
                    log.warn("[FormDataMigration] wfModel 建表失败: modelKey={}, err={}", modelKey, e.getMessage());
                }
            }
        } catch (Exception e) {
            log.warn("[FormDataMigration] 读 fe_wf_model 失败: {}", e.getMessage());
        }
        log.info("[FormDataMigration] 物理表初始化完成 count={}", count);
    }

    /**
     * 迁移 fe_wf_instance_draft 草稿数据
     *
     * 性能 / 健壮性：
     *   - **Keyset 分页**（WHERE id > lastId ORDER BY id LIMIT batchSize）：
     *     避免大表 OFFSET 性能崩塌，单批 500 条
     *   - 失败隔离：单条失败记日志，整体继续
     *
     * 20260801-源处理：表单绑定到具体步骤，迁移时必须能解析出 stepId。
     *   - 优先从 fe_wf_inst_info.current_step_id 取（流程当前步骤）
     *   - 兜底：尝试从 fe_wf_inst_step 取（按时间倒序第一条）
     *   - 都拿不到 → 记日志跳过，绝不写空 stepId 行
     */
    public int migrateDrafts() {
        int migrated = 0;
        int batchSize = 500;
        long lastId = 0L;
        int batchCount = 0;
        try {
            while (true) {
                final long startAfter = lastId;
                List<Map<String, Object>> drafts = jdbcTemplate.queryForList(
                    "SELECT id, definition_key, business_key, form_data, draft_data, create_user " +
                        "FROM fe_wf_instance_draft WHERE id > ? ORDER BY id LIMIT ?",
                    startAfter, batchSize
                );
                if (drafts.isEmpty()) break;
                batchCount++;

                for (Map<String, Object> d : drafts) {
                    String formKey = (String) d.get("definition_key");
                    String businessKey = (String) d.get("business_key");
                    String formData = (String) d.get("form_data");
                    String draftData = (String) d.get("draft_data");
                    Number idNum = (Number) d.get("id");
                    if (idNum != null) lastId = Math.max(lastId, idNum.longValue());
                    if (formKey == null) continue;

                    // 解析 stepId（源处理：必须有 stepId）
                    String stepId = resolveInstStepId(businessKey);
                    if (stepId == null || stepId.isBlank()) {
                        log.warn("[FormDataMigration] 跳过: 无法解析 stepId formKey={}, businessKey={}, draftId={}",
                            formKey, businessKey, d.get("id"));
                        continue;
                    }

                    FrmPhysicalTablePO po = findActivePhysicalTable(formKey);
                    if (po == null) {
                        log.warn("[FormDataMigration] 找不到物理表 formKey={}", formKey);
                        continue;
                    }
                    try {
                        Map<String, Object> bizData = parseJsonSafely(formData);
                        if (bizData == null) bizData = parseJsonSafely(draftData);
                        if (bizData == null) bizData = new HashMap<>();

                        bizData.putIfAbsent("inst_id", businessKey != null ? businessKey : "draft_" + d.get("id"));
                        bizData.put("starter", d.get("create_user"));
                        bizData.put("data_status", "draft");
                        bizData.put("step_id", stepId);  // 20260801-显式设 step_id

                        final String instId = (String) bizData.get("inst_id");
                        boolean ok = dataRepository.upsertByInstIdAndStepId(
                            po.getFormKey(), po.getFormVersion(),
                            instId, stepId,
                            bizData
                        );
                        writeLog(po, instId, "DRAFT", ok, bizData.size(), 0, null);
                        if (ok) migrated++;
                    } catch (Exception e) {
                        writeLog(po, String.valueOf(d.get("id")), "DRAFT", false, 0, 0, e.getMessage());
                    }
                }

                if (batchCount % 10 == 0) {
                    log.info("[FormDataMigration] migrateDrafts 批次 {}: 累计 {}, lastId={}",
                        batchCount, migrated, lastId);
                }
                if (drafts.size() < batchSize) break;
            }
        } catch (Exception e) {
            log.error("[FormDataMigration] migrateDrafts 失败", e);
        }
        log.info("[FormDataMigration] 草稿迁移完成: {}, 总批次={}, lastId={}", migrated, batchCount, lastId);
        return migrated;
    }

    /**
     * 迁移 act_ru_variable（运行时）+ act_hi_varinst（历史）
     *
     * 关键设计：
     *   - **Keyset 分页**：按 act_hi_procinst.ID_ / act_ru_execution.ID_ 分批，
     *     避免大表 SELECT 全量
     *   - 同时读 TEXT_/LONG_/DOUBLE_ 三种类型
     *   - 用 putIfAbsent：先迁 HI 再迁 RU 时，RU 不覆盖 HI
     *   - 错误隔离：单条失败不影响整体
     */
    public int migrateFlowableVariables() {
        return migrateFlowableVariablesHI() + migrateFlowableVariablesRU();
    }

    private int migrateFlowableVariablesHI() {
        int migrated = 0;
        int batchSize = 500;
        long lastExecId = 0L;
        try {
            while (true) {
                final long startAfter = lastExecId;
                List<Map<String, Object>> execs = jdbcTemplate.queryForList(
                    "SELECT e.ID_ AS exec_id, e.PROC_INST_ID_ AS inst_id, e.PROC_DEF_ID_ AS proc_id " +
                        "FROM act_hi_procinst e WHERE e.ID_ > ? ORDER BY e.ID_ LIMIT ?",
                    startAfter, batchSize
                );
                if (execs.isEmpty()) break;

                Map<String, String> procIdByInst = new LinkedHashMap<>();
                List<String> instIds = new ArrayList<>();
                for (Map<String, Object> e : execs) {
                    String instId = (String) e.get("inst_id");
                    String procId = (String) e.get("proc_id");
                    Number execId = (Number) e.get("exec_id");
                    if (execId != null) lastExecId = Math.max(lastExecId, execId.longValue());
                    if (instId == null || procIdByInst.containsKey(instId)) continue;
                    procIdByInst.put(instId, procId);
                    instIds.add(instId);
                }

                if (instIds.isEmpty()) {
                    if (execs.size() < batchSize) break;
                    continue;
                }

                String inClause = String.join(",", Collections.nCopies(instIds.size(), "?"));
                List<Map<String, Object>> vars = jdbcTemplate.queryForList(
                    "SELECT v.NAME_, v.TEXT_, v.DOUBLE_, v.LONG_, v.PROC_INST_ID_ AS inst_id " +
                        "FROM act_hi_varinst v " +
                        "WHERE v.PROC_INST_ID_ IN (" + inClause + ") " +
                        "  AND v.NAME_ NOT IN ('instId','starter','_draft_version') " +
                        "  AND (v.TEXT_ IS NOT NULL OR v.LONG_ IS NOT NULL OR v.DOUBLE_ IS NOT NULL)",
                    instIds.toArray()
                );

                Map<String, Map<String, Object>> byInst = new LinkedHashMap<>();
                for (Map<String, Object> v : vars) {
                    String instId = (String) v.get("inst_id");
                    String name = (String) v.get("NAME_");
                    Object value = extractVarValue(v);
                    if (instId == null || name == null || value == null) continue;
                    byInst.computeIfAbsent(instId, k -> new LinkedHashMap<>()).put(name, value);
                }

                for (Map.Entry<String, Map<String, Object>> e : byInst.entrySet()) {
                    String instId = e.getKey();
                    String procId = procIdByInst.get(instId);
                    if (migrateInst(instId, procId, e.getValue(), "FLOWABLE_HI")) migrated++;
                }

                if (execs.size() < batchSize) break;
            }
        } catch (Exception ex) {
            log.warn("[FormDataMigration] 迁 act_hi_varinst 失败: {}", ex.getMessage());
        }
        log.info("[FormDataMigration] HI 迁移完成: {}", migrated);
        return migrated;
    }

    private int migrateFlowableVariablesRU() {
        int migrated = 0;
        int batchSize = 500;
        long lastExecId = 0L;
        try {
            while (true) {
                final long startAfter = lastExecId;
                List<Map<String, Object>> execs = jdbcTemplate.queryForList(
                    "SELECT e.ID_ AS exec_id, e.PROC_INST_ID_ AS inst_id, e.PROC_DEF_ID_ AS proc_id " +
                        "FROM act_ru_execution e WHERE e.ID_ > ? ORDER BY e.ID_ LIMIT ?",
                    startAfter, batchSize
                );
                if (execs.isEmpty()) break;

                Map<String, String> procIdByInst = new LinkedHashMap<>();
                List<String> instIds = new ArrayList<>();
                for (Map<String, Object> e : execs) {
                    String instId = (String) e.get("inst_id");
                    String procId = (String) e.get("proc_id");
                    Number execId = (Number) e.get("exec_id");
                    if (execId != null) lastExecId = Math.max(lastExecId, execId.longValue());
                    if (instId == null || procIdByInst.containsKey(instId)) continue;
                    procIdByInst.put(instId, procId);
                    instIds.add(instId);
                }

                if (instIds.isEmpty()) {
                    if (execs.size() < batchSize) break;
                    continue;
                }

                String inClause = String.join(",", Collections.nCopies(instIds.size(), "?"));
                List<Map<String, Object>> vars = jdbcTemplate.queryForList(
                    "SELECT v.NAME_, v.TEXT_, v.DOUBLE_, v.LONG_, e.PROC_INST_ID_ AS inst_id " +
                        "FROM act_ru_variable v " +
                        "JOIN act_ru_execution e ON v.EXECUTION_ID_ = e.ID_ " +
                        "WHERE e.PROC_INST_ID_ IN (" + inClause + ") " +
                        "  AND v.NAME_ NOT IN ('instId','starter','_draft_version') " +
                        "  AND (v.TEXT_ IS NOT NULL OR v.LONG_ IS NOT NULL OR v.DOUBLE_ IS NOT NULL)",
                    instIds.toArray()
                );

                Map<String, Map<String, Object>> byInst = new LinkedHashMap<>();
                for (Map<String, Object> v : vars) {
                    String instId = (String) v.get("inst_id");
                    String name = (String) v.get("NAME_");
                    Object value = extractVarValue(v);
                    if (instId == null || name == null || value == null) continue;
                    // RU 不覆盖已有
                    byInst.computeIfAbsent(instId, k -> new LinkedHashMap<>()).putIfAbsent(name, value);
                }

                for (Map.Entry<String, Map<String, Object>> e : byInst.entrySet()) {
                    String instId = e.getKey();
                    String procId = procIdByInst.get(instId);
                    if (migrateInst(instId, procId, e.getValue(), "FLOWABLE_RU")) migrated++;
                }

                if (execs.size() < batchSize) break;
            }
        } catch (Exception ex) {
            log.warn("[FormDataMigration] 迁 act_ru_variable 失败: {}", ex.getMessage());
        }
        log.info("[FormDataMigration] RU 迁移完成: {}", migrated);
        return migrated;
    }

    /**
     * 从 act_ru_variable / act_hi_varinst 行里提取变量值
     * 优先级：TEXT_ > LONG_ > DOUBLE_（Flowable 用列名区分类型）
     */
    private Object extractVarValue(Map<String, Object> row) {
        Object text = row.get("TEXT_");
        if (text != null && !text.toString().isEmpty()) return text;
        Object longVal = row.get("LONG_");
        if (longVal != null) return longVal;
        Object doubleVal = row.get("DOUBLE_");
        if (doubleVal != null) return doubleVal;
        return null;
    }

    /**
     * 迁移单个流程实例的变量
     *
     * 注：Spring 的 @Transactional 在同类内调用不生效（不走代理），
     * 这里用 REQUIRES_NEW 强行开新事务 → 失败回滚不影响其他实例。
     * 通过 self-injection 拿代理对象。
     */
    boolean migrateInst(String instId, String procId, Map<String, Object> vars, String source) {
        return self.migrateInstTransactional(instId, procId, vars, source);
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public boolean migrateInstTransactional(String instId, String procId, Map<String, Object> vars, String source) {
        try {
            // 找 formKey：通过 inst_id 查 fe_wf_inst_info.form_id / proc_id → fe_wf_proc_info
            String formKey = resolveFormKeyByInst(instId, procId);
            if (formKey == null) {
                log.debug("[FormDataMigration] 找不到表单 formKey instId={}", instId);
                return false;
            }
            // 20260801-源处理：必须解析出 stepId，否则拒绝写入
            String stepId = resolveInstStepId(instId);
            if (stepId == null || stepId.isBlank()) {
                log.warn("[FormDataMigration] 找不到 stepId, 跳过迁移 instId={}, source={}", instId, source);
                return false;
            }
            FrmPhysicalTablePO po = findActivePhysicalTable(formKey);
            if (po == null) return false;

            Map<String, Object> bizData = new LinkedHashMap<>();
            for (Map.Entry<String, Object> e : vars.entrySet()) {
                if (e.getValue() == null) continue;
                bizData.put("f_" + e.getKey(), e.getValue());
            }
            bizData.put("inst_id", instId);
            bizData.put("proc_id", procId == null ? "" : procId);
            bizData.put("step_id", stepId);  // 20260801-显式设 step_id
            bizData.put("form_key", formKey);
            bizData.put("form_version", po.getFormVersion());
            bizData.put("data_status", "submitted");
            bizData.putIfAbsent("create_time", LocalDateTime.now());
            bizData.putIfAbsent("update_time", LocalDateTime.now());
            bizData.putIfAbsent("del_flag", (short) 0);
            // 20261018-chenweihua-安全整改（M-7）：tenant_id 由硬编码 '000000' 改为真实租户号。
            // 动态数据表不过 MP 租户拦截器，租户号只能在此写入；固定 '000000' 会让所有租户的
            // 迁移数据互相可见。类型保持字符串：该列是 VARCHAR(20)。
            bizData.putIfAbsent("tenant_id", TenantHelper.getTenantIdOrDefault());

            boolean ok = dataRepository.upsertByInstIdAndStepId(formKey, po.getFormVersion(), instId, stepId, bizData);
            writeLog(po, instId, source, ok, vars.size(), 0, null);
            return ok;
        } catch (Exception e) {
            log.warn("[FormDataMigration] 迁移实例失败 instId={}, err={}", instId, e.getMessage());
            return false;
        }
    }

    /**
     * 通过流程实例找到 formKey
     */
    String resolveFormKeyByInst(String instId, String procId) {
        try {
            // 先看 fe_wf_inst_info.form_id
            List<Map<String, Object>> instInfo = jdbcTemplate.queryForList(
                "SELECT form_id, proc_id FROM fe_wf_inst_info WHERE inst_id = ?", instId
            );
            String formId = null;
            if (!instInfo.isEmpty()) {
                formId = (String) instInfo.get(0).get("form_id");
            }
            if (formId != null && !formId.isBlank()) {
                return "fd_" + formId;
            }
            // 退回 fe_wf_proc_info.formid（按 proc_id）
            if (procId != null) {
                List<Map<String, Object>> procInfo = jdbcTemplate.queryForList(
                    "SELECT formid FROM fe_wf_proc_info WHERE proc_id = ? LIMIT 1", procId
                );
                if (!procInfo.isEmpty() && procInfo.get(0).get("formid") != null) {
                    return "fd_" + procInfo.get(0).get("formid");
                }
            }
        } catch (Exception e) {
            log.warn("[FormDataMigration] resolveFormKeyByInst 失败: {}", e.getMessage());
        }
        return null;
    }

    /**
     * 找激活版本
     *
     * 优先级：
     *   1. activated=1 的版本（明确标记为主版本）
     *   2. 退回 MAX(form_version)
     *
     * 备注：activated 字段由 ensurePhysicalTable 在创建时写入，
     * 同 formKey 多版本时取 activated=1 的；都不为 1 时退回最新版本。
     */
    FrmPhysicalTablePO findActivePhysicalTable(String formKey) {
        try {
            // 先查 activated=1
            FrmPhysicalTablePO active = tableManager.listAllPhysicalTables().stream()
                .filter(p -> formKey.equals(p.getFormKey()))
                .filter(p -> p.getActivated() != null && p.getActivated() == 1)
                .findFirst().orElse(null);
            if (active != null) return active;
            // 退回最新
            return tableManager.listAllPhysicalTables().stream()
                .filter(p -> formKey.equals(p.getFormKey()))
                .max((a, b) -> {
                    Integer va = a.getFormVersion();
                    Integer vb = b.getFormVersion();
                    if (va == null && vb == null) return 0;
                    if (va == null) return -1;
                    if (vb == null) return 1;
                    return Integer.compare(va, vb);
                })
                .orElse(null);
        } catch (Exception e) {
            log.warn("[FormDataMigration] findActivePhysicalTable 失败 formKey={}: {}", formKey, e.getMessage());
            return null;
        }
    }

    /**
     * 20260801-新增：解析实例的 stepId（源处理：表单绑定到步骤，迁移时必须有 stepId）
     *
     * 解析策略（按优先级）：
     *   1. fe_wf_inst_info.current_step_id（流程当前步骤 —— 最准确）
     *   2. fe_wf_inst_step 表最近一条 step_id（流程步骤历史 —— 兜底）
     *   3. 都拿不到 → 返回 null（不允许 fallback 'legacy'）
     */
    String resolveInstStepId(String instId) {
        if (instId == null || instId.isBlank()) return null;
        try {
            // 1. 从 inst_info 取当前步骤
            List<Map<String, Object>> instInfoRows = jdbcTemplate.queryForList(
                "SELECT current_step_id FROM fe_wf_inst_info WHERE inst_id = ? AND del_flag = 0 LIMIT 1",
                instId
            );
            if (!instInfoRows.isEmpty()) {
                Object cur = instInfoRows.get(0).get("current_step_id");
                if (cur != null && !String.valueOf(cur).isBlank()) {
                    return String.valueOf(cur).trim();
                }
            }
            // 2. 兜底：从 inst_step 表取最近一条
            List<Map<String, Object>> stepRows = jdbcTemplate.queryForList(
                "SELECT step_id FROM fe_wf_inst_step WHERE inst_id = ? AND step_id IS NOT NULL AND step_id <> '' " +
                    "ORDER BY id DESC LIMIT 1",
                instId
            );
            if (!stepRows.isEmpty()) {
                Object sid = stepRows.get(0).get("step_id");
                if (sid != null && !String.valueOf(sid).isBlank()) {
                    return String.valueOf(sid).trim();
                }
            }
            return null;
        } catch (Exception e) {
            log.warn("[FormDataMigration] resolveInstStepId 失败 instId={}: {}", instId, e.getMessage());
            return null;
        }
    }

    /**
     * 安全解析 JSON 字符串为 Map
     */
    Map<String, Object> parseJsonSafely(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return MAPPER.readValue(json, Map.class);
        } catch (Exception e) {
            log.debug("[FormDataMigration] 草稿 JSON 解析失败: {}", e.getMessage());
            return null;
        }
    }

    void writeLog(FrmPhysicalTablePO po, String instId, String source, boolean success,
                  int migratedVars, int skippedVars, String error) {
        try {
            // po 可能 null（兜底）
            FrmMigrationLogPO logPo = new FrmMigrationLogPO();
            if (po != null) {
                logPo.setFormKey(po.getFormKey());
                logPo.setFormVersion(po.getFormVersion());
                logPo.setTargetTable(po.getTableName());
            } else {
                logPo.setTargetTable("unknown");
            }
            logPo.setInstId(instId);
            logPo.setSource(source);
            logPo.setSuccess((short) (success ? 1 : 0));
            logPo.setMigratedVars(migratedVars);
            logPo.setSkippedVars(skippedVars);
            logPo.setErrorMessage(error);
            logPo.setExecutedAt(LocalDateTime.now());
            migrationLogMapper.insert(logPo);
        } catch (Exception e) {
            log.warn("[FormDataMigration] 写迁移日志失败: {}", e.getMessage());
        }
    }

    /**
     * ObjectMapper 单例（避免每次 parseJsonSafely 都新建）
     */
    private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER = new com.fasterxml.jackson.databind.ObjectMapper();
}