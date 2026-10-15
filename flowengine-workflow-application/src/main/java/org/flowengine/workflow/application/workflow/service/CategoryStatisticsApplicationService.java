package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.mapper.CategoryMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.CategoryPO;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 分类统计服务
 * 兼容前端 /procate/* 统计接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class CategoryStatisticsApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CategoryStatisticsApplicationService.class);

    private final InstInfoMapper instInfoMapper;
    private final CategoryMapper categoryMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    private static final String CACHE_KEY_HISTOGRAM = "flowengine:stats:histogram:";
    private static final String CACHE_KEY_PIECHART = "flowengine:stats:piechart:";
    private static final String CACHE_KEY_MONTHLY = "flowengine:stats:monthly:";
    private static final String CACHE_KEY_FORM_DESIGN = "flowengine:stats:formdesign:";

    // ==================== 柱状图统计 ====================

    /**
     * 获取柱状图数据（简洁版）
     * <p>
     * P2-3：原先这里 `return getHistogramDataWithDate(...)` 是同类自调用，Spring 缓存代理
     * 不会拦截内部调用，本方法上的 @Cacheable 完全不生效。改为与带日期版本各自独立走代理，
     * 共用私有方法 loadHistogramData；两个版本的缓存键在无日期入参时收敛为同一个
     * （`userId:null:null`），语义一致且不会因为多一份缓存而读到不同口径。
     * <p>
     * P2-2：缓存键补上 userId 维度。当前 SQL 未做 userId 过滤（口径是全量统计），
     * 补维度不改变现网结果；但一旦后续给 SQL 加上按人过滤，未带 userId 的键会立刻变成
     * 跨用户串数据的越权 Bug，这里提前把维度钉死。
     */
    @Cacheable(value = "stats:histogram", key = "#userId + ':null:null'",
            unless = "#result == null || #result.isEmpty()")
    public List<Map<String, Object>> getHistogramData(String userId) {
        return loadHistogramData(userId, null, null);
    }

    /**
     * 获取柱状图数据（带日期范围）
     * /procate/HistogramNum
     * @param userId    当前用户ID
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @return 柱状图数据列表
     */
    @Cacheable(value = "stats:histogram", key = "#userId + ':' + #startDate + ':' + #endDate",
            unless = "#result == null || #result.isEmpty()")
    public List<Map<String, Object>> getHistogramDataWithDate(String userId, String startDate, String endDate) {
        return loadHistogramData(userId, startDate, endDate);
    }

    /**
     * 柱状图数据实际加载逻辑（不走代理，缓存由上面两个入口方法控制）
     */
    private List<Map<String, Object>> loadHistogramData(String userId, String startDate, String endDate) {
        log.info("获取柱状图数据: userId={}, startDate={}, endDate={}", userId, startDate, endDate);

        List<Map<String, Object>> result = new ArrayList<>();

        try {
            LocalDateTime start = parseStartDate(startDate);
            LocalDateTime end = parseEndDate(endDate);

            List<Map<String, Object>> rawData = instInfoMapper.countGroupByProcDefForHistogram(start, end, 20);

            for (Map<String, Object> row : rawData) {
                Map<String, Object> item = new HashMap<>();
                item.put("procDefId", row.get("procdefid"));
                item.put("procDefName", row.get("procdefname"));
                item.put("count", row.get("count"));
                result.add(item);
            }

            if (result.isEmpty()) {
                result.add(createEmptyHistogramItem("请选择流程"));
                result.add(createEmptyHistogramItem("审批流程"));
                result.add(createEmptyHistogramItem("采购流程"));
            }

            log.info("获取柱状图数据完成: 共{}条", result.size());
        } catch (Exception e) {
            log.error("获取柱状图数据异常", e);
            result.add(createEmptyHistogramItem("请选择流程"));
            result.add(createEmptyHistogramItem("审批流程"));
            result.add(createEmptyHistogramItem("采购流程"));
        }

        return result;
    }

    private Map<String, Object> createEmptyHistogramItem(String name) {
        Map<String, Object> item = new HashMap<>();
        item.put("procDefId", "");
        item.put("procDefName", name);
        item.put("count", 0);
        return item;
    }

    // ==================== 饼图统计 ====================

    /**
     * 获取饼图数据（简洁版）
     * <p>
     * 同 P2-3 / P2-2 的整改说明见 {@link #getHistogramData(String)}：拆开自调用让缓存代理生效，
     * 并把 userId 钉进缓存键。
     */
    @Cacheable(value = "stats:piechart", key = "#userId + ':null:null'",
            unless = "#result == null || #result.isEmpty()")
    public List<Map<String, Object>> getPieChartData(String userId) {
        return loadPieChartData(userId, null, null);
    }

    /**
     * 获取饼图数据（带日期范围）
     * /procate/pieChartNum
     * @param userId    当前用户ID
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @return 饼图数据列表
     */
    @Cacheable(value = "stats:piechart", key = "#userId + ':' + #startDate + ':' + #endDate",
            unless = "#result == null || #result.isEmpty()")
    public List<Map<String, Object>> getPieChartDataWithDate(String userId, String startDate, String endDate) {
        return loadPieChartData(userId, startDate, endDate);
    }

    /**
     * 饼图数据实际加载逻辑（不走代理，缓存由上面两个入口方法控制）
     */
    private List<Map<String, Object>> loadPieChartData(String userId, String startDate, String endDate) {
        log.info("获取饼图数据: userId={}, startDate={}, endDate={}", userId, startDate, endDate);

        List<Map<String, Object>> result = new ArrayList<>();

        try {
            LocalDateTime start = parseStartDate(startDate);
            LocalDateTime end = parseEndDate(endDate);

            List<Map<String, Object>> rawData = instInfoMapper.countGroupByStatusForPieChart(start, end);

            Map<Integer, String> statusNames = Map.of(
                    0, "草稿",
                    1, "申请",
                    2, "执行中",
                    3, "已办结",
                    4, "已撤回",
                    5, "已作废"
            );

            long totalCount = 0;
            for (Map<String, Object> row : rawData) {
                totalCount += ((Number) row.get("count")).longValue();
            }

            for (Map<String, Object> row : rawData) {
                Map<String, Object> item = new HashMap<>();
                Integer status = ((Number) row.get("status")).intValue();
                Long count = ((Number) row.get("count")).longValue();
                Double percentage = totalCount > 0 ? (double) count / totalCount * 100 : 0.0;

                item.put("status", status);
                item.put("name", statusNames.getOrDefault(status, "未知"));
                item.put("value", count);
                item.put("percentage", Math.round(percentage * 100.0) / 100.0);
                result.add(item);
            }

            if (result.isEmpty()) {
                result.add(createEmptyPieChartItem("进行中", 0));
                result.add(createEmptyPieChartItem("已完成", 0));
                result.add(createEmptyPieChartItem("已撤回", 0));
            }

            log.info("获取饼图数据完成: 共{}条", result.size());
        } catch (Exception e) {
            log.error("获取饼图数据异常", e);
            result.add(createEmptyPieChartItem("进行中", 0));
            result.add(createEmptyPieChartItem("已完成", 0));
            result.add(createEmptyPieChartItem("已撤回", 0));
        }

        return result;
    }

    private Map<String, Object> createEmptyPieChartItem(String name, int value) {
        Map<String, Object> item = new HashMap<>();
        item.put("status", 0);
        item.put("name", name);
        item.put("value", value);
        item.put("percentage", 0.0);
        return item;
    }

    // ==================== 表单设计统计 ====================

    /**
     * 获取表单设计统计数据
     * /procate/formFormdesignChart
     * @return 表单设计统计
     */
    @Cacheable(value = "stats:formdesign", key = "'formstats'",
            unless = "#result == null")
    public Map<String, Object> getFormDesignStats() {
        log.info("获取表单设计统计数据");

        Map<String, Object> result = new HashMap<>();

        try {
            long totalForms = categoryMapper.selectCount(
                    Wrappers.<CategoryPO>lambdaQuery()
                            .eq(CategoryPO::getDelFlag, 0)
            );

            long publishedForms = categoryMapper.selectCount(
                    Wrappers.<CategoryPO>lambdaQuery()
                            .eq(CategoryPO::getDelFlag, 0)
                            .eq(CategoryPO::getStatus, 1)
            );

            long draftForms = totalForms - publishedForms;

            result.put("totalForms", totalForms);
            result.put("publishedForms", publishedForms);
            result.put("draftForms", draftForms);
            result.put("totalFields", 0);
            result.put("success", true);

            log.info("获取表单设计统计完成: totalForms={}, publishedForms={}", totalForms, publishedForms);
        } catch (Exception e) {
            log.error("获取表单设计统计异常", e);
            result.put("totalForms", 0);
            result.put("publishedForms", 0);
            result.put("draftForms", 0);
            result.put("totalFields", 0);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    // ==================== 月度工作数据 ====================

    /**
     * 获取月度工作数据
     * /procate/monthlyWorkData
     * @param year  年份（可选，默认当前年）
     * @param month 月份（可选，默认当前月）
     * @return 月度工作统计数据
     */
    @Cacheable(value = "stats:monthly", key = "#year + ':' + #month",
            unless = "#result == null")
    public Map<String, Object> getMonthlyWorkData(Integer year, Integer month) {
        log.info("获取月度工作数据: year={}, month={}", year, month);

        Map<String, Object> result = new HashMap<>();

        try {
            LocalDate now = LocalDate.now();
            if (year == null) year = now.getYear();
            if (month == null) month = now.getMonthValue();

            LocalDate startDate = LocalDate.of(year, month, 1);
            LocalDate endDate = startDate.plusMonths(1).minusDays(1);

            LocalDateTime startDateTime = startDate.atStartOfDay();
            LocalDateTime endDateTime = endDate.atTime(23, 59, 59);

            List<Map<String, Object>> monthlyData = instInfoMapper.countMonthlyWorkData(startDateTime, endDateTime);

            List<Map<String, Object>> dailyData = new ArrayList<>();
            for (int day = 1; day <= endDate.getDayOfMonth(); day++) {
                Map<String, Object> dayData = new HashMap<>();
                dayData.put("date", String.format("%04d-%02d-%02d", year, month, day));
                dayData.put("started", 0);
                dayData.put("handled", 0);
                dayData.put("completed", 0);
                dailyData.add(dayData);
            }

            for (Map<String, Object> row : monthlyData) {
                String monthStr = row.get("month") != null ? row.get("month").toString() : "";
                if (monthStr.equals(String.format("%04d-%02d", year, month))) {
                    long started = row.get("started") != null ? ((Number) row.get("started")).longValue() : 0;
                    long completed = row.get("completed") != null ? ((Number) row.get("completed")).longValue() : 0;

                    result.put("totalStarted", started);
                    result.put("totalCompleted", completed);
                    result.put("avgPerDay", started / (double) endDate.getDayOfMonth());
                }
            }

            if (!result.containsKey("totalStarted")) {
                result.put("totalStarted", 0);
                result.put("totalCompleted", 0);
                result.put("avgPerDay", 0.0);
            }

            result.put("year", year);
            result.put("month", month);
            result.put("dailyData", dailyData);
            result.put("success", true);

            log.info("获取月度工作数据完成: year={}, month={}, started={}",
                    year, month, result.get("totalStarted"));
        } catch (Exception e) {
            log.error("获取月度工作数据异常", e);
            result.put("year", year);
            result.put("month", month);
            result.put("totalStarted", 0);
            result.put("totalCompleted", 0);
            result.put("avgPerDay", 0.0);
            result.put("dailyData", new ArrayList<>());
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    // ==================== 辅助方法 ====================

    /**
     * 解析开始日期
     */
    private LocalDateTime parseStartDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return LocalDateTime.now().minusMonths(1).withDayOfMonth(1);
        }
        try {
            return LocalDateTime.parse(dateStr + " 00:00:00",
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            log.warn("解析开始日期失败 {}, 使用默认日期", dateStr);
            return LocalDateTime.now().minusMonths(1).withDayOfMonth(1);
        }
    }

    /**
     * 解析结束日期
     */
    private LocalDateTime parseEndDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(dateStr + " 23:59:59",
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            log.warn("解析结束日期失败: {}, 使用默认日期", dateStr);
            return LocalDateTime.now();
        }
    }

    /**
     * 缓存结果到Redis
     */
    private void cacheResult(String key, Object value, long timeout, TimeUnit unit) {
        try {
            redisTemplate.opsForValue().set(key, value, timeout, unit);
        } catch (Exception e) {
            log.warn("缓存结果失败: key={}", key, e);
        }
    }

    /**
     * 从Redis获取缓存
     */
    @SuppressWarnings("unchecked")
    private <T> T getCachedResult(String key, Class<T> clazz) {
        try {
            Object value = redisTemplate.opsForValue().get(key);
            if (value != null && clazz.isInstance(value)) {
                return clazz.cast(value);
            }
        } catch (Exception e) {
            log.warn("获取缓存失败: key={}", key, e);
        }
        return null;
    }
}
