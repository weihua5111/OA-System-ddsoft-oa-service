package org.flowengine.formanalysis.domain.service;

import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.formanalysis.domain.model.aggregate.TrendAnalysis;
import org.flowengine.formanalysis.domain.repository.TrendAnalysisRepository;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 趋势分析领域服务
 * 
 * 20260417-陈伟华-表单分析模块：趋势分析领域服务
 */
@Slf4j
@RequiredArgsConstructor
public class TrendAnalysisDomainService {

    private final TrendAnalysisRepository trendAnalysisRepository;

    /**
     * 计算趋势数据
     */
    public TrendAnalysis calculateTrend(TrendAnalysis trendAnalysis,
                                        Map<String, Object> rawData,
                                        String timeDimension) {
        if (rawData == null || rawData.isEmpty()) {
            return trendAnalysis;
        }

        Object value = rawData.get("value");
        if (value instanceof Number numValue) {
            trendAnalysis.setTotalValue(numValue.doubleValue());
        }

        Object count = rawData.get("count");
        if (count instanceof Number countNum) {
            trendAnalysis.setDataCount(countNum.intValue());
        }

        if (trendAnalysis.getDataCount() != null && trendAnalysis.getDataCount() > 0) {
            trendAnalysis.setAvgValue(trendAnalysis.getTotalValue() / trendAnalysis.getDataCount());
        }

        trendAnalysis.setTimeDimension(timeDimension);

        List<TrendAnalysis> historicalData = trendAnalysisRepository
                .findByTimeRange(trendAnalysis.getFormId(),
                        trendAnalysis.getStartTime(),
                        trendAnalysis.getEndTime());

        if (!historicalData.isEmpty()) {
            TrendAnalysis lastPeriod = historicalData.get(historicalData.size() - 1);
            trendAnalysis.setChainRate(trendAnalysis.calculateChainRate(lastPeriod.getTotalValue()));
        }

        return trendAnalysisRepository.save(trendAnalysis);
    }

    /**
     * 批量计算趋势数据
     */
    public List<TrendAnalysis> batchCalculateTrend(List<TrendAnalysis> trendAnalyses,
                                                   List<Map<String, Object>> rawDataList) {
        if (trendAnalyses.size() != rawDataList.size()) {
            throw new IllegalArgumentException("数据列表长度不匹配");
        }

        for (int i = 0; i < trendAnalyses.size(); i++) {
            calculateTrend(trendAnalyses.get(i), rawDataList.get(i),
                    trendAnalyses.get(i).getTimeDimension());
        }
        return trendAnalyses;
    }

    /**
     * 分析趋势异常
     */
    public List<TrendAnalysis> analyzeAnomalies(Integer formId, Double threshold) {
        List<TrendAnalysis> allTrends = trendAnalysisRepository.findByFormId(formId);
        return allTrends.stream()
                .filter(t -> t.isAnomaly(threshold))
                .collect(Collectors.toList());
    }

    /**
     * 获取趋势对比数据
     */
    public Map<String, Object> getTrendComparison(Integer formId,
                                                   LocalDateTime currentStart,
                                                   LocalDateTime currentEnd,
                                                   LocalDateTime compareStart,
                                                   LocalDateTime compareEnd) {
        List<TrendAnalysis> currentTrends = trendAnalysisRepository
                .findByTimeRange(formId, currentStart, currentEnd);
        List<TrendAnalysis> compareTrends = trendAnalysisRepository
                .findByTimeRange(formId, compareStart, compareEnd);

        Map<String, Object> result = new HashMap<>();

        double currentSum = currentTrends.stream()
                .filter(t -> t.getTotalValue() != null)
                .mapToDouble(TrendAnalysis::getTotalValue)
                .sum();

        double compareSum = compareTrends.stream()
                .filter(t -> t.getTotalValue() != null)
                .mapToDouble(TrendAnalysis::getTotalValue)
                .sum();

        result.put("currentTotal", currentSum);
        result.put("compareTotal", compareSum);

        if (compareSum != 0) {
            result.put("changeRate", (currentSum - compareSum) / compareSum * 100);
        } else {
            result.put("changeRate", 0.0);
        }

        result.put("currentCount", currentTrends.size());
        result.put("compareCount", compareTrends.size());

        return result;
    }

    /**
     * 生成趋势报告
     */
    public Map<String, Object> generateTrendReport(Integer formId,
                                                   String timeDimension,
                                                   LocalDateTime startTime,
                                                   LocalDateTime endTime) {
        List<TrendAnalysis> trends = trendAnalysisRepository.findByFormId(formId);

        Map<String, Object> report = new HashMap<>();
        report.put("totalCount", trends.size());
        report.put("formId", formId);
        report.put("timeDimension", timeDimension);
        report.put("startTime", startTime);
        report.put("endTime", endTime);

        double totalValue = trends.stream()
                .filter(t -> t.getTotalValue() != null)
                .mapToDouble(TrendAnalysis::getTotalValue)
                .sum();
        report.put("totalValue", totalValue);

        double avgValue = trends.isEmpty() ? 0 :
                trends.stream()
                        .filter(t -> t.getAvgValue() != null)
                        .mapToDouble(TrendAnalysis::getAvgValue)
                        .average()
                        .orElse(0);
        report.put("avgValue", avgValue);

        trends.stream()
                .filter(t -> t.getTotalValue() != null)
                .max(Comparator.comparingDouble(TrendAnalysis::getTotalValue))
                .ifPresent(max -> report.put("maxValue", max.getTotalValue()));

        trends.stream()
                .filter(t -> t.getTotalValue() != null)
                .min(Comparator.comparingDouble(TrendAnalysis::getTotalValue))
                .ifPresent(min -> report.put("minValue", min.getTotalValue()));

        List<Map<String, Object>> trendData = trends.stream()
                .map(t -> {
                    Map<String, Object> data = new HashMap<>();
                    data.put("time", t.getStartTime());
                    data.put("value", t.getTotalValue());
                    data.put("count", t.getDataCount());
                    data.put("chainRate", t.getChainRate());
                    return data;
                })
                .collect(Collectors.toList());
        report.put("trendData", trendData);

        return report;
    }

    /**
     * 验证趋势分析参数
     */
    public boolean validateTrendParams(String timeDimension, String analysisDimension) {
        if (StrUtil.isBlank(timeDimension)) {
            return false;
        }
        return Set.of("day", "week", "month", "quarter", "year").contains(timeDimension);
    }
}