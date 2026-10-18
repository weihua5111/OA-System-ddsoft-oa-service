package org.flowengine.formanalysis.application.service;

import org.flowengine.formanalysis.application.dto.*;

import java.util.List;

/**
 * 指标配置应用服务接口
 * 
 * 20260417-陈伟华-表单分析模块：指标配置应用服务接口
 */
public interface IndicatorConfigApplicationService {

    /**
     * 创建指标配置
     */
    IndicatorConfigVO createIndicator(IndicatorConfigRequestDTO request, String userId);

    /**
     * 更新指标配置
     */
    IndicatorConfigVO updateIndicator(IndicatorConfigRequestDTO request, String userId);

    /**
     * 删除指标配置（R2-F-20：owner/管理员校验）
     */
    void deleteIndicator(Long id, String userId);

    /**
     * 根据ID获取指标配置
     */
    IndicatorConfigVO getIndicatorById(Long id);

    /**
     * 根据表单ID获取指标配置列表
     */
    List<IndicatorConfigVO> listIndicatorsByFormId(Integer formId, String userId);

    /**
     * 查询指标配置列表
     */
    List<IndicatorConfigVO> listIndicators(IndicatorConfigRequestDTO request, String userId);

    /**
     * 统计指标配置数量
     */
    long countIndicators(IndicatorConfigRequestDTO request, String userId);

    /**
     * 配置预警规则
     */
    IndicatorConfigVO configureWarning(Long id, Double threshold, String rule, String notifyTypes, String userId);

    /**
     * 关注/取消关注指标
     */
    boolean toggleIndicatorFollow(Long id, String userId);

    /**
     * 配置权限
     */
    IndicatorConfigVO configurePermission(Long id, String permissionType,
                                          List<Long> deptIds, List<String> userIds, String userId);

    /**
     * 计算预警状态
     */
    String calculateWarningStatus(Long id, Double currentValue);

    /**
     * 批量计算预警状态
     */
    List<IndicatorConfigVO> batchCalculateWarningStatus(List<Long> ids, List<Double> values);

    /**
     * 获取用户关注的指标列表
     */
    List<IndicatorConfigVO> getFollowedIndicators(String userId);

    /**
     * 获取用户可访问的指标列表
     */
    List<IndicatorConfigVO> getAccessibleIndicators(String userId, List<Long> deptIds);

    /**
     * 获取指标统计汇总
     */
    IndicatorOverviewVO getIndicatorOverview(String categoryId, String warningStatus, String userId);
}