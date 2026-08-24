package org.flowengine.oaproject.task.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.oaproject.task.application.dto.OaTaskReportCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportReviewDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportVO;
import org.flowengine.oaproject.task.application.dto.OaTaskTeamSummaryVO;

import java.util.List;

public interface OaTaskReportService {

    List<OaTaskReportVO> getReportList(Long taskId);

    List<OaTaskReportVO> getReportListByOrderId(String orderId);

    List<OaTaskReportVO> getReportListByUserId(Long userId);

    IPage<OaTaskReportVO> getReportPage(Long taskId, int pageNo, int pageSize);

    OaTaskReportVO getReportDetail(Long id);

    Long createReport(OaTaskReportCreateDTO dto, Long userId, String userName);

    void updateReport(Long id, OaTaskReportCreateDTO dto, Long userId);

    void deleteReport(Long id, Long userId);

    void likeReport(Long id);

    List<OaTaskReportVO> getMyReports(Long userId);

    /**
     * 上级批阅汇报（B-P1-05）：写批阅意见并标记已批阅。
     */
    void reviewReport(Long id, OaTaskReportReviewDTO dto, Long reviewerId, String reviewerName);

    /**
     * 批阅整改一键转为任务检查项（B-P1-05 闭环）。
     *
     * @return 生成的检查项ID
     */
    Long convertToChecklist(Long reportId, String content, Long userId);

    /**
     * 团队周报汇总（B-P1-05）：按汇报人+归属周期分组聚合。
     *
     * @param workDatePrefix 归属周期前缀（如 "2026-08"，空则全部），取前 limit 条
     */
    List<OaTaskTeamSummaryVO> teamSummary(String workDatePrefix, int limit);
}
