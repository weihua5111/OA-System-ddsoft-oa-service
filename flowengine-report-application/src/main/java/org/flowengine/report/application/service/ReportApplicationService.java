package org.flowengine.report.application.service;

import org.flowengine.common.result.R;
import org.flowengine.report.application.dto.ReportDataVO;
import org.flowengine.report.application.dto.ReportExecuteDTO;
import org.flowengine.report.application.dto.ReportExecutionVO;
import org.flowengine.report.application.dto.ReportQueryDTO;
import org.flowengine.report.application.dto.ReportRequestDTO;
import org.flowengine.report.application.dto.ReportVO;
import org.flowengine.report.application.dto.ScheduleRequestDTO;

import java.util.List;

/**
 * 报表应用服务接口
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
public interface ReportApplicationService {

    /**
     * 创建报表
     */
    R<ReportVO> create(ReportRequestDTO request);

    /**
     * 更新报表
     */
    R<ReportVO> update(ReportRequestDTO request);

    /**
     * 删除报表
     */
    R<Void> delete(String id);

    /**
     * 获取报表详情
     */
    R<ReportVO> getDetail(String id);

    /**
     * 分页查询报表列表
     */
    R<List<ReportVO>> queryPage(ReportQueryDTO query);

    /**
     * 执行报表
     */
    R<ReportDataVO> execute(String reportId, ReportExecuteDTO params);

    /**
     * 导出报表数据
     */
    R<byte[]> export(String reportId, ReportExecuteDTO params, String format);

    /**
     * 调度报表
     */
    R<Void> schedule(String reportId, ScheduleRequestDTO schedule);

    /**
     * 获取报表执行历史
     */
    R<List<ReportExecutionVO>> getExecutionHistory(String reportId);
}