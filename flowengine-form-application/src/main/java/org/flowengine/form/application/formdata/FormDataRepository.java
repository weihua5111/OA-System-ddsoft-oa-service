package org.flowengine.form.application.formdata;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 20260723-表单物理业务表 数据仓储
 *
 * 职责：对动态物理表（fe_frm_<formKey>_<v>）做 CRUD
 *   - 字段值做类型安全转换（前端可能传 string、number、bool）
 *   - 系统列（inst_id / proc_id / ...）由调用方传入或自动填充
 *   - 业务列（前端的 form 字段）按 f_<fieldName> 入库
 *   - 使用 UPSERT（ON CONFLICT）保证幂等
 *
 * @author 陈伟华
 */
@Service
public class FormDataRepository {

    private static final Logger log = LoggerFactory.getLogger(FormDataRepository.class);

    /**
     * 20260724-新增：物理表调试日志开关（与 FormDataSaveService.DEBUG 同源）
     */
    private static final boolean DEBUG = org.flowengine.form.application.formdata.FormDataSaveService.DEBUG;

    /**
     * 20261013-chenweihua: 系统列白名单（两个 upsert 共用）
     *
     * <p>这份名单必须与建表模板里的系统列保持同步。少加一个（如 {@code biz_key}），
     * 后果是调用方传入该列时被 {@link #filterToAllowedColumns} 当成非法列静默丢弃：
     * <b>SQL 不报错、数据不写入、日志只有 debug 级别</b>，用户表现为"字段没保存"。
     * 多加一个（如业务列名）则会被拼进 SQL，导致 SQL 错误或污染数据。</p>
     *
     * <p>注意 {@code biz_key} 是本次新增的：它与 form_key 一起构成业务唯一索引的冲突列，
     * 不在白名单里就永远传不进 INSERT，upsert 会退化成每次新增一行。</p>
     */
    private static final Set<String> SYSTEM_COLUMNS = Set.of(
        "inst_id", "proc_id", "proc_key", "step_id", "step_key", "task_id",
        "form_id", "form_key", "form_version", "starter", "dept_id",
        "data_status", "business_status",
        "create_by", "update_by", "submit_time",
        "tenant_id", "biz_key"
    );

    private final JdbcTemplate jdbcTemplate;
    private final FormTableManagerService tableManager;
    private final ObjectMapper objectMapper;

    @Autowired
    public FormDataRepository(JdbcTemplate jdbcTemplate,
                              FormTableManagerService tableManager,
                              ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.tableManager = tableManager;
        this.objectMapper = objectMapper;
    }

    /**
     * UPSERT 一行数据（按 inst_id）
     *
     * 关键设计：
     *   - 字段白名单（防 SQL 注入 & 字段污染）
     *   - JSONB 列用 ?::jsonb 强转，避免 PG 拒绝 String → JSONB 的隐式转换
     *   - TIMESTAMP/DATE 列用 ?::timestamp / ?::date 强转
     *   - create_by/create_time 在冲突时不被覆盖（保留原始创建信息）
     *
     * @param formKey     表单 key
     * @param version     表单版本
     * @param instId      流程实例 ID（唯一键）
     * @param bizData     业务数据：{f_xxx → value, ..., proc_id, starter, ...}
     * @return 是否写入成功
     */
    @Deprecated
    @Transactional
    public boolean upsertByInstId(String formKey, int version, String instId, Map<String, Object> bizData) {
        // 20260801-源处理：弃用。不带 stepId 的入口已废除，调用方必须传 stepId。
        throw new IllegalArgumentException("upsertByInstId 已废弃，必须改用 upsertByInstIdAndStepId(formKey, version, instId, stepId, bizData) —— 表单绑定到步骤，不能没有 stepId");
    }

    /**
     * 20260724-新增：按 (inst_id, step_id) 双键 UPSERT
     *
     * 替代原来的 upsertByInstId（仅按 inst_id）。
     * 关键差异：
     *   - 共享场景：所有共享步骤的 stepId 相同 → UPSERT 同一行（不同步骤写同一行）
     *   - 独立场景：每个步骤 stepId 不同 → 不同步骤各自一行
     *
     * 兼容性：
     *   - 老物理表 UNIQUE(inst_id)：本方法用 ON CONFLICT (inst_id, step_id) 会失败
     *     → FormDataSaveService.ensureTableForForm 已升级约束为 UNIQUE(inst_id, step_id)
     *   - 若老调用方仍传单参数版本，自动 fallback 到 'legacy'
     *
     * @param formKey    表单 key（fd_<id>）
     * @param version    表单版本
     * @param instId     流程实例 ID
     * @param stepId     步骤定义 ID（共享模式=源步骤，独立模式=当前步骤）
     * @param bizData    业务数据（必含 step_id = stepId，否则 upsert 用 EXCLUDED 写回）
     * @return true=成功
     */
    @Transactional
    public boolean upsertByInstIdAndStepId(String formKey, int version, String instId,
                                             String stepId, Map<String, Object> bizData) {
        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException("instId 不能为空");
        }
        // 20260801-源处理：表单绑定到步骤，stepId 必传。不允许 fallback 'legacy'。
        if (stepId == null || stepId.isBlank()) {
            throw new IllegalArgumentException("stepId 不能为空（表单绑定到具体步骤）");
        }
        String tableName = tableManager.getTableName(formKey, version);
        if (tableName == null) {
            log.warn("[FormDataRepository] 物理表不存在 formKey={}, version={}", formKey, version);
            return false;
        }

        // 20261013-chenweihua：字段白名单与系统列白名单抽到共用方法，与 upsertByBizKey 保持一致。
        //   两处各写一份白名单是典型的「改了一处忘了另一处」隐患：
        //   业务字段判定一旦漂移，同一个字段在流程链路能存、在独立链路存不进去，
        //   而且没有任何报错——只是字段静默丢失。
        List<FrmFieldMetaPO> fieldMetas = tableManager.getFieldMetas(tableName);
        Map<String, Object> safeData = filterToAllowedColumns(bizData, fieldMetas);

        // 自动填充
        safeData.putIfAbsent("inst_id", instId);
        safeData.putIfAbsent("form_key", formKey);
        safeData.putIfAbsent("form_version", version);
        safeData.putIfAbsent("update_time", LocalDateTime.now());
        if (!safeData.containsKey("create_time")) {
            safeData.put("create_time", LocalDateTime.now());
        }

        // 冲突谓词传 null：uk_frm_<hash>_inst_step 是普通（非部分）唯一约束，无谓词可写。
        // 写成 null 而不是 "" 是为了让「这个索引是部分的吗」在调用点一眼可见。
        return doUpsert(tableName, formKey, version, safeData, fieldMetas,
            List.of("inst_id", "step_id"),
            null,
            "inst_id=" + instId + ", step_id=" + stepId);
    }

    /**
     * 20261013-chenweihua: 按业务主键 upsert（表单驱动场景）
     *
     * <p>与 {@link #upsertByInstIdAndStepId} 的区别：后者要求流程上下文（instId + stepId 都非空），
     * 本方法只要求一个与流程无关的 bizKey，因此可在没有任何流程实例的场景下写入
     * （独立填报、数据收集、迁移导入等）。</p>
     *
     * <p><b>为什么 bizKey 可以为空而 instId 不行</b>：本方法的全部意义就是"无流程上下文也能写"。
     * 若这里也强制 bizKey 非空，独立场景就又退回到"必须先有流程实例"，等于没做 F4。
     * 真正的兜底在数据库：biz_key 可空 ⇒ 唯一索引不约束这些行 ⇒ 行为与迁移前一致，
     * 不会因为新代码而让原本能写的数据写不进去。</p>
     *
     * <p><b>create_time / create_by 不被覆盖</b>：与 instId 版本保持同一语义。
     * 一条业务数据被反复保存时，首次创建者是这条数据的创建者，
     * 每次保存都刷新 create_time 会让"这数据是谁什么时候建的"永久丢失。</p>
     *
     * @return 是否写入成功（影响行数 &gt; 0）
     */
    @Transactional
    public boolean upsertByBizKey(String formKey, int version, String bizKey,
                                   Map<String, Object> bizData) {
        String tableName = tableManager.getTableName(formKey, version);
        if (tableName == null) {
            log.warn("[FormDataRepository] 物理表不存在 formKey={}, version={}", formKey, version);
            return false;
        }

        List<FrmFieldMetaPO> fieldMetas = tableManager.getFieldMetas(tableName);
        Map<String, Object> safeData = filterToAllowedColumns(bizData, fieldMetas);

        // biz_key 走 putIfAbsent：调用方显式传入的 bizKey 优先（续写既有数据时必须显式传）
        safeData.putIfAbsent("form_key", formKey);
        safeData.putIfAbsent("form_version", version);
        if (bizKey != null && !bizKey.isBlank()) {
            safeData.putIfAbsent("biz_key", bizKey);
        }
        safeData.putIfAbsent("update_time", LocalDateTime.now());
        if (!safeData.containsKey("create_time")) {
            safeData.put("create_time", LocalDateTime.now());
        }

        // 谓词必须与物理表的部分唯一索引逐字一致（WHERE del_flag = 0）。
        // 漏了它，PG 推断不到 uk_frm_biz_* ⇒ 42P10「没有匹配ON CONFLICT说明的唯一或者排除约束」，
        // Spring 把它译成 BadSqlGrammarException ⇒ 非流程场景写入 100% 失败。
        // 20261014 由 A5 端到端实测暴露（此前 A5 从未跑过，所以一直是坏的）。
        return doUpsert(tableName, formKey, version, safeData, fieldMetas,
            List.of("form_key", "biz_key"),
            "del_flag = 0",
            "biz_key=" + bizKey);
    }

    /**
     * 20261013-chenweihua: 两个 upsert 共用的执行体
     *
     * <p>抽出这个方法的原因是：SQL 拼装里藏着两处极容易写错的细节 ——
     * ① 各类列的 {@code ?::type} 占位符强转；② ON CONFLICT 里必须跳过
     * create_time / create_by。复制一份就意味着将来改强转规则时会漏改一处，
     * 而漏改的那一处只表现为"某个类型的字段写入失败"，排查成本极高。</p>
     *
     * @param conflictColumns   ON CONFLICT 的冲突列（顺序与物理表的 partial unique index 对应）
     * @param conflictPredicate 索引谓词（如 {@code "del_flag = 0"}），普通唯一约束传 {@code null}。
     *                          <b>必须与物理表上索引的谓词逐字一致</b> —— PG 靠它推断用哪个唯一索引，
     *                          漏写会对部分索引报 42P10（见 {@link #upsertByBizKey} 调用点的说明）。
     *                          两个冲突列组合刚好一个来自普通约束、一个来自部分索引，所以这个参数
     *                          无法用常量替代，必须由调用方给。
     */
    private boolean doUpsert(String tableName, String formKey, int version,
                             Map<String, Object> safeData, List<FrmFieldMetaPO> fieldMetas,
                             List<String> conflictColumns, String conflictPredicate, String debugLabel) {
        // 20261110-chenweihua：物理表 id 是 BIGINT NOT NULL 且没有默认值（F9.2 已去掉 BIGSERIAL），
        // 而下面拼 SQL 的列清单只来自业务字段白名单，天然不含 id。
        // 不在这里补一个雪花 ID，任何一次 INSERT 都会报 23502「null value in column "id"」。
        // 用 MyBatis-Plus 的 IdWorker 是为了和 PO 的 IdType.ASSIGN_ID 用同一套雪花算法。
        // 已存在的行（走 ON CONFLICT UPDATE）不会被更新 id，见下面 DO UPDATE 的跳过逻辑。
        safeData.putIfAbsent("id", IdWorker.getId());
        // 20261129 P0-4：fe_frm_* 动态数据表豁免 MP 租户拦截器，租户值必须在这里落库。
        // 调用方显式传入 tenant_id 时保留原值；未传时回落到当前登录租户（无登录态回落默认租户）。
        // 漏了这一步会让后续带 tenant_id 谓词的读查询查不到刚写入的数据。
        safeData.putIfAbsent("tenant_id", TenantHelper.getTenantIdOrDefault());

        // 构造 UPSERT SQL
        Map<String, String> typeCastMap = new HashMap<>();
        for (FrmFieldMetaPO f : fieldMetas) {
            typeCastMap.put(f.getDbColumn(), f.getDbType());
        }

        List<String> cols = new ArrayList<>(safeData.keySet());
        StringBuilder sql = new StringBuilder("INSERT INTO ");
        sql.append(FormTableManagerService.quoteIdent(tableName)).append(" (");
        sql.append(String.join(", ", cols.stream().map(FormTableManagerService::quoteIdent).toArray(String[]::new)));
        sql.append(") VALUES (");
        sql.append(String.join(", ", buildPlaceholders(cols, typeCastMap)));
        // 20260724-重构：ON CONFLICT 子句改用冲突列（inst_id+step_id 或 form_key+biz_key）
        //   - 共享模式：所有共享步骤 stepId 相同 → 命中同一行 UPDATE
        //   - 独立模式：每个步骤 stepId 不同 → 各自 INSERT/UPDATE
        //   - biz_key 模式：与流程无关，同一业务数据始终落在同一行
        sql.append(") ON CONFLICT (")
           .append(String.join(", ", conflictColumns.stream().map(FormTableManagerService::quoteIdent).toArray(String[]::new)))
           .append(")");
        // 20261014-chenweihua：部分唯一索引必须带上与索引定义一致的谓词，否则 PG 推断不到它。
        if (conflictPredicate != null && !conflictPredicate.isBlank()) {
            sql.append(" WHERE ").append(conflictPredicate);
        }
        sql.append(" DO UPDATE SET ");
        // 不更新 create_time 和 create_by：见 doUpsert 的 Javadoc
        // 20261110-chenweihua：id 是主键，冲突更新时也不能改（否则等于把既有主键换掉）
        List<String> updateClauses = new ArrayList<>();
        for (String c : cols) {
            if (c.equals("id") || c.equals("create_time") || c.equals("create_by")) continue;
            updateClauses.add(FormTableManagerService.quoteIdent(c) + " = EXCLUDED." + FormTableManagerService.quoteIdent(c));
        }
        sql.append(String.join(", ", updateClauses));

        // 构造参数（按 cols 顺序）
        Object[] args = cols.stream()
            .map(c -> convertForJdbc(c, safeData.get(c), fieldMetas))
            .toArray();

        try {
            int rows = jdbcTemplate.update(sql.toString(), args);
            log.debug("[FormDataRepository] UPSERT 成功: table={}, {}, rows={}",
                tableName, debugLabel, rows);

            // 20260724-新增：物理表调试日志（区分 INSERT vs UPDATE）
            if (DEBUG) {
                // 先检查写入前是否存在（best-effort，不影响性能）
                Integer existCount = null;
                try {
                    existCount = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM " + FormTableManagerService.quoteIdent(tableName)
                            + " WHERE form_key = ? AND biz_key = ? AND del_flag = 0 AND tenant_id = ?",
                        Integer.class, formKey, safeData.get("biz_key"), TenantHelper.getTenantIdOrDefault());
                } catch (Exception ignore) {
                    // biz_key 列可能还没建（迁移未执行），不影响主流程
                }
                String opType = (existCount != null && existCount > 0) ? "UPDATE" : "INSERT";
                log.info("[FormDataRepository:DEBUG] ┌─ UPSERT ───────────────────────");
                log.info("[FormDataRepository:DEBUG] │ table          = {}", tableName);
                log.info("[FormDataRepository:DEBUG] │ formKey        = {}_v{}", formKey, version);
                log.info("[FormDataRepository:DEBUG] │ {}", debugLabel);
                log.info("[FormDataRepository:DEBUG] │ operation      = {}", opType);
                log.info("[FormDataRepository:DEBUG] │ affectedRows   = {}", rows);
                log.info("[FormDataRepository:DEBUG] │ colCount       = {}", cols.size());
                log.info("[FormDataRepository:DEBUG] └─────────────────────────────────");
            }
            return rows > 0;
        } catch (Exception e) {
            log.error("[FormDataRepository] UPSERT 失败: table={}, {}", tableName, debugLabel, e);
            throw new RuntimeException("物理表写入失败: " + e.getMessage(), e);
        }
    }

    /**
     * 20261013-chenweihua: 按字段白名单过滤并做类型安全转换
     *
     * <p>白名单 = 物理表元数据里的业务列（f_xxx）+ 固定系统列。白名单之外的一律丢弃：
     * 这是防 SQL 注入与字段污染的第一道闸门（列名会直接拼进 SQL 文本）。</p>
     *
     * <p><b>为什么 null 的业务字段要跳过、系统列不跳过</b>：业务字段为 null 通常意味着
     * "用户没填这个字段"，若照写会把已有值清掉（表单改了个字段就丢历史数据）；
     * 而系统列即使是 null 也是有意为之（如 inst_id 可空），必须写进去。</p>
     */
    private Map<String, Object> filterToAllowedColumns(Map<String, Object> bizData,
                                                        List<FrmFieldMetaPO> fieldMetas) {
        Set<String> fCols = fieldMetas.stream()
            .map(FrmFieldMetaPO::getDbColumn)
            .collect(Collectors.toSet());

        Set<String> systemCols = SYSTEM_COLUMNS;

        Set<String> allowed = new HashSet<>(fCols);
        allowed.addAll(systemCols);

        Map<String, Object> safeData = new LinkedHashMap<>();
        if (bizData != null) {
            for (Map.Entry<String, Object> e : bizData.entrySet()) {
                String k = e.getKey();
                if (k == null) continue;
                if (!allowed.contains(k)) {
                    log.debug("[FormDataRepository] 忽略非法列: {}", k);
                    continue;
                }
                Object v = e.getValue();
                // 业务字段且值为 null → 不写入，让 DEFAULT 生效（避免误覆盖老数据）
                // 系统列即使 null 也要写（如 step_id 可以是 null，但要存 null 不能跳过）
                if (v == null && !systemCols.contains(k)) {
                    log.debug("[FormDataRepository] 跳过 null 业务字段: {}", k);
                    continue;
                }
                v = safeConvert(k, v, fieldMetas);
                safeData.put(k, v);
            }
        }
        return safeData;
    }

    /**
     * 20261013-chenweihua: 生成 VALUES 段的占位符
     *
     * <p>这一段是本类最不能动的代码。列值是 {@code Object}，JDBC 传给 PG 时
     * 只能推断成 text，于是 PG 会报「column "f_xxx" is of type numeric but expression is of type text」。
     * 必须显式 {@code ?::type} 强转。业务字段的类型来自元数据，
     * 系统列的类型是固定的（写死在这里）。</p>
     */
    private String[] buildPlaceholders(List<String> cols, Map<String, String> typeCastMap) {
        return cols.stream().map(c -> {
            String dbType = typeCastMap.get(c);
            if (dbType == null) {
                // 系统列按类型判定
                if (c.equals("create_time") || c.equals("update_time") || c.equals("submit_time")) {
                    return "?::timestamp";
                }
                if (c.equals("form_version")) return "?::int";
                if (c.equals("del_flag")) return "?::smallint";
                // 20261013-变更：tenant_id 已由 BIGINT 改为 VARCHAR(20)，
                // 强转若还写 ?::bigint，PG 直接报 invalid input syntax for type bigint。
                // 见 V20261013__frm_tenant_id_varchar.sql。
                if (c.equals("tenant_id")) return "?::varchar";
                // 20261013-新增：biz_key 是新增的 varchar 系统列。
                // 不加显式强转时，PG 可能把它推成 text，与 varchar 比较时报
                // 「操作符不存在: character varying = text」。
                if (c.equals("biz_key")) return "?::varchar";
                return "?";
            }
            switch (dbType) {
                case "JSONB": return "?::jsonb";
                case "TIMESTAMP": return "?::timestamp";
                case "DATE": return "?::date";
                // 20261013-新增：TIME 是本次映射表新增的类型（timePicker 落 TIME）
                case "TIME": return "?::time";
                case "BIGINT": return "?::bigint";
                case "NUMERIC": return "?::numeric";
                case "SMALLINT": return "?::smallint";
                case "INT": return "?::int";
                default: return "?";
            }
        }).toArray(String[]::new);
    }

    /**
     * 按 instId 查一行
     *
     * 关键设计：
     *   - JSONB 列返回前自动 parse 成对象（前端拿到的是结构化数据而不是字符串）
     *   - TIMESTAMP 转 LocalDateTime
     *   - 失败兜底返回 empty map
     */
    public Map<String, Object> findByInstId(String formKey, int version, String instId) {
        // 20260724-兼容层：老调用方没传 stepId → 返回 'legacy' 行（与写入兼容）
        return findByInstIdAndStepId(formKey, version, instId, "legacy");
    }

    /**
     * 20260724-新增：按 (inst_id, step_id) 双键查询
     *
     * 关键设计：
     *   - 共享模式读：传 shareStepId（即源步骤 ID）→ 读源步骤的数据
     *   - 独立模式读：传 currentStepId → 读自己步骤的数据
     *   - 找不到（返回 empty）→ 表单显示空（用户首次填写）
     *
     * 兼容性：
     *   - 单参数版 findByInstId(...) 自动 fallback 到 stepId='legacy'，与老数据匹配
     */
    public Map<String, Object> findByInstIdAndStepId(String formKey, int version, String instId, String stepId) {
        String tableName = tableManager.getTableName(formKey, version);
        if (tableName == null) {
            log.debug("[FormDataRepository] 物理表不存在 formKey={}, version={}, 返回空", formKey, version);
            return Collections.emptyMap();
        }
        if (instId == null || instId.isBlank()) {
            log.warn("[FormDataRepository] instId 为空 formKey={}", formKey);
            return Collections.emptyMap();
        }
        // 20260801-源处理：stepId 为空不允许 fallback 'legacy'，直接返回空
        // （fallback 会让不同步骤读到同一行的'legacy'数据，互相覆盖）
        if (stepId == null || stepId.isBlank()) {
            log.warn("[FormDataRepository] stepId 为空 formKey={}, instId={}", formKey, instId);
            return Collections.emptyMap();
        }
        try {
            // 安全加固（20261113 审计 P1-05）：fe_frm_* 豁免 MP 租户拦截器，load 此前无租户条件，
            // 任意登录用户可跨租户读他人流程表单。补租户过滤闭合跨租户越权（同 appendScopeCondition 口径）。
            // 注：同租户内的办理人归属校验仍需流程参与人模型，见修复记录遗留项。
            String sql = "SELECT * FROM " + FormTableManagerService.quoteIdent(tableName)
                + " WHERE inst_id = ? AND step_id = ? AND del_flag = 0 AND tenant_id = ?";
            List<Map<String, Object>> list = jdbcTemplate.queryForList(sql, instId, stepId, TenantHelper.getTenantIdOrDefault());
            if (list.isEmpty()) {
                if (DEBUG) {
                    log.info("[FormDataRepository:DEBUG] ┌─ FIND ────────────────────────");
                    log.info("[FormDataRepository:DEBUG] │ table          = {}", tableName);
                    log.info("[FormDataRepository:DEBUG] │ formKey        = {}_v{}", formKey, version);
                    log.info("[FormDataRepository:DEBUG] │ instId         = {}", instId);
                    log.info("[FormDataRepository:DEBUG] │ stepId         = {}", stepId);
                    log.info("[FormDataRepository:DEBUG] │ result         = (empty)");
                    log.info("[FormDataRepository:DEBUG] └─────────────────────────────────");
                }
                return Collections.emptyMap();
            }

            Map<String, Object> raw = list.get(0);
            if (DEBUG) {
                log.info("[FormDataRepository:DEBUG] ┌─ FIND ────────────────────────");
                log.info("[FormDataRepository:DEBUG] │ table          = {}", tableName);
                log.info("[FormDataRepository:DEBUG] │ formKey        = {}_v{}", formKey, version);
                log.info("[FormDataRepository:DEBUG] │ instId         = {}", instId);
                log.info("[FormDataRepository:DEBUG] │ stepId         = {}", stepId);
                log.info("[FormDataRepository:DEBUG] │ result         = 1 row(s)");
                log.info("[FormDataRepository:DEBUG] │ step_id        = {}", raw.get("step_id"));
                log.info("[FormDataRepository:DEBUG] │ task_id        = {}", raw.get("task_id"));
                log.info("[FormDataRepository:DEBUG] │ data_status    = {}", raw.get("data_status"));
                log.info("[FormDataRepository:DEBUG] │ update_time    = {}", raw.get("update_time"));
                log.info("[FormDataRepository:DEBUG] └─────────────────────────────────");
            }
            return postProcessRow(formKey, version, raw);
        } catch (Exception e) {
            log.error("[FormDataRepository] findByInstIdAndStepId 失败: table={}, inst_id={}, step_id={}",
                tableName, instId, stepId, e);
            return Collections.emptyMap();
        }
    }

    /**
     * 20261013-chenweihua: 按业务主键查一行（表单驱动场景）
     *
     * <p>与 {@link #findByInstIdAndStepId} 的区别：后者要求流程上下文，
     * 本方法只要求 biz_key，因此独立填报等无流程场景也能读回自己的数据。</p>
     *
     * <p>读失败返回空 map（与本类既有读方法一致）：读路径可容错，
     * 但<b>日志必须是 error 级</b> —— 适配器吞异常会把「表不存在」「列不存在」
     * 伪装成「查无数据」，只看返回值的调用方永远发现不了。</p>
     */
    public Map<String, Object> findByBizKey(String formKey, int version, String bizKey) {
        String tableName = tableManager.getTableName(formKey, version);
        if (tableName == null) {
            log.debug("[FormDataRepository] 物理表不存在 formKey={}, version={}, 返回空", formKey, version);
            return Collections.emptyMap();
        }
        if (bizKey == null || bizKey.isBlank()) {
            log.warn("[FormDataRepository] bizKey 为空 formKey={}", formKey);
            return Collections.emptyMap();
        }
        try {
            // 20261129 P0-4：fe_frm_* 豁免 MP 租户拦截器，独立填报的 biz_key 读回必须显式带租户谓词。
            String sql = "SELECT * FROM " + FormTableManagerService.quoteIdent(tableName)
                + " WHERE form_key = ? AND biz_key = ? AND del_flag = 0 AND tenant_id = ?";
            List<Map<String, Object>> list = jdbcTemplate.queryForList(
                sql, formKey, bizKey, TenantHelper.getTenantIdOrDefault());
            if (list.isEmpty()) {
                return Collections.emptyMap();
            }
            return postProcessRow(formKey, version, list.get(0));
        } catch (Exception e) {
            log.error("[FormDataRepository] findByBizKey 失败: table={}, biz_key={}", tableName, bizKey, e);
            return Collections.emptyMap();
        }
    }

    /**
     * 后处理：从物理表读到的行 → 转给前端友好的格式
     *   - JSONB String → parse JsonNode/Map/List
     *   - Timestamp → ISO 8601 字符串
     *   - 其他原样
     *
     * 健壮性：
     *   - tableName 为 null 时直接返回原 raw（不做类型转换，避免 NPE）
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> postProcessRow(String formKey, int version, Map<String, Object> raw) {
        String tableName = tableManager.getTableName(formKey, version);
        Map<String, String> dbTypeMap;
        if (tableName == null) {
            // 元数据已被删除，但物理表还在
            // 仅做通用 TIMESTAMP 转字符串，JSONB 保持字符串（前端兼容）
            dbTypeMap = Collections.emptyMap();
        } else {
            List<FrmFieldMetaPO> metas = tableManager.getFieldMetas(tableName);
            dbTypeMap = metas.stream()
                .collect(Collectors.toMap(FrmFieldMetaPO::getDbColumn, FrmFieldMetaPO::getDbType, (a, b) -> a));
        }

        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : raw.entrySet()) {
            String k = e.getKey();
            Object v = e.getValue();
            String dbType = dbTypeMap.get(k);
            if (dbType != null) {
                if ("JSONB".equals(dbType)) {
                    if (v instanceof String) {
                        try {
                            v = objectMapper.readValue((String) v, Object.class);
                        } catch (Exception parseEx) {
                            log.warn("[FormDataRepository] JSONB parse 失败 col={}, 保留字符串: {}", k, parseEx.getMessage());
                        }
                    }
                } else if ("TIMESTAMP".equals(dbType)) {
                    if (v instanceof Timestamp) {
                        v = ((Timestamp) v).toLocalDateTime().toString();
                    }
                } else if ("DATE".equals(dbType)) {
                    if (v instanceof java.sql.Date) {
                        v = ((java.sql.Date) v).toString();
                    }
                }
            } else if (v instanceof Timestamp) {
                // 系统列时间戳也转 LocalDateTime
                v = ((Timestamp) v).toLocalDateTime().toString();
            }
            out.put(k, v);
        }
        return out;
    }

    /**
     * 列出某物理表的所有数据（管理员用）
     *
     * 安全：
     *   - limit 强制 [1, 10000] 防止恶意大 limit 拖垮 DB
     *   - LIMIT 也用 ?::int 强制类型（避免 PG 类型推导错）
     *   - 用 PG 原生 cursored fetch + queryForList（10000 行内安全）
     */
    public List<Map<String, Object>> listAll(String formKey, int version, Integer limit) {
        int safeLimit = (limit == null || limit <= 0) ? 100
            : Math.min(limit, 10_000);  // 上限防爆
        String tableName = tableManager.getTableName(formKey, version);
        if (tableName == null) return Collections.emptyList();
        try {
            // 安全加固（20261113 审计 P1-07）：fe_frm_* 豁免 MP 租户拦截器，listAll 此前无租户条件，
            // 持 workflow:formTable:list 者可跨租户读全表。现与 appendScopeCondition 同口径补租户过滤
            // （取不到租户回落 default-tenant-id，单租户部署结果不变）。
            String sql = "SELECT * FROM " + FormTableManagerService.quoteIdent(tableName)
                + " WHERE del_flag = 0 AND tenant_id = ? ORDER BY id DESC LIMIT ?::int";
            return jdbcTemplate.queryForList(sql, TenantHelper.getTenantIdOrDefault(), safeLimit);
        } catch (Exception e) {
            log.error("[FormDataRepository] listAll 失败: table={}", tableName, e);
            return Collections.emptyList();
        }
    }

    /**
     * 软删（按 inst_id）
     */
    @Transactional
    public boolean softDelete(String formKey, int version, String instId) {
        String tableName = tableManager.getTableName(formKey, version);
        if (tableName == null) return false;
        // 20261129 P0-4：软删同样必须限定租户，否则知道 inst_id 就能跨租户删除他人表单数据。
        int rows = jdbcTemplate.update(
            "UPDATE " + FormTableManagerService.quoteIdent(tableName) +
                " SET del_flag = 1, update_time = ? WHERE inst_id = ? AND tenant_id = ?",
            LocalDateTime.now(), instId, TenantHelper.getTenantIdOrDefault()
        );
        return rows > 0;
    }

    // ===================== 类型转换 =====================

    /**
     * 安全转换（按字段元数据）
     *
     * 边界情况处理：
     *   - VARCHAR 超长截断 + 转义
     *   - TIMESTAMP 支持 ISO 8601 (yyyy-MM-ddTHH:mm:ss) 和 PG 标准格式
     *   - JSONB 序列化失败保留 toString
     *   - NUMBER 类型异常 fallback 到原值 toString
     */
    private Object safeConvert(String colName, Object value, List<FrmFieldMetaPO> fieldMetas) {
        if (value == null) return null;
        FrmFieldMetaPO meta = fieldMetas.stream()
            .filter(f -> f.getDbColumn().equals(colName))
            .findFirst().orElse(null);
        if (meta == null) return value;  // 系统列，原样

        String dbType = meta.getDbType();
        try {
            switch (dbType) {
                case "VARCHAR": {
                    String s = value.toString();
                    int max = meta.getDbLength() != null ? meta.getDbLength() : 255;
                    if (s.length() > max) {
                        s = s.substring(0, max);
                        log.debug("[FormDataRepository] VARCHAR 截断 col={}, orig={}, max={}", colName, value.toString().length(), max);
                    }
                    return s;
                }
                case "TEXT":
                    return value.toString();
                case "BIGINT":
                    if (value instanceof Number) return ((Number) value).longValue();
                    if (value instanceof Boolean) return ((Boolean) value) ? 1L : 0L;
                    return Long.parseLong(value.toString().trim());
                case "NUMERIC":
                    if (value instanceof Number) return ((Number) value).doubleValue();
                    return Double.parseDouble(value.toString().trim());
                case "DATE":
                    if (value instanceof java.util.Date) return new java.sql.Date(((java.util.Date) value).getTime());
                    return java.sql.Date.valueOf(value.toString().trim().substring(0, 10));
                case "TIMESTAMP":
                    if (value instanceof LocalDateTime) return Timestamp.valueOf((LocalDateTime) value);
                    if (value instanceof java.util.Date) return new Timestamp(((java.util.Date) value).getTime());
                    // 支持 ISO 8601 (含 T) 和 PG 标准格式
                    String ts = value.toString().trim();
                    try {
                        return Timestamp.valueOf(ts);
                    } catch (Exception e1) {
                        // ISO 8601 → 替换 T 为空格 + 去掉时区后缀
                        try {
                            String normalized = ts.replace('T', ' ');
                            int dot = normalized.indexOf('.');
                            int plus = normalized.indexOf('+');
                            int minus = normalized.lastIndexOf('-');
                            int end = normalized.length();
                            if (plus > 8) end = Math.min(end, plus);
                            else if (dot > 0 && (minus > dot || plus < 0)) end = Math.min(end, minus);
                            normalized = normalized.substring(0, Math.min(end, 29));
                            return Timestamp.valueOf(normalized);
                        } catch (Exception e2) {
                            log.warn("[FormDataRepository] TIMESTAMP 转换失败 col={}, value={}, fallback", colName, ts);
                            return null;
                        }
                    }
                case "JSONB":
                    if (value instanceof String) {
                        // 验证是合法 JSON，非法就用 objectMapper 重写
                        String s = (String) value;
                        if (s.isEmpty()) return "{}";
                        try {
                            objectMapper.readTree(s);
                            return s;
                        } catch (Exception e) {
                            // 非合法 JSON 字符串 → 当字符串值重新包装为 JSON 字符串
                            try { return objectMapper.writeValueAsString(s); }
                            catch (Exception e2) { return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""; }
                        }
                    }
                    // Map / List / 任意对象 → 序列化为 JSON
                    if (value instanceof Map || value instanceof Collection || value.getClass().isArray()) {
                        try {
                            return objectMapper.writeValueAsString(value);
                        } catch (Exception e) {
                            log.warn("[FormDataRepository] JSONB 序列化失败 col={}, err={}, fallback to null", colName, e.getMessage());
                            return null;
                        }
                    }
                    // 其它基本类型 / POJO → 也尝试序列化
                    try {
                        return objectMapper.writeValueAsString(value);
                    } catch (Exception e) {
                        // 兜底：转字符串再包装为 JSON 字符串
                        log.warn("[FormDataRepository] JSONB 未知类型 col={}, type={}, fallback to toString",
                            colName, value.getClass().getName());
                        try {
                            return objectMapper.writeValueAsString(value.toString());
                        } catch (Exception e2) {
                            return null;
                        }
                    }
                case "SMALLINT":
                    if (value instanceof Boolean) return (short) (((Boolean) value) ? 1 : 0);
                    if (value instanceof Number) return ((Number) value).shortValue();
                    return Short.parseShort(value.toString().trim());
                default:
                    return value.toString();
            }
        } catch (Exception e) {
            log.warn("[FormDataRepository] 字段转换失败 col={}, value={}, 保留原值", colName, value, e);
            return value == null ? null : value.toString();
        }
    }

    /**
     * JDBC 参数转换（jdbcTemplate 需要正确的类型）
     */
    private Object convertForJdbc(String colName, Object value, List<FrmFieldMetaPO> fieldMetas) {
        if (value == null) return null;
        FrmFieldMetaPO meta = fieldMetas.stream()
            .filter(f -> f.getDbColumn().equals(colName))
            .findFirst().orElse(null);
        if (meta == null) {
            // 系统列
            if (value instanceof LocalDateTime) return Timestamp.valueOf((LocalDateTime) value);
            return value;
        }
        switch (meta.getDbType()) {
            case "TIMESTAMP":
                if (value instanceof LocalDateTime) return Timestamp.valueOf((LocalDateTime) value);
                return value;
            case "DATE":
                if (value instanceof java.sql.Date) return value;
                return value;
            default:
                return value;
        }
    }
}