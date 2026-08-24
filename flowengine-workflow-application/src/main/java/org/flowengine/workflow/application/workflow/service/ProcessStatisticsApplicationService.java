package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.workflow.vo.CategoryTreeNodeVO;
import org.flowengine.workflow.infrastructure.workflow.mapper.CategoryMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.CategoryPO;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 流程统计应用服务 - 2.11 流程分类与统计
 * <p>
 * 包含柱状图、饼图、表单设计统计、月度工作数据等功能
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ProcessStatisticsApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessStatisticsApplicationService.class);

    private final InstInfoMapper instInfoMapper;
    private final CategoryMapper categoryMapper;
    private final ProcessDefinitionMapper processDefinitionMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    private static final String CACHE_KEY_PREFIX = "flowengine:stats:";
    private static final long CACHE_TTL_SECONDS = 300; // 5分钟缓存

    // ==================== 柱状图统计 ====================

    /**
     * 获取柱状图数据 - /procate/HistogramNum
     * <p>
     * 返回格式：[{name: "我办理", "1月": 0, "2月": 0, ...}, {name: "我发起", "1月": 0, "2月": 0, ...}]
     */
    public List<Map<String, Object>> getHistogramData(String me) {
        log.info("获取柱状图数据: me={}", me);
        String cacheKey = CACHE_KEY_PREFIX + "histogram:" + me;

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cached = (List<Map<String, Object>>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            log.info("柱状图数据命中缓存: me={}", me);
            return cached;
        }

        List<Map<String, Object>> result = new ArrayList<>();

        // 获取申请数据
        Map<Long, Long> appliedData = countByMonthApplied(me);
        Map<String, Object> appliedMap = new LinkedHashMap<>();
        appliedMap.put("name", "我发起");
        for (int i = 1; i <= 12; i++) {
            appliedMap.put(i + "月", appliedData.getOrDefault((long) i, 0L));
        }

        // 获取办理数据
        Map<Long, Long> handledData = countByMonthHandled(me);
        Map<String, Object> handledMap = new LinkedHashMap<>();
        handledMap.put("name", "我办理");
        for (int i = 1; i <= 12; i++) {
            handledMap.put(i + "月", handledData.getOrDefault((long) i, 0L));
        }

        result.add(handledMap);
        result.add(appliedMap);

        // 缓存结果
        try {
            redisTemplate.opsForValue().set(cacheKey, result, CACHE_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("柱状图数据缓存失败: me={}", me, e);
        }

        return result;
    }

    /**
     * 按月统计申请数量
     */
    private Map<Long, Long> countByMonthApplied(String me) {
        Map<Long, Long> result = new HashMap<>();
        try {
            List<Map<String, Object>> rawData = instInfoMapper.countByMonthApplied(me);
            for (Map<String, Object> row : rawData) {
                Object monthObj = row.get("month");
                Object numObj = row.get("num");
                if (monthObj != null && numObj != null) {
                    long month = ((Number) monthObj).longValue();
                    long num = ((Number) numObj).longValue();
                    result.put(month, num);
                }
            }
        } catch (Exception e) {
            log.warn("统计申请数据失败: me={}", me, e);
        }
        return result;
    }

    /**
     * 按月统计办理数量
     */
    private Map<Long, Long> countByMonthHandled(String me) {
        Map<Long, Long> result = new HashMap<>();
        try {
            List<Map<String, Object>> rawData = instInfoMapper.countByMonthHandled(me);
            for (Map<String, Object> row : rawData) {
                Object monthObj = row.get("month");
                Object numObj = row.get("num");
                if (monthObj != null && numObj != null) {
                    long month = ((Number) monthObj).longValue();
                    long num = ((Number) numObj).longValue();
                    result.put(month, num);
                }
            }
        } catch (Exception e) {
            log.warn("统计办理数据失败: me={}", me, e);
        }
        return result;
    }

    // ==================== 饼图统计 ====================

    /**
     * 获取饼图数据 - /procate/pieChartNum
     * <p>
     * 返回格式：[{name: "进行中", status: 1, value: 0, percentage: 0}, ...]
     */
    public List<Map<String, Object>> getPieChartData(String me) {
        log.info("获取饼图数据: me={}", me);
        String cacheKey = CACHE_KEY_PREFIX + "piechart:" + me;

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cached = (List<Map<String, Object>>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            log.info("饼图数据命中缓存: me={}", me);
            return cached;
        }

        List<Map<String, Object>> result = new ArrayList<>();

        try {
            List<Map<String, Object>> rawData = instInfoMapper.countByStatusForPieChart(me);

            // 状态反映射
            Map<Integer, String> statusNames = Map.of(
                    0, "草稿",
                    1, "申请",
                    2, "执行中",
                    3, "已完工",
                    4, "已撤回",
                    5, "已终止"
            );

            // 计算总数
            long totalCount = rawData.stream()
                    .mapToLong(row -> ((Number) row.get("num")).longValue())
                    .sum();

            // 构建结果
            for (Map<String, Object> row : rawData) {
                int status = ((Number) row.get("status")).intValue();
                long num = ((Number) row.get("num")).longValue();
                double percentage = totalCount > 0 ? (double) num / totalCount * 100 : 0.0;

                Map<String, Object> item = new LinkedHashMap<>();
                item.put("name", statusNames.getOrDefault(status, "未知"));
                item.put("status", status);
                item.put("value", num);
                item.put("percentage", Math.round(percentage * 100.0) / 100.0);
                result.add(item);
            }

            // 如果为空，返回默认数据
            if (result.isEmpty()) {
                result.add(createPieChartItem("进行中", 1, 0L, 0.0));
                result.add(createPieChartItem("已完工", 3, 0L, 0.0));
                result.add(createPieChartItem("已撤回", 4, 0L, 0.0));
            }

        } catch (Exception e) {
            log.error("获取饼图数据异常: me={}", me, e);
            result.add(createPieChartItem("进行中", 1, 0L, 0.0));
            result.add(createPieChartItem("已完工", 3, 0L, 0.0));
            result.add(createPieChartItem("已撤回", 4, 0L, 0.0));
        }

        // 缓存结果
        try {
            redisTemplate.opsForValue().set(cacheKey, result, CACHE_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("饼图数据缓存失败: me={}", me, e);
        }

        return result;
    }

    private Map<String, Object> createPieChartItem(String name, int status, long value, double percentage) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("name", name);
        item.put("status", status);
        item.put("value", value);
        item.put("percentage", percentage);
        return item;
    }

    // ==================== 表单设计统计 ====================

    /**
     * 获取表单设计统计数据 - /procate/formFormdesignChart
     */
    public Map<String, Object> getFormDesignData(String me, Integer formId, String userId,
                                                  String paramDeptId, String startTime, String endTime) {
        log.info("获取表单设计统计数据: me={}, formId={}", me, formId);
        String cacheKey = CACHE_KEY_PREFIX + "formdesign:" + formId;

        @SuppressWarnings("unchecked")
        Map<String, Object> cached = (Map<String, Object>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            log.info("表单设计数据命中缓存: formId={}", formId);
            return cached;
        }

        Map<String, Object> result = new LinkedHashMap<>();

        try {
            // 获取表单配置
            List<CategoryPO> categories = categoryMapper.selectAll().stream()
                    .filter(c -> c.getDelFlag() == null || c.getDelFlag() == 0)
                    .collect(Collectors.toList());

            // 统计表单数量
            long totalForms = categories.size();
            long publishedForms = categories.stream()
                    .filter(c -> c.getStatus() != null && c.getStatus() == 1)
                    .count();

            result.put("totalForms", totalForms);
            result.put("publishedForms", publishedForms);
            result.put("draftForms", totalForms - publishedForms);
            result.put("totalFields", 0);

            // 如果有用户和部门信息，添加流程分析数据
            if (userId != null && paramDeptId != null) {
                List<Map<String, Object>> processAnalysisData = getProcessAnalysisData(me, userId, paramDeptId, startTime, endTime);
                result.put("processAnalysisData", processAnalysisData);
            }

            result.put("success", true);

        } catch (Exception e) {
            log.error("获取表单设计统计数据异常: me={}, formId={}", me, formId, e);
            result.put("totalForms", 0);
            result.put("publishedForms", 0);
            result.put("draftForms", 0);
            result.put("totalFields", 0);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        // 缓存结果
        try {
            redisTemplate.opsForValue().set(cacheKey, result, CACHE_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("表单设计数据缓存失败: formId={}", formId, e);
        }

        return result;
    }

    /**
     * 获取流程分析数据
     */
    private List<Map<String, Object>> getProcessAnalysisData(String me, String userId, String deptId,
                                                             String startTime, String endTime) {
        List<Map<String, Object>> result = new ArrayList<>();

        try {
            // 获取申请数据
            Map<Long, Long> appliedData = countByMonthApplied(me);
            Map<String, Object> appliedMap = new LinkedHashMap<>();
            appliedMap.put("name", "我发起");
            for (int i = 1; i <= 12; i++) {
                appliedMap.put(i + "月", appliedData.getOrDefault((long) i, 0L));
            }

            // 获取办理数据
            Map<Long, Long> handledData = countByMonthHandled(me);
            Map<String, Object> handledMap = new LinkedHashMap<>();
            handledMap.put("name", "我办理");
            for (int i = 1; i <= 12; i++) {
                handledMap.put(i + "月", handledData.getOrDefault((long) i, 0L));
            }

            result.add(handledMap);
            result.add(appliedMap);
        } catch (Exception e) {
            log.warn("获取流程分析数据失败", e);
        }

        return result;
    }

    // ==================== 月度工作数据 ====================

    /**
     * 获取月度工作统计数据 - /procate/monthlyWorkData
     * <p>
     * 返回格式：[{name: "我经办", ...}, {name: "我发起", ...}, {name: "我主管", ...}]
     */
    public List<Map<String, Object>> getMonthlyWorkData(String me) {
        log.info("获取月度工作数据: me={}", me);
        String cacheKey = CACHE_KEY_PREFIX + "monthly:" + me;

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cached = (List<Map<String, Object>>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            log.info("月度工作数据命中缓存: me={}", me);
            return cached;
        }

        List<Map<String, Object>> result = new ArrayList<>();

        // 获取经办数据
        Map<Long, Long> jingbanData = countByMonthJingban(me);
        Map<String, Object> jingbanMap = new LinkedHashMap<>();
        jingbanMap.put("name", "我经办");
        for (int i = 1; i <= 12; i++) {
            jingbanMap.put(i + "月", jingbanData.getOrDefault((long) i, 0L));
        }

        // 获取申请数据
        Map<Long, Long> appliedData = countByMonthApplied(me);
        Map<String, Object> appliedMap = new LinkedHashMap<>();
        appliedMap.put("name", "我发起");
        for (int i = 1; i <= 12; i++) {
            appliedMap.put(i + "月", appliedData.getOrDefault((long) i, 0L));
        }

        // 获取主办数据
        Map<Long, Long> zhubanData = countByMonthZhuban(me);
        Map<String, Object> zhubanMap = new LinkedHashMap<>();
        zhubanMap.put("name", "我主办");
        for (int i = 1; i <= 12; i++) {
            zhubanMap.put(i + "月", zhubanData.getOrDefault((long) i, 0L));
        }

        result.add(jingbanMap);
        result.add(appliedMap);
        result.add(zhubanMap);

        // 缓存结果
        try {
            redisTemplate.opsForValue().set(cacheKey, result, CACHE_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("月度工作数据缓存失败: me={}", me, e);
        }

        return result;
    }

    /**
     * 按月统计经办数量
     */
    private Map<Long, Long> countByMonthJingban(String me) {
        Map<Long, Long> result = new HashMap<>();
        try {
            List<Map<String, Object>> rawData = instInfoMapper.countByMonthJingban(me);
            for (Map<String, Object> row : rawData) {
                Object monthObj = row.get("month");
                Object numObj = row.get("num");
                if (monthObj != null && numObj != null) {
                    long month = ((Number) monthObj).longValue();
                    long num = ((Number) numObj).longValue();
                    result.put(month, num);
                }
            }
        } catch (Exception e) {
            log.warn("统计经办数据失败: me={}", me, e);
        }
        return result;
    }

    /**
     * 按月统计主办数量
     */
    private Map<Long, Long> countByMonthZhuban(String me) {
        Map<Long, Long> result = new HashMap<>();
        try {
            List<Map<String, Object>> rawData = instInfoMapper.countByMonthZhuban(me);
            for (Map<String, Object> row : rawData) {
                Object monthObj = row.get("month");
                Object numObj = row.get("num");
                if (monthObj != null && numObj != null) {
                    long month = ((Number) monthObj).longValue();
                    long num = ((Number) numObj).longValue();
                    result.put(month, num);
                }
            }
        } catch (Exception e) {
            log.warn("统计主办数据失败: me={}", me, e);
        }
        return result;
    }

    // ==================== 辅助方法 ====================

    /**
     * 解析开始时间
     */
    private LocalDateTime parseStartDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return LocalDateTime.now().minusMonths(1).withDayOfMonth(1);
        }
        try {
            return LocalDateTime.parse(dateStr + " 00:00:00",
                    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            log.warn("解析开始日期失败 {}, 使用默认日期", dateStr);
            return LocalDateTime.now().minusMonths(1).withDayOfMonth(1);
        }
    }

    /**
     * 解析结束时间
     */
    private LocalDateTime parseEndDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(dateStr + " 23:59:59",
                    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            log.warn("解析结束日期失败: {}, 使用默认日期", dateStr);
            return LocalDateTime.now();
        }
    }
}
