package org.flowengine.formanalysis.application.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.formanalysis.application.dto.*;
import org.flowengine.formanalysis.application.service.TrendAnalysisApplicationService;
import org.flowengine.formanalysis.domain.model.aggregate.TrendAnalysis;
import org.flowengine.formanalysis.domain.repository.TrendAnalysisRepository;
import org.flowengine.formanalysis.domain.service.TrendAnalysisDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 趋势分析应用服务实现
 * 
 * 20260417-陈伟华-表单分析模块：趋势分析应用服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TrendAnalysisApplicationServiceImpl implements TrendAnalysisApplicationService {

    private final TrendAnalysisRepository trendAnalysisRepository;
    private final TrendAnalysisDomainService trendAnalysisDomainService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TrendAnalysisVO createTrend(TrendAnalysisRequestDTO request, String userId) {
        TrendAnalysis trend = BeanUtil.copyProperties(request, TrendAnalysis.class);
        trend.setCreateBy(userId);
        trend.setCreateTime(LocalDateTime.now());

        TrendAnalysis saved = trendAnalysisRepository.save(trend);
        return toVO(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TrendAnalysisVO updateTrend(TrendAnalysisRequestDTO request, String userId) {
        TrendAnalysis trend = trendAnalysisRepository.findById(request.getId())
                .orElseThrow(() -> new IllegalArgumentException("趋势分析不存在: " + request.getId()));
        // R2-F-20：更新校验 owner/管理员
        assertOwnerOrAdmin(trend.getCreateBy(), userId);

        BeanUtil.copyProperties(request, trend, "id", "createBy", "createTime");
        trend.setUpdateBy(userId);
        trend.setUpdateTime(LocalDateTime.now());

        TrendAnalysis updated = trendAnalysisRepository.update(trend);
        return toVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTrend(Long id, String userId) {
        TrendAnalysis trend = trendAnalysisRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("趋势分析不存在: " + id));
        // R2-F-20：删除校验 owner/管理员
        assertOwnerOrAdmin(trend.getCreateBy(), userId);
        trendAnalysisRepository.deleteById(id);
    }

    @Override
    public TrendAnalysisVO getTrendById(Long id) {
        return trendAnalysisRepository.findById(id)
                .map(this::toVO)
                .orElseThrow(() -> new IllegalArgumentException("趋势分析不存在: " + id));
    }

    @Override
    public List<TrendAnalysisVO> listTrends(TrendAnalysisRequestDTO request, String userId) {
        List<TrendAnalysis> trends;

        if (request.getFormId() != null) {
            trends = trendAnalysisRepository.findByFormId(request.getFormId());
        } else if (request.getIndicatorId() != null) {
            trends = trendAnalysisRepository.findByIndicatorId(request.getIndicatorId());
        } else if (StrUtil.isNotBlank(request.getTimeDimension())) {
            trends = trendAnalysisRepository.findByTimeDimension(request.getTimeDimension());
        } else {
            trends = List.of();
        }

        return trends.stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public long countTrends(TrendAnalysisRequestDTO request, String userId) {
        if (request.getFormId() != null) {
            return trendAnalysisRepository.countByFormId(request.getFormId());
        }
        return 0;
    }

    @Override
    public Map<String, Object> getTrendChartData(Integer formId, String timeDimension,
                                                 LocalDateTime startTime, LocalDateTime endTime) {
        List<TrendAnalysis> trends = trendAnalysisRepository
                .findByTimeRange(formId, startTime, endTime);

        Map<String, Object> result = new HashMap<>();

        List<String> xAxisData = trends.stream()
                .map(t -> t.getStartTime() != null ? t.getStartTime().toString() : "")
                .collect(Collectors.toList());

        List<Double> seriesData = trends.stream()
                .map(TrendAnalysis::getTotalValue)
                .collect(Collectors.toList());

        result.put("xAxisData", xAxisData);
        result.put("seriesData", seriesData);
        result.put("formId", formId);
        result.put("timeDimension", timeDimension);

        return result;
    }

    @Override
    public Map<String, Object> getMultiIndicatorComparison(List<Integer> indicatorIds,
                                                            String timeDimension,
                                                            LocalDateTime startTime,
                                                            LocalDateTime endTime) {
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> seriesList = new ArrayList<>();

        for (Integer indicatorId : indicatorIds) {
            List<TrendAnalysis> trends = trendAnalysisRepository.findByIndicatorId(indicatorId);

            Map<String, Object> series = new HashMap<>();
            series.put("indicatorId", indicatorId);
            series.put("indicatorName",
                    trends.isEmpty() ? "" : trends.get(0).getIndicatorName());
            series.put("data", trends.stream()
                    .map(TrendAnalysis::getTotalValue)
                    .collect(Collectors.toList()));

            seriesList.add(series);
        }

        result.put("series", seriesList);
        result.put("timeDimension", timeDimension);

        return result;
    }

    @Override
    public List<TrendAnalysisVO> getAnomalyTrends(Integer formId, Double threshold) {
        return trendAnalysisRepository.findAnomalies(formId, threshold)
                .stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    @Override
    public Map<String, Object> compareTrends(Integer formId,
                                             LocalDateTime currentStart,
                                             LocalDateTime currentEnd,
                                             LocalDateTime compareStart,
                                             LocalDateTime compareEnd) {
        return trendAnalysisDomainService.getTrendComparison(formId, currentStart, currentEnd,
                compareStart, compareEnd);
    }

    @Override
    public Map<String, Object> generateTrendReport(Integer formId, String timeDimension,
                                                   LocalDateTime startTime, LocalDateTime endTime) {
        return trendAnalysisDomainService.generateTrendReport(formId, timeDimension, startTime, endTime);
    }

    @Override
    public boolean toggleTrendFollow(Long id, String userId) {
        TrendAnalysis trend = trendAnalysisRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("趋势分析不存在: " + id));

        if (trend.getFollowUserIds() != null && trend.getFollowUserIds().contains(userId)) {
            trend.setFollowUserIds(trend.getFollowUserIds().replace("," + userId, "")
                    .replace(userId + ",", "").replace(userId, ""));
            trend.setFollowCount(Math.max(0, (trend.getFollowCount() != null ? trend.getFollowCount() : 0) - 1));
        } else {
            trend.setFollowUserIds(trend.getFollowUserIds() == null ? userId :
                    trend.getFollowUserIds() + "," + userId);
            trend.setFollowCount((trend.getFollowCount() != null ? trend.getFollowCount() : 0) + 1);
        }

        trendAnalysisRepository.update(trend);
        return trend.getFollowUserIds() != null && trend.getFollowUserIds().contains(userId);
    }

    /**
     * R2-F-20：owner(createBy) 本人或管理员放行，否则拒绝
     */
    private void assertOwnerOrAdmin(String owner, String userId) {
        if (LoginHelper.isAdmin()) {
            return;
        }
        if (owner != null && owner.equals(userId)) {
            return;
        }
        throw new IllegalArgumentException("无权操作该趋势分析");
    }

    private TrendAnalysisVO toVO(TrendAnalysis trend) {
        return TrendAnalysisVO.builder()
                .id(trend.getId())
                .formId(trend.getFormId())
                .formName(trend.getFormName())
                .indicatorId(trend.getIndicatorId())
                .indicatorName(trend.getIndicatorName())
                .timeDimension(trend.getTimeDimension())
                .analysisDimension(trend.getAnalysisDimension())
                .startTime(trend.getStartTime())
                .endTime(trend.getEndTime())
                .dataCount(trend.getDataCount())
                .totalValue(trend.getTotalValue())
                .avgValue(trend.getAvgValue())
                .maxValue(trend.getMaxValue())
                .minValue(trend.getMinValue())
                .growthRate(trend.getGrowthRate())
                .chainRate(trend.getChainRate())
                .followCount(trend.getFollowCount())
                .viewCount(trend.getViewCount())
                .createTime(trend.getCreateTime())
                .build();
    }
}