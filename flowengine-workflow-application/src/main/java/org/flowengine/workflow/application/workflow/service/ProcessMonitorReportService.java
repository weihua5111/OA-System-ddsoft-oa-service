package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.application.workflow.dto.HistogramDataVO;
import org.flowengine.workflow.application.workflow.dto.PieChartDataVO;
import org.flowengine.workflow.application.workflow.dto.MonthlyWorkDataVO;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程监控报表服务
 * 职责：流程监控报表和导出功能
 * 开发时间：2026-09-05
 * 作者：chenweihua
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "包含复杂统计查询和报表生成，用于流程监控报表，不适合简单的Repository端口抽象")
public class ProcessMonitorReportService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessMonitorReportService.class);

    private final InstInfoMapper instInfoMapper;

    /**
     * 获取柱状图统计数据-各流程定义使用次数
     */
    @Cacheable(value = "monitor:histogram", key = "#startDate + ':' + #endDate", unless = "#result == null || #result.isEmpty()")
    public List<HistogramDataVO> getHistogramData(String startDate, String endDate, String me) {
        log.info("获取柱状图数据: startDate={}, endDate={}, me={}", startDate, endDate, me);

        List<HistogramDataVO> result = new ArrayList<>();

        try {
            LocalDateTime start = parseDate(startDate);
            LocalDateTime end = parseDateEnd(endDate);

            List<Map<String, Object>> rawData = instInfoMapper.countGroupByProcDefForHistogram(start, end, 20);

            for (Map<String, Object> row : rawData) {
                String procDefId = row.get("procdefid") != null ? row.get("procdefid").toString() : "";
                String procDefName = row.get("procdefname") != null ? row.get("procdefname").toString() : "未知流程";
                Long count = row.get("count") != null ? ((Number) row.get("count")).longValue() : 0L;

                result.add(new HistogramDataVO(procDefId, procDefName, count));
            }

            log.info("获取柱状图数据完成: 共{}条", result.size());
        } catch (Exception e) {
            log.error("获取柱状图数据异常", e);
        }

        return result;
    }

    /**
     * 获取饼图统计数据 - 各状态流程实例占比
     */
    @Cacheable(value = "monitor:piechart", key = "#startDate + ':' + #endDate", unless = "#result == null || #result.isEmpty()")
    public List<PieChartDataVO> getPieChartData(String startDate, String endDate, String me) {
        log.info("获取饼图数据: startDate={}, endDate={}, me={}", startDate, endDate, me);

        List<PieChartDataVO> result = new ArrayList<>();

        try {
            LocalDateTime start = parseDate(startDate);
            LocalDateTime end = parseDateEnd(endDate);

            List<Map<String, Object>> rawData = instInfoMapper.countGroupByStatusForPieChart(start, end);

            // 状态映射
            Map<Integer, String> statusNames = Map.of(
                    1, "申请",
                    2, "执行中",
                    3, "已办结",
                    4, "已驳回",
                    5, "已撤回"
            );

            for (Map<String, Object> row : rawData) {
                Integer status = row.get("status") != null ? ((Number) row.get("status")).intValue() : 0;
                String statusName = statusNames.getOrDefault(status, "未知");
                Long count = row.get("count") != null ? ((Number) row.get("count")).longValue() : 0L;
                Double percentage = row.get("percentage") != null ? ((Number) row.get("percentage")).doubleValue() : 0.0;

                result.add(new PieChartDataVO(status, statusName, count, percentage));
            }

            log.info("获取饼图数据完成: 共{}条", result.size());
        } catch (Exception e) {
            log.error("获取饼图数据异常", e);
        }

        return result;
    }

    /**
     * 获取月度工作统计数据 - 每个月的工作量统计
     */
    @Cacheable(value = "monitor:monthly", key = "#startDate + ':' + #endDate", unless = "#result == null || #result.isEmpty()")
    public List<MonthlyWorkDataVO> getMonthlyWorkData(String startDate, String endDate) {
        log.info("获取月度工作数据: startDate={}, endDate={}", startDate, endDate);

        List<MonthlyWorkDataVO> result = new ArrayList<>();

        try {
            LocalDateTime start = parseDate(startDate);
            LocalDateTime end = parseDateEnd(endDate);

            // 查询发起数和已办结数
            List<Map<String, Object>> rawData = instInfoMapper.countMonthlyWorkData(start, end);

            // 查询已办理数
            List<Map<String, Object>> handledData = instInfoMapper.countMonthlyHandledData(start, end);
            Map<String, Long> handledMap = handledData.stream()
                    .collect(Collectors.toMap(
                            row -> row.get("month") != null ? row.get("month").toString() : "",
                            row -> row.get("handled") != null ? ((Number) row.get("handled")).longValue() : 0L,
                            (v1, v2) -> v1
                    ));

            for (Map<String, Object> row : rawData) {
                String month = row.get("month") != null ? row.get("month").toString() : "";
                Long started = row.get("started") != null ? ((Number) row.get("started")).longValue() : 0L;
                Long completed = row.get("completed") != null ? ((Number) row.get("completed")).longValue() : 0L;
                Long handled = handledMap.getOrDefault(month, 0L);

                result.add(new MonthlyWorkDataVO(month, started, handled, completed));
            }

            log.info("获取月度工作数据完成: 共{}条", result.size());
        } catch (Exception e) {
            log.error("获取月度工作数据异常", e);
        }

        return result;
    }

    /**
     * 获取月度工作数据（兼容旧接口）
     */
    public Map<String, Object> getMonthlyWorkData(Integer year, Integer month) {
        log.info("获取月度工作数据: year={}, month={}", year, month);
        Map<String, Object> result = new HashMap<>();

        try {
            // 默认当前年月
            LocalDate now = LocalDate.now();
            if (year == null) year = now.getYear();
            if (month == null) month = now.getMonthValue();

            // 构建月份时间范围
            LocalDate startDate = LocalDate.of(year, month, 1);
            LocalDate endDate = startDate.plusMonths(1).minusDays(1);

            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
            wrapper.eq(InstInfoPO::getDeleteStatus, 0);
            wrapper.ge(InstInfoPO::getStartime, startDate.atStartOfDay());
            wrapper.le(InstInfoPO::getStartime, endDate.atTime(23, 59, 59));

            List<InstInfoPO> instList = instInfoMapper.selectList(wrapper);

            // 按日统计
            Map<Integer, Long> dailyCount = instList.stream()
                    .filter(inst -> inst.getStartime() != null)
                    .collect(Collectors.groupingBy(
                            inst -> inst.getStartime().getDayOfMonth(),
                            Collectors.counting()
                    ));

            // 生成完整日期数据
            List<Map<String, Object>> dailyData = new ArrayList<>();
            for (int day = 1; day <= endDate.getDayOfMonth(); day++) {
                Map<String, Object> dayData = new HashMap<>();
                dayData.put("date", String.format("%04d-%02d-%02d", year, month, day));
                dayData.put("count", dailyCount.getOrDefault(day, 0L));
                dailyData.add(dayData);
            }

            result.put("year", year);
            result.put("month", month);
            result.put("totalCount", instList.size());
            result.put("dailyData", dailyData);
            result.put("avgPerDay", instList.size() / (double) endDate.getDayOfMonth());
        } catch (Exception e) {
            log.error("获取月度工作数据异常", e);
            result.put("year", year);
            result.put("month", month);
            result.put("totalCount", 0);
            result.put("dailyData", List.of());
            result.put("avgPerDay", 0.0);
        }

        return result;
    }

    /**
     * 解析日期字符串为开始时间（00:00:00）
     */
    private LocalDateTime parseDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return LocalDateTime.now().minusMonths(12);
        }
        try {
            return LocalDateTime.parse(dateStr + " 00:00:00",
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            return LocalDateTime.now().minusMonths(12);
        }
    }

    /**
     * 解析日期字符串为结束时间（23:59:59）
     */
    private LocalDateTime parseDateEnd(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(dateStr + " 23:59:59",
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            return LocalDateTime.now();
        }
    }
}