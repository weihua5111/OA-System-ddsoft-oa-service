package org.flowengine.formanalysis.domain.service;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.formanalysis.domain.model.aggregate.CompositionAnalysis;
import org.flowengine.formanalysis.domain.repository.CompositionAnalysisRepository;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 组成分析领域服务
 * 
 * 20260417-陈伟华-表单分析模块：组成分析领域服务
 */
@Slf4j
@RequiredArgsConstructor
public class CompositionAnalysisDomainService {

    private final CompositionAnalysisRepository compositionAnalysisRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 计算组成数据
     */
    public CompositionAnalysis calculateComposition(CompositionAnalysis analysis,
                                                    List<Map<String, Object>> rawData,
                                                    String groupField) {
        if (rawData == null || rawData.isEmpty()) {
            return analysis;
        }

        Map<String, Integer> groupCounts = new HashMap<>();
        for (Map<String, Object> item : rawData) {
            Object fieldValue = item.get(groupField);
            String key = fieldValue != null ? fieldValue.toString() : "未知";
            groupCounts.merge(key, 1, Integer::sum);
        }

        analysis.setTotalCount(rawData.size());
        analysis.setGroupCount(groupCounts.size());

        String maxGroup = null;
        int maxCount = 0;
        for (Map.Entry<String, Integer> entry : groupCounts.entrySet()) {
            if (entry.getValue() > maxCount) {
                maxCount = entry.getValue();
                maxGroup = entry.getKey();
            }
        }
        analysis.setMaxGroup(maxGroup);
        analysis.setMaxGroupPercentage(
                analysis.getTotalCount() > 0 ?
                        (double) maxCount / analysis.getTotalCount() * 100 : 0.0
        );

        try {
            List<Map<String, Object>> groupData = groupCounts.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .map(entry -> {
                        Map<String, Object> item = new HashMap<>();
                        item.put("name", entry.getKey());
                        item.put("value", entry.getValue());
                        item.put("percentage",
                                analysis.getTotalCount() > 0 ?
                                        (double) entry.getValue() / analysis.getTotalCount() * 100 : 0.0);
                        return item;
                    })
                    .collect(Collectors.toList());
            analysis.setGroupData(objectMapper.writeValueAsString(groupData));
        } catch (Exception e) {
            log.error("序列化分组数据失败", e);
        }

        return compositionAnalysisRepository.save(analysis);
    }

    /**
     * 获取饼图数据
     */
    public List<Map<String, Object>> getPieChartData(CompositionAnalysis analysis) {
        try {
            if (StrUtil.isBlank(analysis.getGroupData())) {
                return List.of();
            }
            return objectMapper.readValue(analysis.getGroupData(),
                    new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            log.error("解析分组数据失败", e);
            return List.of();
        }
    }

    /**
     * 获取柱状图数据
     */
    public Map<String, Object> getBarChartData(CompositionAnalysis analysis) {
        Map<String, Object> result = new HashMap<>();
        try {
            if (StrUtil.isBlank(analysis.getGroupData())) {
                return result;
            }

            List<Map<String, Object>> groupData = objectMapper.readValue(
                    analysis.getGroupData(),
                    new TypeReference<List<Map<String, Object>>>() {}
            );

            List<String> categories = groupData.stream()
                    .map(item -> item.get("name").toString())
                    .collect(Collectors.toList());
            List<Integer> values = groupData.stream()
                    .map(item -> ((Number) item.get("value")).intValue())
                    .collect(Collectors.toList());

            result.put("categories", categories);
            result.put("values", values);
        } catch (Exception e) {
            log.error("解析柱状图数据失败", e);
        }
        return result;
    }

    /**
     * 合并小分组到"其他"
     */
    public CompositionAnalysis mergeSmallGroups(CompositionAnalysis analysis, double minPercentage) {
        try {
            if (StrUtil.isBlank(analysis.getGroupData())) {
                return analysis;
            }

            List<Map<String, Object>> groupData = objectMapper.readValue(
                    analysis.getGroupData(),
                    new TypeReference<List<Map<String, Object>>>() {}
            );

            List<Map<String, Object>> mainGroups = new ArrayList<>();
            int otherValue = 0;
            int otherCount = 0;

            for (Map<String, Object> item : groupData) {
                double percentage = ((Number) item.get("percentage")).doubleValue();
                if (percentage >= minPercentage) {
                    mainGroups.add(item);
                } else {
                    otherValue += ((Number) item.get("value")).intValue();
                    otherCount++;
                }
            }

            if (otherCount > 0) {
                Map<String, Object> otherGroup = new HashMap<>();
                otherGroup.put("name", "其他");
                otherGroup.put("value", otherValue);
                otherGroup.put("percentage",
                        analysis.getTotalCount() > 0 ?
                                (double) otherValue / analysis.getTotalCount() * 100 : 0.0);
                mainGroups.add(otherGroup);
            }

            analysis.setGroupData(objectMapper.writeValueAsString(mainGroups));
            return compositionAnalysisRepository.update(analysis);
        } catch (Exception e) {
            log.error("合并小分组失败", e);
            return analysis;
        }
    }

    /**
     * 计算占比分布
     */
    public Map<String, Double> calculateDistribution(CompositionAnalysis analysis) {
        Map<String, Double> distribution = new LinkedHashMap<>();
        try {
            if (StrUtil.isBlank(analysis.getGroupData())) {
                return distribution;
            }

            List<Map<String, Object>> groupData = objectMapper.readValue(
                    analysis.getGroupData(),
                    new TypeReference<List<Map<String, Object>>>() {}
            );

            for (Map<String, Object> item : groupData) {
                String name = item.get("name").toString();
                double percentage = ((Number) item.get("percentage")).doubleValue();
                distribution.put(name, percentage);
            }
        } catch (Exception e) {
            log.error("计算占比分布失败", e);
        }
        return distribution;
    }

    /**
     * 分析维度分布
     */
    public Map<String, Object> analyzeDimensionDistribution(Integer formId,
                                                            String dimension,
                                                            LocalDateTime startTime,
                                                            LocalDateTime endTime) {
        List<CompositionAnalysis> analyses = compositionAnalysisRepository
                .findByTimeRange(formId, startTime, endTime);

        Map<String, Object> result = new HashMap<>();
        result.put("totalAnalyses", analyses.size());
        result.put("dimension", dimension);

        long distinctGroups = analyses.stream()
                .filter(a -> a.getGroupData() != null)
                .count();
        result.put("distinctGroups", distinctGroups);

        analyses.stream()
                .max(Comparator.comparingDouble(a ->
                        a.getMaxGroupPercentage() != null ? a.getMaxGroupPercentage() : 0.0
                ))
                .ifPresent(max -> {
                    result.put("maxGroup", max.getMaxGroup());
                    result.put("maxPercentage", max.getMaxGroupPercentage());
                });

        return result;
    }

    /**
     * 验证组成分析参数
     */
    public boolean validateCompositionParams(String analysisDimension, String chartType) {
        if (StrUtil.isBlank(analysisDimension)) {
            return false;
        }
        if (StrUtil.isBlank(chartType)) {
            return false;
        }
        return Set.of("form", "dept", "person", "category").contains(analysisDimension)
                && Set.of("pie", "bar", "line", "ring").contains(chartType);
    }
}