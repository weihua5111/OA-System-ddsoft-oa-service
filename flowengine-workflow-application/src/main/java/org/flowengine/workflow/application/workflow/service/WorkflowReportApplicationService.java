package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.workflow.domain.model.report.WorkflowReportQuery;
import org.flowengine.workflow.domain.model.user.SysDept;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.SysDeptRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.repository.WorkflowReportRepository;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 审批业务报表应用服务。
 *
 * <p>：为「工作流 → 业务报表」页提供聚合数据。
 * 与旧 {@code WorkflowStatisticsController} / {@code flowengine-bi} 的统计接口完全独立，
 * 不改动它们的行为。</p>
 *
 * <p><b>职责边界</b>：本类只做「参数归一化 + 数据权限 + 短缓存 + 响应整形」，
 * 所有口径都落在 {@link WorkflowReportRepository} 背后 Mapper 的 SQL 里，避免同一指标出现两套算法。</p>
 *
 * <p>AD-002 第七批：注入收口为 domain 端口（WorkflowReportRepository/SysUserRepository/
 * SysDeptRepository），WorkflowReportQuery 原样迁入 domain.model.report；
 * 方法体逻辑/缓存口径/数据权限计算零改动。</p>
 *
 * <p><b>数据权限</b>：
 * <ul>
 *   <li>{@code all}（默认）：不限制发起人；</li>
 *   <li>{@code self}：只看当前用户发起的实例；</li>
 *   <li>{@code dept}：只看当前用户所在部门及子部门的成员发起的实例。</li>
 * </ul>
 * 前端传的 scope 只作为枚举，具体的部门/用户 ID 全部由后端计算，防止越权传参。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowReportApplicationService {

    /** 聚合结果短缓存前缀 */
    private static final String CACHE_PREFIX = "workflow:report:";

    /** 聚合结果缓存时长：报表允许 60 秒延迟，换取高并发下的稳定响应 */
    private static final Duration CACHE_TTL = Duration.ofSeconds(60);

    /** 默认统计窗口：近 30 天 */
    private static final int DEFAULT_DAYS = 30;

    /** 明细导出上限：超过时提示缩小筛选范围，避免一次拉爆内存 */
    public static final int EXPORT_LIMIT = 50000;

    /** 空日期容错格式：前端日期选择器常见输出 */
    private static final DateTimeFormatter SPACE_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter SPACE_DATE_MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final WorkflowReportRepository reportRepository;
    private final SysUserRepository sysUserRepository;
    private final SysDeptRepository sysDeptRepository;

    // ==================== 参数准备 ====================

    /**
     * 把前端原始参数归一化成 Mapper 可直接使用的查询对象。
     *
     * <p>时间区间统一为左闭右开；只传日期时，结束日期按「包含当天」处理（+1 天）。</p>
     *
     * @param start      起始时间，支持 yyyy-MM-dd / yyyy-MM-dd HH:mm[:ss] / ISO
     * @param end        结束时间，同上；只传日期时包含当天
     * @param procKeys   流程 key，多个用英文逗号分隔
     * @param categoryId 流程分类 ID
     * @param deptId     发起部门 ID（会展开为该部门及其子部门）
     * @param scope      all / self / dept
     * @param granularity 趋势粒度 day / week / month（为空时按区间自动选择）
     */
    public WorkflowReportQuery prepare(String start, String end, String procKeys, String categoryId,
                                       String deptId, String scope, String granularity) {
        WorkflowReportQuery q = new WorkflowReportQuery();

        LocalDateTime nowEnd = LocalDate.now().plusDays(1).atStartOfDay();
        LocalDateTime parsedStart = parseDateTime(start, false);
        LocalDateTime parsedEnd = parseDateTime(end, true);

        q.setEnd(parsedEnd != null ? parsedEnd : nowEnd);
        q.setStart(parsedStart != null ? parsedStart : q.getEnd().minusDays(DEFAULT_DAYS));
        // 区间非法（起 >= 止）时兜底成 1 天，保证 SQL 永远能返回数据而不是整页报错
        if (!q.getStart().isBefore(q.getEnd())) {
            q.setStart(q.getEnd().minusDays(1));
        }

        q.setProcKeys(splitProcKeys(procKeys));
        q.setCategoryId(isBlank(categoryId) ? null : categoryId.trim());
        q.setGranularity(resolveGranularity(granularity, q.getStart(), q.getEnd()));
        applyScope(q, scope, deptId);
        return q;
    }

    // ==================== 聚合查询 ====================

    /**
     * KPI 汇总：发起量 / 办结量 / 办结率 / 平均办结时长 / 超时率 / 当前积压。
     */
    public Map<String, Object> summary(WorkflowReportQuery q) {
        return cached("summary", q, () -> {
            Map<String, Object> row = reportRepository.selectSummary(q);
            if (row == null) {
                row = Collections.emptyMap();
            }
            Map<String, Object> result = new LinkedHashMap<>();
            long started = toLong(row.get("startedCount"));
            long completed = toLong(row.get("completedCount"));
            long timeout = toLong(row.get("timeoutCompleted"));

            result.put("startedCount", started);
            result.put("completedCount", completed);
            result.put("completionRate", percent(completed, started));
            result.put("avgHours", row.get("avgHours") == null ? 0 : row.get("avgHours"));
            result.put("timeoutRate", percent(timeout, completed));
            // 积压是「此刻」的口径，不受时间区间影响，因此单独查询
            result.put("backlogCount", reportRepository.selectBacklog(q));
            return result;
        });
    }

    /**
     * 发起/办结趋势 + 平均办结时长。
     */
    public List<Map<String, Object>> trend(WorkflowReportQuery q) {
        return cached("trend", q, () -> reportRepository.selectTrend(q));
    }

    /**
     * 按流程维度 Top N（发起量降序）。
     */
    public List<Map<String, Object>> byCategory(WorkflowReportQuery q) {
        int limit = normalizeLimit(q.getLimit(), 10);
        q.setLimit(limit);
        return cached("category", q, () -> reportRepository.selectByCategory(q));
    }

    /**
     * 按发起人所属部门 Top N（发起量降序）。
     */
    public List<Map<String, Object>> byDept(WorkflowReportQuery q) {
        int limit = normalizeLimit(q.getLimit(), 10);
        q.setLimit(limit);
        return cached("dept", q, () -> reportRepository.selectByDept(q));
    }

    /**
     * 办结时长分布，固定 5 个桶，空桶补 0，前端直接画柱状图。
     */
    public List<Map<String, Object>> durationDistribution(WorkflowReportQuery q) {
        return cached("duration", q, () -> {
            Map<String, Object> row = reportRepository.selectDurationDistribution(q);
            if (row == null) {
                row = Collections.emptyMap();
            }
            String[][] buckets = {
                    {"lt2h", "2小时以内"},
                    {"h2to8", "2-8小时"},
                    {"h8to24", "8-24小时"},
                    {"d1to3", "1-3天"},
                    {"gt3d", "3天以上"}
            };
            List<Map<String, Object>> list = new ArrayList<>(buckets.length);
            for (String[] bucket : buckets) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("bucket", bucket[0]);
                item.put("label", bucket[1]);
                item.put("count", toLong(row.get(bucket[0])));
                list.add(item);
            }
            return list;
        });
    }

    /**
     * 明细分页。
     *
     * @param page      页码（从 1 开始）
     * @param size      每页条数（1-200）
     * @param sortField startTime / durationHours
     * @param sortOrder asc / desc
     */
    public Map<String, Object> instances(WorkflowReportQuery q, Integer page, Integer size,
                                         String sortField, String sortOrder) {
        int safeSize = size == null ? 20 : Math.min(Math.max(size, 1), 200);
        int safePage = page == null ? 1 : Math.max(page, 1);

        q.setSize(safeSize);
        q.setOffset((safePage - 1) * safeSize);
        // 排序字段只接受白名单，SQL 里再走 <choose> 映射到真实列/表达式
        q.setSortField("durationHours".equals(sortField) ? "durationHours" : "startTime");
        q.setSortOrder("asc".equalsIgnoreCase(sortOrder) ? "asc" : "desc");

        long total = reportRepository.countInstances(q);
        List<Map<String, Object>> rows = total == 0
                ? Collections.emptyList()
                : reportRepository.selectInstances(q);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("page", safePage);
        result.put("size", safeSize);
        result.put("rows", rows);
        return result;
    }

    /**
     * 导出用明细（不分页，最多 {@link #EXPORT_LIMIT} 行）。
     */
    public List<Map<String, Object>> exportRows(WorkflowReportQuery q) {
        q.setLimit(EXPORT_LIMIT);
        return reportRepository.selectForExport(q);
    }

    // ==================== 内部工具 ====================

    /**
     * 聚合结果短缓存。Redis 异常时直接回源，不让缓存故障把报表页整页打挂。
     */
    @SuppressWarnings("unchecked")
    private <T> T cached(String name, WorkflowReportQuery q, Supplier<T> loader) {
        String key = CACHE_PREFIX + name + ':' + q.fingerprint();
        try {
            Object hit = RedisUtils.getCacheObject(key);
            if (hit != null) {
                return (T) hit;
            }
        } catch (Exception e) {
            log.warn("[业务报表] 读取缓存失败，回源查询: key={}, err={}", key, e.getMessage());
        }

        T value = loader.get();
        if (value != null) {
            try {
                RedisUtils.setCacheObject(key, value, CACHE_TTL);
            } catch (Exception e) {
                log.warn("[业务报表] 写入缓存失败: key={}, err={}", key, e.getMessage());
            }
        }
        return value;
    }

    /**
     * 应用数据范围：把 scope 转成具体的 starter / deptIds 条件。
     */
    private void applyScope(WorkflowReportQuery q, String scope, String deptId) {
        if ("self".equalsIgnoreCase(scope)) {
            Long userId = currentUserId();
            if (userId != null) {
                q.setStarter(String.valueOf(userId));
            }
        }

        Long explicitDept = parseLong(deptId);
        if (explicitDept != null) {
            q.setDeptIds(resolveDeptSubtree(explicitDept));
            return;
        }
        if ("dept".equalsIgnoreCase(scope)) {
            Long userId = currentUserId();
            if (userId != null) {
                SysUser user = sysUserRepository.findByUserId(userId);
                if (user != null && user.getDeptId() != null) {
                    q.setDeptIds(resolveDeptSubtree(user.getDeptId()));
                }
            }
        }
    }

    /**
     * 展开部门子树（含自身）。
     *
     * <p>部门树体量小（通常几百行），一次性取全量后在内存里 BFS，
     * 比递归 SQL 更简单，也不会因为某个库缺递归 CTE 权限而失败。</p>
     */
    private List<Long> resolveDeptSubtree(Long rootDeptId) {
        List<SysDept> all = sysDeptRepository.findAllDepts();
        Map<Long, List<Long>> children = new LinkedHashMap<>();
        for (SysDept dept : all) {
            if (dept.getParentId() != null) {
                children.computeIfAbsent(dept.getParentId(), k -> new ArrayList<>()).add(dept.getDeptId());
            }
        }

        Set<Long> result = new LinkedHashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        result.add(rootDeptId);
        queue.add(rootDeptId);
        while (!queue.isEmpty()) {
            List<Long> childIds = children.get(queue.poll());
            if (childIds == null) {
                continue;
            }
            for (Long childId : childIds) {
                // contains 同时兼任环检测，脏数据里的自引用不会把 BFS 卡死
                if (result.add(childId)) {
                    queue.add(childId);
                }
            }
        }
        return new ArrayList<>(result);
    }

    /**
     * 当前登录用户 ID；未登录或取不到时返回 null（调用方据此跳过用户维度过滤）。
     */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            log.warn("[业务报表] 获取当前用户失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 趋势粒度：显式传值优先；未传时按区间长度自动选择，保证趋势图点数在可读范围。
     */
    private String resolveGranularity(String granularity, LocalDateTime start, LocalDateTime end) {
        if ("day".equalsIgnoreCase(granularity) || "week".equalsIgnoreCase(granularity)
                || "month".equalsIgnoreCase(granularity)) {
            return granularity.toLowerCase();
        }
        long days = java.time.Duration.between(start, end).toDays();
        if (days <= 31) {
            return "day";
        }
        return days <= 180 ? "week" : "month";
    }

    /**
     * 解析前端时间参数，支持日期/分钟/秒/ISO 四种常见格式。
     *
     * @param endBound true 表示这是区间上界：只传日期时按「包含当天」+1 天
     * @return 解析失败返回 null，由调用方套用默认窗口
     */
    private LocalDateTime parseDateTime(String value, boolean endBound) {
        if (isBlank(value)) {
            return null;
        }
        String text = value.trim();
        try {
            if (text.length() == 10) {
                LocalDate date = LocalDate.parse(text);
                return endBound ? date.plusDays(1).atStartOfDay() : date.atStartOfDay();
            }
            if (text.indexOf('T') > 0) {
                return LocalDateTime.parse(text);
            }
            if (text.length() == 16) {
                return LocalDateTime.parse(text, SPACE_DATE_MINUTE);
            }
            return LocalDateTime.parse(text, SPACE_DATE_TIME);
        } catch (DateTimeParseException e) {
            log.warn("[业务报表] 时间参数解析失败，按默认窗口处理: {}", text);
            return null;
        }
    }

    /** 拆分流程 key 列表，过滤空值并限制数量，防止超长 IN 列表 */
    private List<String> splitProcKeys(String procKeys) {
        if (isBlank(procKeys)) {
            return null;
        }
        List<String> keys = new ArrayList<>();
        for (String key : procKeys.split(",")) {
            String trimmed = key.trim();
            if (!trimmed.isEmpty() && !keys.contains(trimmed)) {
                keys.add(trimmed);
            }
            if (keys.size() >= 200) {
                break;
            }
        }
        return keys.isEmpty() ? null : keys;
    }

    private int normalizeLimit(Integer limit, int defaultValue) {
        if (limit == null || limit <= 0) {
            return defaultValue;
        }
        return Math.min(limit, 50);
    }

    private long toLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    /** 百分比，保留 2 位小数；分母为 0 时返回 0 */
    private double percent(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0D;
        }
        return Math.round(numerator * 10000.0 / denominator) / 100.0;
    }

    private Long parseLong(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
