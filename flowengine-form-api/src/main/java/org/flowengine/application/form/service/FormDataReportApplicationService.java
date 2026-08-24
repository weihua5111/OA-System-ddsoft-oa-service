package org.flowengine.application.form.service;

import org.flowengine.application.form.dto.FormDataReportRequestDTO;
import org.flowengine.application.form.dto.FormDataReportVO;
import org.flowengine.application.form.dto.FormDesignWarningDTO;
import org.flowengine.application.form.dto.FormDetailDataVO;
import org.flowengine.application.form.dto.CompositionAnalysisVO;
import org.flowengine.application.form.dto.IndicatorConfigRequestDTO;
import org.flowengine.application.form.dto.IndicatorOverviewVO;
import org.flowengine.application.form.dto.IndicatorReportVO;
import org.flowengine.domain.model.form.aggregate.FormDesign;

import java.util.List;
import java.util.Map;

/**
 * 20260402-表单数据报表应用服务接口
 * 迁移自 jeespring-formdesign 中的报表相关功能
 */
public interface FormDataReportApplicationService {

    /**
     * 查询报表列表
     */
    List<Map<String, Object>> listReports(FormDataReportRequestDTO request, String userId);

    /**
     * 统计报表数量
     */
    int countReports(FormDataReportRequestDTO request, String userId);

    /**
     * 获取指标详情
     */
    FormDesign getIndicatorById(Integer id);

    /**
     * 保存指标配置
     */
    void saveIndicatorConfig(IndicatorConfigRequestDTO config, String userId);

    /**
     * 获取预警列表
     */
    List<FormDesignWarningDTO> getWarnings(Integer formId);

    /**
     * 关注/取消关注指标
     */
    boolean toggleFollow(Integer formId, String userId);

    /**
     * 获取指标汇总数据
     */
    IndicatorOverviewVO getIndicatorOverview(String formGroupId, Integer warningStatus, Integer type, String userId);

    /**
     * 获取指标数据报表
     */
    IndicatorReportVO getIndicatorReport(Integer formId, String userId, String deptId, String startTime, String endTime);

    /**
     * 检查表单数据权限
     */
    boolean checkDataAuthority(Integer formId, String userId);

    /**
     * 获取表单数据报表
     */
    FormDataReportVO getFormDataReport(Integer formId, String userId, String deptId, String startTime, String endTime);

    /**
     * 根据表单ID获取报表列表
     */
    List<FormDesign> getReportsByFormId(String userId, Integer formId);

    /**
     * 获取指标配置明细数据
     */
    FormDetailDataVO getFormDetailData(Integer formId, String userId, String deptId, String startTime, String endTime);

    /**
     * 20260605-导出表单明细数据到Excel
     */
    void exportFormDetailData(Integer formId, String userId, String deptId, String startTime, String endTime, jakarta.servlet.http.HttpServletResponse response);

    /**
     * 保存预警设置
     */
    void saveWarnings(Integer formId, List<FormDesignWarningDTO> warnings, String userId);

    /**
     * 20260605-表单数据组成分析
     * 对表单填报数据进行统计分析，按指定字段分组聚合
     * @param formId 表单ID
     * @param userId 用户ID（用于权限检查）
     * @param deptId 部门ID
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 分组统计数据列表
     */
    List<List<CompositionAnalysisVO>> formDataCompositionAnalysis(Integer formId, String userId, String deptId, String startTime, String endTime);
}