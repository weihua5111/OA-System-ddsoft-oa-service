package org.flowengine.form.application.formdata;

import com.fasterxml.jackson.databind.ObjectMapper;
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
     *   - JSONB 列用 `?::jsonb` 强转，避免 PG 拒绝 String → JSONB 的隐式转换
     *   - TIMESTAMP/DATE 列用 `?::timestamp / ?::date` 强转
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

        // 字段白名单：f_ 前缀 + 系统列
        List<FrmFieldMetaPO> fieldMetas = tableManager.getFieldMetas(tableName);
        Set<String> fCols = fieldMetas.stream()
            .map(FrmFieldMetaPO::getDbColumn)
            .collect(Collectors.toSet());

        // 系统列白名单
        Set<String> systemCols = Set.of(
            "inst_id", "proc_id", "proc_key", "step_id", "step_key", "task_id",
            "form_id", "form_key", "form_version", "starter", "dept_id",
            "data_status", "business_status",
            "create_by", "update_by", "submit_time",
            "tenant_id"
        );
        Set<String> allowed = new HashSet<>(fCols);
        allowed.addAll(systemCols);

        // 过滤 + 转换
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
        // 自动填充
        safeData.putIfAbsent("inst_id", instId);
        safeData.putIfAbsent("form_key", formKey);
        safeData.putIfAbsent("form_version", version);
        safeData.putIfAbsent("update_time", LocalDateTime.now());
        if (!safeData.containsKey("create_time")) {
            safeData.put("create_time", LocalDateTime.now());
        }

        // 构造 UPSERT SQL
        // PostgreSQL: INSERT ... ON CONFLICT (inst_id) DO UPDATE SET ...
        // 对 JSONB/TIMESTAMP/DATE 列加 ?::type 强制转换
        Map<String, String> typeCastMap = new HashMap<>();
        for (FrmFieldMetaPO f : fieldMetas) {
            typeCastMap.put(f.getDbColumn(), f.getDbType());
        }

        List<String> cols = new ArrayList<>(safeData.keySet());
        StringBuilder sql = new StringBuilder("INSERT INTO ");
        sql.append(FormTableManagerService.quoteIdent(tableName)).append(" (");
        sql.append(String.join(", ", cols.stream().map(FormTableManagerService::quoteIdent).toArray(String[]::new)));
        sql.append(") VALUES (");
        // 根据字段类型决定是否加 ::type
        String[] placeholders = cols.stream().map(c -> {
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
        sql.append(String.join(", ", placeholders));
        // 20260724-重构：ON CONFLICT 子句改用 (inst_id, step_id) 双键
        //   - 共享模式：所有共享步骤 stepId 相同 → 命中同一行 UPDATE
        //   - 独立模式：每个步骤 stepId 不同 → 各自 INSERT/UPDATE
        sql.append(") ON CONFLICT (inst_id, step_id) DO UPDATE SET ");
        // 不更新 create_time 和 create_by
        List<String> updateClauses = new ArrayList<>();
        for (String c : cols) {
            if (c.equals("create_time") || c.equals("create_by")) continue;
            updateClauses.add(FormTableManagerService.quoteIdent(c) + " = EXCLUDED." + FormTableManagerService.quoteIdent(c));
        }
        sql.append(String.join(", ", updateClauses));

        // 构造参数（按 cols 顺序）
        Object[] args = cols.stream()
            .map(c -> convertForJdbc(c, safeData.get(c), fieldMetas))
            .toArray();

        try {
            int rows = jdbcTemplate.update(sql.toString(), args);
            log.debug("[FormDataRepository] UPSERT 成功: table={}, inst_id={}, step_id={}, rows={}",
                tableName, instId, stepId, rows);

            // 20260724-新增：物理表调试日志（区分 INSERT vs UPDATE）
            if (DEBUG) {
                // 先检查写入前是否存在（best-effort，不影响性能）
                Integer existCount = null;
                try {
                    existCount = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM " + FormTableManagerService.quoteIdent(tableName)
                            + " WHERE inst_id = ? AND step_id = ? AND del_flag = 0",
                        Integer.class, instId, stepId);
                } catch (Exception ignore) {
                    // 表可能还没建好（schema 错误），不影响主流程
                }
                String opType = (existCount != null && existCount > 0) ? "UPDATE" : "INSERT";
                log.info("[FormDataRepository:DEBUG] ┌─ UPSERT ───────────────────────");
                log.info("[FormDataRepository:DEBUG] │ table          = {}", tableName);
                log.info("[FormDataRepository:DEBUG] │ formKey        = {}_v{}", formKey, version);
                log.info("[FormDataRepository:DEBUG] │ instId         = {}", instId);
                log.info("[FormDataRepository:DEBUG] │ stepId         = {}", stepId);
                log.info("[FormDataRepository:DEBUG] │ operation      = {}", opType);
                log.info("[FormDataRepository:DEBUG] │ affectedRows   = {}", rows);
                log.info("[FormDataRepository:DEBUG] │ colCount       = {}", cols.size());
                log.info("[FormDataRepository:DEBUG] └─────────────────────────────────");
            }
            return rows > 0;
        } catch (Exception e) {
            log.error("[FormDataRepository] UPSERT 失败: table={}, inst_id={}, step_id={}",
                tableName, instId, stepId, e);
            throw new RuntimeException("物理表写入失败: " + e.getMessage(), e);
        }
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
            String sql = "SELECT * FROM " + FormTableManagerService.quoteIdent(tableName)
                + " WHERE inst_id = ? AND step_id = ? AND del_flag = 0";
            List<Map<String, Object>> list = jdbcTemplate.queryForList(sql, instId, stepId);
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
            String sql = "SELECT * FROM " + FormTableManagerService.quoteIdent(tableName)
                + " WHERE del_flag = 0 ORDER BY id DESC LIMIT ?::int";
            return jdbcTemplate.queryForList(sql, safeLimit);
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
        int rows = jdbcTemplate.update(
            "UPDATE " + FormTableManagerService.quoteIdent(tableName) +
                " SET del_flag = 1, update_time = ? WHERE inst_id = ?",
            LocalDateTime.now(), instId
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