package org.flowengine.superform.application.record;

import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.JsonUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceRecord;
import org.flowengine.superform.domain.repository.SuperFormInstanceRecordRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 超级表单业务记录 tab 的统一读取
 * <p>
 * 任务/目标/日程/信息文章分属四个域，各自的分页出参结构还不一样（IPage / PageResult /
 * List / Map），若在四个域里各加一个"按实例过滤"的查询参数，改动面会摊到四个域。
 * <p>
 * 这里改为：先从关联表拿到本实例的 biz_id 集合，再用一条带 IN 的批量 SQL 到对应业务表取行，
 * 出参统一成 {rows, total}。这样：
 * <ul>
 *   <li>只显示"在本实例里新建的"这条口径由关联表保证，不依赖各域的查询参数；</li>
 *   <li>四个域的读取逻辑收在这一个类里，跨域耦合只有这一处；</li>
 *   <li>批量 IN 查询，不产生 N+1。</li>
 * </ul>
 * <p>
 * 写入与删除仍走各域既有能力（各域的字段校验、审核流程、状态机都在那边），
 * 本类只负责读与关联登记。
 *
 * 新增超级表单业务记录 tab 统一读取。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SuperFormRecordQueryService {

    /** 分页最大条数 */
    public static final int MAX_LIMIT = 200;

    /**
     * 任务表可过滤列白名单。
     * <p>
     * 任务列表页的查询条（状态 / 优先级 / 负责人 / 仅逾期 / 仅阻塞）
     * 在实例 tab 里必须同样生效，条件名沿用前端 TaskQuery 的字段名。
     * <p>
     * 「仅逾期」= 计划截止时间已过且未进入完成态（6 已完成 / 8 已取消 / 9 已结束）；
     * 「仅阻塞」在任务域是查监控表算出来的，实例里不 join 监控表，
     * 改用 {@code risk_level >= 3}（高风险）近似 —— 口径差异已登记在任务清单遗留项。
     */
    private static final Map<String, FilterRule> TASK_FILTERS = Map.of(
            "status", new FilterRule("status = ?", FilterValueType.LONG),
            "priority", new FilterRule("priority = ?", FilterValueType.LONG),
            "assigneeId", new FilterRule("owner_id = ?", FilterValueType.LONG),
            "creatorId", new FilterRule("creator_id = ?", FilterValueType.LONG),
            "parentId", new FilterRule("parent_id = ?", FilterValueType.LONG),
            "projectId", new FilterRule("project_id = ?", FilterValueType.LONG),
            "type", new FilterRule("type = ?", FilterValueType.STRING),
            "tag", new FilterRule("tags LIKE ? ESCAPE '\\'", FilterValueType.LIKE),
            "overdueOnly", new FilterRule("plan_end IS NOT NULL AND plan_end < CURRENT_TIMESTAMP"
                    + " AND status NOT IN (6, 8, 9)", FilterValueType.FLAG),
            "blockedOnly", new FilterRule("risk_level >= 3", FilterValueType.FLAG));

    private final JdbcTemplate jdbcTemplate;
    private final SuperFormInstanceRecordRepository recordRepository;

    /**
     * 分页查询某实例下某类型的业务记录。
     *
     * @param instanceId 实例ID
     * @param bizType    业务类型（task/schedule/goal/info）
     * @param page       页码（从1开始）
     * @param limit      每页条数
     * @param keyword    关键字
     * @param filters    列过滤条件（key → 值），key 必须命中 {@link BizTable#filterColumns()} 白名单
     * @return {rows, total}
     */
    public Map<String, Object> page(Long instanceId, String bizType, int page, int limit, String keyword,
                                    Map<String, String> filters) {
        return page(instanceId, bizType, page, limit, keyword, filters, false);
    }

    /**
     * 列表分页
     *
     * @param onlyMine ：协作人（且不是创建人/负责人）只能看到自己创建的记录，
     *                  过滤在关联表的 create_by 上做——关联表记的就是「谁在这个实例里建的这条记录」，
     *                  各业务表的创建人列名不统一（creator_id / user_id / create_by），用它最稳。
     */
    public Map<String, Object> page(Long instanceId, String bizType, int page, int limit, String keyword,
                                    Map<String, String> filters, boolean onlyMine) {
        BizTable table = resolveTable(bizType);
        int safeLimit = Math.min(Math.max(limit, 1), MAX_LIMIT);
        int safePage = Math.max(page, 1);

        // ① 先取本实例在该类型下的记录关联（分页前先过滤 + 分页，避免把全量 ID 拉进内存）
        List<SuperFormInstanceRecord> links = recordRepository.selectByInstanceAndType(instanceId, bizType);
        if (onlyMine) {
            Long userId = currentUserId();
            if (userId == null) {
                return emptyResult();
            }
            String currentUserId = String.valueOf(userId);
            links = links.stream()
                    .filter(link -> currentUserId.equals(link.getCreateBy()))
                    .toList();
        }
        List<String> bizIds = links.stream()
                .map(SuperFormInstanceRecord::getBizId)
                .filter(StringUtils::isNotBlank)
                .toList();
        if (bizIds.isEmpty()) {
            return emptyResult();
        }

        // ② 业务表主键是 bigint，而关联表里存的是字符串：
        //    直接把字符串绑给 id IN (?) 会报「bigint = character varying」——
        //    PG 不会把 varchar 参数隐式转成 bigint（写成字面量才会转，所以 psql 里测不出来）。
        //    这里统一转成 Long 再绑定，既类型对得上，索引也还能用。
        List<Long> idValues = new ArrayList<>(bizIds.size());
        for (String bizId : bizIds) {
            try {
                idValues.add(Long.valueOf(bizId.trim()));
            } catch (NumberFormatException e) {
                log.warn("[SuperFormRecordQuery] 忽略非数字的业务记录ID: {}", bizId);
            }
        }
        if (idValues.isEmpty()) {
            return emptyResult();
        }

        // ③ 关键字过滤在业务表侧做，保证分页总数准确
        String where = " WHERE id IN ("
                      + String.join(",", idValues.stream().map(id -> "?").toList())
                      + ") AND " + table.delFlagCondition();
        // WHERE 段的参数（id 列表 + 关键字 + 列过滤）
        List<Object> whereArgs = new ArrayList<>(idValues);
        if (StringUtils.isNotBlank(keyword)) {
            // 占位符个数必须与列个数一致：每个关键字列各绑一个参数
            List<String> keywordColumns = table.keywordColumns();
            where += " AND (" + String.join(" OR ", keywordColumns.stream()
                    .map(col -> col + " LIKE ? ESCAPE '\\'").toList()) + ")";
            for (int i = 0; i < keywordColumns.size(); i++) {
                whereArgs.add("%" + escapeLike(keyword) + "%");
            }
        }
        // ④ 列过滤：条件拼在业务表侧，保证分页总数准确
        //    白名单外的 key 直接忽略——前端传什么都不能变成 SQL 片段
        FilterClause filterClause = buildFilterClause(table, filters);
        where += filterClause.sql();
        whereArgs.addAll(filterClause.args());

        // COUNT 语句里没有 SELECT 段，不能带上 SELECT 段的占位符参数
        //    （：信息 tab 的 readFlag 子查询有一个 ?，
        //      混进 COUNT 会导致参数个数不匹配 → 数据访问异常）
        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table.table() + where,
                Long.class, whereArgs.toArray());
        if (total == null || total == 0) {
            return emptyResult();
        }

        // ④ 分页取行：SELECT 段的占位符在 SQL 文本中排在 WHERE 之前，绑定顺序必须一致
        List<Object> queryArgs = new ArrayList<>(table.selectArgs());
        queryArgs.addAll(whereArgs);
        queryArgs.add(safeLimit);
        queryArgs.add((safePage - 1) * safeLimit);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + table.selectColumns() + " FROM " + table.table() + where
                        + " ORDER BY " + table.orderColumn() + " DESC LIMIT ? OFFSET ?",
                queryArgs.toArray());

        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("rows", normalizeRows(rows, table));
        result.put("total", total);
        return result;
    }

    /** 空结果（rows 绝不为 null，避免调用方 NPE） */
    private Map<String, Object> emptyResult() {
        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("rows", List.of());
        result.put("total", 0L);
        return result;
    }

    /**
     * 业务表的取数口径。
     * <p>
     * 查询列一律用 AS 给出 camelCase 别名，
     * 与各业务域 VO 的字段名保持一致——前端要拿同一套行对象去渲染
     * 原业务页面复用的表格组件，字段名对不上就没法复用。
     */
    private BizTable resolveTable(String bizType) {
        if (bizType == null) {
            throw new ServiceException("业务类型不能为空");
        }
        return switch (bizType) {
            case "task" -> new BizTable("collab_task",
                    "id, task_no AS \"taskNo\", title, description, type, category, status, priority,"
                            + " parent_id AS \"parentId\", root_id AS \"rootId\", level,"
                            + " owner_id AS \"ownerId\", creator_id AS \"creatorId\","
                            + " participant_ids AS \"participantIds\", cc_ids AS \"ccIds\","
                            + " dept_id AS \"deptId\", project_id AS \"projectId\","
                            + " plan_start AS \"planStart\", plan_end AS \"planEnd\","
                            + " actual_start AS \"actualStart\", actual_end AS \"actualEnd\","
                            + " due_date AS \"dueDate\", complete_time AS \"completeTime\","
                            + " est_hours AS \"estHours\", actual_hours AS \"actualHours\","
                            + " weight, progress, risk_level AS \"riskLevel\","
                            + " acceptance_criteria AS \"acceptanceCriteria\", tags,"
                            + " goal_ids AS \"goalIds\", project_ids AS \"projectIds\", monitor_ids AS \"monitorIds\","
                            + " create_time AS \"createTime\", update_time AS \"updateTime\"",
                    "del_flag = 0", List.of("title", "task_no"), "create_time",
                    List.of("participantIds", "ccIds", "tags", "goalIds", "projectIds", "monitorIds"),
                    Map.of("ownerId", "ownerName", "creatorId", "creatorName"), List.of(), TASK_FILTERS);
            case "goal" -> new BizTable("fe_okr_objective",
                    "id, objective_no AS \"objectiveNo\", title, description, level,"
                            + " cycle_id AS \"cycleId\", parent_id AS \"parentId\","
                            + " owner_id AS \"ownerId\", dept_id AS \"deptId\","
                            + " weight, progress, status, objective_type AS \"objectiveType\","
                            + " project_id AS \"projectId\", project_no AS \"projectNo\","
                            + " is_public AS \"isPublic\", abandon_reason AS \"abandonReason\","
                            + " sort_order AS \"sortOrder\","
                            + " create_time AS \"createTime\", update_time AS \"updateTime\","
                            + " (SELECT COUNT(*) FROM fe_okr_key_result kr"
                            + "  WHERE kr.objective_id = fe_okr_objective.id AND kr.del_flag = '0') AS \"krCount\","
                            + " (SELECT COALESCE(AVG(kr.progress), 0) FROM fe_okr_key_result kr"
                            + "  WHERE kr.objective_id = fe_okr_objective.id AND kr.del_flag = '0') AS \"achievement\"",
                    "del_flag = '0'", List.of("title", "objective_no"), "create_time",
                    List.of(), Map.of("ownerId", "ownerName"), List.of(), Map.of());
            case "schedule" -> new BizTable("fe_oa_calendar_event",
                    "id, user_id AS \"userId\", title, content,"
                            + " start_time AS \"startTime\", end_time AS \"endTime\","
                            + " event_type AS \"eventType\", remind_minutes AS \"remindMinutes\","
                            + " location, color, all_day AS \"allDay\","
                            + " recurrence_rule AS \"recurrenceRule\","
                            + " create_time AS \"createTime\", update_time AS \"updateTime\"",
                    "del_flag = '0'", List.of("title"), "start_time",
                    List.of(), Map.of("userId", "ownerName"), List.of(), Map.of());
            case "info" -> new BizTable("info_article",
                    "id, article_title AS \"articleTitle\", article_content AS \"articleContent\","
                            + " module_id AS \"moduleId\", column_id AS \"columnId\", class_id AS \"classId\","
                            + " user_id AS \"userId\", user_name AS \"userName\","
                            + " read_count AS \"readCount\", like_count AS \"likeCount\","
                            + " comment_count AS \"commentCount\", share_count AS \"shareCount\","
                            + " top_flag AS \"topFlag\", elite_flag AS \"eliteFlag\","
                            + " audit_status AS \"auditStatus\","
                            + " description, keywords, tags, cover_type AS \"coverType\","
                            + " begin_date AS \"beginDate\", end_date AS \"endDate\","
                            + " create_time AS \"createTime\", update_time AS \"updateTime\","
                            + " (SELECT c.name FROM info_column c WHERE c.id::text = info_article.column_id)"
                            + " AS \"columnName\","
                            + " (SELECT k.name FROM info_class k WHERE k.id::text = info_article.class_id)"
                            + " AS \"className\","
                            // 20261217-chenweihua：发布人部门。文章表本身不存部门，信息域列表页是靠
                            // sys_user → sys_dept 两次 join 取 dept_name 的，这里不能 join（外层是通用
                            // 单表语句），改用标量子查询：一个人只有一个部门，返回值唯一。
                            // 缺这一列时前端「发布人部门」列永远空白，而文章其实是发布得有部门的。
                            + " (SELECT dd.dept_name FROM sys_user uu, sys_dept dd"
                            + "  WHERE uu.user_id::bigint = info_article.user_id::bigint"
                            + "    AND uu.del_flag = '0' AND dd.del_flag = '0'"
                            + "    AND dd.dept_id = uu.dept_id) AS \"deptName\","
                            + " (SELECT COUNT(*) FROM info_article_read r"
                            + "  WHERE r.article_id = info_article.id::text AND r.user_id = ?::text) AS \"readFlag\"",
                    "del_flag = '0'", List.of("article_title"), "create_time",
                    List.of(), Map.of(), List.of(String.valueOf(currentUserId())), Map.of());
            default -> throw new ServiceException("不支持的业务类型：" + bizType);
        };
    }

    /**
     * 行归一化：JSON 文本列解析成数组 + 补负责人姓名。
     * <p>
     * <ul>
     *   <li>各域把多值字段（参与人/抄送人/标签）存成 JSON 文本，
     *       原页面由 MyBatis 的 TypeHandler 转成 List；这里走 JdbcTemplate，
     *       拿到的是原始字符串，前端按数组消费会直接报错，必须自己解析；</li>
     *   <li>负责人姓名原页面来自用户缓存，这里一次性批量查 sys_user 补上，
     *       避免前端再发一次请求（也避免 N+1）。</li>
     * </ul>
     */
    private List<Map<String, Object>> normalizeRows(List<Map<String, Object>> rows, BizTable table) {
        if (rows.isEmpty()) {
            return rows;
        }
        for (Map<String, Object> row : rows) {
            for (String column : table.jsonColumns()) {
                Object raw = row.get(column);
                if (raw instanceof String text && !text.isBlank()) {
                    row.put(column, parseJsonArray(text));
                }
            }
        }
        if (table.nameColumns() != null && !table.nameColumns().isEmpty()) {
            appendOwnerNames(rows, table.nameColumns());
        }
        return rows;
    }
    /** JSON 文本 → List；解析失败返回空列表，不能让一条脏数据打断整页 */
    private List<Object> parseJsonArray(String text) {
        try {
            List<Object> parsed = JsonUtils.parseObject(text, new TypeReference<List<Object>>() { });
            return parsed == null ? List.of() : parsed;
        } catch (Exception e) {
            log.warn("[SuperFormRecordQuery] 多值字段解析失败，按空列表处理: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * 批量补负责人 / 创建人姓名。
     * <p>
     * 一条 SQL 取回本页所有用户，映射回各行——
     * 逐行查用户表就是 N+1，规范明确禁止。
     *
     * @param rows       行数据
     * @param nameColumns 列名 → 行内姓名字段名（ownerId → ownerName、creatorId → creatorName）
     */
    private void appendOwnerNames(List<Map<String, Object>> rows, Map<String, String> nameColumns) {
        if (nameColumns == null || nameColumns.isEmpty()) {
            return;
        }
        List<Object> ids = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            for (String column : nameColumns.keySet()) {
                Object id = row.get(column);
                if (id != null && !String.valueOf(id).isBlank()) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty()) {
            return;
        }
        // 同一批用户只查一次：去重后 IN 查询，避免重复参数
        List<Object> distinctIds = ids.stream().distinct().toList();
        String placeholders = String.join(",", distinctIds.stream().map(id -> "?").toList());
        Map<String, String> names = new HashMap<>();
        jdbcTemplate.query("SELECT user_id, nick_name FROM sys_user WHERE del_flag = '0' AND user_id IN ("
                        + placeholders + ")",
                rs -> {
                    // 键统一用字符串：JDBC 读 bigint 与 Map 里取值的类型不一定一致（Long/BigInteger）
                    names.put(String.valueOf(rs.getObject("user_id")), rs.getString("nick_name"));
                },
                distinctIds.toArray());
        if (names.isEmpty()) {
            return;
        }
        for (Map<String, Object> row : rows) {
            for (Map.Entry<String, String> entry : nameColumns.entrySet()) {
                Object id = row.get(entry.getKey());
                if (id == null) {
                    continue;
                }
                String name = names.get(String.valueOf(id));
                if (name != null) {
                    row.put(entry.getValue(), name);
                }
            }
        }
    }

    /** 当前登录用户 ID；未登录时给 0，List.of 不接受 null */
    private Long currentUserId() {
        Long userId = LoginHelper.getUserId();
        return userId == null ? 0L : userId;
    }

    /** LIKE 通配符转义 */
    private String escapeLike(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * 按列白名单拼过滤条件。
     * <p>
     * 实例 tab 复用各业务域原页面的查询条，
     * 原页面的筛选条件（如任务列表页的「状态 / 优先级 / 负责人 / 仅逾期 / 仅阻塞」）
     * 必须在实例里同样生效，否则用户会看到「勾了筛选但结果没变」。
     * <p>
     * 口径说明：条件只在单表内可直译的列上做，不 join 任务域的监控/风险/阻塞表 ——
     * join 会把超级表单模块耦合到任务域内部表，破坏「只多存一层关系」的边界。
     * 因此「仅阻塞」按 {@code collab_task.risk_level}（高风险）近似，与任务域
     * 基于监控表的实现存在口径差异，已在任务清单的遗留项里登记。
     *
     * @param table   业务表口径
     * @param filters 前端传来的条件（key → 值）
     * @return SQL 片段与对应的参数（顺序必须与片段里的占位符一致）
     */
    private FilterClause buildFilterClause(BizTable table, Map<String, String> filters) {
        if (filters == null || filters.isEmpty() || table.filterColumns().isEmpty()) {
            return new FilterClause("", List.of());
        }
        StringBuilder sql = new StringBuilder();
        List<Object> args = new ArrayList<>();
        for (Map.Entry<String, String> entry : filters.entrySet()) {
            FilterRule rule = table.filterColumns().get(entry.getKey());
            if (rule == null) {
                // 白名单外的 key 一律忽略：不能把前端传值拼进 SQL
                continue;
            }
            String value = entry.getValue();
            if (value == null || value.isBlank()) {
                continue;
            }
            switch (rule.type()) {
                case FLAG -> {
                    if ("true".equalsIgnoreCase(value.trim())) {
                        sql.append(" AND ").append(rule.sql());
                    }
                }
                case LONG -> {
                    try {
                        Long parsed = Long.valueOf(value.trim());
                        sql.append(" AND ").append(rule.sql());
                        args.add(parsed);
                    } catch (NumberFormatException e) {
                        // 非法数字视为没填这个条件，而不是让整页查询报错
                        log.warn("[SuperFormRecordQuery] 忽略非法数值过滤条件: {}={}", entry.getKey(), value);
                    }
                }
                case STRING -> {
                    sql.append(" AND ").append(rule.sql());
                    args.add(value.trim());
                }
                case LIKE -> {
                    sql.append(" AND ").append(rule.sql());
                    args.add("%" + escapeLike(value.trim()) + "%");
                }
                default -> {
                    // 枚举分支穷尽，此处不处理
                }
            }
        }
        return new FilterClause(sql.toString(), args);
    }

    /**
     * 业务表取数口径
     *
     * @param table           业务表名
     * @param selectColumns   查询列（AS 出来的 camelCase 别名，与各域 VO 同名）
     * @param delFlagCondition 逻辑删除条件
     * @param keywordColumns  关键字匹配的列（各表标题列名不同，数量也不同）
     * @param orderColumn     排序列
     * @param jsonColumns     需要从 JSON 文本解析成数组的列
     * @param nameColumns     需要补姓名的列（列名 → 行内姓名字段名）
     * @param selectArgs       SELECT 段里的占位符参数（必须排在 WHERE 参数之前绑定）
     * @param filterColumns   可过滤的列白名单（条件名 → 过滤规则）
     */
    private record BizTable(String table, String selectColumns, String delFlagCondition,
                            List<String> keywordColumns, String orderColumn,
                            List<String> jsonColumns, Map<String, String> nameColumns,
                            List<Object> selectArgs, Map<String, FilterRule> filterColumns) {
    }

    /** 过滤值的绑定类型 */
    private enum FilterValueType {
        /** 字符串等值 */
        STRING,
        /** 整型等值（状态 / 优先级 / 用户 ID 这类 bigint、integer 列） */
        LONG,
        /** 模糊匹配（值两端补 % 并转义通配符） */
        LIKE,
        /** 开关型条件，值为 true 时才拼上该条件 */
        FLAG
    }

    /**
     * 一条列过滤规则。
     *
     * @param sql  拼在 WHERE 后的 SQL 片段（FLAG 类型不带占位符，其余类型带一个 ?）
     * @param type 值的绑定类型
     */
    private record FilterRule(String sql, FilterValueType type) {
    }

    /** 过滤条件的 SQL 片段与参数 */
    private record FilterClause(String sql, List<Object> args) {
    }
}
