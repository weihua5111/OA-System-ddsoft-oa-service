package org.flowengine.application.oa.docsum.service;

import org.flowengine.application.oa.docsum.dto.*;

/**
 * 工作纪实应用服务接口
 *
 * @author 陈伟华
 */
public interface OaDocSumAppService {

    // ==================== 日工作纪实 ====================

    /**
     * 查询日工作纪实列表
     */
    DocSumDayListResp listDayDocs(DocSumDayQueryDTO query);

    /**
     * 获取日工作纪实详情
     */
    DocSumDayVO getDayDocDetail(String id);

    /**
     * 创建/更新日工作纪实
     */
    String createOrUpdateDayDoc(DocSumDayCreateDTO dto, Long userId, String userName, Long deptId, String deptName);

    /**
     * 删除日工作纪实
     */
    void deleteDayDoc(String id);

    // ==================== 周工作纪实 ====================

    /**
     * 查询周工作纪实列表
     */
    DocSumWeekListResp listWeekDocs(DocSumWeekQueryDTO query);

    /**
     * 获取周工作纪实详情
     */
    DocSumWeekVO getWeekDocDetail(String id);

    /**
     * 创建/更新周工作纪实
     */
    String createOrUpdateWeekDoc(DocSumWeekCreateDTO dto, Long userId, String userName, Long deptId, String deptName);

    /**
     * 删除周工作纪实
     */
    void deleteWeekDoc(String id);

    // ==================== 月工作纪实 ====================

    /**
     * 查询月工作纪实列表
     */
    DocSumMonthListResp listMonthDocs(DocSumMonthQueryDTO query);

    /**
     * 获取月工作纪实详情
     */
    DocSumMonthVO getMonthDocDetail(String id);

    /**
     * 创建/更新月工作纪实
     */
    String createOrUpdateMonthDoc(DocSumMonthCreateDTO dto, Long userId, String userName, Long deptId, String deptName);

    /**
     * 删除月工作纪实
     */
    void deleteMonthDoc(String id);

    // ==================== 季度工作纪实 ====================

    /**
     * 查询季度工作纪实列表
     */
    DocSumQuarterListResp listQuarterDocs(DocSumQuarterQueryDTO query);

    /**
     * 获取季度工作纪实详情
     */
    DocSumQuarterVO getQuarterDocDetail(String id);

    /**
     * 创建/更新季度工作纪实
     */
    String createOrUpdateQuarterDoc(DocSumQuarterCreateDTO dto, Long userId, String userName, Long deptId, String deptName);

    /**
     * 删除季度工作纪实
     */
    void deleteQuarterDoc(String id);

    // ==================== 统计接口 ====================

    /**
     * 用户工作纪实统计
     */
    DocSumStatisticsVO getUserStatistics(Long userId, String startDate, String endDate);

    /**
     * 部门工作纪实统计
     */
    DocSumStatisticsVO getDeptStatistics(DocSumStatisticsQueryDTO query);
}