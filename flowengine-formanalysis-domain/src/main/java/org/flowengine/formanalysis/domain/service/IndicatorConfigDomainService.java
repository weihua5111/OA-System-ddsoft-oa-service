package org.flowengine.formanalysis.domain.service;

import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.formanalysis.domain.model.aggregate.IndicatorConfig;
import org.flowengine.formanalysis.domain.repository.IndicatorConfigRepository;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 指标配置领域服务
 * 
 * 20260417-陈伟华-表单分析模块：指标配置领域服务
 */
@Slf4j
@RequiredArgsConstructor
public class IndicatorConfigDomainService {

    private final IndicatorConfigRepository indicatorConfigRepository;

    /**
     * 创建指标配置
     */
    public IndicatorConfig createIndicator(IndicatorConfig indicator, String userId) {
        validateIndicator(indicator);

        Optional<IndicatorConfig> existing = indicatorConfigRepository
                .findByIndicatorCode(indicator.getIndicatorCode());
        if (existing.isPresent()) {
            throw new IllegalArgumentException("指标编码已存在: " + indicator.getIndicatorCode());
        }

        indicator.setCreateBy(userId);
        indicator.setStatus(1);

        if (indicator.getWarningStatus() == null) {
            indicator.setWarningStatus("normal");
        }

        return indicatorConfigRepository.save(indicator);
    }

    /**
     * 更新指标配置
     */
    public IndicatorConfig updateIndicator(IndicatorConfig indicator, String userId) {
        if (indicator.getId() == null) {
            throw new IllegalArgumentException("指标ID不能为空");
        }

        validateIndicator(indicator);

        indicator.setUpdateBy(userId);
        return indicatorConfigRepository.update(indicator);
    }

    /**
     * 配置预警规则
     */
    public IndicatorConfig configureWarning(IndicatorConfig indicator,
                                            Double threshold,
                                            String rule,
                                            String notifyTypes) {
        indicator.setWarningThreshold(threshold);
        indicator.setWarningRule(rule);
        indicator.setNotifyTypes(notifyTypes);

        return indicatorConfigRepository.update(indicator);
    }

    /**
     * 关注指标
     */
    public IndicatorConfig followIndicator(Long indicatorId, String userId) {
        IndicatorConfig indicator = indicatorConfigRepository.findById(indicatorId)
                .orElseThrow(() -> new IllegalArgumentException("指标不存在: " + indicatorId));

        indicator.addFollowUser(userId);
        return indicatorConfigRepository.update(indicator);
    }

    /**
     * 取消关注指标
     */
    public IndicatorConfig unfollowIndicator(Long indicatorId, String userId) {
        IndicatorConfig indicator = indicatorConfigRepository.findById(indicatorId)
                .orElseThrow(() -> new IllegalArgumentException("指标不存在: " + indicatorId));

        indicator.removeFollowUser(userId);
        return indicatorConfigRepository.update(indicator);
    }

    /**
     * 切换关注状态
     */
    public boolean toggleFollow(Long indicatorId, String userId) {
        IndicatorConfig indicator = indicatorConfigRepository.findById(indicatorId)
                .orElseThrow(() -> new IllegalArgumentException("指标不存在: " + indicatorId));

        boolean isFollowed = indicator.getFollowUserIds() != null
                && indicator.getFollowUserIds().contains(userId);

        if (isFollowed) {
            indicator.removeFollowUser(userId);
        } else {
            indicator.addFollowUser(userId);
        }

        indicatorConfigRepository.update(indicator);
        return !isFollowed;
    }

    /**
     * 配置权限
     */
    public IndicatorConfig configurePermission(IndicatorConfig indicator,
                                               String permissionType,
                                               String visibleDeptIds,
                                               String visibleUserIds) {
        indicator.setPermissionType(permissionType);
        indicator.setVisibleDeptIds(visibleDeptIds);
        indicator.setVisibleUserIds(visibleUserIds);

        return indicatorConfigRepository.update(indicator);
    }

    /**
     * 计算指标预警状态
     */
    public String calculateWarningStatus(Long indicatorId, Double currentValue) {
        IndicatorConfig indicator = indicatorConfigRepository.findById(indicatorId)
                .orElseThrow(() -> new IllegalArgumentException("指标不存在: " + indicatorId));

        String newStatus = indicator.calculateWarningStatus(currentValue);
        if (!newStatus.equals(indicator.getWarningStatus())) {
            indicator.setWarningStatus(newStatus);
            indicatorConfigRepository.update(indicator);
        }

        return newStatus;
    }

    /**
     * 批量计算预警状态
     */
    public List<IndicatorConfig> batchCalculateWarningStatus(List<Long> indicatorIds,
                                                             List<Double> values) {
        if (indicatorIds.size() != values.size()) {
            throw new IllegalArgumentException("指标ID列表和值列表长度不匹配");
        }

        for (int i = 0; i < indicatorIds.size(); i++) {
            calculateWarningStatus(indicatorIds.get(i), values.get(i));
        }

        return indicatorIds.stream()
                .map(id -> indicatorConfigRepository.findById(id).orElse(null))
                .filter(i -> i != null)
                .collect(Collectors.toList());
    }

    /**
     * 获取用户关注的指标列表
     */
    public List<IndicatorConfig> getFollowedIndicators(String userId) {
        return indicatorConfigRepository.findFollowedByUser(userId);
    }

    /**
     * 获取用户可访问的指标列表
     */
    public List<IndicatorConfig> getAccessibleIndicators(String userId, List<Long> deptIds) {
        return indicatorConfigRepository.findAccessibleByUser(userId, deptIds);
    }

    /**
     * 获取预警指标统计
     */
    public IndicatorStatistics getWarningStatistics(String categoryId, String userId) {
        List<IndicatorConfig> indicators;

        if (StrUtil.isNotBlank(categoryId)) {
            indicators = indicatorConfigRepository.findByCategoryId(categoryId);
        } else {
            indicators = indicatorConfigRepository.findAccessibleByUser(userId, List.of());
        }

        int totalCount = indicators.size();
        int normalCount = (int) indicators.stream()
                .filter(i -> "normal".equals(i.getWarningStatus()))
                .count();
        int warningCount = (int) indicators.stream()
                .filter(i -> "warning".equals(i.getWarningStatus()))
                .count();
        int criticalCount = (int) indicators.stream()
                .filter(i -> "critical".equals(i.getWarningStatus()))
                .count();
        int followCount = (int) indicators.stream()
                .filter(i -> i.getFollowUserIds() != null
                        && i.getFollowUserIds().contains(userId))
                .count();

        return new IndicatorStatistics(totalCount, normalCount, warningCount, criticalCount, followCount);
    }

    /**
     * 验证指标配置
     */
    private static final Set<String> VALID_INDICATOR_TYPES = new HashSet<>(Arrays.asList(
            "sum", "count", "avg", "max", "min", "custom"));

    private static final Set<String> VALID_WARNING_RULES = new HashSet<>(Arrays.asList(
            "gt", "lt", "eq", "between"));

    public void validateIndicator(IndicatorConfig indicator) {
        if (StrUtil.isBlank(indicator.getIndicatorName())) {
            throw new IllegalArgumentException("指标名称不能为空");
        }
        if (StrUtil.isBlank(indicator.getIndicatorCode())) {
            throw new IllegalArgumentException("指标编码不能为空");
        }
        if (StrUtil.isBlank(indicator.getIndicatorType())) {
            throw new IllegalArgumentException("指标类型不能为空");
        }

        if (!VALID_INDICATOR_TYPES.contains(indicator.getIndicatorType())) {
            throw new IllegalArgumentException("不支持的指标类型: " + indicator.getIndicatorType());
        }

        if ("custom".equals(indicator.getIndicatorType())
                && StrUtil.isBlank(indicator.getFormula())) {
            throw new IllegalArgumentException("自定义指标必须配置公式");
        }

        if (StrUtil.isNotBlank(indicator.getWarningRule())) {
            if (!VALID_WARNING_RULES.contains(indicator.getWarningRule())) {
                throw new IllegalArgumentException("不支持的预警规则: " + indicator.getWarningRule());
            }
        }
    }

    /**
     * 指标统计
     */
    public record IndicatorStatistics(
            int totalCount,
            int normalCount,
            int warningCount,
            int criticalCount,
            int followCount
    ) {}
}