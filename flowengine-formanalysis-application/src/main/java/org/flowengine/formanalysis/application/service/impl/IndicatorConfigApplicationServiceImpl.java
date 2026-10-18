package org.flowengine.formanalysis.application.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.formanalysis.application.dto.*;
import org.flowengine.formanalysis.application.service.IndicatorConfigApplicationService;
import org.flowengine.formanalysis.domain.model.aggregate.IndicatorConfig;
import org.flowengine.formanalysis.domain.repository.IndicatorConfigRepository;
import org.flowengine.formanalysis.domain.service.IndicatorConfigDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 指标配置应用服务实现
 * 
 * 20260417-陈伟华-表单分析模块：指标配置应用服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IndicatorConfigApplicationServiceImpl implements IndicatorConfigApplicationService {

    private final IndicatorConfigRepository indicatorConfigRepository;
    private final IndicatorConfigDomainService indicatorConfigDomainService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IndicatorConfigVO createIndicator(IndicatorConfigRequestDTO request, String userId) {
        IndicatorConfig indicator = BeanUtil.copyProperties(request, IndicatorConfig.class);

        if (CollUtil.isNotEmpty(request.getVisibleDeptIds())) {
            indicator.setVisibleDeptIds(String.join(",",
                    request.getVisibleDeptIds().stream()
                            .map(String::valueOf)
                            .toList()));
        }
        if (CollUtil.isNotEmpty(request.getVisibleUserIds())) {
            indicator.setVisibleUserIds(String.join(",", request.getVisibleUserIds()));
        }

        IndicatorConfig created = indicatorConfigDomainService.createIndicator(indicator, userId);
        return toVO(created);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IndicatorConfigVO updateIndicator(IndicatorConfigRequestDTO request, String userId) {
        IndicatorConfig indicator = indicatorConfigRepository.findById(request.getId())
                .orElseThrow(() -> new IllegalArgumentException("指标配置不存在: " + request.getId()));
        // R2-F-20：更新校验 owner/管理员
        assertOwnerOrAdmin(indicator.getCreateBy(), userId);

        BeanUtil.copyProperties(request, indicator, "id", "createBy", "createTime");

        if (request.getVisibleDeptIds() != null) {
            indicator.setVisibleDeptIds(String.join(",",
                    request.getVisibleDeptIds().stream()
                            .map(String::valueOf)
                            .toList()));
        }
        if (request.getVisibleUserIds() != null) {
            indicator.setVisibleUserIds(String.join(",", request.getVisibleUserIds()));
        }

        IndicatorConfig updated = indicatorConfigDomainService.updateIndicator(indicator, userId);
        return toVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteIndicator(Long id, String userId) {
        IndicatorConfig indicator = indicatorConfigRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("指标配置不存在: " + id));
        // R2-F-20：删除校验 owner/管理员
        assertOwnerOrAdmin(indicator.getCreateBy(), userId);
        indicatorConfigRepository.deleteById(id);
    }

    @Override
    public IndicatorConfigVO getIndicatorById(Long id) {
        return indicatorConfigRepository.findById(id)
                .map(this::toVO)
                .orElseThrow(() -> new IllegalArgumentException("指标配置不存在: " + id));
    }

    @Override
    public List<IndicatorConfigVO> listIndicatorsByFormId(Integer formId, String userId) {
        return indicatorConfigRepository.findByFormId(formId).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<IndicatorConfigVO> listIndicators(IndicatorConfigRequestDTO request, String userId) {
        List<IndicatorConfig> indicators;

        if (request.getFormId() != null) {
            indicators = indicatorConfigRepository.findByFormId(request.getFormId());
        } else if (StrUtil.isNotBlank(request.getCategoryId())) {
            indicators = indicatorConfigRepository.findByCategoryId(request.getCategoryId());
        } else if (StrUtil.isNotBlank(request.getWarningStatus())) {
            indicators = indicatorConfigRepository.findByWarningStatus(request.getWarningStatus());
        } else {
            indicators = indicatorConfigRepository.findAccessibleByUser(userId, List.of());
        }

        return indicators.stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public long countIndicators(IndicatorConfigRequestDTO request, String userId) {
        if (request.getFormId() != null) {
            return indicatorConfigRepository.countByFormId(request.getFormId());
        }
        return indicatorConfigRepository.findAccessibleByUser(userId, List.of()).size();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IndicatorConfigVO configureWarning(Long id, Double threshold, String rule, String notifyTypes, String userId) {
        IndicatorConfig indicator = indicatorConfigRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("指标配置不存在: " + id));
        // R2-F-20：预警配置校验 owner/管理员
        assertOwnerOrAdmin(indicator.getCreateBy(), userId);

        IndicatorConfig configured = indicatorConfigDomainService.configureWarning(indicator,
                threshold, rule, notifyTypes);
        return toVO(configured);
    }

    @Override
    public boolean toggleIndicatorFollow(Long id, String userId) {
        return indicatorConfigDomainService.toggleFollow(id, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IndicatorConfigVO configurePermission(Long id, String permissionType,
                                                 List<Long> deptIds, List<String> userIds, String userId) {
        IndicatorConfig indicator = indicatorConfigRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("指标配置不存在: " + id));
        // R2-F-20：改写可见范围校验 owner/管理员
        assertOwnerOrAdmin(indicator.getCreateBy(), userId);

        String deptIdsStr = deptIds != null ? String.join(",",
                deptIds.stream().map(String::valueOf).toList()) : null;
        String userIdsStr = userIds != null ? String.join(",", userIds) : null;

        IndicatorConfig configured = indicatorConfigDomainService.configurePermission(indicator,
                permissionType, deptIdsStr, userIdsStr);
        return toVO(configured);
    }

    @Override
    public String calculateWarningStatus(Long id, Double currentValue) {
        return indicatorConfigDomainService.calculateWarningStatus(id, currentValue);
    }

    @Override
    public List<IndicatorConfigVO> batchCalculateWarningStatus(List<Long> ids, List<Double> values) {
        return indicatorConfigDomainService.batchCalculateWarningStatus(ids, values).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<IndicatorConfigVO> getFollowedIndicators(String userId) {
        return indicatorConfigDomainService.getFollowedIndicators(userId).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<IndicatorConfigVO> getAccessibleIndicators(String userId, List<Long> deptIds) {
        return indicatorConfigDomainService.getAccessibleIndicators(userId, deptIds).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    @Override
    public IndicatorOverviewVO getIndicatorOverview(String categoryId, String warningStatus, String userId) {
        IndicatorConfigDomainService.IndicatorStatistics stats =
                indicatorConfigDomainService.getWarningStatistics(categoryId, userId);

        return IndicatorOverviewVO.builder()
                .totalCount(stats.totalCount())
                .normalCount(stats.normalCount())
                .warningCount(stats.warningCount())
                .criticalCount(stats.criticalCount())
                .followCount(stats.followCount())
                .build();
    }

    /**
     * R2-F-20：owner(createBy) 本人或管理员放行，否则拒绝（无已注册分析权限点，按规范用登录态比对 + isAdmin）
     */
    private void assertOwnerOrAdmin(String owner, String userId) {
        if (LoginHelper.isAdmin()) {
            return;
        }
        if (owner != null && owner.equals(userId)) {
            return;
        }
        throw new IllegalArgumentException("无权操作该指标配置");
    }

    private IndicatorConfigVO toVO(IndicatorConfig indicator) {
        IndicatorConfigVO.IndicatorConfigVOBuilder builder = IndicatorConfigVO.builder()
                .id(indicator.getId())
                .formId(indicator.getFormId())
                .formName(indicator.getFormName())
                .indicatorName(indicator.getIndicatorName())
                .indicatorCode(indicator.getIndicatorCode())
                .indicatorType(indicator.getIndicatorType())
                .description(indicator.getDescription())
                .formula(indicator.getFormula())
                .dataSourceField(indicator.getDataSourceField())
                .aggregationType(indicator.getAggregationType())
                .timeGranularity(indicator.getTimeGranularity())
                .warningThreshold(indicator.getWarningThreshold())
                .warningRule(indicator.getWarningRule())
                .notifyTypes(indicator.getNotifyTypes())
                .warningStatus(indicator.getWarningStatus())
                .permissionType(indicator.getPermissionType())
                .chartConfig(indicator.getChartConfig())
                .sortOrder(indicator.getSortOrder())
                .status(indicator.getStatus())
                .categoryId(indicator.getCategoryId())
                .categoryName(indicator.getCategoryName())
                .createBy(indicator.getCreateBy())
                .createTime(indicator.getCreateTime())
                .updateBy(indicator.getUpdateBy())
                .updateTime(indicator.getUpdateTime());

        if (indicator.getFollowUserIds() != null) {
            int followCount = indicator.getFollowUserIds().split(",").length;
            builder.followCount(followCount);
            builder.isFollowed(indicator.getFollowUserIds().contains("currentUser"));
        }

        return builder.build();
    }
}