package org.flowengine.formanalysis.application.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.formanalysis.application.dto.*;
import org.flowengine.formanalysis.application.service.CompositionAnalysisApplicationService;
import org.flowengine.formanalysis.domain.model.aggregate.CompositionAnalysis;
import org.flowengine.formanalysis.domain.repository.CompositionAnalysisRepository;
import org.flowengine.formanalysis.domain.service.CompositionAnalysisDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 组成分析应用服务实现
 * 
 * 20260417-陈伟华-表单分析模块：组成分析应用服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CompositionAnalysisApplicationServiceImpl implements CompositionAnalysisApplicationService {

    private final CompositionAnalysisRepository compositionAnalysisRepository;
    private final CompositionAnalysisDomainService compositionAnalysisDomainService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CompositionAnalysisVO createComposition(CompositionAnalysisRequestDTO request, String userId) {
        CompositionAnalysis composition = BeanUtil.copyProperties(request, CompositionAnalysis.class);
        composition.setCreateBy(userId);
        composition.setCreateTime(LocalDateTime.now());

        CompositionAnalysis saved = compositionAnalysisRepository.save(composition);
        return toVO(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CompositionAnalysisVO updateComposition(CompositionAnalysisRequestDTO request, String userId) {
        CompositionAnalysis composition = compositionAnalysisRepository.findById(request.getId())
                .orElseThrow(() -> new IllegalArgumentException("组成分析不存在: " + request.getId()));
        // R2-F-20：更新校验 owner/管理员
        assertOwnerOrAdmin(composition.getCreateBy(), userId);

        BeanUtil.copyProperties(request, composition, "id", "createBy", "createTime");
        composition.setUpdateBy(userId);
        composition.setUpdateTime(LocalDateTime.now());

        CompositionAnalysis updated = compositionAnalysisRepository.update(composition);
        return toVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteComposition(Long id, String userId) {
        CompositionAnalysis composition = compositionAnalysisRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("组成分析不存在: " + id));
        // R2-F-20：删除校验 owner/管理员
        assertOwnerOrAdmin(composition.getCreateBy(), userId);
        compositionAnalysisRepository.deleteById(id);
    }

    @Override
    public CompositionAnalysisVO getCompositionById(Long id) {
        return compositionAnalysisRepository.findById(id)
                .map(this::toVO)
                .orElseThrow(() -> new IllegalArgumentException("组成分析不存在: " + id));
    }

    @Override
    public List<CompositionAnalysisVO> listCompositions(CompositionAnalysisRequestDTO request, String userId) {
        List<CompositionAnalysis> compositions;

        if (request.getFormId() != null) {
            compositions = compositionAnalysisRepository.findByFormId(request.getFormId());
        } else if (request.getReportId() != null) {
            compositions = compositionAnalysisRepository.findByReportId(request.getReportId());
        } else {
            compositions = List.of();
        }

        return compositions.stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public long countCompositions(CompositionAnalysisRequestDTO request, String userId) {
        if (request.getFormId() != null) {
            return compositionAnalysisRepository.countByFormId(request.getFormId());
        }
        return 0;
    }

    @Override
    public List<Map<String, Object>> getPieChartData(Long compositionId) {
        CompositionAnalysis composition = compositionAnalysisRepository.findById(compositionId)
                .orElseThrow(() -> new IllegalArgumentException("组成分析不存在: " + compositionId));

        return compositionAnalysisDomainService.getPieChartData(composition);
    }

    @Override
    public Map<String, Object> getBarChartData(Long compositionId) {
        CompositionAnalysis composition = compositionAnalysisRepository.findById(compositionId)
                .orElseThrow(() -> new IllegalArgumentException("组成分析不存在: " + compositionId));

        return compositionAnalysisDomainService.getBarChartData(composition);
    }

    @Override
    public Map<String, Double> getDistribution(Long compositionId) {
        CompositionAnalysis composition = compositionAnalysisRepository.findById(compositionId)
                .orElseThrow(() -> new IllegalArgumentException("组成分析不存在: " + compositionId));

        return compositionAnalysisDomainService.calculateDistribution(composition);
    }

    @Override
    public Map<String, Object> analyzeDimensionDistribution(Integer formId, String dimension,
                                                             LocalDateTime startTime, LocalDateTime endTime) {
        return compositionAnalysisDomainService.analyzeDimensionDistribution(formId, dimension,
                startTime, endTime);
    }

    @Override
    public Map<String, Object> getCompositionSummary(Integer formId) {
        List<CompositionAnalysis> compositions = compositionAnalysisRepository.findByFormId(formId);

        Map<String, Object> summary = new HashMap<>();
        summary.put("totalAnalyses", compositions.size());

        long distinctDimensions = compositions.stream()
                .map(CompositionAnalysis::getAnalysisDimension)
                .filter(StrUtil::isNotBlank)
                .distinct()
                .count();
        summary.put("distinctDimensions", distinctDimensions);

        compositions.stream()
                .max(Comparator.comparingDouble(c ->
                        c.getMaxGroupPercentage() != null ? c.getMaxGroupPercentage() : 0.0
                ))
                .ifPresent(max -> {
                    summary.put("maxGroup", max.getMaxGroup());
                    summary.put("maxPercentage", max.getMaxGroupPercentage());
                });

        return summary;
    }

    @Override
    public CompositionAnalysisVO mergeSmallGroups(Long compositionId, double minPercentage, String userId) {
        CompositionAnalysis composition = compositionAnalysisRepository.findById(compositionId)
                .orElseThrow(() -> new IllegalArgumentException("组成分析不存在: " + compositionId));
        // R2-F-20：合并小分组属写操作，校验 owner/管理员
        assertOwnerOrAdmin(composition.getCreateBy(), userId);

        CompositionAnalysis merged = compositionAnalysisDomainService.mergeSmallGroups(composition,
                minPercentage);
        return toVO(merged);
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
        throw new IllegalArgumentException("无权操作该组成分析");
    }

    private CompositionAnalysisVO toVO(CompositionAnalysis composition) {
        CompositionAnalysisVO.CompositionAnalysisVOBuilder builder = CompositionAnalysisVO.builder()
                .id(composition.getId())
                .formId(composition.getFormId())
                .formName(composition.getFormName())
                .analysisField(composition.getAnalysisField())
                .analysisDimension(composition.getAnalysisDimension())
                .chartType(composition.getChartType())
                .startTime(composition.getStartTime())
                .endTime(composition.getEndTime())
                .totalCount(composition.getTotalCount())
                .groupCount(composition.getGroupCount())
                .maxGroup(composition.getMaxGroup())
                .maxGroupPercentage(composition.getMaxGroupPercentage())
                .createTime(composition.getCreateTime());

        if (StrUtil.isNotBlank(composition.getGroupData())) {
            try {
                List<Map<String, Object>> groupData = objectMapper.readValue(
                        composition.getGroupData(),
                        new TypeReference<List<Map<String, Object>>>() {}
                );
                builder.groupData(groupData.stream()
                        .map(item -> CompositionAnalysisVO.GroupDataItem.builder()
                                .name(item.get("name") != null ? item.get("name").toString() : "")
                                .value(item.get("value") != null ?
                                        ((Number) item.get("value")).intValue() : 0)
                                .percentage(item.get("percentage") != null ?
                                        ((Number) item.get("percentage")).doubleValue() : 0.0)
                                .color(item.get("color") != null ?
                                        item.get("color").toString() : null)
                                .build())
                        .collect(Collectors.toList()));
            } catch (Exception e) {
                log.error("解析分组数据失败", e);
            }
        }

        builder.distribution(compositionAnalysisDomainService.calculateDistribution(composition));

        return builder.build();
    }
}