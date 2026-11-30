package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.application.workflow.dto.AppBusinessPageQueryDTO;
import org.flowengine.workflow.application.workflow.vo.WorkflowModelVO;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 应用配置「预览业务表格」查询服务
 *
 * <p>2026-11-09 chenweihua：
 * 应用配置（fe_wf_model.kb_set）里选了一个步骤/表单后，业务数据实际存放在该表单的动态物理表
 * fe_frm_{formKey}_v{version} 中（每个流程实例、每个步骤一行，字段列名为 f_{fieldId}）。
 * 本服务把「流程实例表」和「表单物理表」按 inst_id 关联，提供：
 * <ol>
 *   <li>固定属性（标题/新建人/新建时间/分类/状态/步骤）分页列表；</li>
 *   <li>表单字段值（按配置展示的字段）；</li>
 *   <li>计算列底部合计（sum/avg）与动态数据卡片（sum/avg/count）；</li>
 *   <li>筛选下拉选项（新建人/分类/步骤）。</li>
 * </ol>
 *
 * 性能约定：分页、计数、聚合全部在数据库侧完成，只取当前页数据；表名与列名都先与
 * information_schema 白名单校验后再拼接（值一律走命名参数），避免 N+1 与 SQL 注入。
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "应用配置业务表格预览：跨流程实例表与动态表单物理表的分页/聚合查询，不适合拆成仓储端口")
public class AppBusinessQueryService {

    /** 表名/列名合法字符（PostgreSQL 标识符，杜绝 SQL 注入） */
    private static final Pattern SAFE_IDENTIFIER = Pattern.compile("^[A-Za-z0-9_]{1,64}$");
    /** 从 formId 末尾提取数字，例如 share_Activity_1t4e43w_2 -> 2 */
    private static final Pattern TRAILING_DIGITS = Pattern.compile("([0-9]+)$");
    /** 数值字符串白名单（文本列做求和时先做格式校验，避免 cast 报错） */
    private static final String NUMERIC_TEXT_REGEX = "^-?[0-9]+(\\.[0-9]+)?$";

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** JSON 解析器线程安全，用于把 jsonb 字段（多选/上传等）转成可读文本 */
    private static final ObjectMapper JSON = new ObjectMapper();

    private final NamedParameterJdbcTemplate namedJdbc;
    private final ModelApplicationService modelApplicationService;
    /** 复用待办人解析（当前登录用户 ID 归一），用于判断行是否属于「我待办」 */
    private final TaskSupportService taskSupportService;

    // ==================== 对外查询入口 ====================

    /**
     * 分页查询业务流程数据（含计算列合计、动态数据卡片统计值）
     */
    public Map<String, Object> queryPage(Long modelId, AppBusinessPageQueryDTO dto) {
        AppBusinessPageQueryDTO query = dto == null ? new AppBusinessPageQueryDTO() : dto;
        // 0. 服务端兜底门禁：未勾选「是否启用」的流程不允许查业务数据（不能只靠前端拦截）
        assertAppBusinessEnabled(modelId);

        WorkflowModelVO model = modelApplicationService.getModel(modelId);
        String procKey = model == null ? null : model.getModelKey();
        if (!StringUtils.hasText(procKey)) {
            throw new ServiceException("流程定义缺少 modelKey，无法查询业务数据");
        }

        // 业务分类兜底：实例表 business_type 多数为空，展示/筛选用流程定义的分类名称
        String modelCategory = resolveModelCategoryName(modelId);

        // 1. 定位表单物理表并读取列类型（后续用于拼接安全 SQL、判断数值列）
        FormTableMeta meta = resolveFormTableMeta(query);
        List<FieldColumn> fieldColumns = resolveFieldColumns(query.getColumns(), meta);
        List<FieldColumn> showColumns = new ArrayList<>();
        for (FieldColumn field : fieldColumns) {
            if (Boolean.TRUE.equals(field.def.getShow())) {
                showColumns.add(field);
            }
        }

        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1
                ? DEFAULT_PAGE_SIZE : Math.min(query.getPageSize(), MAX_PAGE_SIZE);

        MapSqlParameterSource params = new MapSqlParameterSource();
        // 2. 公共 FROM/JOIN 与 WHERE（分页、计数、聚合完全复用，保证统计口径一致）
        String fromJoin = " FROM fe_wf_inst_info i" + buildFormJoin(meta, query.getStepId(), params);
        // baseWhere 不含步骤条筛选：各步骤实例数要按「不受步骤条影响」的口径统计
        String baseWhere = buildWhere(procKey, query, fieldColumns, params, modelCategory);
        String stepKey = normalizeStepKey(query.getStepKey());
        String where = baseWhere + buildStepCondition(stepKey, params);

        // 3. 各步骤实例数（步骤条显示 "步骤名(数量)"），一次分组查询完成。
        //    没有表单字段搜索时 WHERE 不引用物理表别名 f，计数不需要关联表单物理表，
        //    直接扫实例表即可（省掉每个实例一次 LATERAL 子查询）。
        boolean needFormJoin = hasFieldFilter(query.getFieldFilters());
        String countFrom = needFormJoin ? fromJoin : " FROM fe_wf_inst_info i";
        Map<String, Long> allStepCounts = queryStepCounts(countFrom, baseWhere, params);
        // 3.1 当前步骤的实例总数直接从分组结果里取：步骤筛选恰好按 current_step_id/status 分区，
        //     口径与原来单独 COUNT(*) 完全一致，因此省掉一次全表计数扫描。
        long total = allStepCounts.getOrDefault(stepKey, 0L);
        // 3.2 只下发步骤条上真正展示的步骤计数（其它步骤算了也不用，减少响应体）
        Map<String, Long> stepCounts = trimStepCounts(allStepCounts, query.getStepKeys());

        // 4. 当前页数据
        StringBuilder select = new StringBuilder(
                "SELECT i.inst_id AS \"instId\", i.name AS \"title\", i.starter AS \"starter\","
                        + " i.business_type AS \"businessType\", i.status AS \"status\","
                        + " i.current_step_name AS \"currentStepName\", i.start_time AS \"startTime\"");
        for (FieldColumn field : showColumns) {
            // 列别名直接用 fieldId，前端按 fieldId 从 formData 里取值
            select.append(", f.").append(quote(field.column.name))
                    .append(" AS ").append(quote(field.def.getFieldId()));
        }
        select.append(fromJoin).append(where)
                .append(" ORDER BY i.start_time DESC NULLS LAST, i.id DESC LIMIT :limit OFFSET :offset");

        params.addValue("limit", pageSize);
        params.addValue("offset", (long) (pageNum - 1) * pageSize);
        List<Map<String, Object>> rawRows = namedJdbc.queryForList(select.toString(), params);

        // 5. 新建人/部门批量回填（避免逐行查用户表）
        Map<Long, UserInfo> users = resolveUsers(extractStarters(rawRows));
        // 5.1 当前用户在这批实例上的待办任务（有则前端显示【办理】，否则只显示【查看】）
        Map<String, PendingTask> pendingTasks = queryMyPendingTasks(rawRows);
        List<Map<String, Object>> rows = new ArrayList<>(rawRows.size());
        for (Map<String, Object> raw : rawRows) {
            rows.add(toRow(raw, showColumns, users, modelCategory, pendingTasks));
        }

        // 6. 计算列合计与动态数据卡片统计
        Map<String, Object> computedTotals = new LinkedHashMap<>();
        Map<String, Object> dynamicValues = new LinkedHashMap<>();
        queryAggregates(fromJoin, where, params, fieldColumns, computedTotals, dynamicValues);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", rows);
        result.put("total", total);
        result.put("computedTotals", computedTotals);
        result.put("dynamicValues", dynamicValues);
        result.put("stepCounts", stepCounts);
        return result;
    }

    /**
     * 查询筛选下拉选项：新建人 / 业务分类 / 当前步骤
     *
     * <p>同时返回流程定义 key 与名称，前端「新建」按钮无需再查一次模型详情。</p>
     */
    public Map<String, Object> queryFilterOptions(Long modelId) {
        // 与分页接口同一门禁：未启用业务表格的流程不返回任何业务数据
        assertAppBusinessEnabled(modelId);
        WorkflowModelVO model = modelApplicationService.getModel(modelId);
        String procKey = model == null ? null : model.getModelKey();
        if (!StringUtils.hasText(procKey)) {
            throw new ServiceException("流程定义缺少 modelKey，无法查询业务数据");
        }

        MapSqlParameterSource params = new MapSqlParameterSource("procKey", procKey);

        // 新建人：按实例数量倒序，最多 200 个，足够下拉筛选
        List<Map<String, Object>> starterRows = namedJdbc.queryForList(
                "SELECT i.starter, COUNT(*) AS cnt FROM fe_wf_inst_info i"
                        + " WHERE i.proc_key = :procKey AND COALESCE(i.del_flag, 0) = 0"
                        // 20261130-chenweihua：软删除实例不得进入业务表格筛选下拉
                        + " AND COALESCE(i.delete_status, 0) = 0"
                        + " AND i.starter IS NOT NULL AND i.starter <> ''"
                        + " GROUP BY i.starter ORDER BY cnt DESC LIMIT 200",
                params);

        Set<Long> starterIds = new LinkedHashSet<>();
        for (Map<String, Object> row : starterRows) {
            Long id = parseUserId(row.get("starter"));
            if (id != null) {
                starterIds.add(id);
            }
        }
        Map<Long, UserInfo> users = resolveUsers(starterIds);

        List<Map<String, Object>> starters = new ArrayList<>(starterRows.size());
        for (Map<String, Object> row : starterRows) {
            String raw = String.valueOf(row.get("starter"));
            Long id = parseUserId(raw);
            UserInfo user = id == null ? null : users.get(id);
            String label = user == null || !StringUtils.hasText(user.name) ? raw : user.name;
            if (user != null && StringUtils.hasText(user.deptName)) {
                label = label + "（" + user.deptName + "）";
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("value", raw);
            item.put("label", label);
            starters.add(item);
        }

        List<String> businessTypes = queryStringList(
                // 与表格列同口径：business_type 为空时用流程定义的分类名称兜底
                "SELECT DISTINCT COALESCE(NULLIF(i.business_type, ''), :modelCategory) AS value"
                        + " FROM fe_wf_inst_info i"
                        + " WHERE i.proc_key = :procKey AND COALESCE(i.del_flag, 0) = 0"
                        // 20261130-chenweihua：软删除实例不得进入业务分类筛选
                        + " AND COALESCE(i.delete_status, 0) = 0"
                        + " AND COALESCE(NULLIF(i.business_type, ''), :modelCategory) <> ''"
                        + " ORDER BY value",
                new MapSqlParameterSource("procKey", procKey)
                        .addValue("modelCategory", nullToEmpty(resolveModelCategoryName(modelId))));

        List<String> stepNames = queryStringList(
                "SELECT DISTINCT i.current_step_name FROM fe_wf_inst_info i"
                        + " WHERE i.proc_key = :procKey AND COALESCE(i.del_flag, 0) = 0"
                        // 20261130-chenweihua：软删除实例不得进入步骤名筛选
                        + " AND COALESCE(i.delete_status, 0) = 0"
                        + " AND i.current_step_name IS NOT NULL AND i.current_step_name <> ''"
                        + " ORDER BY i.current_step_name", params);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("procKey", procKey);
        result.put("modelName", model.getName());
        result.put("starters", starters);
        result.put("businessTypes", businessTypes);
        result.put("stepNames", stepNames);
        return result;
    }

    // ==================== SQL 片段构建 ====================

    /**
     * 构建与表单物理表的关联：每个实例只取「目标步骤」最新的一行（同一实例可能重复保存多次）
     */
    private String buildFormJoin(FormTableMeta meta, String stepId, MapSqlParameterSource params) {
        StringBuilder join = new StringBuilder(" LEFT JOIN LATERAL (SELECT src.* FROM ")
                .append(quote(meta.tableName)).append(" src")
                .append(" WHERE src.inst_id = i.inst_id AND COALESCE(src.del_flag, 0) = 0");
        if (StringUtils.hasText(stepId)) {
            join.append(" AND src.step_id = :stepId");
            params.addValue("stepId", stepId);
        }
        return join.append(" ORDER BY src.id DESC LIMIT 1) f ON TRUE").toString();
    }

    /**
     * 构建实例筛选条件。字段搜索依赖物理表别名 f，因此与聚合查询共用同一段 WHERE。
     */
    private String buildWhere(String procKey, AppBusinessPageQueryDTO query,
                              List<FieldColumn> fieldColumns, MapSqlParameterSource params,
                              String modelCategory) {
        StringBuilder where = new StringBuilder(
                " WHERE i.proc_key = :procKey AND COALESCE(i.del_flag, 0) = 0"
                        // 20261130-chenweihua：软删除实例不应出现在业务表格列表与计数中
                        + " AND COALESCE(i.delete_status, 0) = 0");
        params.addValue("procKey", procKey);

        if (StringUtils.hasText(query.getTitle())) {
            where.append(" AND i.name ILIKE :title");
            params.addValue("title", "%" + escapeLike(query.getTitle().trim()) + "%");
        }
        if (StringUtils.hasText(query.getStarter())) {
            where.append(" AND i.starter = :starter");
            params.addValue("starter", query.getStarter().trim());
        }
        if (StringUtils.hasText(query.getBusinessType())) {
            // 与展示口径一致：业务分类为空的行按流程定义分类参与筛选
            where.append(" AND COALESCE(NULLIF(i.business_type, ''), :modelCategory) = :businessType");
            params.addValue("modelCategory", nullToEmpty(modelCategory));
            params.addValue("businessType", query.getBusinessType().trim());
        }
        if (StringUtils.hasText(query.getCurrentStepName())) {
            where.append(" AND i.current_step_name = :currentStepName");
            params.addValue("currentStepName", query.getCurrentStepName().trim());
        }
        LocalDateTime from = parseDateStart(query.getStartDateFrom());
        if (from != null) {
            where.append(" AND i.start_time >= :startDateFrom");
            params.addValue("startDateFrom", from);
        }
        LocalDateTime to = parseDateEnd(query.getStartDateTo());
        if (to != null) {
            where.append(" AND i.start_time <= :startDateTo");
            params.addValue("startDateTo", to);
        }

        Map<String, String> filters = query.getFieldFilters();
        if (filters != null && !filters.isEmpty()) {
            Map<String, FieldColumn> columnMap = new HashMap<>();
            for (FieldColumn field : fieldColumns) {
                columnMap.put(field.def.getFieldId(), field);
            }
            int index = 0;
            for (Map.Entry<String, String> entry : filters.entrySet()) {
                if (!StringUtils.hasText(entry.getValue())) {
                    continue;
                }
                FieldColumn field = columnMap.get(entry.getKey());
                if (field == null) {
                    // 配置里已不存在的字段直接忽略，避免脏配置导致整页查询失败
                    continue;
                }
                String name = "fieldFilter" + index++;
                where.append(" AND CAST(f.").append(quote(field.column.name))
                        .append(" AS text) ILIKE :").append(name);
                params.addValue(name, "%" + escapeLike(entry.getValue().trim()) + "%");
            }
        }
        return where.toString();
    }

    /**
     * 应用配置「是否启用」门禁（fe_wf_model.kb_set.tabStep.tabFlag）。
     * <p>前端虽有同样的拦截，但接口可以被直接调用，服务端必须再校验一次，
     * 否则未启用的流程仍能通过 URL/接口拿到业务数据。</p>
     */
    private void assertAppBusinessEnabled(Long modelId) {
        Map<String, Object> kbSet = modelApplicationService.getkbSet(String.valueOf(modelId));
        Object tabStep = kbSet == null ? null : kbSet.get("tabStep");
        boolean enabled = tabStep instanceof Map<?, ?> map && Boolean.TRUE.equals(map.get("tabFlag"));
        if (!enabled) {
            throw new ServiceException("该流程未启用业务表格，请先在应用配置中勾选「是否启用」并保存");
        }
    }

    /**
     * 步骤条参数归一化：统一成 "null" / "finish" / 步骤 ID 三种形态，
     * 供筛选条件与步骤计数取值共用（避免两处各写一套大小写判断）。
     */
    private String normalizeStepKey(String stepKey) {
        if (!StringUtils.hasText(stepKey)) {
            return "null";
        }
        String key = stepKey.trim();
        if ("null".equalsIgnoreCase(key)) {
            return "null";
        }
        return "finish".equalsIgnoreCase(key) ? "finish" : key;
    }

    /** 是否存在有效的表单字段筛选（筛选条件只有它会引用物理表别名 f） */
    private boolean hasFieldFilter(Map<String, String> filters) {
        if (filters == null || filters.isEmpty()) {
            return false;
        }
        for (String value : filters.values()) {
            if (StringUtils.hasText(value)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 步骤条筛选条件（追加在基础 WHERE 之后）：
     * <ul>
     *   <li>"null"：不加条件（全部实例）；</li>
     *   <li>"finish"：流程已办结（status = 3）；</li>
     *   <li>其它：按当前步骤 ID 精确匹配。</li>
     * </ul>
     */
    private String buildStepCondition(String stepKey, MapSqlParameterSource params) {
        if ("null".equals(stepKey)) {
            return "";
        }
        if ("finish".equals(stepKey)) {
            return " AND i.status = 3";
        }
        params.addValue("stepKey", stepKey);
        return " AND i.current_step_id = :stepKey";
    }

    /**
     * 步骤计数裁剪：只保留「全部 / 已完成」与步骤条上勾选的步骤。
     * 未传 stepKeys（老前端）时原样返回，保证兼容。
     */
    private Map<String, Long> trimStepCounts(Map<String, Long> counts, List<String> stepKeys) {
        if (stepKeys == null || stepKeys.isEmpty()) {
            return counts;
        }
        Map<String, Long> trimmed = new LinkedHashMap<>();
        trimmed.put("null", counts.getOrDefault("null", 0L));
        trimmed.put("finish", counts.getOrDefault("finish", 0L));
        for (String key : stepKeys) {
            if (StringUtils.hasText(key) && !trimmed.containsKey(key) && counts.containsKey(key)) {
                trimmed.put(key, counts.get(key));
            }
        }
        return trimmed;
    }

    /**
     * 统计各步骤实例数：按「当前步骤 + 状态」分组，一次查询返回。
     * <p>在 Java 侧汇总成前端可直接使用的 map：
     * 步骤 ID -> 数量、"null" -> 全部数量、"finish" -> 已办结数量。</p>
     */
    private Map<String, Long> queryStepCounts(String fromJoin, String where, MapSqlParameterSource params) {
        List<Map<String, Object>> rows = namedJdbc.queryForList(
                "SELECT i.current_step_id AS \"stepId\", i.status AS \"status\", COUNT(*) AS cnt"
                        + fromJoin + where
                        + " GROUP BY i.current_step_id, i.status",
                params);
        Map<String, Long> counts = new LinkedHashMap<>();
        long all = 0L;
        long finished = 0L;
        for (Map<String, Object> row : rows) {
            Long count = toLong(row.get("cnt"));
            long value = count == null ? 0L : count;
            all += value;
            Long status = toLong(row.get("status"));
            if (status != null && status == 3L) {
                finished += value;
            }
            Object stepId = row.get("stepId");
            if (stepId != null) {
                counts.merge(String.valueOf(stepId), value, Long::sum);
            }
        }
        counts.put("null", all);
        counts.put("finish", finished);
        return counts;
    }

    /**
     * 聚合查询：一次 SQL 同时算出计算列底部合计与动态数据卡片数值。
     *
     * <p>统计口径：
     * <ul>
     *   <li>sum/avg：所有命中筛选条件的数据；</li>
     *   <li>count：流程已办结（status = 3）且字段有值的保存次数。</li>
     * </ul>
     * 结果按 fieldId 放入 computedTotals / dynamicValues，前端直接使用。</p>
     */
    private void queryAggregates(String fromJoin, String where, MapSqlParameterSource params,
                                 List<FieldColumn> fieldColumns,
                                 Map<String, Object> computedTotals, Map<String, Object> dynamicValues) {
        List<String> selects = new ArrayList<>();
        List<String> computedKeys = new ArrayList<>();
        List<String> dynamicKeys = new ArrayList<>();

        for (FieldColumn field : fieldColumns) {
            // 计算列只在「展示」时才需要合计：隐藏列前端不渲染合计行，不产生无用聚合
            if (Boolean.TRUE.equals(field.def.getShow()) && Boolean.TRUE.equals(field.def.getComputed())) {
                String stat = normalizeStat(field.def.getComputeType(), "sum");
                String alias = "c" + computedKeys.size();
                selects.add(aggregateExpression(field, stat) + " AS " + alias);
                computedKeys.add(field.def.getFieldId());
            }
            if (Boolean.TRUE.equals(field.def.getDynamic())) {
                String stat = normalizeStat(field.def.getStatType(), "sum");
                String alias = "d" + dynamicKeys.size();
                selects.add(aggregateExpression(field, stat) + " AS " + alias);
                dynamicKeys.add(field.def.getFieldId());
            }
        }
        if (selects.isEmpty()) {
            return;
        }

        String sql = "SELECT " + String.join(", ", selects) + fromJoin + where;
        Map<String, Object> row = namedJdbc.queryForMap(sql, params);
        for (int i = 0; i < computedKeys.size(); i++) {
            computedTotals.put(computedKeys.get(i), normalizeAggregate(row.get("c" + i)));
        }
        for (int i = 0; i < dynamicKeys.size(); i++) {
            dynamicValues.put(dynamicKeys.get(i), normalizeAggregate(row.get("d" + i)));
        }
    }

    /**
     * 单个字段的聚合表达式
     *
     * @param stat sum / avg / count
     */
    private String aggregateExpression(FieldColumn field, String stat) {
        if ("count".equals(stat)) {
            return "COUNT(*) FILTER (WHERE i.status = 3 AND " + notEmptyExpression(field.column) + ")";
        }
        String numeric = numericExpression(field.column);
        return "avg".equals(stat) ? "AVG(" + numeric + ")" : "SUM(" + numeric + ")";
    }

    /**
     * 把物理表列转成可安全求和的数值表达式：
     * 数值列直接用；jsonb 只取标量数字；文本列先做数字格式校验再 cast（避免脏数据报错）。
     */
    private String numericExpression(ColumnInfo column) {
        String col = "f." + quote(column.name);
        String type = column.dataType == null ? "" : column.dataType.toLowerCase(Locale.ROOT);
        if (type.contains("int") || type.contains("numeric") || type.contains("decimal")
                || type.contains("double") || type.contains("real") || type.contains("money")) {
            return col;
        }
        if ("jsonb".equals(type) || "json".equals(type)) {
            return "CASE WHEN jsonb_typeof(" + col + ") = 'number'"
                    + " THEN (" + col + " #>> '{}')::numeric END";
        }
        return "CASE WHEN btrim(CAST(" + col + " AS text)) ~ '" + NUMERIC_TEXT_REGEX + "'"
                + " THEN CAST(" + col + " AS text)::numeric END";
    }

    /** 字段有值判定（空数组、空对象、json null 都视为无值） */
    private String notEmptyExpression(ColumnInfo column) {
        String col = "f." + quote(column.name);
        String text = "btrim(CAST(" + col + " AS text))";
        return "(" + col + " IS NOT NULL AND " + text + " <> ''"
                + " AND " + text + " NOT IN ('[]', '{}', 'null'))";
    }

    // ==================== 表/字段元数据解析 ====================

    /**
     * 定位表单物理表并读取列类型
     */
    private FormTableMeta resolveFormTableMeta(AppBusinessPageQueryDTO query) {
        String formKey = extractFormKey(query.getFormId());
        if (formKey == null) {
            throw new ServiceException("应用配置未选择表单，无法预览业务数据");
        }
        Integer version = parseFormVersion(query.getFormId(), query.getFormVersion());

        String tableName = queryTableName(formKey, version);
        if (tableName == null && version != null) {
            // 版本升级后旧配置可能还指向已归档版本，回退到该表单最新可用表
            tableName = queryTableName(formKey, null);
        }
        if (tableName == null) {
            throw new ServiceException("未找到表单「" + formKey + "」对应的数据表，请确认流程已发布过该表单");
        }
        if (!SAFE_IDENTIFIER.matcher(tableName).matches()) {
            throw new ServiceException("表单数据表名不合法：" + tableName);
        }

        List<Map<String, Object>> columnRows = namedJdbc.queryForList(
                "SELECT column_name, data_type FROM information_schema.columns"
                        + " WHERE table_schema = 'public' AND table_name = :tableName",
                new MapSqlParameterSource("tableName", tableName));
        Map<String, ColumnInfo> columns = new HashMap<>(columnRows.size());
        for (Map<String, Object> row : columnRows) {
            String name = String.valueOf(row.get("column_name"));
            columns.put(name.toLowerCase(Locale.ROOT), new ColumnInfo(name, String.valueOf(row.get("data_type"))));
        }

        FormTableMeta meta = new FormTableMeta();
        meta.tableName = tableName;
        meta.columns = columns;
        return meta;
    }

    /** 查物理表名：优先精确版本，version 为 null 时取该表单最新一张表 */
    private String queryTableName(String formKey, Integer version) {
        StringBuilder sql = new StringBuilder("SELECT table_name FROM fe_frm_physical_table")
                .append(" WHERE form_key = :formKey AND COALESCE(status, 1) = 1");
        MapSqlParameterSource params = new MapSqlParameterSource("formKey", formKey);
        if (version != null) {
            sql.append(" AND form_version = :version");
            params.addValue("version", version);
        }
        sql.append(" ORDER BY form_version DESC, id DESC LIMIT 1");
        List<String> names = namedJdbc.queryForList(sql.toString(), params, String.class);
        return names.isEmpty() ? null : names.get(0);
    }

    /**
     * 解析配置字段并映射到物理表列（f_{fieldId}），只保留列真实存在的字段
     */
    private List<FieldColumn> resolveFieldColumns(List<AppBusinessPageQueryDTO.ColumnDef> defs, FormTableMeta meta) {
        if (defs == null || defs.isEmpty()) {
            return Collections.emptyList();
        }
        List<FieldColumn> result = new ArrayList<>(defs.size());
        for (AppBusinessPageQueryDTO.ColumnDef def : defs) {
            String fieldId = def.getFieldId();
            if (!StringUtils.hasText(fieldId) || !SAFE_IDENTIFIER.matcher(fieldId).matches()) {
                continue;
            }
            ColumnInfo column = meta.columns.get(("f_" + fieldId).toLowerCase(Locale.ROOT));
            if (column == null) {
                // 字段被删除或表单版本不一致时跳过，避免整页查询失败
                continue;
            }
            result.add(new FieldColumn(def, column));
        }
        return result;
    }

    // ==================== 结果组装 ====================

    /** 把物理表原始行转成前端需要的结构 */
    private Map<String, Object> toRow(Map<String, Object> raw, List<FieldColumn> showColumns,
                                      Map<Long, UserInfo> users, String modelCategory,
                                      Map<String, PendingTask> pendingTasks) {
        Object starterRaw = raw.get("starter");
        String starter = starterRaw == null ? "" : String.valueOf(starterRaw);
        Long userId = parseUserId(starterRaw);
        UserInfo user = userId == null ? null : users.get(userId);

        // 业务分类：实例上的 business_type 为空时回退到流程定义分类名称，避免整列为空
        String businessType = raw.get("businessType") == null ? "" : String.valueOf(raw.get("businessType"));
        if (!StringUtils.hasText(businessType) && StringUtils.hasText(modelCategory)) {
            businessType = modelCategory;
        }

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("instId", raw.get("instId"));
        row.put("title", raw.get("title") == null ? "" : String.valueOf(raw.get("title")));
        row.put("starter", starter);
        row.put("creatorName", user == null ? resolveStarterDisplay(starter) : user.name);
        row.put("deptName", user == null ? "" : user.deptName);
        row.put("startTime", formatTime(raw.get("startTime")));
        row.put("businessType", businessType);
        row.put("status", raw.get("status"));
        row.put("statusText", statusText(raw.get("status")));
        row.put("currentStepName", raw.get("currentStepName") == null ? "" : String.valueOf(raw.get("currentStepName")));

        // 我的待办：有任务 ID 时前端额外显示【办理】，为空只显示【查看】
        PendingTask pending = pendingTasks.get(String.valueOf(raw.get("instId")));
        row.put("myTaskId", pending == null ? "" : pending.taskId);
        row.put("myStepId", pending == null ? "" : pending.stepId);

        Map<String, Object> formData = new LinkedHashMap<>();
        for (FieldColumn field : showColumns) {
            formData.put(field.def.getFieldId(), formatValue(raw.get(field.def.getFieldId())));
        }
        row.put("formData", formData);
        return row;
    }

    /** 批量查用户姓名与部门（一次 SQL 解决新建人/所属部门两列） */
    private Map<Long, UserInfo> resolveUsers(Set<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Map<String, Object>> rows = namedJdbc.queryForList(
                "SELECT u.user_id, COALESCE(NULLIF(u.nick_name, ''), u.user_name) AS user_name, d.dept_name"
                        + " FROM sys_user u LEFT JOIN sys_dept d ON d.dept_id = u.dept_id"
                        + " WHERE u.user_id IN (:userIds)",
                new MapSqlParameterSource("userIds", userIds));
        Map<Long, UserInfo> users = new HashMap<>(rows.size());
        for (Map<String, Object> row : rows) {
            Long id = toLong(row.get("user_id"));
            if (id == null) {
                continue;
            }
            UserInfo info = new UserInfo();
            info.name = row.get("user_name") == null ? "" : String.valueOf(row.get("user_name"));
            info.deptName = row.get("dept_name") == null ? "" : String.valueOf(row.get("dept_name"));
            users.put(id, info);
        }
        return users;
    }

    /** 收集当前页所有新建人 ID */
    private Set<Long> extractStarters(List<Map<String, Object>> rows) {
        Set<Long> ids = new LinkedHashSet<>();
        for (Map<String, Object> row : rows) {
            Long id = parseUserId(row.get("starter"));
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    /**
     * 查询当前登录用户在当前页实例上的待办任务（inst_id -> 办理任务）。
     *
     * <p>数据来源 fe_wf_step_sign_user：deal_status=0 表示待办，task_id 即办理任务 ID；
     * 同一实例可能有多条重复待办行，用 DISTINCT ON 取最新一条。
     * 只认流程仍在进行中（status=1）的实例，避免已办结流程残留待办行时错误显示【办理】。</p>
     */
    private Map<String, PendingTask> queryMyPendingTasks(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyMap();
        }
        String userId = taskSupportService.resolveLoginUserId();
        if (!StringUtils.hasText(userId)) {
            return Collections.emptyMap();
        }
        Set<String> instIds = new LinkedHashSet<>();
        for (Map<String, Object> row : rows) {
            Object instId = row.get("instId");
            if (instId != null) {
                instIds.add(String.valueOf(instId));
            }
        }
        if (instIds.isEmpty()) {
            return Collections.emptyMap();
        }

        MapSqlParameterSource params = new MapSqlParameterSource("instIds", instIds);
        params.addValue("uid", userId);
        // user_id 历史数据有 sys_user:1 与 1 两种格式，两种都要兼容
        List<Map<String, Object>> taskRows = namedJdbc.queryForList(
                "SELECT DISTINCT ON (s.inst_id) s.inst_id AS \"instId\", s.task_id AS \"taskId\","
                        + " s.step_id AS \"stepId\""
                        + " FROM fe_wf_step_sign_user s"
                        + " JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id"
                        + " WHERE s.inst_id IN (:instIds) AND COALESCE(s.del_flag, 0) = 0"
                        // 20261130-chenweihua：软删除实例不能渲染【办理】按钮
                        + " AND COALESCE(i.delete_status, 0) = 0"
                        + " AND COALESCE(s.deal_status, 0) = 0 AND i.status = 1"
                        + " AND s.task_id IS NOT NULL AND s.task_id <> ''"
                        + " AND (s.user_id = :uid OR s.user_id = 'sys_user:' || :uid)"
                        + " ORDER BY s.inst_id, s.id DESC",
                params);

        Map<String, PendingTask> tasks = new HashMap<>(taskRows.size());
        for (Map<String, Object> row : taskRows) {
            PendingTask task = new PendingTask();
            task.taskId = String.valueOf(row.get("taskId"));
            task.stepId = row.get("stepId") == null ? "" : String.valueOf(row.get("stepId"));
            tasks.put(String.valueOf(row.get("instId")), task);
        }
        return tasks;
    }

    /**
     * 流程定义的业务分类名称（fe_wf_model.category_id → sys_app_classify.name）。
     * <p>实例表 business_type 多数为空，分类展示与筛选用这里兜底；分类被删/未配置时返回 null。</p>
     */
    private String resolveModelCategoryName(Long modelId) {
        List<String> names = namedJdbc.queryForList(
                "SELECT c.name FROM fe_wf_model m JOIN sys_app_classify c ON c.id = m.category_id"
                        + " WHERE m.id = :modelId AND c.name IS NOT NULL AND c.name <> '' LIMIT 1",
                new MapSqlParameterSource("modelId", modelId), String.class);
        return names.isEmpty() ? null : names.get(0);
    }

    // ==================== 通用工具 ====================

    /** 从 formId（形如 2.1 / share_step_2.1）解析表单 key：fd_{数字} */
    private String extractFormKey(String formId) {
        if (!StringUtils.hasText(formId)) {
            return null;
        }
        String idPart = formId;
        int dot = idPart.lastIndexOf('.');
        if (dot > 0) {
            idPart = idPart.substring(0, dot);
        }
        Matcher matcher = TRAILING_DIGITS.matcher(idPart);
        if (!matcher.find()) {
            return null;
        }
        return "fd_" + matcher.group(1);
    }

    /** 从 formId 解析版本号，解析不到时用请求里的 formVersion 兜底 */
    private Integer parseFormVersion(String formId, Integer fallback) {
        if (StringUtils.hasText(formId)) {
            int dot = formId.lastIndexOf('.');
            if (dot > 0 && dot < formId.length() - 1) {
                try {
                    return Integer.valueOf(formId.substring(dot + 1).trim());
                } catch (NumberFormatException ignored) {
                    // 走兜底
                }
            }
        }
        return fallback;
    }

    /** starter 形如 sys_user:1 / 1，统一取末尾数字作为用户 ID */
    private Long parseUserId(Object starter) {
        if (starter == null) {
            return null;
        }
        Matcher matcher = TRAILING_DIGITS.matcher(String.valueOf(starter));
        return matcher.find() ? toLong(matcher.group(1)) : null;
    }

    /** starter 无法解析用户时，去掉前缀直接展示 */
    private String resolveStarterDisplay(String starter) {
        if (!StringUtils.hasText(starter)) {
            return "";
        }
        int colon = starter.lastIndexOf(':');
        return colon >= 0 && colon < starter.length() - 1 ? starter.substring(colon + 1) : starter;
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String normalizeStat(String stat, String fallback) {
        if ("avg".equals(stat) || "count".equals(stat) || "sum".equals(stat)) {
            return stat;
        }
        return fallback;
    }

    /** 聚合结果兜底：空值按 0 处理；数值原样返回，展示精度交给前端 */
    private Object normalizeAggregate(Object value) {
        return value == null ? 0 : value;
    }

    private String formatTime(Object value) {
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().format(DATE_TIME_FORMATTER);
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DATE_TIME_FORMATTER);
        }
        return value == null ? "" : String.valueOf(value);
    }

    private String statusText(Object status) {
        Long code = toLong(status);
        if (code == null) {
            return "";
        }
        return switch (code.intValue()) {
            case 1 -> "进行中";
            case 2 -> "已挂起";
            case 3 -> "已办结";
            case 9 -> "已终止";
            default -> "未知";
        };
    }

    /**
     * 表单值格式化：jsonb（多选/上传/级联等）转成可读文本；
     * 数组取 label/name/value/text 拼接，对象同理，普通值原样输出。
     */
    private String formatValue(Object value) {
        if (value == null) {
            return "";
        }
        String text = String.valueOf(value);
        String trimmed = text.trim();
        if (trimmed.startsWith("[")) {
            try {
                JsonNode array = JSON.readTree(trimmed);
                if (array.isArray()) {
                    List<String> parts = new ArrayList<>(array.size());
                    for (JsonNode node : array) {
                        String part = nodeText(node);
                        if (StringUtils.hasText(part)) {
                            parts.add(part);
                        }
                    }
                    return String.join("、", parts);
                }
            } catch (Exception ignored) {
                // 非合法 JSON 时按原文展示
            }
        } else if (trimmed.startsWith("{")) {
            try {
                JsonNode node = JSON.readTree(trimmed);
                if (node.isObject()) {
                    return nodeText(node);
                }
            } catch (Exception ignored) {
                // 非合法 JSON 时按原文展示
            }
        }
        return text;
    }

    /** 取 JSON 节点的可读文本：优先常见展示字段，找不到时用原始 JSON */
    private String nodeText(JsonNode node) {
        if (node == null || node.isNull()) {
            return "";
        }
        if (node.isValueNode()) {
            return node.asText();
        }
        for (String key : new String[]{"label", "name", "text", "value", "fileName", "url"}) {
            JsonNode child = node.get(key);
            if (child != null && child.isValueNode() && StringUtils.hasText(child.asText())) {
                return child.asText();
            }
        }
        return node.toString();
    }

    private LocalDateTime parseDateStart(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim() + "T00:00:00");
        } catch (Exception e) {
            return null;
        }
    }

    private LocalDateTime parseDateEnd(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim() + "T23:59:59");
        } catch (Exception e) {
            return null;
        }
    }

    /** LIKE 通配符转义，避免用户输入的 % _ 影响匹配范围 */
    private String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** null 归空串：SQL 里 COALESCE 的兜底值不能为 null，否则比较条件恒为 false */
    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /** 标识符加双引号（已通过 SAFE_IDENTIFIER 校验的表名/列名） */
    private String quote(String identifier) {
        return "\"" + identifier + "\"";
    }

    private List<String> queryStringList(String sql, MapSqlParameterSource params) {
        return namedJdbc.queryForList(sql, params, String.class);
    }

    // ==================== 内部数据载体 ====================

    /** 表单物理表元数据 */
    private static class FormTableMeta {
        private String tableName;
        private Map<String, ColumnInfo> columns;
    }

    /** 物理表列信息 */
    private record ColumnInfo(String name, String dataType) {
    }

    /** 配置字段与物理表列的对应关系 */
    private static class FieldColumn {
        private final AppBusinessPageQueryDTO.ColumnDef def;
        private final ColumnInfo column;

        private FieldColumn(AppBusinessPageQueryDTO.ColumnDef def, ColumnInfo column) {
            this.def = def;
            this.column = column;
        }
    }

    /** 用户展示信息 */
    private static class UserInfo {
        private String name;
        private String deptName;
    }

    /** 当前用户在某个实例上的待办任务 */
    private static class PendingTask {
        private String taskId;
        private String stepId;
    }
}
